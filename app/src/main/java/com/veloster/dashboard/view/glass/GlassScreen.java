package com.veloster.dashboard.view.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.dashboard.vehicle.ShiftGuide;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.gauge.GaugeLayout;
import com.veloster.dashboard.view.graph.GraphLayout;

/**
 * The Glass Dock design: dock, home screen, three dashboard slides, F1, music, gauges and graphs. It replaces the shared shell of the
 * two Glass Dock themes on the 800 by 480 JS display and on wide 1280 by 480 (1920 by 720) displays; everything else keeps the shared shell.
 */
public final class GlassScreen {
    public static final int DASH=0,F1=1,MUSIC=2,GAUGES=3,GRAPHS=4,HOME=5,SETTINGS=6,DIAGNOSTICS=7;
    /** Touch results. Values from APP on name an app of the home screen. */
    public static final int PASS=-1,HANDLED=0,GO_HOME=1,MEDIA_PREVIOUS=2,MEDIA_PLAY=3,MEDIA_NEXT=4,ONE_MINUTE=5,FIVE_MINUTES=6,APP=10;
    public static final int APP_DASH=APP+GlassIcons.DASH,APP_F1=APP+GlassIcons.F1,APP_MUSIC=APP+GlassIcons.MUSIC,APP_GAUGES=APP+GlassIcons.GAUGE,
            APP_GRAPHS=APP+GlassIcons.GRAPH,APP_SETTINGS=APP+GlassIcons.SETTINGS,APP_PHONE=APP+GlassIcons.PHONE,APP_CAR=APP+GlassIcons.CAR,APP_LIST=APP+GlassIcons.APPS,
            APP_BLUETOOTH=APP+GlassIcons.BLUETOOTH,APP_WIFI=APP+GlassIcons.WIFI,APP_USB=APP+GlassIcons.USB,APP_DIAGNOSTICS=APP+GlassIcons.DIAGNOSTICS,APP_RESTART=APP+GlassIcons.RESTART;
    /** A gauge or graph card; reported only through heldSlot. */
    private static final int SLOT=100;
    private static final int[] DOCK={GlassIcons.DASH,GlassIcons.F1,GlassIcons.MUSIC,GlassIcons.GAUGE,GlassIcons.GRAPH};
    private static final int[] DOCK_PAGE={DashboardPage.OVERVIEW,DashboardPage.F1,-1,DashboardPage.GAUGES,DashboardPage.GRAPHS};

    private final GlassInk ink=new GlassInk();
    private final GlassIcons icons=new GlassIcons(ink);
    private final GlassData data=new GlassData();
    private final GlassPages pages=new GlassPages(ink,icons,data);
    private final GlassSettings settings=new GlassSettings(ink,icons);
    public GlassSettings settings(){return settings;}
    private GlassInk.Tone tone=GlassInk.DARK;
    private boolean reduceMotion;
    private DashboardPage.Menu menu=new DashboardPage.Menu();

    public static boolean supports(ThemeSpec theme,DashboardPage.Regions regions){
        return GlassFrame.of(theme,regions.displayWidth,regions.displayHeight)!=null;
    }
    public void setTheme(ThemeSpec theme,ThemeResources resources){
        tone=((theme.textPrimary>>8)&255)>127?GlassInk.DARK:GlassInk.LIGHT;
        pages.resources=resources;ink.fonts(resources);
        int level=theme.liquidGlassTransparencyLevel();
        ink.solid=level==1?1:level==4?.16f:level==3?-.10f:level==2?-.20f:0;
    }
    private GlassFrame f=GlassFrame.NARROW;
    public void setFrame(GlassFrame value){
        if(value==f)return;
        // The slides differ: start at the first ones.
        f=pages.f=value;at[0]=at[1]=at[2]=0;from[0]=from[1]=from[2]=0;cancelTouch();
    }
    public void setReduceMotion(boolean value){reduceMotion=value;}

