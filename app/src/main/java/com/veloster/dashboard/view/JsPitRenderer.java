package com.veloster.dashboard.view;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;

import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.debugger.JsDiagState;
import com.veloster.dashboard.debugger.BluetoothRuntimeProbe;

import com.veloster.dashboard.view.overview.OverviewLayout;
import com.veloster.dashboard.view.overview.JsOverviewRenderer;
import com.veloster.dashboard.view.gauge.GaugeLayout;
import com.veloster.dashboard.view.gauge.JsGaugeRenderer;
import com.veloster.dashboard.view.graph.GraphLayout;
import com.veloster.dashboard.view.graph.GraphRenderer;
import com.veloster.dashboard.view.f1.JsClusterRenderer;
import com.veloster.dashboard.debugger.view.JsDiagnosticsRenderer;
import com.veloster.dashboard.view.performance.JsPerformanceRenderer;
import com.veloster.dashboard.view.glass.GlassScreen;

import com.veloster.i18n.UiText;
import com.veloster.dashboard.engine.canvas.core.WidgetInteractionController;
import com.veloster.dashboard.engine.canvas.core.WidgetTransitionState;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Path;
import android.graphics.Bitmap;
import java.util.Locale;

/** Original N/PIT drawing geometry, with only received vehicle samples as values. */
public final class JsPitRenderer {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private final WidgetTransitionState transitions=new WidgetTransitionState();
    private WidgetInteractionController interactionController;
    private long animationTime=-1L;
    private long activeUiNow;
    public void setReduceMotion(boolean value){transitions.setReduceMotion(value);glass.setReduceMotion(value);}
    public void setInteractionController(WidgetInteractionController controller){interactionController=controller;}
    public void setAnimationTime(long now){animationTime=now;}
    public boolean hasActiveAnimations(long now){return transitions.hasActive(now);}
    private void drawNavTransition(Canvas c,int activePage,float navWidth,long now){
        DashboardPage.Bounds b=DashboardPage.navigationBounds(theme,pageMenu,activePage,navWidth);
        transitions.setActiveNav(activePage,b.x,b.y,b.width,b.height,now);
        if(DockStyle.of(theme)!=DockStyle.PLAIN){
            if(transitions.isNavSliding(now))dockStyle.marker(c,theme,transitions.navY(now),transitions.navH(now));
            return;
        }
        float inset=theme.shell().dock()?2f:0f;
        if(transitions.isNavSliding(now)&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT))
            widgetBridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(transitions.navX(now)+inset,transitions.navY(now)+inset,Math.max(0,transitions.navW(now)-2*inset),Math.max(0,transitions.navH(now)-2*inset)),
                com.veloster.dashboard.engine.canvas.style.WidgetStyle.of(0x28000000|(theme.accent&0xffffff),0,theme.accent,Math.min(b.width,b.height)/4f,0),widgetBridge.paint());
    }
    private final ThemeSurface surface=new ThemeSurface();
    private final Paint paint=new Paint(3);

    private static final int BG=0xff040506,PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff91a5ae,RED=0xffff4059;
    private final JsClusterRenderer clusterRenderer=new JsClusterRenderer(surface);
    private Bitmap artwork;
    private final JsOverviewRenderer overviewRenderer=new JsOverviewRenderer(surface);
    private final JsGaugeRenderer gaugeRenderer=new JsGaugeRenderer();
    private final GraphRenderer graphRenderer=new GraphRenderer();
    private GraphLayout graphLayout;
    private GaugeLayout gaugeLayout;
    private OverviewLayout overviewLayout=new OverviewLayout();
    private ThemeSpec theme=ThemeSpec.original();
    private ThemeResources resources;
    private boolean performancePage;
    private boolean settingsPage;
    private final MenuIcons menuIcons=new MenuIcons();
    private final DockStyle dockStyle=new DockStyle();
    private DashboardPage.Menu pageMenu=new DashboardPage.Menu();
    public void setPageMenu(DashboardPage.Menu value){pageMenu=value;}
    private int mediaBarPolicy=MediaBar.DEFAULT;
    private boolean mediaNotices=true;
    private final MediaBar mediaBar=new MediaBar(surface);
    private String settingsLanguage="System / 시스템",settingsTheme="Original",settingsMenuPosition=SettingsPageRenderer.menuPositionLabel(ThemeSpec.MENU_THEME);
    private final SettingsPageRenderer settingsRenderer=new SettingsPageRenderer(surface);
    private boolean diagnosticPage;
    private JsDiagState.Snapshot diagnostic=new JsDiagState().snapshot();
    private String carPlayLibraryStatus="미확인";
    private String carPlayProcessStatus="미확인";
    private BluetoothRuntimeProbe.Snapshot bluetoothStatus=BluetoothRuntimeProbe.parse("");
    private final JsPerformanceRenderer performanceRenderer=new JsPerformanceRenderer();
    private final java.text.SimpleDateFormat clockFormat=new java.text.SimpleDateFormat("HH:mm",Locale.US);
    private long clockMinute=Long.MIN_VALUE;
    private String clockText="";
    private String clock(){
        String fixed=System.getProperty("dashboard.preview.clock");
        if(fixed!=null&&fixed.length()>0)return fixed;
        long now=System.currentTimeMillis(),minute=now/60000;
        if(minute!=clockMinute){clockMinute=minute;clockFormat.setTimeZone(java.util.TimeZone.getDefault());clockText=clockFormat.format(new java.util.Date(now));}
        return clockText;
    }
    public void setPerformancePage(boolean value){performancePage=value;}
    public void setMediaDisplay(int policy,boolean notices){mediaBarPolicy=MediaBar.normalize(policy);mediaNotices=notices;}
    public void setMediaDisplay(int policy,boolean notices,boolean controls){setMediaDisplay(policy,notices);mediaBar.setControlsVisible(controls);}
    public void setMediaDisplay(int policy,boolean notices,boolean controls,boolean icons){setMediaDisplay(policy,notices,controls);mediaBar.setButtonIcons(icons);}
    private SettingsPageRenderer.Editor settingsEditor;
    public void setSettingsEditor(SettingsPageRenderer.Editor editor){settingsEditor=editor;}
    public void setSettingsPage(boolean value,String language,String themeName,String menuPosition){settingsPage=value;settingsLanguage=language;settingsTheme=themeName;settingsMenuPosition=menuPosition;}
    public void setDiagnosticPage(boolean value,JsDiagState.Snapshot status){diagnosticPage=value;if(status!=null)diagnostic=status;}
    private final JsDiagnosticsRenderer diagnosticsRenderer=new JsDiagnosticsRenderer();
    public void diagnosticsViewport(DashboardPage.Content content){diagnosticsRenderer.viewport(content);}
    public boolean vehicleSourceHit(float x,float y){return diagnosticsRenderer.vehicleSourceHit(x,y);}
    public boolean renderEngineHit(float x,float y){return diagnosticsRenderer.renderEngineHit(x,y);}
    public void setRenderEngineSwitch(boolean available,String failure){diagnosticsRenderer.setRenderEngineSwitch(available,failure);}
    public boolean wifiSettingsHit(float x,float y){return diagnosticsRenderer.wifiSettingsHit(x,y);}
    public boolean selectDiagnosticTab(float downX,float downY,float x,float y){return diagnosticsRenderer.select(downX,downY,x,y);}
    public boolean swipeDiagnosticVehiclePage(float downX,float downY,float x,float y){return diagnosticsRenderer.swipeVehiclePage(downX,downY,x,y);}
    public void setCarPlayRuntimeStatus(String library,String process){carPlayLibraryStatus=library==null?"미확인":library;carPlayProcessStatus=process==null?"미확인":process;}
    public void setBluetoothStatus(BluetoothRuntimeProbe.Snapshot status){if(status!=null)bluetoothStatus=status;}
    public void setArtwork(Bitmap value){artwork=value;}
    public void setGaugeLayout(GaugeLayout value){gaugeLayout=value;}
    public void setGraphLayout(GraphLayout value){graphLayout=value;}
    public void setOverviewLayout(OverviewLayout value){if(value!=null)overviewLayout=value;}
    public void setTheme(ThemeSpec value){setTheme(value,null);}
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value==null?ThemeSpec.original():value;resources=assets;overviewRenderer.setTheme(theme,assets);clusterRenderer.setTheme(theme,assets);gaugeRenderer.setTheme(theme,assets);graphRenderer.setTheme(theme,assets);performanceRenderer.setTheme(theme,assets);diagnosticsRenderer.setTheme(theme,assets);glass.setTheme(theme,assets);}
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now){
        draw(c,width,height,cluster,model,now,ShiftGuide.DEFAULT);
    }
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now,int target){
        draw(c,width,height,cluster,model,now,target,false,null);
    }
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now,int target,boolean media,MediaState.Snapshot track){
        draw(c,width,height,cluster,model,now,target,media,track,DashboardPage.regions(width,height,theme,media));
    }
    void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now,int target,boolean media,MediaState.Snapshot track,DashboardPage.Regions regions){
        long uiNow=animationTime>=0L?animationTime:now;
        animationTime=-1L;
        activeUiNow=uiNow;
        boolean expanded=media&&!regions.mediaEnabled;
        boolean animateMedia=!regions.mediaEnabled&&(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)||WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA));
        widgetBridge.setInteractionContext(interactionController,uiNow);
        mediaBar.setInteractionContext(interactionController,uiNow);
        settingsRenderer.setInteractionContext(interactionController,uiNow);
        overviewRenderer.setInteractionContext(interactionController,uiNow);overviewRenderer.setTransitions(transitions,uiNow);
        clusterRenderer.setTransitions(transitions,uiNow);
        gaugeRenderer.setInteractionContext(interactionController,uiNow);gaugeRenderer.setTransitions(transitions,uiNow);
        graphRenderer.setInteractionContext(interactionController,uiNow);
        performanceRenderer.setTransitions(transitions,uiNow);
        if(animateMedia)transitions.setMediaExpanded(expanded,uiNow);
        float mediaProgress=animateMedia?transitions.mediaProgress(uiNow):(expanded?1f:0f);
        boolean pdProfile=model.pdProfile(),jsProfile=model.jsProfile();
        overviewLayout.pdProfile(pdProfile||jsProfile);overviewLayout.jsProfile(jsProfile);performanceRenderer.profile(pdProfile,jsProfile,model.jsnProfile(),model.supportedProfile());
        Telemetry.Sample[] samples=model.snapshot(now);
        if(jsProfile&&GlassScreen.supports(theme,regions)){drawGlass(c,width,height,cluster,model,samples,now,uiNow,target,track,regions);return;}
        clusterRenderer.prepare(model,samples,now,ShiftGuide.clamp(target,model.pdLayoutProfile()),false,track,artwork);
        surface.backdrop(c,theme,resources,width,height);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)){
            int veil=widgetBridge.wallpaperVeil(resources,theme);
            if(veil!=0)c.drawColor(veil);
        }
        if(!theme.shell().left()){
            c.save();c.clipRect(regions.topMenu.x,regions.topMenu.y,regions.topMenu.x+regions.topMenu.width,regions.topMenu.y+regions.topMenu.height);
            if("original".equals(theme.id)){
                box(c,0,0,width,regions.headerHeight,theme.panel);box(c,0,regions.headerHeight-1,width,regions.headerHeight,theme.stroke);
            }else{
                float outerX=theme.layoutSpacing().horizontalPadding*regions.scale,outerY=theme.layoutSpacing().verticalPadding*regions.scale;
                box(c,outerX,outerY,width-outerX,outerY+regions.headerHeight,theme.panel);box(c,outerX,outerY+regions.headerHeight-1,width-outerX,outerY+regions.headerHeight,theme.stroke);
            }
            c.scale(regions.scale,regions.scale);
            WidgetThemeBridge.pushViewport(0,0,regions.scale,width,height);
            try {
            float navWidth=regions.logicalDisplayWidth;
            int activePage=settingsPage||diagnosticPage?DashboardPage.SETTINGS:performancePage?DashboardPage.PERFORMANCE:graphLayout!=null?DashboardPage.GRAPHS:gaugeLayout!=null?DashboardPage.GAUGES:cluster?DashboardPage.F1:DashboardPage.OVERVIEW;
            drawNavTransition(c,activePage,navWidth,uiNow);
            if(pageMenu.segmented()){
                DashboardPage.Bounds group=DashboardPage.topPageMenuBounds(theme,pageMenu,navWidth);
                int current=settingsPage||diagnosticPage?-1:performancePage?DashboardPage.PERFORMANCE:
                        cluster&&gaugeLayout==null&&graphLayout==null?DashboardPage.F1:
                        gaugeLayout!=null?DashboardPage.GAUGES:graphLayout!=null?DashboardPage.GRAPHS:DashboardPage.OVERVIEW;
                surface.tabs(c,theme,paint,group.x,group.y,group.width,group.height,pageMenu.count(),DashboardPage.menuIndex(pageMenu,current));
            }
            menuButton(c,UiText.t("퍼포먼스"),DashboardPage.PERFORMANCE,performancePage,navWidth);
            menuButton(c,UiText.t("전체 조망"),DashboardPage.OVERVIEW,!settingsPage&&!diagnosticPage&&!performancePage&&!cluster&&gaugeLayout==null&&graphLayout==null,navWidth);
            menuButton(c,"F1",DashboardPage.F1,cluster&&gaugeLayout==null&&graphLayout==null,navWidth);
            menuButton(c,UiText.t("게이지"),DashboardPage.GAUGES,gaugeLayout!=null,navWidth);
            menuButton(c,UiText.t("그래프"),DashboardPage.GRAPHS,graphLayout!=null,navWidth);
            menuButton(c,UiText.t("설정"),DashboardPage.SETTINGS,settingsPage||diagnosticPage,navWidth);
            DashboardPage.Bounds topClock=DashboardPage.navigationBounds(theme,pageMenu,DashboardPage.CLOCK,navWidth);
            surface.navigationClock(c,theme,resources,paint,clock(),topClock.x,topClock.y,topClock.width,topClock.height,theme.shell().topMenuClockPosition,"shell.clock.top");
            menuButton(c,UiText.t("돌아가기"),DashboardPage.BACK,false,navWidth);
            } finally { WidgetThemeBridge.popViewport(); c.restore(); }
        }
        c.save();c.clipRect(regions.content.x,regions.content.y,regions.content.x+regions.content.width,regions.content.y+regions.content.height);
        c.translate(regions.left,regions.top);c.scale(regions.scale,regions.scale);
        surface.coordinates(regions.left,regions.top,regions.scale);
        WidgetThemeBridge.pushViewport(regions.left,regions.top,regions.scale,width,height);
        try {
        if(theme.shell().left()){
            DashboardPage.Bounds menuSurface=DashboardPage.leftMenuBounds(theme);
            if(DockStyle.of(theme)==DockStyle.ROUND_ICONS) { /* the rail is part of the background */ }
            else if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)&&theme.shell().dock()) {
                ThemeSpec.SurfaceRole role=ThemeSpec.SurfaceRole.NAVIGATION_DOCK;
                widgetBridge.updateBackdrop(resources,theme,role,0,0,1);
                widgetBridge.engineFor(theme,role).drawBox(c,new BoxWidget(menuSurface.x,menuSurface.y,menuSurface.width,menuSurface.height),widgetBridge.boxStyle(theme,role,theme.panel,theme.stroke,-1,1),widgetBridge.paint());
            } else surface.navigationMenu(c,theme,paint,menuSurface.x,menuSurface.y,menuSurface.width,menuSurface.height);
            int activePage=settingsPage||diagnosticPage?DashboardPage.SETTINGS:performancePage?DashboardPage.PERFORMANCE:graphLayout!=null?DashboardPage.GRAPHS:gaugeLayout!=null?DashboardPage.GAUGES:cluster?DashboardPage.F1:DashboardPage.OVERVIEW;
            drawNavTransition(c,activePage,800,uiNow);
            menuButton(c,UiText.t("퍼포먼스"),DashboardPage.PERFORMANCE,performancePage);
            menuButton(c,UiText.t("전체 조망"),DashboardPage.OVERVIEW,!settingsPage&&!diagnosticPage&&!performancePage&&!cluster&&gaugeLayout==null&&graphLayout==null);
            menuButton(c,"F1",DashboardPage.F1,cluster&&gaugeLayout==null&&graphLayout==null);
            menuButton(c,UiText.t("게이지"),DashboardPage.GAUGES,gaugeLayout!=null);
            menuButton(c,UiText.t("그래프"),DashboardPage.GRAPHS,graphLayout!=null);
            menuButton(c,UiText.t("설정"),DashboardPage.SETTINGS,settingsPage||diagnosticPage);
            DashboardPage.Bounds sideClock=DashboardPage.navigationBounds(theme,pageMenu,DashboardPage.CLOCK);
            surface.navigationClock(c,theme,resources,paint,clock(),sideClock.x,sideClock.y,sideClock.width,sideClock.height,"center","shell.clock.left");
            menuButton(c,UiText.t("돌아가기"),DashboardPage.BACK,false);
        }
        String page=settingsPage?"settings":diagnosticPage?"diagnostics":performancePage?"performance":graphLayout!=null?"graphs":gaugeLayout!=null?"gauges":cluster?"f1":"overview";
        boolean footer=MediaBar.footerVisible(regions,mediaBarPolicy,track)&&!expanded;
        DashboardPage.Content content=new DashboardPage.Content(theme,page,regions,footer);
        overviewLayout.viewport(regions.logicalContentWidth+regions.logicalOuterPaddingX,
            content.bodyViewportHeight+regions.logicalOuterPaddingY,regions.mediaPanelVisible);
        c.save();c.clipRect(content.x,content.y,content.x+content.width,content.y+content.height);
        if(settingsPage){if(settingsEditor!=null)settingsRenderer.draw(c,theme,resources,settingsEditor,content);else settingsRenderer.draw(c,theme,resources,settingsLanguage,model.jsProfile(),content);}
        else if(diagnosticPage){diagnosticsRenderer.viewport(content);diagnosticsRenderer.draw(c,samples,diagnostic,model.dctTemperatures(now),track,carPlayLibraryStatus,carPlayProcessStatus,bluetoothStatus);}
        else if(performancePage)performanceRenderer.draw(c,model,now,content);
        else if(graphLayout!=null){graphLayout.viewport(theme,content);graphRenderer.draw(c,model,now,graphLayout);}
        else if(gaugeLayout!=null){gaugeLayout.viewport(theme,content);gaugeRenderer.draw(c,model,now,gaugeLayout);}
        else if(cluster)clusterRenderer.drawAdaptive(c,content);
        else {overviewRenderer.draw(c,samples,overviewLayout,pdProfile,jsProfile,model.dctTemperatures(now),model.jsDriveMode(now),model.jsFuelTrial(now));}
        if(!expanded&&MediaBar.noticeVisible(regions,mediaBarPolicy,mediaNotices,track)){
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA))mediaBar.drawNotice(c,theme,resources,track,artwork,content.notice(theme));
            else clusterRenderer.drawMedia(c,content.notice(theme));
        }
        c.restore();
        if(footer){
            float footerBottom=regions.logicalHeight+regions.logicalOuterPaddingY;
            float footerTravel=Math.max(0f,footerBottom-content.footer(MediaBar.NONE).y);
            float footerOffsetY=(animateMedia&&mediaProgress>0f)?mediaProgress*footerTravel:0f;
            c.save();
            if(footerOffsetY>0f){
                c.clipRect(Math.max(0f,content.x-2f),content.y+content.height,content.x+content.width+2f,footerBottom);
                c.translate(0,footerOffsetY);
                surface.coordinates(regions.left,regions.top+footerOffsetY*regions.scale,regions.scale);
                WidgetThemeBridge.pushViewport(regions.left,regions.top+footerOffsetY*regions.scale,regions.scale,width,height);
            }
            try{mediaBar.drawAdaptive(c,theme,resources,track,artwork,false,content);}
            finally{
                if(footerOffsetY>0f){WidgetThemeBridge.popViewport();surface.coordinates(regions.left,regions.top,regions.scale);}
                c.restore();
            }
        }
        } finally { WidgetThemeBridge.popViewport(); c.restore(); }
        if(regions.mediaPanelVisible&&(regions.mediaEnabled||!animateMedia||mediaProgress>0f)){
            float dx=(!regions.mediaEnabled&&animateMedia)?(1f-mediaProgress)*(width-regions.media.x+2f):0f;
            c.save();
            if(!regions.mediaEnabled)c.clipRect(Math.max(regions.content.x+regions.content.width,regions.media.x-1f),regions.media.y,width,height);
            if(dx!=0f)c.translate(dx,0);
            surface.coordinates(dx,0,1);
            WidgetThemeBridge.pushViewport(dx,0,1,width,height);
            try { mediaBar.drawRegion(c,theme,resources,track,artwork,regions.media,regions.mediaEnabled); }
            finally { WidgetThemeBridge.popViewport(); c.restore(); }
        }
        surface.maskScreenCorners(c,theme,width,height,regions.scale);
    }
    private final GlassScreen glass=new GlassScreen();
    /** Page state and touch handling of the Glass Dock design. */
    public GlassScreen glass(){return glass;}
    /** The Glass Dock themes bring their own shell; settings, diagnostics, gauges and graphs stay inside it as they are. */
    private void drawGlass(Canvas c,final int width,final int height,boolean cluster,final Telemetry model,final Telemetry.Sample[] samples,final long now,long uiNow,int target,
                           final MediaState.Snapshot track,final DashboardPage.Regions regions){
        int page=diagnosticPage?GlassScreen.DIAGNOSTICS:settingsPage?GlassScreen.SETTINGS:graphLayout!=null?GlassScreen.GRAPHS:gaugeLayout!=null?GlassScreen.GAUGES:cluster?GlassScreen.F1:GlassScreen.DASH;
        c.save();c.scale(regions.scale,regions.scale);
        WidgetThemeBridge.pushViewport(0,0,regions.scale,width,height);
        try{
            glass.draw(c,page,model,samples,now,uiNow,target,track,artwork,mediaBar.controlsVisible(),pageMenu,clock(),new GlassScreen.Backdrop(){public void draw(Canvas canvas){
                surface.backdrop(canvas,theme,resources,800,480);
                int veil=widgetBridge.wallpaperVeil(resources,theme);
                if(veil!=0)canvas.drawColor(veil);
            }},new GlassScreen.Content(){public void draw(Canvas canvas,int id){
                surface.coordinates(0,0,regions.scale);
                DashboardPage.Content content=new DashboardPage.Content(theme,id==GlassScreen.SETTINGS?"settings":id==GlassScreen.DIAGNOSTICS?"diagnostics":id==GlassScreen.GRAPHS?"graphs":"gauges",regions,false);
                if(id==GlassScreen.DIAGNOSTICS){diagnosticsRenderer.viewport(content);diagnosticsRenderer.draw(canvas,samples,diagnostic,model.dctTemperatures(now),track,carPlayLibraryStatus,carPlayProcessStatus,bluetoothStatus);}
                else if(id==GlassScreen.SETTINGS){if(settingsEditor!=null)settingsRenderer.draw(canvas,theme,resources,settingsEditor,content);else settingsRenderer.draw(canvas,theme,resources,settingsLanguage,model.jsProfile(),content);}
                else if(id==GlassScreen.GRAPHS&&graphLayout!=null){graphLayout.viewport(theme,content);graphRenderer.draw(canvas,model,now,graphLayout);}
                else if(id==GlassScreen.GAUGES&&gaugeLayout!=null){gaugeLayout.viewport(theme,content);gaugeRenderer.draw(canvas,model,now,gaugeLayout);}
            }});
        }finally{WidgetThemeBridge.popViewport();c.restore();}
        surface.maskScreenCorners(c,theme,width,height,regions.scale);
    }
    private void box(Canvas c,float l,float t,float r,float b,int color){
        // A 1 px divider is not a surface: glass would replace the alpha of its colour.
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)&&r>=l&&b-t>1.5f){
            widgetBridge.updateBackdrop(resources,theme,ThemeSpec.SurfaceRole.PANEL,0,0,1);
            widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.PANEL).drawBox(c,new BoxWidget(l,t,r-l,b-t),widgetBridge.boxStyle(theme,ThemeSpec.SurfaceRole.PANEL,color,theme.stroke,0,0),widgetBridge.paint());
        }else{paint.setColor(color);c.drawRect(l,t,r,b,paint);}
    }
    private void menuButton(Canvas c,String label,int id,boolean on){
        menuButton(c,label,id,on,800);
    }
    private void menuButton(Canvas c,String label,int id,boolean on,float layoutWidth){
        if(!pageMenu.visible(id))return;
        DashboardPage.Bounds bounds=DashboardPage.navigationBounds(theme,pageMenu,id,layoutWidth);
        float x=bounds.x,y=bounds.y,w=bounds.width,h=bounds.height;
        boolean icons=pageMenu.icons();
        if(icons&&DockStyle.of(theme)!=DockStyle.PLAIN){
            dockStyle.button(c,theme,id,bounds,on,transitions.isNavSliding(activeUiNow),widgetBridge.feedbackFor("nav."+id));
            return;
        }
        float contentX=theme.shell().left()?x+w/2:DashboardPage.topMenuContentX(theme,bounds);
        if(pageMenu.segmented()&&!theme.shell().left()&&id<=DashboardPage.PERFORMANCE){
            InteractionFeedback fb=widgetBridge.feedbackFor("nav."+id);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)&&fb.active)
                widgetBridge.engineForMaterialName("flat").drawBoxWithFeedback(c,new BoxWidget(x,y,w,h),com.veloster.dashboard.engine.canvas.style.WidgetStyle.of((Math.round(255*.16f*fb.press)<<24)|(theme.accent&0xffffff),0,theme.accent,Math.min(w,h)/4f,0),widgetBridge.paint(),fb);
            if(icons)menuIcons.draw(c,id,contentX,y+h/2,on?theme.accent:theme.textSecondary);
            else centeredElement(c,"shell.menu.top."+menuElement(id),label,contentX,y+h/2+5,14,on?theme.accent:theme.color(com.veloster.dashboard.theme.ThemeSpec.ColorRole.ON_SURFACE_VARIANT),true);
            return;
        }
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.PIT)&&w>0&&h>0){
            ThemeSpec.SurfaceRole role=ThemeSpec.SurfaceRole.NAVIGATION_BUTTON;
            widgetBridge.updateBackdrop(resources,theme,role,0,0,1);
            if(theme.shell().dock()) {
                InteractionFeedback fb=widgetBridge.feedbackFor("nav."+id);
                boolean drawActive=on&&!transitions.isNavSliding(activeUiNow);
                if(drawActive||fb.active) widgetBridge.engineForMaterialName("flat").drawBoxWithFeedback(c,new BoxWidget(x+2,y+2,Math.max(0,w-4),Math.max(0,h-4)),
                    com.veloster.dashboard.engine.canvas.style.WidgetStyle.of((drawActive?0x28000000:(Math.round(255*.16f*fb.press)<<24))|(theme.accent&0xffffff),0,theme.accent,Math.min(w,h)/4f,0),widgetBridge.paint(),fb);
                if(!icons) { paint.setColor(on?theme.accent:theme.textSecondary); paint.setTextSize(14); c.drawText(label,contentX-paint.measureText(label)/2,y+h/2+5,paint); }
            } else {
                widgetBridge.drawBoxInteractive(c,theme,role,new BoxWidget(x,y,w,h),
                    widgetBridge.boxStyle(theme,role,theme.navigationFill(on),on?theme.accent:theme.stroke,-1,1),"nav."+id);
                if(on&&theme.navigationUnderline()&&w>18)
                    widgetBridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(x+9,y+h-3,w-18,2),
                        com.veloster.dashboard.engine.canvas.style.WidgetStyle.of(theme.accent,0,theme.accent,0,0),widgetBridge.paint());
                if(!icons&&label!=null) {
                    String el="shell.menu."+(theme.shell().left()?"left.":"top.")+menuElement(id);
                    android.graphics.Typeface face=widgetBridge.fontFor(theme,resources,el,true,"shell","shell.menu");
                    float size=theme.textElementSize(el,14,"shell","shell.menu");
                    int textColor=on?theme.accent:theme.color(com.veloster.dashboard.theme.ThemeSpec.ColorRole.ON_SURFACE_VARIANT);
                    widgetBridge.engineFor(theme,role).drawText(c,
                        new com.veloster.dashboard.engine.canvas.widget.TextWidget(contentX,y+h/2+5,el,label,size).withLayout(Paint.Align.CENTER,false,Math.max(1,w-4),face),
                        widgetBridge.textStyle(theme,textColor),widgetBridge.paint());
                }
            }
        }else surface.navigationButton(c,theme,resources,paint,icons?null:label,x,y,w,h,on,theme.accent,theme.shell().left()?"center":theme.shell().topMenuContentAlignment,
            "shell.menu."+(theme.shell().left()?"left.":"top.")+menuElement(id));
        if(icons)menuIcons.draw(c,id,contentX,y+h/2,on?theme.accent:theme.textSecondary);
    }
    private static String menuElement(int id){
        switch(id){case DashboardPage.PERFORMANCE:return "performance";case DashboardPage.OVERVIEW:return "overview";
            case DashboardPage.F1:return "f1";case DashboardPage.GAUGES:return "gauges";case DashboardPage.GRAPHS:return "graphs";
            case DashboardPage.SETTINGS:return "settings";case DashboardPage.BACK:return "back";default:return "item";}
    }
    private void centeredElement(Canvas c,String element,String value,float x,float y,float size,int color,boolean bold){
        boolean weight=theme.textElementBold(element,"shell","shell.menu");
        size=theme.textElementSize(element,size,"shell","shell.menu");paint.setTextSize(size);
        paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"shell","shell.menu"));
        paint.setColor(color);com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,x-paint.measureText(value)/2,y,paint);
    }
}
