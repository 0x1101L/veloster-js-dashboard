package com.veloster.dashboard.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jsapi.core.SignalReading;
import org.jsapi.core.SignalState;
import org.jsapi.plugin.VehicleSession;

/** Copies one js-api session into Telemetry. No Android types, so host tests can drive it. One thread only. */
final class JsApiTelemetryBridge {
    /** Same order as Telemetry slots. null: gear is combined below, e-LSD has no source. */
    static final String[] IDS={
        "engine.rpm","engine.oil_temperature","engine.coolant_temperature",
        "vehicle.wheel_speed.fl","vehicle.wheel_speed.fr","vehicle.wheel_speed.rl","vehicle.wheel_speed.rr",
        "vehicle.speed",null,"engine.throttle","chassis.brake_pressure",
        "vehicle.acceleration.lateral","vehicle.acceleration.longitudinal","chassis.steering_angle","environment.ambient_temperature",
        "engine.power","engine.torque","engine.boost",
        "tire.pressure.fl","tire.pressure.fr","tire.pressure.rl","tire.pressure.rr",
        "chassis.tcs_state","chassis.esc_state","chassis.abs_state","electrical.battery_soc","electrical.battery_voltage",
        "chassis.steering_rate",null,"engine.intake_temperature","driver.accelerator_pedal",
        "chassis.tcs_enabled","chassis.esc_enabled","chassis.abs_warning","cluster.average_fuel_economy","cluster.range",
        "vehicle.odometer","chassis.yaw_rate","body.turn_signal.left","body.turn_signal.right","body.parking_brake","driver.brake_pedal"};
    private static final int GEAR=8;
    private static final String IGNITION="vehicle.ignition",SELECTOR="transmission.selector",CURRENT="transmission.gear",
        MODE="drive.mode",FUEL="experimental.fuel_economy",TYPE="transmission.type",
        ODD="transmission.dct_temperature.odd",EVEN="transmission.dct_temperature.even";
    private static final List<String> ALL=new ArrayList<String>();
    static {
        for(String id:IDS)if(id!=null)ALL.add(id);
        for(String id:new String[]{IGNITION,SELECTOR,CURRENT,MODE,FUEL,TYPE,ODD,EVEN})ALL.add(id);
    }
    private final VehicleSession session;
    private final Telemetry data;
    private final boolean js;
    private final long[] lastAt=new long[IDS.length];
    private final float[] lastValue=new float[IDS.length];
    private final boolean[] lastOk=new boolean[IDS.length];
    /** Last good value handed over; kept when tire pressure is cleared so it is not restored. */
    private final long[] goodAt=new long[IDS.length];
    private final float[] goodValue=new float[IDS.length];
    private Object ignition;
    private long dctAt;

    JsApiTelemetryBridge(VehicleSession session,Telemetry data,boolean js){
        this.session=session;this.data=data;this.js=js;
        data.externalInput(true);clear();
    }
    private void clear(){data.clear();dctAt=-1;for(int i=0;i<IDS.length;i++){lastAt[i]=-1;goodAt[i]=-1;}}

