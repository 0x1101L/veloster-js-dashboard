package com.veloster.dashboard.view.glass;

import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

/**
 * Where the parts of the Glass Dock design sit on one display shape. Each part (car, friction circle, graph, cards, trace) is drawn once,
 * in the place it has on the 800 by 480 screen; the wide screen moves the same parts apart. Both frames are 480 high, so sizes never change.
 */
public final class GlassFrame {
    /** The JS display. */
    public static final GlassFrame NARROW=new GlassFrame(false,800);
    /** Displays of 8:3 such as 1920 by 720: the car stays on the left, the middle panel slides, the cards stay on the right. */
    public static final GlassFrame WIDE=new GlassFrame(true,1280);

    public final boolean wide;
    final float width;
    /** Distance the right column moves from its place on the narrow screen. */
    final float column;
    /** Middle of the page area beside the dock. */
    final float centre;
    /** Distance the sliding panel moves. */
    final float panel;
    final float dotsX,dotsY;
    /** The media card reaches the bottom where no page dots are below it. */
    final float mediaExtra;
    final int gaugeColumns;
    final float gaugeW,gaugeStepX,gaugeH,gaugeStepY,gaugeCentre,gaugeRadius,gaugeStroke,gaugeText;
    private final int[][] apps;
    private final int appColumns;
    private final float appX,appStep;
    private GlassFrame(boolean wide,float width){
        this.wide=wide;this.width=width;column=width-800;centre=width/2+40;panel=wide?470:0;
        dotsX=wide?774:440;dotsY=wide?459:465;mediaExtra=wide?21:0;
        gaugeColumns=wide?6:3;gaugeW=wide?190.8f:229.6f;gaugeStepX=wide?198.84f:237.7f;gaugeH=wide?229:218;gaugeStepY=wide?237:226;
        gaugeCentre=wide?104:98;gaugeRadius=wide?71:74;gaugeStroke=wide?12:13;gaugeText=wide?38:42;
        int[][] two=GlassPages.APPS;
        if(wide){
            int[] all=new int[two[0].length+two[1].length];
            System.arraycopy(two[0],0,all,0,two[0].length);System.arraycopy(two[1],0,all,two[0].length,two[1].length);
            apps=new int[][]{all};
        }else apps=two;
        appColumns=wide?7:4;appX=wide?185:178;appStep=wide?165:175;
    }
    /** The frame for a display in pixels, or null where the shared shell is used. */
    public static GlassFrame of(ThemeSpec theme,float width,float height){
        if(theme==null||height<=0||!WidgetThemeBridge.glassDock(theme)||!theme.shell().left())return null;
        return DashboardPage.wideGlass(theme,width,height)?WIDE:Math.abs(width*480/height-800)<1?NARROW:null;
    }

    int gauges(){return 2*gaugeColumns;}
    int gaugeAt(float x,float y){
        x-=88;y-=GlassPages.TOP;
        if(x<0||y<0)return -1;
        int col=(int)(x/gaugeStepX),row=(int)(y/gaugeStepY);
        return col>=gaugeColumns||row>1||x-col*gaugeStepX>gaugeW||y-row*gaugeStepY>gaugeH?-1:row*gaugeColumns+col;
    }
    int[] apps(int page){return apps[page];}
    float appX(int i){return appX+i%appColumns*appStep;}
    float appY(int i){return i/appColumns==0?122:308;}
    int slides(int page){return page==GlassScreen.DASH?wide?2:3:page==GlassScreen.HOME?apps.length:page==GlassScreen.GAUGES?12/gauges():1;}
    /** Slide of the dashboard with the friction circle, which needs the faster pace. */
    int forces(){return 1;}
}
