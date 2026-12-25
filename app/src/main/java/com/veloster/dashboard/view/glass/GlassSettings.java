package com.veloster.dashboard.view.glass;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Shader;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import com.veloster.dashboard.engine.canvas.core.WidgetInteractionController;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import com.veloster.dashboard.view.SettingsPageRenderer;
import com.veloster.i18n.UiText;

/** Settings of the Glass Dock design: groups on the left, the open group on the right. It only draws; pages and choices belong to the shared editor. */
public final class GlassSettings {
    public static final String[] THEMES={"glass_dock_dark","glass_dock"};
    private static final int[] ICONS={GlassIcons.SCREEN,GlassIcons.PAGES,GlassIcons.VEHICLE,GlassIcons.LANGUAGE,GlassIcons.DIAGNOSTICS};
    private static final String[] NAMES={"화면","페이지","차량","언어","진단"};
    private static final float SIDE_TOP=68,SIDE_STEP=62;
    /** The five groups in the list; diagnostics opens its own page. */
    public static Bounds side(int i){return new Bounds(97,SIDE_TOP+i*SIDE_STEP,218,58);}
    public static Bounds tile(int i){return new Bounds(355+i*142,58,132,80);}

    private final GlassInk g;
    private final GlassIcons icons;
    private final ThemeSurface surface=new ThemeSurface();
    private SettingsPageRenderer.Editor editor;
    private SettingsPageRenderer.Layout layout;
    private ThemeSpec theme;
    private int laidOut;
    private WidgetInteractionController touch;
    private long now;
    GlassSettings(GlassInk ink,GlassIcons set){g=ink;icons=set;}
    /** The last page stays for the way out. */
    public void show(SettingsPageRenderer.Editor value,SettingsPageRenderer.Layout place,ThemeSpec look,WidgetInteractionController controller,long time){
        editor=value;layout=place;laidOut=value.screen;theme=look;touch=controller;now=time;
    }
    private float press(String id){
        if(touch==null)return 0;
        InteractionFeedback f=touch.feedbackFor(id,now);return f.active?f.press:0;
    }

    // ---- the column of the wide screen
    static final float PREVIEW_W=428,PREVIEW_H=160.5f;
    /** The theme preview page uses the whole width itself. */
    boolean besidePreview(){return editor!=null&&layout!=null&&layout.pane.right()<800;}
    /** Editors of a gauge or graph card show the page they change. */
    int previewPage(){
        if(editor.screen==SettingsPageRenderer.GRAPH_SIGNAL)return GlassScreen.GRAPHS;
        return editor.screen>=SettingsPageRenderer.GAUGE_MENU&&editor.screen<SettingsPageRenderer.GRAPH_SIGNAL?GlassScreen.GAUGES:GlassScreen.DASH;
    }
    void previewCard(boolean forces,boolean still){
        g.card(801,7,472,466);g.text(UiText.t("미리보기"),823,44,17,g.t.sub,GlassInk.SEMIBOLD,GlassInk.LEFT);
        g.round(813,246,448,215,20,g.fill(0xffffff,g.t.dark?.08f:.58f));
        String[] names={"화면 크기","가운데 화면","투명도","애니메이션"},values={editor.display,UiText.t(forces?"G포스":"온도"),editor.transparency,UiText.t(still?"줄임":"보통")};
        for(int i=0;i<4;i++){
            float y=246+i*53.7f;if(i>0)g.line(831,y,412);
            g.fit(UiText.t(names[i]),831,y+33,18,g.t.ink,GlassInk.MEDIUM,GlassInk.LEFT,220);g.fit(values[i],1243,y+33,17,g.t.sub,GlassInk.MEDIUM,GlassInk.RIGHT,180);
        }
    }
    void clipPreview(){r.set(823,62,823+PREVIEW_W,62+PREVIEW_H);surface.clipRoundRect(g.c,theme,r,12);g.c.translate(823,62);}

