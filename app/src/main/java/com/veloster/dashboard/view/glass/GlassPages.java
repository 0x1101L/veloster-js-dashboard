package com.veloster.dashboard.view.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.gauge.GaugeLayout;
import com.veloster.dashboard.view.gauge.JsGaugeRenderer;
import com.veloster.dashboard.view.graph.GraphLayout;
import com.veloster.i18n.UiText;
import static com.veloster.dashboard.view.glass.GlassInk.*;

/**
 * The parts and pages of the Glass Dock design. Coordinates are those of the 800 by 480 screen in the approved v3 mock-up; {@link GlassFrame}
 * says how far a part moves on the wide screen, which follows the wide v1 mock-up.
 */
final class GlassPages {
    static final float HERO_X=88,HERO_W=432,CARD_X=529,CARD_W=264,CARD_H=143,TOP=7;
    static final float[] ROW={7,158,309};
    /** Centre of the transport row in the media card and on the music page. */
    static final float CARD_CONTROL_X=661,CARD_CONTROL_Y=418,CARD_CONTROL_GAP=78,MUSIC_CONTROL_X=292,MUSIC_CONTROL_Y=292,MUSIC_CONTROL_GAP=116,
        WIDE_MUSIC_CONTROL_X=896,WIDE_MUSIC_CONTROL_Y=366,WIDE_MUSIC_CONTROL_GAP=150;
    static final int[][] APPS={
        {GlassIcons.DASH,GlassIcons.F1,GlassIcons.MUSIC,GlassIcons.GAUGE,GlassIcons.GRAPH,GlassIcons.SETTINGS,GlassIcons.PHONE,GlassIcons.CAR},
        {GlassIcons.APPS,GlassIcons.BLUETOOTH,GlassIcons.WIFI,GlassIcons.USB,GlassIcons.DIAGNOSTICS,GlassIcons.RESTART}};

    private final GlassInk g;
    private final GlassIcons icons;
    private final GlassData d;
    GlassFrame f=GlassFrame.NARROW;
    ThemeResources resources;
    MediaState.Snapshot track;
    Bitmap artwork;
    boolean controls=true;
    int pressedControl=NO_CONTROL;
    long uiNow;
    boolean still;
    static final int NO_CONTROL=9;
    private final float[] x=new float[GlassData.POINTS],y=new float[GlassData.POINTS];
    GlassPages(GlassInk ink,GlassIcons icons,GlassData data){g=ink;this.icons=icons;d=data;}

    // Bars, dots and arcs glide to a new value; numbers always show the received one.
    static final int S_BOOST=0,S_PEDAL=1,S_BRAKE=2,S_TORQUE=3,S_LAT=4,S_LONG=5,S_WARN=6;
    private final float[] shown=new float[7];
    private final long[] shownAt=new long[7];
    private boolean moving;
    boolean moving(){return moving;}
    void beginFrame(){moving=false;}
    private float glide(int slot,float target){
        long gap=uiNow-shownAt[slot];shownAt[slot]=uiNow;
        if(still||gap<0||gap>500||Float.isNaN(shown[slot])){shown[slot]=target;return target;}
        float v=target+(shown[slot]-target)*(float)Math.exp(-gap/90.0);
        if(Math.abs(v-target)<.002f)v=target;else moving=true;
        return shown[slot]=v;
    }
    private float level(int signal,float max){return Math.max(0,Math.min(1,d.value(signal,0)/max));}