    // ---- which page is on screen
    /** HOME and MUSIC lie over the page the app remembers; -1 shows that page. */
    private int overlay=-1,beneath=-1;
    public boolean home(){return overlay==HOME;}
    public boolean overlaid(){return overlay>=0;}
    public void show(int page){overlay=page;}
    public void clear(){overlay=beneath=-1;}
    /** The home button opens the home screen and, pressed there, returns to the page that was open. */
    public void toggleHome(boolean fromSettings){
        if(overlay==HOME){overlay=beneath;beneath=-1;}
        else{beneath=fromSettings?-1:overlay;overlay=HOME;at[HOME_SLIDES]=0;settle(HOME,0);}
    }

    private int current=-1,previous=-1;
    private long changedAt,uiNow;
    private float originX=440,originY=240;
    private boolean fromIcon,toIcon;
    private int pendingApp=-1;
    private void sync(int page){
        if(page==current)return;
        if(current<0){current=page;changedAt=uiNow-5000;return;}
        previous=current;current=page;changedAt=uiNow;
        fromIcon=pendingApp>=0;toIcon=!fromIcon&&page==HOME&&previous!=HOME;originX=f.centre;originY=240;
        int app=fromIcon?pendingApp:toIcon?appOf(previous):-1;
        int[] apps=f.apps(0);
        for(int i=0;i<apps.length&&app>=0;i++)if(apps[i]==app){originX=f.appX(i);originY=f.appY(i);}
        pendingApp=-1;
    }
    private static int appOf(int page){return page==SETTINGS||page==DIAGNOSTICS?GlassIcons.SETTINGS:page<=GRAPHS?page:-1;}

    private GaugeLayout gauges;
    private GraphLayout graphs;
    /** A layout is only given while its page is open; the last one stays for the way out. */
    public void layouts(GaugeLayout gauge,GraphLayout graph){if(gauge!=null)gauges=gauge;if(graph!=null)graphs=graph;}

    // ---- slides
    private static final int DASH_SLIDES=0,HOME_SLIDES=1,GAUGE_SLIDES=2;
    private final int[] at=new int[3];
    private final float[] from=new float[3];
    private final long[] settledAt={Long.MIN_VALUE/2,Long.MIN_VALUE/2,Long.MIN_VALUE/2};
    private float drag;
    private static final long SETTLE=380;
    private static int row(int page){return page==HOME?HOME_SLIDES:page==GAUGES?GAUGE_SLIDES:DASH_SLIDES;}
    private static boolean slidable(int page){return page==DASH||page==HOME||page==GAUGES;}
    private int slides(int page){return f.slides(page);}
    private void settle(int page,float start){from[row(page)]=start;settledAt[row(page)]=uiNow;}
    private float position(int page){
        int k=row(page),end=slides(page)-1;
        if(drag!=0&&page==current){float o=at[k]-drag/520;return o<0?o*.3f:o>end?end+(o-end)*.3f:o;}
        float t=reduceMotion?1:Math.max(0,Math.min(1,(uiNow-settledAt[k])/(float)SETTLE));
        return from[k]+(at[k]-from[k])*out(t);
    }
    private static float out(float t){float v=1-t;return 1-v*v*v;}
    private static float clamp(float v){return Math.max(0,Math.min(1,v));}

    /** Milliseconds until the next useful frame: smooth while something moves, calmer on pages with live traces. */
    public long frameDelay(long now){
        if(!reduceMotion&&(now-changedAt<1700&&now>=changedAt||now-settledAt[DASH_SLIDES]<SETTLE||now-settledAt[HOME_SLIDES]<SETTLE||now-settledAt[GAUGE_SLIDES]<SETTLE||pages.moving())||drag!=0)return 16;
        return current==F1||current==DASH&&at[DASH_SLIDES]==f.forces()||current==MUSIC?33:100;
    }

    // ---- drawing
    /** Pages that keep their shared renderer inside the new frame. */
    public interface Content{void draw(Canvas c,int page);}
    public interface Backdrop{void draw(Canvas c);}

