package com.veloster.dashboard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import com.hkmc.mode.ModeManager;
import com.veloster.i18n.LanguageSettings;
import com.veloster.i18n.UiText;

/** Counts presses of the ☆ button: the dashboard on the chosen press, the phone when a second press does not follow. */
public final class ShortcutKeyReceiver extends BroadcastReceiver {
    static final String TAG="JsShortcutKey";
    private static final long SECOND_PRESS_MS=500;
    // ModeConstants.ModeType of the head unit.
    private static final int MODE_CARPLAY=0x73,MODE_ANDROID_AUTO=0x74;
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    /** Set while a first press waits for the second. Main thread only. */
    private static Runnable firstPress;

    public void onReceive(Context context,Intent intent){
        if(intent==null||!ShortcutKeyBinding.ACTION.equals(intent.getAction()))return;
        final Context app=context.getApplicationContext();
        boolean second=firstPress!=null;
        if(second){MAIN.removeCallbacks(firstPress);firstPress=null;}
        if(second||!ShortcutKeyBinding.needsSecondPress(app)){showDashboard(app);return;}
        firstPress=new Runnable(){public void run(){firstPress=null;showPhone(app);}};
        MAIN.postDelayed(firstPress,SECOND_PRESS_MS);
    }
    private static void showDashboard(Context app){
        Log.i(TAG,"dashboard");
        Intent screen=new Intent(app,DashboardActivity.class);
        screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        app.startActivity(screen);
    }
    private static void showPhone(Context app){
        String request=phoneRequest(app);
        Log.i(TAG,"phone "+request);
        if(request!=null){
            try{app.sendBroadcast(new Intent(request).addFlags(Intent.FLAG_RECEIVER_FOREGROUND));return;}
            catch(SecurityException e){Log.w(TAG,"phone request refused",e);}
        }
        LanguageSettings.init(app);
        Toast.makeText(app,UiText.t("연결된 휴대폰이 없습니다."),Toast.LENGTH_SHORT).show();
    }
    /** The request the OEM mode service sends for its own phone projection function, or null without a phone. */
    private static String phoneRequest(Context app){
        boolean carPlay=false;
        try{
            int[] available=new ModeManager(app).getAvailableMediaModes();
            if(available!=null)for(int mode:available){
                if(mode==MODE_ANDROID_AUTO)return "com.hkmc.intent.action.GPM_CUSTOM_SHORTCUT";
                carPlay|=mode==MODE_CARPLAY;
            }
        }catch(RuntimeException e){Log.w(TAG,"mode service failed",e);}
        catch(LinkageError e){Log.w(TAG,"mode service missing",e);}
        return carPlay?"com.hkmc.intent.action.DIPO_CUSTOM_SHORTCUT":null;
    }
}