    // ---- dashboard
    private void hero(){
        g.hero(HERO_X,TOP,HERO_W,445);
        if(resources!=null)g.bitmap(resources.art("glow"),HERO_X,TOP,1);
    }
    private void pill(String a,String au,String b,String bu,String e,String eu){pill(a,au,b,bu,e,eu,null,null);}
    /** Up to four values; a null one takes no room. */
    private void pill(String a,String au,String b,String bu,String e,String eu,String h,String hu){
        g.round(102,394,404,46,23,g.fill(WHITE,g.t.pillAlpha));
        String[] v={a,b,e,h},u={au,bu,eu,hu};float[] w=new float[4];float total=0;int n=0;
        for(int i=0;i<4;i++)if(v[i]!=null){w[i]=g.width(v[i],17,SEMIBOLD)+4+g.width(u[i],14,MEDIUM);total+=w[i];n++;}
        float gap=n>1?Math.min(26,(388-total)/(n-1)):0,left=304-(total+gap*(n-1))/2;
        for(int i=0;i<4;i++)if(v[i]!=null){g.unit(v[i],u[i],left,423.5f,17,14,4,LEFT);left+=w[i]+gap;}
    }
    void dots(int count,float at){
        for(int i=0;i<count&&count>1;i++){
            float on=Math.max(0,1-Math.abs(i-at));
            g.c.drawCircle(f.dotsX+(i-(count-1)/2f)*17,f.dotsY,3.7f,g.fill(g.t.ink,.32f+.68f*on));
        }
    }
    private void card(int row){g.card(CARD_X,ROW[row],CARD_W,CARD_H);}
    private void head(int row,int symbol,String label,String value,String unit){
        float top=ROW[row];icons.symbol(symbol,545,top+15);
        g.fit(label,614,top+39,15,g.t.sub,MEDIUM,LEFT,165);g.unit(value,unit,614,top+66,28,17,5,LEFT);
    }
    private void feet(int row,String a,String av,String b,String bv){
        float top=ROW[row];g.line(545,top+87,232);
        g.pair(a,av,545,top+119,LEFT);g.pair(b,bv,777,top+119,RIGHT);
    }
    private void two(int row,String a,String av,String b,String bv){
        float top=ROW[row];
        g.text(av,595,top+82,40,g.t.ink,SEMIBOLD,CENTER);g.fit(a,595,top+108,15,g.t.sub,MEDIUM,CENTER,116);
        g.text(bv,727,top+82,40,g.t.ink,SEMIBOLD,CENTER);g.fit(b,727,top+108,15,g.t.sub,MEDIUM,CENTER,116);
        g.c.drawRect(660.5f,top+38,661.5f,top+106,g.fill(g.t.ink,.13f));
    }
    private static final int[] TYRES={Telemetry.TPMS_FL,Telemetry.TPMS_FR,Telemetry.TPMS_RL,Telemetry.TPMS_RR};
    private final Shader boost=new LinearGradient(557,0,765,0,new int[]{0xff5ac8fa,0xff2f7bff},null,Shader.TileMode.CLAMP);
    /** One dashboard slide of the narrow screen: the large panel and the two cards above the media card. */
    void slide(int i){
        hero();
        if(i==0){car();card(0);coolant();card(1);boost();}
        else if(i==1){forces();pedals();}
        else{
            temperatures(0);card(0);outside();card(1);
            if(d.dctReceived())two(1,UiText.t("흡기"),d.degrees(Telemetry.INTAKE),UiText.t("외기"),d.degrees(Telemetry.AMBIENT));
            else{
                GlassData.Track battery=d.track(Telemetry.BAT_VOLTAGE,GlassData.FIVE_MINUTES);
                head(1,GlassIcons.BATTERY,UiText.t("배터리"),d.number(Telemetry.BAT_VOLTAGE),"V");
                feet(1,UiText.t("최저"),GlassData.tenth(battery.min),UiText.t("최고"),GlassData.tenth(battery.max));
            }
        }
    }
    /** What stays in place on the wide dashboard: the car, the frame of the sliding panel and the right column. */
    void wideDashboard(boolean mediaPressed){
        g.hero(HERO_X,TOP,452,466);
        g.c.save();g.c.translate(10,10);
        if(resources!=null)g.bitmap(resources.art("glow"),HERO_X,TOP,1);
        car();g.c.restore();
        g.hero(548,TOP,452,466);
        g.c.save();g.c.translate(f.column,0);card(0);card(1);boost();mediaCard(mediaPressed);g.c.restore();
    }
    /** The parts of the wide dashboard that change with the slide: the middle panel and, beside it, the values it does not show. */
    void widePanel(int i){if(i==0)temperatures(10);else forces();}
    void wideCard(int i){if(i==0)outside();else coolant();}

    /** Car with tyre pressures, the warning and the trip values. */
    private void car(){
        String warning=d.warning();
        float shift=27*glide(S_WARN,warning==null?0:1);
        g.c.save();g.c.translate(0,shift);
        if(resources!=null)g.bitmap(resources.art("car"),184,-4,1);
        for(int i=0;i<4;i++){
            float tx=i%2==0?200:408,ty=i<2?112:294;int side=i%2==0?RIGHT:LEFT;
            g.text(d.number(TYRES[i]),tx,ty,42,g.t.ink,SEMIBOLD,side);g.text(Telemetry.UNITS[TYRES[i]],tx,ty+21,15,g.t.sub,MEDIUM,side);
        }
        lamps();
        g.c.restore();
        if(warning!=null)badge(warning,d.critical());
        pill(d.number(Telemetry.CLUSTER_RANGE),"km",d.number(Telemetry.CLUSTER_FUEL),"km/L",d.number(Telemetry.BAT_VOLTAGE),"V");
        if(d.lit(Telemetry.PARKING_BRAKE))parkingBrake();
        if(d.has(Telemetry.ODOMETER)){
            g.unit(GlassData.grouped(d.value(Telemetry.ODOMETER,0)),"km",500,42,17,14,4,RIGHT);g.text(UiText.t("누적"),500,61,13,g.t.sub,MEDIUM,RIGHT);
        }
    }
    private void coolant(){
        head(0,GlassIcons.COOLANT,UiText.t("냉각수"),d.degrees(2),"");
        feet(0,UiText.t("흡기"),d.degrees(Telemetry.INTAKE),UiText.t("외기"),d.degrees(Telemetry.AMBIENT));
    }
    private void boost(){
        g.arc(661,336,130,216.87f,106.26f,g.stroke(g.t.well,g.t.wellAlpha+.06f,9));
        float at=glide(S_BOOST,level(Telemetry.BOOST,1.5f));
        if(at>.004f)g.arc(661,336,130,216.87f,106.26f*at,g.shadeStroke(boost,1,9));
        g.unit(d.number(Telemetry.BOOST),"bar",661,256,34,16,4,CENTER);g.text(UiText.t("부스트"),661,284,15,g.t.sub,MEDIUM,CENTER);
    }
    private final Shader amberLight=light(0xffb020),redLight=light(0xff2a1c);
    private static Shader light(int rgb){return new RadialGradient(0,0,1,new int[]{0xf0000000|rgb,0x80000000|rgb,rgb},new float[]{0,.4f,1},Shader.TileMode.CLAMP);}
    private void shine(Shader light,float x,float y,float w,float h){
        g.c.save();g.c.translate(x,y);g.c.scale(w,h);g.c.drawCircle(0,0,1,g.shade(light,1));g.c.restore();
    }
    /** The car's own lamps light up: brake lamps with the pedal, the corners and an arrow with the turn signals. */
    private void lamps(){
        if(d.lit(Telemetry.BRAKE_PEDAL)){shine(redLight,252,338,34,24);shine(redLight,356,338,34,24);}
        for(int way=-1;way<=1;way+=2)if(d.lit(way<0?Telemetry.TURN_LEFT:Telemetry.TURN_RIGHT)){
            shine(amberLight,304+way*51,62,30,30);shine(amberLight,304+way*60,326,28,28);
            for(int i=0;i<3;i++){float x=304+way*(112+i*17);g.poly(false,g.stroke(0x22b14a,.35f+.325f*i,5.5f),x,189,x+way*12,203,x,217);}
        }
    }
    private void parkingBrake(){
        g.stroke(RED,1,2.8f);g.c.drawCircle(128,40,12.5f,g.p);g.arc(128,40,18.5f,140,80,g.p);g.arc(128,40,18.5f,320,80,g.p);
        g.text("P",128,46,17,RED,BOLD,CENTER);
    }
    private void badge(String label,boolean critical){
        float w=66+g.width(label,18,BOLD),left=304-w/2;int back=critical?0xe5372c:0xffb020,ink=critical?WHITE:0x1a1200;
        g.round(left,19,w,40,20,g.fill(back,1));
        float m=left+27;
        g.poly(true,g.fill(ink,1),m,28.5f,m+11.5f,48.5f,m-11.5f,48.5f);
        g.c.drawLine(m,35.5f,m,41,g.stroke(back,1,2.6f));g.c.drawCircle(m,45.1f,1.4f,g.fill(back,1));
        g.text(label,left+48,45.5f,18,ink,BOLD,LEFT);
    }

