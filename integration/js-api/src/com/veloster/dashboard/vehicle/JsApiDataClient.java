package com.veloster.dashboard.vehicle;

import android.content.Context;
import android.os.Handler;
import com.veloster.dashboard.debugger.JsSessionLog;
import com.veloster.dashboard.view.DashboardView;
import org.jsapi.core.SignalReading;
import org.jsapi.core.SignalState;
import org.jsapi.integration.plugin.JsApi;
import org.jsapi.plugin.VehicleSession;
import org.jsapi.plugin.VehicleType;

/** The js-api counterpart of VehicleDataClient. Main thread only; never run both. */
public final class JsApiDataClient implements Runnable, VehicleSource.Client {
    private static final long POLL_MS=100;
    private static final String[][] LINKS={{"ignition.connection","bcm"},{"nmode.connection","nmode"},
        {"micom.connection","speed"},{"pgs.connection","pgs"},{"hscan.connection","hscan"},{"dct.connection","dct"}};
    /** Written to the private session log only; the bridge handles the values. */
    private static final String[][] LOGGED={{"vehicle.ignition","ignition"},{"vehicle.rear_view","rear_view"}};
    private final Context context;
    private final Telemetry data;
    private final Handler handler=new Handler();
    private final String[] shown=new String[LINKS.length],logged=new String[LOGGED.length];
    private VehicleSession session,closing;
    private JsApiTelemetryBridge bridge;

    public JsApiDataClient(Context context,Telemetry data){this.context=context.getApplicationContext();this.data=data;}

    /** @param transmission JsTransmissionSetting.get(): 0 not chosen, 1 DCT, 2 manual */
    public void start(int transmission){
        if(session!=null)return;
        HscanProfile.Kind kind=HscanDataClient.profile();
        VehicleType type=kind==HscanProfile.Kind.JS?VehicleType.JS_KR:kind==HscanProfile.Kind.PD?VehicleType.PD_KR
            :kind==HscanProfile.Kind.JSN?VehicleType.JSN_KR:null;
        if(type==null)throw new IllegalStateException("Unsupported vehicle profile");
        java.util.Arrays.fill(shown,null);java.util.Arrays.fill(logged,null);
        session=JsApi.open(context,type,settings(transmission));
        bridge=new JsApiTelemetryBridge(session,data,type==VehicleType.JS_KR);
        run();
    }
    static VehicleSession.Settings settings(int transmission){
        return VehicleSession.Settings.profileDefaults(false)
            .withTransmissionType(transmission==1?VehicleSession.Settings.TransmissionType.DCT
                :transmission==2?VehicleSession.Settings.TransmissionType.MANUAL:VehicleSession.Settings.TransmissionType.AUTO)
            .withDctTemperatureEnabled(transmission==1);
    }
    /** After JsTransmissionSetting.save(). */
    public void transmissionChanged(int transmission){if(session!=null)session.updateSettings(settings(transmission));}
    public void run(){
        if(session==null)return;
        bridge.poll();
        for(int i=0;i<LINKS.length;i++){
            SignalReading<?> r=session.getSignal(LINKS[i][0]);
            // Only the JS type offers the DCT request.
            if(r==null||r.getState()==SignalState.UNSUPPORTED)continue;
            if("hscan".equals(LINKS[i][1]))DashboardView.diagHscan(Boolean.TRUE.equals(r.getValue())?1:r.getErrorCode()!=null?2:0);
            String state=Boolean.TRUE.equals(r.getValue())?"connected":r.getErrorCode()!=null?r.getErrorCode():"waiting";
            if(!state.equals(shown[i])){shown[i]=state;DashboardView.diagEvent("binding."+LINKS[i][1],state);}
        }
        for(int i=0;i<LOGGED.length;i++){
            SignalReading<?> r=session.getSignal(LOGGED[i][0]);
            String value=!r.isAvailable()?r.getState().name():i==0?Boolean.TRUE.equals(r.getValue())?"on":"off":String.valueOf(r.getRawValue());
            if(!value.equals(logged[i])){logged[i]=value;JsSessionLog.event(android.os.SystemClock.elapsedRealtime(),LOGGED[i][1],value);}
        }
        handler.postDelayed(this,POLL_MS);
    }
    public void stop(){
        if(session==null)return;
        handler.removeCallbacks(this);
        VehicleSession old=session;session=null;closing=old;
        try{if(bridge!=null)bridge.stop();}
        finally{bridge=null;old.close();}
    }
    public boolean stopped(){
        if(closing!=null&&closing.isTerminated())closing=null;
        return session==null&&closing==null;
    }
}
