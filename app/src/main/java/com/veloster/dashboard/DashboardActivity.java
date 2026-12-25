package com.veloster.dashboard;

import com.veloster.dashboard.vehicle.HscanDataClient;
import com.veloster.dashboard.vehicle.HscanProfile;
import com.veloster.dashboard.vehicle.VehicleDataClient;
import com.veloster.dashboard.vehicle.js.JsTransmissionSetting;
import com.veloster.dashboard.vehicle.js.JsDctClient;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.vehicle.VehicleSource;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;

import com.veloster.dashboard.debugger.JsHudProbe;
import com.veloster.dashboard.debugger.DipoNavigationProbe;
import com.veloster.dashboard.debugger.HudEventLog;
import com.veloster.dashboard.debugger.JsSessionLog;
import com.veloster.dashboard.debugger.CarPlayRuntimeProbe;
import com.veloster.dashboard.debugger.BluetoothRuntimeProbe;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import com.veloster.dashboard.view.DashboardView;
import com.veloster.i18n.LanguageSettings;

/** Own package, own task and own data subscriptions. Never starts the OEM NMode app. */
public final class DashboardActivity extends Activity {
    private final VehicleSource vehicleSource =
        new VehicleSource();
    private static final String JS_API_CLIENT = "com.veloster.dashboard.vehicle.JsApiDataClient";
    private android.content.SharedPreferences vehiclePreferences;
    private JsTransmissionSetting transmission;
    private boolean usingJsApi;
    private boolean requestedJsApi;
    private static final long SWITCH_WAIT_MS=5000;
    /** When this switch began to wait for the previous path, or -1. */
    private long switchWaitSince=-1;
    /** Why js-api is not used until the next resume or tap, or null. */
    private String jsApiFailure;
    private VehicleDataClient legacyClient;
    private final android.os.Handler sourceHandler=new android.os.Handler();
    private final Runnable retryVehicleSource=new Runnable(){
        public void run(){startVehicleSource();}
    };