    public void draw(Canvas c,int page,Telemetry model,Telemetry.Sample[] samples,long now,long uiTime,int shiftTarget,MediaState.Snapshot track,Bitmap artwork,
                     boolean controls,DashboardPage.Menu visible,String clock,Backdrop backdrop,Content content){
        uiNow=uiTime;menu=visible;sync(overlay>=0?overlay:page);
        if(!slidable(current))drag=0;
        ink.c=c;ink.t=tone;ink.alpha=1;
        data.read(model,samples,now,ShiftGuide.clamp(shiftTarget,model.pdLayoutProfile()));
        pages.track=track;pages.artwork=artwork;pages.controls=controls;pages.uiNow=uiNow;pages.still=reduceMotion;pages.beginFrame();
        pages.pressedControl=pressed==MEDIA_PREVIOUS?-1:pressed==MEDIA_PLAY?0:pressed==MEDIA_NEXT?1:GlassPages.NO_CONTROL;
        float t=reduceMotion?1e6f:Math.max(0,uiNow-changedAt);

        // The wallpaper itself darkens and drifts closer on the way into F1, and back out again.
        float race=mix(F1,GlassPages.ease(clamp(t/850))),music=mix(MUSIC,clamp(t/450));
        if(race<1&&music<1){
            float zoom=1+.12f*mix(F1,GlassPages.ease(clamp(t/900)));
            c.save();if(zoom>1){c.translate(f.width/2,240);c.scale(zoom,zoom);c.translate(-f.width/2,-240);}
            backdrop.draw(c);c.restore();
        }
        if(race>0){c.drawRect(0,0,f.width,480,ink.fill(0x050507,race));glow(mix(F1,current==F1?clamp((t-600)/1000):clamp(t/500)));}
        if(music>0){ink.alpha=music;pages.musicBackdrop();ink.alpha=1;}

        if(t<220&&previous>=0){
            float k=out(clamp(t/400));
            page(c,previous,1-t/220,toIcon?1-.86f*k:previous==HOME?1+.14f*k:1-.035f*k,content,backdrop,clock);
        }
        float wait=current==F1&&!reduceMotion?200:100,shownAt=clamp((t-wait)/320),grow=out(clamp((t-wait*.6f)/480));
        float start=fromIcon?.14f:current==HOME?1.14f:.965f;
        if(shownAt>0)page(c,current,shownAt,start+(1-start)*grow,content,backdrop,clock);
        dock(clock,Math.max(race,music),1);
        ink.alpha=1;
    }
    /** Share of one page during a change: rises when it opens, falls when it closes. */
    private float mix(int page,float t){return current==page?t:previous==page?1-t:0;}
    private final android.graphics.Shader red=new android.graphics.RadialGradient(0,0,1,new int[]{0xb8961812,0x664a0b09,0x00050507},new float[]{0,.55f,1},android.graphics.Shader.TileMode.CLAMP);
    private void glow(float opacity){
        if(opacity<=0)return;
        Canvas c=ink.c;c.save();c.translate(f.centre,150);c.scale(390,260);c.drawRect(-1,-1,1,1,ink.shade(red,opacity));c.restore();
    }
    private void page(Canvas c,int page,float alpha,float scale,Content content,Backdrop backdrop,String clock){
        boolean own=page<=SETTINGS;
        // The shared renderers cannot fade, so they only appear once the page before them is gone.
        if(!own&&(page!=current||alpha<.3f))return;
        ink.alpha=alpha;ink.t=page==F1||page==MUSIC?GlassInk.DARK:tone;
        c.save();
        if(Math.abs(scale-1)>.0005f){c.translate(originX,originY);c.scale(scale,scale);c.translate(-originX,-originY);}
        if(slidable(page)&&(page!=GAUGES||gauges!=null)){
            float at=position(page);boolean media=pressed==APP_MUSIC&&downX>=88;
            if(page==DASH&&f.wide)wideDashboard(alpha,at,media);
            else for(int i=0;i<slides(page);i++){
                float o=i-at;if(Math.abs(o)>=1)continue;
                float fade=page==HOME?1:Math.max(0,1-Math.abs(o)*1.5f);if(fade<=0)continue;
                c.save();c.translate(o*(page==HOME?720:150),0);ink.alpha=alpha*fade;
                if(page==HOME)pages.home(i,pressed>=APP&&pressed<SLOT?pressed-APP:-1);else if(page==GAUGES)pages.gauges(gauges,i,pressed-SLOT);else pages.slide(i);
                c.restore();
            }
            ink.alpha=alpha;
            if(page==DASH&&!f.wide)pages.mediaCard(media);
            pages.dots(slides(page),at);
        }else if(page==F1)pages.f1(changedAt);
        else if(page==MUSIC)pages.music();
        else if(page==GRAPHS){if(graphs!=null)pages.graphs(graphs,graphAt,pressed-SLOT);}
        else if(page==SETTINGS){settings.draw();if(f.wide&&settings.besidePreview())preview(alpha,backdrop,clock);}
        else if(!own)content.draw(c,page);
        c.restore();ink.alpha=1;
    }
    private void wideDashboard(float alpha,float at,boolean media){
        Canvas c=ink.c;pages.wideDashboard(media);
        for(int i=0;i<slides(DASH);i++){
            float o=i-at,fade=Math.max(0,1-Math.abs(o)*1.5f);if(fade<=0)continue;
            ink.alpha=alpha*fade;
            c.save();c.translate(f.panel+o*150,0);pages.widePanel(i);c.restore();
            c.save();c.translate(f.column,0);pages.wideCard(i);c.restore();
        }
        ink.alpha=alpha;
    }
    /** The screen being set up, small, in the free column beside the settings. */
    private void preview(float alpha,Backdrop backdrop,String clock){
        Canvas c=ink.c;settings.previewCard(at[DASH_SLIDES]==f.forces(),reduceMotion);
        // The wallpaper cannot fade, so the picture waits until the page is nearly there.
        if(alpha<.6f)return;
        c.save();settings.clipPreview();
        float k=GlassSettings.PREVIEW_W/f.width;c.scale(k,k);backdrop.draw(c);dock(clock,0,alpha);
        int shown=settings.previewPage();
        if(shown==GAUGES&&gauges!=null)pages.gauges(gauges,0,-1);
        else if(shown==GRAPHS&&graphs!=null)pages.graphs(graphs,graphAt,-1);
        else{wideDashboard(alpha,at[DASH_SLIDES],false);pages.dots(slides(DASH),at[DASH_SLIDES]);}
        c.restore();ink.alpha=alpha;
    }
    private void dock(String clock,float night,float alpha){
        // The dock follows the page beneath it: dark ink on the light theme fades to white over F1 and music.
        GlassInk.Tone t=tone.dark||night>.5f?GlassInk.DARK:tone;ink.t=t;ink.alpha=alpha;
        float glass=tone.dockAlpha+(GlassInk.DARK.dockAlpha-tone.dockAlpha)*night;
        float keep=ink.solid;if(keep>=1)ink.solid=0;
        ink.pane(7,7,72,466,32,keep>=1?tone.dark||night>.5f?0x1b2440:0xe9f0fa:0xffffff,keep>=1?1:glass,t.edge);ink.solid=keep;
        ink.text(clock,43,50,20,t.ink,GlassInk.MEDIUM,GlassInk.CENTER);
        int top=dockTop();
        for(int i=0,row=0;i<DOCK.length;i++)if(visible(i)){icons.app(DOCK[i],43,top+64*row,1,pressed==APP+DOCK[i]&&downX<88?1:0);row++;}
        ink.round(31.5f,430,23,23,6.2f,ink.stroke(t.ink,pressed==GO_HOME?.5f:1,2.3f));
    }
    /** The user's page selection applies to the dock; the dashboard and music are always there. */
    private boolean visible(int i){return i==0||i==2||menu.visible(DOCK_PAGE[i]);}
    /** Centre of the first icon: the shown icons stay in the middle of the dock however many there are. */
    private int dockTop(){int shown=0;for(int i=0;i<DOCK.length;i++)if(visible(i))shown++;return 242-32*(shown-1);}

