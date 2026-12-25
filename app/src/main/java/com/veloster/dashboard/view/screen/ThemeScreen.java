package com.veloster.dashboard.view.screen;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.screen.ScreenLayout;
import com.veloster.dashboard.engine.canvas.screen.ScreenSource;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.dashboard.vehicle.ShiftGuide;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.glass.GlassData;
import com.veloster.i18n.UiText;
import java.util.HashMap;
import java.util.Map;

/** Gives the screen a theme file describes its received values. It knows no theme, no place and no colour. */
public final class ThemeScreen implements ScreenSource {
    /** One received signal under the name theme files use. */
    private static final class Signal {
        final int id;
        private float value=Float.NaN;
        private String text;
        Signal(int id){this.id=id;}
        /** A value worked out from received ones. The text is kept while the value is the same. */
        String show(float next,int decimals){
            if(Float.isNaN(next)){value=next;text=null;}
            else if(next!=value||text==null){value=next;text=decimals==0?GlassData.whole(next):decimals==1?GlassData.tenth(next):String.format(java.util.Locale.US,"%.2f",next);}
            return text;
        }
    }
    private final Map<String,Signal> signals=new HashMap<String,Signal>();
    private void name(String name,int id){signals.put(name,new Signal(id));}
    public ThemeScreen(){
        name("coolant",2);name("intake",Telemetry.INTAKE);name("ambient",14);name("boost",17);name("battery",26);name("economy",34);name("range",35);
        name("tire.fl",18);name("tire.fr",19);name("tire.rl",20);name("tire.rr",21);name("steering",13);
        name("rpm",0);name("speed",7);name("torque",Telemetry.TORQUE);
        name("gear",8);name("brake",10);name("g.across",11);name("g.along",12);name("soc",25);name("pedal",Telemetry.ACCEL_PEDAL);
        for(String key:new String[]{"dct","g","g.max","tire.low","tire.high","tire.gap"})name(key,-1);
    }

    private final GlassData data=new GlassData();
    private ThemeSpec theme;
    private ThemeResources resources;
    private ScreenLayout layout;
    private MediaState.Snapshot media;
    private Bitmap artwork;
    private boolean controls;
    private String clock,date="",dateLanguage;
    private long day=Long.MIN_VALUE;
    private Telemetry vehicle;
    private boolean motion=true;
    private long now;

    /** Whether the theme file draws this page (overview, media, gauges, f1 or graphs) on a display of this shape. */
    public static boolean supports(ThemeSpec theme,DashboardPage.Regions display,String page){
        if(page==null||theme==null||theme.screen()==null||display.displayHeight<=0||!((Map<?,?>)theme.screen().get("pages")).containsKey(page))return false;
        java.util.List<?> size=(java.util.List<?>)theme.screen().get("size");
        return Math.abs(display.displayWidth*((Number)size.get(1)).floatValue()/display.displayHeight-((Number)size.get(0)).floatValue())<1;
    }
    public void setTheme(ThemeSpec value,ThemeResources assets){theme=value;resources=assets;layout=null;}
    /** Read on first use: a broken file then ends on the emergency screen with its reason, like any other drawing error. */
    private ScreenLayout layout(){
        if(layout==null){layout=ScreenLayout.parse(theme.screen());layout.setMotion(motion);}
        return layout;
    }

    public void setMotion(boolean value){motion=value;if(layout!=null)layout.setMotion(value);}
    public boolean moving(long time){return layout!=null&&layout.moving(time);}

