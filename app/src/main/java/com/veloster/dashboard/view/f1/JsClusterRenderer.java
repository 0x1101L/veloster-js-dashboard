package com.veloster.dashboard.view.f1;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.MediaBar;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.widget.MediaWidget;
import com.veloster.dashboard.view.widget.WidgetAssetLoader;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.vehicle.js.JsGearState;

import com.veloster.dashboard.engine.canvas.core.WidgetTransitionState;
import android.graphics.*;
import com.veloster.i18n.UiText;
import java.util.Locale;

/** JS-specific F1 and media pages. */
public final class JsClusterRenderer {
    private final ThemeSurface surface;
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private WidgetTransitionState transitions; private long transitionNowMs;
    public void setTransitions(WidgetTransitionState value,long nowMs){transitions=value;transitionNowMs=nowMs;}
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    private ThemeSpec.Rect activeF1;
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;}
    private final boolean jsPresentation;
    private boolean pdProfile,jsProfile,jsnProfile,profileSupported;
    private Telemetry.Sample[] samples;
    private ShiftGuide.Cue cue;
    private MediaState.Snapshot music;
    private Bitmap artwork;
    private int shiftTarget;
    private boolean mediaBarVisible=true;
    public void setMediaBarVisible(boolean value){mediaBarVisible=value;}
    private long frameTime;
    private Telemetry.JsDriveMode driveMode;

    public JsClusterRenderer(){this(new ThemeSurface());}
    public JsClusterRenderer(ThemeSurface surface){this.jsPresentation=true;this.surface=surface;}

    public void prepare(Telemetry model,Telemetry.Sample[] samples,long now,int target,boolean media,
                 MediaState.Snapshot track,Bitmap artwork){
        pdProfile=model.pdProfile();jsProfile=model.jsProfile();jsnProfile=model.jsnProfile();
        profileSupported=model.supportedProfile();this.samples=samples;frameTime=now;driveMode=model.jsDriveMode(now);
        shiftTarget=target;cue=ShiftGuide.evaluate(samples,target,model.pdLayoutProfile());
        music=track;this.artwork=artwork;
    }

    private int gearBackground(){
        if(driveMode==Telemetry.JsDriveMode.SPORT)return ThemePalette.critical(theme,0xffff4059);
        if(driveMode==Telemetry.JsDriveMode.ECO)return 0xff70d991;
        if(driveMode==Telemetry.JsDriveMode.NORMAL||driveMode==Telemetry.JsDriveMode.SMART)return ThemePalette.accent(theme,0xffa4d9ef);
        return 0xff91a5ae;
    }
    private final Paint paint=new Paint(3);

    private void box(Canvas c,float l,float t,float r,float b,int color){paint.setColor(color);c.drawRect(l,t,r,b,paint);}
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){
        surface.panelWithLegacy(c,theme,paint,x,y,w,h,fill,edge);
    }
    private void centeredElement(Canvas c,String scope,String element,String value,float x,float y,float size,int color,boolean bold){
        String role=theme.effectiveTextStyle(element,scope).fontId;boolean weight=theme.textElementBold(element,scope);
        size=theme.textElementSize(element,size,scope);paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,scope));
        paint.setTextSize(size);paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,x-paint.measureText(value)/2,y,paint);
    }
    private float fittedElement(Canvas c,String scope,String element,String value,float x,float y,float size,float width,int color,boolean bold){
        String role=theme.effectiveTextStyle(element,scope).fontId;boolean weight=theme.textElementBold(element,scope);
        size=theme.textElementSize(element,size,scope);paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,scope));paint.setTextSize(size);
        float measured=paint.measureText(value);if(measured>width)size*=width/measured;
        paint.setTextSize(size);paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,x,y,paint);return paint.measureText(value);
    }
    private void ellipsisElement(Canvas c,String scope,String element,String value,float x,float y,float size,float width,int color){
        String role=theme.effectiveTextStyle(element,scope).fontId;boolean bold=theme.textElementBold(element,scope);
        size=theme.textElementSize(element,size,scope);paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,scope));paint.setTextSize(size);
        if(paint.measureText(value)>width){int end=value.length();while(end>0&&paint.measureText(value.substring(0,end)+"…")>width)end--;if(end>0&&Character.isHighSurrogate(value.charAt(end-1)))end--;value=value.substring(0,end)+"…";}
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,x,y,paint);
    }
    private void centeredElementFit(Canvas c,String element,String value,float x,float y,float size,float width,int color,boolean bold){
        String role=theme.effectiveTextStyle(element,"f1").fontId;boolean weight=theme.textElementBold(element,"f1");
        size=theme.textElementSize(element,size,"f1");paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"f1"));
        paint.setTextSize(size);float measured=paint.measureText(value);if(measured>width){size*=width/measured;paint.setTextSize(size);}
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,x-paint.measureText(value)/2,y,paint);
    }
    private static final String[] PREFIX={"엔진 RPM","오일 온도","냉각수 온도","앞 왼쪽 휠","앞 오른쪽 휠","뒤 왼쪽 휠","뒤 오른쪽 휠","속도 km/h","현재 기어","스로틀 %","브레이크 압력 bar","횡가속","종가속","조향각","외기 온도","출력 (계산)","토크 (계산)","부스트 (계산)","앞 왼쪽 공기압","앞 오른쪽 공기압","뒤 왼쪽 공기압","뒤 오른쪽 공기압","TCS","ESC","ABS","배터리 SOC","배터리 전압","조향 속도","e-LSD 수치","흡기 온도","가속 페달 %","TCS 사용 상태","ESC 사용 상태","ABS 경고등"};
    private int index(String prefix){for(int i=0;i<PREFIX.length;i++)if(PREFIX[i].equals(prefix))return i;return -1;}
    private String value(String prefix){int i=index(prefix);if(i<0||i>=samples.length||!(samples[i].valid||(jsPresentation&&i!=8&&samples[i].hasDisplayValue())))return "—";
        if(i==8)return jsPresentation?JsGearState.valueLabel((int)samples[i].value):Telemetry.gearLabel((int)samples[i].value);
        if(jsPresentation&&Telemetry.jsTenthSignal(i))return Telemetry.jsTenth(samples[i].value,i==11||i==12);
        return String.format(Locale.US,i==0||i==7||(i>=Telemetry.TPMS_FL&&i<=Telemetry.BAT_SOC)||i==Telemetry.STEERING_SPEED?"%.0f":i==11||i==12?"%+.2f":i==13?"%+.1f":i==17||i==Telemetry.BAT_VOLTAGE&&!jsPresentation?"%.2f":"%.1f",Telemetry.displayValue(i,samples[i].value));}
    private float numeric(String prefix){int i=index(prefix);return i>=0&&i<samples.length&&samples[i].valid?Telemetry.displayValue(i,samples[i].value):0;}
    private String gearTitle(String title){return title;}
    private void widgetBar(Canvas c,float left,float top,float width,float height,String signal,float min,float max,int color) {
        int i=index(signal);
        boolean valid=i>=0 && i<samples.length && samples[i].valid && !Float.isNaN(samples[i].value) && !Float.isInfinite(samples[i].value);
        String status=valid?"normal":i>=0 && i<samples.length && samples[i].stale?"stale":"missing";
        float gw=width/.76f,gh=Math.max(height/.12f,2);
        GaugeStyle style=widgetBridge.gaugeStyle(theme,theme.stroke,color,theme.textPrimary,theme.textSecondary,height,GaugeStyle.LINEAR).withShowText(false);
        style=style.withZeroFraction(WidgetThemeBridge.centerFraction(min,max));
        widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawGauge(c,
                new GaugeWidget(left-gw*.12f,top-gh*.78f,gw,gh,transitions==null?(valid?numeric(signal):0):transitions.dampGauge(i<0?0:i%16,valid?numeric(signal):0,valid,transitionNowMs),min,max,"",status),style,widgetBridge.paint());
    }
    private void cover(Canvas c,float x,float y,float size){
        float radius=Math.min(theme.material.radius,size/2);
        paint.setColor(theme.material.legacy()?0xff1c303b:theme.panel);
        surface.roundRect(c,theme,new RectF(x,y,x+size,y+size),radius,radius,paint);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER)) {
            WidgetAssetLoader.LoadedImage image=WidgetAssetLoader.fromBitmap(artwork,false,0);
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawImage(c,
                    new ImageWidget(image.bitmap,x,y,size,size,image.status),
                    widgetBridge.imageStyle(theme,radius,ImageStyle.Fit.CONTAIN),widgetBridge.paint());
        }else if(artwork!=null){
            MediaBar.drawArtwork(c,artwork,x,y,size,radius,theme,surface);
        }else{
            centeredElement(c,"shell","shell.notice.art.icon","♪",x+size/2,y+size*.61f,size*.35f,ThemePalette.accent(theme,0xffa4d9ef),true);
            if(size>100)centeredElement(c,"shell","shell.notice.art.label","ALBUM ART",x+size/2,y+size*.84f,11,ThemePalette.secondary(theme,0xff91a5ae),false);
        }
    }
    public void drawMedia(Canvas c,com.veloster.dashboard.view.DashboardPage.Bounds b){
        float top=MediaBar.noticeBounds(b,music==null?0:music.noticeAgeMs).y;
        float pad=0;
        panel(c,b.x,top,b.width,b.height,(theme.materialFor(SurfaceRole.PANEL).legacy()?0xff12212a:theme.panelRaised),theme.accent);
        float art=Math.max(1,b.height-2*pad);
        cover(c,b.x+pad,top+pad,art);
        float left=b.x+2*pad+art,right=b.right()-pad,available=Math.max(1,right-left);
        String source=music==null||music.source.length()==0?"MEDIA":music.source;
        String title=music==null||music.title.length()==0?"—":music.title;
        String artist=music==null||music.artist.length()==0?"—":music.artist;
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER)) {
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawMedia(c,
                    new MediaWidget(left,top,available,b.height,title,artist,WidgetThemeBridge.mediaPlaybackState(music,Telemetry.STALE_MS-1)),
                    widgetBridge.mediaStyle(theme,0,2),widgetBridge.paint());
        } else {
        fittedElement(c,"shell","shell.notice.source",source,left,top+b.height*.20f,11,available,theme.accent,true);
        ellipsisElement(c,"shell","shell.notice.title",title,left,top+b.height*.45f,21,available,theme.textPrimary);
        ellipsisElement(c,"shell","shell.notice.artist",artist,left,top+b.height*.68f,13,available*.72f,theme.textSecondary);
        }
        if(music!=null&&music.hasProgress()){
            float timeX=left+available*.75f,timeWidth=available*.25f;
            float drawn=fittedElement(c,"shell","shell.notice.position",MediaState.time(music.positionMs),timeX,top+b.height*.68f,12,timeWidth*.45f,theme.textPrimary,false);
            float separator=fittedElement(c,"shell","shell.notice.separator"," / ",timeX+drawn,top+b.height*.68f,12,timeWidth*.1f,theme.textPrimary,false);
            fittedElement(c,"shell","shell.notice.duration",MediaState.time(music.durationMs),timeX+drawn+separator,top+b.height*.68f,12,Math.max(1,timeWidth-drawn-separator),theme.textPrimary,false);
            box(c,left,top+b.height*.82f,right,top+b.height*.86f,theme.stroke);
            box(c,left,top+b.height*.82f,left+available*music.progress(),top+b.height*.86f,theme.accent);
        }
    }
    private void pedal(Canvas c,String element,boolean brake,String label,String prefix,String unit,int x,int color,float maximum){
        surface.drawWithLegacy(c,theme,SurfaceRole.DATA_CARD,paint,x,377,376,57,
                theme.materialFor(SurfaceRole.DATA_CARD).legacy()?0xff111516:theme.panel,ThemePalette.stroke(theme,0xff303638));
        fittedElement(c,"f1",element+".title",label,x+0,396,10,376,ThemePalette.secondary(theme,0xff91a5ae),true);
        String v=value(prefix);
        fittedElement(c,"f1",element+".value",v,x+0,423,25,99-0,ThemePalette.primary(theme,0xffe1edf2),false);
        fittedElement(c,"f1",element+".unit",unit,x+91+0,422,11,50,ThemePalette.secondary(theme,0xff91a5ae),false);
        float fraction=Math.max(0,Math.min(1,numeric(prefix)/maximum));
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))widgetBar(c,x+148,403,208.4f,18,prefix,0,maximum,color);
        else surface.levelBar(c,paint,x+148,403,208.4f,18,fraction,color,ThemePalette.stroke(theme,0xff303638),(brake?theme.brakeBarStyle():theme.pedalBarStyle()));
    }
    public void drawCluster(Canvas c){
        if(!theme.materialFor(SurfaceRole.DATA_CARD).legacy()&&!theme.hasF1()){
            surface.draw(c,theme,SurfaceRole.DATA_CARD,18,120,258,247,theme.panel,theme.stroke);
            surface.draw(c,theme,SurfaceRole.DATA_CARD,524,120,258,247,theme.panel,theme.stroke);
        }
        if(theme.hasF1()&&!theme.materialFor(SurfaceRole.DATA_CARD).legacy()){
            for(String id:new String[]{"speed","boost","rpm","temperatures"}){ThemeSpec.Rect r=theme.f1(id);surface.draw(c,theme,SurfaceRole.DATA_CARD,r.x,r.y,r.width,r.height,theme.panel,theme.stroke);}
        }
        float rpm=Math.max(0,Math.min(8000,numeric("엔진 RPM")));
        f1Start(c,"shift",18,60,764,48);
        fittedElement(c,"f1","f1.shift.title",cue.shift?"SHIFT ↑":"SHIFT / LED",20,83,11,130,cue.shift?ThemePalette.critical(theme,0xffff4059):ThemePalette.secondary(theme,0xff91a5ae),true);
        float targetWidth=fittedElement(c,"f1","f1.shift.value",String.valueOf(shiftTarget),690,83,11,55,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.shift.unit"," rpm",690+targetWidth,83,11,Math.max(1,92-targetWidth),ThemePalette.secondary(theme,0xff91a5ae),true);
        for(int i=0;i<15;i++){
            int color=i<5?ThemePalette.accent(theme,0xffa4d9ef):i<10?(theme.material.legacy()?0xffd0ebf8:theme.accent):ThemePalette.critical(theme,0xffff4059);
            float x=155+i*35;
            boolean lit=cue.shift?(frameTime/250)%2==0:i<cue.leds;
            paint.setColor(lit?color:(theme.material.legacy()?0xff252a2c:theme.stroke));c.drawCircle(x,79,10,paint);
            if(lit){paint.setColor(0x70ffffff);c.drawCircle(x-2,76,3,paint);}
        }
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))widgetBar(c,18,105,764,3,"엔진 RPM",0,8000,theme.accent);
        else {
        box(c,18,105,782,108,ThemePalette.stroke(theme,0xff303638));
        if(rpm>0)box(c,18,105,18+764*rpm/8000,108,ThemePalette.accent(theme,0xffa4d9ef));
        }
        f1End(c);
        f1Start(c,"gear",294,120,212,247);
        // Central gear is the primary cue, like a single-seat race display.
        if(!surface.draw(c,theme,SurfaceRole.DATA_CARD,294,120,212,247,gearBackground(),theme.stroke))box(c,294,120,506,367,gearBackground());
        centeredElement(c,"f1","f1.gear.title",gearTitle(pdProfile||jsProfile?"G E A R":"E M S  G E A R"),400,148,15,ThemePalette.background(theme,0xff040506),true);
        String gear=value("현재 기어");
        centeredElementFit(c,"f1.gear.value",gear,400,321,theme.typography.gearSize,212,ThemePalette.background(theme,0xff040506),true);
        centeredElement(c,"f1","f1.gear.vehicle",vehicleName(),400,350,14,ThemePalette.background(theme,0xff040506),true);
        f1End(c);
        f1Start(c,"speed",18,120,258,158);
        fittedElement(c,"f1","f1.speed.title","SPEED",18+0,148,14,200,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.speed.unit","km/h",233-0,148,12,43,ThemePalette.secondary(theme,0xff91a5ae),false);
        centeredElement(c,"f1","f1.speed.value",value("속도 km/h"),150,253,88,ThemePalette.primary(theme,0xffe1edf2),true);
        box(c,18,276,276,278,ThemePalette.stroke(theme,0xff303638));
        f1End(c);
        f1Start(c,"boost",18,278,258,89);
        fittedElement(c,"f1","f1.boost.title","BOOST",18+0,307,11,150,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.boost.value",value("부스트 (계산)"),175,310,22,72,ThemePalette.primary(theme,0xffe1edf2),false);
        fittedElement(c,"f1","f1.boost.unit","bar",254-0,310,11,22,ThemePalette.secondary(theme,0xff91a5ae),false);
        f1End(c);
        f1Start(c,"rpm",522,120,260,158);
        fittedElement(c,"f1","f1.rpm.title","ENGINE",522+0,148,14,200,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.rpm.unit","rpm",753-0,148,12,29,ThemePalette.secondary(theme,0xff91a5ae),false);
        centeredElement(c,"f1","f1.rpm.value",value("엔진 RPM"),653,247,69,ThemePalette.primary(theme,0xffe1edf2),true);
        box(c,524,276,782,278,ThemePalette.stroke(theme,0xff303638));
        f1End(c);
        f1Start(c,"temperatures",524,278,258,89);
        fittedElement(c,"f1","f1.temperatures.coolant.title","COOLANT",524+0,307,11,150,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.temperatures.coolant.value",value("냉각수 온도"),685,310,22,72,ThemePalette.primary(theme,0xffe1edf2),false);
        fittedElement(c,"f1","f1.temperatures.coolant.unit","°C",764-0,310,11,18,ThemePalette.secondary(theme,0xff91a5ae),false);
        fittedElement(c,"f1","f1.temperatures.intake.title","INTAKE",524+0,344,11,150,ThemePalette.secondary(theme,0xff91a5ae),true);
        fittedElement(c,"f1","f1.temperatures.intake.value",value("흡기 온도"),685,347,22,72,ThemePalette.primary(theme,0xffe1edf2),false);
        fittedElement(c,"f1","f1.temperatures.intake.unit","°C",764-0,347,11,18,ThemePalette.secondary(theme,0xff91a5ae),false);
        f1End(c);
        c.save();if(!mediaBarVisible)c.translate(0,480-(theme.hasF1()?theme.f1("pedal").y+theme.f1("pedal").height:434));
        f1Start(c,"pedal",18,377,376,57);
        pedal(c,"f1.pedal",false,pdProfile||jsProfile?"PEDAL":"THROTTLE",pdProfile||jsProfile?"가속 페달 %":"스로틀 %","%",18,ThemePalette.accent(theme,0xffa4d9ef),100);
        f1End(c);
        c.restore();
        c.save();if(!mediaBarVisible)c.translate(0,480-(theme.hasF1()?theme.f1("brake").y+theme.f1("brake").height:434));
        f1Start(c,"brake",406,377,376,57);
        pedal(c,"f1.brake",true,"BRAKE PRESSURE", "브레이크 압력 bar", "bar",406,ThemePalette.critical(theme,0xffff4059),100);
        f1End(c);
        c.restore();

    }
    /** Draw component contents in their resolved rectangles, without scaling the Canvas. */
    public void drawAdaptive(Canvas c,com.veloster.dashboard.view.DashboardPage.Content content){
        boolean grid=content.f1Grid!=null;
        float sideSize=Float.POSITIVE_INFINITY;
        for(int slot=0;slot<=2;slot+=2){
            String node=com.veloster.dashboard.view.DashboardPage.f1OrderNode(theme.f1Order(),slot),element="f1."+node+".value";
            com.veloster.dashboard.view.DashboardPage.Bounds b=adaptiveBody(content,content.f1(theme,node),node,grid);
            sideSize=Math.min(sideSize,adaptiveElementSize(element,mainReading(node),b,grid?.78f:.84f,
                Math.min(grid?82:88,b.height*(grid?.64f:.62f)),theme.textElementBold(element,"f1"),1));
        }
        for(String id:new String[]{"shift","gear","speed","boost","rpm","temperatures","pedal","brake"}){
            ThemeSpec.Rect node=theme.f1(id);activeF1=node;
            com.veloster.dashboard.view.DashboardPage.Bounds outer=content.f1(theme,id);
            c.save();
            boolean gear="gear".equals(id);
            SurfaceRole role=gear?SurfaceRole.GEAR_CARD:SurfaceRole.DATA_CARD;
            boolean legacy=theme.materialFor(role).legacy();
            if(legacy)c.clipRect(outer.x,outer.y,outer.right(),outer.bottom());
            int fill=gear?adaptiveGearColor():theme.panel;
            if(!"shift".equals(id)){
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER)) {
                    widgetBridge.updateBackdrop(resources,theme,role,0,0,1);
                    widgetBridge.engineFor(theme,role).drawBox(c,new BoxWidget(outer.x,outer.y,outer.width,outer.height),
                            widgetBridge.boxStyle(theme,role,fill,theme.stroke,grid&&theme.materialFor(role).legacy()?content.f1Grid.radius:-1,1),widgetBridge.paint());
                } else if(grid)surface.card(c,theme,role,outer.x,outer.y,outer.width,outer.height,content.f1Grid.radius,fill);
                else surface.drawWithLegacy(c,theme,role,paint,
                        outer.x,outer.y,outer.width,outer.height,fill,theme.stroke);
            }
            if(!legacy)c.clipRect(outer.x,outer.y,outer.right(),outer.bottom());
            com.veloster.dashboard.view.DashboardPage.Bounds b=adaptiveBody(content,outer,id,grid);
            boolean middle=id.equals(com.veloster.dashboard.view.DashboardPage.f1OrderNode(theme.f1Order(),1));
            int primary=theme.textPrimary,secondary=theme.textSecondary;
            if("shift".equals(id)){
                adaptiveElementText(c,"f1.shift.title",cue.shift?"SHIFT ↑":"SHIFT / LED",b,0.36f,11,secondary,true,false,0.4f);
                com.veloster.dashboard.view.DashboardPage.Bounds right=new com.veloster.dashboard.view.DashboardPage.Bounds(b.x+b.width*0.72f,b.y,b.width*0.28f,b.height);
                adaptiveValueUnit(c,"f1.shift",String.valueOf(shiftTarget)," rpm",right,0.36f,11,secondary,grid||WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER));
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER)) {
                    boolean fresh=samples[0].valid&&samples[0].ageMs<=500;
                    widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawShiftIndicator(c,
                            new ShiftIndicatorWidget(b.x,b.y,b.width,b.height,cue.leds,cue.shift,
                                    (frameTime/250)%2==0,Math.max(0,shiftTarget),fresh).withLedAlphas(transitions==null?null:transitions.updateShiftLeds(cue.leds,cue.shift,(frameTime/250)%2==0,fresh,transitionNowMs)),
                            widgetBridge.shiftIndicatorStyle(theme).withLedsOnly(true),widgetBridge.paint());
                } else {
                float radius=Math.min(7,b.width/42);
                for(int i=0;i<15;i++){
                    boolean lit=cue.shift?(frameTime/250)%2==0:i<cue.leds;
                    paint.setColor(lit?(i<5?theme.accent:i<10?theme.textPrimary:theme.critical):theme.stroke);
                    c.drawCircle(b.x+radius+(b.width-2*radius)*i/14f,b.y+b.height*0.60f,radius,paint);
                }
                }
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))widgetBar(c,b.x,b.y+b.height-3,b.width,3,"엔진 RPM",0,8000,theme.accent);
                else {
                box(c,b.x,b.y+b.height-3,b.x+b.width,b.y+b.height,theme.stroke);
                box(c,b.x,b.y+b.height-3,b.x+b.width*Math.min(1,Math.max(0,numeric("엔진 RPM"))/8000),b.y+b.height,theme.accent);
                }
            }else if("gear".equals(id)){
                int ink=theme.background;
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))ink=WidgetThemeBridge.readableInk(adaptiveGearColor(),ink,theme.textPrimary);
                adaptiveElementText(c,"f1.gear.title",pdProfile||jsProfile?"GEAR":"EMS GEAR",b,grid?0.13f:0.10f,14,ink,true,true,1);
                if(middle)adaptiveElementText(c,"f1.gear.value",mainReading(id),b,grid?0.72f:0.74f,Math.min(theme.typography.gearSize,b.height*0.64f),ink,true,true,1);
                else drawAdaptiveElement(c,"f1.gear.value",mainReading(id),b,grid?0.78f:0.84f,sideSize,ink,true,1);
                adaptiveElementText(c,"f1.gear.vehicle",vehicleName(),b,grid?0.94f:0.97f,13,ink,false,true,1);
            }else if("speed".equals(id)||"rpm".equals(id)){
                boolean speed="speed".equals(id);
                adaptiveElementText(c,"f1."+id+".title",speed?"SPEED":"ENGINE",b,grid?0.17f:0.16f,14,secondary,true,false,0.65f);
                com.veloster.dashboard.view.DashboardPage.Bounds unit=new com.veloster.dashboard.view.DashboardPage.Bounds(b.x+b.width*0.70f,b.y,b.width*0.30f,b.height);
                adaptiveElementText(c,"f1."+id+".unit",speed?"km/h":"rpm",unit,grid?0.17f:0.16f,12,secondary,false,true,1);
                String element="f1."+id+".value";
                if(middle)adaptiveElementText(c,element,mainReading(id),b,grid?0.72f:0.74f,Math.min(theme.typography.gearSize,b.height*0.64f),primary,true,true,1);
                else drawAdaptiveElement(c,element,mainReading(id),b,grid?0.78f:0.84f,sideSize,primary,true,1);
            }else if("boost".equals(id)){
                adaptiveElementText(c,jsPresentation?"f1.boost.title":"f1.oil.title",jsPresentation?"BOOST":"OIL TEMP",b,grid?0.37f:0.26f,11,secondary,true,false,grid?0.50f:1);
                String element=jsPresentation?"f1.boost":"f1.oil";
                String reading=value(jsPresentation?"부스트 (계산)":"오일 온도");
                com.veloster.dashboard.view.DashboardPage.Bounds readingBox=grid?new com.veloster.dashboard.view.DashboardPage.Bounds(b.x+b.width*0.51f,b.y,b.width*0.49f,b.height):b;
                adaptiveValueUnit(c,element,reading,jsPresentation?" bar":" °C",readingBox,grid?0.37f:0.87f,grid?19:24,primary,grid);
            }else if("temperatures".equals(id)){
                adaptiveRow(c,b,"f1.temperatures.coolant","COOLANT",value("냉각수 온도"),grid?0.37f:0.35f,grid);
                if(jsPresentation)adaptiveRow(c,b,"f1.temperatures.intake","INTAKE",value("흡기 온도"),0.88f,grid);
            }else{
                boolean pedal="pedal".equals(id);String prefix=pedal?(pdProfile||jsProfile?"가속 페달 %":"스로틀 %"):"브레이크 압력 bar";
                adaptiveElementText(c,pedal?"f1.pedal.title":"f1.brake.title",pedal?(pdProfile||jsProfile?"PEDAL":"THROTTLE"):"BRAKE PRESSURE",b,grid?0.47f:0.26f,10,secondary,true,false,0.52f);
                com.veloster.dashboard.view.DashboardPage.Bounds valueBox=new com.veloster.dashboard.view.DashboardPage.Bounds(b.x+b.width*0.55f,b.y,b.width*0.45f,b.height);
                adaptiveValueUnit(c,pedal?"f1.pedal":"f1.brake",value(prefix),pedal?" %":" bar",valueBox,grid?0.47f:0.50f,grid?19:23,primary,grid);
                float barY=grid?b.y+b.height-4:b.y+b.height*0.82f;
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))widgetBar(c,b.x,barY,b.width,grid?4:5,prefix,0,100,pedal?theme.accent:theme.critical);
                else surface.levelBar(c,paint,b.x,barY,b.width,grid?4:5,numeric(prefix)/100,pedal?theme.accent:theme.critical,theme.stroke,(pedal?theme.pedalBarStyle():theme.brakeBarStyle()));
            }
            c.restore();activeF1=null;
        }
    }
    private String mainReading(String id){return value("gear".equals(id)?"현재 기어":"speed".equals(id)?"속도 km/h":"엔진 RPM");}
    private com.veloster.dashboard.view.DashboardPage.Bounds adaptiveBody(com.veloster.dashboard.view.DashboardPage.Content content,
            com.veloster.dashboard.view.DashboardPage.Bounds outer,String id,boolean grid){
        ThemeSpec.Rect node=theme.f1(id);
        float px=grid?Math.min(content.f1Grid.padding,outer.width*0.08f):0;
        float py=grid?Math.min(content.f1Grid.padding,outer.height*0.18f):0;
        if(grid&&"shift".equals(id)){px=0;py=0;}
        int left=node==null?0:node.left,top=node==null?0:node.top;
        int right=node==null?0:node.right,bottom=node==null?0:node.bottom;
        // Keep readings off the card outline when neither the grid nor the theme supplies side padding.
        if(!grid&&!"shift".equals(id)&&left==0&&right==0&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))px=Math.min(10,outer.width*0.08f);
        return new com.veloster.dashboard.view.DashboardPage.Bounds(outer.x+left+px,outer.y+top+py,
                Math.max(1,outer.width-left-right-2*px),Math.max(1,outer.height-top-bottom-2*py));
    }
    private void adaptiveFixedElementText(Canvas c,String element,String role,String value,com.veloster.dashboard.view.DashboardPage.Bounds b,float baseline,float size,int color){
        boolean bold=theme.textElementBold(element,"f1");String selected=theme.effectiveTextStyle(element,"f1").fontId;
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"f1"));paint.setTextSize(size);
        float width=Math.max(1,b.width),measured=paint.measureText(value);if(measured>width){size*=width/measured;paint.setTextSize(size);}
        float factor=activeF1!=null&&"end".equals(activeF1.alignment)?1:activeF1!=null&&"start".equals(activeF1.alignment)?0:.5f;
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());drawPreparedText(c,element,value,b.x+(width-paint.measureText(value))*factor,b.y+b.height*baseline,nodeColor(color));
    }
    private void adaptiveRow(Canvas c,com.veloster.dashboard.view.DashboardPage.Bounds b,String element,String label,String value,float baseline,boolean grid){
        adaptiveElementText(c,element+".title",label,b,baseline,10,theme.textSecondary,true,false,0.48f);
        com.veloster.dashboard.view.DashboardPage.Bounds right=new com.veloster.dashboard.view.DashboardPage.Bounds(b.x+b.width*0.50f,b.y,b.width*0.50f,b.height);
        adaptiveValueUnit(c,element,value," °C",right,baseline,19,theme.textPrimary,grid);
    }
    private void adaptiveValueUnit(Canvas c,String element,String value,String unit,com.veloster.dashboard.view.DashboardPage.Bounds b,float baseline,float base,int color,boolean end){
        String valueId=element+".value",unitId=element+".unit";
        float valueSize=adaptiveElementSize(valueId,value,b,baseline,base,theme.textElementBold(valueId,"f1"),1);
        float unitSize=adaptiveElementSize(unitId,unit,b,baseline,base,theme.textElementBold(unitId,"f1"),1);
        Typeface valueFace=resources==null?(theme.textElementBold(valueId,"f1")?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(valueId,"f1");
        Typeface unitFace=resources==null?(theme.textElementBold(unitId,"f1")?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(unitId,"f1");
        paint.setTypeface(valueFace);paint.setTextSize(valueSize);float valueWidth=paint.measureText(value);
        float reserved=ThemeSurface.readoutWidth(paint,value,ThemeSurface.f1ReadoutFormat(valueId));
        paint.setTypeface(unitFace);paint.setTextSize(unitSize);float unitWidth=paint.measureText(unit);
        float factor=Math.min(1,b.width/Math.max(1,reserved+unitWidth));valueSize*=factor;unitSize*=factor;valueWidth*=factor;unitWidth*=factor;
        float align=end?1:.5f;
        if(activeF1!=null&&!"stretch".equals(activeF1.alignment))align="end".equals(activeF1.alignment)?1:"center".equals(activeF1.alignment)?.5f:0;
        float x=b.x+(b.width-valueWidth-unitWidth)*align,y=b.y+b.height*baseline;
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));paint.setTypeface(valueFace);paint.setTextSize(valueSize);com.veloster.dashboard.theme.ThemeTextMetrics.record(valueId,paint.getTextSize());drawPreparedText(c,valueId,value,x,y,nodeColor(color));
        paint.setTypeface(unitFace);paint.setTextSize(unitSize);com.veloster.dashboard.theme.ThemeTextMetrics.record(unitId,paint.getTextSize());drawPreparedText(c,unitId,unit,x+valueWidth,y,nodeColor(color));
    }
    private void drawPreparedText(Canvas c,String id,String value,float x,float y,int color){
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER))
            widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawText(c,
                    new TextWidget(x,y,id,value,paint.getTextSize()).withLayout(Paint.Align.LEFT,false,0,paint.getTypeface()),
                    widgetBridge.textStyle(theme,color),widgetBridge.paint());
        else c.drawText(value,x,y,paint);
    }
    private void adaptiveElementText(Canvas c,String element,String value,
            com.veloster.dashboard.view.DashboardPage.Bounds b,float baseline,float size,int color,boolean bold,boolean center,float portion){
        size=adaptiveElementSize(element,value,b,baseline,size,theme.textElementBold(element,"f1"),portion);
        drawAdaptiveElement(c,element,value,b,baseline,size,color,center,portion);
    }
    private void drawAdaptiveElement(Canvas c,String element,String value,
            com.veloster.dashboard.view.DashboardPage.Bounds b,float baseline,float size,int color,boolean center,float portion){
        boolean weight=theme.textElementBold(element,"f1");
        paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"f1"));paint.setTextSize(size);
        float width=Math.max(1,b.width*portion),factor=center?.5f:0;
        if(activeF1!=null&&activeF1.alignment!=null&&"stretch".equals(activeF1.alignment))factor=center?.5f:0;
        else if(activeF1!=null&&activeF1.alignment!=null)factor="end".equals(activeF1.alignment)?1f:"center".equals(activeF1.alignment)?.5f:0;
        float x=b.x+(width-paint.measureText(value))*factor;
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.LEFT);paint.setColor(nodeColor(color));com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.CLUSTER)) {
            widgetBridge.engineFor(theme,SurfaceRole.DATA_CARD).drawText(c,
                    new TextWidget(x,b.y+b.height*baseline,element,value,size).withLayout(Paint.Align.LEFT,false,0,paint.getTypeface()),
                    widgetBridge.textStyle(theme,nodeColor(color)),widgetBridge.paint());
        } else c.drawText(value,x,b.y+b.height*baseline,paint);
    }
    private float adaptiveElementSize(String element,String value,com.veloster.dashboard.view.DashboardPage.Bounds b,
            float baseline,float size,boolean bold,float portion){
        size=Math.min(theme.textElementSize(element,size,"f1"),b.height*(baseline<.3f?.28f:.75f));
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"f1"));paint.setTextSize(size);
        if(theme.f1Grid()!=null){Paint.FontMetrics m=paint.getFontMetrics();float factor=Math.min(1,b.height*baseline/Math.max(1,-m.ascent));factor=Math.min(factor,b.height*(1-baseline)/Math.max(1,m.descent));if(baseline>=.85f)factor=Math.min(1,b.height*baseline/Math.max(1,-m.ascent));size*=factor;paint.setTextSize(size);}
        float width=Math.max(1,b.width*portion),measured=ThemeSurface.readoutWidth(paint,value,ThemeSurface.f1ReadoutFormat(element));
        if(measured>width){size*=width/measured;paint.setTextSize(size);}return size;
    }
    private int adaptiveGearColor(){return gearBackground();}
    private int nodeColor(int fallback){
        String role=activeF1==null?null:activeF1.colorRole;
        return role==null?fallback:"primary".equals(role)?theme.textPrimary:"secondary".equals(role)?theme.textSecondary:"accent".equals(role)?theme.accent:"warning".equals(role)?theme.warning:theme.critical;
    }
    private void f1Start(Canvas c,String id,float x,float y,float width,float height){
        if(!theme.hasF1())return;
        ThemeSpec.Rect r=theme.f1(id);activeF1=r;c.save();c.clipRect(r.x,r.y,r.x+r.width,r.y+r.height);
        float availableW=r.width-r.left-r.right,availableH=r.height-r.top-r.bottom;
        float sx=Math.min(availableW/width,availableH/height),sy=sx,ox=0,oy=0;
        if(!"stretch".equals(r.alignment)){
            sx=sy=Math.min(sx,sy);float factor="center".equals(r.alignment)?0.5f:"end".equals(r.alignment)?1f:0f;
            ox=(availableW-width*sx)*factor;oy=(availableH-height*sy)*factor;
        }
        c.translate(r.x+r.left+ox,r.y+r.top+oy);c.scale(sx,sy);c.translate(-x,-y);
    }
    private void f1End(Canvas c){if(theme.hasF1()){c.restore();activeF1=null;}}
    private String vehicleName(){return pdProfile?"i30 N Line":jsProfile?"Veloster (WIP)":jsnProfile?"VELOSTER N":profileSupported?"Dashboard":"UNSUPPORTED";}

}
