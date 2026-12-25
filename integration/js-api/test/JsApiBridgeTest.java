package com.veloster.dashboard.vehicle;

import java.util.Random;
import org.jsapi.core.*;
import org.jsapi.integration.telemetry.TelemetryInput;
import org.jsapi.plugin.*;

/** The same packets through the existing Dashboard path and through js-api must show the same. */
public final class JsApiBridgeTest {
    static long now=1000;
    static byte[] frame(int function,byte[] data){
        byte[] r=new byte[264];int[] p={255,11,142,1,139,199,1,0,199,1,0,function,data.length};
        for(int i=0;i<p.length;i++)r[i]=(byte)p[i];System.arraycopy(data,0,r,p.length,data.length);
        for(int i=0;i<263;i++)r[263]^=r[i];return r;
    }
    static VehicleSession session(VehicleType type){
        VehicleSession s=new VehicleSession(type,VehicleSession.Settings.profileDefaults(false),new VehicleSession.Clock(){public long nowMillis(){return now;}});
        s.setStatus(VehicleSession.Mode.NORMAL,null);return s;
    }
    static TelemetryInput input(VehicleType type,final VehicleSession s){
        return new TelemetryInput(type,new TelemetryInput.StateSink(){
            public void onSignal(String id,Object v,String unit,String src,long at){s.acceptSignal(SignalReading.available(id,v,null,unit,src,at),true);}
            public void onUnavailable(String id,String src,long at){s.acceptSignal(SignalReading.unavailable(id,src,at,SignalState.NOT_RECEIVED,null,null),true);}
        });
    }
    static final int[] LENGTH=new int[256];
    static {java.util.Arrays.fill(LENGTH,8);LENGTH[2]=4;LENGTH[0x19]=5;LENGTH[0x1c]=4;LENGTH[0x20]=6;LENGTH[0x22]=6;}
    static int checks,validSeen;
    static java.util.Map<String,Integer> diffs=new java.util.TreeMap<String,Integer>();

    static void run(VehicleType type,boolean hscan,boolean nmode,long seed){
        boolean pd=type==VehicleType.PD_KR,js=type==VehicleType.JS_KR,jsn=type==VehicleType.JSN_KR;
        Telemetry old=new Telemetry(),fresh=new Telemetry();old.profile(pd,js,jsn);fresh.profile(pd,js,jsn);
        VehicleSession s=session(type);TelemetryInput in=input(type,s);
        s.acceptSignal(SignalReading.available("vehicle.ignition",true,true,null,"bcm",now),true);
        JsApiTelemetryBridge bridge=new JsApiTelemetryBridge(s,fresh,js);bridge.poll();old.clear();
        Random random=new Random(seed);
        int[] functions={0,2,4,8,9,0x0a,0x0b,0x0d,0x13,0x14,0x19,0x1c,0x1d,0x1e,0x20,0x22};
        for(int step=0;step<4000;step++){
            now+=100;
            boolean quiet=step%400>340; // long enough for every fast value to expire
            for(int k=0;k<3&&!quiet;k++){
                now+=5; // distinct receipts inside one poll
                if(hscan){
                    int f=functions[random.nextInt(functions.length)];byte[] d=new byte[LENGTH[f]];random.nextBytes(d);
                    if(f==0x1d||f==0x1e)d[1]=(byte)random.nextInt(9);
                    if(f==4)d[5]=(byte)(random.nextInt(6)<<4);
                    if(f==0x19)d[3]=7;
                    if(f==0x20)d[1]=1;
                    if(js)old.hscanJs(0xc7,f,d,now);else if(pd)old.hscanPd(0xc7,f,d,now);else old.hscanJsn(0xc7,f,d,now);
                    in.onHscanBytes(frame(f,d),now);
                }
                if(nmode){
                    byte[] d=new byte[random.nextInt(8)==0?3:8];random.nextBytes(d);
                    if(d.length==8&&random.nextBoolean())d[2]=0;
                    byte[] add=new byte[random.nextBoolean()?19:40];random.nextBytes(add);add[4]=(byte)random.nextInt(8);
                    switch(random.nextInt(5)){
                        case 0:old.rpm(d,now);old.calculateObserved(now);in.onNModeRpm(d,now);break;
                        case 1:old.gforce(d,now);old.calculateObserved(now);in.onNModeGforce(d,now);break;
                        case 2:old.temperatures(d,now);in.onNModeTemperatures(d,now);break;
                        case 3:old.wheels(d,now);in.onNModeWheels(d,now);break;
                        default:old.additional(add,now);in.onNModeAdditional(add,now);
                    }
                }
                if(!pd){int v=random.nextInt(520);old.speed(v,now);in.onMicomSpeed(v,now);
                    if(random.nextInt(20)==0){byte[] u={(byte)random.nextInt(8),(byte)random.nextInt(256),(byte)random.nextInt(256)};old.units(u,now);in.onNModeUnits(u,now);}}
            }
            if(step%1000==999){int view=step%2000==999?1:0;old.rearView(view);in.onRearView(view,now);}
            bridge.poll();
            // Slots from the odometer on have no path of their own to compare with.
            for(int i=0;i<Telemetry.ODOMETER;i++){
                Telemetry.Sample a=old.sample(i,now),b=fresh.sample(i,now);checks++;if(a.valid)validSeen++;
                boolean same=a.valid==b.valid&&(!a.valid||Math.abs(a.value-b.value)<1e-4)&&a.held==b.held&&a.hasDisplayValue()==b.hasDisplayValue()
                    &&(!a.hasDisplayValue()||Math.abs(a.value-b.value)<1e-4||!js);
                if(!same)diff(type+(hscan?" hscan":"")+(nmode?" nmode":"")+" "+i+(a.valid==b.valid&&!a.valid?" (held number only)":""),a,b);
            }
            if(old.jsDriveMode(now)!=fresh.jsDriveMode(now))diff(type+" mode",null,null);
            float x=old.jsFuelTrial(now),y=fresh.jsFuelTrial(now);
            if(Float.isNaN(x)!=Float.isNaN(y)||Math.abs(x-y)>1e-3)diff(type+" fuel "+(hscan&&nmode),null,null);
        }
        s.close();
    }
    static void diff(String key,Telemetry.Sample a,Telemetry.Sample b){
        Integer n=diffs.get(key);diffs.put(key,n==null?1:n+1);
        if((n==null||n<2)&&a!=null)System.out.println("  "+key+" old="+a.value+"/"+a.valid+"/"+a.held+"/"+a.ageMs+" new="+b.value+"/"+b.valid+"/"+b.held+"/"+b.ageMs);
    }
    static void send(VehicleSession session, String id, Object value, String source) {
        session.acceptSignal(SignalReading.available(id,value,null,null,source,++now),true);
    }