    /** Call about every 100 ms. */
    void poll(){
        // One call, so selector and gear, and every value and the ignition, come from the same moment.
        Map<String,SignalReading<?>> now=session.getSignals(ALL);
        SignalReading<?> ignitionReading=now.get(IGNITION);
        Object on=ignitionReading.isAvailable()?ignitionReading.getValue():null;
        if(on!=null&&!on.equals(ignition)){ignition=on;clear();}
        for(int i=0;i<IDS.length;i++)if(IDS[i]!=null)slot(i,now.get(IDS[i]));
        gear(now.get(SELECTOR),now.get(CURRENT));
        if(js)outsideSlots(now);
    }
    private void slot(int i,SignalReading<?> r){
        if(r.isAvailable()&&known(r)){
            write(i,slotValue(i,r),true,r.getReceivedAtMillis(),r.getSourceId());
        }else if(r.getState()==SignalState.STALE){
            // Telemetry expires by the same limits. JS tire pressure has none: STALE there means HSCAN was cut.
            if(js&&i>=Telemetry.TPMS_FL&&i<=Telemetry.TPMS_RR&&lastAt[i]>=0){
                data.clearJsTirePressure();
                for(int k=Telemetry.TPMS_FL;k<=Telemetry.TPMS_RR;k++)lastAt[k]=-1;
            }
        }else invalid(i,r);
    }
    private static boolean known(SignalReading<?> r){return r.getValue() instanceof Number||r.getValue() instanceof Boolean;}
    private static float slotValue(int i,SignalReading<?> r){
        if(r.getValue() instanceof Boolean)return ((Boolean)r.getValue()).booleanValue()?1:0;
        float value=((Number)r.getValue()).floatValue();
        // The renderers turn the steering sign themselves; js-api already did.
        return i==Telemetry.STEERING?Telemetry.displayValue(i,value):value;
    }
    /** A reading that was received and refused. "Never received" has the time 0 and changes nothing. */
    private void invalid(int i,SignalReading<?> r){
        if(r.getReceivedAtMillis()<=0||r.getState()!=SignalState.NOT_RECEIVED&&r.getState()!=SignalState.ERROR)return;
        // A good value may have come and gone since the last poll; it is the number the screen holds.
        if(i==GEAR)missedGear(r.getReceivedAtMillis());
        else{
            SignalReading<?> good=session.getLastValid(IDS[i]);
            if(good!=null&&known(good))
                missed(i,slotValue(i,good),good.getReceivedAtMillis(),r.getReceivedAtMillis(),good.getSourceId());
        }
        write(i,0,false,r.getReceivedAtMillis(),r.getSourceId());
    }
    private void missed(int i,float value,long at,long until,String source){
        if(at>until||at<goodAt[i]||at==goodAt[i]&&value==goodValue[i])return;
        write(i,value,true,at,source);
    }
    /** Selector and gear of one packet share source and time; otherwise the later one was the last on its own. */
    private void missedGear(long until){
        SignalReading<?> s=session.getLastValid(SELECTOR),g=session.getLastValid(CURRENT);
        if(s==null&&g==null)return;
        boolean pair=s!=null&&g!=null&&s.getReceivedAtMillis()==g.getReceivedAtMillis()&&s.getSourceId().equals(g.getSourceId());
        boolean gearOnly=!pair&&(s==null||g!=null&&g.getReceivedAtMillis()>s.getReceivedAtMillis());
        int code=gearCode(gearOnly?null:s.getValue(),pair||gearOnly?number(g):0);
        SignalReading<?> from=gearOnly?g:s;
        if(code!=0)missed(GEAR,code,from.getReceivedAtMillis(),until,from.getSourceId());
    }
    /** Telemetry's gear number, or 0. */
    private static int gearCode(Object selector,float gear){
        int n=gear>=1&&gear<=7?(int)gear:0;
        if("P".equals(selector))return -1;
        if("R".equals(selector))return -2;
        if("N".equals(selector))return -3;
        if("D".equals(selector))return n>0?100+n:-4;
        if("M".equals(selector))return n>0?200+n:-5;
        return n;
    }
    private void write(int i,float value,boolean ok,long at,String source){
        if(lastAt[i]==at&&lastOk[i]==ok&&(!ok||lastValue[i]==value))return;
        lastAt[i]=at;lastValue[i]=value;lastOk[i]=ok;
        if(ok){goodAt[i]=at;goodValue[i]=value;}
        data.externalValue(i,value,ok,at,source);
    }
    private void gear(SignalReading<?> selector,SignalReading<?> current){
        int code=gearCode(selector.isAvailable()?selector.getValue():null,number(current));
        long sAt=selector.getReceivedAtMillis(),gAt=current.getReceivedAtMillis();
        if(code>100)write(GEAR,code,true,Math.min(sAt,gAt),selector.getSourceId());
        else if(code<0)write(GEAR,code,true,sAt,selector.getSourceId());
        else if(code>0)write(GEAR,code,true,gAt,current.getSourceId());
        else if(selector.getState()!=SignalState.STALE&&current.getState()!=SignalState.STALE)
            invalid(GEAR,sAt>gAt?selector:current);
    }
    private void outsideSlots(Map<String,SignalReading<?>> now){
        Telemetry.JsDriveMode mode=Telemetry.JsDriveMode.UNKNOWN;
        SignalReading<?> reading=now.get(MODE);
        Object name=reading.isAvailable()?reading.getValue():null;
        for(Telemetry.JsDriveMode each:Telemetry.JsDriveMode.values())if(each.name().equals(name))mode=each;
        data.externalJs(mode,number(now.get(FUEL)));
        data.externalDctObserved("DCT".equals(now.get(TYPE).getValue()));
        SignalReading<?> odd=now.get(ODD),even=now.get(EVEN);
        long at=Math.max(odd.isAvailable()?odd.getReceivedAtMillis():-1,even.isAvailable()?even.getReceivedAtMillis():-1);
        if(at>=0&&at>=dctAt){dctAt=at;data.externalDct(number(odd),number(even),at);}
    }
    private static float number(SignalReading<?> r){
        return r.isAvailable()&&r.getValue() instanceof Number?((Number)r.getValue()).floatValue():Float.NaN;
    }
    void stop(){data.externalInput(false);data.clear();}
}