    // ---- touch
    private int pressed=-1;
    private float downX,downY;
    private boolean tracking,sliding;
    private int hit(float x,float y){
        if(x<88){
            if(y>=402)return GO_HOME;
            int top=dockTop();
            for(int i=0,row=0;i<DOCK.length;i++)if(visible(i)){if(Math.abs(y-top-64*row)<=32)return APP+DOCK[i];row++;}
            return HANDLED;
        }
        if(current==HOME){
            int[] apps=f.apps(at[HOME_SLIDES]);
            for(int i=0;i<apps.length;i++)if(Math.abs(x-f.appX(i))<=80&&y>=f.appY(i)-60&&y<=f.appY(i)+90)return APP+apps[i];
            return HANDLED;
        }
        if(current==DASH){
            x-=f.column;
            if(x<GlassPages.CARD_X||y<GlassPages.ROW[2]||y>452+f.mediaExtra)return HANDLED;
            if(!pages.controls||y<391)return APP_MUSIC;
            return control(x-GlassPages.CARD_CONTROL_X,GlassPages.CARD_CONTROL_GAP);
        }
        if(current==GAUGES){int i=f.gaugeAt(x,y);return i<0?HANDLED:SLOT+f.gauges()*at[GAUGE_SLIDES]+i;}
        if(current==GRAPHS){
            x-=f.column;
            if(y>=18&&y<=74&&x>=368&&x<=512)return x<440?ONE_MINUTE:FIVE_MINUTES;
            return x>=GlassPages.CARD_X&&graphs!=null?SLOT+Math.max(0,Math.min(graphs.count()-1,(int)((y-14)/75.6f))):HANDLED;
        }
        if(f.wide&&current==MUSIC&&pages.controls&&Math.abs(y-GlassPages.WIDE_MUSIC_CONTROL_Y)<=50&&x>=576)return control(x-GlassPages.WIDE_MUSIC_CONTROL_X,GlassPages.WIDE_MUSIC_CONTROL_GAP);
        if(!f.wide&&current==MUSIC&&pages.controls&&Math.abs(y-GlassPages.MUSIC_CONTROL_Y)<=46&&x<492)return control(x-GlassPages.MUSIC_CONTROL_X,GlassPages.MUSIC_CONTROL_GAP);
        return HANDLED;
    }
    private static int control(float dx,float gap){return dx<-gap/2?MEDIA_PREVIOUS:dx>gap/2?MEDIA_NEXT:MEDIA_PLAY;}