    static void edgeCases() {
        Telemetry data=new Telemetry();
        data.profile(false,true,false);
        VehicleSession session=session(VehicleType.JS_KR);
        JsApiTelemetryBridge bridge=new JsApiTelemetryBridge(session,data,true);
        send(session,"vehicle.ignition",true,"bcm");
        String selector="transmission.selector", gear="transmission.gear";
        send(session,gear,3,"hscan");
        bridge.poll();
        assert data.sample(8,now).value==3;
        String[] positions={"P","R","N","D","M"};
        int[] expected={-1,-2,-3,103,203};
        for(int i=0;i<positions.length;i++){
            send(session,selector,positions[i],"hscan");
            bridge.poll();
            assert data.sample(8,now).valid && data.sample(8,now).value==expected[i];
        }
        session.acceptSignal(SignalReading.unavailable(gear,"hscan",++now,SignalState.NOT_RECEIVED,null,null),true);
        bridge.poll();
        assert data.sample(8,now).value==-5;
        send(session,selector,"D","hscan");
        bridge.poll();
        assert data.sample(8,now).value==-4;
        session.acceptSignal(SignalReading.unavailable(selector,"hscan",++now,SignalState.NOT_RECEIVED,null,null),true);
        bridge.poll();
        assert !data.sample(8,now).valid;
        send(session,"chassis.steering_angle",17f,"hscan");
        send(session,"tire.pressure.fl",32f,"hscan");
        bridge.poll();
        assert Telemetry.displayValue(13,data.sample(13,now).value)==17f;
        assert data.sample(18,now).valid;
        session.invalidateSource("hscan");
        bridge.poll();
        assert !data.sample(18,now).valid;
        // The first packet after reconnecting may be invalid; the number from before must stay gone.
        session.acceptSignal(SignalReading.unavailable("tire.pressure.fl","hscan",++now,SignalState.NOT_RECEIVED,null,null),true);
        bridge.poll();
        assert !data.sample(18,now).valid && !data.sample(18,now).hasDisplayValue();
        // A gear that came and went between two polls is the number the screen holds.
        session.acceptSignal(SignalReading.available(selector,"D",null,null,"hscan",++now),true);
        session.acceptSignal(SignalReading.available(gear,4,null,null,"hscan",now),true);
        session.acceptSignal(SignalReading.unavailable(gear,"hscan",++now,SignalState.NOT_RECEIVED,null,null),true);
        session.acceptSignal(SignalReading.unavailable(selector,"hscan",now,SignalState.NOT_RECEIVED,null,null),true);
        bridge.poll();
        assert !data.sample(8,now).valid && data.sample(8,now).value==104;
        send(session,"engine.rpm",2500f,"nmode");
        bridge.poll();
        assert data.sample(0,now).valid;
        session.invalidateVehicleSignals();
        send(session,"vehicle.ignition",false,"bcm");
        bridge.poll();
        assert !data.sample(0,now).hasDisplayValue();
        bridge.stop();
        session.close();
    }

