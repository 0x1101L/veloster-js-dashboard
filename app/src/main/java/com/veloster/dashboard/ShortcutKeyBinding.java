package com.veloster.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import com.hkmc.mode.ModeManager;
import com.veloster.dashboard.view.DashboardView;
import com.veloster.i18n.UiText;

/**
 * Settings side of the ☆ button. The head unit holds one action string for the button and broadcasts it on a short press.
 * Every look at that string notes the latest stock function, so choosing "off" can write it again.
 */
final class ShortcutKeyBinding implements DashboardView.ShortcutKeySetting {
    static final String ACTION="com.veloster.dashboard.action.SHORTCUT_KEY";
    private static final String PRESSES="shortcut_key_presses",STOCK="shortcut_key_stock";
    private static final String STOCK_UNSET="com.mobis.intent.action.CUSTOM_SHORTCUT",STOCK_PHONE="com.mobis.intent.action.CONNECTIVITY_SHORTCUT";
    private final SharedPreferences store;
    private final ModeManager button;

    private ShortcutKeyBinding(Context app){store=store(app);button=new ModeManager(app);}
    private static SharedPreferences store(Context context){return context.getSharedPreferences("js_vehicle_settings",0);}

    /** Null on a head unit without the button service; settings then leave the row out. */
    static ShortcutKeyBinding open(Context context){
        try{ShortcutKeyBinding binding=new ShortcutKeyBinding(context.getApplicationContext());binding.bound();return binding;}
        catch(RuntimeException e){Log.w(ShortcutKeyReceiver.TAG,"no button service",e);}
        catch(LinkageError e){Log.w(ShortcutKeyReceiver.TAG,"no button service",e);}
        return null;
    }
    static boolean needsSecondPress(Context context){return store(context).getInt(PRESSES,1)==2;}

    private String stock(){return store.getString(STOCK,STOCK_UNSET);}
    /** Whether the button is on the dashboard now. A stock function found instead becomes the one to go back to. */
    private boolean bound(){
        String action=button.getCustomKey();
        if(ACTION.equals(action))return true;
        if(action!=null&&action.length()>0&&!action.equals(stock())&&!store.edit().putString(STOCK,action).commit())
            throw new IllegalStateException("stock function not saved");
        return false;
    }
    public int presses(){return !bound()?0:store.getInt(PRESSES,1)==2?2:1;}
    public String label(){
        int presses=presses();
        if(presses>0)return UiText.t(presses==2?"두 번 누르기":"한 번 누르기");
        String stock=stock();
        return UiText.t("꺼짐")+" · "+UiText.t(stock.equals(STOCK_PHONE)?"폰 프로젝션":stock.equals(STOCK_UNSET)?"기능 없음":"다른 순정 기능");
    }
    public boolean choose(int presses){
        try{
            boolean bound=bound(),want=presses>0;
            if(want&&!store.edit().putInt(PRESSES,presses).commit())return false;
            if(bound==want)return true;
            button.setCustomKey(want?ACTION:stock());
            boolean changed=bound()==want;
            Log.i(ShortcutKeyReceiver.TAG,"presses "+presses+" changed "+changed);
            return changed;
        }catch(RuntimeException e){Log.w(ShortcutKeyReceiver.TAG,"button not changed",e);return false;}
    }
}
