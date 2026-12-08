package com.veloster.dashboard.view.graph;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.DashboardPage.Bounds;

import com.veloster.dashboard.vehicle.js.JsGearState;

/** Three selectable time-series plots; preferences are independent of gauge cards. */
public final class GraphLayout {
    public static final int SLOTS=3;
    private final int[] signals={1,2,Telemetry.STEERING};
    private final String[] cardIds={"graph_1","graph_2","graph_3"};
    private long window=60000;
    public int signal(int slot){check(slot);return signals[slot];}
    public String cardId(int slot){check(slot);return cardIds[slot];}
    public void cardIds(String[] ids){
        if(ids==null||ids.length!=SLOTS)throw new IllegalArgumentException("graph card ids");
        java.util.HashSet<String> seen=new java.util.HashSet<String>();
        for(String id:ids)if(id==null||!id.matches("graph_[1-3]")||!seen.add(id))throw new IllegalArgumentException("graph card id");
        System.arraycopy(ids,0,cardIds,0,SLOTS);
    }
    public void signal(int slot,int signal){check(slot);if(signal<0||signal>=Telemetry.LABELS.length)throw new IllegalArgumentException("graph signal");signals[slot]=signal;}
    public long window(){return window;}
    public void window(long value){if(value!=60000&&value!=300000)throw new IllegalArgumentException("graph window");window=value;}
    private ThemeSpec theme=ThemeSpec.original();
    private Bounds area=new DashboardPage.Content(theme,"graphs").padded(theme);
    public void viewport(ThemeSpec theme,DashboardPage.Content content){this.theme=theme;area=content.padded(theme);}
    public Bounds timeButton(int i){
        float w=Math.min(area.width*.18f,0*2+50),gap=theme.layoutSpacing().gap;
        return new Bounds(area.right()-w-(1-i)*(w+gap),area.y,w,26);
    }
    public Bounds card(int slot){
        check(slot);
        int gap=theme.layoutSpacing().gap;
        float top=timeButton(0).bottom()+gap,h=(area.bottom()-top-(SLOTS-1)*gap)/SLOTS;
        return new Bounds(area.x,top+slot*(h+gap),area.width,h);
    }
    private static void check(int slot){if(slot<0||slot>=SLOTS)throw new IllegalArgumentException("graph slot");}
    public int hit(float x,float y){for(int i=0;i<SLOTS;i++)if(card(i).contains(x,y))return i;return -1;}
}
