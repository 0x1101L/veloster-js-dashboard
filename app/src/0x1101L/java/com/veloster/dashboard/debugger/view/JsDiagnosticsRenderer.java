package com.veloster.dashboard.debugger.view;

import com.veloster.dashboard.debugger.JsDiagState;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlActionRouter;

import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.debugger.BluetoothRuntimeProbe;

import com.veloster.dashboard.vehicle.*;

import com.veloster.dashboard.vehicle.js.JsGearState;

import android.graphics.Canvas;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import android.graphics.Paint;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.util.Locale;

/** Diagnostics page, sharing the telemetry snapshot without opening subscriptions. */
public final class JsDiagnosticsRenderer {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private final ThemeSurface surface=new ThemeSurface();
    private static final int ECO_GREEN=0xff70d991;
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;}
    private final Paint paint=new Paint(3);
    private int diagnosticTab;
    private int vehicleDiagnosticPage;
    private JsDiagState.Snapshot diagnostic;
    private Telemetry.Sample[] samples;
    private MediaState.Snapshot media;
    private String carPlayLibraryStatus="미확인";
    private String carPlayProcessStatus="미확인";
    private BluetoothRuntimeProbe.Snapshot bluetoothStatus=BluetoothRuntimeProbe.parse("");
    private Bounds contentArea;
    private Bounds area;
    private Bounds clipArea;
    private float tabsTop,tabsHeight,bodyTop,bodyBottom,pagerTop,pagerBaseline;
    public JsDiagnosticsRenderer(){viewport(new DashboardPage.Content(theme,"diagnostics"));}
    public void viewport(DashboardPage.Content content){
        contentArea=content.padded(theme);
        area=clipArea==null?contentArea:intersection(contentArea,clipArea);
        layout();
    }
    private Bounds intersection(Bounds a,Bounds b){
        float left=Math.max(a.x,b.x),top=Math.max(a.y,b.y),right=Math.min(a.x+a.width,b.x+b.width),bottom=Math.min(a.y+a.height,b.y+b.height);
        return new Bounds(left,top,Math.max(0,right-left),Math.max(0,bottom-top));
    }
    // The parent renderer clips in screen space before applying its logical transform.
    // Read that active clip so draw and hit testing use the same actually visible region.
    private void captureClip(Canvas c){
        try{
            Object rect=Canvas.class.getMethod("getClipBounds").invoke(c);
            if(rect==null)return;
            Class<?> type=rect.getClass();
            float left=type.getField("left").getInt(rect),top=type.getField("top").getInt(rect);
            float right=type.getField("right").getInt(rect),bottom=type.getField("bottom").getInt(rect);
            clipArea=new Bounds(left,top,Math.max(0,right-left),Math.max(0,bottom-top));
            area=intersection(contentArea,clipArea);
        }catch(Exception ignored){ /* Host render stubs may not expose Android clip bounds. */ }
        layout();
    }
    private float gap(){return Math.max(4f,Math.min(theme.layoutSpacing().verticalGap(),Math.min(area.width,area.height)*.05f));}
    private static final String[] TAB_IDS={"diagnostics.tab.navigation","diagnostics.tab.carplay","diagnostics.tab.vehicle","diagnostics.tab.connectivity","diagnostics.tab.bindings"};
    private float tabHeight(){float size=14;for(String id:TAB_IDS)size=Math.max(size,theme.textElementSize(id,14,"diagnostics"));return Math.max(32f,size*2.5f);}
    private float pagerTextSize(){return theme.textElementSize("diagnostics.vehicle.pager.hint",11,"diagnostics");}
    private void layout(){
        if(area==null)return;
        float spacing=gap();tabsTop=area.y+spacing*.5f;tabsHeight=Math.min(tabHeight(),Math.max(0,area.height-spacing));
        bodyTop=tabsTop+tabsHeight+spacing;bodyBottom=area.y+area.height;
        if(diagnosticTab==2){
            pagerBaseline=area.y+area.height-spacing*.5f;
            pagerTop=pagerBaseline-pagerTextSize()-spacing*.5f;
            bodyBottom=Math.max(bodyTop,pagerTop-spacing);
        }
    }
    // Resolve individual panel edges and text anchors without transforming the canvas.
    private float x(float anchor){return area.atX((anchor-18)/764f);}
    // Keep a visible breathing gap below the tab track while retaining the
    // content area's bottom edge for the full-height panels.
    private float y(float anchor){return bodyTop+(anchor-112f)*(bodyBottom-bodyTop)/(468f-112f);}
    private float yAnchor(float coordinate){
        float range=bodyBottom-bodyTop;
        return range<=0?112f:112f+(coordinate-bodyTop)*356f/range;
    }
    private Bounds bounds(float x,float y,float w,float h){
        return new Bounds(x(x),y(y),area.width*w/764f,(bodyBottom-bodyTop)*h/356f);
    }
    private Bounds tab(int i){
        float inset=4,width=(area.width-2*inset)/5;
        return new Bounds(area.x+inset+i*width,tabsTop,width,tabsHeight);
    }
    private Bounds serviceButton(float y){float inset=cardInset();return bounds(409+inset,y,inset>0?373-2*inset:365,36);}
    private Bounds vehicleSource(){return serviceButton(292);}
    public boolean vehicleSourceHit(float x,float y){return diagnosticTab==4&&vehicleSource().contains(x,y);}
    private boolean renderEngineSwitch;
    private String renderEngineFailure="";
    /** Hosts without their own switch leave this off, and the button is not drawn. */
    public void setRenderEngineSwitch(boolean available,String failure){renderEngineSwitch=available;renderEngineFailure=failure==null?"":failure;}
    private Bounds renderEngine(){return serviceButton(340);}
    public boolean renderEngineHit(float x,float y){return renderEngineSwitch&&diagnosticTab==4&&renderEngine().contains(x,y);}
    private Bounds wifi(){return bounds(244,118,135,36);}
    public boolean wifiSettingsHit(float x,float y){return diagnosticTab==3&&wifi().contains(x,y);}
    public boolean dispatchAction(float x,float y,ControlActionRouter.Listener listener){
        Bounds b;String id;
        if(diagnosticTab==3){b=wifi();id="diagnostics.connectivity.wifi.button";}
        else return false;
        return ControlActionRouter.activate(new ControlWidget(b.x,b.y,b.width,b.height,"",id,true,false),x,y,listener);
    }
    public boolean select(float downX,float downY,float x,float y){
        for(int i=0;i<5;i++)if(tab(i).contains(x,y)&&tab(i).contains(downX,downY)){diagnosticTab=i;return true;}
        return false;
    }
    public boolean swipeVehiclePage(float downX,float downY,float x,float y){
        if(diagnosticTab!=2||area==null)return false;
        float dx=x-downX,dy=y-downY;
        if(Math.abs(dx)<48||Math.abs(dx)<Math.abs(dy)*1.3f)return false;
        if(downY<bodyTop||y<bodyTop||downY>bodyBottom||y>bodyBottom)return false;
        vehicleDiagnosticPage=dx<0?1:0;
        return true;
    }
    public void draw(Canvas c,Telemetry.Sample[] samples,JsDiagState.Snapshot diagnostic,Telemetry.DctTemperatures dct,MediaState.Snapshot media,String libraryStatus,String processStatus,BluetoothRuntimeProbe.Snapshot bluetoothStatus){this.samples=samples;this.diagnostic=diagnostic;this.media=media;this.carPlayLibraryStatus=libraryStatus;this.carPlayProcessStatus=processStatus;if(bluetoothStatus!=null)this.bluetoothStatus=bluetoothStatus;captureClip(c);drawDiagnostics(c,dct);}
    private void box(Canvas c,float l,float t,float r,float b,int color){paint.setColor(color);c.drawRect(l,t,r,b,paint);}
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){panel(c,bounds(x,y,w,h),fill,edge);}
    private void panel(Canvas c,Bounds b,int fill,int edge){
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)){
            widgetBridge.updateBackdrop(resources,theme,SurfaceRole.PANEL,0,0,1);
            widgetBridge.engineFor(theme,SurfaceRole.PANEL).drawBox(c,new BoxWidget(b.x,b.y,b.width,b.height),widgetBridge.boxStyle(theme,SurfaceRole.PANEL,fill,edge,-1,1),widgetBridge.paint());
        }else surface.panelWithLegacy(c,theme,paint,b.x,b.y,b.width,b.height,fill,edge);
    }
    private void bodyPanel(Canvas c,float x,float top,float width){
        float left=x(x),yTop=y(top);
        panel(c,new Bounds(left,yTop,area.width*width/764f,Math.max(0,bodyBottom-yTop)),
                ThemePalette.panel(theme,0xff101315),ThemePalette.stroke(theme,0xff303638));
    }
    private String observed(int state,String yes,String no){return UiText.t(state==1?yes:state==0?no:"미확인");}
    private String wifiRadio(int state){
        switch(state){case 0:return UiText.t("꺼지는 중");case 1:return UiText.t("꺼짐");case 2:return UiText.t("켜지는 중");
            case 3:return UiText.t("켜짐");case -2:return UiText.t("권한 오류");default:return UiText.t("미확인");}
    }
    private String diagnosticSample(int index,String unit,boolean candidate){
        Telemetry.Sample s=samples[index];
        if(!s.hasDisplayValue())return "—";
        String prefix=(candidate?UiText.t("후보")+" ":"");
        return prefix+String.format(Locale.US,index==Telemetry.BAT_VOLTAGE?"%.2f":"%.0f",s.value)+unit;
    }
    private void dctTemperatureRow(Canvas c,Telemetry.DctTemperatures dct){
        String id="diagnostics.vehicle.dct.temperature";
        fittedItem(c,id+".title",UiText.t("DCT 온도"),544,194,12,96,ThemePalette.secondary(theme,0xff91a5ae));
        if(Float.isNaN(dct.oddC)&&Float.isNaN(dct.evenC)){
            fittedItem(c,id+".value",UiText.t("미수신"),643,194,12,130,ThemePalette.primary(theme,0xffe1edf2));return;
        }
        String left=Float.isNaN(dct.oddC)?"—":String.format(Locale.US,"%.0f",dct.oddC);
        String right=Float.isNaN(dct.evenC)?"—":String.format(Locale.US,"%.0f",dct.evenC);
        String[] ids=dct.single?new String[]{id+".candidate",id+".left",id+".unit"}:new String[]{id+".candidate",id+".left",id+".separator",id+".right",id+".unit"};
        String[] values=dct.single?new String[]{UiText.t("후보")+" ",left," °C"}:new String[]{UiText.t("후보")+" ",left," / ",right," °C"};
        fittedSequence(c,ids,values,643,194,12,130,ThemePalette.primary(theme,0xffe1edf2));
    }
    /** The new engine keeps card content off the card edge; legacy rows start at the edge. */
    private float cardInset(){return WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)?14:0;}
    private void fittedItem(Canvas c,String id,String value,float x,float y,float size,float width,int color){
        boolean bold=theme.textElementBold(id,"diagnostics");
        size=theme.textElementSize(id,size,"diagnostics");width*=area.width/764f;
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));
        paint.setTextSize(size);float measured=paint.measureText(value);
        if(measured>width)paint.setTextSize(size*width/measured);
        paint.setColor(color);com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)){
            widgetBridge.engineFor(theme,SurfaceRole.PANEL).drawText(c,
                new TextWidget(x(x),y(y),id,value,paint.getTextSize()).withLayout(Paint.Align.LEFT,bold,Math.max(0,width),paint.getTypeface()),
                widgetBridge.textStyle(theme,color),widgetBridge.paint());
        }else c.drawText(value,x(x),y(y),paint);
    }
    private void fittedPair(Canvas c,String valueId,String value,String unitId,String unit,float x,float y,float size,float width,int color){
        boolean valueBold=theme.textElementBold(valueId,"diagnostics"),unitBold=theme.textElementBold(unitId,"diagnostics");
        Typeface valueFace=resources==null?(valueBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(valueId,"diagnostics");
        Typeface unitFace=resources==null?(unitBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(unitId,"diagnostics");
        float valueSize=theme.textElementSize(valueId,size,"diagnostics"),unitSize=theme.textElementSize(unitId,size,"diagnostics");
        paint.setTypeface(valueFace);paint.setTextSize(valueSize);float valueWidth=paint.measureText(value);
        paint.setTypeface(unitFace);paint.setTextSize(unitSize);float unitWidth=paint.measureText(unit);
        float fit=Math.min(1f,Math.max(0,width*area.width/764f)/Math.max(1f,valueWidth+unitWidth));
        paint.setTextAlign(Paint.Align.LEFT);paint.setColor(color);paint.setTypeface(valueFace);paint.setTextSize(valueSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(valueId,paint.getTextSize());c.drawText(value,x(x),y(y),paint);
        paint.setTypeface(unitFace);paint.setTextSize(unitSize*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(unitId,paint.getTextSize());c.drawText(unit,x(x)+valueWidth*fit,y(y),paint);
    }
    private void fittedSequence(Canvas c,String[] ids,String[] values,float x,float y,float size,float width,int color){
        Typeface[] faces=new Typeface[ids.length];float[] sizes=new float[ids.length],widths=new float[ids.length];float total=0;
        for(int i=0;i<ids.length;i++){
            boolean bold=theme.textElementBold(ids[i],"diagnostics");
            faces[i]=resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(ids[i],"diagnostics");
            sizes[i]=theme.textElementSize(ids[i],size,"diagnostics");paint.setTypeface(faces[i]);paint.setTextSize(sizes[i]);
            widths[i]=paint.measureText(values[i]);total+=widths[i];
        }
        float fit=Math.min(1f,Math.max(0,width*area.width/764f)/Math.max(1f,total)),left=x(x);
        paint.setTextAlign(Paint.Align.LEFT);paint.setColor(color);
        for(int i=0;i<ids.length;i++){paint.setTypeface(faces[i]);paint.setTextSize(sizes[i]*fit);com.veloster.dashboard.theme.ThemeTextMetrics.record(ids[i],paint.getTextSize());c.drawText(values[i],left,y(y),paint);left+=widths[i]*fit;}
    }
    private void diagRowItem(Canvas c,String id,float x,float y,String label,String value){
        fittedItem(c,id+".title",UiText.t(label),x+cardInset(),y,14,150-cardInset(),ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,id+".value",value,x+165,y,15,190,ThemePalette.primary(theme,0xffe1edf2));
    }
    private String diagAge(long age){
        if(age<0||age==Long.MAX_VALUE)return "—";
        return age<10000?String.format(Locale.US,"%.1fs",age/1000f):age/1000+"s";
    }
    private String diagError(int error){return UiText.t(error==1?"권한 오류":error==2?"형식 오류":error==3?"조회 실패":"오류 없음");}
    private String observerState(int state){return state==2?UiText.t("조회 실패"):observed(state,"등록됨","미등록");}
    private String serviceState(int state){return state==2?UiText.t("조회 실패"):observed(state,"Binder 연결됨","없음/접근 불가");}
    private String sampleState(Telemetry.Sample sample){
        return UiText.t(!sample.seen?"미수신":sample.stale?"만료":sample.held?"보관값":sample.valid?"유효":"무효 수신");
    }
    private void diagNote(Canvas c,String id,String key,float y){
        int color=ThemePalette.secondary(theme,0xff91a5ae);
        if(!WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)){fittedItem(c,id,UiText.t(key),32,y,13,736,color);return;}
        // The new engine wraps a note at the bottom of the card it belongs to.
        float left=id.endsWith(".dipo")?423:32,size=theme.textElementSize(id,12,"diagnostics"),width=area.width*345/764f;
        boolean bold=theme.textElementBold(id,"diagnostics");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));
        paint.setTextSize(size);
        java.util.ArrayList<String> lines=new java.util.ArrayList<String>();String line="";
        for(String word:UiText.t(key).split(" ")){
            String next=line.length()==0?word:line+" "+word;
            if(line.length()>0&&paint.measureText(next)>width){lines.add(line);line=word;}else line=next;
        }
        lines.add(line);
        float baseline=bodyBottom-8-(lines.size()-1)*size*1.25f;
        for(String each:lines){fittedItem(c,id,each,left,yAnchor(baseline),12,345,color);baseline+=size*1.25f;}
    }
    /** The usual green is too pale on light cards. */
    private int okColor(){
        int text=theme.textPrimary,brightness=((text>>16&255)*3+(text>>8&255)*6+(text&255))/10;
        return brightness<128&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)?0xff13773c:ECO_GREEN;
    }
    private void drawDiagnostics(Canvas c,Telemetry.DctTemperatures dct){
        drawTabs(c);
        if(diagnosticTab==1){drawCarPlay(c);return;}
        if(diagnosticTab==2){
            if(vehicleDiagnosticPage==0)drawVehicleDiagnostics(c,dct);else drawLightingDiagnostics(c);
            drawVehiclePager(c);return;
        }
        if(diagnosticTab==3){drawConnectivityDiagnostics(c);return;}
        bodyPanel(c,18,112,373);bodyPanel(c,409,112,373);
        if(diagnosticTab==4){drawBindings(c);return;}
        textItem(c,"diagnostics.navigation.title",UiText.t("내비 수신"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        textItem(c,"diagnostics.hud.title",UiText.t("HUD 정보"),423,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        String source=UiText.t(diagnostic.routeSource==1?"초기 sticky":diagnostic.routeSource==0?"방송 수신":"미확인");
        String[] labels={"경로 방송 관찰","경로 방송값","방송 종류","정수 수신 횟수","마지막 방송 경과","잘못된 방송 횟수","방송 오류","내비 관찰","내비 상태값","정수 조회 횟수","변경 알림 횟수","조회 / 알림 경과","내비 오류"};
        String[] values={observerState(diagnostic.routeWatch),diagnostic.routeNotice==1?String.valueOf(diagnostic.routeValue):UiText.t(diagnostic.routeNotice==0?"대기 중":"미확인"),
            source,String.valueOf(diagnostic.routeCount),diagAge(diagnostic.routeAgeMs),String.valueOf(diagnostic.routeInvalidCount),diagnostic.routeDetachFailed?UiText.t("해제 실패"):diagError(diagnostic.routeError),
            observerState(diagnostic.nav),diagnostic.navValueKnown?String.valueOf(diagnostic.navValue):UiText.t("미확인"),String.valueOf(diagnostic.navQueryCount),
            String.valueOf(diagnostic.navNoticeCount),diagAge(diagnostic.navAgeMs)+" / "+diagAge(diagnostic.navNoticeAgeMs),diagnostic.navDetachFailed?UiText.t("해제 실패"):diagError(diagnostic.navError)};
        String[] rowIds={"diagnostics.navigation.route_observer","diagnostics.navigation.route_value","diagnostics.navigation.route_source","diagnostics.navigation.route_count","diagnostics.navigation.route_age","diagnostics.navigation.route_invalid","diagnostics.navigation.route_error","diagnostics.navigation.nav_observer","diagnostics.navigation.nav_value","diagnostics.navigation.nav_query_count","diagnostics.navigation.nav_notice_count","diagnostics.navigation.nav_age","diagnostics.navigation.nav_error"};
        for(int i=0;i<labels.length;i++)diagRowItem(c,rowIds[i],18,160+i*20,labels[i],values[i]);
        diagRowItem(c,"diagnostics.hud.installed",409,170,"HUD 장착",UiText.t("사용자 확인"));
        diagRowItem(c,"diagnostics.hud.service",409,194,"DiPO 서비스",UiText.t(diagnostic.dipoService));
        diagRowItem(c,"diagnostics.hud.raw",409,218,"DiPO 안내 원값",UiText.t(diagnostic.dipoStatus));
        diagRowItem(c,"diagnostics.hud.error",409,242,"DiPO 조회 오류",UiText.t(diagnostic.dipoError));
        diagRowItem(c,"diagnostics.hud.age",409,266,"마지막 DiPO 조회",diagAge(diagnostic.dipoAgeMs));
        diagRowItem(c,"diagnostics.hud.direction",409,290,"방향 · 거리 수신",UiText.t("미검증"));
        diagRowItem(c,"diagnostics.hud.output",409,314,"HUD 출력",UiText.t("미검증"));
        diagNote(c,"diagnostics.navigation.note.dipo","DiPO 값은 안내 상태 후보이며 방향·거리 payload가 아닙니다.",448);
        diagNote(c,"diagnostics.navigation.note.route","경로 변경 전후의 정수값과 수신 횟수를 대조하세요.",468);
    }
    private void drawTabs(Canvas c){
        float stripY=tabsTop,stripH=tabsHeight,inset=4,segment=(area.width-2*inset)/5;
        String[] labels={UiText.t("HUD · 내비"),"CarPlay",UiText.t("차량"),UiText.t("연결"),"Bindings"};
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)&&segment>0&&stripH>0){
            panel(c,new Bounds(area.x,stripY,area.width,stripH),theme.panel,theme.stroke);
            float edge=Math.min(inset,stripH/4);
            for(int i=0;i<labels.length;i++){
                Bounds b=new Bounds(area.x+inset+i*segment,stripY+edge,segment,stripH-2*edge);
                if(i==diagnosticTab)widgetButtonSurface(c,b,true);
                widgetButtonLabel(c,TAB_IDS[i],labels[i],b,i==diagnosticTab?ThemePalette.primary(theme,0xffe1edf2):ThemePalette.secondary(theme,0xff91a5ae));
            }
            return;
        }
        surface.tabs(c,theme,paint,area.x,stripY,area.width,stripH,5,diagnosticTab);
        for(int i=0;i<labels.length;i++){
            String label=labels[i],id=TAB_IDS[i];boolean bold=theme.textElementBold(id,"diagnostics");
            paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));
            float size=theme.textElementSize(id,14,"diagnostics"),left=area.x+inset+i*segment;
            paint.setTextSize(size);float measured=paint.measureText(label),max=segment-12;
            if(measured>max)size*=max/measured;
            paint.setTextSize(size);measured=paint.measureText(label);
            paint.setColor(diagnosticTab==i?ThemePalette.primary(theme,0xffe1edf2):ThemePalette.secondary(theme,0xff91a5ae));
            com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());c.drawText(label,left+(segment-measured)/2,stripY+stripH/2+5,paint);
        }
    }
    private String mediaObserverState(String status){
        if("registered".equals(status))return UiText.t("등록됨");
        if("stopped".equals(status))return UiText.t("미등록");
        if("permission denied".equals(status))return UiText.t("권한 오류");
        if("error".equals(status))return UiText.t("조회 실패");
        return UiText.t("미확인");
    }
    private void drawCarPlay(Canvas c){
        bodyPanel(c,18,112,373);bodyPanel(c,409,112,373);
        textItem(c,"diagnostics.carplay.media.title",UiText.t("CarPlay 미디어"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        textItem(c,"diagnostics.carplay.link.title",UiText.t("iAP2 연결 진단"),423,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        JsDiagState.SourceSnapshot source=diagnostic.source("media.3");
        boolean active=media!=null&&"CarPlay".equals(media.source);
        diagRowItem(c,"diagnostics.carplay.media.observer",18,170,"미디어 관찰",mediaObserverState(source.status));
        diagRowItem(c,"diagnostics.carplay.media.count",18,202,"방송 수신 횟수",String.valueOf(source.count));
        diagRowItem(c,"diagnostics.carplay.media.age",18,234,"마지막 방송 경과",diagAge(source.ageMs));
        diagRowItem(c,"diagnostics.carplay.media.track",18,266,"곡명",active&&media.title.length()>0?media.title:"—");
        diagRowItem(c,"diagnostics.carplay.media.artist",18,298,"가수",active&&media.artist.length()>0?media.artist:"—");
        diagRowItem(c,"diagnostics.carplay.media.position",18,330,"재생 시간",active&&media.positionMs>=0?diagAge(media.positionMs):"—");
        diagRowItem(c,"diagnostics.carplay.media.duration",18,362,"전체 시간",active&&media.durationMs>=0?diagAge(media.durationMs):"—");
        diagRowItem(c,"diagnostics.carplay.link.library",409,170,"libiap2.so 파일",UiText.t(carPlayLibraryStatus));
        diagRowItem(c,"diagnostics.carplay.link.process",409,202,"프로세스 로드",UiText.t(carPlayProcessStatus));
        diagNote(c,"diagnostics.carplay.note.media","미디어 방송은 CarPlay 링크나 TBT 원본의 증거가 아닙니다.",448);
    }
    private void drawVehicleDiagnostics(Canvas c,Telemetry.DctTemperatures dct){
        bodyPanel(c,18,112,500);bodyPanel(c,530,112,252);
        textItem(c,"diagnostics.vehicle.signals.title",UiText.t("신호별 수신 · 유효성"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        textItem(c,"diagnostics.vehicle.signals.header.signal",UiText.t("신호"),32,163,12,ThemePalette.secondary(theme,0xff91a5ae),false);
        textItem(c,"diagnostics.vehicle.signals.header.status",UiText.t("상태"),190,163,12,ThemePalette.secondary(theme,0xff91a5ae),false);
        textItem(c,"diagnostics.vehicle.signals.header.value",UiText.t("값"),294,163,12,ThemePalette.secondary(theme,0xff91a5ae),false);
        int[] indices={Telemetry.BAT_VOLTAGE,Telemetry.BAT_SOC,Telemetry.TPMS_FL,Telemetry.TPMS_FR,Telemetry.TPMS_RL,Telemetry.TPMS_RR,1,10,11,12};
        String[] signalIds={"battery_voltage","battery_charge","tire_front_left","tire_front_right","tire_rear_left","tire_rear_right","oil_temperature","brake_pressure","lateral_acceleration","longitudinal_acceleration"};
        for(int row=0;row<indices.length;row++){
            int i=indices[row];Telemetry.Sample s=samples[i];float y=184+row*21;
            fittedItem(c,"diagnostics.vehicle.signal."+signalIds[row]+".title",UiText.t(Telemetry.LABELS[i]),32,y,13,148,ThemePalette.primary(theme,0xffe1edf2));
            fittedItem(c,"diagnostics.vehicle.signal."+signalIds[row]+".status",sampleState(s),190,y,13,96,!s.seen?ThemePalette.secondary(theme,0xff91a5ae):s.valid?okColor():s.held?ThemePalette.accent(theme,0xffa4d9ef):ThemePalette.critical(theme,0xffff4059));
            String reading="—",unit="";
            if(s.hasDisplayValue()){reading=String.format(Locale.US,i==Telemetry.BAT_VOLTAGE?"%.2f":i==11||i==12?"%+.2f":"%.1f",s.value);unit=" "+Telemetry.UNITS[i];}
            String id="diagnostics.vehicle.signal."+signalIds[row];
            fittedPair(c,id+".value",reading,id+".unit",unit,294,y,13,188,ThemePalette.primary(theme,0xffe1edf2));
        }
        textItem(c,"diagnostics.vehicle.dct.title",UiText.t("DCT 관측"),544,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        compactDiagRow(c,"diagnostics.vehicle.dct.transmission",544,170,"변속기 종류",dct.transmissionSetting==1?"DCT":dct.transmissionSetting==2?"MT":dct.dctEstimate?"DCT (test)":"MT (test)");
        dctTemperatureRow(c,dct);
        compactDiagRow(c,"diagnostics.vehicle.dct.service",544,218,"DCT 서비스",connectionState(diagnostic.dctService));
        compactDiagRow(c,"diagnostics.vehicle.dct.speed",544,242,"차량 속도",diagnosticSample(7," km/h",false));
        compactDiagRow(c,"diagnostics.vehicle.dct.clutch",544,266,"클러치 수명",UiText.t("미검증"));
        fittedItem(c,"diagnostics.vehicle.dct.note",UiText.t("온도는 기존 진단 응답만 표시합니다."),544,326,10,220,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.vehicle.signals.note",UiText.t("값·상태·수신 횟수와 경과를 표시합니다. 보관값은 현재 실측값이 아닙니다."),32,397,11,476,ThemePalette.secondary(theme,0xff91a5ae));
    }
    private void drawLightingDiagnostics(Canvas c){
        bodyPanel(c,18,112,373);bodyPanel(c,409,112,373);
        if("js-api".equals(diagnostic.source("vehicle_source").status)){
            textItem(c,"diagnostics.lighting.unsupported",UiText.t("라이트 스위치")+" · "+UiText.t("제공 안 함"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
            return;
        }
        boolean seen=diagnostic.lightingByte3>=0&&diagnostic.lightingByte4>=0;
        int b3=diagnostic.lightingByte3,b4=diagnostic.lightingByte4;
        textItem(c,"diagnostics.lighting.switch.title",UiText.t("라이트 스위치"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        textItem(c,"diagnostics.lighting.switch.status",UiText.t(seen?"마지막 수신값":"미수신"),32,163,12,seen?okColor():ThemePalette.secondary(theme,0xff91a5ae),true);
        int selected=seen?(b4>>6)&3:-1;
        String[] modes={UiText.t("꺼짐"),UiText.t("미등"),UiText.t("하향등"),"AUTO"};
        fittedPair(c,"diagnostics.lighting.switch.state.title",UiText.t("스위치 상태")+": ","diagnostics.lighting.switch.state.value",seen?modes[selected]:"—",190,163,12,180,ThemePalette.primary(theme,0xffe1edf2));
        String[] modeIds={"off","parking","low_beam","auto"};
        for(int i=0;i<modes.length;i++){
            float left=32+i*84;
            boolean active=i==selected;
            int edge=active?ThemePalette.accent(theme,0xffa4d9ef):ThemePalette.stroke(theme,0xff303638);
            int fill=ThemePalette.panel(theme,active?0xff18242a:0xff101315);
            panel(c,left,179,78,61,fill,edge);
            fittedItem(c,"diagnostics.lighting.switch.mode."+modeIds[i]+".title",modes[i],left+8,204,12,62,active?ThemePalette.accent(theme,0xffa4d9ef):ThemePalette.secondary(theme,0xff91a5ae));
            fittedItem(c,"diagnostics.lighting.switch.mode."+modeIds[i]+".code","SW "+i,left+8,224,10,62,ThemePalette.secondary(theme,0xff91a5ae));
        }
        String raw=seen?hexByte(b3)+" / "+hexByte(b4):UiText.t("미수신");
        fittedItem(c,"diagnostics.lighting.payload.title",UiText.t("원시 payload b3/b4"),32,267,12,142,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.payload.value",raw,177,267,12,198,ThemePalette.primary(theme,0xffe1edf2));
        fittedSequence(c,new String[]{"diagnostics.lighting.receive.count.title","diagnostics.lighting.receive.count.value","diagnostics.lighting.receive.separator","diagnostics.lighting.receive.age.title","diagnostics.lighting.receive.age.value"},
            new String[]{UiText.t("수신 횟수")+" ",String.valueOf(diagnostic.lightingCount),"  ·  ",UiText.t("마지막 수신")+" ",diagAge(diagnostic.lightingAgeMs)},32,289,11,340,ThemePalette.secondary(theme,0xff91a5ae));
        box(c,x(32),y(305),x(377),y(306),ThemePalette.stroke(theme,0xff303638));
        textItem(c,"diagnostics.lighting.sensor.title",UiText.t("주변광 센서 후보 · CGW3"),32,329,13,ThemePalette.primary(theme,0xffe1edf2),true);
        fittedItem(c,"diagnostics.lighting.sensor.names","Photosensor LH / RH",32,352,12,330,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.sensor.scale",UiText.t("DBC 배율 78.125 / count · 단위 미확인"),32,374,11,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.sensor.unmapped",UiText.t("현재값 — · HSCAN 수신 매핑 미확인"),32,396,11,340,ThemePalette.secondary(theme,0xff91a5ae));

        textItem(c,"diagnostics.lighting.lamps.title",UiText.t("램프 상태 비트"),423,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        lightStateRow(c,"diagnostics.lighting.lamp.low_beam",178,"하향등","b3.7",seen?(b3>>7)&1:-1);
        lightStateRow(c,"diagnostics.lighting.lamp.high_beam",215,"상향등","b4.0",seen?b4&1:-1);
        lightStateRow(c,"diagnostics.lighting.lamp.auto",252,"AUTO 상태","b4.5",seen?(b4>>5)&1:-1);
        box(c,x(423),y(275),x(768),y(276),ThemePalette.stroke(theme,0xff303638));
        textItem(c,"diagnostics.lighting.mapping.title",UiText.t("CGW1 DBC 비트 대응"),423,300,13,ThemePalette.primary(theme,0xffe1edf2),true);
        boolean spread=WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS);
        fittedItem(c,"diagnostics.lighting.mapping.headlamps","HeadLampLow · HeadLampHigh",423,324,11,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.mapping.switch_bits","ALightStat · LightSwState [b4.7:6]",423,345,11,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.mapping.warning",UiText.t("실차 bit 정렬 미검증"),423,spread?366:375,11,340,ThemePalette.accent(theme,0xffa4d9ef));
        fittedItem(c,"diagnostics.lighting.mapping.explanation",UiText.t("AUTO 모드와 실제 점등은 별도 신호입니다."),423,spread?386:388,11,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.lighting.mapping.compare",UiText.t("수신 payload와 CGW1 DBC를 차량에서 대조하세요."),423,spread?406:404,10,340,ThemePalette.secondary(theme,0xff91a5ae));
    }
    private void lightStateRow(Canvas c,String id,float top,String label,String bit,int state){
        float baseline=top;
        fittedItem(c,id+".title",UiText.t(label),423,baseline,13,132,ThemePalette.primary(theme,0xffe1edf2));
        fittedItem(c,id+".bit",bit,566,baseline,11,72,ThemePalette.secondary(theme,0xff91a5ae));
        boolean active=state==1;
        int fill=ThemePalette.panel(theme,active?0xff18242a:0xff101315);
        int edge=active?ThemePalette.accent(theme,0xffa4d9ef):ThemePalette.stroke(theme,0xff303638);
        panel(c,680,top-19,88,27,fill,edge);
        fittedItem(c,id+".status",UiText.t(state<0?"미수신":active?"켜짐":"꺼짐"),690,baseline,11,68,
            state<0?ThemePalette.secondary(theme,0xff91a5ae):active?okColor():ThemePalette.secondary(theme,0xff91a5ae));
    }
    private void drawVehiclePager(Canvas c){
        box(c,x(32),pagerTop,x(377),pagerTop+1,ThemePalette.stroke(theme,0xff303638));
        box(c,x(423),pagerTop,x(768),pagerTop+1,ThemePalette.stroke(theme,0xff303638));
        float baseline=yAnchor(pagerBaseline);
        fittedItem(c,"diagnostics.vehicle.pager.position",(vehicleDiagnosticPage+1)+" / 2",352,baseline,12,42,ThemePalette.accent(theme,0xffa4d9ef));
        fittedItem(c,"diagnostics.vehicle.pager.hint",UiText.t("좌우로 밀어 페이지 이동"),402,baseline,11,220,ThemePalette.secondary(theme,0xff91a5ae));
    }
    private String hexByte(int value){return String.format(Locale.US,"%02X",value&255);}
    private void compactDiagRow(Canvas c,String id,float x,float y,String label,String value){
        fittedItem(c,id+".title",UiText.t(label),x,y,12,96,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,id+".value",value,x+99,y,12,130,ThemePalette.primary(theme,0xffe1edf2));
    }
    private void wideDiagRow(Canvas c,String id,float x,float y,String label,String value){
        fittedItem(c,id+".title",UiText.t(label),x,y,12,96,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,id+".value",value,x+99,y,12,244,ThemePalette.primary(theme,0xffe1edf2));
    }
    private String connectionState(String status){
        if("registered".equals(status)||"connected".equals(status))return UiText.t("연결됨");
        if("unknown".equals(status)||"connecting".equals(status))return "—";
        return UiText.t("연결 안 됨");
    }
    private String serviceAvailability(int state){
        return state<0?"—":UiText.t(state==1?"연결 상태 미확인":"연결 안 됨");
    }
    private void drawBindings(Canvas c){
        textItem(c,"diagnostics.bindings.vehicle.title",UiText.t("차량 연결"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        textItem(c,"diagnostics.bindings.service.title",UiText.t("서비스"),423,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        String[] keys={"bcm","nmode","speed","pgs","hscan","media"};
        String[] names={"BCM","N Mode","속도","후방 카메라","HSCAN","미디어"};
        String source=diagnostic.source("vehicle_source").status;
        for(int i=0;i<keys.length;i++){
            String status=diagnostic.source(keys[i]).status;
            String value="js-api".equals(source)&&status.matches("[A-Z][A-Z_]+")?status:connectionState(status);
            diagRowItem(c,"diagnostics.bindings.source."+keys[i],18,170+i*36,names[i],value);
        }
        diagRowItem(c,"diagnostics.bindings.service.dct",409,170,"DCT 서비스",connectionState(diagnostic.dctService));
        diagRowItem(c,"diagnostics.bindings.service.wifi",409,206,"Wi-Fi 서비스",serviceAvailability(diagnostic.wifiService));
        diagRowItem(c,"diagnostics.bindings.service.cluster",409,242,"클러스터 서비스",serviceAvailability(diagnostic.clusterService));
        diagRowItem(c,"diagnostics.bindings.service.micom",409,278,"MICOM 서비스",serviceAvailability(diagnostic.micom));
        if(source!=null&&(source.startsWith("legacy")||"js-api".equals(source)||"switching".equals(source))){
            String label="switching".equals(source)?UiText.t("전환 중"):"js-api".equals(source)?"js-api ("+UiText.t("시험")+")":UiText.t("기존")+source.substring("legacy".length());
            button(c,"diagnostics.bindings.vehicle_source",UiText.t("차량 데이터")+" · "+label,vehicleSource(),false,ThemePalette.accent(theme,0xffa4d9ef));
        }
        if(renderEngineSwitch){
            boolean useNew=WidgetEngineFlags.ENGINE_WIDGET_CANVAS.equals(WidgetEngineFlags.activeEngine());
            String label=useNew?UiText.t("새 엔진")+" ("+UiText.t("시험")+")":UiText.t("기존")+(renderEngineFailure.length()==0?"":" ("+renderEngineFailure+")");
            button(c,"diagnostics.bindings.render_engine",UiText.t("화면 엔진")+" · "+label,renderEngine(),false,ThemePalette.accent(theme,0xffa4d9ef));
        }
    }
    private void drawConnectivityDiagnostics(Canvas c){
        bodyPanel(c,18,112,373);bodyPanel(c,409,112,373);
        textItem(c,"diagnostics.connectivity.wifi.title",UiText.t("Wi-Fi 상태"),32,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        button(c,"diagnostics.connectivity.wifi.button",UiText.t("Wi-Fi 설정"),wifi(),false,ThemePalette.accent(theme,0xffa4d9ef));
        diagRowItem(c,"diagnostics.connectivity.wifi.feature",18,174,"Wi-Fi 기능",observed(diagnostic.wifiFeature,"선언됨","선언 안 됨"));
        diagRowItem(c,"diagnostics.connectivity.wifi.state",18,207,"Wi-Fi 상태",wifiRadio(diagnostic.wifiState));
        diagRowItem(c,"diagnostics.connectivity.wifi.observer",18,240,"Wi-Fi 알림",observed(diagnostic.wifiWatch,"등록됨","미등록"));
        diagRowItem(c,"diagnostics.connectivity.wifi.service",18,273,"Wi-Fi 서비스",serviceAvailability(diagnostic.wifiService));
        diagRowItem(c,"diagnostics.connectivity.wifi.module",18,306,"Wi-Fi 모듈",UiText.t("미검증"));
        diagRowItem(c,"diagnostics.connectivity.wifi.network",18,339,"Wi-Fi 네트워크",wifiConnection(diagnostic.wifiConnection));
        fittedItem(c,"diagnostics.connectivity.wifi.note",UiText.t("Wi-Fi 켜짐은 인터넷 연결을 뜻하지 않습니다."),32,386,12,340,ThemePalette.secondary(theme,0xff91a5ae));
        textItem(c,"diagnostics.connectivity.bluetooth.title",UiText.t("Bluetooth HAL 관찰"),423,138,16,ThemePalette.primary(theme,0xffe1edf2),true);
        wideDiagRow(c,"diagnostics.connectivity.bluetooth.controller",423,174,"컨트롤러",UiText.t(bluetoothStatus.controller));
        wideDiagRow(c,"diagnostics.connectivity.bluetooth.patch",423,207,"선택된 HCD",UiText.t(bluetoothStatus.patch));
        wideDiagRow(c,"diagnostics.connectivity.bluetooth.status",423,240,"초기화 상태",UiText.t(bluetoothStatus.status));
        wideDiagRow(c,"diagnostics.connectivity.bluetooth.time",423,273,"로그 시각",UiText.t(bluetoothStatus.time));
        wideDiagRow(c,"diagnostics.connectivity.bluetooth.active",423,306,"현재 활성 상태",UiText.t("로그 기록만으로는 미확정"));
        fittedItem(c,"diagnostics.connectivity.bluetooth.note",UiText.t("최근 bt_vendor 초기화 기록입니다. 현재 활성 칩을 보증하지 않습니다."),423,350,12,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.connectivity.bluetooth.unavailable",UiText.t("권한 거부·기록 없음은 미확인으로 표시됩니다."),423,373,12,340,ThemePalette.secondary(theme,0xff91a5ae));
        fittedItem(c,"diagnostics.connectivity.bluetooth.privacy",UiText.t("컨트롤러·HCD·fwcfg 결과만 추리며 원문 로그는 표시하지 않습니다."),423,396,11,340,ThemePalette.secondary(theme,0xff91a5ae));
    }
    private String wifiConnection(int state){return state==1?UiText.t("연결됨"):state==0?UiText.t("연결 안 됨"):state==-2?UiText.t("권한 오류"):UiText.t("미확인");}
    private void textItem(Canvas c,String id,String value,float x,float y,float size,int color,boolean ignored){
        boolean bold=theme.textElementBold(id,"diagnostics");
        paint.setColor(color);paint.setTextSize(theme.textElementSize(id,size,"diagnostics"));
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());c.drawText(value,x(x),y(y),paint);
    }
    private void widgetButtonSurface(Canvas c,Bounds b,boolean on){
        widgetBridge.updateBackdrop(resources,theme,SurfaceRole.CONTROL_BUTTON,0,0,1);
        widgetBridge.engineFor(theme,SurfaceRole.CONTROL_BUTTON).drawBox(c,new BoxWidget(b.x,b.y,b.width,b.height),
                widgetBridge.boxStyle(theme,SurfaceRole.CONTROL_BUTTON,theme.navigationFill(on),on?theme.accent:theme.stroke,-1,1),widgetBridge.paint());
    }
    private void widgetButtonLabel(Canvas c,String id,String label,Bounds b,int color){
        boolean bold=theme.textElementBold(id,"diagnostics");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));
        paint.setTextSize(theme.textElementSize(id,14,"diagnostics"));
        float width=Math.max(1f,b.width-12),measured=paint.measureText(label);
        if(measured>width)paint.setTextSize(paint.getTextSize()*width/measured);
        Paint.FontMetrics metrics=paint.getFontMetrics();
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());
        widgetBridge.engineFor(theme,SurfaceRole.CONTROL_BUTTON).drawText(c,
                new TextWidget(b.atX(.5f),b.atY(.5f)-(metrics.ascent+metrics.descent)/2,id,label,paint.getTextSize())
                        .withLayout(Paint.Align.CENTER,bold,b.width,paint.getTypeface()),widgetBridge.textStyle(theme,color),widgetBridge.paint());
    }
    private void button(Canvas c,String id,String s,Bounds b,boolean on,int accent){
        float x=b.x,y=b.y,w=b.width,h=b.height;
        float padding=Math.min(0,Math.max(0,w/2-2));
        boolean legacy=theme.materialFor(SurfaceRole.CONTROL_BUTTON).legacy();
        int fill=on?(legacy?0xff233b46:theme.panelRaised):(legacy?0xff111415:theme.panel);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.DIAGNOSTICS)&&w>0&&h>0){
            widgetButtonSurface(c,b,on);
            widgetButtonLabel(c,id,s,b,on?accent:ThemePalette.primary(theme,0xffe1edf2));
            return;
        }
        surface.drawWithLegacy(c,theme,SurfaceRole.CONTROL_BUTTON,paint,x,y,w,h,fill,
                on?accent:ThemePalette.stroke(theme,0xff303638));
        if(on)box(c,x+9,y+h-3,x+w-9,y+h-1,accent);
        boolean bold=theme.textElementBold(id,"diagnostics");float size=theme.textElementSize(id,14,"diagnostics");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"diagnostics"));paint.setTextSize(size);float measured=paint.measureText(s);
        if(measured>w-2*padding)paint.setTextSize(size*Math.max(0,w-2*padding)/measured);
        paint.setColor(on?accent:ThemePalette.secondary(theme,0xff91a5ae));com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());c.drawText(s,x+padding,y+h/2+5,paint);
    }
}
