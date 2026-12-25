package com.veloster.dashboard.view;

import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.DashboardActivity;
import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeRepository;
import com.veloster.dashboard.theme.ThemeSettingsStore;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemePreviewController;
import com.veloster.dashboard.vehicle.js.JsTransmissionSetting;
import com.veloster.dashboard.debugger.JsDiagState;
import com.veloster.dashboard.debugger.JsLogger;
import com.veloster.dashboard.debugger.JsSessionLog;
import com.veloster.dashboard.debugger.BluetoothRuntimeProbe;

import com.veloster.dashboard.view.glass.GlassFrame;
import com.veloster.dashboard.view.glass.GlassScreen;
import com.veloster.dashboard.view.glass.GlassSettings;
import com.veloster.dashboard.view.screen.ThemeScreen;
import com.veloster.dashboard.view.overview.OverviewLayout;
import com.veloster.dashboard.view.gauge.GaugeEditor;
import com.veloster.dashboard.view.gauge.GaugeLayout;
import com.veloster.dashboard.view.graph.GraphEditor;
import com.veloster.dashboard.view.graph.GraphLayout;

import com.veloster.i18n.UiText;
import com.veloster.i18n.LanguageSettings;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.lang.ref.WeakReference;

/** Opt-in in-activity panel; keeps the original content and all OEM controls alive. */
public final class DashboardView extends View implements Runnable {
    private static final Telemetry DATA=new Telemetry();
    public static Telemetry vehicleTelemetry(){return DATA;}
    public interface TransmissionListener { void changed(int value); }
    private Runnable vehicleSourceToggle;
    private TransmissionListener transmissionListener;
    public void setVehicleCallbacks(Runnable toggle,TransmissionListener listener){
        vehicleSourceToggle=toggle;
        transmissionListener=listener;
    }
    /** Presses of the ☆ button that open the dashboard; 0 leaves the button to its stock function. */
    public interface ShortcutKeySetting {int presses();String label();boolean choose(int presses);}
    private ShortcutKeySetting shortcutKey;
    public void setShortcutKeySetting(ShortcutKeySetting value){shortcutKey=value;}
    private static final JsDiagState DIAG=new JsDiagState();
    private static WeakReference<DashboardView> current=new WeakReference<DashboardView>(null);
    public static void carPlayRuntimeStatus(final String library,final String process){final DashboardView view=current.get();if(view!=null)view.post(new Runnable(){public void run(){if(current.get()!=view)return;view.jsRenderer.setCarPlayRuntimeStatus(library,process);view.invalidate();}});}
    public static void bluetoothStatus(BluetoothRuntimeProbe.Snapshot status){DashboardView view=current.get();if(view!=null){view.jsRenderer.setBluetoothStatus(status);view.invalidate();}}
    private final Activity activity;
    private final JsTransmissionSetting transmissionSetting;
    private final JsPitRenderer jsRenderer=new JsPitRenderer();
    private final com.veloster.dashboard.view.widget.WidgetThemeBridge widgetThemeBridge=
            new com.veloster.dashboard.view.widget.WidgetThemeBridge();
    private final MediaState mediaState;
    private final MediaReceiver mediaReceiver;
    private final boolean diagnosticsEnabled;
    private final ArtworkLoader artwork;
    private final GaugeLayout gaugeLayout=new GaugeLayout();
    private final GaugeEditor gaugeEditor;
    private final GraphLayout graphLayout=new GraphLayout();
    private final GraphEditor graphEditor;
    private final OverviewLayout overviewLayout=new OverviewLayout();
    private int[] overviewMigrationSignals;
    private String overviewMigrationTheme,overviewMigrationOriginal;
    private int overviewMigrationIndex;
    private final java.util.ArrayList<String> overviewMigrationIds=new java.util.ArrayList<String>();
    private final java.util.ArrayList<Integer> overviewMigrationValues=new java.util.ArrayList<Integer>();
    private String[] overviewMigrationChoices=new String[0];
    private boolean settingsVisible;
    private ThemeCatalog themeCatalog;
    private final ThemeSettingsStore themeStore;
    private ThemeSpec selectedTheme,activeTheme;
    private int menuPosition,menuDock,pedalBarStyle,brakeBarStyle,f1Order;
    private int previewThemeIndex;
    private final SettingsPageRenderer.Editor settingsEditor=new SettingsPageRenderer.Editor();
    private boolean settingsPageTouch,settingsPageDragging;
    private int settingsPageScreen;
    private float settingsPageLastY;
    private boolean selectionEditor,selectionOriginSettings;
    private int editingGaugeSlot=-1,editingGraphSlot=-1;
    private int[] gaugeDraftSignals,gaugeDraftStyles;
    private String[] gaugeDraftCardIds;
    private int graphDraftSignal,transmissionDraft;
    private com.veloster.dashboard.theme.ThemeResources activeThemeResources;
    private int overviewDown=-1;
    private final com.veloster.dashboard.engine.canvas.core.WidgetInteractionController interactionController=new com.veloster.dashboard.engine.canvas.core.WidgetInteractionController();
    private String pressedInteractionId;
    private boolean reduceMotion;
    private boolean media, touching;
    private int mediaRegionDown=MediaBar.NONE,mediaOverlayDown=MediaBar.NONE;
    private boolean sideMediaTouch,mediaOverlayTouch;
    private final DashboardPage.State pageState=new DashboardPage.State();
    private float downX,downY;
    private float shellDownX,shellDownY;
    private int shellDown=-1;
    private long lastDiagnostic;
    private long lastPolicyCheck;
    private boolean resumed;
    private long entryRequestUntil;
    private int shiftTarget;
    private DashboardPage.Menu pageMenu=new DashboardPage.Menu();
    private static final String MEDIA_BAR_POLICY="f1_media_bar_policy",MEDIA_NOTICES="media_notices",MEDIA_BUTTONS="media_buttons",MEDIA_BUTTON_STYLE="media_button_style";
    private int mediaBarPolicy=MediaBar.DEFAULT;
    private int mediaButtonStyle;
    private boolean mediaNotices=true;
    private boolean mediaButtons=true;
    private final java.util.concurrent.atomic.AtomicBoolean mediaPending=new java.util.concurrent.atomic.AtomicBoolean();
    private Button entry;
    private boolean blocked;
    private boolean standalone;
    private final Runnable editHold=new Runnable(){public void run(){
        if(!settingsVisible&&(pageState.is(DashboardPage.GAUGES)||pageState.is(DashboardPage.GRAPHS))&&touching&&!blocked&&getVisibility()==VISIBLE){
            int slot=pageState.is(DashboardPage.GRAPHS)?graphLayout.hit(downX,downY):gaugeEditor.hit(downX,downY);
            if(slot>=0){touching=false;if(pageState.is(DashboardPage.GRAPHS))beginSelectionEditor(SettingsPageRenderer.GRAPH_SIGNAL,slot);else beginSelectionEditor(SettingsPageRenderer.GAUGE_MENU,slot);}
        }
    }};
    private DashboardView(Activity a) { this(a,new MediaState(),true); }
    private DashboardView(Activity a,MediaState mediaState,boolean diagnosticsEnabled) {
        super(a);
        this.mediaState=mediaState;
        this.mediaReceiver=new MediaReceiver(mediaState);
        this.diagnosticsEnabled=diagnosticsEnabled;
        activity=a; themeCatalog=ThemeCatalog.load(a);themeStore=new ThemeSettingsStore(a);reduceMotion=themeStore.reduceMotion();menuPosition=themeStore.menuPosition();menuDock=themeStore.menuDock();pedalBarStyle=themeStore.pedalBarStyle();brakeBarStyle=themeStore.brakeBarStyle();f1Order=themeStore.f1Order();applyTheme(new ThemeRepository(themeCatalog).load(themeStore.selectedId(),ThemeRepository.SUPPORTED_SCHEMA_VERSION)); transmissionSetting=new JsTransmissionSetting(a);DATA.jsTransmissionSetting(transmissionSetting.get()); artwork=new ArtworkLoader(a,this);overviewLayout.profile(DATA.pdProfile(),DATA.jsProfile(),DATA.jsnProfile());loadOverviewSignalPreference();
        gaugeEditor=new GaugeEditor(a,gaugeLayout,new Runnable(){public void run(){invalidate();}});
        graphEditor=new GraphEditor(a,graphLayout,new Runnable(){public void run(){invalidate();}});
        for(int i=0;i<Telemetry.LABELS.length;i++)try{
            overviewLayout.style(i,a.getSharedPreferences("pit_vehicle_ui",0).getInt("overview_style_"+i,2));
        }catch(IllegalArgumentException e){/* Retain default for an invalid saved style. */}
        catch(ClassCastException e){/* Retain default for incompatible preferences. */}
        try{pageState.restore(a.getSharedPreferences("pit_vehicle_ui",0).getInt("dashboard_page",DashboardPage.OVERVIEW));}catch(ClassCastException ignored){pageState.restore(DashboardPage.OVERVIEW);}
        try{shiftTarget=ShiftGuide.clamp(a.getSharedPreferences("pit_vehicle_ui",0).getInt("shift_target",ShiftGuide.DEFAULT),DATA.pdLayoutProfile());}catch(ClassCastException ignored){shiftTarget=ShiftGuide.DEFAULT;}
        try{mediaBarPolicy=MediaBar.normalize(a.getSharedPreferences("pit_vehicle_ui",0).getInt(MEDIA_BAR_POLICY,MediaBar.DEFAULT));}catch(ClassCastException ignored){}
        try{mediaNotices=a.getSharedPreferences("pit_vehicle_ui",0).getInt(MEDIA_NOTICES,1)!=0;}catch(ClassCastException ignored){}
        try{mediaButtons=a.getSharedPreferences("pit_vehicle_ui",0).getInt(MEDIA_BUTTONS,1)!=0;}catch(ClassCastException ignored){}
        try{mediaButtonStyle=a.getSharedPreferences("pit_vehicle_ui",0).getInt(MEDIA_BUTTON_STYLE,0)==1?1:0;}catch(ClassCastException ignored){}
        try{pageMenu=new DashboardPage.Menu(a.getSharedPreferences("pit_vehicle_ui",0).getInt("page_menu_visible_mask",DashboardPage.Menu.ALL));}catch(ClassCastException ignored){}
        pageMenu.icons(activeTheme.shell().left()||themeStore.menuIcons(selectedTheme.id,selectedTheme.shell().menuIcons()));
        pageMenu.segmented(themeStore.menuShape(selectedTheme.id)==1);
        settingsRoot();setVisibility(GONE); }
    public static void attach(Activity a) {
        try {
            FrameLayout parent=(FrameLayout)a.findViewById(android.R.id.content);
            DashboardView old=current.get();
            if(old!=null && old.activity==a) return;
            final DashboardView dash=new DashboardView(a);
            parent.addView(dash,new FrameLayout.LayoutParams(-1,-1));
            Button button=new Button(a); dash.entry=button; button.setText(UiText.t("N 계기판"));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,48,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            parent.addView(button,lp);
            button.setOnClickListener(new OnClickListener() { public void onClick(View v) {
                if(!dash.blocked) dash.showDashboard();
            }});
            current=new WeakReference<DashboardView>(dash);
            android.util.Log.i("VehicleDash","attached N/PIT vehicle panel");
        } catch(RuntimeException e) { android.util.Log.e("VehicleDash","attach failed",e); }
    }
    /** Independent APK entry: no OEM view or disappearing entry button is involved. */
    public static void attachStandalone(Activity a){
        attachStandalone(a,new MediaState(),true);
    }
    /** Hosts may supply a media feed and choose whether to expose vehicle diagnostics. */
    public static DashboardView attachStandalone(Activity a,MediaState mediaState,boolean diagnosticsEnabled){
        FrameLayout parent=(FrameLayout)a.findViewById(android.R.id.content);
        DashboardView dash=new DashboardView(a,mediaState,diagnosticsEnabled);dash.standalone=true;dash.blocked=false;
        current=new WeakReference<DashboardView>(dash);
        parent.addView(dash,new FrameLayout.LayoutParams(-1,-1));dash.setVisibility(VISIBLE);
        return dash;
    }
    public static void resumeStandalone(Activity a){
        DashboardView d=current.get();if(d==null||d.activity!=a)return;
        d.resumed=true;d.artwork.open();d.mediaReceiver.start(a);
        d.policy(false,"standalone-resume");d.setVisibility(VISIBLE);
    }
    public static void pauseStandalone(Activity a){
        DashboardView d=current.get();if(d==null||d.activity!=a)return;
        d.resumed=false;d.touching=false;d.removeCallbacks(d.editHold);
        d.gaugeEditor.dismiss();d.graphEditor.dismiss();if(!DATA.jsProfile())d.mediaReceiver.stop();d.artwork.close();
    }
    public static void stopStandaloneMedia(Activity a){DashboardView d=current.get();if(d!=null&&d.activity==a)d.mediaReceiver.stop();}
    private void showDashboard(){setVisibility(VISIBLE);if(entry!=null)entry.setVisibility(GONE);bringToFront();}
    private void close() { entryRequestUntil=0;removeCallbacks(editHold);touching=false;media=false;settingsVisible=false;selectionEditor=false;gaugeEditor.dismiss();graphEditor.dismiss();setVisibility(GONE); if(entry!=null) entry.setVisibility(blocked?GONE:VISIBLE); }
    public static void consumeEntryIntent(Activity a){entryIntent(a,a.getIntent());}
    /** Explicit opt-in only; consume once and require a live unrestricted OEM response. */
    public static void entryIntent(Activity a,android.content.Intent intent){
        if(intent==null)return;
        final String key="com.veloster.vehicle.OPEN_DASHBOARD";
        try{
            if(!intent.getBooleanExtra(key,false))return;
            intent.removeExtra(key);
            DashboardView d=current.get();
            if(d==null||d.activity!=a)return;
            d.entryRequestUntil=SystemClock.elapsedRealtime()+3000;
            d.tryRequestedEntry();
        }catch(RuntimeException e){android.util.Log.e("VehicleDash","invalid dashboard entry request",e);}
    }
    private void tryRequestedEntry(){
        if(entryRequestUntil==0||!resumed)return;
        int state=RegulationState.read(activity);
        if(state==1){entryRequestUntil=0;policy(true,"entry-service");Toast.makeText(activity,UiText.t("현재 차량 표시 제한으로 N 계기판을 열 수 없습니다."),Toast.LENGTH_SHORT).show();return;}
        if(SystemClock.elapsedRealtime()>=entryRequestUntil){entryRequestUntil=0;Toast.makeText(activity,UiText.t("차량 표시 상태를 확인하지 못했습니다. N 계기판 버튼으로 다시 열어주세요."),Toast.LENGTH_SHORT).show();return;}
        if(state==0){entryRequestUntil=0;policy(false,"entry-service");showDashboard();}
    }
    public static void hide(Activity a) {
        DashboardView d=current.get(); if(d!=null && d.activity==a) d.close();
    }
    public static void resume(Activity a,boolean cachedRestriction){
        attach(a);DashboardView d=current.get();
        if(d!=null&&d.activity==a){d.resumed=true;d.lastPolicyCheck=SystemClock.elapsedRealtime();regulation(a,cachedRestriction);d.tryRequestedEntry();android.util.Log.i("VehicleDash","entry resume cachedRestriction="+cachedRestriction);}
    }
    public static void pause(Activity a){DashboardView d=current.get();if(d!=null&&d.activity==a){d.resumed=false;d.close();}}
    private void policy(boolean restricted,String source){
        // The independent instrument display is not gated by the OEM parking-brake UI policy.
        if(standalone){blocked=false;setVisibility(VISIBLE);invalidate();return;}
        if(blocked!=restricted)android.util.Log.i("VehicleDash","OEM regulation="+restricted+" source="+source);
        blocked=restricted;
        if(blocked)close();
        else if(entry!=null){entry.setVisibility(getVisibility()==VISIBLE?GONE:VISIBLE);if(getVisibility()!=VISIBLE)entry.bringToFront();}
    }
    public static void regulation(final Activity a,final boolean blocked) {
        a.runOnUiThread(new Runnable(){public void run(){DashboardView d=current.get();if(d==null||d.activity!=a||d.standalone)return;
            int status=RegulationState.read(a);d.policy(status<0?blocked:status==1,status<0?"cached":"service");
        }});
    }
    public static void regulation(boolean blocked){
        DashboardView d=current.get();if(d!=null)regulation(d.activity,blocked);
    }
    public static void ignition(boolean on) { DATA.clear();JsSessionLog.event(SystemClock.elapsedRealtime(),"ignition",on?"on":"off"); }
    public static void clearJsTirePressure() { DATA.clearJsTirePressure(); }
    public static void profile(boolean pd,boolean js,boolean jsn){DATA.profile(pd,js,jsn);}
    public interface DiagnosticEventSink { void event(String name,String detail); }
    private static volatile DiagnosticEventSink diagnosticEventSink;
    public static void setDiagnosticEventSink(DiagnosticEventSink sink){diagnosticEventSink=sink;}
    public static void diagReset(){DIAG.reset();}
    public static void diagEvent(String name,String detail){long now=SystemClock.elapsedRealtime();DIAG.event(name,detail,now);JsSessionLog.event(now,name,detail);DiagnosticEventSink sink=diagnosticEventSink;if(sink!=null&&("binding.media.3".equals(name)||name.startsWith("carplay.media.")))sink.event(name,detail);}
    public static void diagWifi(int feature,int service,int state,int watch,int connection){DIAG.wifi(feature,service,state,watch,connection);}
    public static void diagHscan(int state){DIAG.hscan(state);}
    public static void diagLighting(int cid,int function,byte[] data,long receivedAt){
        if(cid!=0xc7||function!=0x01||data==null||data.length!=8)return;
        DIAG.lighting(data[3]&255,data[4]&255,receivedAt);
        final DashboardView view=current.get();if(view!=null)view.post(new Runnable(){public void run(){if(current.get()==view)view.invalidate();}});
    }
    public static void clearJsLighting(){
        DIAG.clearLighting();final DashboardView view=current.get();if(view!=null)view.post(new Runnable(){public void run(){if(current.get()==view)view.invalidate();}});
    }
    public static void rpm(byte[] data) { DATA.rpm(data,SystemClock.elapsedRealtime()); }
    public static void beginComputed(float rpm,float tqi,float acor,float standard,float boost,float ambient) { DATA.beginComputed(rpm,tqi,acor,standard,boost,ambient); }
    public static void computed(float power,float torque,float boostKpa) { DATA.computed(power,torque,boostKpa); }
    public static void calculateObserved(){DATA.calculateObserved(SystemClock.elapsedRealtime());}
    public static void temperatures(byte[] data) { DATA.temperatures(data,SystemClock.elapsedRealtime()); }
    public static void gforce(byte[] data) { DATA.gforce(data,SystemClock.elapsedRealtime()); }
    public static void wheels(byte[] data) { DATA.wheels(data,SystemClock.elapsedRealtime()); }
    public static void rearView(int data) { DATA.rearView(data);JsSessionLog.event(SystemClock.elapsedRealtime(),"rear_view",Integer.toString(data)); }
    public static void units(byte[] data) { DATA.units(data,SystemClock.elapsedRealtime()); }
    public static void speed(int data) { DATA.speed(data,SystemClock.elapsedRealtime()); }
    public static void additional(byte[] data) { DATA.additional(data,SystemClock.elapsedRealtime()); }
    public static void hscanJsn(int cid,int funcLow,byte[] data){DATA.hscanJsn(cid,funcLow,data,SystemClock.elapsedRealtime());}
    public static void hscanJsn(int cid,int funcLow,byte[] data,long receivedAt){DATA.hscanJsn(cid,funcLow,data,receivedAt);}
    public static void hscanPd(int cid,int function,byte[] data,long receivedAt){DATA.hscanPd(cid,function,data,receivedAt);}
    public static void hscanJs(int cid,int function,byte[] data,long receivedAt){DATA.hscanJs(cid,function,data,receivedAt);}
    public static void jsDctTemperatureReply(byte[] reply,long receivedAt){DATA.jsDctTemperatureReply(reply,receivedAt);}
    public static void jsTcu11Frame(int canId,byte[] frame,long receivedAt){DATA.jsTcu11Frame(canId,frame,receivedAt);}
    protected void onAttachedToWindow() { super.onAttachedToWindow(); artwork.open();mediaReceiver.start(activity); post(this); }
    protected void onDetachedFromWindow() { removeCallbacks(this);removeCallbacks(glassHold);removeCallbacks(editHold);touching=false;gaugeEditor.dismiss();graphEditor.dismiss();mediaReceiver.stop();artwork.close();super.onDetachedFromWindow(); }
    /** True while UI interaction ripple, navigation slide, gauge damping, or media animation requires 60fps redraws. */
    public boolean hasActiveUiMotion(){
        long now=SystemClock.elapsedRealtime(),uiNow=SystemClock.uptimeMillis();
        return (!media&&!glassActive(displayRegions())&&!themeScreenActive(displayRegions())&&MediaBar.noticeVisible(displayRegions(),mediaBarPolicy,mediaNotices,mediaState.snapshot(now)))
                ||jsRenderer.themeScreen().moving(now)
                ||interactionController.hasActive(uiNow)
                ||jsRenderer.hasActiveAnimations(uiNow);
    }
    public void run() {
        long delay=100;
        long tick=SystemClock.elapsedRealtime();
        if(resumed&&!standalone&&tick-lastPolicyCheck>=1000){lastPolicyCheck=tick;int status=RegulationState.read(activity);if(status>=0)policy(status==1,"service");}
        tryRequestedEntry();
        if(DATA.jsProfile())JsSessionLog.tick(tick,DATA,DIAG);
        if(getVisibility()==VISIBLE) {
            invalidate();long now=SystemClock.elapsedRealtime();
            if(glassActive(displayRegions()))delay=hasActiveUiMotion()?16:jsRenderer.glass().frameDelay(SystemClock.uptimeMillis());
            else if(hasActiveUiMotion())delay=16;
            else if(!media&&(pageState.is(DashboardPage.GAUGES)||pageState.is(DashboardPage.F1))&&themeScreenActive(displayRegions()))delay=50;
            else if(!settingsVisible&&pageState.is(DashboardPage.GRAPHS))delay=250;
            if(now-lastDiagnostic>=5000) { lastDiagnostic=now;android.util.Log.i("VehicleDash",DATA.diagnostics(now));if(DATA.jsProfile())JsLogger.emit(now,DATA,DIAG.snapshot(now)); }
        }
        postDelayed(this,delay);
    }
    /** Error of the last frame that could not be drawn; the emergency screen stays until a tap. */
    private Throwable drawFailure;
    private boolean retryDown;
    protected void onDraw(Canvas c) {
        if(drawFailure==null){
            int saved=c.save();
            try{drawPage(c);c.restoreToCount(saved);return;}
            catch(Throwable error){
                c.restoreToCount(saved);
                drawFailure=error;retryDown=false;
                removeCallbacks(editHold);removeCallbacks(glassHold);touching=settingsPageTouch=false;
                com.veloster.diagnostics.ErrorLog.record("draw",error);
                diagEvent("draw_failure",error.getClass().getSimpleName());
            }
        }
        EmergencyScreen.draw(c,getWidth(),getHeight(),DATA.snapshot(SystemClock.elapsedRealtime()),drawFailure.getClass().getSimpleName());
    }
    /** A complete tap leaves the emergency screen for the overview, away from the page that failed. */
    private void retryTouch(int action){
        if(action==MotionEvent.ACTION_DOWN)retryDown=true;
        else if(action==MotionEvent.ACTION_UP&&retryDown){
            drawFailure=null;retryDown=false;
            closeSettings();selectMenuTarget(DashboardPage.OVERVIEW);
        }else if(action==MotionEvent.ACTION_CANCEL)retryDown=false;
    }
    private void drawPage(Canvas c) {
        com.veloster.dashboard.theme.ThemeTextMetrics.beginFrame();
        long now=SystemClock.elapsedRealtime(),uiNow=SystemClock.uptimeMillis();
        MediaState.Snapshot track=mediaState.snapshot(now);artwork.request(track);
        DashboardPage.Regions display=displayRegions();
        syncUiSettings(display);
        boolean glass=glassActive(display);gaugeEditor.use(glass);graphEditor.use(glass);
        if(settingsVisible&&settingsEditor.screen==SettingsPageRenderer.WALLPAPER)
            loadWallpaperThumbnails(display,track);
        jsRenderer.setSettingsEditor(settingsEditor);
        jsRenderer.setPageMenu(pageMenu);
        jsRenderer.setMediaDisplay(mediaBarPolicy,mediaNotices,mediaButtons,mediaButtonStyle==0);
        jsRenderer.setPerformancePage(!settingsVisible&&pageState.is(DashboardPage.PERFORMANCE));
        jsRenderer.setSettingsPage(settingsVisible&&!diagnosticsOpen(),languageLabel(),activeTheme.displayName,menuPositionLabel());
        jsRenderer.setDiagnosticPage(diagnosticsOpen(),DIAG.snapshot(now));
        jsRenderer.setArtwork(artwork.bitmap());
        jsRenderer.setGaugeLayout(!settingsVisible&&pageState.is(DashboardPage.GAUGES)?gaugeLayout:null);
        jsRenderer.setGraphLayout(!settingsVisible&&pageState.is(DashboardPage.GRAPHS)?graphLayout:null);
        jsRenderer.setOverviewLayout(overviewLayout);
        jsRenderer.setAnimationTime(uiNow);
        jsRenderer.draw(c,getWidth(),getHeight(),!settingsVisible&&pageState.is(DashboardPage.F1),DATA,now,shiftTarget,media,track,display);
    }
    private void requestMedia(final int command){
        if(blocked||!mediaPending.compareAndSet(false,true))return;
        final MediaState.Snapshot displayed=mediaState.snapshot(SystemClock.elapsedRealtime());
        final int displayedMode=MediaState.modeForSource(displayed.source);
        new Thread(new Runnable(){public void run(){
            String error=null;
            try{if(!(command==0?MediaControl.toggle(activity,displayedMode,displayed.playState):MediaControl.step(activity,command>0,displayedMode)))error=UiText.t("현재 재생 소스에서 음악을 제어할 수 없습니다");}
            catch(Exception e){android.util.Log.e("VehicleDash","Media control unavailable",e);error=UiText.t("음악 제어 요청을 보낼 수 없습니다");}
            final String message=error;
            activity.runOnUiThread(new Runnable(){public void run(){
                mediaPending.set(false);
                if(message!=null&&!activity.isFinishing())Toast.makeText(activity,message,Toast.LENGTH_SHORT).show();
            }});
        }},"NMode-track-control").start();
    }
    private DashboardPage.Regions displayRegions(){return DashboardPage.regions(getWidth(),getHeight(),activeTheme,media);}
    /** The Glass Dock design draws its own dock, media card and music page in place of the shared shell and footer. */
    private boolean glassActive(DashboardPage.Regions display){return DATA.jsProfile()&&GlassScreen.supports(activeTheme,display);}
    /** This page comes from the theme file; a page the file does not have keeps the shared shell. */
    private boolean themeScreenActive(DashboardPage.Regions display){
        String page=settingsVisible?null:media?"media":pageState.is(DashboardPage.OVERVIEW)?"overview":pageState.is(DashboardPage.GAUGES)?"gauges":pageState.is(DashboardPage.F1)?"f1":pageState.is(DashboardPage.GRAPHS)?"graphs":null;
        return DATA.jsProfile()&&ThemeScreen.supports(activeTheme,display,page);
    }
    /** Actions a theme file may name. */
    private void themeAction(String action){
        if("page.overview".equals(action))selectMenuTarget(DashboardPage.OVERVIEW);
        else if("page.f1".equals(action))selectMenuTarget(DashboardPage.F1);
        else if("page.gauges".equals(action))selectMenuTarget(DashboardPage.GAUGES);
        else if("page.graphs".equals(action))selectMenuTarget(DashboardPage.GRAPHS);
        else if("page.settings".equals(action))selectMenuTarget(DashboardPage.SETTINGS);
        else if("media.open".equals(action))media=true;
        else if("media.previous".equals(action))requestMedia(-1);
        else if("media.toggle".equals(action))requestMedia(0);
        else if("media.next".equals(action))requestMedia(1);
        else if("apps".equals(action))openHub(null);
        else throw new IllegalArgumentException("unknown action: "+action);
    }
    private boolean footerVisible(DashboardPage.Regions display,MediaState.Snapshot track){
        return !media&&!glassActive(display)&&MediaBar.footerVisible(display,mediaBarPolicy,track);
    }
    private final Runnable glassHold=new Runnable(){public void run(){
        GlassScreen glass=jsRenderer.glass();int slot=glass.heldSlot();
        if(slot<0||blocked||settingsVisible||getVisibility()!=VISIBLE)return;
        glass.cancelTouch();
        beginSelectionEditor(pageState.is(DashboardPage.GRAPHS)?SettingsPageRenderer.GRAPH_SIGNAL:SettingsPageRenderer.GAUGE_MENU,slot);
    }};
    private void glassAction(int action){
        GlassScreen glass=jsRenderer.glass();
        switch(action){
        case GlassScreen.HANDLED:break;
        case GlassScreen.GO_HOME:glass.toggleHome(settingsVisible);closeSettings();break;
        case GlassScreen.ONE_MINUTE:graphEditor.window(60000);break;
        case GlassScreen.FIVE_MINUTES:graphEditor.window(300000);break;
        case GlassScreen.MEDIA_PREVIOUS:requestMedia(-1);break;
        case GlassScreen.MEDIA_PLAY:requestMedia(0);break;
        case GlassScreen.MEDIA_NEXT:requestMedia(1);break;
        case GlassScreen.APP_DASH:selectMenuTarget(DashboardPage.OVERVIEW);break;
        case GlassScreen.APP_F1:selectMenuTarget(DashboardPage.F1);break;
        case GlassScreen.APP_GAUGES:selectMenuTarget(DashboardPage.GAUGES);break;
        case GlassScreen.APP_GRAPHS:selectMenuTarget(DashboardPage.GRAPHS);break;
        case GlassScreen.APP_MUSIC:closeSettings();glass.clear();glass.show(GlassScreen.MUSIC);break;
        case GlassScreen.APP_SETTINGS:closeSettings();selectMenuTarget(DashboardPage.SETTINGS);break;
        case GlassScreen.APP_DIAGNOSTICS:
            if(!diagnosticsEnabled)break;
            closeSettings();glass.clear();settingsVisible=true;openSettingsPage(SettingsPageRenderer.DIAGNOSTICS);break;
        case GlassScreen.APP_CAR:selectMenuTarget(DashboardPage.BACK);break;
        case GlassScreen.APP_PHONE:toast(UiText.t("휴대폰 연결 화면을 여는 방법은 아직 차량에서 확인되지 않았습니다"));break;
        case GlassScreen.APP_LIST:openHub(null);break;
        case GlassScreen.APP_BLUETOOTH:openHub(UiText.t("블루투스 연결 설정"));break;
        case GlassScreen.APP_WIFI:openHub(UiText.t("엔지니어 Wi-Fi"));break;
        case GlassScreen.APP_USB:openHub(UiText.t("USB 디버깅"));break;
        case GlassScreen.APP_RESTART:openHub(UiText.t("강제 재시작"));break;
        }
        invalidate();
    }
    private void closeSettings(){settingsVisible=false;selectionEditor=false;gaugeEditor.dismiss();graphEditor.dismiss();}
    private void toast(String message){Toast.makeText(activity,message,Toast.LENGTH_SHORT).show();}
    /** These functions belong to the separate My Apps application, which only opens on its first page. */
    private void openHub(String item){
        try{
            activity.startActivity(new Intent().setClassName("com.veloster.carplayhub","com.veloster.carplayhub.HubActivity"));
            if(item!=null)toast(String.format(UiText.t("내 앱에서 ‘%s’을(를) 누르세요"),item));
        }catch(RuntimeException e){toast(UiText.t("내 앱을 열 수 없습니다. 설치되어 있는지 확인하세요."));}
    }
    private DashboardPage.Content pageContent(DashboardPage.Regions display,boolean footer){
        return new DashboardPage.Content(activeTheme,viewportPage(),display,footer);
    }
    private int uiSettingsRowCount(DashboardPage.Regions display){
        return 6+(activeTheme.shell().left()?1:2)+(display.mediaEnabled?0:2);
    }
    private int themeSettingsRowCount(){return 2
            +(com.veloster.dashboard.theme.ThemePalette.supportsAccentSelection(activeTheme)?1:0)
            +(activeTheme.usesLiquidGlass()?1:0);}
    private void syncUiSettings(DashboardPage.Regions display){
        if(display.mediaEnabled||glassActive(display))media=false;
        boolean glass=glassActive(display);
        settingsEditor.diagnostics=diagnosticsEnabled;settingsEditor.language=glassLanguage();
        settingsEditor.wide=GlassFrame.of(activeTheme,getWidth(),getHeight())==GlassFrame.WIDE;
        if(settingsEditor.wide){
            settingsEditor.display=getWidth()+" × "+getHeight();
            settingsEditor.transparency=glassTransparencyLabels()[glassChoiceIndex(GLASS_TRANSPARENCY_CHOICES,themeStore.liquidGlassTransparency())];
        }
        if(glass!=settingsEditor.glass){
            settingsEditor.glass=glass;
            // The two designs have different pages: start again at the first one.
            if(!selectionEditor&&!diagnosticsOpen())settingsRoot();
        }
        if(!settingsVisible||glass)return;
        int screen=settingsEditor.screen;
        boolean unavailableMediaEditor=screen==SettingsPageRenderer.MEDIA_BAR||screen==SettingsPageRenderer.MEDIA_NOTICES;
        boolean changedGroup=screen==SettingsPageRenderer.UI_GROUP&&settingsEditor.actions.length!=uiSettingsRowCount(display);
        if(changedGroup||display.mediaEnabled&&unavailableMediaEditor){
            openSettingsPage(SettingsPageRenderer.UI_GROUP);
        }
    }
    private static String noticeLabel(boolean enabled){return UiText.t(enabled?"사용함":"사용 안 함");}
    private static final int[] GLASS_TRANSPARENCY_CHOICES={1,4,0,3,2},GLASS_BLUR_CHOICES={3,0,1,2,4};
    private static int glassChoiceIndex(int[] choices,int value){for(int i=0;i<choices.length;i++)if(choices[i]==value)return i;return 0;}
    private static String[] glassTransparencyLabels(){return tr("투명도 감소","덜 투명하게","표준","더 투명하게","매우 투명하게");}
    private static String[] glassBlurLabels(){return tr("사용 안 함","낮음","표준","높음","매우 높음");}
    private void applyTheme(ThemeSpec theme){
        String previousTheme=selectedTheme==null?null:selectedTheme.id;
        selectedTheme=theme==null?ThemeSpec.original():theme;
        themeStore.migrateLegacyMenuStyle(selectedTheme.id);
        activeTheme=ThemeCatalog.withMenuPosition(selectedTheme,menuPosition).withMenuDock(menuDock)
                .withDisplayOptions(pedalBarStyle,brakeBarStyle,f1Order)
                .withLiquidGlassOptions(themeStore.liquidGlassTransparency(),themeStore.liquidGlassBlur(),themeStore.liquidGlassHighlight())
                .withAccent(com.veloster.dashboard.theme.ThemePalette.accentColor(selectedTheme,themeStore.accentPalette(selectedTheme.id)));
        pageMenu.icons(activeTheme.shell().left()||themeStore.menuIcons(selectedTheme.id,selectedTheme.shell().menuIcons()));
        pageMenu.segmented(themeStore.menuShape(selectedTheme.id)==1);
        ThemeSpec.Wallpaper selected=null;
        String selectedId=themeStore.selectedWallpaperId();
        if(selectedId.length()>0){
            selected=themeCatalog.findWallpaper(selectedId);
            if(selected==null)themeStore.saveWallpaperId("");
        }
        activeThemeResources=com.veloster.dashboard.theme.ThemeResources.load(activity,activeTheme,selected);
        overviewLayout.theme(activeTheme);
        if(previousTheme!=null&&!previousTheme.equals(activeTheme.id))loadOverviewSignalPreference();
        interactionController.setReduceMotion(reduceMotion);
        jsRenderer.setInteractionController(interactionController);
        jsRenderer.setReduceMotion(reduceMotion);
        jsRenderer.setTheme(activeTheme,activeThemeResources);invalidate();
    }
    /** Refresh the standalone desktop editor's theme while retaining the live view. */
    void reloadTheme(ThemeCatalog catalog, String themeId, int position, int dock) {
        ThemeSpec next = new ThemeRepository(catalog).load(themeId, ThemeRepository.SUPPORTED_SCHEMA_VERSION);
        if (!themeId.equals(themeStore.selectedId())) themeStore.save(themeId);
        themeCatalog = catalog;
        menuPosition = position;
        menuDock = dock;
        applyTheme(next);
        if (!settingsVisible) return;
        int screen = settingsEditor.screen;
        if (screen == SettingsPageRenderer.UI_GROUP || screen == SettingsPageRenderer.THEME_SETTINGS
                || screen == SettingsPageRenderer.THEME || screen == SettingsPageRenderer.WALLPAPER) {
            float scroll = settingsEditor.pageScrollY;
            openSettingsPage(screen);
            settingsEditor.pageScrollY = scroll;
        }
    }
    private String languageLabel(){String selected=LanguageSettings.selection(activity);return "auto".equals(selected)?UiText.t("시스템 설정 따름"):"ko".equals(selected)?"한국어":"English";}
    private static String[] tr(String... values){String[] result=values.clone();for(int i=0;i<result.length;i++)result[i]=UiText.t(result[i]);return result;}
    private String barLabel(int style){return UiText.t(style==1?"분할 막대":"연속 막대");}
    private String menuStyleLabel(){
        int override=themeStore.menuStyleOverride(selectedTheme.id);
        String presentation=override==0?UiText.t("텍스트"):override==1?UiText.t("아이콘"):
                UiText.t("테마 기본값")+" ("+UiText.t(selectedTheme.shell().menuIcons()?"아이콘":"텍스트")+")";
        return presentation;
    }
    private String menuShapeLabel(){return UiText.t(themeStore.menuShape(selectedTheme.id)==1?"세그먼트형":"버튼형");}
    private String orderLabel(int value){
        String label="";for(int i=0;i<3;i++){String id=DashboardPage.f1OrderNode(value,i);if(i>0)label+=" · ";label+=UiText.t("speed".equals(id)?"속도":"gear".equals(id)?"기어":"RPM");}return label;
    }
    private String glassLanguage(){String selected=LanguageSettings.selection(activity);return "auto".equals(selected)?UiText.t("자동"):"ko".equals(selected)?"한국어":"English";}
    private void settingsRoot(){
        if(settingsEditor.glass){openSettingsPage(SettingsPageRenderer.UI_GROUP);return;}
        settingsEditor.root(languageLabel(),DATA.jsProfile(),diagnosticsEnabled);
    }
    private String overviewPreferenceKey(){return "overview_signals_v1_"+(DATA.jsProfile()?"js":DATA.jsnProfile()?"jsn":DATA.pdProfile()?"pd":"default");}
    private String overviewCardPreferenceKey(){return overviewPreferenceKey()+"_cards_"+activeTheme.id;}
    private String overviewHiddenCardPreferenceKey(){return overviewCardPreferenceKey()+"_hidden";}
    private boolean legacyOverviewPending(){
        android.content.SharedPreferences prefs=activity.getSharedPreferences("pit_vehicle_ui",0);
        return activeTheme.overview()!=null&&prefs.getString(overviewCardPreferenceKey(),"").isEmpty()
                &&!prefs.getString(overviewPreferenceKey(),"").isEmpty();
    }
    private void beginOverviewMigration(){
        String encoded=activity.getSharedPreferences("pit_vehicle_ui",0).getString(overviewPreferenceKey(),"");
        try{
            String[] parts=encoded.split(",",-1);int[] signals=new int[parts.length];
            for(int i=0;i<parts.length;i++){signals[i]=Integer.parseInt(parts[i]);if(signals[i]<0||signals[i]>=Telemetry.LABELS.length)throw new IllegalArgumentException();}
            overviewMigrationSignals=signals;overviewMigrationTheme=activeTheme.id;overviewMigrationOriginal=encoded;
            overviewMigrationIndex=0;overviewMigrationIds.clear();overviewMigrationValues.clear();
            openSettingsPage(SettingsPageRenderer.OVERVIEW_MIGRATE);
        }catch(RuntimeException invalid){settingsEditor.message=UiText.t("기존 설정을 읽을 수 없습니다");invalidate();}
    }
    private void loadOverviewSignalPreference(){
        String cards=activity.getSharedPreferences("pit_vehicle_ui",0).getString(overviewCardPreferenceKey(),"");
        if(activeTheme.overview()!=null&&"default".equals(cards)){overviewLayout.configuredSignals(null);return;}
        if(activeTheme.overview()!=null&&!cards.isEmpty())try{
            String[] parts=cards.split(","),ids=new String[parts.length];int[] signals=new int[parts.length];
            for(int i=0;i<parts.length;i++){String[] pair=parts[i].split(":",-1);if(pair.length!=2)throw new IllegalArgumentException("invalid card preference");ids[i]=pair[0];signals[i]=Integer.parseInt(pair[1]);}
            overviewLayout.configuredCards(ids,signals);
            String hidden=activity.getSharedPreferences("pit_vehicle_ui",0).getString(overviewHiddenCardPreferenceKey(),"");
            if(!hidden.isEmpty())try{
                String[] entries=hidden.split(","),hiddenIds=new String[entries.length];int[] hiddenSignals=new int[entries.length];
                for(int i=0;i<entries.length;i++){String[] pair=entries[i].split(":",-1);if(pair.length!=2)throw new IllegalArgumentException("invalid hidden card preference");hiddenIds[i]=pair[0];hiddenSignals[i]=Integer.parseInt(pair[1]);}
                overviewLayout.restoreHiddenCards(hiddenIds,hiddenSignals);
            }catch(RuntimeException ignored){}return;
        }catch(RuntimeException ignored){overviewLayout.configuredSignals(null);return;}
        String encoded=activity.getSharedPreferences("pit_vehicle_ui",0).getString(overviewPreferenceKey(),"");
        if(encoded.length()==0)return;
        try{String[] parts=encoded.split(",");int[] signals=new int[parts.length];for(int i=0;i<parts.length;i++)signals[i]=Integer.parseInt(parts[i]);overviewLayout.configuredSignals(signals);if(activeTheme.overview()!=null)saveOverviewSignalPreference();}
        catch(RuntimeException ignored){overviewLayout.configuredSignals(null);}
    }
    private void saveOverviewSignalPreference(){
        int[] signals=overviewLayout.configuredSignals();StringBuilder encoded=new StringBuilder();
        if(signals!=null)for(int i=0;i<signals.length;i++){if(i>0)encoded.append(',');encoded.append(signals[i]);}
        String[] ids=overviewLayout.configuredCardIds();StringBuilder cards=new StringBuilder();
        if(ids!=null)for(int i=0;i<ids.length;i++){if(i>0)cards.append(',');cards.append(ids[i]).append(':').append(signals[i]);}
        if(activeTheme.overview()!=null){
            StringBuilder hidden=new StringBuilder();String[] hiddenIds=overviewLayout.hiddenCardIds();
            for(int i=0;i<hiddenIds.length;i++){if(i>0)hidden.append(',');hidden.append(hiddenIds[i]).append(':').append(overviewLayout.hiddenCardSignal(hiddenIds[i]));}
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putString(overviewCardPreferenceKey(),ids==null?"default":cards.toString()).putString(overviewHiddenCardPreferenceKey(),hidden.toString()).apply();
        }
        else activity.getSharedPreferences("pit_vehicle_ui",0).edit().putString(overviewPreferenceKey(),encoded.toString()).apply();
    }
    private boolean diagnosticsOpen(){return diagnosticsEnabled&&settingsVisible&&DATA.jsProfile()&&settingsEditor.screen==SettingsPageRenderer.DIAGNOSTICS;}
    private void openSettingsPage(int screen){
        int ui=SettingsPageRenderer.UI_GROUP,f1=SettingsPageRenderer.F1_GROUP;
        String title="";String[] labels=new String[0],values=new String[0];int[] actions=new int[0];int selected=0,parent=ui;
        String[] rowIds=new String[0];
        int[] sectionStarts=null;String[] sectionTitles=null;
        if(settingsEditor.glass&&(screen==ui||screen==SettingsPageRenderer.PAGE_GROUP)){glassSettingsPage(screen);return;}
        switch(screen){
        case SettingsPageRenderer.DIAGNOSTICS:
            if(!diagnosticsEnabled||!DATA.jsProfile())return;
            title=UiText.t("진단");parent=-1;break;
        case SettingsPageRenderer.UI_GROUP:{
            title=UiText.t("UI 설정");
            DashboardPage.Regions display=displayRegions();
            int count=uiSettingsRowCount(display);
            labels=new String[count];values=new String[count];actions=new int[count];rowIds=new String[count];int row=0;
            labels[row]=UiText.t("테마 설정");values[row]=activeTheme.displayName;rowIds[row]="theme";actions[row++]=SettingsPageRenderer.THEME_SETTINGS;
            int menuStart=row;
            labels[row]=UiText.t("메뉴 배치");values[row]=menuPositionLabel();rowIds[row]="menu_position";actions[row++]=SettingsPageRenderer.MENU_POSITION;
            if(activeTheme.shell().left()){
                labels[row]=UiText.t("왼쪽 메뉴 독");values[row]=menuDockLabel();rowIds[row]="menu_dock";actions[row++]=SettingsPageRenderer.MENU_DOCK;
            }else{
                labels[row]=UiText.t("상단 메뉴 모양");values[row]=menuShapeLabel();rowIds[row]="menu_shape";actions[row++]=SettingsPageRenderer.MENU_SHAPE;
                labels[row]=UiText.t("상단 메뉴 표시");values[row]=menuStyleLabel();rowIds[row]="menu_style";actions[row++]=SettingsPageRenderer.MENU_STYLE;
            }
            labels[row]=UiText.t("표시할 페이지");values[row]=pageMenu.count()+" / 5";rowIds[row]="page_menu";actions[row++]=SettingsPageRenderer.PAGE_MENU;
            int mediaStart=row;
            labels[row]=UiText.t("미디어 버튼");values[row]=noticeLabel(mediaButtons);rowIds[row]="media_buttons";actions[row++]=SettingsPageRenderer.MEDIA_BUTTONS;
            labels[row]=UiText.t("미디어 버튼 표시 방식");values[row]=mediaButtonStyle==0?UiText.t("아이콘"):UiText.t("텍스트");rowIds[row]="media_button_style";actions[row++]=SettingsPageRenderer.MEDIA_BUTTON_STYLE;
            if(!display.mediaEnabled){
                labels[row]=UiText.t("하단 미디어 바");values[row]=MediaBar.label(mediaBarPolicy);rowIds[row]="media_bar";actions[row++]=SettingsPageRenderer.MEDIA_BAR;
                labels[row]=UiText.t("미디어 알림");values[row]=noticeLabel(mediaNotices);rowIds[row]="media_notices";actions[row++]=SettingsPageRenderer.MEDIA_NOTICES;
            }
            int motionStart=row;
            labels[row]=UiText.t("애니메이션 줄이기");values[row]=UiText.t(reduceMotion?"켜짐":"꺼짐");rowIds[row]="reduce_motion";actions[row++]=SettingsPageRenderer.REDUCE_MOTION;
            sectionStarts=new int[]{0,menuStart,mediaStart,motionStart};
            sectionTitles=tr("테마","메뉴","미디어","모션");
            parent=-1;break;
        }
        case SettingsPageRenderer.THEME_SETTINGS:{
            title=UiText.t("테마 설정");int count=themeSettingsRowCount();
            labels=new String[count];values=new String[count];actions=new int[count];rowIds=new String[count];int row=0;
            labels[row]=UiText.t("테마");values[row]=activeTheme.displayName;rowIds[row]="theme";actions[row++]=SettingsPageRenderer.THEME;
            labels[row]=UiText.t("배경화면");values[row]=UiText.t(themeStore.selectedWallpaperId().length()==0?"테마 기본값":"사용자 선택");rowIds[row]="wallpaper";actions[row++]=SettingsPageRenderer.WALLPAPER;
            if(com.veloster.dashboard.theme.ThemePalette.supportsAccentSelection(activeTheme)){
                labels[row]=UiText.t("포인트 컬러");values[row]=com.veloster.dashboard.theme.ThemePalette.accentName(activeTheme.id,themeStore.accentPalette(activeTheme.id));rowIds[row]="accent";actions[row++]=SettingsPageRenderer.ACCENT_PALETTE;
            }
            if(activeTheme.usesLiquidGlass()){
                labels[row]=UiText.t("Liquid Glass");values[row]=UiText.t("효과 설정");rowIds[row]="liquid_glass";actions[row++]=SettingsPageRenderer.LIQUID_GLASS;
            }
            break;
        }
        case SettingsPageRenderer.PAGE_GROUP:
            title=UiText.t("페이지 설정");labels=tr("F1","전체 조망");rowIds=new String[]{"f1","overview"};actions=new int[]{f1,SettingsPageRenderer.OVERVIEW_GROUP};parent=-1;break;
        case SettingsPageRenderer.VEHICLE_SETTINGS:
            if(!DATA.jsProfile())return;
            title=UiText.t("차량 설정");labels=tr("차량 프로필","차종","변속기 설정");
            values=new String[]{"JS",UiText.t("Veloster (WIP)"),
                UiText.t(transmissionSetting.get()==1?"DCT":transmissionSetting.get()==2?"수동":"미설정")};
            rowIds=new String[]{"profile","vehicle","transmission"};
            actions=new int[]{0,0,SettingsPageRenderer.TRANSMISSION};
            if(shortcutKey!=null){
                labels=tr("차량 프로필","차종","변속기 설정","☆ 버튼");
                values=new String[]{values[0],values[1],values[2],shortcutKey.label()};
                rowIds=new String[]{"profile","vehicle","transmission","shortcut_key"};
                actions=new int[]{0,0,SettingsPageRenderer.TRANSMISSION,SettingsPageRenderer.SHORTCUT_KEY};
            }parent=-1;break;
        case SettingsPageRenderer.SHORTCUT_KEY:
            if(shortcutKey==null)return;
            title=UiText.t("☆ 버튼으로 계기판 열기");labels=tr("사용 안 함","한 번 누르기","두 번 누르기 (한 번은 폰 프로젝션)");
            rowIds=new String[]{"off","single","double"};selected=shortcutKey.presses();parent=SettingsPageRenderer.VEHICLE_SETTINGS;break;
        case SettingsPageRenderer.OVERVIEW_GROUP:
            title=UiText.t("전체 조망 설정");
            if(legacyOverviewPending()){
                labels=tr("표시 항목","카드 순서","기존 설정 이전","기본값 복원");
                values=new String[]{overviewLayout.count()+" / "+overviewLayout.slotCapacity(),"","",UiText.t("차종 기본값")};
                rowIds=new String[]{"signals","order","migrate","reset"};
                actions=new int[]{SettingsPageRenderer.OVERVIEW_SIGNALS,SettingsPageRenderer.OVERVIEW_ORDER,SettingsPageRenderer.OVERVIEW_MIGRATE,SettingsPageRenderer.OVERVIEW_RESET};
            }else{
                labels=tr("표시 항목","카드 순서","기본값 복원");
                values=new String[]{overviewLayout.count()+" / "+overviewLayout.slotCapacity(),"",UiText.t("차종 기본값")};
                rowIds=new String[]{"signals","order","reset"};
                actions=new int[]{SettingsPageRenderer.OVERVIEW_SIGNALS,SettingsPageRenderer.OVERVIEW_ORDER,SettingsPageRenderer.OVERVIEW_RESET};
            }parent=-1;break;
        case SettingsPageRenderer.OVERVIEW_MIGRATE:{
            if(overviewMigrationSignals==null){beginOverviewMigration();return;}
            int signal=overviewMigrationSignals[overviewMigrationIndex];
            title=(overviewMigrationIndex+1)+" / "+overviewMigrationSignals.length+" · "+UiText.t(Telemetry.LABELS[signal]);
            java.util.ArrayList<String> choices=new java.util.ArrayList<String>();
            if(overviewLayout.available(signal))for(String id:overviewLayout.allCardIds())if(!overviewMigrationIds.contains(id))choices.add(id);
            overviewMigrationChoices=choices.toArray(new String[choices.size()]);
            labels=new String[choices.size()+1];rowIds=new String[labels.length];labels[0]=UiText.t("건너뛰기");rowIds[0]="skip";
            for(int i=0;i<choices.size();i++){labels[i+1]=choices.get(i);rowIds[i+1]="card_"+choices.get(i);}
            selected=-1;parent=SettingsPageRenderer.OVERVIEW_GROUP;break;
        }
        case SettingsPageRenderer.OVERVIEW_SIGNALS:{
            title=UiText.t("표시 항목");
            if(activeTheme.overview()!=null){
                String[] ids=overviewLayout.selectableCardIds();labels=new String[ids.length];rowIds=new String[ids.length];
                for(int i=0;i<ids.length;i++){labels[i]=UiText.t(Telemetry.LABELS[overviewLayout.cardSignal(ids[i])])+" · "+ids[i];rowIds[i]="card_"+ids[i];}
            }else{
                int[] available=overviewLayout.availableSignals();labels=new String[available.length];rowIds=new String[available.length];
                for(int i=0;i<available.length;i++){labels[i]=UiText.t(Telemetry.LABELS[available[i]]);rowIds[i]="signal_"+available[i];}
            }
            parent=SettingsPageRenderer.OVERVIEW_GROUP;break;
        }
        case SettingsPageRenderer.OVERVIEW_ORDER:{
            title=UiText.t("카드 순서");labels=new String[overviewLayout.count()];values=new String[labels.length];rowIds=new String[labels.length];
            for(int i=0;i<labels.length;i++){labels[i]=UiText.t(Telemetry.LABELS[overviewLayout.signalAt(i)]);if(activeTheme.overview()!=null){labels[i]+=" · "+overviewLayout.textInstanceIdAt(i);rowIds[i]="card_"+overviewLayout.textInstanceIdAt(i);}else rowIds[i]="signal_"+overviewLayout.signalAt(i);values[i]=String.valueOf(i+1);}
            parent=SettingsPageRenderer.OVERVIEW_GROUP;break;
        }
        case SettingsPageRenderer.OVERVIEW_RESET:
            overviewLayout.configuredSignals(null);
            if(activeTheme.overview()!=null)activity.getSharedPreferences("pit_vehicle_ui",0).edit().putString(overviewCardPreferenceKey(),"default").putString(overviewHiddenCardPreferenceKey(),"").apply();
            else activity.getSharedPreferences("pit_vehicle_ui",0).edit().putString(overviewPreferenceKey(),"").apply();
            openSettingsPage(SettingsPageRenderer.OVERVIEW_GROUP);return;
        case SettingsPageRenderer.F1_GROUP:
            title=UiText.t("F1 설정");labels=tr("가속 페달 바","브레이크 바","속도 · RPM · 기어 위치","F1 목표 RPM");
            values=new String[]{barLabel(pedalBarStyle),barLabel(brakeBarStyle),orderLabel(f1Order),shiftTarget+" rpm"};
            rowIds=new String[]{"pedal_bar","brake_bar","order","shift_target"};
            actions=new int[]{SettingsPageRenderer.PEDAL_BAR,SettingsPageRenderer.BRAKE_BAR,SettingsPageRenderer.F1_ORDER,SettingsPageRenderer.SHIFT_TARGET};parent=SettingsPageRenderer.PAGE_GROUP;break;
        case SettingsPageRenderer.LANGUAGE:
            title=UiText.t("언어");labels=new String[]{UiText.t("시스템 설정 따름"),"한국어","English"};
            rowIds=new String[]{"system","korean","english"};
            String lang=LanguageSettings.selection(activity);selected="ko".equals(lang)?1:"en".equals(lang)?2:0;parent=-1;break;
        case SettingsPageRenderer.THEME:
            title=UiText.t("테마");ThemeSpec[] themes=themeCatalog.all().values().toArray(new ThemeSpec[0]);labels=new String[themes.length];rowIds=new String[themes.length];
            for(int i=0;i<themes.length;i++){labels[i]=themes[i].displayName;rowIds[i]="theme_"+themes[i].id;if(themes[i].id.equals(selectedTheme.id))selected=i;}parent=SettingsPageRenderer.THEME_SETTINGS;break;
        case SettingsPageRenderer.MENU_POSITION:
            title=UiText.t("메뉴 배치");labels=tr("테마 기본값","상단","왼쪽");rowIds=new String[]{"theme","top","left"};selected=menuPosition;break;
        case SettingsPageRenderer.MENU_DOCK:
            if(!activeTheme.shell().left())return;
            title=UiText.t("왼쪽 메뉴 독");labels=tr("테마 기본값","사용함","사용 안 함");rowIds=new String[]{"theme","on","off"};selected=menuDock;break;
        case SettingsPageRenderer.LIQUID_GLASS:
            if(!activeTheme.usesLiquidGlass())return;
            title=UiText.t("Liquid Glass");labels=tr("투명도","블러 강도","하이라이트");
            values=new String[]{glassTransparencyLabels()[glassChoiceIndex(GLASS_TRANSPARENCY_CHOICES,themeStore.liquidGlassTransparency())],
                glassBlurLabels()[glassChoiceIndex(GLASS_BLUR_CHOICES,themeStore.liquidGlassBlur())],
                UiText.t(new String[]{"은은하게","표준","강하게"}[themeStore.liquidGlassHighlight()])};
            rowIds=new String[]{"transparency","blur","highlight"};
            actions=new int[]{SettingsPageRenderer.LIQUID_GLASS_TRANSPARENCY,SettingsPageRenderer.LIQUID_GLASS_BLUR,SettingsPageRenderer.LIQUID_GLASS_HIGHLIGHT};parent=SettingsPageRenderer.THEME_SETTINGS;break;
        case SettingsPageRenderer.LIQUID_GLASS_TRANSPARENCY:
            title=UiText.t("투명도");labels=glassTransparencyLabels();rowIds=new String[]{"reduced","less","standard","more","most"};selected=glassChoiceIndex(GLASS_TRANSPARENCY_CHOICES,themeStore.liquidGlassTransparency());parent=SettingsPageRenderer.LIQUID_GLASS;break;
        case SettingsPageRenderer.LIQUID_GLASS_BLUR:
            title=UiText.t("블러 강도");labels=glassBlurLabels();rowIds=new String[]{"off","low","standard","high","highest"};selected=glassChoiceIndex(GLASS_BLUR_CHOICES,themeStore.liquidGlassBlur());parent=SettingsPageRenderer.LIQUID_GLASS;break;
        case SettingsPageRenderer.LIQUID_GLASS_HIGHLIGHT:
            title=UiText.t("하이라이트");labels=tr("은은하게","표준","강하게");rowIds=new String[]{"soft","standard","strong"};selected=themeStore.liquidGlassHighlight();parent=SettingsPageRenderer.LIQUID_GLASS;break;
        case SettingsPageRenderer.ACCENT_PALETTE:{
            if(!com.veloster.dashboard.theme.ThemePalette.supportsAccentSelection(activeTheme))return;
            title=UiText.t("포인트 컬러");labels=new String[com.veloster.dashboard.theme.ThemePalette.accentCount(selectedTheme.id)];int[] colors=new int[labels.length];
            for(int i=0;i<labels.length;i++){labels[i]=UiText.t(com.veloster.dashboard.theme.ThemePalette.accentName(selectedTheme.id,i));colors[i]=com.veloster.dashboard.theme.ThemePalette.accentColor(selectedTheme,i);}
            settingsEditor.swatchPage(title,labels,colors,themeStore.accentPalette(selectedTheme.id),SettingsPageRenderer.THEME_SETTINGS);
            settingsEditor.rowIds=new String[labels.length];for(int i=0;i<labels.length;i++)settingsEditor.rowIds[i]=com.veloster.dashboard.theme.ThemePalette.accentId(selectedTheme.id,i);
            invalidate();return;
        }
        case SettingsPageRenderer.WALLPAPER:{
            java.util.List<ThemeSpec.Wallpaper> wallpapers=themeCatalog.wallpapers();
            selected=-1;
            String selectedId=themeStore.selectedWallpaperId();
            if(selectedId.length()==0)selectedId=selectedTheme.defaultWallpaperId();
            ThemeSpec.Wallpaper[] items=wallpapers.toArray(new ThemeSpec.Wallpaper[0]);
            for(int i=0;i<items.length;i++)if(items[i].id.equals(selectedId)){selected=i;break;}
            settingsEditor.wallpaperPage(items,selected,SettingsPageRenderer.THEME_SETTINGS);
            loadWallpaperThumbnails(displayRegions(),mediaState.snapshot(SystemClock.elapsedRealtime()));
            invalidate();return;
        }
        case SettingsPageRenderer.MENU_STYLE:
            title=UiText.t("상단 메뉴 표시");labels=tr("테마 기본값","텍스트","아이콘");
            rowIds=new String[]{"theme","text","icon"};
            int menuStyle=themeStore.menuStyleOverride(selectedTheme.id);selected=menuStyle<0?0:menuStyle+1;break;
        case SettingsPageRenderer.MENU_SHAPE:
            title=UiText.t("상단 메뉴 모양");labels=tr("버튼형","세그먼트형");rowIds=new String[]{"buttons","segmented"};selected=themeStore.menuShape(selectedTheme.id);break;
        case SettingsPageRenderer.PAGE_MENU:
            title=UiText.t("표시할 페이지");labels=new String[]{UiText.t("퍼포먼스"),UiText.t("전체 조망"),"F1",UiText.t("게이지"),UiText.t("그래프")};rowIds=new String[]{"performance","overview","f1","gauges","graphs"};break;
        case SettingsPageRenderer.PEDAL_BAR:case SettingsPageRenderer.BRAKE_BAR:
            title=UiText.t(screen==SettingsPageRenderer.PEDAL_BAR?"가속 페달 바":"브레이크 바");labels=tr("연속 막대","분할 막대");
            rowIds=new String[]{"continuous","segmented"};
            selected=screen==SettingsPageRenderer.PEDAL_BAR?pedalBarStyle:brakeBarStyle;parent=f1;break;
        case SettingsPageRenderer.F1_ORDER:
            title=UiText.t("속도 · RPM · 기어 위치");labels=new String[6];rowIds=new String[6];for(int i=0;i<6;i++){labels[i]=orderLabel(i);rowIds[i]=DashboardPage.f1OrderNode(i,0)+"_"+DashboardPage.f1OrderNode(i,1)+"_"+DashboardPage.f1OrderNode(i,2);}selected=f1Order;parent=f1;break;
        case SettingsPageRenderer.REDUCE_MOTION:
            title=UiText.t("애니메이션 줄이기");labels=tr("꺼짐","켜짐");rowIds=new String[]{"off","on"};selected=reduceMotion?1:0;parent=SettingsPageRenderer.UI_GROUP;break;
        case SettingsPageRenderer.MEDIA_BAR:
            title=UiText.t("하단 미디어 바");labels=new String[]{MediaBar.label(0),MediaBar.label(1),MediaBar.label(2)};rowIds=new String[]{"always","hidden","playing"};selected=mediaBarPolicy;break;
        case SettingsPageRenderer.MEDIA_NOTICES:
            title=UiText.t("미디어 알림");labels=new String[]{noticeLabel(true),noticeLabel(false)};rowIds=new String[]{"on","off"};selected=mediaNotices?0:1;break;
        case SettingsPageRenderer.MEDIA_BUTTONS:
            title=UiText.t("미디어 버튼");labels=new String[]{noticeLabel(true),noticeLabel(false)};rowIds=new String[]{"on","off"};selected=mediaButtons?0:1;break;
        case SettingsPageRenderer.MEDIA_BUTTON_STYLE:
            title=UiText.t("미디어 버튼 표시 방식");labels=tr("아이콘","텍스트");rowIds=new String[]{"icon","text"};selected=mediaButtonStyle;break;
        case SettingsPageRenderer.SHIFT_TARGET:
            title=UiText.t("F1 목표 RPM");int min=ShiftGuide.clamp(0,DATA.pdLayoutProfile()),max=ShiftGuide.clamp(Integer.MAX_VALUE,DATA.pdLayoutProfile());
            labels=new String[(max-min)/100+1];rowIds=new String[labels.length];for(int i=0;i<labels.length;i++){int rpm=min+i*100;labels[i]=rpm+" rpm";rowIds[i]="rpm_"+rpm;}selected=(shiftTarget-min)/100;parent=f1;break;
        }
        settingsEditor.page(screen,parent,title,labels,values,actions);settingsEditor.rowIds=rowIds;settingsEditor.selected=selected;
        if(sectionStarts!=null)settingsEditor.sections(sectionStarts,sectionTitles,new String[]{"theme","menu","media","motion"});
        if(screen==SettingsPageRenderer.PAGE_MENU){settingsEditor.checked=new boolean[5];for(int i=0;i<5;i++)settingsEditor.checked[i]=pageMenu.visible(DashboardPage.menuPageAt(i));}
        if(screen==SettingsPageRenderer.OVERVIEW_SIGNALS){
            if(activeTheme.overview()!=null){
                String[] ids=overviewLayout.selectableCardIds();settingsEditor.checked=new boolean[ids.length];
                for(int i=0;i<ids.length;i++)settingsEditor.checked[i]=overviewLayout.selectedCardIndex(ids[i])>=0;
            }else{
                int[] available=overviewLayout.availableSignals();java.util.HashSet<Integer> selectedSignals=new java.util.HashSet<Integer>();
                for(int i=0;i<overviewLayout.count();i++)selectedSignals.add(overviewLayout.signalAt(i));
                settingsEditor.checked=new boolean[available.length];for(int i=0;i<available.length;i++)settingsEditor.checked[i]=selectedSignals.contains(available[i]);
            }
        }
        invalidate();
    }
    /** The two groups of the Glass Dock settings that differ from the shared design; settings without effect on it are left out. */
    private void glassSettingsPage(int screen){
        if(screen==SettingsPageRenderer.UI_GROUP){
            settingsEditor.page(screen,-1,UiText.t("화면"),tr("배경화면","투명도","메뉴 배치","미디어 버튼","애니메이션 줄이기"),
                new String[]{UiText.t(themeStore.selectedWallpaperId().length()==0?"테마 기본값":"사용자 선택"),glassTransparencyLabels()[glassChoiceIndex(GLASS_TRANSPARENCY_CHOICES,themeStore.liquidGlassTransparency())],menuPositionLabel(),"",""},
                new int[]{SettingsPageRenderer.WALLPAPER,SettingsPageRenderer.LIQUID_GLASS_TRANSPARENCY,SettingsPageRenderer.MENU_POSITION,SettingsPageRenderer.MEDIA_BUTTONS,SettingsPageRenderer.REDUCE_MOTION});
            settingsEditor.rowIds=new String[]{"wallpaper","transparency","menu_position","media_buttons","reduce_motion"};
            settingsEditor.switches=new Boolean[]{null,null,null,Boolean.valueOf(mediaButtons),Boolean.valueOf(reduceMotion)};
        }else{
            settingsEditor.page(screen,-1,UiText.t("페이지"),new String[]{"F1",UiText.t("게이지"),UiText.t("그래프"),UiText.t("F1 목표 RPM")},
                new String[]{"","","",shiftTarget+" rpm"},new int[]{SettingsPageRenderer.PAGE_MENU,SettingsPageRenderer.PAGE_MENU,SettingsPageRenderer.PAGE_MENU,SettingsPageRenderer.SHIFT_TARGET});
            settingsEditor.rowIds=new String[]{"f1","gauges","graphs","shift_target"};settingsEditor.switches=new Boolean[4];
            for(int i=0;i<3;i++)settingsEditor.switches[i]=Boolean.valueOf(pageMenu.visible(GLASS_PAGES[i]));
            settingsEditor.sections(new int[]{0,3},tr("독에 표시할 페이지","F1"),new String[]{"dock","f1"});
        }
        settingsEditor.selected=-1;invalidate();
    }
    private static final int[] GLASS_PAGES={DashboardPage.F1,DashboardPage.GAUGES,DashboardPage.GRAPHS};
    private void glassSwitch(int item){
        boolean value=!settingsEditor.switches[item].booleanValue();float scroll=settingsEditor.pageScrollY;
        android.content.SharedPreferences.Editor prefs=activity.getSharedPreferences("pit_vehicle_ui",0).edit();
        switch(settingsEditor.actions[item]){
        case SettingsPageRenderer.PAGE_MENU:pageMenu.visible(GLASS_PAGES[item],value);prefs.putInt("page_menu_visible_mask",pageMenu.mask()).apply();break;
        case SettingsPageRenderer.MEDIA_BUTTONS:mediaButtons=value;prefs.putInt(MEDIA_BUTTONS,value?1:0).apply();break;
        case SettingsPageRenderer.REDUCE_MOTION:saveReduceMotion(value);break;
        }
        glassSettingsPage(settingsEditor.screen);settingsEditor.pageScrollY=scroll;
    }
    private void saveReduceMotion(boolean value){
        reduceMotion=value;themeStore.saveReduceMotion(value);
        interactionController.setReduceMotion(value);jsRenderer.setReduceMotion(value);
    }
    private void settingsBack(){
        if(settingsEditor.screen==SettingsPageRenderer.OVERVIEW_MIGRATE)overviewMigrationSignals=null;
        if(selectionEditor){
            int parent=settingsEditor.parent;
            if(settingsEditor.screen==SettingsPageRenderer.GAUGE_MENU||settingsEditor.screen==SettingsPageRenderer.GRAPH_SIGNAL||settingsEditor.screen==SettingsPageRenderer.TRANSMISSION){cancelSelectionEditor();return;}
            if(parent>=SettingsPageRenderer.GAUGE_MENU&&parent<=SettingsPageRenderer.TRANSMISSION){openSelectionPage(parent);return;}
        }
        int screen=settingsEditor.screen,parent=settingsEditor.parent;
        if(settingsEditor.glass&&screen!=SettingsPageRenderer.THEME_PREVIEW)parent=SettingsPageRenderer.glassRoot(screen);
        if(parent<0)settingsRoot();else openSettingsPage(parent);if(screen==11)settingsEditor.selected=previewThemeIndex;invalidate();
    }
    private void beginSelectionEditor(int screen,int slot){
        selectionOriginSettings=settingsVisible;selectionEditor=true;settingsVisible=true;editingGaugeSlot=screen==SettingsPageRenderer.GAUGE_MENU?slot:-1;editingGraphSlot=screen==SettingsPageRenderer.GRAPH_SIGNAL?slot:-1;
        if(screen==SettingsPageRenderer.GAUGE_MENU){gaugeDraftSignals=new int[GaugeLayout.SLOTS];gaugeDraftStyles=new int[GaugeLayout.SLOTS];gaugeDraftCardIds=new String[GaugeLayout.SLOTS];for(int i=0;i<GaugeLayout.SLOTS;i++){gaugeDraftSignals[i]=gaugeLayout.signal(i);gaugeDraftStyles[i]=gaugeLayout.style(i);gaugeDraftCardIds[i]=gaugeLayout.cardId(i);}}
        if(screen==SettingsPageRenderer.GRAPH_SIGNAL)graphDraftSignal=graphLayout.signal(slot);
        if(screen==SettingsPageRenderer.TRANSMISSION)transmissionDraft=transmissionSetting.get();
        openSelectionPage(screen);invalidate();
    }
    /** Signals offered for a card. This car never sends an oil temperature, so the Glass Dock design does not offer it. */
    private int[] signalChoices=new int[0];
    private int[] signalChoices(){
        int skip=settingsEditor.glass?1:-1,count=Telemetry.LABELS.length-(skip<0?0:1);int[] result=new int[count];
        for(int i=0,n=0;i<Telemetry.LABELS.length;i++)if(i!=skip)result[n++]=i;
        return result;
    }
    private String[] signalLabels(){String[] result=new String[signalChoices.length];for(int i=0;i<result.length;i++)result[i]=UiText.t(Telemetry.LABELS[signalChoices[i]]);return result;}
    private int signalRow(int signal){for(int i=0;i<signalChoices.length;i++)if(signalChoices[i]==signal)return i;return 0;}
    private void openSelectionPage(int screen){
        String title="";String[] labels=new String[0],values=new String[0];int[] actions=new int[0];int selected=0,parent=-1;
        String[] rowIds=new String[0];
        switch(screen){
        case SettingsPageRenderer.GAUGE_MENU:
            title=UiText.t("게이지 ")+(editingGaugeSlot+1);labels=tr("표시 항목","게이지 모양","다른 칸과 위치 바꾸기","전체 기본 배치로 복원");
            values=new String[]{UiText.t(Telemetry.LABELS[gaugeDraftSignals[editingGaugeSlot]]),tr("원형","막대","숫자")[gaugeDraftStyles[editingGaugeSlot]],"", ""};
            rowIds=new String[]{"signal","style","swap","reset"};
            actions=new int[]{SettingsPageRenderer.GAUGE_SIGNAL,SettingsPageRenderer.GAUGE_STYLE,SettingsPageRenderer.GAUGE_SWAP,SettingsPageRenderer.GAUGE_RESET};break;
        case SettingsPageRenderer.GAUGE_SIGNAL:
            title=UiText.t("표시 항목");signalChoices=signalChoices();labels=signalLabels();rowIds=new String[labels.length];for(int i=0;i<labels.length;i++)rowIds[i]="signal_"+signalChoices[i];selected=signalRow(gaugeDraftSignals[editingGaugeSlot]);parent=SettingsPageRenderer.GAUGE_MENU;break;
        case SettingsPageRenderer.GAUGE_STYLE:
            title=UiText.t("게이지 모양");labels=tr("원형","막대","숫자");rowIds=new String[]{"round","bar","digital"};selected=gaugeDraftStyles[editingGaugeSlot];parent=SettingsPageRenderer.GAUGE_MENU;break;
        case SettingsPageRenderer.GAUGE_SWAP:
            title=UiText.t("위치를 바꿀 칸");labels=new String[gaugeLayout.count()];rowIds=new String[labels.length];for(int i=0;i<labels.length;i++){labels[i]=(i+1)+UiText.t("번 · ")+UiText.t(Telemetry.LABELS[gaugeDraftSignals[i]]);rowIds[i]="card_"+gaugeDraftCardIds[i];}selected=editingGaugeSlot;parent=SettingsPageRenderer.GAUGE_MENU;break;
        case SettingsPageRenderer.GAUGE_RESET:
            title=UiText.t("기본 배치로 복원");labels=new String[]{UiText.t("모든 게이지의 항목과 모양을 초기화합니다.")};rowIds=new String[]{"description"};parent=SettingsPageRenderer.GAUGE_MENU;break;
        case SettingsPageRenderer.GRAPH_SIGNAL:
            title=UiText.t("그래프 ")+(editingGraphSlot+1)+UiText.t(" · 표시 항목");signalChoices=signalChoices();labels=signalLabels();rowIds=new String[labels.length];for(int i=0;i<labels.length;i++)rowIds[i]="signal_"+signalChoices[i];selected=signalRow(graphDraftSignal);break;
        case SettingsPageRenderer.TRANSMISSION:
            title=UiText.t("변속기 선택");labels=tr("DCT","수동");rowIds=new String[]{"dct","manual"};selected=transmissionDraft-1;break;
        }
        settingsEditor.page(screen,parent,title,labels,values,actions);settingsEditor.rowIds=rowIds;settingsEditor.selected=Math.max(0,selected);
    }
    private void cancelSelectionEditor(){
        boolean transmission=settingsEditor.screen==SettingsPageRenderer.TRANSMISSION;
        selectionEditor=false;settingsVisible=selectionOriginSettings;
        if(settingsVisible){
            if(transmission)openSettingsPage(SettingsPageRenderer.VEHICLE_SETTINGS);
            else settingsRoot();
        }
        invalidate();
    }
    private void commitSelectionEditor(){
        int screen=settingsEditor.screen,selected=settingsEditor.selected;
        if(screen==SettingsPageRenderer.GAUGE_SIGNAL)gaugeDraftSignals[editingGaugeSlot]=signalChoices[selected];
        else if(screen==SettingsPageRenderer.GAUGE_STYLE)gaugeDraftStyles[editingGaugeSlot]=selected;
        else if(screen==SettingsPageRenderer.GAUGE_SWAP){int n=gaugeDraftSignals[editingGaugeSlot];gaugeDraftSignals[editingGaugeSlot]=gaugeDraftSignals[selected];gaugeDraftSignals[selected]=n;n=gaugeDraftStyles[editingGaugeSlot];gaugeDraftStyles[editingGaugeSlot]=gaugeDraftStyles[selected];gaugeDraftStyles[selected]=n;String id=gaugeDraftCardIds[editingGaugeSlot];gaugeDraftCardIds[editingGaugeSlot]=gaugeDraftCardIds[selected];gaugeDraftCardIds[selected]=id;}
        else if(screen==SettingsPageRenderer.GAUGE_RESET){gaugeLayout.reset();gaugeEditor.save();cancelSelectionEditor();return;}
        else if(screen==SettingsPageRenderer.GRAPH_SIGNAL){graphLayout.signal(editingGraphSlot,signalChoices[selected]);graphEditor.save();cancelSelectionEditor();return;}
        else if(screen==SettingsPageRenderer.TRANSMISSION){transmissionDraft=selected+1;transmissionSetting.save(transmissionDraft);if(transmissionListener!=null)transmissionListener.changed(transmissionDraft);DATA.jsTransmissionSetting(transmissionDraft);cancelSelectionEditor();return;}
        else if(screen==SettingsPageRenderer.GAUGE_MENU){for(int i=0;i<GaugeLayout.SLOTS;i++)gaugeLayout.set(i,gaugeDraftSignals[i],gaugeDraftStyles[i]);gaugeLayout.cardIds(gaugeDraftCardIds);gaugeEditor.save();cancelSelectionEditor();return;}
        if(screen==SettingsPageRenderer.GAUGE_SIGNAL||screen==SettingsPageRenderer.GAUGE_STYLE||screen==SettingsPageRenderer.GAUGE_SWAP){
            for(int i=0;i<GaugeLayout.SLOTS;i++)gaugeLayout.set(i,gaugeDraftSignals[i],gaugeDraftStyles[i]);
            gaugeLayout.cardIds(gaugeDraftCardIds);gaugeEditor.save();cancelSelectionEditor();return;
        }
        openSelectionPage(settingsEditor.parent);invalidate();
    }
    private void loadWallpaperThumbnails(DashboardPage.Regions display,MediaState.Snapshot track){
        DashboardPage.Content content=pageContent(display,footerVisible(display,track));
        SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor);
        ThemeSpec.Wallpaper[] items=settingsEditor.wallpapers;
        int first=layout.offset,end=first+layout.count;
        for(int i=0;i<items.length;i++){
            if(i>=first&&i<end){
                if(items[i].color==null&&!settingsEditor.wallpaperThumbnailTried[i]){
                    settingsEditor.wallpaperThumbnailTried[i]=true;
                    settingsEditor.wallpaperThumbnails[i]=com.veloster.dashboard.theme.ThemeResources.loadThumbnail(activity,items[i]);
                }
            }else if(settingsEditor.wallpaperThumbnails[i]!=null){
                settingsEditor.wallpaperThumbnails[i]=null;settingsEditor.wallpaperThumbnailTried[i]=false;
            }
        }
    }
    private void settingsTap(int item,float x,float y,SettingsPageRenderer.Layout layout){
        if(item==-2){if(selectionEditor)cancelSelectionEditor();else if(settingsEditor.screen<0){settingsVisible=false;if(glassActive(displayRegions()))jsRenderer.glass().show(GlassScreen.HOME);}else settingsBack();invalidate();return;}
        if(settingsEditor.glass&&item<=SettingsPageRenderer.TILE_HIT){
            int tile=SettingsPageRenderer.TILE_HIT-item;ThemeSpec choice=tile<GlassSettings.THEMES.length?themeCatalog.all().get(GlassSettings.THEMES[tile]):null;
            if(choice==null)openSettingsPage(SettingsPageRenderer.THEME);
            else{themeStore.save(choice.id);applyTheme(choice);openSettingsPage(SettingsPageRenderer.UI_GROUP);}
            return;
        }
        if(settingsEditor.glass&&item<=SettingsPageRenderer.SIDE_HIT){
            if(selectionEditor)selectionEditor=false;
            openSettingsPage(SettingsPageRenderer.GLASS_GROUPS[SettingsPageRenderer.SIDE_HIT-item]);return;
        }
        if(item==-7){layout.tapPreview(settingsEditor,x,y);invalidate();return;}
        if(settingsEditor.screen==SettingsPageRenderer.WALLPAPER){
            if(item==-8){
                themeStore.saveWallpaperId("");
                applyTheme(selectedTheme);
                openSettingsPage(SettingsPageRenderer.WALLPAPER);
            }else if(item>=0&&item<settingsEditor.wallpapers.length){
                themeStore.saveWallpaperId(settingsEditor.wallpapers[item].id);
                applyTheme(selectedTheme);
                settingsEditor.selected=item;
                settingsEditor.pageScrollY=layout.pageScrollY;
            }
            return;
        }
        if(item==-6){
            previewThemeIndex=settingsEditor.selected;
            ThemeSpec choice=themeCatalog.all().values().toArray(new ThemeSpec[0])[previewThemeIndex];
            final ThemePreviewController preview=new ThemePreviewController(activity,DATA.pdProfile(),DATA.jsProfile(),DATA.jsnProfile(),menuPosition,menuDock);
            preview.setMenuIcons(themeStore.menuIcons(choice.id,choice.shell().menuIcons()));
            preview.setMenuSegmented(themeStore.menuShape(choice.id)==1);
            preview.setDraft(choice.withDisplayOptions(pedalBarStyle,brakeBarStyle,f1Order)
                    .withLiquidGlassOptions(themeStore.liquidGlassTransparency(),themeStore.liquidGlassBlur(),themeStore.liquidGlassHighlight())
                    .withAccent(com.veloster.dashboard.theme.ThemePalette.accentColor(choice,themeStore.accentPalette(choice.id))));
            preview.setMediaBarPolicy(mediaBarPolicy);
            settingsEditor.page(SettingsPageRenderer.THEME_PREVIEW,SettingsPageRenderer.THEME,UiText.t("테마 미리보기"),new String[0],new String[0],new int[0]);
            settingsEditor.preview=new SettingsPageRenderer.Editor.Preview(){
                public void draw(Canvas canvas,int width,int height){preview.draw(canvas,width,height);}
                public void tap(float x,float y,int width,int height){
                }
            };
            invalidate();return;
        }
        if(item==-3){if(selectionEditor)commitSelectionEditor();else applySettingsPage();return;}
        if(item<0)return;
        if(settingsEditor.screen==SettingsPageRenderer.OVERVIEW_ORDER&&item<overviewLayout.count()){
            overviewLayout.moveUp(item);saveOverviewSignalPreference();openSettingsPage(SettingsPageRenderer.OVERVIEW_ORDER);
            settingsEditor.selected=Math.max(0,item-1);invalidate();return;
        }
        if(settingsEditor.switches!=null&&settingsEditor.switches[item]!=null){glassSwitch(item);return;}
        if(settingsEditor.actions.length>item){
            int action=settingsEditor.actions[item];
            if(action==0&&settingsEditor.screen!=-1){invalidate();return;}
            if(action==SettingsPageRenderer.TRANSMISSION)beginSelectionEditor(action,-1);
            else if(selectionEditor)openSelectionPage(action);else openSettingsPage(action);
            return;
        }
        if(selectionEditor&&settingsEditor.actions.length>item){openSelectionPage(settingsEditor.actions[item]);return;}
        if(settingsEditor.checked!=null)settingsEditor.checked[item]=!settingsEditor.checked[item];else settingsEditor.selected=item;
        invalidate();
    }
    private void applySettingsPage(){
        int selected=settingsEditor.selected;
        switch(settingsEditor.screen){
        case SettingsPageRenderer.OVERVIEW_MIGRATE:{
            if(overviewMigrationSignals==null||!activeTheme.id.equals(overviewMigrationTheme)||!legacyOverviewPending()
                    ||!overviewMigrationOriginal.equals(activity.getSharedPreferences("pit_vehicle_ui",0).getString(overviewPreferenceKey(),""))){
                overviewMigrationSignals=null;openSettingsPage(SettingsPageRenderer.OVERVIEW_GROUP);
                settingsEditor.message=UiText.t("기존 설정이 변경되어 이전을 취소했습니다");invalidate();return;
            }
            if(selected<0){settingsEditor.message=UiText.t("카드를 선택하거나 건너뛰세요");invalidate();return;}
            if(selected>0){overviewMigrationIds.add(overviewMigrationChoices[selected-1]);overviewMigrationValues.add(Integer.valueOf(overviewMigrationSignals[overviewMigrationIndex]));}
            if(++overviewMigrationIndex<overviewMigrationSignals.length){openSettingsPage(SettingsPageRenderer.OVERVIEW_MIGRATE);return;}
            if(overviewMigrationIds.isEmpty()){overviewMigrationIndex--;settingsEditor.message=UiText.t("카드는 하나 이상 선택해야 합니다");invalidate();return;}
            String[] ids=overviewMigrationIds.toArray(new String[overviewMigrationIds.size()]);int[] signals=new int[ids.length];
            for(int i=0;i<signals.length;i++)signals[i]=overviewMigrationValues.get(i).intValue();
            overviewLayout.configuredCards(ids,signals);saveOverviewSignalPreference();overviewMigrationSignals=null;
            openSettingsPage(SettingsPageRenderer.OVERVIEW_GROUP);return;
        }
        case SettingsPageRenderer.OVERVIEW_SIGNALS:{
            if(activeTheme.overview()!=null){
                String[] available=overviewLayout.selectableCardIds();java.util.ArrayList<String> ordered=new java.util.ArrayList<String>();
                for(int i=0;i<overviewLayout.count();i++){
                    String id=overviewLayout.textInstanceIdAt(i);
                    for(int j=0;j<available.length;j++)if(id.equals(available[j])&&settingsEditor.checked[j]){ordered.add(id);break;}
                }
                for(int i=0;i<available.length;i++)if(settingsEditor.checked[i]&&!ordered.contains(available[i]))ordered.add(available[i]);
                if(ordered.isEmpty()){settingsEditor.message=UiText.t("카드는 하나 이상 선택해야 합니다");invalidate();return;}
                String[] ids=ordered.toArray(new String[ordered.size()]);int[] signals=new int[ids.length];
                for(int i=0;i<ids.length;i++)signals[i]=overviewLayout.cardSignal(ids[i]);
                overviewLayout.configuredCards(ids,signals);saveOverviewSignalPreference();break;
            }
            int[] available=overviewLayout.availableSignals();java.util.ArrayList<Integer> ordered=new java.util.ArrayList<Integer>();
            for(int i=0;i<overviewLayout.count();i++){
                int signal=overviewLayout.signalAt(i);
                for(int j=0;j<available.length;j++)if(available[j]==signal&&settingsEditor.checked[j]){ordered.add(Integer.valueOf(signal));break;}
            }
            for(int i=0;i<available.length;i++)if(settingsEditor.checked[i]&&!ordered.contains(Integer.valueOf(available[i])))ordered.add(Integer.valueOf(available[i]));
            if(ordered.isEmpty()||ordered.size()>overviewLayout.slotCapacity()){
                settingsEditor.message=UiText.t(ordered.isEmpty()?"카드는 하나 이상 선택해야 합니다":"선택한 카드가 화면 칸 수보다 많습니다");invalidate();return;
            }
            int[] signals=new int[ordered.size()];for(int i=0;i<signals.length;i++)signals[i]=ordered.get(i).intValue();
            overviewLayout.configuredSignals(signals);saveOverviewSignalPreference();break;
        }
        case SettingsPageRenderer.LANGUAGE:
            if(!LanguageSettings.save(activity,new String[]{"auto","ko","en"}[selected])){settingsEditor.message=UiText.t("언어 설정을 저장하지 못했습니다.");invalidate();return;}break;
        case SettingsPageRenderer.THEME:
            ThemeSpec choice=themeCatalog.all().values().toArray(new ThemeSpec[0])[selected];themeStore.save(choice.id);applyTheme(choice);break;
        case SettingsPageRenderer.ACCENT_PALETTE:
            themeStore.saveAccentPalette(selectedTheme.id,selected);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.MENU_POSITION:
            if(selected!=ThemeSpec.MENU_THEME&&ThemeCatalog.withMenuPosition(selectedTheme,selected).shell().left()!=(selected==ThemeSpec.MENU_LEFT)){
                settingsEditor.message=UiText.t("현재 테마에서 지원 안 함");invalidate();return;}
            menuPosition=selected;themeStore.saveMenuPosition(selected);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.MENU_DOCK:
            menuDock=selected;themeStore.saveMenuDock(selected);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.PAGE_MENU:
            for(int i=0;i<5;i++)pageMenu.visible(DashboardPage.menuPageAt(i),settingsEditor.checked[i]);
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("page_menu_visible_mask",pageMenu.mask()).apply();break;
        case SettingsPageRenderer.MENU_STYLE:
            themeStore.saveMenuStyle(selectedTheme.id,selected-1);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.MENU_SHAPE:
            themeStore.saveMenuShape(selectedTheme.id,selected);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.PEDAL_BAR:pedalBarStyle=selected;saveDisplayOptions();break;
        case SettingsPageRenderer.BRAKE_BAR:brakeBarStyle=selected;saveDisplayOptions();break;
        case SettingsPageRenderer.F1_ORDER:f1Order=selected;saveDisplayOptions();break;
        case SettingsPageRenderer.LIQUID_GLASS_TRANSPARENCY:
            themeStore.saveLiquidGlassOptions(GLASS_TRANSPARENCY_CHOICES[selected],themeStore.liquidGlassBlur(),themeStore.liquidGlassHighlight());applyTheme(selectedTheme);break;
        case SettingsPageRenderer.LIQUID_GLASS_BLUR:
            themeStore.saveLiquidGlassOptions(themeStore.liquidGlassTransparency(),GLASS_BLUR_CHOICES[selected],themeStore.liquidGlassHighlight());applyTheme(selectedTheme);break;
        case SettingsPageRenderer.LIQUID_GLASS_HIGHLIGHT:
            themeStore.saveLiquidGlassOptions(themeStore.liquidGlassTransparency(),themeStore.liquidGlassBlur(),selected);applyTheme(selectedTheme);break;
        case SettingsPageRenderer.SHORTCUT_KEY:
            if(shortcutKey==null||!shortcutKey.choose(selected)){settingsEditor.message=UiText.t("☆ 버튼을 바꾸지 못했습니다.");invalidate();return;}break;
        case SettingsPageRenderer.MEDIA_BAR:
            mediaBarPolicy=selected;activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt(MEDIA_BAR_POLICY,selected).apply();break;
        case SettingsPageRenderer.MEDIA_NOTICES:
            mediaNotices=selected==0;activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt(MEDIA_NOTICES,mediaNotices?1:0).apply();break;
        case SettingsPageRenderer.MEDIA_BUTTONS:
            mediaButtons=selected==0;activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt(MEDIA_BUTTONS,mediaButtons?1:0).apply();break;
        case SettingsPageRenderer.MEDIA_BUTTON_STYLE:
            mediaButtonStyle=selected==0?0:1;activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt(MEDIA_BUTTON_STYLE,mediaButtonStyle).apply();break;
        case SettingsPageRenderer.REDUCE_MOTION:
            saveReduceMotion(selected==1);
            syncUiSettings(displayRegions());invalidate();break;
        case SettingsPageRenderer.SHIFT_TARGET:
            shiftTarget=ShiftGuide.clamp(0,DATA.pdLayoutProfile())+selected*100;
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("shift_target",shiftTarget).apply();break;
        }
        settingsBack();
    }
    private void saveDisplayOptions(){themeStore.saveDisplayOptions(pedalBarStyle,brakeBarStyle,f1Order);applyTheme(selectedTheme);}
    private void showShiftTargetPicker(){openSettingsPage(SettingsPageRenderer.SHIFT_TARGET);}
    private void showPageMenuPicker(){openSettingsPage(SettingsPageRenderer.PAGE_MENU);}
    private void showMenuPositionPicker(){openSettingsPage(SettingsPageRenderer.MENU_POSITION);}
    private void showThemePicker(){settingsVisible=true;openSettingsPage(SettingsPageRenderer.THEME);}
    private String menuPositionLabel(){
        int actual=activeTheme.shell().left()?ThemeSpec.MENU_LEFT:ThemeSpec.MENU_TOP;
        return menuPosition==actual?SettingsPageRenderer.menuPositionLabel(menuPosition):
            SettingsPageRenderer.menuPositionLabel(ThemeSpec.MENU_THEME)+" ("+SettingsPageRenderer.menuPositionLabel(actual)+")";
    }
    private String menuDockLabel(){
        String actual=noticeLabel(activeTheme.shell().dock());
        return menuDock==ThemeSpec.DOCK_THEME?UiText.t("테마 기본값")+" ("+actual+")":actual;
    }
    private String viewportPage(){return diagnosticsOpen()?"diagnostics":settingsVisible?"settings":pageState.is(DashboardPage.PERFORMANCE)?"performance":pageState.is(DashboardPage.GRAPHS)?"graphs":pageState.is(DashboardPage.GAUGES)?"gauges":pageState.is(DashboardPage.F1)?"f1":"overview";}
    private void selectMenuTarget(int target){
        media=false;
        jsRenderer.glass().clear();
        gaugeEditor.dismiss();graphEditor.dismiss();
        if(target==DashboardPage.BACK){if(standalone)activity.finish();else close();}
        else if(target==DashboardPage.SETTINGS){
            if(!settingsVisible||diagnosticsOpen()||settingsEditor.screen==SettingsPageRenderer.TRANSMISSION){
                settingsVisible=true;settingsRoot();
            }else settingsVisible=false;
            selectionEditor=false;
            invalidate();
        }else{
            settingsVisible=false;selectionEditor=false;
            int page=pageState.restore(target);
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("dashboard_page",page).apply();invalidate();
        }
    }
    private void handleSettingsPageTouch(MotionEvent event,DashboardPage.Regions display) {
        int action=event.getAction();
        if(blocked||!settingsVisible||settingsEditor.screen!=settingsPageScreen
                ||(action!=MotionEvent.ACTION_MOVE&&action!=MotionEvent.ACTION_UP)){
            settingsPageTouch=touching=false;return;
        }
        float x=(event.getX()-display.left)/display.scale,y=(event.getY()-display.top)/display.scale;
        float dx=Math.abs(x-downX),dy=Math.abs(y-downY);
        if(action==MotionEvent.ACTION_MOVE){
            if(dx>=16||dy>=16)touching=false;
            if(dy>=16&&dy>=dx)settingsPageDragging=true;
        }
        MediaState.Snapshot track=mediaState.snapshot(SystemClock.elapsedRealtime());
        DashboardPage.Content content=pageContent(display,footerVisible(display,track));
        SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor);
        if(settingsPageDragging){
            if(layout.scrollPageBy(settingsEditor,settingsPageLastY-y))invalidate();
            settingsPageLastY=y;
        }else if(action==MotionEvent.ACTION_UP&&touching&&dx<16&&dy<16){
            int row=layout.hit(settingsEditor,x,y);
            if(row>=0&&row==layout.hit(settingsEditor,downX,downY))settingsTap(row,x,y,layout);
        }
        if(action==MotionEvent.ACTION_UP)settingsPageTouch=touching=false;
    }
    @Override public boolean onGenericMotionEvent(MotionEvent event){
        if(event.getAction()==MotionEvent.ACTION_SCROLL&&settingsVisible&&!blocked&&!diagnosticsOpen()&&settingsEditor.preview==null){
            DashboardPage.Regions display=displayRegions();
            syncUiSettings(display);
            if(media)return true;
            MediaState.Snapshot track=mediaState.snapshot(SystemClock.elapsedRealtime());
            DashboardPage.Content content=pageContent(display,footerVisible(display,track));
            SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor);
            float x=(event.getX()-display.left)/display.scale,y=(event.getY()-display.top)/display.scale;
            if(layout.maxPageScroll>0&&layout.viewport.contains(x,y)){
                if(layout.scrollPageBy(settingsEditor,-event.getAxisValue(MotionEvent.AXIS_VSCROLL)*44))invalidate();
                return true;
            }
        }
        return super.onGenericMotionEvent(event);
    }
    private String interactionHit(DashboardPage.Regions display,float px,float py){
        if(blocked)return null;
        if(display.mediaPanelVisible&&display.media.contains(px,py)){
            int hit=MediaBar.regionHit(activeTheme,display.media,px,py,display.mediaEnabled,mediaButtons);
            return hit==MediaBar.NONE?null:"media.side."+hit;
        }
        float x=(px-display.left)/display.scale,y=(py-display.top)/display.scale;
        float topX=px/display.scale,topY=py/display.scale;
        MediaState.Snapshot track=mediaState.snapshot(SystemClock.elapsedRealtime());
        boolean footer=footerVisible(display,track);
        DashboardPage.Content content=pageContent(display,footer);
        if(footer&&content.footer(MediaBar.NONE).contains(x,y)){
            int hit=MediaBar.hit(content,x,y,mediaButtons);
            return hit==MediaBar.NONE?null:"media.footer."+hit;
        }
        int nav=DashboardPage.tap(activeTheme,pageMenu,topX,topY,x,y,display.logicalDisplayWidth);
        if(nav>=0)return "nav."+nav;
        if(settingsVisible){
            if(diagnosticsOpen())return null;
            int hit=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor).hit(settingsEditor,x,y);
            if(hit==-2)return "settings.back";
            if(hit==-3||hit==-8)return "settings.apply";
            if(hit==-6)return "settings.preview";
            if(hit<=SettingsPageRenderer.TILE_HIT)return "settings.tile."+(SettingsPageRenderer.TILE_HIT-hit);
            if(hit<=SettingsPageRenderer.SIDE_HIT)return "settings.side."+(SettingsPageRenderer.SIDE_HIT-hit);
            return hit>=0?"settings.row."+hit:null;
        }
        if(pageState.is(DashboardPage.OVERVIEW)){
            overviewLayout.viewport(display.logicalContentWidth+display.logicalOuterPaddingX,content.bodyViewportHeight+display.logicalOuterPaddingY,display.mediaPanelVisible);
            int hit=content.contains(x,y)?overviewLayout.hit(x,y):-1;
            return hit>=0?"overview.card."+hit:null;
        }
        if(pageState.is(DashboardPage.GAUGES)){
            gaugeLayout.viewport(activeTheme,content);
            if(gaugeLayout.toggle().contains(x,y))return "gauge.toggle";
            int hit=gaugeLayout.hit(x,y);return hit>=0?"gauge.card."+hit:null;
        }
        if(pageState.is(DashboardPage.GRAPHS)){
            graphLayout.viewport(activeTheme,content);
            for(int i=0;i<2;i++)if(graphLayout.timeButton(i).contains(x,y))return "graph.time."+i;
            int hit=graphLayout.hit(x,y);return hit>=0?"graph.card."+hit:null;
        }
        return null;
    }
    private void interactionTouch(MotionEvent event,DashboardPage.Regions display){
        int action=event.getAction();long now=SystemClock.uptimeMillis();
        if(action==MotionEvent.ACTION_DOWN){
            if(pressedInteractionId!=null)interactionController.onCancel(pressedInteractionId,now);
            pressedInteractionId=interactionHit(display,event.getX(),event.getY());
            if(pressedInteractionId!=null){
                boolean side=pressedInteractionId.startsWith("media.side.");
                boolean topNav=pressedInteractionId.startsWith("nav.")&&!activeTheme.shell().left();
                float x=side?event.getX():topNav?event.getX()/display.scale:(event.getX()-display.left)/display.scale;
                float y=side?event.getY():topNav?event.getY()/display.scale:(event.getY()-display.top)/display.scale;
                interactionController.onPress(pressedInteractionId,x,y,now);invalidate();
            }
        }else if(pressedInteractionId!=null){
            if(action==MotionEvent.ACTION_CANCEL||(action==MotionEvent.ACTION_MOVE&&!pressedInteractionId.equals(interactionHit(display,event.getX(),event.getY())))){
                interactionController.onCancel(pressedInteractionId,now);pressedInteractionId=null;invalidate();
            }else if(action==MotionEvent.ACTION_UP){
                if(pressedInteractionId.equals(interactionHit(display,event.getX(),event.getY())))interactionController.onRelease(pressedInteractionId,now);
                else interactionController.onCancel(pressedInteractionId,now);
                pressedInteractionId=null;invalidate();
            }
        }
    }
    public boolean onTouchEvent(MotionEvent event) {
        if(drawFailure!=null){retryTouch(event.getAction());return true;}
        DashboardPage.Regions display=displayRegions();
        syncUiSettings(display);
        int action=event.getAction();
        if(!blocked&&glassActive(display)){
            media=false;
            int result=jsRenderer.glass().touch(action,event.getX()/display.scale,event.getY()/display.scale,SystemClock.uptimeMillis());
            if(result!=GlassScreen.PASS){
                touching=settingsPageTouch=false;shellDown=-1;removeCallbacks(editHold);
                // A resting finger still sends moves: they must not restart the wait.
                if(jsRenderer.glass().heldSlot()<0)removeCallbacks(glassHold);
                else if(action==MotionEvent.ACTION_DOWN){removeCallbacks(glassHold);postDelayed(glassHold,600);}
                glassAction(result);return true;
            }
        }
        if(!blocked&&themeScreenActive(display)){
            touching=settingsPageTouch=false;shellDown=-1;removeCallbacks(editHold);
            String tapped=jsRenderer.themeScreen().touch(action,event.getX(),event.getY(),getHeight());
            if(tapped!=null)themeAction(tapped);
            if(jsRenderer.themeScreen().moving(SystemClock.elapsedRealtime())){removeCallbacks(this);post(this);}
            invalidate();return true;
        }
        interactionTouch(event,display);
        if(action==MotionEvent.ACTION_DOWN)settingsPageTouch=false;
        else if(settingsPageTouch){handleSettingsPageTouch(event,display);return true;}
        float px=event.getX(),py=event.getY();
        boolean inSide=display.mediaPanelVisible&&display.media.contains(px,py);
        if(action==MotionEvent.ACTION_DOWN){
            sideMediaTouch=inSide;
            mediaRegionDown=inSide?MediaBar.regionHit(activeTheme,display.media,px,py,display.mediaEnabled,mediaButtons):MediaBar.NONE;
            if(inSide){
                downX=px;downY=py;touching=false;shellDown=-1;
                mediaOverlayTouch=false;mediaOverlayDown=MediaBar.NONE;
                removeCallbacks(editHold);return true;
            }
        }else if(sideMediaTouch){
            float slop=16*display.scale;
            boolean near=Math.abs(px-downX)<slop&&Math.abs(py-downY)<slop;
            if(action==MotionEvent.ACTION_MOVE&&!near)mediaRegionDown=MediaBar.NONE;
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                int pressed=mediaRegionDown;
                sideMediaTouch=false;mediaRegionDown=MediaBar.NONE;
                if(action==MotionEvent.ACTION_UP&&near&&inSide&&!blocked&&pressed!=MediaBar.NONE
                        &&pressed==MediaBar.regionHit(activeTheme,display.media,px,py,display.mediaEnabled,mediaButtons)){
                    if(pressed==MediaBar.TOGGLE){media=false;mediaState.dismissNotice();invalidate();}
                    else requestMedia(pressed);
                }
            }
            return true;
        }
        float x=(event.getX()-display.left)/display.scale,y=(event.getY()-display.top)/display.scale;
        MediaState.Snapshot track=mediaState.snapshot(SystemClock.elapsedRealtime());
        boolean footer=footerVisible(display,track);
        DashboardPage.Content content=pageContent(display,footer);
        boolean inFooter=footer&&content.footer(MediaBar.NONE).contains(x,y);
        boolean inNotice=!media&&!glassActive(display)&&MediaBar.noticeVisible(display,mediaBarPolicy,mediaNotices,track)&&content.contains(x,y)
                &&MediaBar.noticeBounds(content.notice(activeTheme),track.noticeAgeMs).contains(x,y);
        int mediaAction=inFooter?MediaBar.hit(content,x,y,mediaButtons):MediaBar.NONE;
        if(action==MotionEvent.ACTION_DOWN){
            mediaOverlayTouch=inFooter||inNotice;
            mediaOverlayDown=mediaAction;
            if(mediaOverlayTouch){
                downX=x;downY=y;touching=false;shellDown=-1;removeCallbacks(editHold);return true;
            }
        }else if(mediaOverlayTouch){
            if(action==MotionEvent.ACTION_MOVE&&(Math.abs(x-downX)>=16||Math.abs(y-downY)>=16))mediaOverlayDown=MediaBar.NONE;
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                int pressed=mediaOverlayDown;
                mediaOverlayTouch=false;mediaOverlayDown=MediaBar.NONE;
                if(action==MotionEvent.ACTION_UP&&!blocked&&pressed!=MediaBar.NONE&&pressed==mediaAction
                        &&Math.abs(x-downX)<16&&Math.abs(y-downY)<16){
                    if(pressed==MediaBar.TOGGLE){media=!media;mediaState.dismissNotice();invalidate();}
                    else requestMedia(pressed);
                }
            }
            return true;
        }else if(action==MotionEvent.ACTION_UP&&(inFooter||inNotice||inSide)){
            touching=false;shellDown=-1;removeCallbacks(editHold);return true;
        }
        if(activeTheme.shell().left()){
            if(event.getAction()==MotionEvent.ACTION_DOWN){shellDownX=x;shellDownY=y;shellDown=DashboardPage.shellHit(activeTheme,pageMenu,x,y);}
            if(event.getAction()==MotionEvent.ACTION_UP&&shellDown>=0){
                int target=DashboardPage.shellHit(activeTheme,pageMenu,x,y);
                boolean shellTap=touching&&target==shellDown&&Math.abs(x-shellDownX)<16&&Math.abs(y-shellDownY)<16;
                shellDown=-1;touching=false;removeCallbacks(editHold);
                if(shellTap&&!blocked)selectMenuTarget(target);
                return true;
            }
        }
        boolean inPage=content.contains(x,y);
        boolean diagnostics=diagnosticsOpen();
        if(!settingsVisible&&pageState.is(DashboardPage.GAUGES))gaugeLayout.viewport(activeTheme,content);
        if(!settingsVisible&&pageState.is(DashboardPage.GRAPHS))graphLayout.viewport(activeTheme,content);
        if(diagnostics)jsRenderer.diagnosticsViewport(content);
        overviewLayout.viewport(display.logicalContentWidth+display.logicalOuterPaddingX,
            content.bodyViewportHeight+display.logicalOuterPaddingY,display.mediaPanelVisible);
        if(event.getAction()==MotionEvent.ACTION_DOWN) {
            removeCallbacks(editHold);touching=true;downX=x;downY=y;
            if(settingsVisible&&!blocked&&!diagnostics&&settingsEditor.preview==null){
                SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor);
                if(layout.maxPageScroll>0&&layout.viewport.contains(x,y)){
                    settingsPageTouch=true;settingsPageDragging=false;settingsPageLastY=y;
                    settingsPageScreen=settingsEditor.screen;
                    settingsEditor.pageScrollY=layout.pageScrollY;
                    return true;
                }
            }
            overviewDown=!settingsVisible&&pageState.is(DashboardPage.OVERVIEW)&&!blocked&&inPage?overviewLayout.hit(x,y):-1;
            if(!settingsVisible&&!blocked&&((pageState.is(DashboardPage.GAUGES)&&gaugeEditor.hit(x,y)>=0)||(pageState.is(DashboardPage.GRAPHS)&&graphLayout.hit(x,y)>=0)))postDelayed(editHold,600);
            return true;
        }
        if(event.getAction()==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)>=16||Math.abs(y-downY)>=16){touching=false;removeCallbacks(editHold);}return true;}
        if(event.getAction()==MotionEvent.ACTION_CANCEL) { touching=false;removeCallbacks(editHold);return true; }
        if(event.getAction()!=MotionEvent.ACTION_UP)return true;
        removeCallbacks(editHold);
        boolean tap=touching && Math.abs(x-downX)<16 && Math.abs(y-downY)<16;
        touching=false;
        if(!blocked&&diagnostics&&inPage&&jsRenderer.swipeDiagnosticVehiclePage(downX,downY,x,y)){invalidate();return true;}
        if(settingsVisible&&!diagnostics){
            if(!tap)return true;
            if(!blocked&&inPage){
                SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(activeTheme,content,settingsEditor);
                int item=layout.hit(settingsEditor,x,y);
                if(item==layout.hit(settingsEditor,downX,downY))settingsTap(item,x,y,layout);
            }
            if(activeTheme.shell().left()||event.getY()>=display.headerHeight)return true;
        }
        if(tap&&!blocked&&diagnostics&&inPage&&jsRenderer.selectDiagnosticTab(downX,downY,x,y)){invalidate();return true;}
        if(tap&&!blocked&&diagnostics&&inPage&&vehicleSourceToggle!=null
                &&jsRenderer.vehicleSourceHit(downX,downY)&&jsRenderer.vehicleSourceHit(x,y)){
            vehicleSourceToggle.run();
            invalidate();return true;
        }
        if(tap&&!blocked&&diagnostics&&inPage&&jsRenderer.wifiSettingsHit(downX,downY)&&jsRenderer.wifiSettingsHit(x,y)){
            try{activity.startActivity(new Intent("android.settings.WIFI_SETTINGS"));}
            catch(RuntimeException e){Toast.makeText(activity,UiText.t("Wi-Fi 설정을 열 수 없습니다"),Toast.LENGTH_SHORT).show();}
            return true;
        }
        if(tap&&!blocked&&!settingsVisible&&pageState.is(DashboardPage.OVERVIEW)&&overviewDown>=0&&overviewLayout.hit(x,y)==overviewDown&&inPage){
            if(OverviewLayout.dctCard(overviewDown,DATA.jsProfile()))return true;
            overviewLayout.cycle(overviewDown);
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("overview_style_"+overviewDown,overviewLayout.style(overviewDown)).apply();
            invalidate();return true;
        }
        if(tap&&!blocked&&!settingsVisible&&pageState.is(DashboardPage.GAUGES)&&gaugeLayout.toggle().contains(x,y)&&gaugeLayout.toggle().contains(downX,downY)){gaugeEditor.toggleGrid();return true;}
        if(tap&&!blocked&&!settingsVisible&&pageState.is(DashboardPage.GRAPHS)){
            for(int i=0;i<2;i++)if(graphLayout.timeButton(i).contains(x,y)&&graphLayout.timeButton(i).contains(downX,downY)){
                graphEditor.window(i==0?60000:300000);return true;
            }
        }
        if(tap&&!blocked&&!activeTheme.shell().left()){
            int selected=DashboardPage.tap(activeTheme,pageMenu,downX,downY,x,y,display.logicalDisplayWidth);
            if(selected>=0)selectMenuTarget(selected);
        }
        return true;
    }
}
