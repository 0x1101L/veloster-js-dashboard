package com.veloster.dashboard.view;

import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.i18n.UiText;

/**
 * Shown when a page cannot be drawn. It uses nothing but a Paint, so no theme, picture or widget
 * that broke the page can break this one too.
 */
final class EmergencyScreen {
    private static final int[] SIGNALS={7,0,2};
    private static final String[] NAMES={"속도","RPM","냉각수 온도"},UNITS={"km/h","rpm","°C"};
    private EmergencyScreen(){}

    static void draw(Canvas c,int width,int height,Telemetry.Sample[] samples,String error){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float scale=Math.min(width/800f,height/480f),middle=width/2f;
        p.setStyle(Paint.Style.FILL);p.setColor(0xff000000);c.drawRect(0,0,width,height,p);
        p.setTextAlign(Paint.Align.CENTER);
        text(c,p,UiText.t("화면을 그리지 못했습니다"),middle,80*scale,26*scale,0xffffffff);
        for(int i=0;i<SIGNALS.length;i++){
            float x=middle+(i-1)*250*scale;
            Telemetry.Sample s=samples[SIGNALS[i]];
            text(c,p,UiText.t(NAMES[i]),x,170*scale,20*scale,0xffb0b8c0);
            text(c,p,s!=null&&s.valid?String.valueOf(Math.round(s.value)):"--",x,250*scale,64*scale,0xffffffff);
            text(c,p,UNITS[i],x,285*scale,20*scale,0xffb0b8c0);
        }
        text(c,p,UiText.t("화면을 누르면 전체 조망으로 돌아갑니다"),middle,380*scale,22*scale,0xffffffff);
        text(c,p,error,middle,430*scale,16*scale,0xffb0b8c0);
    }
    private static void text(Canvas c,Paint p,String value,float x,float y,float size,int color){
        p.setTextSize(size);p.setColor(color);c.drawText(value,x,y,p);
    }
}