    void draw(){
        if(editor==null||layout==null)return;
        Bounds pane=layout.pane;
        if(pane.x>300)sidebar();
        g.hero(pane.x,pane.y,pane.width,pane.height);
        header();
        // On the way out to diagnostics the editor already holds the new page, which this layout does not fit.
        if(editor.screen!=laidOut)return;
        if(editor.preview!=null){
            g.text(UiText.t("예시 데이터"),pane.right()-22,40,15,g.t.sub,GlassInk.MEDIUM,GlassInk.RIGHT);
            if(g.alpha<.6f)return;
            Canvas c=g.c;Bounds p=layout.preview;c.save();c.clipRect(p.x,p.y,p.right(),p.bottom());c.translate(p.x,p.y);editor.preview.draw(c,(int)p.width,(int)p.height);c.restore();return;
        }
        if(layout.tiles)tiles();
        Bounds v=layout.viewport;
        g.c.save();g.c.clipRect(v.x,v.y,v.right(),v.bottom());
        if(layout.wallpaperGrid)wallpapers();else rows();
        g.c.restore();
        if(layout.maxPageScroll>0){
            float h=v.height-24,size=Math.max(36,h*v.height/layout.contentHeight),y=v.y+12+(h-size)*layout.pageScrollY/layout.maxPageScroll;
            g.round(pane.right()-9,y,4,size,2,g.fill(g.t.ink,.35f));
        }
        if(editor.message.length()>0)g.fit(editor.message,v.x+8,v.bottom()+18,15.5f,GlassInk.RED,GlassInk.MEDIUM,GlassInk.LEFT,v.width-16);
    }
    private void sidebar(){
        g.card(88,7,236,466);
        g.text(UiText.t("설정"),108,49,26,g.t.ink,GlassInk.BOLD,GlassInk.LEFT);
        int open=group(editor.screen);
        for(int i=0;i<(editor.diagnostics?5:4);i++){
            Bounds b=side(i);float press=press("settings.side."+i);boolean on=i==open;
            if(on||press>0)g.round(b.x,b.y,b.width,b.height,17,g.fill(g.t.ink,on?.13f:.08f*press));
            icons.app(ICONS[i],b.x+29,b.y+29,.68f,0);
            g.fit(UiText.t(NAMES[i]),b.x+59,b.y+35.5f,19,g.t.ink,on?GlassInk.SEMIBOLD:GlassInk.MEDIUM,GlassInk.LEFT,i==3?136-Math.min(72,g.width(editor.language,15,GlassInk.MEDIUM)):148);
            if(i==3)g.fit(editor.language,b.right()-13,b.y+35,15,g.t.sub,GlassInk.MEDIUM,GlassInk.RIGHT,72);
        }
    }
    /** Group a page belongs to. */
    public static int group(int screen){
        switch(SettingsPageRenderer.glassRoot(screen)){
        case SettingsPageRenderer.PAGE_GROUP:return 1;case SettingsPageRenderer.VEHICLE_SETTINGS:return 2;
        case SettingsPageRenderer.LANGUAGE:return 3;case SettingsPageRenderer.DIAGNOSTICS:return 4;default:return 0;}
    }
    private void header(){
        float x=layout.pane.x+22,right=layout.pane.right()-14;
        if(layout.back.width>0){
            Bounds b=layout.back;float press=press("settings.back"),cx=b.x+19,cy=b.y+b.height/2;
            g.c.drawCircle(cx,cy,19,g.fill(g.t.well,g.t.wellAlpha+.02f+.1f*press));
            g.poly(false,g.stroke(g.t.ink,1,2.8f),cx+3.5f,cy-7.5f,cx-4,cy,cx+3.5f,cy+7.5f);x=b.x+50;
        }
        if(layout.apply.width>0){
            action(layout.apply,"settings.apply",UiText.t(editor.screen==SettingsPageRenderer.GAUGE_RESET?"복원":editor.screen==SettingsPageRenderer.WALLPAPER?"테마 기본값":"적용"),true);right=layout.apply.x-10;
        }
        if(layout.previewButton.width>0){action(layout.previewButton,"settings.preview",UiText.t("미리보기"),false);right=layout.previewButton.x-10;}
        boolean top=layout.back.width<=0;
        g.fit(layout.tiles?UiText.t("테마"):editor.title,x,top?44:40,top?17:20,top?g.t.sub:g.t.ink,GlassInk.SEMIBOLD,GlassInk.LEFT,right-x);
    }
    private void action(Bounds b,String id,String label,boolean main){
        float press=press(id);
        g.round(b.x,b.y,b.width,b.height,b.height/2,main?g.fill(0x0a7aff,1):g.fill(g.t.well,g.t.wellAlpha+.04f));
        if(press>0)g.round(b.x,b.y,b.width,b.height,b.height/2,g.fill(0,.22f*press));
        g.fit(label,b.x+b.width/2,b.y+b.height/2+5.6f,16,main?GlassInk.WHITE:g.t.ink,GlassInk.SEMIBOLD,GlassInk.CENTER,b.width-20);
    }

