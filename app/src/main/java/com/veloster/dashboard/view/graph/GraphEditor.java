package com.veloster.dashboard.view.graph;

import com.veloster.dashboard.vehicle.*;

import android.app.Activity;
import android.content.SharedPreferences;

/** Local graph selection and time window only; no vehicle setting commands. */
public final class GraphEditor {
    private final GraphLayout layout;
    private final Activity activity;
    private SharedPreferences prefs;
    private boolean glass;
    private final Runnable changed;
    public GraphEditor(Activity a,GraphLayout l,Runnable invalidate){
        activity=a;layout=l;changed=invalidate;load();
    }
    /** The Glass Dock design keeps its own selection, so neither design changes the other. */
    public void use(boolean value){if(glass!=value){glass=value;layout.design(value);load();}}
    private void load(){
        prefs=activity.getSharedPreferences(glass?"nmode_vehicle_graphs_glass":"nmode_vehicle_graphs",0);
        try{layout.window(prefs.getInt("window",(int)layout.window()));}catch(IllegalArgumentException e){}catch(ClassCastException e){}
        String[] ids=new String[layout.count()];
        try{for(int i=0;i<layout.count();i++)ids[i]=prefs.getString("card_id_"+i,layout.cardId(i));layout.cardIds(ids);}
        catch(IllegalArgumentException e){}catch(ClassCastException e){}
        for(int i=0;i<layout.count();i++)try{layout.signal(i,prefs.getInt("signal_"+i,layout.signal(i)));}catch(IllegalArgumentException e){}catch(ClassCastException e){}
    }
    public void save(){SharedPreferences.Editor e=prefs.edit().putInt("window",(int)layout.window());for(int i=0;i<layout.count();i++){e.putInt("signal_"+i,layout.signal(i));e.putString("card_id_"+i,layout.cardId(i));}e.apply();changed.run();}
    public void dismiss(){}
    public void window(long value){layout.window(value);save();}
}
