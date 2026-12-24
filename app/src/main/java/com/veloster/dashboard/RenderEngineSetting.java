package com.veloster.dashboard;

import android.content.SharedPreferences;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;

/**
 * Saved renderer choice for the diagnostics switch. The legacy renderer is the default.
 * An uncaught error raised while drawing with the new engine restores legacy for the next
 * launch, so a saved choice can never keep the app from opening.
 */
public final class RenderEngineSetting {
    private static final String ENGINE="render_engine",FAILURE="render_engine_failure";
    private static RenderEngineSetting guarded;
    private final SharedPreferences preferences;

    public RenderEngineSetting(SharedPreferences preferences){this.preferences=preferences;}

    /** Applies the saved choice. Call before the first frame. */
    public void restore(){
        int saved=0;
        try{saved=preferences.getInt(ENGINE,0);}catch(ClassCastException ignored){}
        apply(saved==1);
        guard(this);
    }
    public void toggle(){
        boolean next=!usingNew();
        preferences.edit().putInt(ENGINE,next?1:0).putString(FAILURE,"").apply();
        apply(next);
    }
    /** Error type that restored the legacy renderer, or an empty string. */
    public String failure(){
        try{return preferences.getString(FAILURE,"");}catch(ClassCastException ignored){return "";}
    }
    private static boolean usingNew(){
        return WidgetEngineFlags.ENGINE_WIDGET_CANVAS.equals(WidgetEngineFlags.activeEngine());
    }
    private static void apply(boolean useNew){
        WidgetEngineFlags.setEngineMode(useNew?WidgetEngineFlags.ENGINE_WIDGET_CANVAS:WidgetEngineFlags.ENGINE_LEGACY);
    }
    private static boolean fromDrawing(Throwable error){
        for(int depth=0;error!=null&&depth<8;depth++,error=error.getCause())
            for(StackTraceElement frame:error.getStackTrace()){
                String name=frame.getClassName();
                if(name.startsWith("com.veloster.dashboard.view.")||name.startsWith("com.veloster.dashboard.engine.")
                        ||name.startsWith("com.veloster.dashboard.debugger.view."))return true;
            }
        return false;
    }
    private void recover(Throwable error){
        if(!usingNew()||!fromDrawing(error))return;
        // The process is about to end, so this write must finish now.
        preferences.edit().putInt(ENGINE,0).putString(FAILURE,error.getClass().getSimpleName()).commit();
    }
    private static synchronized void guard(RenderEngineSetting setting){
        boolean installed=guarded!=null;
        guarded=setting;
        if(installed)return;
        final Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){
            public void uncaughtException(Thread thread,Throwable error){
                try{guarded.recover(error);}
                catch(Throwable ignored){ /* Never replace the original error. */ }
                finally{if(previous!=null)previous.uncaughtException(thread,error);else error.printStackTrace();}
            }
        });
    }
}
