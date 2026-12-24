package com.veloster.dashboard.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Handler;
import android.os.SystemClock;
import com.veloster.dashboard.view.DashboardView;

/**
 * Emulator builds only: made-up driving and music values in place of the vehicle services.
 * scripts/build_emulator_apk.py copies this over the real client; vehicle APKs never contain it.
 */
public final class VehicleDataClient implements Runnable {
    public static final MediaState MEDIA=new MediaState();
    private static final int CARPLAY=3,STEP_MS=100;
    private static final String[][] SONGS={{"Midnight Drive","Neon Avenue"},{"밤의 고속도로","시험 밴드"},{"Coastline","Paper Lanterns"}};
    private static final int[][] COVERS={{0xff5b2a86,0xffff7a59},{0xff0b3d5c,0xff36c5c0},{0xffe0a030,0xff7a2f4f}};
    private static final int[] SONG_MS={222000,187000,241000};
    private static final float[] TOP={0,42,72,108,146,188,230};
    private final Handler handler=new Handler();
    private boolean active;
    private long began,songAt;
    private int song=-1;

    public VehicleDataClient(Context context){}

    /** First launch opens the design under test; later choices are kept. */
    public static void firstRun(Context context){
        android.content.SharedPreferences ui=context.getSharedPreferences("pit_vehicle_ui",0);
        if(ui.contains("render_engine"))return;
        ui.edit().putInt("render_engine",1).commit();
        context.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","glass_dock_dark").commit();
        com.veloster.i18n.LanguageSettings.save(context,"ko");
    }
    public synchronized void start(){
        if(active)return;
        active=true;
        if(began==0)began=SystemClock.elapsedRealtime();
        DashboardView.ignition(true);
        DashboardView.vehicleTelemetry().externalInput(true);
        run();
    }
    public synchronized void stop(){active=false;handler.removeCallbacks(this);}

    public synchronized void run(){
        if(!active)return;
        long now=SystemClock.elapsedRealtime();
        double t=(now-began)/1000.0;
        drive(DashboardView.vehicleTelemetry(),t,now);
        music(now);
        handler.postDelayed(this,STEP_MS);
    }
    private static float speed(double t){
        // 60 s loop: pull away, cruise, slow down, stand still.
        double p=t%60;
        double v=p<22?150*Math.sin(p/22*Math.PI/2):p<38?150-8*Math.sin((p-22)/16*Math.PI*2):p<54?150*Math.cos((p-38)/16*Math.PI/2):0;
        return (float)Math.max(0,v);
    }
    private static void drive(Telemetry d,double t,long now){
        float speed=speed(t),change=(speed(t+.2)-speed(t))/.2f;
        int gear=1;while(gear<6&&speed>TOP[gear])gear++;
        float rpm=speed<1?780:Math.max(1100,1400+4700*(speed-TOP[gear-1]*.55f)/(TOP[gear]-TOP[gear-1]*.55f));
        float throttle=Math.max(0,Math.min(100,change*9+(speed>1?14:0))),brake=Math.max(0,Math.min(70,-change*5));
        float side=speed>20?(float)(.55*Math.sin(t*.45)):0,warm=(float)Math.min(1,t/120);
        float[] value=new float[Telemetry.LABELS.length];
        java.util.Arrays.fill(value,Float.NaN);
        value[0]=rpm;value[2]=62+31*warm;
        for(int i=3;i<=7;i++)value[i]=speed;
        value[8]=speed<1?0:100+gear;value[9]=throttle;value[10]=brake;value[11]=side;value[12]=change/35.3f;
        value[Telemetry.STEERING]=side*70;value[Telemetry.AMBIENT]=21;
        value[Telemetry.TORQUE]=throttle*2.65f;value[Telemetry.POWER]=throttle*2.65f*rpm/7024f;value[Telemetry.BOOST]=throttle*.012f;
        value[18]=34;value[19]=34;value[20]=33;value[21]=33;
        value[Telemetry.TCS]=0;value[Telemetry.ESC]=0;value[Telemetry.ABS]=0;
        value[Telemetry.BAT_SOC]=88;value[Telemetry.BAT_VOLTAGE]=(float)(14.1+.1*Math.sin(t*.7));value[Telemetry.STEERING_SPEED]=Math.abs(side)*30;
        value[Telemetry.INTAKE]=(float)(34+6*Math.sin(t*.05));value[Telemetry.ACCEL_PEDAL]=throttle;
        value[Telemetry.PD_TCS_ENABLED]=1;value[Telemetry.PD_ESC_ENABLED]=1;
        // The ABS warning shows for the last 8 s of every second loop.
        value[Telemetry.PD_ABS_WARNING]=t%120>112?1:0;
        value[Telemetry.CLUSTER_FUEL]=11.2f;value[Telemetry.CLUSTER_RANGE]=420;
        for(int i=0;i<value.length;i++)d.externalValue(i,value[i],!Float.isNaN(value[i]),now,"emulator");
        d.externalJs(t%120<60?Telemetry.JsDriveMode.NORMAL:Telemetry.JsDriveMode.SPORT,11.2f);
        d.externalDctObserved(true);d.externalDct(55+29*warm,52+29*warm,now);
    }
    private void music(long now){
        if(song>=0&&now-songAt<SONG_MS[song]){
            MEDIA.update(CARPLAY,false,null,false,null,true,now-songAt,false,0,false,now);
            return;
        }
        song=(song+1)%SONGS.length;songAt=now;
        MEDIA.mode(0x73);
        MEDIA.update(CARPLAY,true,SONGS[song][0],true,SONGS[song][1],true,0,true,SONG_MS[song],false,now);
        MEDIA.playback(CARPLAY,1);
        MEDIA.artwork(CARPLAY,false,null,cover(COVERS[song]),false);
    }
    private static byte[] cover(int[] colors){
        Bitmap image=Bitmap.createBitmap(300,300,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0,0,300,300,colors[0],colors[1],Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,300,300,paint);
        paint.setShader(null);paint.setColor(0x55ffffff);canvas.drawCircle(205,110,62,paint);
        paint.setColor(0x33000000);canvas.drawRect(0,205,300,300,paint);
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        image.compress(Bitmap.CompressFormat.PNG,100,bytes);image.recycle();
        return bytes.toByteArray();
    }
}
