package com.veloster.dashboard.view.glass;

import com.veloster.dashboard.vehicle.ShiftGuide;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.i18n.UiText;

/** Received values and their history in the form the Glass Dock screens show. Nothing is estimated for a missing signal. */
public final class GlassData {
    public static final int MINUTE=0,FIVE_MINUTES=1,TEN_SECONDS=2;
    private static final long[] WINDOW={60000,300000,10000},REFRESH={500,1000,120};
    static final int POINTS=60;

    /** One signal over one window, averaged into evenly spaced points; NaN where nothing valid was received. */
    public static final class Track {
        public final float[] value=new float[POINTS];
        public float min=Float.NaN,max=Float.NaN;
        private long at=Long.MIN_VALUE;
        boolean empty(){return Float.isNaN(max);}
        /** Changes when the points were filled again. */
        public long revision(){return at;}
    }
    private final Track[] tracks=new Track[Telemetry.LABELS.length*WINDOW.length];
    private final float[] sum=new float[POINTS];
    private final int[] count=new int[POINTS];
    Telemetry model;
    Telemetry.Sample[] samples;
    Telemetry.DctTemperatures dct;
    ShiftGuide.Cue cue;
    long now;

    public void read(Telemetry source,Telemetry.Sample[] values,long time,int shiftTarget){
        if(source!=model){for(int i=0;i<tracks.length;i++)tracks[i]=null;maxAt=Long.MIN_VALUE;}
        model=source;samples=values;now=time;dct=source.dctTemperatures(time);
        cue=ShiftGuide.evaluate(values,shiftTarget,source.pdLayoutProfile());
    }
    /** A current value, or a held one where the vehicle only reports changes. */
    public boolean has(int signal){Telemetry.Sample s=samples[signal];return(s.valid||s.held)&&!Float.isNaN(s.value)&&!Float.isInfinite(s.value);}
    public float value(int signal,float missing){return has(signal)?Telemetry.displayValue(signal,samples[signal].value):missing;}
    public String number(int signal){return has(signal)?format(signal,value(signal,0)):"--";}
    public static String format(int signal,float v){
        if(Float.isNaN(v))return "--";
        if(signal==8)return Telemetry.gearLabel((int)v);
        if(Telemetry.jsTenthSignal(signal))return minus(Telemetry.jsTenth(v,false));
        if(signal==26||signal==34)return tenth(v);
        return whole(v);
    }
    public static String whole(float v){return Float.isNaN(v)?"--":minus(Math.round(v)+"");}
    public static String grouped(float v){return Float.isNaN(v)?"--":String.format(java.util.Locale.US,"%,d",Math.round(v));}
    public static String tenth(float v){
        if(Float.isNaN(v))return "--";
        int n=Math.round(v*10),a=Math.abs(n);return(n<0?"\u2212":"")+a/10+"."+a%10;
    }
    private static String minus(String s){return s.startsWith("-")?"\u2212"+s.substring(1):s;}
    static String degrees(float v){return Float.isNaN(v)?"--":whole(v)+"°";}
    String degrees(int signal){return degrees(value(signal,Float.NaN));}

    public Track track(int signal,int window){
        int key=signal*WINDOW.length+window;Track t=tracks[key];
        if(t==null)tracks[key]=t=new Track();
        if(t.at==Long.MIN_VALUE||now<t.at||now-t.at>=REFRESH[window]){fill(t,signal,WINDOW[window]);t.at=now;}
        return t;
    }
    private void fill(Track t,int signal,long window){
        for(int i=0;i<POINTS;i++){sum[i]=0;count[i]=0;}
        t.min=t.max=Float.NaN;
        Telemetry.Series s=model.history(signal,now,window);
        long left=now-window,previous=0;int last=-1;
        for(int i=0;i<s.size();i++){
            if(!s.valid[i]){last=-1;continue;}
            float v=Telemetry.displayValue(signal,s.values[i]);
            int at=Math.max(0,Math.min(POINTS-1,(int)((s.times[i]-left)*(POINTS-1)/window)));
            sum[at]+=v;count[at]++;
            // Points between two receipts of one unbroken run belong to the line.
            if(last>=0&&at-last>1&&!s.breakBefore[i]&&s.times[i]-previous<=2000){
                float from=sum[last]/count[last];
                for(int k=last+1;k<at;k++){sum[k]=from+(v-from)*(k-last)/(at-last);count[k]=1;}
            }
            last=at;previous=s.times[i];
            if(Float.isNaN(t.min)||v<t.min)t.min=v;
            if(Float.isNaN(t.max)||v>t.max)t.max=v;
        }
        // The newest receipt is rarely on the right edge; the line reaches it while that value is still current.
        if(last>=0&&now-previous<=2000)for(int k=last+1;k<POINTS;k++){sum[k]=sum[last]/count[last];count[k]=1;}
        for(int i=0;i<POINTS;i++)t.value[i]=count[i]==0?Float.NaN:sum[i]/count[i];
    }

    private long maxAt=Long.MIN_VALUE;private float maxG=Float.NaN;
    /** Largest combined G over the kept five minutes; both axes must come from the same receipt. */
    public float maxG(){
        if(maxAt!=Long.MIN_VALUE&&now>=maxAt&&now-maxAt<1000)return maxG;
        maxAt=now;maxG=Float.NaN;
        Telemetry.Series a=model.history(11,now,Telemetry.HISTORY_MS),b=model.history(12,now,Telemetry.HISTORY_MS);
        for(int i=0,k=0;i<a.size();i++){
            if(!a.valid[i])continue;
            while(k<b.size()&&b.times[k]<a.times[i]-Telemetry.HISTORY_STEP_MS/2)k++;
            if(k==b.size())break;
            if(!b.valid[k]||Math.abs(b.times[k]-a.times[i])>Telemetry.HISTORY_STEP_MS/2)continue;
            float g=(float)Math.sqrt(a.values[i]*a.values[i]+b.values[k]*b.values[k]);
            if(Float.isNaN(maxG)||g>maxG)maxG=g;
        }
        return maxG;
    }

    /** The engine speed reached the shift point of the settings, moving in a forward gear. */
    public boolean shift(){return cue.shift;}
    boolean dctReceived(){return !Float.isNaN(dct.oddC)||!Float.isNaN(dct.evenC);}
    public float dctHottest(){return Float.isNaN(dct.oddC)?dct.evenC:Float.isNaN(dct.evenC)?dct.oddC:Math.max(dct.oddC,dct.evenC);}
    /** A single gearbox temperature is not a clutch temperature. */
    public String dctLabel(){return UiText.t(dct.single?"변속기":"DCT 클러치");}

    /** One notice at a time: a warning lamp comes before a system the driver switched off. */
    String warning(){
        if(on(Telemetry.PD_ABS_WARNING,1))return UiText.t("ABS 경고등");
        boolean tcs=on(Telemetry.PD_TCS_ENABLED,0),esc=on(Telemetry.PD_ESC_ENABLED,0);
        return tcs&&esc?UiText.t("TCS · ESC 꺼짐"):tcs?UiText.t("TCS 꺼짐"):esc?UiText.t("ESC 꺼짐"):null;
    }
    boolean critical(){return on(Telemetry.PD_ABS_WARNING,1);}
    /** A switch the vehicle reports as on right now. */
    boolean lit(int signal){return on(signal,1);}
    private boolean on(int signal,int value){return samples[signal].valid&&Math.round(samples[signal].value)==value;}
}
