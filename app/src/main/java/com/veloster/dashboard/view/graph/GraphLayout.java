package com.veloster.dashboard.view.graph;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.DashboardPage.Bounds;

import com.veloster.dashboard.vehicle.js.JsGearState;

/** Three selectable time-series plots; preferences are independent of gauge cards. */
public final class GraphLayout {
    public static final int SLOTS=3;
    /** The Glass Dock design lists six signals beside one large graph. */
    public static final int GLASS_SLOTS=6;
    private static final int[] DEFAULT_SIGNALS={1,2,Telemetry.STEERING},GLASS_SIGNALS={2,Telemetry.INTAKE,Telemetry.BOOST,Telemetry.STEERING,9,Telemetry.BAT_VOLTAGE};
    private int[] signals=DEFAULT_SIGNALS.clone();
    private String[] cardIds=ids(SLOTS);
    private static String[] ids(int count){String[] ids=new String[count];for(int i=0;i<count;i++)ids[i]="graph_"+(i+1);return ids;}
    public int count(){return signals.length;}
    /** Back to the starting layout of one of the two designs; saved choices are read afterwards. */
    void design(boolean glass){signals=(glass?GLASS_SIGNALS:DEFAULT_SIGNALS).clone();cardIds=ids(signals.length);window=glass?300000:60000;}
    private long window=60000;
    public int signal(int slot){check(slot);return signals[slot];}
    public String cardId(int slot){check(slot);return cardIds[slot];}
    public void cardIds(String[] ids){
        if(ids==null||ids.length!=count())throw new IllegalArgumentException("graph card ids");
        java.util.HashSet<String> seen=new java.util.HashSet<String>();
        for(String id:ids)if(id==null||!id.matches("graph_[1-"+count()+"]")||!seen.add(id))throw new IllegalArgumentException("graph card id");
        System.arraycopy(ids,0,cardIds,0,count());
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
    private void check(int slot){if(slot<0||slot>=count())throw new IllegalArgumentException("graph slot");}
    public int hit(float x,float y){for(int i=0;i<SLOTS;i++)if(card(i).contains(x,y))return i;return -1;}
}
