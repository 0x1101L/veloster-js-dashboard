package com.veloster.dashboard.debugger;

import com.veloster.dashboard.vehicle.Telemetry;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Private one-line-per-second record of the JS values on screen, the same for the legacy and js-api paths,
 * so the two can be compared later. It only writes values already held; it never asks the vehicle for data.
 * No wall clock, media, destination or device identity is accepted.
 */
public final class JsSessionLog {
    public static final int CONTRACT_VERSION=1;
    static final long LIMIT=8L<<20;
    public static final String CURRENT="js-session.log",PREVIOUS="js-session.previous.log";
    private static final long SAMPLE_MS=1000;
    private static final int GEAR=8;
    private static final String[] BINDINGS={"bcm","nmode","speed","pgs","hscan","dct"};
    public interface Output { void line(String text); }
    private static volatile Output output;
    private static long sampledAt=-1;
    private static String gear;

    private final File directory;
    private final long limit;
    public JsSessionLog(File directory){this(directory,LIMIT);}
    JsSessionLog(File directory,long limit){this.directory=directory;this.limit=limit;}

    /** Null stops recording. */
    public static synchronized void setOutput(Output next){output=next;sampledAt=-1;gear=null;}

    /** A closing screen must not stop the recording of the one that replaced it. */
    public static synchronized void clearOutput(Output old){if(output==old)setOutput(null);}

    /** Binding states, path switches, ignition and rear view. Anything else is ignored. */
    public static void event(long now,String name,String value){
        Output out=output;
        if(out==null||name==null||value==null||!accepts(name)||"received".equals(value))return;
        out.line("JS_SESSION v="+CONTRACT_VERSION+" E t="+now+" "+name+"="+token(value));
    }
    private static boolean accepts(String name){
        if("ignition".equals(name)||"rear_view".equals(name)||"gear".equals(name)||"binding.vehicle_source".equals(name)||"dct.service".equals(name))return true;
        for(String each:BINDINGS)if(name.equals("binding."+each))return true;
        return false;
    }
    /** Call at every UI tick on the main thread; gear changes are written at once, everything else once a second. */
    public static synchronized void tick(long now,Telemetry data,JsDiagState diagnostics){
        Output out=output;
        if(out==null)return;
        Telemetry.Sample shown=data.sample(GEAR,now);
        String next=shown.valid?Integer.toString((int)shown.value):status(shown);
        if(!next.equals(gear)){gear=next;event(now,"gear",next);}
        if(sampledAt>=0&&now>=sampledAt&&now-sampledAt<SAMPLE_MS)return;
        sampledAt=now;
        out.line(sample(now,data,diagnostics.snapshot(now)));
    }
    /** Each slot is index:status:value:age:source; status is V current, H held, X expired, I refused, N never. */
    static String sample(long now,Telemetry data,JsDiagState.Snapshot diagnostics){
        Telemetry.DctTemperatures dct=data.dctTemperatures(now);
        StringBuilder out=new StringBuilder(1200).append("JS_SESSION v=").append(CONTRACT_VERSION).append(" S t=").append(now)
            .append(" path=").append(token(diagnostics.source("vehicle_source").status))
            .append(" transmission=").append(dct.transmissionSetting).append(" mode=").append(data.jsDriveMode(now))
            .append(" fuel=").append(number(data.jsFuelTrial(now)))
            .append(" dct=").append(number(dct.oddC)).append('/').append(number(dct.evenC));
        for(String name:BINDINGS){
            JsDiagState.SourceSnapshot source=diagnostics.source(name);
            out.append(' ').append(name).append('=').append(token(source.status)).append(':').append(source.count).append(':').append(source.ageMs);
        }
        out.append(" slots=");
        Telemetry.Sample[] samples=data.snapshot(now);
        for(int i=0;i<samples.length;i++){
            Telemetry.Sample s=samples[i];
            if(i>0)out.append(',');
            out.append(i).append(':').append(status(s));
            if(!s.seen&&!s.hasDisplayValue())continue;
            out.append(':').append(s.hasDisplayValue()?number(s.value):"na").append(':').append(s.ageMs==Long.MAX_VALUE?-1:s.ageMs).append(':').append(token(s.source));
        }
        return out.toString();
    }
    private static String status(Telemetry.Sample s){return s.valid?"V":s.held?"H":s.stale?"X":s.seen?"I":"N";}
    private static String number(float value){return Float.isNaN(value)||Float.isInfinite(value)?"na":Float.toString(value);}
    private static String token(String value){
        String clean=value==null?"unknown":value.replaceAll("[^A-Za-z0-9_.()-]","_");
        return clean.length()>48?clean.substring(0,48):clean;
    }

    /** Keeps two files of at most {@link #LIMIT}. Returns false on storage failure. */
    public synchronized boolean write(String text){
        try{
            byte[] line=(text+"\n").getBytes("UTF-8");
            if(!directory.isDirectory()&&!directory.mkdirs())return false;
            File current=new File(directory,CURRENT),previous=new File(directory,PREVIOUS);
            if(current.length()+line.length>limit){
                if(previous.exists()&&!previous.delete())return false;
                if(!current.renameTo(previous))return false;
            }
            FileOutputStream out=new FileOutputStream(current,true);
            try{out.write(line);}finally{out.close();}
            return true;
        }catch(IOException e){return false;}
        catch(SecurityException e){return false;}
    }
}
