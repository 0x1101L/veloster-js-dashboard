package com.veloster.dashboard.view.gauge;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.engine.canvas.core.*; import com.veloster.dashboard.engine.canvas.material.*; import com.veloster.dashboard.engine.canvas.style.*; import com.veloster.dashboard.engine.canvas.widget.*; import com.veloster.dashboard.engine.canvas.renderer.*; import com.veloster.dashboard.engine.canvas.screen.*; import com.veloster.dashboard.engine.canvas.tree.*; import com.veloster.dashboard.engine.canvas.layout.*;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

/** Draws six or twelve cards below the shared navigation. */
public final class JsGaugeRenderer {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private WidgetTransitionState transitions; private long transitionNowMs;
    public void setInteractionContext(WidgetInteractionController controller,long nowMs){widgetBridge.setInteractionContext(controller,nowMs);}
    public void setTransitions(WidgetTransitionState value,long nowMs){transitions=value;transitionNowMs=nowMs;}
    private final ThemeSurface surface=new ThemeSurface();
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;}
    private final Paint p=new Paint(3);
    private void text(Canvas c,String id,String kind,String instance,String s,float x,float y,float size,int color){
        String[] scopes=instance==null?new String[]{"gauges"}:new String[]{"gauges",kind,instance};
        boolean bold=theme.textElementBold(id,scopes);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GAUGE)){
            float actual=theme.textElementSize(id,size,scopes);
            com.veloster.dashboard.theme.ThemeTextMetrics.record(id,actual);
            TextWidget w=new TextWidget(x,y,id,s,actual).withLayout(Paint.Align.CENTER,bold,0,widgetBridge.fontFor(theme,resources,id,bold,scopes));
            widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawText(c,w,widgetBridge.textStyle(theme,color),widgetBridge.paint());
            return;
        }
        p.setStyle(Paint.Style.FILL);p.setColor(color);
        p.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,scopes));
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(theme.textElementSize(id,size,scopes));
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,p.getTextSize());c.drawText(s,x,y,p);
    }
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setColor(color);p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);}
    public static float min(int i,String u){return "G".equals(u)?-2:"°C".equals(u)?-40:i==Telemetry.STEERING?-540:i==Telemetry.YAW_RATE?-60:0;}
    public static float max(int i,String u){
        if(Telemetry.onOff(i))return 1;
        if(i==Telemetry.ODOMETER)return 300000;if(i==Telemetry.YAW_RATE)return 60;
        if(i==Telemetry.ELSD)return 6553.5f;
        if(i==Telemetry.BAT_VOLTAGE)return 18;if(i==Telemetry.STEERING_SPEED)return 1020;
        if("psi".equals(u))return 60;
        if("rpm".equals(u))return 8000;if("km/h".equals(u))return 300;if("%".equals(u))return 100;
        if("°C".equals(u))return 160;if("G".equals(u))return 2;if("PS".equals(u)||"hp".equals(u))return 350;
        if("Nm".equals(u)||"N·m".equals(u))return 500;if("kPa".equals(u))return 250;
        if("bar".equals(u))return i==10?100:2.5f;if(i==Telemetry.STEERING)return 540;
        return i==8?6:100;
    }
    private static String axis(float value){return String.format(Locale.US,value==(int)value?"%.0f":"%.1f",value);}
    public void draw(Canvas c,Telemetry data,long now,GaugeLayout layout){
        Bounds toggle=layout.toggle();
        int toggleColor=theme.gaugeToggleFill();
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GAUGE)){
            widgetBridge.updateBackdrop(resources,theme,SurfaceRole.CONTROL_BUTTON,0,0,1);
            widgetBridge.drawBoxInteractive(c,theme,SurfaceRole.CONTROL_BUTTON,new BoxWidget(toggle.x,toggle.y,toggle.width,toggle.height),widgetBridge.boxStyle(theme,SurfaceRole.CONTROL_BUTTON,toggleColor,theme.stroke,-1,1),"gauge.toggle");
        }else if(!surface.draw(c,theme,SurfaceRole.CONTROL_BUTTON,toggle.x,toggle.y,toggle.width,toggle.height,toggleColor,theme.stroke)){
            p.setColor(toggleColor);
            surface.roundRect(c,theme,new RectF(toggle.x,toggle.y,toggle.right(),toggle.bottom()),5,5,p);
        }
        text(c,"gauges.hint",null,null,UiText.t("게이지를 길게 눌러 항목 · 모양 · 위치 편집"),(layout.left(0)+toggle.x)/2,toggle.atY(.68f),13,theme.textSecondary);
        text(c,"gauges.toggle",null,null,layout.dense()?UiText.t("3 × 2 보기"):UiText.t("4 × 3 보기"),toggle.atX(.5f),toggle.atY(.68f),14,theme.accent);
        Telemetry.Sample[] samples=data.snapshot(now);
        for(int slot=0;slot<layout.count();slot++){
            int i=layout.signal(slot),style=layout.style(slot);Telemetry.Sample s=samples[i];
            String instance="gauges.instance."+layout.cardId(slot);
            String kind="gauges.kind."+(style==0?"round":style==1?"bar":"digital");
            String u=Telemetry.UNITS[i];
            Bounds card=layout.card(slot);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GAUGE)){
                widgetBridge.updateBackdrop(resources,theme,SurfaceRole.DATA_CARD,0,0,1);
                widgetBridge.drawBoxInteractive(c,theme,SurfaceRole.DATA_CARD,new BoxWidget(card.x,card.y,card.width,card.height),widgetBridge.boxStyle(theme,SurfaceRole.DATA_CARD,ThemePalette.panel(theme,0xff101920),ThemePalette.stroke(theme,0xff293943),-1,1),"gauge.card."+slot);
            }else surface.panelWithLegacy(c,theme,p,card.x,card.y,card.width,card.height,
                ThemePalette.panel(theme,0xff101920),ThemePalette.stroke(theme,0xff293943));
            Bounds inner=card.inset(0);
            int cardSave=c.save();c.clipRect(card.x,card.y,card.right(),card.bottom());
            // A dial spans 11..184 with its title and unit; the legacy 170 clips both on short cards.
            boolean fitted=WidgetEngineFlags.isEnabled(WidgetEngineFlags.GAUGE);
            float scale=Math.min(inner.width/232,inner.height/(fitted?186:170));
            if(scale<=0){c.restoreToCount(cardSave);continue;}
            c.translate(inner.atX(.5f)-126*scale,inner.atY(.5f)-(fitted?98:95)*scale);c.scale(scale,scale);
            float l=0,t=0,cx=126;
            boolean ok=s.valid&&!Float.isNaN(s.value)&&!Float.isInfinite(s.value);
            String title=UiText.t(Telemetry.LABELS[i]);
            text(c,instance+".title",kind,instance,title,cx,t+25,17,ThemePalette.accent(theme,0xffa4d9ef));
            float displayed=Telemetry.displayValue(i,s.value);
            String value=(ok||(i!=8&&s.hasDisplayValue()))?(i==8?JsGearState.valueLabel((int)s.value):(Telemetry.jsTenthSignal(i)?Telemetry.jsTenth(displayed,i==11||i==12):String.format(Locale.US,"rpm".equals(u)||"km/h".equals(u)?"%.0f":"G".equals(u)?"%+.2f":i==Telemetry.STEERING?"%+.1f":"%.1f",displayed))):"—";
            float lo=min(i,u),hi=max(i,u),f=ok?Math.max(0,Math.min(1,(displayed-lo)/(hi-lo))):0;
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GAUGE)){
                if(style!=2){
                    String status=ok?"normal":s.seen?"stale":"missing";
                    GaugeStyle gs=widgetBridge.gaugeStyle(theme,ThemePalette.stroke(theme,0xff293943),ThemePalette.accent(theme,0xffa4d9ef),ThemePalette.primary(theme,0xffe1edf2),ThemePalette.secondary(theme,0xff8299a4),style==0?5:12,style==0?GaugeStyle.ARC:GaugeStyle.LINEAR).withDialDecorations(style==0,style==0).withShowText(false);
                    gs=gs.withZeroFraction(WidgetThemeBridge.centerFraction(lo,hi));
                    float graphicValue=transitions==null?displayed:transitions.dampGauge(slot,displayed,ok,transitionNowMs);
                    GaugeWidget gauge=new GaugeWidget(style==0?45:0,style==0?30:0,style==0?162:252,style==0?162:190,graphicValue,lo,hi,"",status).withFormattedValue(value);
                    widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawGauge(c,gauge,gs,widgetBridge.paint());
                }
                text(c,instance+".value",kind,instance,value,cx,style==0?t+163:t+103,style==0?29:48,ThemePalette.primary(theme,0xffe1edf2));
                text(c,instance+".unit",kind,instance,u,cx,style==0?t+181:t+129,style==0?12:17,ThemePalette.secondary(theme,0xff8299a4));
                float axisX=value.length()>5?80:69;
                if(style!=2){text(c,instance+".axis.min",kind,instance,axis(lo),style==0?cx-axisX:l+25,style==0?t+155:t+178,10,ThemePalette.secondary(theme,0xff8299a4));text(c,instance+".axis.max",kind,instance,axis(hi),style==0?cx+axisX:l+226,style==0?t+155:t+178,10,ThemePalette.secondary(theme,0xff8299a4));}
            }else if(style==0){
                float cy=t+107,r=63;
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(ThemePalette.stroke(theme,0xff293943));RectF arc=new RectF(cx-r,cy-r,cx+r,cy+r);c.drawArc(arc,150,240,false,p);
                if(ok){p.setColor(ThemePalette.accent(theme,0xffa4d9ef));c.drawArc(arc,150,240*f,false,p);}
                for(int tick=0;tick<=8;tick++){double a=Math.toRadians(150+30*tick);line(c,cx+(float)Math.cos(a)*54,cy+(float)Math.sin(a)*54,cx+(float)Math.cos(a)*60,cy+(float)Math.sin(a)*60,ThemePalette.secondary(theme,0xff8299a4),1);}
                if(ok){double a=Math.toRadians(150+240*f);line(c,cx,cy,cx+(float)Math.cos(a)*48,cy+(float)Math.sin(a)*48,ThemePalette.primary(theme,0xffe1edf2),2);p.setStyle(Paint.Style.FILL);p.setColor(ThemePalette.accent(theme,0xffa4d9ef));c.drawCircle(cx,cy,4,p);}
                text(c,instance+".axis.min",kind,instance,axis(lo),cx-69,t+155,10,ThemePalette.secondary(theme,0xff8299a4));text(c,instance+".axis.max",kind,instance,axis(hi),cx+69,t+155,10,ThemePalette.secondary(theme,0xff8299a4));
                text(c,instance+".value",kind,instance,value,cx,t+163,29,ThemePalette.primary(theme,0xffe1edf2));text(c,instance+".unit",kind,instance,u,cx,t+181,12,ThemePalette.secondary(theme,0xff8299a4));
            }else{
                text(c,instance+".value",kind,instance,value,cx,t+103,48,ThemePalette.primary(theme,0xffe1edf2));text(c,instance+".unit",kind,instance,u,cx,t+129,17,ThemePalette.secondary(theme,0xff8299a4));
                if(style==1){p.setColor(ThemePalette.stroke(theme,0xff293943));c.drawRect(l+20,t+147,l+232,t+159,p);if(ok){p.setColor(ThemePalette.accent(theme,0xffa4d9ef));c.drawRect(l+20,t+147,l+20+212*f,t+159,p);}text(c,instance+".axis.min",kind,instance,axis(lo),l+25,t+178,11,ThemePalette.secondary(theme,0xff8299a4));text(c,instance+".axis.max",kind,instance,axis(hi),l+226,t+178,11,ThemePalette.secondary(theme,0xff8299a4));}
            }
            c.restoreToCount(cardSave);
        }
    }
}
