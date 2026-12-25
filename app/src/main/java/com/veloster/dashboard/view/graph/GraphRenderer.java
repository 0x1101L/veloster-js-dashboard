package com.veloster.dashboard.view.graph;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.engine.canvas.core.*; import com.veloster.dashboard.engine.canvas.material.*; import com.veloster.dashboard.engine.canvas.style.*; import com.veloster.dashboard.engine.canvas.widget.*; import com.veloster.dashboard.engine.canvas.renderer.*; import com.veloster.dashboard.engine.canvas.screen.*; import com.veloster.dashboard.engine.canvas.tree.*; import com.veloster.dashboard.engine.canvas.layout.*;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.view.gauge.JsGaugeRenderer;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

/** Actual receipt history; missing and invalid intervals are never filled with held values. */
public final class GraphRenderer {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    public void setInteractionContext(WidgetInteractionController controller,long nowMs){widgetBridge.setInteractionContext(controller,nowMs);}
    private final ThemeSurface surface=new ThemeSurface();
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;}
    private final Paint p=new Paint(3);
    private final Path path=new Path();
    private String[] scopes(String id){
        if(id.startsWith("graphs.instance.")){
            int end=id.indexOf('.',"graphs.instance.".length());
            if(end>0)return new String[]{"graphs",id.substring(0,end)};
        }
        return new String[]{"graphs"};
    }
    private float textElement(Canvas c,String id,String value,float x,float y,float size,int color){
        String[] scope=scopes(id);boolean bold=theme.textElementBold(id,scope);
        size=theme.textElementSize(id,size,scope);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
            TextWidget w=new TextWidget(x,y,id,value,size).withLayout(Paint.Align.LEFT,bold,0,widgetBridge.fontFor(theme,resources,id,bold,scope));
            Paint wp=widgetBridge.paint();wp.setTextSize(size);wp.setTypeface(w.typeface);float width=wp.measureText(value);
            com.veloster.dashboard.theme.ThemeTextMetrics.record(id,size);
            widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawText(c,w,widgetBridge.textStyle(theme,color),wp);
            return width;
        }
        p.setStyle(Paint.Style.FILL);p.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,scope));
        p.setTextAlign(Paint.Align.LEFT);p.setTextSize(size);p.setColor(color);
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,p.getTextSize());c.drawText(value,x,y,p);return p.measureText(value);
    }
    private void valueAndUnit(Canvas c,String element,String value,String unit,float x,float y,float size,float width,int color,String format){
        String valueId=element+".value",unitId=element+".unit";
        String[] scope=scopes(valueId);
        boolean valueBold=theme.textElementBold(valueId,scope),unitBold=theme.textElementBold(unitId,scope);
        Typeface valueFace=resources==null?(valueBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(valueId,scope);
        Typeface unitFace=resources==null?(unitBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(unitId,scope);
        float valueSize=theme.textElementSize(valueId,size,scope),unitSize=theme.textElementSize(unitId,size,scope);
        p.setTypeface(valueFace);p.setTextSize(valueSize);float valueWidth=p.measureText(value);
        float reserved=ThemeSurface.readoutWidth(p,value,format);
        p.setTypeface(unitFace);p.setTextSize(unitSize);float unitWidth=p.measureText(unit);
        float fit=Math.min(1,Math.max(0,width)/Math.max(1,reserved+unitWidth));
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
            // End at the plot's right edge; textElement applies the theme's size scale itself.
            float unitX=x+width-unitWidth*fit;
            textElement(c,valueId,value,unitX-valueWidth*fit,y,size*fit,color);
            textElement(c,unitId,unit,unitX,y,size*fit,color);
            return;
        }
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.LEFT);p.setColor(color);
        p.setTypeface(valueFace);p.setTextSize(valueSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(valueId,p.getTextSize());c.drawText(value,x,y,p);
        p.setTypeface(unitFace);p.setTextSize(unitSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(unitId,p.getTextSize());c.drawText(unit,x+valueWidth*fit,y,p);
    }
    private void line(Canvas c,float x,float y,float xx,float yy,int color){p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(1);c.drawLine(x,y,xx,yy,p);p.setStyle(Paint.Style.FILL);}
    private static String number(int i,float value){return String.format(Locale.US,i==0||i==7||i>=3&&i<=6||i==8?"%.0f":i==11||i==12||i==17?"%+.2f":i==13?"%+.1f":"%.1f",value);}
    private static float span(int signal){return signal==0?100:signal==11||signal==12?0.1f:signal==17?0.1f:signal==13?10:2;}
    private static float displayValue(int signal,float value,boolean jsGear){
        return jsGear?JsGearState.displayNumber((int)value):Telemetry.displayValue(signal,value);
    }
    public void draw(Canvas c,Telemetry model,long now,GraphLayout layout){
        textElement(c,"graphs.hint",UiText.t("그래프를 길게 눌러 항목 변경"),layout.card(0).x,layout.timeButton(0).atY(.68f),13,theme.textSecondary);
        for(int i=0;i<2;i++){
            Bounds b=layout.timeButton(i);boolean selected=layout.window()==(i==0?60000:300000);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
                widgetBridge.updateBackdrop(resources,theme,SurfaceRole.CONTROL_BUTTON,0,0,1);
                widgetBridge.drawBoxInteractive(c,theme,SurfaceRole.CONTROL_BUTTON,new BoxWidget(b.x,b.y,b.width,b.height),widgetBridge.boxStyle(theme,SurfaceRole.CONTROL_BUTTON,selected?theme.panelRaised:theme.panel,selected?theme.accent:theme.stroke,-1,1),"graph.time."+i);
            }else surface.drawWithLegacy(c,theme,SurfaceRole.CONTROL_BUTTON,p,b.x,b.y,b.width,b.height,selected?theme.panelRaised:theme.panel,theme.stroke);
            String period=i==0?"graphs.period.one_minute":"graphs.period.five_minutes",label=i==0?UiText.t("1분"):UiText.t("5분");
            float labelX=b.x;
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
                p.setTypeface(widgetBridge.fontFor(theme,resources,period,theme.textElementBold(period,"graphs"),"graphs"));
                p.setTextSize(theme.textElementSize(period,14,"graphs"));
                labelX=b.x+Math.max(0,(b.width-p.measureText(label))/2);
            }
            textElement(c,period,label,labelX,b.atY(.68f),14,selected?theme.accent:theme.textSecondary);
        }
        for(int slot=0;slot<GraphLayout.SLOTS;slot++)drawSeries(c,model,now,layout,slot);
    }
    private void drawSeries(Canvas c,Telemetry model,long now,GraphLayout layout,int slot){
        int signal=layout.signal(slot);
        Bounds card=layout.card(slot),b=WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)
            ?new Bounds(card.x+10,card.y+4,Math.max(1,card.width-20),Math.max(1,card.height-8)):card.inset(0);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
            widgetBridge.updateBackdrop(resources,theme,SurfaceRole.DATA_CARD,0,0,1);
            widgetBridge.drawBoxInteractive(c,theme,SurfaceRole.DATA_CARD,new BoxWidget(card.x,card.y,card.width,card.height),widgetBridge.boxStyle(theme,SurfaceRole.DATA_CARD,theme.panel,theme.stroke,-1,1),"graph.card."+slot);
        }else surface.panelWithLegacy(c,theme,p,card.x,card.y,card.width,card.height,theme.panel,theme.stroke);
        Telemetry.Sample current=model.sample(signal,now);
        boolean jsGear=signal==8&&model.jsProfile();
        String title=UiText.t(Telemetry.LABELS[signal]);
        String element="graphs.instance."+layout.cardId(slot);
        textElement(c,element+".title",title,b.x,b.y+13,15,ThemePalette.accent(theme,0xffa4d9ef));
        String value=(current.valid||(model.jsProfile()&&signal!=8&&current.hasDisplayValue()))?(jsGear?Telemetry.gearLabel((int)current.value):(model.jsProfile()&&Telemetry.jsTenthSignal(signal)?Telemetry.jsTenth(current.value,true):number(signal,displayValue(signal,current.value,jsGear)))):"—";
        valueAndUnit(c,element,value," "+Telemetry.UNITS[signal],b.atX(.78f),b.y+13,16,b.width*.22f,
            ThemePalette.primary(theme,0xffe1edf2),model.jsProfile()&&signal==Telemetry.BOOST?"+00.0":ThemeSurface.signalReadoutFormat(signal));
        Telemetry.Series series=model.history(signal,now,layout.window());
        float lo=Float.POSITIVE_INFINITY,hi=Float.NEGATIVE_INFINITY;
        for(int i=0;i<series.size();i++)if(series.valid[i]){float v=displayValue(signal,series.values[i],jsGear);lo=Math.min(lo,v);hi=Math.max(hi,v);}
        if(lo==Float.POSITIVE_INFINITY){lo=JsGaugeRenderer.min(signal,Telemetry.UNITS[signal]);hi=JsGaugeRenderer.max(signal,Telemetry.UNITS[signal]);}
        else{if(signal==Telemetry.STEERING||signal==11||signal==12){lo=Math.min(lo,0);hi=Math.max(hi,0);}float pad=Math.max(span(signal)/2,(hi-lo)*0.12f);lo-=pad;hi+=pad;}
        final float left=b.x+54,right=b.right(),plotTop=b.y+21,bottom=b.bottom()-12;
        String[] axisIds={"axis.max","axis.middle","axis.min"};
        for(int row=0;row<=2;row++){float y=plotTop+(bottom-plotTop)*row/2;line(c,left,y,right,y,ThemePalette.stroke(theme,0xff293943));textElement(c,element+"."+axisIds[row],model.jsProfile()&&Telemetry.jsTenthSignal(signal)?Telemetry.jsTenth(hi-(hi-lo)*row/2,true):number(signal,hi-(hi-lo)*row/2),b.x,y+4,10,ThemePalette.secondary(theme,0xff8299a4));}
        textElement(c,element+".time.start",layout.window()==60000?UiText.t("−1분"):UiText.t("−5분"),left,b.bottom(),10,ThemePalette.secondary(theme,0xff8299a4));textElement(c,element+".time.middle",layout.window()==60000?UiText.t("−30초"):UiText.t("−2분30초"),b.atX(.49f),b.bottom(),10,ThemePalette.secondary(theme,0xff8299a4));textElement(c,element+".time.now",UiText.t("지금"),right-26,b.bottom(),10,ThemePalette.secondary(theme,0xff8299a4));
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.GRAPH)){
            // Telemetry retains at most 300,000 ms, so the maximum window has no older history available.
            Telemetry.Series extended=model.history(signal,now,Math.min(Telemetry.HISTORY_MS,layout.window()+2000));
            GraphSample[] points=new GraphSample[extended.size()];
            for(int i=0;i<points.length;i++)points[i]=new GraphSample(extended.times[i],displayValue(signal,extended.values[i],jsGear),extended.valid[i]?"normal":"stale",extended.breakBefore[i]);
            if(right>left&&bottom>plotTop&&now>=0){
                GraphWidget graph=GraphWidget.fromWindowSeries(left,plotTop,right-left,bottom-plotTop,now,layout.window(),new GraphSeries(points));
                GraphStyle gs=widgetBridge.graphStyle(theme,lo,hi);
                widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawGraph(c,graph,gs,widgetBridge.paint());
            }
            return;
        }
        if(lo<0&&hi>0)line(c,left,bottom-(0-lo)/(hi-lo)*(bottom-plotTop),right,bottom-(0-lo)/(hi-lo)*(bottom-plotTop),0xff49616c);
        path.reset();boolean connected=false;long previous=0;
        int saved=c.save();c.clipRect(left,plotTop,right,bottom);
        for(int i=0;i<series.size();i++){
            if(!series.valid[i]){connected=false;continue;}
            float v=displayValue(signal,series.values[i],jsGear);
            float x=right-(now-series.times[i])*(right-left)/layout.window(),y=bottom-(v-lo)/(hi-lo)*(bottom-plotTop);
            if(!connected||series.breakBefore[i]||series.times[i]-previous>2000)path.moveTo(x,y);else path.lineTo(x,y);
            connected=true;previous=series.times[i];p.setStyle(Paint.Style.FILL);p.setColor(ThemePalette.accent(theme,0xffa4d9ef));c.drawCircle(x,y,1.4f,p);
        }
        p.setStyle(Paint.Style.STROKE);p.setColor(ThemePalette.accent(theme,0xffa4d9ef));p.setStrokeWidth(2);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);c.restoreToCount(saved);
    }
}