    // ---- theme pictures
    private final Shader[] walls=new Shader[2];
    private static final int[][] WALL={{0xff0f74b8,0xff101a3c,0xff1f5fe0},{0xff9fd4ff,0xffd9e8ff,0xff8fb4ff}};
    private void tiles(){
        for(int i=0;i<3;i++){
            Bounds b=tile(i);boolean on=i<2&&THEMES[i].equals(theme.id);float press=press("settings.tile."+i);
            if(i<2){
                if(walls[i]==null)walls[i]=new LinearGradient(b.x,b.y,b.right(),b.bottom(),WALL[i],new float[]{0,.55f,1},Shader.TileMode.CLAMP);
                int pane=i==0?0x0a1430:0xffffff;
                g.round(b.x,b.y,b.width,b.height,13,g.shade(walls[i],1));
                g.round(b.x+5,b.y+5,12,70,6,g.fill(0xffffff,i==0?.35f:.6f));g.round(b.x+21,b.y+5,64,70,7,g.fill(pane,.72f));
                for(int k=0;k<3;k++)g.round(b.x+89,b.y+5+k*24,38,22,6,g.fill(pane,.62f));
            }else{
                g.round(b.x,b.y,b.width,b.height,13,g.fill(g.t.well,g.t.wellAlpha));
                for(int k=0;k<4;k++)g.round(b.x+43+k%2*24,b.y+17+k/2*24,21,21,6,g.fill(OTHERS[k],1));
            }
            if(press>0)g.round(b.x,b.y,b.width,b.height,13,g.fill(0,.25f*press));
            if(on)g.round(b.x-3,b.y-3,b.width+6,b.height+6,16,g.stroke(0x3d9bff,1,3.5f));
            g.fit(UiText.t(i==0?"다크 테마":i==1?"라이트 테마":"다른 테마"),b.x+b.width/2,162,15,on?g.t.ink:g.t.sub,on?GlassInk.SEMIBOLD:GlassInk.MEDIUM,GlassInk.CENTER,b.width);
        }
    }
    private static final int[] OTHERS={0xff6b5e,0xffb43c,0x3ccf70,0x5b8cff};

    // ---- rows
    private void rows(){
        Bounds v=layout.viewport;boolean choice=SettingsPageRenderer.choicePage(editor.screen);
        for(int s=0;s<layout.sectionCount;s++){
            int start=editor.sectionStarts.length==0?0:editor.sectionStarts[s],end=s+1<layout.sectionCount?editor.sectionStarts[s+1]:editor.labels.length;
            float top=v.y+layout.sectionBodyTops[s]-layout.pageScrollY,bottom=v.y+layout.sectionBottoms[s]-layout.pageScrollY;
            if(editor.sectionTitles.length>s&&editor.sectionTitles[s].length()>0)
                g.text(UiText.t(editor.sectionTitles[s]),v.x+10,v.y+layout.sectionHeaderTops[s]-layout.pageScrollY+20,15,g.t.sub,GlassInk.SEMIBOLD,GlassInk.LEFT);
            if(end<=start)continue;
            g.round(v.x,top,v.width,bottom-top,20,g.fill(g.t.dark?0xffffff:0xffffff,g.t.dark?.08f:.58f));
            for(int i=start;i<end;i++){
                Bounds b=layout.rowBounds(i);if(b.bottom()<=v.y||b.y>=v.bottom())continue;
                float press=press("settings.row."+i);
                if(press>0)g.round(b.x+4,b.y+3,b.width-8,b.height-6,16,g.fill(g.t.ink,.09f*press));
                if(i>start)g.line(b.x+18,b.y,b.width-36);
                row(i,b,choice);
            }
        }
    }
    private void row(int i,Bounds b,boolean choice){
        float mid=b.y+b.height/2,left=b.x+18,right=b.right()-18;
        boolean on=choice&&(editor.checked!=null?editor.checked[i]:editor.selected==i);
        String value=editor.values.length>i?editor.values[i]:"";
        boolean link=!choice&&editor.switches==null&&editor.actions.length>i&&editor.actions[i]!=0||editor.switches!=null&&editor.switches[i]==null;
        if(editor.switches!=null&&editor.switches[i]!=null){
            boolean set=editor.switches[i].booleanValue();
            g.round(right-52,mid-15.5f,52,31,15.5f,set?g.fill(GlassInk.GREEN,1):g.fill(g.t.well,g.t.wellAlpha+.12f));
            g.c.drawCircle(set?right-15.5f:right-36.5f,mid,13,g.fill(GlassInk.WHITE,1));right-=64;
        }else if(link){g.poly(false,g.stroke(g.t.sub,1,2.6f),right-6.5f,mid-6.5f,right,mid,right-6.5f,mid+6.5f);right-=19;}
        else if(on){g.poly(false,g.stroke(g.t.dark?GlassInk.BLUE:0x0a7aff,1,3.4f),right-17,mid,right-11,mid+6.5f,right,mid-7);right-=28;}
        if(editor.swatches!=null&&i<editor.swatches.length){g.c.drawCircle(right-12,mid,12,g.fill(editor.swatches[i]&0xffffff,1));right-=34;}
        float room=right-left,want=value.length()==0?0:Math.min(room*.55f,g.width(value,17,GlassInk.MEDIUM));
        g.fit(editor.labels[i],left,mid+6.4f,18,g.t.ink,on?GlassInk.SEMIBOLD:GlassInk.MEDIUM,GlassInk.LEFT,room-want-(want>0?12:0));
        if(want>0)g.fit(value,right,mid+6,17,g.t.sub,GlassInk.MEDIUM,GlassInk.RIGHT,want);
    }