    /** Takes a touch in the 800 by 480 frame. PASS leaves it to the page's shared handling. */
    public int touch(int action,float x,float y,long now){
        uiNow=now;
        if(action==0){
            tracking=x<88||current<=HOME;
            if(!tracking)return PASS;
            downX=x;downY=y;drag=0;sliding=false;pressed=hit(x,y);return HANDLED;
        }
        if(!tracking)return PASS;
        boolean slides=downX>=88&&slidable(current);
        if(action==2){
            float dx=x-downX;
            if(!sliding&&(Math.abs(dx)>12||Math.abs(y-downY)>12)){
                if(slides&&Math.abs(dx)>Math.abs(y-downY)){sliding=true;pressed=-1;}
                else if(Math.abs(dx)>20||Math.abs(y-downY)>20)pressed=-1;
            }
            if(sliding)drag=dx==0?.01f:dx;
            return HANDLED;
        }
        tracking=false;
        int target=pressed;pressed=-1;
        if(sliding){
            sliding=false;float start=position(current),dx=action==1?x-downX:0;drag=0;
            int k=row(current);at[k]=Math.max(0,Math.min(slides(current)-1,at[k]+(dx<-70?1:dx>70?-1:0)));
            settle(current,start);return HANDLED;
        }
        if(action!=1||target<=HANDLED||hit(x,y)!=target)return HANDLED;
        if(x<88&&(target==APP_DASH&&current==DASH||target==APP_GAUGES&&current==GAUGES)&&at[row(current)]!=0){settle(current,position(current));at[row(current)]=0;return HANDLED;}
        if(target>=SLOT){if(current==GRAPHS)graphAt=target-SLOT;return HANDLED;}
        if(target>=APP&&x>=88&&current==HOME&&target<=APP_SETTINGS)pendingApp=target-APP;
        return target;
    }
    private int graphAt;
    /** Card under a resting finger, for the long press that opens its editor. */
    public int heldSlot(){return tracking&&!sliding&&pressed>=SLOT?pressed-SLOT:-1;}
    public void cancelTouch(){tracking=sliding=false;pressed=-1;drag=0;}
}
