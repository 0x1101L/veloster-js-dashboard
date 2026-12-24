package com.veloster.dashboard.view;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

/**
 * Left dock of the two homage themes, new engine only. Liquid Glass follows CarPlay: colour app
 * tiles on a floating glass dock. Material Auto follows Android Auto: round buttons on a rail that
 * has no surface of its own.
 */
final class DockStyle {
    static final int PLAIN=0,CARPLAY=1,ANDROID_AUTO=2;
    private static final float TILE=.78f,TILE_CORNER=.46f,PLATTER_CORNER=.29f,CIRCLE=.94f,ICON=.94f;

    private final MenuIcons icons;
    private final ThemeSurface surface;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF(0,0,0,0);
    private final Shader[] tiles=new Shader[DashboardPage.BACK+1];
    private float tileSize;

    DockStyle(MenuIcons icons,ThemeSurface surface){this.icons=icons;this.surface=surface;}

    static int of(ThemeSpec theme){
        if(theme==null||!WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)||!theme.shell().left()||!theme.shell().dock())return PLAIN;
        if(WidgetThemeBridge.carPlay(theme))return CARPLAY;
        return WidgetThemeBridge.androidAuto(theme)?ANDROID_AUTO:PLAIN;
    }

    /** Selected-page marker; the same shape slides between buttons and rests behind the active one. */
    void marker(Canvas c,ThemeSpec theme,WidgetThemeBridge bridge,float x,float y,float w,float h){
        float side=Math.min(w,h)*(of(theme)==ANDROID_AUTO?CIRCLE:1),left=x+(w-side)/2,top=y+(h-side)/2;
        boolean round=of(theme)==ANDROID_AUTO;
        bridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(left,top,side,side),
            WidgetStyle.of(round?theme.accent:0x33000000|(theme.accent&0xffffff),0,theme.accent,round?side/2:side*PLATTER_CORNER,0),bridge.paint());
    }

    void button(Canvas c,ThemeSpec theme,WidgetThemeBridge bridge,int id,DashboardPage.Bounds b,boolean on,boolean sliding,InteractionFeedback feedback){
        boolean round=of(theme)==ANDROID_AUTO,back=id==DashboardPage.BACK;
        float x=b.x+b.width/2,y=b.y+b.height/2,cell=Math.min(b.width,b.height);
        if(on&&!sliding)marker(c,theme,bridge,b.x,b.y,b.width,b.height);
        int ink=theme.textPrimary;
        if(round){
            if(on&&!sliding)ink=WidgetThemeBridge.readableInk(theme.accent,theme.background,theme.textPrimary);
            else if(!on&&!back){fill.setShader(null);fill.setColor(theme.panelRaised);c.drawCircle(x,y,cell*CIRCLE/2,fill);}
        }else if(!back){
            float side=cell*TILE;
            c.save();c.translate(x-side/2,y-side/2);
            fill.setColor(0xffffffff);fill.setShader(tile(id,side));box.set(0,0,side,side);
            surface.roundRect(c,theme,box,side*TILE_CORNER,side*TILE_CORNER,fill);
            c.restore();
            ink=0xffffffff;
        }
        if(feedback!=null&&feedback.active){
            float side=round?cell*CIRCLE:back?cell:cell*TILE;
            bridge.engineForMaterialName("flat").drawBoxWithFeedback(c,new BoxWidget(x-side/2,y-side/2,side,side),
                WidgetStyle.of((Math.round(255*.2f*feedback.press)<<24)|(round||back?theme.textPrimary&0xffffff:0),0,theme.accent,round?side/2:side*TILE_CORNER,0),bridge.paint(),feedback);
        }
        icons.draw(c,id,x,y,ink,ICON);
    }

    private Shader tile(int id,float side){
        if(side!=tileSize){java.util.Arrays.fill(tiles,null);tileSize=side;}
        if(tiles[id]==null)tiles[id]=new LinearGradient(0,0,0,side,top(id),bottom(id),Shader.TileMode.CLAMP);
        return tiles[id];
    }
    private static int top(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xffff8a3d;case DashboardPage.OVERVIEW:return 0xff3d9bff;
            case DashboardPage.F1:return 0xff55575e;case DashboardPage.GAUGES:return 0xff3cc463;
            case DashboardPage.GRAPHS:return 0xff8f7dff;default:return 0xff9a9ea8;}
    }
    private static int bottom(int id){
        switch(id){case DashboardPage.PERFORMANCE:return 0xffe8500a;case DashboardPage.OVERVIEW:return 0xff0a62e6;
            case DashboardPage.F1:return 0xff1d1e22;case DashboardPage.GAUGES:return 0xff138a3a;
            case DashboardPage.GRAPHS:return 0xff5b45d6;default:return 0xff666a74;}
    }
}