    // ---- wallpapers
    private Bitmap[] shown=new Bitmap[0];private BitmapShader[] shaders=new BitmapShader[0];
    private final RectF r=new RectF(0,0,0,0);
    private void wallpapers(){
        if(shown.length!=editor.wallpapers.length){shown=new Bitmap[editor.wallpapers.length];shaders=new BitmapShader[shown.length];}
        for(int n=0;n<layout.count;n++){
            int i=layout.offset+n;Bounds b=layout.wallpaperTile(i);float h=b.height-26;if(h<=0)continue;
            Bitmap image=editor.wallpaperThumbnails[i];
            if(image!=null){
                if(shown[i]!=image){shown[i]=image;shaders[i]=new BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);}
                float k=Math.max(b.width/image.getWidth(),h/image.getHeight());
                Matrix m=new Matrix();m.setScale(k,k);m.postTranslate(b.x+(b.width-image.getWidth()*k)/2,b.y+(h-image.getHeight()*k)/2);shaders[i].setLocalMatrix(m);
                g.round(b.x,b.y,b.width,h,13,g.shade(shaders[i],1));
            }else if(editor.wallpapers[i].color!=null&&g.alpha>.6f){
                g.c.save();r.set(b.x,b.y,b.right(),b.y+h);surface.clipRoundRect(g.c,theme,r,13);g.c.translate(b.x,b.y);
                surface.wallpaperPreview(g.c,editor.wallpapers[i],Math.max(1,(int)Math.ceil(b.width)),Math.max(1,(int)Math.ceil(h)));g.c.restore();
            }else g.round(b.x,b.y,b.width,h,13,g.fill(g.t.well,g.t.wellAlpha));
            float press=press("settings.row."+i);if(press>0)g.round(b.x,b.y,b.width,h,13,g.fill(0,.25f*press));
            boolean on=i==editor.selected;
            if(on){
                g.round(b.x+1.5f,b.y+1.5f,b.width-3,h-3,12,g.stroke(0x3d9bff,1,3));
                g.c.drawCircle(b.right()-17,b.y+17,10.5f,g.fill(0x0a7aff,1));g.poly(false,g.stroke(GlassInk.WHITE,1,2.4f),b.right()-22,b.y+17,b.right()-18.5f,b.y+20.8f,b.right()-12,b.y+13);
            }
            g.fit(UiText.t(editor.labels[i]),b.x+b.width/2,b.y+b.height-7,14.5f,on?g.t.ink:g.t.sub,on?GlassInk.SEMIBOLD:GlassInk.MEDIUM,GlassInk.CENTER,b.width-6);
        }
    }
}
