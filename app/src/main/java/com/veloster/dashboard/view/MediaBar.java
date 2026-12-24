package com.veloster.dashboard.view;

import android.graphics.Bitmap;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlActionRouter;
import com.veloster.dashboard.view.widget.WidgetAssetLoader;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.i18n.UiText;

/** Shared dashboard footer and side media panel. */
public final class MediaBar {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    public static final int ALWAYS=0,HIDDEN=1,PLAYING=2,DEFAULT=ALWAYS;
    public static final int NONE=-10,PREVIOUS=-1,PLAY=0,NEXT=1,TOGGLE=2;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path transportIcon=new Path();
    private final ThemeSurface surface;
    private com.veloster.dashboard.engine.canvas.core.WidgetInteractionController interactionController;
    private long interactionNowMs;
    public void setInteractionContext(com.veloster.dashboard.engine.canvas.core.WidgetInteractionController controller,long nowMs){interactionController=controller;interactionNowMs=nowMs;}
    private com.veloster.dashboard.engine.canvas.core.InteractionFeedback feedbackFor(String key){return interactionController==null?com.veloster.dashboard.engine.canvas.core.InteractionFeedback.NONE:interactionController.feedbackFor(key,interactionNowMs);}
    private boolean controlsVisible=true;
    private boolean buttonIcons=true;
    public MediaBar(){this(new ThemeSurface());}
    public MediaBar(ThemeSurface surface){this.surface=surface;}
    public void setControlsVisible(boolean visible){controlsVisible=visible;}
    boolean controlsVisible(){return controlsVisible;}
    public void setButtonIcons(boolean icons){buttonIcons=icons;}

    public static int normalize(int value){return value>=ALWAYS&&value<=PLAYING?value:DEFAULT;}
    public static String label(int value){return UiText.t(normalize(value)==HIDDEN?"항상 숨기기":normalize(value)==PLAYING?"미디어 재생 중에만":"항상 보기");}
    public static boolean visible(int policy,MediaState.Snapshot media){return normalize(policy)==ALWAYS||(normalize(policy)==PLAYING&&media!=null&&media.playState==1);}
    public static boolean footerVisible(DashboardPage.Regions regions,int policy,MediaState.Snapshot media){
        return !regions.mediaEnabled&&visible(policy,media);
    }
    public static boolean noticeVisible(DashboardPage.Regions regions,int policy,boolean enabled,MediaState.Snapshot media){
        return !regions.mediaEnabled&&policy==HIDDEN&&enabled&&media!=null&&media.notice;
    }
    public static DashboardPage.Bounds noticeBounds(DashboardPage.Bounds b,long age){
        float phase=Math.max(0,Math.min(1f,Math.min(age/250f,(5000-age)/250f)));
        return new DashboardPage.Bounds(b.x,b.y+b.height*(1-phase)*(1-phase),b.width,b.height);
    }
    public static DashboardPage.Bounds footerToggleBounds(DashboardPage.Content content,boolean controlsVisible){
        DashboardPage.Bounds art=content.footer(TOGGLE),full=content.footer(NONE);
        float right=controlsVisible?content.footer(PREVIOUS).x:full.right();
        return new DashboardPage.Bounds(art.x,art.y,Math.max(art.width,right-art.x),art.height);
    }
    public static int hit(DashboardPage.Content content,float x,float y){return hit(content,x,y,true);}
    public static int hit(DashboardPage.Content content,float x,float y,boolean controlsVisible){
        if(controlsVisible){
            if(content.footer(PREVIOUS).contains(x,y))return PREVIOUS;
            if(content.footer(PLAY).contains(x,y))return PLAY;
            if(content.footer(NEXT).contains(x,y))return NEXT;
        }
        return footerToggleBounds(content,controlsVisible).contains(x,y)?TOGGLE:NONE;
    }
    public static int regionHit(DashboardPage.Bounds region,float x,float y){
        return regionHit(null,region,x,y);
    }
    public static int regionHit(ThemeSpec theme,DashboardPage.Bounds region,float x,float y){
        return regionHit(theme,region,x,y,region!=null&&region.width>=400);
    }
    public static int regionHit(ThemeSpec theme,DashboardPage.Bounds region,float x,float y,boolean wide){
        return regionHit(theme,region,x,y,wide,true);
    }
    public static int regionHit(ThemeSpec theme,DashboardPage.Bounds region,float x,float y,boolean wide,boolean controlsVisible){
        if(region==null||!region.contains(x,y))return NONE;
        RegionLayout layout=new RegionLayout(theme,region,true,wide);
        if(!wide&&layout.cover.contains(x,y))return TOGGLE;
        if(!controlsVisible)return NONE;
        if(layout.previous.contains(x,y))return PREVIOUS;
        if(layout.play.contains(x,y))return PLAY;
        if(layout.next.contains(x,y))return NEXT;
        return NONE;
    }