    private JsHudProbe hudProbe;
    private DipoNavigationProbe dipoProbe;
    private boolean wifiWatching,jsProfile;
    private final java.util.concurrent.atomic.AtomicBoolean bluetoothProbeRunning=new java.util.concurrent.atomic.AtomicBoolean();
    private android.os.HandlerThread hudLogThread;
    private volatile android.os.Handler hudLogHandler;
    private HudEventLog hudLog;
    private JsSessionLog.Output sessionOutput;
    private final BroadcastReceiver wifiReceiver=new BroadcastReceiver(){
        public void onReceive(Context context,Intent intent){refreshWifi();}
    };
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        LanguageSettings.init(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(new FrameLayout(this));
        HscanProfile.Kind profile=HscanDataClient.profile();
        jsProfile=profile==HscanProfile.Kind.JS;
        DashboardView.profile(profile==HscanProfile.Kind.PD,jsProfile,profile==HscanProfile.Kind.JSN);
        if(jsProfile){
            DashboardView.diagReset();
            hudLog=new HudEventLog(new java.io.File(getFilesDir(),"diagnostics"));
            hudLogThread=new android.os.HandlerThread("hud-event-log");hudLogThread.start();
            hudLogHandler=new android.os.Handler(hudLogThread.getLooper());
            DashboardView.setDiagnosticEventSink(new DashboardView.DiagnosticEventSink(){
                public void event(String name,String detail){recordHudEvent(name,detail);}
            });
            final JsSessionLog sessionLog=new JsSessionLog(new java.io.File(getFilesDir(),"diagnostics"));
            sessionOutput=new JsSessionLog.Output(){
                private boolean failed;
                public void line(final String text){
                    android.os.Handler handler=hudLogHandler;
                    if(handler!=null)handler.post(new Runnable(){public void run(){
                        boolean ok=sessionLog.write(text);
                        if(!ok&&!failed)android.util.Log.e("JSSession","Private session log write failed");
                        failed=!ok;
                    }});
                }
            };
            JsSessionLog.setOutput(sessionOutput);
            DashboardView.carPlayRuntimeStatus("조회 대기 중", "조회 대기 중");
        }
        vehiclePreferences=getSharedPreferences("js_vehicle_settings",0);
        transmission=new JsTransmissionSetting(this);
        final RenderEngineSetting renderEngine=new RenderEngineSetting(getSharedPreferences("pit_vehicle_ui",0));
        // Only the JS diagnostics page can switch back, so other profiles stay on legacy.
        if(jsProfile)renderEngine.restore();
        final DashboardView dash=DashboardView.attachStandalone(this,new MediaState(),true);
        dash.setVehicleCallbacks(new Runnable(){
            public void run(){
                vehiclePreferences.edit().putInt("vehicle_source",requestedJsApi?0:1).apply();
                selectVehicleSource();
            }
        },new DashboardView.TransmissionListener(){
            public void changed(int value){vehicleSource.transmissionChanged(value);}
        });
        if(jsProfile)dash.setShortcutKeySetting(ShortcutKeyBinding.open(this));
        if(jsProfile){
            dash.setRenderEngineSwitch(new Runnable(){
                public void run(){
                    renderEngine.toggle();
                    dash.setRenderEngineSwitch(this,renderEngine.failure());
                    DashboardView.diagEvent("render_engine",WidgetEngineFlags.activeEngine());
                }
            },renderEngine.failure());
            DashboardView.diagEvent("render_engine",WidgetEngineFlags.activeEngine());
        }
        if(jsProfile)try{
            final JsHudProbe.Sink diagnosticSink=new JsHudProbe.Sink(){
                public void event(final String name,final String detail){DashboardView.diagEvent(name,detail);android.util.Log.i("JsHudProbe",name+" "+detail);
                    recordHudEvent(name,detail);}
            };
            hudProbe=new JsHudProbe(getApplicationContext(),diagnosticSink);
            dipoProbe=new DipoNavigationProbe(getApplicationContext(),new DipoNavigationProbe.Sink(){
                public void event(String name,String detail){diagnosticSink.event(name,detail);}
            });
            final JsHudProbe probe=hudProbe;
            new Thread(new Runnable(){public void run(){probe.inspect();}},"js-hud-inspect").start();
        }catch(RuntimeException e){android.util.Log.e("JsHudProbe","Initialization failed",e);}
        catch(LinkageError e){android.util.Log.e("JsHudProbe","Initialization unavailable",e);}
    }
    private void recordHudEvent(final String name,final String detail){
        final long time=android.os.SystemClock.elapsedRealtime();
        android.os.Handler handler=hudLogHandler;final HudEventLog log=hudLog;
        if(handler!=null&&log!=null&&HudEventLog.accepts(name,detail))
            handler.post(new Runnable(){public void run(){if(!log.record(time,name,detail))android.util.Log.e("HudEventLog","Private event log write failed");}});
    }
    private void refreshWifi(){
        int feature=-1,service=-1,state=-1,connection=-1;
        try{feature=getPackageManager().hasSystemFeature("android.hardware.wifi")?1:0;}catch(RuntimeException ignored){}
        try{Object value=getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            service=value instanceof WifiManager?1:0;
            if(service==1)state=((WifiManager)value).getWifiState();
        }catch(SecurityException e){state=-2;}catch(RuntimeException ignored){}
        try{Object value=getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if(value instanceof ConnectivityManager){NetworkInfo info=((ConnectivityManager)value).getNetworkInfo(ConnectivityManager.TYPE_WIFI);connection=info==null?-1:info.isConnected()?1:0;}
            else if(value!=null)connection=0;
        }catch(SecurityException e){connection=-2;}catch(RuntimeException ignored){}
        DashboardView.diagWifi(feature,service,state,wifiWatching?1:0,connection);
    }
    protected void onResume(){super.onResume();LanguageSettings.init(this);DashboardView.resumeStandalone(this);selectVehicleSource();
        if(jsProfile)new Thread(new Runnable(){public void run(){
            CarPlayRuntimeProbe.Snapshot status=CarPlayRuntimeProbe.inspect();
            DashboardView.carPlayRuntimeStatus(status.library,status.process);
        }},"carplay-runtime-probe").start();
        if(hudProbe!=null)hudProbe.startNavigationObservation();
        if(dipoProbe!=null)dipoProbe.start();
        if(jsProfile){try{IntentFilter filter=new IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION);filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);registerReceiver(wifiReceiver,filter);wifiWatching=true;}catch(RuntimeException e){wifiWatching=false;}refreshWifi();probeBluetooth();}}
    private void selectVehicleSource(){jsApiFailure=null;switchWaitSince=-1;startVehicleSource();}
    /** Waits without blocking until the previous path has no vehicle call left; gives up after a limit. */
    private boolean waitForPrevious(){
        long now=android.os.SystemClock.elapsedRealtime();
        if(switchWaitSince<0)switchWaitSince=now;
        if(now-switchWaitSince>=SWITCH_WAIT_MS)return false;
        DashboardView.diagEvent("binding.vehicle_source","switching");
        sourceHandler.postDelayed(retryVehicleSource,100);
        return true;
    }
    private void startVehicleSource(){
        stopVehicleSource();
        usingJsApi=false;
        int selected=0;
        try{selected=vehiclePreferences.getInt("vehicle_source",0);}
        catch(ClassCastException ignored){}
        requestedJsApi=jsProfile&&selected==1;
        if(requestedJsApi&&jsApiFailure==null){
            // Either path may still be unregistering on its own thread after stop().
            boolean clear=!JsDctClient.workerRunning()&&VehicleSource.drained();
            if(!clear&&waitForPrevious())return;
            if(!clear)jsApiFailure="Timeout";
            else try{
                Class<?> type=Class.forName(JS_API_CLIENT);
                VehicleSource.Client adapter=
                    (VehicleSource.Client)type
                    .getConstructor(Context.class,Telemetry.class)
                    .newInstance(this,DashboardView.vehicleTelemetry());
                vehicleSource.start(adapter,transmission.get());
                usingJsApi=true;
            }catch(Exception e){
                vehicleSource.stop();
                jsApiFailure=e.getClass().getSimpleName();
            }catch(LinkageError e){
                vehicleSource.stop();
                jsApiFailure=e.getClass().getSimpleName();
            }
        }
        if(!usingJsApi){
            // Only a js-api session can be draining here. The legacy path must not stay blocked by it.
            if(!VehicleSource.drained()&&waitForPrevious())return;
            if(legacyClient==null)legacyClient=new VehicleDataClient(this);
            vehicleSource.start(new VehicleSource.Client(){
                public void start(int ignored){legacyClient.start();}
                public void stop(){legacyClient.stop();}
                public void transmissionChanged(int ignored){}
                // JsDctClient restarts itself in order and reports its worker through workerRunning().
                public boolean stopped(){return true;}
            },0);
        }
        DashboardView.diagEvent("binding.vehicle_source",
            usingJsApi?"js-api":jsApiFailure==null?"legacy":"legacy ("+jsApiFailure+")");
    }
    private void stopVehicleSource(){
        sourceHandler.removeCallbacks(retryVehicleSource);
        vehicleSource.stop();
    }
    private void probeBluetooth(){
        if(!bluetoothProbeRunning.compareAndSet(false,true))return;
        new Thread(new Runnable(){public void run(){
            final BluetoothRuntimeProbe.Snapshot status=BluetoothRuntimeProbe.read();
            runOnUiThread(new Runnable(){public void run(){DashboardView.bluetoothStatus(status);bluetoothProbeRunning.set(false);}});
        }} ,"bluetooth-hal-probe").start();
    }
    private void stopWifiObserver(){if(wifiWatching){try{unregisterReceiver(wifiReceiver);}catch(RuntimeException ignored){}wifiWatching=false;}}
    protected void onPause(){stopWifiObserver();
        if(hudProbe!=null)hudProbe.close();if(dipoProbe!=null)dipoProbe.close();stopVehicleSource();DashboardView.pauseStandalone(this);super.onPause();}
    protected void onDestroy(){stopWifiObserver();if(hudProbe!=null)hudProbe.close();if(dipoProbe!=null)dipoProbe.close();stopVehicleSource();if(jsProfile){DashboardView.stopStandaloneMedia(this);DashboardView.setDiagnosticEventSink(null);JsSessionLog.clearOutput(sessionOutput);}if(hudLogThread!=null){final android.os.HandlerThread thread=hudLogThread;
            if(hudLogHandler==null||!hudLogHandler.post(new Runnable(){public void run(){thread.quit();}}))thread.quit();
            hudLogThread=null;hudLogHandler=null;}super.onDestroy();}
}