    public void draw(Canvas c,String page,int displayHeight,CanvasWidgetEngine engine,Telemetry model,Telemetry.Sample[] samples,long time,
                     MediaState.Snapshot track,Bitmap art,boolean mediaControls,String clockText,int shiftTarget){
        data.read(model,samples,time,shiftTarget);
        vehicle=model;media=track;artwork=art;controls=mediaControls;clock=clockText;now=time;
        float scale=displayHeight/(float)layout().height;
        c.save();c.scale(scale,scale);
        layout.draw(c,engine,this,page);
        c.restore();
    }
    /** Action of a completed tap in display pixels, or null. */
    /** The pages the user keeps in the menu; "page.f1" and the like ask for them. */
    public void setPageMenu(DashboardPage.Menu value){pageMenu=value;}
    private DashboardPage.Menu pageMenu=new DashboardPage.Menu();
    public String touch(int action,float x,float y,int displayHeight){
        if(clock==null)return null;
        float scale=layout().height/(float)displayHeight;
        return layout.touch(action,x*scale,y*scale,this);
    }

    /** "name.min" and "name.max": the ends of a received signal over the last five minutes. */
    private static final class End {
        final Signal of;final boolean highest;
        private float value=Float.NaN;
        private String text;
        End(Signal of,boolean highest){this.of=of;this.highest=highest;}
    }
    private final Map<String,End> ends=new HashMap<String,End>();
    private End end(String key){
        End e=ends.get(key);
        if(e!=null)return e;
        boolean highest=key.endsWith(".max");
        if(!highest&&!key.endsWith(".min"))return null;
        Signal s=signals.get(key.substring(0,key.length()-4));
        if(s==null||s.id<0)return null;
        ends.put(key,e=new End(s,highest));
        return e;
    }
    private String endText(End e){
        GlassData.Track t=data.track(e.of.id,GlassData.FIVE_MINUTES);
        float next=e.highest?t.max:t.min;
        if(Float.isNaN(next)){e.value=next;return null;}
        if(next!=e.value){e.value=next;e.text=GlassData.format(e.of.id,next);}
        return e.text;
    }
    private Signal signal(String key){
        Signal s=signals.get(key);
        if(s==null)throw new IllegalArgumentException("unknown value: "+key);
        return s;
    }
    public String text(String key){
        if("clock".equals(key))return clock;
        if("media.title".equals(key))return media==null||media.title==null?"":media.title;
        if("media.artist".equals(key))return media==null||media.artist==null?"":media.artist;
        if("media.toggle".equals(key))return media!=null&&media.playState==1?"pause":"play";
        if("media.elapsed".equals(key))return media==null||!media.hasProgress()?"":MediaState.time(Math.min(media.positionMs,media.durationMs));
        if("media.total".equals(key))return media==null||!media.hasProgress()?"":MediaState.time(media.durationMs);
        if("date".equals(key))return date();
        if("mode".equals(key)){Telemetry.JsDriveMode mode=vehicle.jsDriveMode(now);return mode==Telemetry.JsDriveMode.UNKNOWN?null:mode.name();}
        if("dct.name".equals(key))return data.dctLabel();
        if("tire.where".equals(key))return tireWhere();
        End end=signals.containsKey(key)?null:end(key);
        if(end!=null)return endText(end);
        Signal s=signal(key);
        if(s.id<0)return s.show(number(key),key.equals("g")||key.equals("g.max")?2:0);
        if(!data.has(s.id))return null;
        float value=data.value(s.id,0);
        if(value!=s.value){s.value=value;s.text=data.number(s.id);}
        return s.text;
    }
    public String label(String text){return UiText.t(text);}
    public float number(String key){
        if("media.progress".equals(key))return media==null||!media.hasProgress()?Float.NaN:media.progress();
        if("dct".equals(key))return data.dctHottest();
        if("g".equals(key))return(float)Math.hypot(data.value(11,Float.NaN),data.value(12,Float.NaN));
        if("g.max".equals(key))return data.maxG();
        if("tire.low".equals(key))return tire(false);
        if("tire.high".equals(key))return tire(true);
        if("tire.gap".equals(key))return tire(true)-tire(false);
        return data.value(signal(key).id,Float.NaN);
    }
    /** The lowest or highest pressure as it is shown; NaN unless all four were received. */
    private float tire(boolean highest){
        float result=Float.NaN;
        for(int id=Telemetry.TPMS_FL;id<=Telemetry.TPMS_RR;id++){
            float one=data.value(id,Float.NaN);
            if(Float.isNaN(one))return one;
            one=Math.round(one);
            if(Float.isNaN(result)||highest==one>result)result=one;
        }
        return result;
    }
    private static final String[] WHEELS={"앞 왼쪽","앞 오른쪽","뒤 왼쪽","뒤 오른쪽"};
    private String tireWhere(){
        float low=tire(false);
        if(Float.isNaN(low))return null;
        String where=null;
        for(int i=0;i<4;i++)if(Math.round(data.value(Telemetry.TPMS_FL+i,0))==low){if(where!=null)return UiText.t("여러 바퀴");where=WHEELS[i];}
        return UiText.t(where);
    }
    private String date(){
        String fixed=System.getProperty("dashboard.preview.date");
        if(fixed!=null)return fixed;
        java.util.Calendar today=java.util.Calendar.getInstance();
        long next=today.get(java.util.Calendar.YEAR)*1000L+today.get(java.util.Calendar.DAY_OF_YEAR);
        if(next!=day||!UiText.language().equals(dateLanguage)){
            day=next;dateLanguage=UiText.language();boolean korean="ko".equals(dateLanguage);
            date=new java.text.SimpleDateFormat(korean?"M월 d일 EEEE":"EEEE, MMM d",korean?java.util.Locale.KOREAN:java.util.Locale.US).format(today.getTime());
        }
        return date;
    }
    public boolean flag(String key){
        if("shift".equals(key))return data.shift();
        if("page.overview".equals(key))return pageMenu.visible(DashboardPage.OVERVIEW);
        if("page.f1".equals(key))return pageMenu.visible(DashboardPage.F1);
        if("page.gauges".equals(key))return pageMenu.visible(DashboardPage.GAUGES);
        if("page.graphs".equals(key))return pageMenu.visible(DashboardPage.GRAPHS);
        if("media.present".equals(key))return media!=null&&media.source!=null&&media.source.length()>0;
        if("media.controls".equals(key))return controls;
        if("media.bluetooth".equals(key))return media!=null&&"Bluetooth".equals(media.source);
        throw new IllegalArgumentException("unknown condition: "+key);
    }
    /** The last five minutes. */
    public float[] track(String key){return data.track(signal(key).id,GlassData.FIVE_MINUTES).value;}
    public long trackRevision(String key){return data.track(signal(key).id,GlassData.FIVE_MINUTES).revision();}
    public float[] recent(String key){return data.track(signal(key).id,GlassData.TEN_SECONDS).value;}
    private Bitmap sampled;
    private int tint;
    private final int[] pixel=new int[1];
    /** The average of an 8 by 8 grid, where strong colours count more than grey; worked out once for a picture. */
    public int tint(String key){
        Bitmap picture=image(key);
        if(picture==sampled)return tint;
        sampled=picture;tint=0;
        if(picture==null)return 0;
        float r=0,g=0,b=0,all=0;
        for(int i=0;i<64;i++){
            picture.getPixels(pixel,0,1,(i%8*2+1)*picture.getWidth()/16,(i/8*2+1)*picture.getHeight()/16,1,1);
            int red=pixel[0]>>16&255,green=pixel[0]>>8&255,blue=pixel[0]&255;
            float k=8+Math.max(red,Math.max(green,blue))-Math.min(red,Math.min(green,blue));
            r+=red*k;g+=green*k;b+=blue*k;all+=k;
        }
        return tint=0xff000000|(int)(r/all)<<16|(int)(g/all)<<8|(int)(b/all);
    }
    public Bitmap image(String key){return "media.art".equals(key)?artwork:resources==null?null:resources.art(key);}
    public Typeface face(int weight){
        Typeface face=resources==null?null:resources.face("pretendard",weight);
        return face!=null?face:weight>=600?Typeface.DEFAULT_BOLD:Typeface.DEFAULT;
    }
    public long now(){return now;}
}