    /** Dispatches using the legacy hit order and bounds, including the artwork toggle. */
    public static boolean dispatchFooter(DashboardPage.Content content,float x,float y,boolean controlsVisible,ControlActionRouter.Listener listener){
        int action=hit(content,x,y,controlsVisible);
        return action!=NONE && dispatchAction(action==TOGGLE?footerToggleBounds(content,controlsVisible):content.footer(action),action,x,y,listener);
    }
    public static boolean dispatchRegion(ThemeSpec theme,DashboardPage.Bounds region,float x,float y,boolean wide,boolean controlsVisible,ControlActionRouter.Listener listener){
        int action=regionHit(theme,region,x,y,wide,controlsVisible);
        if(action==NONE)return false;
        RegionLayout layout=new RegionLayout(theme,region,true,wide);
        DashboardPage.Bounds bounds=action==TOGGLE?layout.cover:action==PREVIOUS?layout.previous:action==PLAY?layout.play:layout.next;
        return dispatchAction(bounds,action,x,y,listener);
    }
    private static boolean dispatchAction(DashboardPage.Bounds b,int action,float x,float y,ControlActionRouter.Listener listener){
        if(b.width<=0||b.height<=0)return false;
        return ControlActionRouter.activate(new ControlWidget(b.x,b.y,b.width,b.height,"",actionId(action),true,false),x,y,listener);
    }
    private static String actionId(int action){return action==TOGGLE?"toggle":buttonId(action);}
    private void widgetControl(Canvas c,ThemeSpec theme,DashboardPage.Bounds b,int action,boolean playing,boolean selected,float size){
        if(b.width<=0||b.height<=0)return;
        String label=action==TOGGLE||buttonIcons?"":buttonLabel(action,playing);
        widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawControl(c,
                new ControlWidget(b.x,b.y,b.width,b.height,label,actionId(action),true,false,selected),
                widgetBridge.controlStyle(theme,selected,theme.material.radius,size),widgetBridge.paint());
    }
    private void widgetMediaLine(Canvas c,ThemeSpec theme,ThemeResources resources,String element,String value,
                                 float x,float y,float width,float height,float baseline,float size,int color,
                                 boolean marquee,long now,long phase){
        boolean bold=theme.textElementBold(element,"shell");
        Typeface font=resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"shell");
        float resolvedSize=theme.textElementSize(element,size,"shell");
        com.veloster.dashboard.theme.ThemeTextMetrics.record(element,resolvedSize);
        com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer.drawLine(c,widgetBridge.paint(),value,x,y,width,height,baseline,resolvedSize,size,color,font,marquee,now,phase);
    }

    /** Widget-backed track-change notice; the caller retains the legacy visibility contract. */
    public void drawNotice(Canvas c,ThemeSpec theme,ThemeResources resources,MediaState.Snapshot track,Bitmap artwork,DashboardPage.Bounds bounds){
        DashboardPage.Bounds b=noticeBounds(bounds,track==null?0:track.noticeAgeMs);
        if(b.width<=0||b.height<=0)return;
        widgetBridge.updateBackdrop(resources,theme,SurfaceRole.MEDIA_CONTAINER,0,0,1);
        widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawBox(c,new BoxWidget(b.x,b.y,b.width,b.height),widgetBridge.boxStyle(theme,SurfaceRole.MEDIA_CONTAINER,theme.panelRaised,theme.accent,-1,1),widgetBridge.paint());
        // Same content as the legacy notice, inset so the cover and text clear the panel edge.
        float pad=Math.min(6,b.height*.1f),art=Math.max(1,Math.min(b.height,b.width)-2*pad),radius=Math.min(theme.material.radius,art*.22f);
        paint.setColor(theme.panel);
        surface.roundRect(c,theme,new RectF(b.x+pad,b.y+pad,b.x+pad+art,b.y+pad+art),radius,radius,paint);
        if(artwork!=null)drawArtwork(c,artwork,b.x+pad,b.y+pad,art,radius,theme,surface);
        else centeredText(c,theme,resources,"shell.notice.art.icon","♪",b.x+pad,b.y+pad,art,art,art*.45f,theme.accent);
        float left=b.x+2*pad+art+4,right=b.right()-pad-6,width=Math.max(1,right-left);
        String source=track==null||track.source.length()==0?"MEDIA":track.source;
        String title=track==null||track.title.length()==0?"—":track.title;
        String artist=track==null||track.artist.length()==0?"—":track.artist;
        boolean progress=track!=null&&track.hasProgress();
        text(c,theme,resources,"shell.notice.source",source,left,b.y+b.height*.24f,11,width,theme.accent);
        text(c,theme,resources,"shell.notice.title",title,left,b.y+b.height*.50f,21,width,theme.textPrimary);
        text(c,theme,resources,"shell.notice.artist",artist,left,b.y+b.height*.72f,13,progress?width*.72f:width,theme.textSecondary);
        if(!progress)return;
        String time=MediaState.time(track.positionMs)+" / "+MediaState.time(track.durationMs);
        paint.setTypeface(resources==null?Typeface.DEFAULT:resources.fontForElement("shell.notice.position","shell"));
        paint.setTextSize(theme.textElementSize("shell.notice.position",12,"shell"));
        float timeWidth=Math.min(width*.26f,paint.measureText(time)+1);
        text(c,theme,resources,"shell.notice.position",time,right-timeWidth,b.y+b.height*.72f,12,timeWidth,theme.textPrimary);
        float barY=b.y+b.height*.82f,barHeight=Math.max(2,b.height*.04f);
        paint.setColor(theme.stroke);surface.roundRect(c,theme,new RectF(left,barY,right,barY+barHeight),barHeight/2,barHeight/2,paint);
        float elapsed=width*track.progress();
        if(elapsed>0){paint.setColor(theme.accent);surface.roundRect(c,theme,new RectF(left,barY,left+elapsed,barY+barHeight),barHeight/2,barHeight/2,paint);}
    }

    private static final class Values {
        final float padding,cardRadius,coverGap,coverMax,coverInset,sourceHeight,titleHeight,titleSize,detailsGap,detailsHeight;
        final float artistSize,sourceSize,sourceGap,progressGap,progressHeight,timeGap,timeHeight,timeSize,controlsGap;
        final float playWidth,playHeight,sideWidth,sideHeight,buttonGap,buttonRadius,iconHalfWidth,iconHalfHeight,iconTip,emptyIconSize;
        Values(float padding,float cardRadius,float coverGap,float coverMax,float coverInset,float sourceHeight,float titleHeight,float titleSize,
               float detailsGap,float detailsHeight,float artistSize,float sourceSize,float sourceGap,float progressGap,float progressHeight,
               float timeGap,float timeHeight,float timeSize,float controlsGap,float playWidth,float playHeight,
               float sideWidth,float sideHeight,float buttonGap,float buttonRadius,float iconHalfWidth,float iconHalfHeight,
               float iconTip,float emptyIconSize){
            this.padding=padding;this.cardRadius=cardRadius;this.coverGap=coverGap;this.coverMax=coverMax;this.coverInset=coverInset;this.sourceHeight=sourceHeight;
            this.titleHeight=titleHeight;this.titleSize=titleSize;this.detailsGap=detailsGap;this.detailsHeight=detailsHeight;
            this.artistSize=artistSize;this.sourceSize=sourceSize;this.sourceGap=sourceGap;this.progressGap=progressGap;this.progressHeight=progressHeight;
            this.timeGap=timeGap;this.timeHeight=timeHeight;this.timeSize=timeSize;this.controlsGap=controlsGap;
            this.playWidth=playWidth;this.playHeight=playHeight;this.sideWidth=sideWidth;this.sideHeight=sideHeight;
            this.buttonGap=buttonGap;this.buttonRadius=buttonRadius;this.iconHalfWidth=iconHalfWidth;this.iconHalfHeight=iconHalfHeight;
            this.iconTip=iconTip;this.emptyIconSize=emptyIconSize;
        }
    }
    // Normal-screen values are the baseline; wide-screen values are listed explicitly at 1.5x.
    private static final Values NORMAL=new Values(9.33f,14.67f,10.67f,245.33f,12.27f,16f,26f,20f,
            2.67f,16.67f,13f,11f,4f,14.67f,3.33f,1.33f,16.67f,10f,14f,
            60f,48f,48f,48f,4f,10.67f,6.67f,8.67f,8.67f,45.33f);
    private static final Values WIDE=new Values(14f,22f,16f,368f,18.4f,24f,39f,30f,
            4f,25f,19.5f,16.5f,6f,22f,5f,2f,25f,15f,21f,
            90f,72f,72f,72f,6f,16f,10f,13f,13f,68f);
    private static final class RegionLayout {
        final Values values;
        final float progressY;
        final DashboardPage.Bounds card,cover,source,title,details,times,previous,play,next;
        RegionLayout(ThemeSpec theme,DashboardPage.Bounds region,boolean controls,boolean wide){
            values=wide?WIDE:NORMAL;
            card=region;
            float controlsHeight=Math.max(values.playHeight,values.sideHeight);
            float stackBelowCover=values.coverGap+values.sourceHeight+values.sourceGap+values.titleHeight+values.detailsGap+values.detailsHeight+values.progressGap
                    +values.progressHeight+values.timeGap+values.timeHeight+(controls?values.controlsGap+controlsHeight:0);
            float slot=Math.max(0,Math.min(values.coverMax,Math.min(card.width,card.height-stackBelowCover)));
            float center=card.atX(.5f),top=card.atY(.5f)-(slot+stackBelowCover)/2;
            float size=Math.max(0,slot-values.coverInset*2),left=center-size/2;
            cover=new DashboardPage.Bounds(left,top+(slot-size)/2,size,size);
            source=new DashboardPage.Bounds(left,top+slot+values.coverGap,size,values.sourceHeight);
            title=new DashboardPage.Bounds(left,source.bottom()+values.sourceGap,size,values.titleHeight);
            details=new DashboardPage.Bounds(left,title.bottom()+values.detailsGap,size,values.detailsHeight);
            progressY=details.bottom()+values.progressGap;
            times=new DashboardPage.Bounds(left,progressY+values.progressHeight+values.timeGap,size,values.timeHeight);
            float buttonGap=theme!=null&&theme.hasMediaButtonGap()?theme.mediaButtonGap((int)values.buttonGap)
                    :hasButtons(theme)?(wide?18f:12f):values.buttonGap;
            float groupWidth=values.sideWidth*2+values.playWidth+buttonGap*2;
            float groupLeft=center-groupWidth/2,sideY=times.bottom()+values.controlsGap+(controlsHeight-values.sideHeight)/2;
            previous=new DashboardPage.Bounds(groupLeft,sideY,values.sideWidth,values.sideHeight);
            play=new DashboardPage.Bounds(groupLeft+values.sideWidth+buttonGap,sideY+(values.sideHeight-values.playHeight)/2,values.playWidth,values.playHeight);
            next=new DashboardPage.Bounds(play.right()+buttonGap,sideY,values.sideWidth,values.sideHeight);
        }
    }
    /** Right-side media widget; bounds are in display pixels. */
    public void drawRegion(Canvas c,ThemeSpec theme,ThemeResources resources,MediaState.Snapshot track,
                           Bitmap artwork,DashboardPage.Bounds region){
        drawRegion(c,theme,resources,track,artwork,region,region.width>=400);
    }
    public void drawRegion(Canvas c,ThemeSpec theme,ThemeResources resources,MediaState.Snapshot track,
                           Bitmap artwork,DashboardPage.Bounds region,boolean wide){
        drawPlayer(c,theme,resources,track,artwork,new RegionLayout(theme,region,true,wide),true);
    }
    private void drawPlayer(Canvas c,ThemeSpec theme,ThemeResources resources,MediaState.Snapshot track,
                            Bitmap artwork,RegionLayout l,boolean controls){
        Values v=l.values;
        if(!controls||hasContainer(theme)){
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
                widgetBridge.updateBackdrop(resources,theme,SurfaceRole.MEDIA_CONTAINER,0,0,1);
                widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawBox(c,new BoxWidget(l.card.x,l.card.y,l.card.width,l.card.height),widgetBridge.boxStyle(theme,SurfaceRole.MEDIA_CONTAINER,theme.panel,theme.stroke,v.cardRadius,1),widgetBridge.paint());
            }else surface.card(c,theme,SurfaceRole.MEDIA_CONTAINER,l.card.x,l.card.y,l.card.width,l.card.height,v.cardRadius,theme.panel);
        }
        DashboardPage.Bounds art=l.cover;
        int artSave=WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)?widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).beginInteraction(c,art.x,art.y,art.width,art.height,feedbackFor("media.side."+TOGGLE)):-1;
        float artRadius=theme.material.radius;
        paint.setColor(theme.panelRaised);
        surface.roundRect(c,theme,new RectF(art.x,art.y,art.right(),art.bottom()),artRadius,artRadius,paint);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)&&art.width>0&&art.height>0){
            WidgetAssetLoader.LoadedImage image=WidgetAssetLoader.fromBitmap(artwork,false,0);
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawImage(c,new ImageWidget(image.bitmap,art.x,art.y,art.width,art.height,image.status),widgetBridge.artworkStyle(theme,theme.panelRaised,squareArtwork(artwork)?artRadius:0),widgetBridge.paint());
            if(artwork==null)centeredRegionGlyph(c,theme,resources,"♪",art,v.emptyIconSize,theme.textSecondary);
        }else if(artwork!=null&&art.width>0){
            drawArtwork(c,artwork,art.x,art.y,art.width,artRadius,theme,surface);
        }else if(art.width>0){
            centeredRegionGlyph(c,theme,resources,"♪",art,v.emptyIconSize,theme.textSecondary);
        }

        if(artSave>=0)widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).endInteraction(c,artSave);
        String source=track==null?"":track.source;
        String artist=track==null?"":track.artist;
        String title=track==null||track.title.length()==0?UiText.t("미디어 데이터 없음"):track.title;
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
            long now=System.currentTimeMillis();
            widgetMediaLine(c,theme,resources,"shell.media.title",title,l.title.x,l.title.y,l.title.width,l.title.height,0,v.titleSize,theme.textPrimary,true,now,0);
            if(!artist.isEmpty())widgetMediaLine(c,theme,resources,"shell.media.artist",artist,l.details.x,l.details.y,l.details.width,l.details.height,0,v.artistSize,theme.textSecondary,true,now,1800);
            if(!source.isEmpty())regionText(c,theme,resources,"shell.media.source",source,l.source,v.sourceSize,theme.textSecondary,false,false);
        }else{
            if(!source.isEmpty())regionText(c,theme,resources,"shell.media.source",source,l.source,v.sourceSize,theme.textSecondary,false,false);
            marqueeText(c,theme,resources,"shell.media.title",title,l.title,v.titleSize,theme.textPrimary,true,0);
            if(!artist.isEmpty())marqueeText(c,theme,resources,"shell.media.artist",artist,l.details,v.artistSize,theme.textSecondary,false,1800);
        }

        boolean hasProgress=track!=null&&track.hasProgress();
        float barHeight=hasProgress?v.progressHeight:Math.min(1,v.progressHeight);
        paint.setColor(theme.stroke);
        surface.roundRect(c,theme,new RectF(art.x,l.progressY,art.right(),l.progressY+barHeight),barHeight/2,barHeight/2,paint);
        if(hasProgress){
            float elapsed=art.width*track.progress();
            if(elapsed>0){
                paint.setColor(theme.accent);
                surface.roundRect(c,theme,new RectF(art.x,l.progressY,art.x+elapsed,l.progressY+barHeight),barHeight/2,barHeight/2,paint);
            }
            regionText(c,theme,resources,"shell.media.position",MediaState.time(Math.min(track.positionMs,track.durationMs)),l.times,v.timeSize,theme.textSecondary,false,false);
            regionText(c,theme,resources,"shell.media.duration",MediaState.time(track.durationMs),l.times,v.timeSize,theme.textSecondary,false,true);
        }
        if(controls){
            if(controlsVisible){
                drawPanelTransport(c,theme,resources,l.previous,PREVIOUS,false,v);
                drawPanelTransport(c,theme,resources,l.play,PLAY,track!=null&&track.playState==1,v);
                drawPanelTransport(c,theme,resources,l.next,NEXT,false,v);
            }
        }
    }
    private static boolean squareArtwork(Bitmap artwork){return artwork==null||artwork.getWidth()==artwork.getHeight();}
    /** Fit the full image inside a themed square; round only its visible outer corners. */
    public static void drawArtwork(Canvas c,Bitmap artwork,float x,float y,float size,float radius){
        drawArtwork(c,artwork,x,y,size,radius,null,null);
    }
    public static void drawArtwork(Canvas c,Bitmap artwork,float x,float y,float size,float radius,
                                   ThemeSpec theme,ThemeSurface surface){
        float fitRatio=size/Math.max(artwork.getWidth(),artwork.getHeight());
        float w=artwork.getWidth()*fitRatio,h=artwork.getHeight()*fitRatio;
        float left=x+(size-w)/2,top=y+(size-h)/2;
        Paint image=new Paint(3);
        BitmapShader shader=new BitmapShader(artwork,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        Matrix matrix=new Matrix();matrix.setScale(fitRatio,fitRatio);matrix.postTranslate(left,top);
        shader.setLocalMatrix(matrix);image.setShader(shader);
        // A non-square bitmap is centered without rounding its internal letterbox edges.
        float rx=Math.abs(w-size)<.01f&&Math.abs(h-size)<.01f?Math.min(radius,size/2):0;
        if(surface==null) c.drawRoundRect(new RectF(left,top,left+w,top+h),rx,rx,image);
        else surface.roundRect(c,theme,new RectF(left,top,left+w,top+h),rx,rx,image);
    }
    private void drawTransport(Canvas c,ThemeSpec theme,DashboardPage.Bounds b,int action,boolean playing,float unit){
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
            if(hasButtons(theme))widgetControl(c,theme,b,action,playing,false,12);
            if(buttonIcons)transportIcon(c,b,action,playing,unit,mediaIconColor(theme));
            else if(!hasButtons(theme))centeredText(c,theme,null,"shell.media.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,unit>=1?18:11,mediaIconColor(theme));
            return;
        }
        boolean primary=action==PLAY;
        boolean styled=hasButtons(theme)&&surface.draw(c,theme,SurfaceRole.MEDIA_BUTTON,b.x,b.y,b.width,b.height,
                theme.panelRaised,primary?theme.accent:theme.stroke);
        if(hasButtons(theme)&&!styled){
            float radius=16*unit;
            if(primary){
                paint.setColor(theme.accent);
                surface.roundRect(c,theme,new RectF(b.x,b.y,b.right(),b.bottom()),radius,radius,paint);
            }else surface.legacyCard(c,theme,b.x,b.y,b.width,b.height,radius,theme.panelRaised);
        }
        int ink=mediaIconColor(theme);
        if(buttonIcons)transportIcon(c,b,action,playing,unit,ink);
        else centeredText(c,theme,null,"shell.media.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,unit>=1?18:11,ink);
    }
    private void drawPanelTransport(Canvas c,ThemeSpec theme,ThemeResources resources,DashboardPage.Bounds b,int action,boolean playing,Values v){
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
            int save=widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).beginInteraction(c,b.x,b.y,b.width,b.height,feedbackFor("media.side."+action));
            if(hasButtons(theme))widgetControl(c,theme,b,action,playing,false,12);
            boolean disc=buttonIcons&&action==PLAY&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)&&WidgetThemeBridge.autoRail(theme);
            if(disc)playDisc(c,theme,b);
            if(buttonIcons)panelTransportIcon(c,b,action,playing,v,disc?theme.background:mediaIconColor(theme));
            else if(!hasButtons(theme))centeredText(c,theme,resources,"shell.media.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,v.sideWidth>=72?18:12,mediaIconColor(theme));
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).endInteraction(c,save);
            return;
        }
        boolean primary=action==PLAY;
        boolean styled=hasButtons(theme)&&surface.draw(c,theme,SurfaceRole.MEDIA_BUTTON,b.x,b.y,b.width,b.height,
                theme.panelRaised,primary?theme.accent:theme.stroke);
        if(hasButtons(theme)&&!styled){
            if(primary){paint.setColor(theme.accent);surface.roundRect(c,theme,new RectF(b.x,b.y,b.right(),b.bottom()),v.buttonRadius,v.buttonRadius,paint);}
            else surface.legacyCard(c,theme,b.x,b.y,b.width,b.height,v.buttonRadius,theme.panelRaised);
        }
        int ink=mediaIconColor(theme);
        if(buttonIcons)panelTransportIcon(c,b,action,playing,v,ink);
        else centeredText(c,theme,resources,"shell.media.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,v.sideWidth>=72?18:12,ink);
    }
    private static String buttonId(int action){return action==PREVIOUS?"previous":action==NEXT?"next":"play";}
    private static String buttonLabel(int action,boolean playing){
        return action==PREVIOUS?UiText.t("이전"):action==NEXT?UiText.t("다음")
                :UiText.t(playing?"일시정지":"재생");
    }
    private static int mediaIconColor(ThemeSpec theme){return ThemePalette.primary(theme,0xffffffff);}
    /** Android Auto puts play/pause on a filled accent disc. */
    private void playDisc(Canvas c,ThemeSpec theme,DashboardPage.Bounds b){
        paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(theme.accent);
        c.drawCircle(b.atX(.5f),b.atY(.5f),Math.min(b.width,b.height)*.45f,paint);
    }
    private void panelTransportIcon(Canvas c,DashboardPage.Bounds b,int action,boolean playing,Values v,int ink){
        paint.setColor(ink);
        float x=b.atX(.5f),y=b.atY(.5f),bar=v.iconHalfWidth*.3f;
        if(playing){
            c.drawRect(x-v.iconHalfWidth,y-v.iconHalfHeight,x-bar,y+v.iconHalfHeight,paint);
            c.drawRect(x+bar,y-v.iconHalfHeight,x+v.iconHalfWidth,y+v.iconHalfHeight,paint);
        }else if(action==PLAY)triangle(c,x-v.iconHalfWidth,x+v.iconTip,y,v.iconHalfHeight);
        else{
            float direction=action==NEXT?1:-1;
            triangle(c,x-v.iconHalfWidth*direction,x+v.iconHalfWidth*.5f*direction,y,v.iconHalfWidth);
            float left=direction>0?x+v.iconHalfWidth*.7f:x-v.iconHalfWidth*1.1f;
            c.drawRect(left,y-v.iconHalfWidth,left+bar,y+v.iconHalfWidth,paint);
        }
    }
    private void transportIcon(Canvas c,DashboardPage.Bounds b,int action,boolean playing,float unit,int ink){
        paint.setColor(ink);
        float x=b.atX(.5f),y=b.atY(.5f);
        if(playing){
            c.drawRect(x-10*unit,y-13*unit,x-3*unit,y+13*unit,paint);
            c.drawRect(x+3*unit,y-13*unit,x+10*unit,y+13*unit,paint);
        }else if(action==PLAY)triangle(c,x-8*unit,x+13*unit,y,13*unit);
        else {
            float direction=action==NEXT?1:-1;
            triangle(c,x-10*unit*direction,x+5*unit*direction,y,10*unit);
            c.drawRect(x+(direction>0?7:-11)*unit,y-10*unit,x+(direction>0?11:-7)*unit,y+10*unit,paint);
        }
    }
    private static boolean hasContainer(ThemeSpec theme){return theme==null||theme.mediaControls()!=ThemeSpec.MediaControls.BUTTONS;}
    private static boolean hasButtons(ThemeSpec theme){return theme==null||theme.mediaControls()!=ThemeSpec.MediaControls.CONTAINER;}
    private void triangle(Canvas c,float base,float tip,float y,float halfHeight){
        transportIcon.reset();
        transportIcon.moveTo(base,y-halfHeight);transportIcon.lineTo(tip,y);
        transportIcon.lineTo(base,y+halfHeight);transportIcon.close();
        c.drawPath(transportIcon,paint);
    }
    static int onAccent(int color){
        double luminance=.2126*linearChannel((color>>16)&255)+.7152*linearChannel((color>>8)&255)+.0722*linearChannel(color&255);
        return luminance>.179?0xff000000:0xffffffff;
    }
    private static double linearChannel(int channel){
        double value=channel/255.0;
        return value<=.04045?value/12.92:Math.pow((value+.055)/1.055,2.4);
    }
    private float regionText(Canvas c,ThemeSpec theme,ThemeResources resources,String element,String value,DashboardPage.Bounds b,
                             float size,int color,boolean bold,boolean right){
        boolean weight=theme.textElementBold(element,"shell");
        paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"shell"));
        paint.setTextSize(theme.textElementSize(element,size,"shell"));
        Paint.FontMetrics metrics=paint.getFontMetrics();
        value=fitText(value,b.width);
        float width=paint.measureText(value);
        paint.setColor(color);
        com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());
        c.drawText(value,right?b.right()-width:b.x,b.atY(.5f)-(metrics.ascent+metrics.descent)/2,paint);
        return width;
    }
    private void centeredRegionGlyph(Canvas c,ThemeSpec theme,ThemeResources resources,String value,DashboardPage.Bounds b,float size,int color){
        String id="shell.media.art.icon";boolean bold=theme.textElementBold(id,"shell");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"shell"));
        paint.setTextSize(theme.textElementSize(id,size,"shell"));
        Paint.FontMetrics metrics=paint.getFontMetrics();
        paint.setColor(color);
        float width=paint.measureText(value);
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());
        c.drawText(value,b.atX(.5f)-width/2,b.atY(.5f)-(metrics.ascent+metrics.descent)/2,paint);
    }
    private void marqueeText(Canvas c,ThemeSpec theme,ThemeResources resources,String element,String value,DashboardPage.Bounds b,
                             float size,int color,boolean bold,long phaseOffset){
        boolean weight=theme.textElementBold(element,"shell");
        paint.setTypeface(resources==null?(weight?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"shell"));
        paint.setTextSize(theme.textElementSize(element,size,"shell"));
        Paint.FontMetrics metrics=paint.getFontMetrics();
        float width=paint.measureText(value),y=b.atY(.5f)-(metrics.ascent+metrics.descent)/2;
        paint.setColor(color);
        if(width<=b.width){com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());c.drawText(value,b.x,y,paint);return;}
        float overflow=width-b.width,gap=Math.max(size*1.5f,24f),travel=overflow+gap;
        long pause=900,moveMs=(long)(travel/36f*1000f),period=pause+moveMs+pause;
        long elapsed=(System.currentTimeMillis()+phaseOffset)%Math.max(1,period);
        float offset=elapsed<pause?0:elapsed<pause+moveMs?-travel*(elapsed-pause)/(float)moveMs:-travel;
        int save=c.save();c.clipRect(b.x,b.y,b.right(),b.bottom());
        com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());
        c.drawText(value,b.x+offset,y,paint);
        if(offset<0)c.drawText(value,b.x+offset+width+gap,y,paint);
        c.restoreToCount(save);
    }
    public void drawAdaptive(Canvas c,ThemeSpec theme,ThemeResources resources,MediaState.Snapshot track,Bitmap artwork,boolean expanded,DashboardPage.Content content){
        DashboardPage.Bounds strip=content.footer(NONE);
        int stripColor=theme.panel;
        if(theme.footerContainerVisible()&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
            widgetBridge.updateBackdrop(resources,theme,SurfaceRole.MEDIA_CONTAINER,0,0,1);
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawBox(c,new BoxWidget(strip.x,strip.y,strip.width,strip.height),widgetBridge.boxStyle(theme,SurfaceRole.MEDIA_CONTAINER,stripColor,theme.stroke,-1,theme.materialFor(SurfaceRole.MEDIA_CONTAINER).legacy()?0:1),widgetBridge.paint());
        }else if(theme.footerContainerVisible()&&!surface.draw(c,theme,SurfaceRole.MEDIA_CONTAINER,SurfaceRole.PANEL,strip.x,strip.y,strip.width,strip.height,stripColor,theme.stroke)){
            rect(c,strip,theme.panel);
        }
        DashboardPage.Bounds toggleZone=footerToggleBounds(content,controlsVisible);
        for(int action:new int[]{TOGGLE,PREVIOUS,PLAY,NEXT}){
            if(!controlsVisible&&action!=TOGGLE)continue;
            DashboardPage.Bounds b=content.footer(action);
            boolean selected=action==TOGGLE&&expanded;
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
                boolean playing=action==PLAY&&track!=null&&track.playState==1;
                int save=widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).beginInteraction(c,b.x,b.y,b.width,b.height,feedbackFor("media.footer."+action));
                if(theme.footerButtonBackground())widgetControl(c,theme,b,action,playing,selected,11);
                if(action!=TOGGLE){
                    if(buttonIcons){
                        boolean disc=action==PLAY&&WidgetThemeBridge.autoRail(theme);
                        if(disc)playDisc(c,theme,b);
                        panelTransportIcon(c,b,action,playing,NORMAL,disc?theme.background:mediaIconColor(theme));
                    }else if(!theme.footerButtonBackground())centeredText(c,theme,resources,"shell.media.compact.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,11,mediaIconColor(theme));
                }
                if(save>=0)widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).endInteraction(c,save);
                continue;
            }
            DashboardPage.Bounds area=b;
            if(theme.footerButtonBackground()&&!surface.draw(c,theme,SurfaceRole.MEDIA_BUTTON,area.x,area.y,area.width,area.height,
                    selected?theme.panelRaised:theme.panel,selected?theme.accent:theme.stroke)){
                rect(c,b,selected?theme.panelRaised:theme.panel);
            }
            if(action!=TOGGLE){
                boolean playing=action==PLAY&&track!=null&&track.playState==1;
                if(buttonIcons)panelTransportIcon(c,b,action,playing,NORMAL,mediaIconColor(theme));
                else centeredText(c,theme,resources,"shell.media.compact.transport."+buttonId(action),buttonLabel(action,playing),b.x,b.y,b.width,b.height,11,mediaIconColor(theme));
            }
        }
        int toggleSave=WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)?widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).beginInteraction(c,toggleZone.x,toggleZone.y,toggleZone.width,toggleZone.height,feedbackFor("media.footer."+TOGGLE)):-1;
        DashboardPage.Bounds art=content.footer(TOGGLE);
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)&&art.width>0&&art.height>0){
            WidgetAssetLoader.LoadedImage image=WidgetAssetLoader.fromBitmap(artwork,false,0);
            int artBg=(artwork!=null||expanded)?theme.panelRaised:0;
            // Same 36px thumbnail as the legacy footer; the placeholder still fills the zone.
            DashboardPage.Bounds thumb=artwork==null?art:new DashboardPage.Bounds(art.atX(.5f)-18,art.atY(.5f)-18,36,36);
            widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).drawImage(c,new ImageWidget(image.bitmap,thumb.x,thumb.y,thumb.width,thumb.height,image.status),widgetBridge.artworkStyle(theme,artBg,squareArtwork(artwork)?theme.material.radius:0),widgetBridge.paint());
            if(artwork==null)centeredText(c,theme,resources,"shell.media.compact.art.icon","♪",art.x,art.y,art.width,art.height,24,theme.accent);
        }else if(artwork==null)centeredText(c,theme,resources,"shell.media.compact.art.icon","♪",art.x,art.y,art.width,art.height,24,theme.accent);
        else drawArtwork(c,artwork,art.atX(.5f)-18,art.atY(.5f)-18,36,theme.material.radius,theme,surface);
        float x=art.x+art.width+10,width=content.footer(PREVIOUS).x-x-10;
        String source=track==null||track.source.length()==0?UiText.t("음악"):track.source;
        String artist=track==null?"":track.artist;
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)){
            widgetMediaLine(c,theme,resources,"shell.media.compact.source_artist",source+(artist.length()==0?"":" · "+artist),x,strip.y,width,strip.height,strip.y+15,11,theme.textSecondary,false,0,0);
            widgetMediaLine(c,theme,resources,"shell.media.compact.title",track==null||track.title.length()==0?UiText.t("미디어 데이터 없음"):track.title,x,strip.y,width,strip.height,strip.y+36,14,theme.textPrimary,false,0,0);
        }else{
            text(c,theme,resources,"shell.media.compact.source_artist",source+(artist.length()==0?"":" · "+artist),x,strip.y+15,11,width,theme.textSecondary);
            text(c,theme,resources,"shell.media.compact.title",track==null||track.title.length()==0?UiText.t("미디어 데이터 없음"):track.title,x,strip.y+36,14,width,theme.textPrimary);
        }
        if(toggleSave>=0)widgetBridge.engineFor(theme,SurfaceRole.MEDIA_CONTAINER).endInteraction(c,toggleSave);
    }
    private void rect(Canvas c,DashboardPage.Bounds b,int color){
        paint.setColor(color);c.drawRect(b.x,b.y,b.right(),b.bottom(),paint);
    }
    private void centeredText(Canvas canvas,ThemeSpec theme,ThemeResources resources,String id,String value,float x,float y,float width,float height,float size,int color){
        boolean bold=theme.textElementBold(id,"shell");
        paint.setTextSize(theme.textElementSize(id,size,"shell"));
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"shell"));
        float measured=paint.measureText(value),available=Math.max(1,width-16);
        if(measured>available)paint.setTextSize(paint.getTextSize()*available/measured);
        Paint.FontMetrics metrics=paint.getFontMetrics();
        paint.setColor(color);paint.setStyle(Paint.Style.FILL);
        com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());
        canvas.drawText(value,x+(width-paint.measureText(value))/2,y+height/2-(metrics.ascent+metrics.descent)/2,paint);
    }
    private void text(Canvas canvas,ThemeSpec theme,ThemeResources resources,String element,String value,float x,float y,float size,float width,int color){
        boolean bold=theme.textElementBold(element,"shell");
        paint.setColor(color);paint.setTextSize(theme.textElementSize(element,size,"shell"));
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"shell"));
        String fitted=fitText(value,width);
        com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());
        canvas.drawText(fitted,x,y,paint);
    }
    private String fitText(String value,float width){
        if(paint.measureText(value)>width){
            if(paint.measureText("…")>width)return "";
            int end=value.length();while(end>0&&paint.measureText(value.substring(0,end)+"…")>width)end--;
            if(end>0&&Character.isHighSurrogate(value.charAt(end-1)))end--;
            value=value.substring(0,end)+"…";
        }
        return value;
    }
}