    private final Shader glow=new RadialGradient(0,0,38,new int[]{0x99ff9f0a,0x44ff9f0a,0x00ff9f0a},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
    /** Friction circle with a three second trail around 304, 212. */
    private void friction(float textSize){
        final float cx=304,cy=212,full=103;int ink=g.t.ink;
        float[] rings={154,103,52},soft={.10f,.09f,.10f};
        for(int i=0;i<3;i++){g.c.drawCircle(cx,cy,rings[i],g.fill(ink,soft[i]*.35f));g.c.drawCircle(cx,cy,rings[i],g.stroke(ink,soft[i]*1.8f,1.5f));}
        g.c.drawRect(cx-154,cy-.5f,cx+154,cy+.5f,g.fill(ink,.10f));g.c.drawRect(cx-.5f,cy-154,cx+.5f,cy+154,g.fill(ink,.10f));
        g.text("0.5",cx+7,cy+45,textSize,g.t.sub,MEDIUM,LEFT);g.text("1.0",cx+7,cy+96,textSize,g.t.sub,MEDIUM,LEFT);
        if(d.has(11)&&d.has(12)){
            float lat=glide(S_LAT,d.value(11,0)),lon=glide(S_LONG,d.value(12,0));
            GlassData.Track a=d.track(11,GlassData.TEN_SECONDS),b=d.track(12,GlassData.TEN_SECONDS);
            int n=18,from=GlassData.POINTS-n;
            float px=Float.NaN,py=Float.NaN;
            for(int i=0;i<n;i++){
                float vx=i==n-1?lat:a.value[from+i],vy=i==n-1?lon:b.value[from+i];
                if(Float.isNaN(vx)||Float.isNaN(vy)){px=Float.NaN;continue;}
                float k=reach(vx,vy),qx=cx+vx*full*k,qy=cy-vy*full*k;
                if(!Float.isNaN(px))g.c.drawLine(px,py,qx,qy,g.stroke(AMBER,.9f*i/(n-1f),7*(.35f+.65f*i/(n-1f))));
                px=qx;py=qy;
            }
            float k=reach(lat,lon),bx=cx+lat*full*k,by=cy-lon*full*k;
            g.c.save();g.c.translate(bx,by);g.c.drawCircle(0,0,38,g.shade(glow,1));g.c.restore();
            g.c.drawCircle(bx,by,13,g.fill(AMBER,1));g.c.drawCircle(bx,by,13,g.stroke(WHITE,1,4));
        }
    }
    private void forces(){
        friction(13);
        float now=d.has(11)&&d.has(12)?(float)Math.hypot(d.value(11,0),d.value(12,0)):Float.NaN;
        g.unit(gText(now),"G",114,58,38,18,6,LEFT);
        g.text(UiText.t("최대"),496,41,15,g.t.sub,MEDIUM,RIGHT);g.text(gText(d.maxG()),496,65,22,g.t.ink,SEMIBOLD,RIGHT);
        pill(size(11),UiText.t("횡 G"),size(12),UiText.t("종 G"),d.has(13)?GlassData.degrees(d.value(13,0)):"--",UiText.t("조향"),
            d.has(Telemetry.YAW_RATE)?d.number(Telemetry.YAW_RATE):null,UiText.t("°/s 회전"));
    }
    private void pedals(){
        g.card(CARD_X,TOP,CARD_W,294);
        int pedal=g.t.dark?WHITE:0x30b957;
        meter(545,S_PEDAL,Telemetry.ACCEL_PEDAL,100,UiText.t("액셀"),"%",pedal,pedal,g.t.dark?0x0b0d12:WHITE);
        meter(625,S_BRAKE,10,100,UiText.t("브레이크"),"bar",RED,RED,WHITE);
        meter(705,S_TORQUE,Telemetry.TORQUE,500,UiText.t("토크"),"N·m",0x5ac8fa,0x2f7bff,WHITE);
    }
    private static float reach(float a,float b){float v=(float)Math.hypot(a,b);return v>1.48f?1.48f/v:1;}
    private static String gText(float v){return Float.isNaN(v)?"--":Telemetry.jsTenth(v,false);}
    private String size(int signal){return d.has(signal)?gText(Math.abs(d.value(signal,0))):"--";}
    private void meter(float left,int slot,int signal,float max,String label,String unit,int top,int bottom,int on){
        float at=glide(slot,level(signal,max));g.bar(left,23,72,224,20,at,top,bottom);
        // The number sits near the bottom: it needs the bar behind it before it may use the colour made for the bar.
        int ink=at>.22f?on:g.t.ink;
        g.text(d.number(signal),left+36,219,25,ink,SEMIBOLD,CENTER);g.text(unit,left+36,236,13,ink,.75f,MEDIUM,CENTER);
        boolean pressed=signal==10&&d.lit(Telemetry.BRAKE_PEDAL);
        g.fit(label,left+36,280,15,pressed?RED:g.t.sub,pressed?BOLD:MEDIUM,CENTER,76);
    }

    private final Shader area=vertical(140,345,0x57ff9f0a,0x00ff9f0a);
    /** Coolant and intake over five minutes. */
    private void temperatures(float more){
        final float left=112-more,right=464+more;
        GlassData.Track coolant=d.track(2,GlassData.FIVE_MINUTES),intake=d.track(Telemetry.INTAKE,GlassData.FIVE_MINUTES);
        legend(118-more,AMBER,UiText.t("냉각수"),d.degrees(2));legend(272,BLUE,UiText.t("흡기"),d.degrees(Telemetry.INTAKE));
        float low=Math.min(0,floor20(Math.min(or(coolant.min,0),or(intake.min,0)))),high=Math.max(120,low+120);
        for(int i=0;i<4;i++){
            float v=low+(high-low)*i/3,line=345-205*i/3f;
            g.c.drawRect(left,line-.5f,right,line+.5f,g.fill(g.t.ink,.11f));g.text(GlassData.whole(v),506+more/2,line+4.5f,13,g.t.sub,MEDIUM,RIGHT);
        }
        plot(coolant,left,right,140,345,low,high);g.curve(x,y,GlassData.POINTS,345,g.shade(area,1));
        plot(intake,left,right,140,345,low,high);line(BLUE,4.5f,7);
        plot(coolant,left,right,140,345,low,high);line(AMBER,4.5f,7);
        g.text(UiText.t("5분 전"),left,368,13,g.t.sub,MEDIUM,LEFT);g.text(UiText.t("지금"),right,368,13,g.t.sub,MEDIUM,RIGHT);
        pill(GlassData.degrees(coolant.max),UiText.t("냉각수 최고"),null,null,GlassData.degrees(intake.max),UiText.t("흡기 최고"));
    }
    /** Clutch temperatures where the car reports them, the outside temperature otherwise. */
    private void outside(){
        if(d.dctReceived()){
            head(0,GlassIcons.CLUTCH,d.dctLabel(),GlassData.degrees(d.dctHottest()),"");
            if(!d.dct.single)feet(0,UiText.t("홀수단"),GlassData.degrees(d.dct.oddC),UiText.t("짝수단"),GlassData.degrees(d.dct.evenC));
        }else{
            GlassData.Track out=d.track(Telemetry.AMBIENT,GlassData.FIVE_MINUTES);
            head(0,GlassIcons.OUTSIDE,UiText.t("외기"),d.degrees(Telemetry.AMBIENT),"");
            feet(0,UiText.t("최저"),GlassData.degrees(out.min),UiText.t("최고"),GlassData.degrees(out.max));
        }
    }
    private static float or(float v,float other){return Float.isNaN(v)?other:v;}
    private static float floor20(float v){return (float)Math.floor(v/20)*20;}
    private void legend(float at,int rgb,String label,String value){
        g.c.drawCircle(at,40,5,g.fill(rgb,1));g.fit(label,at+12,45.5f,16,g.t.sub,MEDIUM,LEFT,130);g.text(value,at-6,98,52,g.t.ink,SEMIBOLD,LEFT);
    }
    private void plot(GlassData.Track t,float left,float right,float top,float bottom,float low,float high){
        for(int i=0;i<GlassData.POINTS;i++){
            x[i]=left+(right-left)*i/(GlassData.POINTS-1);float v=t.value[i];
            y[i]=Float.isNaN(v)?Float.NaN:bottom-(bottom-top)*Math.max(0,Math.min(1,(v-low)/(high-low)));
        }
    }
    private void line(int rgb,float width,float dot){
        g.curve(x,y,GlassData.POINTS,Float.NaN,g.stroke(rgb,1,width));
        int last=GlassData.POINTS-1;
        if(dot>0&&!Float.isNaN(y[last])){g.c.drawCircle(x[last],y[last],dot,g.fill(rgb,1));g.c.drawCircle(x[last],y[last],dot,g.stroke(WHITE,1,3));}
    }

    // ---- gauges and graphs
    private static int hue(int signal){
        switch(signal){
        case 0:case 1:case 2:return AMBER;case 9:case Telemetry.ACCEL_PEDAL:return GREEN;case 10:return RED;
        case 11:case 12:case 13:case Telemetry.STEERING_SPEED:return 0xbf7bff;case Telemetry.POWER:case Telemetry.TORQUE:case Telemetry.BOOST:return 0x32c8f4;
        case Telemetry.BAT_VOLTAGE:case Telemetry.BAT_SOC:case Telemetry.CLUSTER_FUEL:return 0xffc814;default:return BLUE;}
    }
    private static boolean flag(int signal){return Telemetry.onOff(signal);}
    private String shownValue(int signal){
        if(flag(signal))return d.has(signal)?UiText.t(d.value(signal,0)>=.5f?"켜짐":"꺼짐"):"--";
        return d.number(signal);
    }
    void gauges(GaugeLayout layout,int page,int pressed){
        final float cardW=f.gaugeW,cardH=f.gaugeH,radius=f.gaugeRadius,width=f.gaugeStroke;int n=f.gauges(),columns=f.gaugeColumns;
        for(int i=0;i<n;i++){
            int slot=page*n+i,signal=layout.signal(slot),style=layout.style(slot),rgb=hue(signal);
            float left=88+i%columns*f.gaugeStepX,top=TOP+i/columns*f.gaugeStepY,cx=left+cardW/2,cy=top+f.gaugeCentre;
            g.card(left,top,cardW,cardH);
            if(slot==pressed)g.round(left,top,cardW,cardH,27,g.fill(g.t.ink,.08f));
            String value=shownValue(signal),unit=Telemetry.UNITS[signal];
            float low=JsGaugeRenderer.min(signal,unit),high=JsGaugeRenderer.max(signal,unit);
            boolean known=d.has(signal);
            float at=known?Math.max(0,Math.min(1,(d.value(signal,0)-low)/(high-low))):0;
            // G and steering grow from the middle, everything else from the low end.
            float zero=low<0&&high==-low?.5f:0,start=Math.min(zero,at),sweep=Math.abs(at-zero);
            if(style==0){
                g.arc(cx,cy,radius,135,270,g.stroke(g.t.well,g.t.wellAlpha+.06f,width));
                if(sweep>.003f)g.arc(cx,cy,radius,135+270*start,270*sweep,g.stroke(rgb,1,width));
            }else if(style==1){
                g.round(left+22,top+146,cardW-44,13,6.5f,g.fill(g.t.well,g.t.wellAlpha+.06f));
                if(sweep>.003f){float w=Math.max(13,(cardW-44)*sweep);g.round(left+22+Math.min((cardW-44)*start,cardW-44-w),top+146,w,13,6.5f,g.fill(rgb,1));}
            }
            float room=style==0?116:cardW-36,base=style==0?cy+13:style==1?top+100:top+112,size=style==0?f.gaugeText:style==1?54:64;
            g.fit(value,cx,base,size,g.t.ink,SEMIBOLD,CENTER,room);
            if(unit.length()>0)g.text(unit,cx,base+(style==0?24:27),15,g.t.sub,MEDIUM,CENTER);
            g.fit(UiText.t(Telemetry.LABELS[signal]),cx,top+cardH-19,17,g.t.ink,SEMIBOLD,CENTER,cardW-28);
        }
    }
    private final Shader[] areas=new Shader[GraphLayout.GLASS_SLOTS];private final int[] areaHue=new int[GraphLayout.GLASS_SLOTS];
    /** One large graph; the list beside it shows every chosen signal and selects. */
    void graphs(GraphLayout layout,int selected,int pressed){
        selected=Math.max(0,Math.min(layout.count()-1,selected));
        int signal=layout.signal(selected),rgb=hue(signal),window=layout.window()==60000?GlassData.MINUTE:GlassData.FIVE_MINUTES;
        final float more=f.column,right=454+more;boolean minute=window==GlassData.MINUTE;
        g.hero(HERO_X,TOP,HERO_W+more,466);
        GlassData.Track t=d.track(signal,window);
        g.fit(UiText.t(Telemetry.LABELS[signal]),112,46,17,g.t.sub,MEDIUM,LEFT,250);
        g.unit(shownValue(signal),Telemetry.UNITS[signal],112,98,52,20,7,LEFT);
        g.round(376+more,26,128,40,20,g.fill(g.t.well,g.t.wellAlpha));
        g.round((minute?379:440)+more,29,61,34,17,g.fill(WHITE,g.t.dark?.24f:.95f));
        g.text(UiText.t("1분"),409.5f+more,51.5f,16,minute?g.t.ink:g.t.sub,SEMIBOLD,CENTER);g.text(UiText.t("5분"),470.5f+more,51.5f,16,minute?g.t.sub:g.t.ink,SEMIBOLD,CENTER);
        scale(t,signal);
        for(int i=0;i<4;i++){
            float line=410-260*i/3f;
            g.c.drawRect(112,line-.5f,right,line+.5f,g.fill(g.t.ink,.11f));g.text(tick(scaleLow+scaleStep*i),505+more,line+4.5f,13,g.t.sub,MEDIUM,RIGHT);
        }
        if(areas[selected]==null||areaHue[selected]!=rgb){areas[selected]=vertical(150,410,0x6b000000|rgb,rgb);areaHue[selected]=rgb;}
        plot(t,112,right,150,410,scaleLow,scaleLow+3*scaleStep);
        g.curve(x,y,GlassData.POINTS,410,g.shade(areas[selected],1));line(rgb,5,8);
        g.text(UiText.t(minute?"1분 전":"5분 전"),112,440,14,g.t.sub,MEDIUM,LEFT);g.text(UiText.t("지금"),right,440,14,g.t.sub,MEDIUM,RIGHT);
        String range=t.empty()||flag(signal)||signal==8?null:UiText.t("최저")+" "+GlassData.format(signal,t.min)+" · "+UiText.t("최고")+" "+GlassData.format(signal,t.max);
        if(f.wide){
            // The longer time line has room for steps, so the range moves up beside the value.
            String[] steps=minute?MINUTE_STEPS:FIVE_MINUTE_STEPS;
            for(int i=0;i<steps.length;i++)g.text(UiText.t(steps[i]),112+(right-112)*(i+1)/(steps.length+1),440,14,g.t.sub,MEDIUM,CENTER);
            if(range!=null)g.fit(range,504+more,98,16,g.t.sub,MEDIUM,RIGHT,360);
        }else if(range!=null)g.fit(range,283,440,14,g.t.sub,MEDIUM,CENTER,220);
        g.c.save();g.c.translate(more,0);
        g.card(CARD_X,TOP,CARD_W,466);
        for(int i=0;i<layout.count();i++){
            int one=layout.signal(i);float top=14+i*75.6f;
            if(i==selected||i==pressed)g.round(539,top,244,74,17,g.fill(g.t.ink,i==selected?.12f:.06f));
            else if(i>0&&i-1!=selected)g.line(551,top,220);
            g.fit(UiText.t(Telemetry.LABELS[one]),553,top+30,15.5f,g.t.sub,MEDIUM,LEFT,120);
            g.unit(shownValue(one),Telemetry.UNITS[one],553,top+57,24,14,4,LEFT);
            GlassData.Track small=d.track(one,window);if(small.empty())continue;
            float span=Math.max(small.max-small.min,least(one)),mid=(small.max+small.min)/2;
            plot(small,690,770,top+22,top+52,mid-span/2,mid+span/2);g.curve(x,y,GlassData.POINTS,Float.NaN,g.stroke(hue(one),1,3));
        }
        g.c.restore();
    }
    private static final String[] MINUTE_STEPS={"45초","30초","15초"},FIVE_MINUTE_STEPS={"4분","3분","2분","1분"};
    private float scaleLow,scaleStep;
    /** Smallest span worth drawing: a steady value must look steady. */
    private static float least(int signal){return signal==0?300:signal==11||signal==12||signal==Telemetry.BOOST?.3f:signal==Telemetry.BAT_VOLTAGE?1.5f:signal==13?30:flag(signal)?1:6;}
    private void scale(GlassData.Track t,int signal){
        String unit=Telemetry.UNITS[signal];
        float low=t.empty()?JsGaugeRenderer.min(signal,unit):t.min,high=t.empty()?JsGaugeRenderer.max(signal,unit):t.max;
        // Without values the full range of a temperature says nothing: show the everyday part.
        if(t.empty()&&unit.contains("°C")){low=0;high=120;}
        float span=Math.max(high-low,least(signal)),mid=(high+low)/2;low=Math.min(low,mid-span/2);high=Math.max(high,mid+span/2);
        double unitStep=Math.pow(10,Math.floor(Math.log10(span/3)));
        double[] steps={1,2,2.5,5,10,20,25,50};
        for(double k:steps){scaleStep=(float)(unitStep*k);scaleLow=(float)(Math.floor(low/scaleStep+1e-4)*scaleStep);if(scaleLow+3*scaleStep>=high-1e-4*span)break;}
    }
    private String tick(float v){
        String s=scaleStep>=1&&scaleStep==Math.rint(scaleStep)?GlassData.whole(v):String.format(java.util.Locale.US,Math.abs(scaleStep*10-Math.rint(scaleStep*10))<1e-3?"%.1f":"%.2f",v==0?0:v).replace('-','\u2212');
        return s;
    }

    // ---- media
    private String title(){return track==null||track.title.length()==0?UiText.t("재생 중인 음악 없음"):track.title;}
    private String artist(){return track==null?"":track.artist;}
    private boolean playing(){return track!=null&&track.playState==1;}
    private void cover(float left,float top,float size,float radius){
        if(artwork!=null&&artwork.getWidth()>0&&artwork.getHeight()>0){g.cover(artwork,left,top,size,radius);return;}
        g.round(left,top,size,size,radius,g.fill(0x2b2f3a,1));
        g.c.save();g.c.translate(left+size/2,top+size/2);g.c.scale(size/62,size/62);icons.note(0x9297a3);g.c.restore();
    }
    void mediaCard(boolean pressed){
        g.card(CARD_X,ROW[2],CARD_W,CARD_H+f.mediaExtra);
        if(pressed)g.round(535,315,252,controls?74:131+f.mediaExtra,21,g.fill(g.t.ink,.14f));
        cover(545,325,60,13);
        String artist=artist();
        g.marquee(title(),618,artist.length()==0?361:351,164,18,g.t.ink,1,SEMIBOLD,uiNow,0,false);
        if(artist.length()>0)g.marquee(artist,618,373,164,15,g.t.sub,1,MEDIUM,uiNow,1800,false);
        if(controls)icons.transport(CARD_CONTROL_X,CARD_CONTROL_Y+f.mediaExtra,.95f,CARD_CONTROL_GAP,g.t.ink,playing(),pressedControl);
    }
    private Bitmap tintSource,tint;
    private static final int TW=40,TH=24;
    /** The cover blown up to a soft colour field, small enough to be made once per track. */
    private Bitmap tint(){
        if(artwork==tintSource&&tint!=null)return tint;
        tintSource=artwork;
        int[] out=new int[TW*TH];
        if(artwork!=null&&artwork.getWidth()>0&&artwork.getHeight()>0){
            int w=artwork.getWidth(),h=artwork.getHeight();int[] row=new int[w];
            for(int j=0;j<TH;j++){
                artwork.getPixels(row,0,w,0,Math.min(h-1,(2*j+1)*h/(2*TH)),w,1);
                for(int i=0;i<TW;i++)out[j*TW+i]=row[Math.min(w-1,(2*i+1)*w/(2*TW))];
            }
        }else for(int j=0;j<TH;j++)for(int i=0;i<TW;i++)out[j*TW+i]=j*2<TH?0xff3a4668:0xff232a44;
        for(int pass=0;pass<4;pass++){blur(out,TW,TH,true);blur(out,TW,TH,false);}
        for(int i=0;i<out.length;i++){
            int c=out[i],r=c>>16&255,gr=c>>8&255,b=c&255;float grey=.3f*r+.59f*gr+.11f*b,k=.62f;
            // White text sits on it: hold the brightest covers down as well.
            if(grey*k>105)k=105/grey;
            out[i]=0xff000000|part(r,grey,k)<<16|part(gr,grey,k)<<8|part(b,grey,k);
        }
        tint=Bitmap.createBitmap(TW,TH,Bitmap.Config.ARGB_8888);tint.setPixels(out,0,TW,0,0,TW,TH);
        return tint;
    }
    private static int part(int v,float grey,float k){return Math.max(0,Math.min(255,Math.round((grey+(v-grey)*1.25f)*k)));}
    private static void blur(int[] v,int w,int h,boolean across){
        int n=across?w:h,lines=across?h:w,step=across?1:w,next=across?w:1,reach=3;int[] copy=new int[n];
        for(int line=0;line<lines;line++){
            for(int i=0;i<n;i++)copy[i]=v[line*next+i*step];
            for(int i=0;i<n;i++){
                int r=0,gr=0,b=0;
                for(int k=-reach;k<=reach;k++){int c=copy[Math.max(0,Math.min(n-1,i+k))];r+=c>>16&255;gr+=c>>8&255;b+=c&255;}
                int m=2*reach+1;v[line*next+i*step]=0xff000000|r/m<<16|gr/m<<8|b/m;
            }
        }
    }
    void musicBackdrop(){
        Canvas c=g.c;c.save();c.scale(f.width/TW,480f/TH);g.bitmap(tint(),0,0,1);c.restore();
    }
    void music(){
        if(f.wide){wideMusic();return;}
        cover(507,74,262,20);
        final float cx=MUSIC_CONTROL_X;boolean progress=track!=null&&track.hasProgress();
        String source=track==null?"":track.source,artist=artist();
        if(source.length()>0){float w=Math.max(92,g.width(source,15,SEMIBOLD)+34);g.round(cx-w/2,92,w,30,15,g.fill(WHITE,.16f));g.text(source,cx,112.5f,15,WHITE,SEMIBOLD,CENTER);}
        g.marquee(title(),112,174,360,35,WHITE,1,BOLD,uiNow,0,true);
        if(artist.length()>0)g.marquee(artist,112,208,360,21,WHITE,.78f,MEDIUM,uiNow,1800,true);
        if(controls)icons.transport(cx,MUSIC_CONTROL_Y,1.6f,MUSIC_CONTROL_GAP,WHITE,playing(),pressedControl);
        if(progress)progress(112,392,657);
    }
    private void progress(float left,float top,float width){
        g.round(left,top,width,8,4,g.fill(WHITE,.25f));
        float w=width*track.progress();if(w>=1)g.round(left,top,Math.max(8,w),8,4,g.fill(WHITE,1));
        long at=Math.min(track.positionMs,track.durationMs);
        g.text(MediaState.time(at),left,top+35,17,WHITE,.85f,MEDIUM,LEFT);
        g.text("\u2212"+MediaState.time(track.durationMs-at),left+width,top+35,17,WHITE,.85f,MEDIUM,RIGHT);
    }
    /** The cover on the left, everything else in one column beside it. */
    private void wideMusic(){
        final float left=576,width=640;String source=track==null?"":track.source,artist=artist();
        cover(148,58,364,26);
        if(source.length()>0){float w=Math.max(92,g.width(source,15,SEMIBOLD)+34);g.round(left,66,w,30,15,g.fill(WHITE,.16f));g.text(source,left+w/2,86.5f,15,WHITE,SEMIBOLD,CENTER);}
        g.marquee(title(),left,162,width,48,WHITE,1,BOLD,uiNow,0,false);
        if(artist.length()>0)g.marquee(artist,left,202,width,25,WHITE,.72f,MEDIUM,uiNow,1800,false);
        if(track!=null&&track.hasProgress())progress(left,258,width);
        if(controls)icons.transport(WIDE_MUSIC_CONTROL_X,WIDE_MUSIC_CONTROL_Y,1.9f,WIDE_MUSIC_CONTROL_GAP,WHITE,playing(),pressedControl);
    }

    // ---- home
    static String name(int app){
        switch(app){
        case GlassIcons.DASH:return UiText.t("대시보드");case GlassIcons.F1:return "F1";case GlassIcons.MUSIC:return UiText.t("음악");
        case GlassIcons.GAUGE:return UiText.t("게이지");case GlassIcons.GRAPH:return UiText.t("그래프");case GlassIcons.SETTINGS:return UiText.t("설정");
        case GlassIcons.PHONE:return UiText.t("휴대폰 연결");case GlassIcons.CAR:return UiText.t("순정 화면");case GlassIcons.APPS:return UiText.t("설치된 앱");
        case GlassIcons.BLUETOOTH:return UiText.t("블루투스");case GlassIcons.WIFI:return UiText.t("엔지니어 Wi-Fi");case GlassIcons.USB:return UiText.t("USB 디버깅");
        case GlassIcons.DIAGNOSTICS:return UiText.t("진단");default:return UiText.t("재시작");}
    }
    void home(int page,int pressed){
        int[] apps=f.apps(page);
        for(int i=0;i<apps.length;i++){
            float ax=f.appX(i),ay=f.appY(i);int app=apps[i];
            if(resources!=null&&app!=GlassIcons.PHONE)g.bitmap(resources.art("shadow"),ax-75,ay-75,1);
            // Opening the phone screen is not known on the vehicle yet, so it must not look ready.
            float keep=g.alpha;if(app==GlassIcons.PHONE)g.alpha*=.45f;
            icons.app(app,ax,ay,1.96f,app==pressed?1:0);
            g.fit(name(app),ax,ay+78,18,g.t.ink,SEMIBOLD,CENTER,f.wide?156:164);g.alpha=keep;
        }
    }

    // ---- F1
    private static final int[] LED={0x2fe066,0xff3b30,0x4d8dff};
    private static final int PALE=0xaeb6c8;
    private final Shader pedalArea=vertical(384,458,0x662fe066,0x002fe066),brakeArea=vertical(384,458,0x66ff453a,0x00ff453a);
    /** Broadcast style: shift lights around the gear, pedals on the lower ring, ten seconds of pedal trace. */
    void f1(long entered){
        final float cx=f.centre,cy=186;Canvas c=g.c;
        float lit=d.cue.leds,sweep=sweep(entered);
        if(sweep>=0)lit=Math.max(lit,15*sweep);
        boolean dark=sweep<0&&d.cue.shift&&uiNow%140<70;
        for(int i=0;i<15;i++){
            boolean on=i<lit&&!dark;
            g.arc(cx,cy,160,172+i*196/15f+4.2f,196/15f-8.4f,g.stroke(on?LED[i/5]:WHITE,on?1:.13f,15));
        }
        g.arc(cx,cy,160,103,59,g.stroke(WHITE,.13f,15));g.arc(cx,cy,160,18,59,g.stroke(WHITE,.13f,15));
        float pedal=glide(S_PEDAL,level(Telemetry.ACCEL_PEDAL,100)),brake=glide(S_BRAKE,level(10,100));
        if(pedal>.004f)g.arc(cx,cy,160,103,59*pedal,g.stroke(LED[0],1,15));
        if(brake>.004f)g.arc(cx,cy,160,77,-59*brake,g.stroke(RED,1,15));
        String gear=d.number(8);
        if(gear.length()==2&&Character.isDigit(gear.charAt(1)))gear=gear.substring(1);else if(gear.charAt(0)=='\u2014')gear="--";
        g.text(gear,cx,cy+64,gear.length()>1?120:212,WHITE,BOLD,CENTER);
        g.unit(d.number(7),Telemetry.UNITS[7],cx,cy+112,27,15,5,CENTER,WHITE,PALE);
        side(0,UiText.t("부스트"),d.number(Telemetry.BOOST),"bar",false);side(1,UiText.t("토크"),d.number(Telemetry.TORQUE),"N·m",false);side(2,UiText.t("횡가속"),size(11),"G",false);
        side(0,UiText.t("냉각수"),d.degrees(2),"",true);side(1,UiText.t("흡기"),d.degrees(Telemetry.INTAKE),"",true);
        if(d.dctReceived())side(2,d.dctLabel(),GlassData.degrees(d.dctHottest()),"",true);else side(2,UiText.t("외기"),d.degrees(Telemetry.AMBIENT),"",true);
        if(f.wide)beside();
        g.pane(88,368,705+f.column,105,24,WHITE,.07f,.32f);
        trace(0,Telemetry.ACCEL_PEDAL,UiText.t("액셀"),LED[0],pedalArea);trace(1,10,UiText.t("브레이크"),RED,brakeArea);
    }
    /** Friction circle and tyre pressures on both sides of the wide gear display. */
    private void beside(){
        Canvas c=g.c;
        c.save();c.translate(363,186);c.scale(.76f,.76f);c.translate(-304,-212);friction(16);c.restore();
        g.text(UiText.t("G포스"),363,332,15,PALE,MEDIUM,CENTER);
        if(resources!=null){c.save();c.translate(997,186);c.scale(.74f,.74f);c.translate(-304,-196);g.bitmap(resources.art("car"),184,-4,1);c.restore();}
        for(int i=0;i<4;i++)g.text(d.number(TYRES[i]),i%2==0?929:1065,i<2?124:268,30,WHITE,SEMIBOLD,i%2==0?RIGHT:LEFT);
        g.text(UiText.t("공기압")+" "+Telemetry.UNITS[Telemetry.TPMS_FL],997,350,15,PALE,MEDIUM,CENTER);
    }
    private float sweep(long entered){
        float at=uiNow-entered-300;
        if(still||at<0||at>1350)return -1;
        return ease(at<650?at/650:1-(at-650)/700);
    }
    static float ease(float v){return v<.5f?2*v*v:1-2*(1-v)*(1-v);}
    private void side(int row,String label,String value,String unit,boolean right){
        float top=84+row*100,at=right?777+f.column:104;int align=right?RIGHT:LEFT;
        g.fit(label,at,top-34,15,PALE,MEDIUM,align,130);g.unit(value,unit,at,top+2,38,16,5,align,WHITE,PALE);
    }
    private void trace(int row,int signal,String label,int rgb,Shader area){
        float line=404+row*36;
        g.c.drawCircle(110,line,5,g.fill(rgb,1));g.fit(label,122,line+5.5f,15,PALE,MEDIUM,LEFT,58);
        g.text(d.number(signal),214,line+5.5f,18,WHITE,SEMIBOLD,RIGHT);
        plot(d.track(signal,GlassData.TEN_SECONDS),230,777+f.column,384,456,0,100);
        g.curve(x,y,GlassData.POINTS,458,g.shade(area,1));g.curve(x,y,GlassData.POINTS,Float.NaN,g.stroke(rgb,1,3));
    }
}
