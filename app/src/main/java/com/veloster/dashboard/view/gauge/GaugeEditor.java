package com.veloster.dashboard.view.gauge;

import com.veloster.dashboard.vehicle.*;
import android.app.Activity;
import android.content.SharedPreferences;

/** Local display customization only. Uses the same card geometry as JsGaugeRenderer. */
public final class GaugeEditor {
    private final Activity activity;
    private final GaugeLayout layout;
    private final Runnable invalidate;
    private SharedPreferences prefs;
    private boolean glass;
    public GaugeEditor(Activity a,GaugeLayout l,Runnable changed){
        activity=a;layout=l;invalidate=changed;load();
    }
    /** The Glass Dock design keeps its own selection, so neither design changes the other. */
    public void use(boolean value){if(glass!=value){glass=value;layout.design(value);load();}}
    private void load(){
        prefs=activity.getSharedPreferences(glass?"nmode_vehicle_gauges_glass":"nmode_vehicle_gauges",0);
        try{layout.dense(prefs.getInt("dense",glass?1:0)==1);}catch(ClassCastException e){/* Keep default grid. */}
        String[] ids=new String[GaugeLayout.SLOTS];
        try{for(int i=0;i<GaugeLayout.SLOTS;i++)ids[i]=prefs.getString("card_id_"+i,layout.cardId(i));layout.cardIds(ids);}
        catch(IllegalArgumentException e){/* Retain default identities for malformed or duplicate IDs. */}
        catch(ClassCastException e){/* Retain default identities for incompatible preferences. */}
        for(int i=0;i<GaugeLayout.SLOTS;i++){
            try{layout.set(i,prefs.getInt("signal_"+i,layout.signal(i)),prefs.getInt("style_"+i,layout.style(i)));}
            catch(IllegalArgumentException e){/* Corrupt selection: retain this slot's default. */}
            catch(ClassCastException e){/* Preferences from an incompatible version. */}
        }
    }
    public int hit(float x,float y){return layout.hit(x,y);}
    public void dismiss(){}
    public void toggleGrid(){layout.dense(!layout.dense());save();}
    public void save(){SharedPreferences.Editor e=prefs.edit();e.putInt("dense",layout.dense()?1:0);for(int i=0;i<GaugeLayout.SLOTS;i++){e.putInt("signal_"+i,layout.signal(i));e.putInt("style_"+i,layout.style(i));e.putString("card_id_"+i,layout.cardId(i));}e.apply();invalidate.run();}
}
