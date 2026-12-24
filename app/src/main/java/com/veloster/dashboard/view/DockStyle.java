package com.veloster.dashboard.view;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

/**
 * Left dock of the Glass Dock and Auto Rail themes, new engine only. Proportions were measured on
 * the real CarPlay and Android Auto screens; every glyph is drawn here and stands for a page of
 * this app.
 */
final class DockStyle {
    static final int PLAIN=0,APP_TILES=1,ROUND_ICONS=2;
    private static final float TILE=48,TILE_CORNER=11,DISC=48,RING=55;

    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF(0,0,0,0);
    private final Shader[] tiles=new Shader[2*(DashboardPage.BACK+1)];

    static int of(ThemeSpec theme){
        if(theme==null||!WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)||!theme.shell().left()||!theme.shell().dock())return PLAIN;
        return WidgetThemeBridge.glassDock(theme)?APP_TILES:WidgetThemeBridge.autoRail(theme)?ROUND_ICONS:PLAIN;
    }
    private static boolean dark(ThemeSpec theme){return ((theme.textPrimary>>8)&255)>127;}

    /** Current page: neither original marks it, so a slim bar at the dock edge does. It slides with the page change. */
    void marker(Canvas c,ThemeSpec theme,float y,float height){
        DashboardPage.Bounds dock=DashboardPage.leftMenuBounds(theme);
        boolean tiles=of(theme)==APP_TILES;
        float x=dock.x+(tiles?5:1),length=22,top=y+(height-length)/2;
        fill(tiles?theme.textPrimary:theme.accent);box.set(x,top,x+4,top+length);c.drawRoundRect(box,2,2,ink);
    }

    void button(Canvas c,ThemeSpec theme,int id,DashboardPage.Bounds b,boolean on,boolean sliding,InteractionFeedback feedback){
        float x=b.x+b.width/2,y=b.y+b.height/2;
        boolean round=of(theme)==ROUND_ICONS,dark=dark(theme);
        if(on&&!sliding)marker(c,theme,b.y,b.height);
        float press=feedback!=null&&feedback.active?feedback.press:0,scale=(1-.08f*press)*Math.min(1,b.height/58f);
        c.save();c.translate(x,y);c.scale(scale,scale);
        if(id==DashboardPage.BACK){if(round)launcher(c,theme.textPrimary);else home(c,theme.textPrimary);}
        else if(round){
            fill(0xff2b2e2d);c.drawCircle(0,0,RING/2,ink);
            boolean filled=id==DashboardPage.SETTINGS;
            fill(filled?0xff1a73e8:0xffffffff);c.drawCircle(0,0,DISC/2,ink);
            glyph(c,id,filled?0xffffffff:color(id),filled?0xff1a73e8:0xffffffff);
        }else{
            float half=TILE/2;
            c.translate(-half,-half);
            ink.setStyle(Paint.Style.FILL);ink.setColor(0xffffffff);ink.setShader(tile(id,dark));box.set(0,0,TILE,TILE);
            c.drawRoundRect(box,TILE_CORNER,TILE_CORNER,ink);
            stroke(dark?0x40ffffff:0x4dffffff,1);box.set(.5f,.5f,TILE-.5f,TILE-.5f);c.drawRoundRect(box,TILE_CORNER-.5f,TILE_CORNER-.5f,ink);
            c.translate(half,half);
            glyph(c,id,dark?bright(id):0xffffffff,dark?0xff1c1c1e:tileBottom(id));
        }
        if(press>0){fill(Math.round(60*press)<<24);if(round)c.drawCircle(0,0,DISC/2,ink);else{box.set(-TILE/2,-TILE/2,TILE/2,TILE/2);c.drawRoundRect(box,TILE_CORNER,TILE_CORNER,ink);}}
        c.restore();
    }

    private void home(Canvas c,int color){stroke(color,3);box.set(-12.5f,-12.5f,12.5f,12.5f);c.drawRoundRect(box,6,6,ink);}
    private void launcher(Canvas c,int color){fill(color);for(int row=-1;row<2;row++)for(int col=-1;col<2;col++)c.drawCircle(col*10,row*10,3.4f,ink);}

    /** Page symbols in a 28 px box around the origin. */
    private void glyph(Canvas c,int id,int color,int hole){
        switch(id){
        case DashboardPage.PERFORMANCE:
            fill(color);c.drawCircle(0,2,11.5f,ink);rect(c,-3.5f,-14,3.5f,-11,1.5f);rect(c,-1.5f,-12,1.5f,-8,0);
            stroke(color,3);c.drawLine(9,-8.5f,11,-10.5f,ink);
            stroke(hole,2.6f);c.drawLine(0,2,0,-5,ink);c.drawLine(0,2,4.6f,4.6f,ink);break;
        case DashboardPage.OVERVIEW:
            fill(color);rect(c,-12,-12,-1.5f,-1.5f,3);rect(c,1.5f,-12,12,-1.5f,3);rect(c,-12,1.5f,-1.5f,12,3);rect(c,1.5f,1.5f,12,12,3);break;
        case DashboardPage.F1:
            fill(color);rect(c,-12,-13,-9.4f,14,1.3f);
            for(int row=0;row<3;row++)for(int col=0;col<4;col++)if((row+col)%2==0)rect(c,-9.4f+5.4f*col,-12+5.4f*row,-4+5.4f*col,-6.6f+5.4f*row,0);
            stroke(color,1.4f);box.set(-9.4f,-12,12.2f,4.2f);c.drawRect(box.left,box.top,box.right,box.bottom,ink);break;
        case DashboardPage.GAUGES:
            stroke(color,4);box.set(-11.5f,-9.5f,11.5f,13.5f);c.drawArc(box,150,240,false,ink);
            stroke(color,3);c.drawLine(0,2,5.5f,-4.5f,ink);fill(color);c.drawCircle(0,2,3,ink);break;
        case DashboardPage.GRAPHS:
            fill(color);rect(c,-12,3,-7,12,1.5f);rect(c,-5.2f,-2,-.2f,12,1.5f);rect(c,1.6f,-7,6.6f,12,1.5f);rect(c,8.4f,-12,13.4f,12,1.5f);break;
        default:
            stroke(color,5);for(int n=0;n<4;n++){double a=Math.PI*n/4;float dx=(float)Math.cos(a)*12.4f,dy=(float)Math.sin(a)*12.4f;c.drawLine(-dx,-dy,dx,dy,ink);}
            fill(color);c.drawCircle(0,0,9.6f,ink);fill(hole);c.drawCircle(0,0,4,ink);
        }
    }
    private void rect(Canvas c,float l,float t,float r,float b,float radius){if(radius<=0){c.drawRect(l,t,r,b,ink);return;}box.set(l,t,r,b);c.drawRoundRect(box,radius,radius,ink);}
    private void fill(int color){ink.setShader(null);ink.setStyle(Paint.Style.FILL);ink.setColor(color);}
    private void stroke(int color,float width){ink.setShader(null);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(width);ink.setColor(color);}

    private Shader tile(int id,boolean dark){
        int slot=id*2+(dark?1:0);
        if(tiles[slot]==null)tiles[slot]=new LinearGradient(0,0,0,TILE,dark?0xff37373a:tileTop(id),dark?0xff121214:tileBottom(id),Shader.TileMode.CLAMP);
        return tiles[slot];
    }
    private static int tileTop(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xffffa63d;case DashboardPage.OVERVIEW:return 0xff4cb2ff;
            case DashboardPage.F1:return 0xff5b5d64;case DashboardPage.GAUGES:return 0xff62e36f;
            case DashboardPage.GRAPHS:return 0xffb66be8;default:return 0xffb4b6bc;}
    }
    private static int tileBottom(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xfff5760a;case DashboardPage.OVERVIEW:return 0xff0a6cf5;
            case DashboardPage.F1:return 0xff1c1c1e;case DashboardPage.GAUGES:return 0xff1fb63c;
            case DashboardPage.GRAPHS:return 0xff8030b8;default:return 0xff7a7c83;}
    }
    /** Glyph colours on the dark tiles. */
    private static int bright(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xffff9f0a;case DashboardPage.OVERVIEW:return 0xff3b9cff;
            case DashboardPage.F1:return 0xffffffff;case DashboardPage.GAUGES:return 0xff34d158;
            case DashboardPage.GRAPHS:return 0xffc46bf5;default:return 0xffd8d8dc;}
    }
    /** Glyph colours on the white discs. */
    private static int color(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xffea4335;case DashboardPage.OVERVIEW:return 0xff1a73e8;
            case DashboardPage.F1:return 0xff202124;case DashboardPage.GAUGES:return 0xff1e8e3e;default:return 0xfff29900;}
    }
}