    /** MICOM is silent at a steady speed; the cluster record must keep the screen's speed alive. */
    static void steadySpeed() {
        VehicleSession s=session(VehicleType.JS_KR);TelemetryInput in=input(VehicleType.JS_KR,s);
        Telemetry data=new Telemetry();data.profile(false,true,false);
        JsApiTelemetryBridge bridge=new JsApiTelemetryBridge(s,data,true);
        send(s,"vehicle.ignition",true,"bcm");bridge.poll();
        in.onMicomSpeed(80,++now);bridge.poll();
        assert data.sample(7,now).valid&&data.sample(7,now).value==80;
        for(int i=0;i<100;i++){
            now+=100;in.onHscanBytes(frame(2,new byte[]{0,(byte)161,0,0}),now);bridge.poll();
            assert data.sample(7,now).valid&&data.sample(7,now).value==80 : i;
        }
        in.onMicomSpeed(81,++now);bridge.poll();
        assert data.sample(7,now).value==81;
        now+=2100;bridge.poll();
        assert !data.sample(7,now).valid : "both paths silent";
        in.onHscanBytes(frame(0,new byte[]{0,0,55,0,0,0,(byte)255,(byte)255}),++now);bridge.poll();
        assert data.sample(Telemetry.BAT_SOC,now).valid&&data.sample(Telemetry.BAT_SOC,now).value==55;
        // CGW1: left lamp lit, parking brake set. TCS13: brake pedal. CLU12: 123456.7 km. ESP12: turning left at 10 degrees a second.
        in.onHscanBytes(frame(1,new byte[]{0,0,8,0,0,0,0,16}),++now);
        in.onHscanBytes(frame(0x1b,new byte[]{0,0,0,0,0,0,0,16}),now);
        in.onHscanBytes(frame(3,new byte[]{(byte)0x87,(byte)0xd6,0x12,0}),now);
        in.onHscanBytes(frame(0x13,new byte[]{0,0,0,0,0,(byte)0xe7,0x13,0}),now);bridge.poll();
        int[] on={Telemetry.TURN_LEFT,Telemetry.PARKING_BRAKE,Telemetry.BRAKE_PEDAL};
        for(int i:on)assert data.sample(i,now).valid&&data.sample(i,now).value==1 : i;
        assert data.sample(Telemetry.TURN_RIGHT,now).valid&&data.sample(Telemetry.TURN_RIGHT,now).value==0;
        assert Math.abs(data.sample(Telemetry.ODOMETER,now).value-123456.7f)<.05f : data.sample(Telemetry.ODOMETER,now).value;
        assert Math.abs(data.sample(Telemetry.YAW_RATE,now).value+10)<.01f : data.sample(Telemetry.YAW_RATE,now).value;
        now+=2100;bridge.poll();
        for(int i:on)assert !data.sample(i,now).valid : "a silent switch must not stay lit";
        s.close();
    }

    static void exclusiveSources() {
        final int[] running={0};
        class Client implements VehicleSource.Client {
            boolean active,busy;
            public boolean stopped(){return !active&&!busy;}
            public void start(int transmission){assert running[0]==0;running[0]++;active=true;}
            public void stop(){assert active;running[0]--;active=false;}
            public void transmissionChanged(int transmission){assert active;}
        }
        VehicleSource source=new VehicleSource();
        Client legacy=new Client(), adapter=new Client();
        source.start(legacy,0);
        source.start(adapter,1);
        assert !legacy.active && adapter.active;
        source.transmissionChanged(2);
        source.start(legacy,0);
        assert !adapter.active && legacy.active;
        source.stop();
        source.stop();
        assert running[0]==0;
        assert VehicleSource.drained();
        adapter.busy=true;
        source.start(adapter,1);
        source.stop();
        assert !VehicleSource.drained() : "a running call must hold the next js-api start";
        new VehicleSource().stop();
        assert !VehicleSource.drained() : "kept across Activity instances";
        adapter.busy=false;
        assert VehicleSource.drained();
    }

    public static void main(String[] args){
        edgeCases();
        steadySpeed();
        exclusiveSources();
        for(VehicleType type:VehicleType.values()){
            run(type,true,false,1);
            run(type,false,true,2);
        }
        // Pin the documented single-source differences so a new mismatch fails the test.
        java.util.Map<String,Integer> expected=new java.util.TreeMap<String,Integer>();
        // Only the dimmed number of an already expired or refused value; validity is the same.
        expected.put("JS_KR hscan 8 (held number only)",44);
        expected.put("JS_KR nmode 15 (held number only)",232);
        expected.put("JS_KR nmode 16 (held number only)",220);
        expected.put("JS_KR nmode 17 (held number only)",268);
        expected.put("PD_KR hscan 8",1);
        assert diffs.equals(expected) : diffs;
        System.out.println(checks+" comparisons, "+validSeen+" valid; differences "+diffs);
    }
}
