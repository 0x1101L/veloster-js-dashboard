package com.veloster.dashboard.view.performance;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.engine.canvas.core.WidgetTransitionState;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.util.Locale;

/** Reference-inspired layout. Draws only existing received Telemetry samples; no new decoding. */
public final class JsPerformanceRenderer {
    private final ThemeSurface surface=new ThemeSurface();
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private WidgetTransitionState transitions; private long transitionNowMs;
    public void setTransitions(WidgetTransitionState value,long nowMs){transitions=value;transitionNowMs=nowMs;}
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;}
    private Bounds area;
    // Anchors retain the relative position of each instrument in the original design.
    private float x(float anchor){return area.atX((anchor-14)/772f);}
    private float y(float anchor){return area.atY((anchor-60)/406f);}
    private float w(float span){return area.width*span/772f;}
    private float h(float span){return area.height*span/406f;}
    private float uniform(float span){return Math.min(w(span),h(span));}
    private RectF rect(float l,float t,float r,float b){return new RectF(x(l),y(t),x(r),y(b));}
    private void circle(Canvas c,float cx,float cy,float radius){c.drawCircle(x(cx),y(cy),uniform(radius),p);}
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Telemetry.Sample[] samples;
    private boolean pd,js,jsn,supported;
    public void profile(boolean isPd,boolean isJs,boolean isJsn,boolean isSupported){pd=isPd;js=isJs;jsn=isJsn;supported=isSupported;}
    private String vehicleName(){return pd?"i30 N Line":js?"Veloster (WIP)":jsn?"VELOSTER N":supported?"Dashboard":"UNSUPPORTED";}
    private boolean valid(int i){return samples[i].valid&&!Float.isNaN(samples[i].value)&&!Float.isInfinite(samples[i].value);}
    private float number(int i){return Telemetry.displayValue(i,samples[i].value);}
    private String value(int i,String format){if(!samples[i].hasDisplayValue())return "—";return Telemetry.jsTenthSignal(i)?Telemetry.jsTenth(number(i),i==11||i==12):String.format(Locale.US,format,number(i));}
    private float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    private void textItem(Canvas c,String id,String value,float x,float y,float size,int color,Paint.Align align,boolean ignored){
        boolean bold=theme.textElementBold(id,"performance");
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(align);
        p.setTextSize(theme.textElementSize(id,size,"performance"));
        p.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"performance"));
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,p.getTextSize());
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)) {
            widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawText(c,
                    new TextWidget(x(x),y(y),id,value,p.getTextSize()).withLayout(align,false,0,p.getTypeface()),
                    widgetBridge.textStyle(theme,color),widgetBridge.paint());
        } else c.drawText(value,x(x),y(y),p);
    }
    private void fitItem(Canvas c,String id,String value,float x,float y,float size,float width,int color,Paint.Align align){
        boolean bold=theme.textElementBold(id,"performance");
        p.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"performance"));
        size=theme.textElementSize(id,size,"performance");p.setTextSize(size);
        float measured=ThemeSurface.readoutWidth(p,value,ThemeSurface.performanceReadoutFormat(id,true));width=w(width);
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(align);
        p.setTextSize(measured>width?size*width/measured:size);com.veloster.dashboard.theme.ThemeTextMetrics.record(id,p.getTextSize());
        drawPreparedText(c,id,value,x(x),y(y),color,align);
    }
    private void drawPreparedText(Canvas c,String id,String value,float px,float py,int color,Paint.Align align){
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE))
            widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawText(c,
                    new TextWidget(px,py,id,value,p.getTextSize()).withLayout(align,false,0,p.getTypeface()),
                    widgetBridge.textStyle(theme,color),widgetBridge.paint());
        else c.drawText(value,px,py,p);
    }
    private void pairItem(Canvas c,String firstId,String first,String secondId,String second,float ax,float ay,float base,float available,int color,Paint.Align align){
        boolean firstBold=theme.textElementBold(firstId,"performance"),secondBold=theme.textElementBold(secondId,"performance");
        Typeface firstFace=resources==null?(firstBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(firstId,"performance");
        Typeface secondFace=resources==null?(secondBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(secondId,"performance");
        float firstSize=theme.textElementSize(firstId,base,"performance"),secondSize=theme.textElementSize(secondId,base,"performance");
        p.setTypeface(firstFace);p.setTextSize(firstSize);float firstWidth=p.measureText(first);
        float reserved=ThemeSurface.readoutWidth(p,first,ThemeSurface.performanceReadoutFormat(firstId,true));
        p.setTypeface(secondFace);p.setTextSize(secondSize);float secondWidth=p.measureText(second);
        float fit=Math.min(1f,Math.max(0,w(available))/Math.max(1f,reserved+secondWidth));
        float start=x(ax)-(align==Paint.Align.CENTER?(firstWidth+secondWidth)*fit/2:align==Paint.Align.RIGHT?(firstWidth+secondWidth)*fit:0);
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(firstFace);p.setTextSize(firstSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(firstId,p.getTextSize());drawPreparedText(c,firstId,first,start,y(ay),color,Paint.Align.LEFT);
        p.setTypeface(secondFace);p.setTextSize(secondSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(secondId,p.getTextSize());drawPreparedText(c,secondId,second,start+firstWidth*fit,y(ay),color,Paint.Align.LEFT);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int color,float width){p.setColor(color);p.setStrokeWidth(width);c.drawLine(x(x),y(y),x(x2),y(y2),p);}
    private void box(Canvas c,float l,float t,float r,float b){
        l=x(l);t=y(t);r=x(r);b=y(b);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)) {
            ThemeSpec.SurfaceRole role=ThemeSpec.SurfaceRole.DATA_CARD;
            widgetBridge.updateBackdrop(resources,theme,role,0,0,1);
            widgetBridge.engineFor(theme,role).drawBox(c,new BoxWidget(l,t,r-l,b-t),
                    widgetBridge.boxStyle(theme,role,ThemePalette.panel(theme,0xff10212b),
                            ThemePalette.stroke(theme,0xff29424e),theme.materialFor(role).legacy()?(theme.cutPanels?7:0):-1,1),widgetBridge.paint());
            return;
        }
        if(surface.panel(c,theme,l,t,r-l,b-t,ThemePalette.panel(theme,0xff10212b),ThemePalette.stroke(theme,0xff29424e)))return;
        p.setStyle(Paint.Style.FILL);p.setColor(ThemePalette.panel(theme,0xff10212b));if(theme.cutPanels)surface.roundRect(c,theme,new RectF(l,t,r,b),7,7,p);else c.drawRect(l,t,r,b,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(ThemePalette.stroke(theme,0xff29424e));if(theme.cutPanels)surface.roundRect(c,theme,new RectF(l,t,r,b),7,7,p);else c.drawRect(l,t,r,b,p);p.setStyle(Paint.Style.FILL);
    }
    private void widgetBar(Canvas c,float left,float top,float width,float height,int signal,float min,float max) {
        float px=x(left),py=y(top),pw=w(width),ph=h(height),gw=pw/.76f,gh=Math.max(ph/.12f,2);
        String status=valid(signal)?"normal":samples[signal].stale?"stale":"missing";
        GaugeStyle style=widgetBridge.gaugeStyle(theme,ThemePalette.stroke(theme,0xff29424e),ThemePalette.accent(theme,0xffa4d9ec),theme.textPrimary,theme.textSecondary,ph,GaugeStyle.LINEAR).withShowText(false);
        style=style.withZeroFraction(WidgetThemeBridge.centerFraction(min,max));
        widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawGauge(c,
                new GaugeWidget(px-gw*.12f,py-gh*.78f,gw,gh,transitions==null?(valid(signal)?number(signal):0):transitions.dampGauge(signal==Telemetry.BAT_VOLTAGE?14:signal%16,valid(signal)?number(signal):0,valid(signal),transitionNowMs),min,max,"",status),style,widgetBridge.paint());
    }
    private void arc(Canvas c,RectF bounds,float start,float sweep,int color,float width){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color);c.drawArc(bounds,start,sweep,false,p);p.setStyle(Paint.Style.FILL);
    }
    /** Called below the common header, on the already scaled canvas. */
    public void draw(Canvas c,Telemetry model,long now,DashboardPage.Content content){
        area=content.padded(theme);
        samples=model.snapshot(now);
        textItem(c,"performance.header.badge",pd?"PD":js?"JS":jsn?"N":"—",16,82,25,ThemePalette.accent(theme,0xffa4d9ec),Paint.Align.LEFT,true);
        float titleAnchor=42;
        // Themed badge fonts can be wider than the fixed title anchor.
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE))titleAnchor=Math.max(42,16+(p.measureText(pd?"PD":js?"JS":jsn?"N":"—")+6)*772f/area.width);
        textItem(c,"performance.header.title","PERFORMANCE",titleAnchor,80,19,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.LEFT,true);
        textItem(c,"performance.header.vehicle",vehicleName(),233,79,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        box(c,426,60,580,87);
        textItem(c,"performance.battery.title",UiText.t("배터리"),438,78,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        pairItem(c,"performance.battery.value",value(Telemetry.BAT_VOLTAGE,"%.1f"),"performance.battery.unit"," V",569,80,17,90,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.RIGHT);
        engine(c);headline(c);temperatures(c);pedals(c);forces(c);tires(c);
    }
    private void engine(Canvas c){
        textItem(c,"performance.engine.title","ENGINE",20,114,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        textItem(c,"performance.engine.unit","rpm",275,114,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.RIGHT,false);
        {
            float rpm=valid(0)?number(0):0;
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)&&transitions!=null)rpm=transitions.dampGauge(0,rpm,valid(0),transitionNowMs);
            float radius=uniform(118),cx=x(156),cy=y(246);RectF gauge=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);arc(c,gauge,180,180,ThemePalette.stroke(theme,0xff29424e),6);
            if(valid(0))arc(c,gauge,180,180*clamp(rpm/8000f,0,1),ThemePalette.accent(theme,0xffa4d9ec),6);
        }
        fitItem(c,"performance.engine.value",value(0,"%,.0f"),156,231,51,WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)?172:202,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        textItem(c,"performance.engine.axis.min","0",38,269,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        textItem(c,"performance.engine.axis.max","8,000",274,269,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.RIGHT,false);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE))widgetBar(c,50,280,209,3,0,0,8000);
        else {
        for(int i=0;i<20;i++){
            p.setColor(valid(0)&&number(0)/8000f*20>i?ThemePalette.accent(theme,0xffa4d9ec):ThemePalette.stroke(theme,0xff29424e));
            surface.roundRect(c,theme,rect(50+i*10.7f,280,56+i*10.7f,283),1,1,p);
        }
        }
    }
    private void headline(Canvas c){
        line(c,293,106,293,281,ThemePalette.stroke(theme,0xff29424e),1);line(c,389,106,389,281,ThemePalette.stroke(theme,0xff29424e),1);
        boolean gearValid=valid(8);
        int gear=(int)samples[8].value;
        textItem(c,"performance.gear.title","GEAR",341,115,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
        // Two-character gears are wider than the column; keep them off its divider lines.
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE))fitItem(c,"performance.gear.value",gearValid?JsGearState.valueLabel(gear):"—",341,227,67,84,ThemePalette.accent(theme,0xffa4d9ec),Paint.Align.CENTER);
        else textItem(c,"performance.gear.value",gearValid?JsGearState.valueLabel(gear):"—",341,227,67,ThemePalette.accent(theme,0xffa4d9ec),Paint.Align.CENTER,false);
        textItem(c,"performance.gear.label",UiText.t("기어"),341,259,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
        textItem(c,"performance.speed.title","SPEED",406,115,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        fitItem(c,"performance.speed.value",value(7,"%.0f"),488,227,79,171,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        textItem(c,"performance.speed.unit","km/h",488,259,15,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
    }
    private void temperatures(Canvas c){
        int[] ids={Telemetry.AMBIENT,Telemetry.INTAKE,2,1};
        String[] textIds={"ambient","intake","coolant","oil"};
        String[] labels={UiText.t("외기 온도"),UiText.t("흡기 온도"),UiText.t("냉각수 온도"),UiText.t("오일 온도")};
        for(int n=0;n<4;n++){
            float x=14+n*144;box(c,x,296,x+134,355);
            fitItem(c,"performance.temperature."+textIds[n]+".title",labels[n],x+10,314,13,114,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT);
            fitItem(c,"performance.temperature."+textIds[n]+".value",value(ids[n],"%.1f"),x+92,343,26,80,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.RIGHT);
            textItem(c,"performance.temperature."+textIds[n]+".unit","°C",x+123,343,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.RIGHT,false);
        }
    }
    private void pedals(Canvas c){
        int[] ids={9,10};String[] textIds={"throttle","brake"};String[] labels={UiText.t("스로틀"),UiText.t("브레이크")};
        for(int n=0;n<2;n++){
            float x=14+n*144;box(c,x,365,x+134,466);
            textItem(c,"performance.pedal."+textIds[n]+".title",labels[n],x+10,386,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE))fitItem(c,"performance.pedal."+textIds[n]+".value",value(ids[n],"%.1f"),x+92,423,29,82,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.RIGHT);
            else textItem(c,"performance.pedal."+textIds[n]+".value",value(ids[n],"%.1f"),x+92,423,29,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.RIGHT,false);
            textItem(c,"performance.pedal."+textIds[n]+".unit",n==0?"%":"bar",x+124,423,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.RIGHT,false);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)) {
                float left=x(x+10), top=y(446), width=w(114), height=h(6);
                float gw=width/.76f, gh=Math.max(height/.12f,2);
                GaugeStyle style=widgetBridge.gaugeStyle(theme,ThemePalette.stroke(theme,0xff29424e),ThemePalette.accent(theme,0xffa4d9ec),theme.textPrimary,theme.textSecondary,height,GaugeStyle.LINEAR).withShowText(false);
                widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawGauge(c,
                        new GaugeWidget(left-gw*.12f,top-gh*.78f,gw,gh,transitions==null?(valid(ids[n])?number(ids[n]):0):transitions.dampGauge(ids[n]%16,valid(ids[n])?number(ids[n]):0,valid(ids[n]),transitionNowMs),0,100,"",valid(ids[n])?"normal":"missing"),style,widgetBridge.paint());
            } else {
                p.setColor(ThemePalette.stroke(theme,0xff29424e));surface.roundRect(c,theme,rect(x+10,446,x+124,452),3,3,p);
                if(valid(ids[n])){p.setColor(ThemePalette.accent(theme,0xffa4d9ec));float f=clamp(number(ids[n])/100f,0,1);if(f>0)surface.roundRect(c,theme,rect(x+10,446,x+10+114*f,452),3,3,p);}
            }
        }
    }
    private void forces(Canvas c){
        box(c,302,365,580,466);textItem(c,"performance.force.title","G FORCE",314,385,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.LEFT,false);
        float cx=345,cy=424;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0xff557e91);
        circle(c,cx,cy,31);circle(c,cx,cy,19);
        p.setColor(ThemePalette.stroke(theme,0xff29424e));
        c.drawLine(x(cx)-uniform(31),y(cy),x(cx)+uniform(31),y(cy),p);
        c.drawLine(x(cx),y(cy)-uniform(31),x(cx),y(cy)+uniform(31),p);
        if(valid(11)&&valid(12)){
            p.setStyle(Paint.Style.FILL);p.setColor(ThemePalette.accent(theme,0xffa4d9ec));
            c.drawCircle(x(cx)+clamp(number(11),-1,1)*uniform(27),y(cy)-clamp(number(12),-1,1)*uniform(27),uniform(4),p);
        }
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)){
            // Longer English names must clear the card title and each other.
            fitItem(c,"performance.force.longitudinal.title",UiText.t("종가속"),423,405,13,84,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER);
            fitItem(c,"performance.force.lateral.title",UiText.t("횡가속"),526,405,13,84,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER);
        }else{
            textItem(c,"performance.force.longitudinal.title",UiText.t("종가속"),423,402,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
            textItem(c,"performance.force.lateral.title",UiText.t("횡가속"),526,402,13,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
        }
        fitItem(c,"performance.force.longitudinal.value",value(12,"%+.2f"),423,432,underLabel(25,27),84,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        fitItem(c,"performance.force.lateral.value",value(11,"%+.2f"),526,432,underLabel(25,27),84,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        textItem(c,"performance.force.longitudinal.unit","G",423,451,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);textItem(c,"performance.force.lateral.unit","G",526,451,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
    }
    /** Short pages squeeze the rows but not the text, so the new engine limits a reading to the space under its label. */
    private float underLabel(float size,float span){
        return WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)?Math.min(size,Math.max(8,(h(span)-4)/.74f)):size;
    }
    private void tires(Canvas c){
        box(c,592,94,786,466);
        pairItem(c,"performance.tire.title",UiText.t("타이어 공기압"),"performance.tire.unit"," · psi",689,118,14,170,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER);
        textItem(c,"performance.steering.title",UiText.t("조향각"),689,140,12,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
        pairItem(c,"performance.steering.value",value(Telemetry.STEERING,"%+.1f"),"performance.steering.unit"," °",689,165,underLabel(23,25),170,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        float cx=689,cy=191;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(valid(Telemetry.STEERING)?ThemePalette.accent(theme,0xffa4d9ec):ThemePalette.stroke(theme,0xff29424e));circle(c,cx,cy,12);
        if(valid(Telemetry.STEERING)){
            double angle=Math.toRadians(number(Telemetry.STEERING));float dx=(float)Math.cos(angle)*uniform(10),dy=(float)Math.sin(angle)*uniform(10);
            p.setColor(ThemePalette.accent(theme,0xffa4d9ec));
            c.drawLine(x(cx)-dx,y(cy)-dy,x(cx)+dx,y(cy)+dy,p);c.drawLine(x(cx),y(cy),x(cx)-dy,y(cy)+dx,p);
        }
        line(c,606,210,772,210,ThemePalette.stroke(theme,0xff29424e),1);
        // Simple top-view silhouette, not a path prediction or an image asset.
        p.setStyle(Paint.Style.FILL);p.setColor(0xff688592);surface.roundRect(c,theme,rect(666,235,712,368),16,16,p);
        p.setColor(0xffc6dce5);surface.roundRect(c,theme,rect(671,239,707,362),13,13,p);
        p.setColor(0xff24414e);surface.roundRect(c,theme,rect(675,264,703,331),8,8,p);
        p.setColor(0xff98b6c4);c.drawRect(x(677),y(281),x(701),y(316),p);
        p.setColor(ThemePalette.background(theme,0xff0c1820));surface.roundRect(c,theme,rect(660,253,666,275),2,2,p);surface.roundRect(c,theme,rect(712,253,718,275),2,2,p);
        surface.roundRect(c,theme,rect(660,334,666,356),2,2,p);surface.roundRect(c,theme,rect(712,334,718,356),2,2,p);
        String[] labels={UiText.t("앞 왼쪽"),UiText.t("앞 오른쪽"),UiText.t("뒤 왼쪽"),UiText.t("뒤 오른쪽")};
        String[] tireIds={"front_left","front_right","rear_left","rear_right"};
        for(int n=0;n<4;n++){
            float x=n%2==0?624:754,y=n<2?246:342;
            fitItem(c,"performance.tire."+tireIds[n]+".title",labels[n],x,y,12,WidgetEngineFlags.isEnabled(WidgetEngineFlags.PERFORMANCE)?52:60,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER);
            fitItem(c,"performance.tire."+tireIds[n]+".value",value(Telemetry.TPMS_FL+n,"%.0f"),x,y+28,underLabel(29,28),60,ThemePalette.primary(theme,0xffe4f1f6),Paint.Align.CENTER);
        }
        textItem(c,"performance.tire.vehicle",vehicleName(),689,427,14,ThemePalette.secondary(theme,0xff91aebb),Paint.Align.CENTER,false);
        textItem(c,"performance.tire.badge","TPMS",689,449,12,ThemePalette.accent(theme,0xffa4d9ec),Paint.Align.CENTER,false);
    }
}
