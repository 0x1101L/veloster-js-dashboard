package com.veloster.dashboard.view;

import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.view.DashboardPage.Bounds;
import com.veloster.dashboard.view.glass.GlassSettings;
import com.veloster.dashboard.theme.ThemeSpec;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlActionRouter;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.view.widget.WidgetAssetLoader;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import android.graphics.Paint;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;

/** Settings and selection pages share the same grouped rows and content geometry. */
public final class SettingsPageRenderer {
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private ThemeSpec theme=ThemeSpec.original();
    private final com.veloster.dashboard.theme.ThemeSurface surface;
    private final com.veloster.dashboard.theme.ThemeSurface wallpaperSurface=new com.veloster.dashboard.theme.ThemeSurface();
    public SettingsPageRenderer(){this(new com.veloster.dashboard.theme.ThemeSurface());}
    SettingsPageRenderer(com.veloster.dashboard.theme.ThemeSurface surface){this.surface=surface;}
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);

    public static final int LANGUAGE=0,THEME=1,SHIFT_TARGET=2,MEDIA_BAR=3,PAGE_MENU=4,MENU_POSITION=5,VEHICLE_SETTINGS=40;
    public static final int PEDAL_BAR=6,BRAKE_BAR=7,F1_ORDER=8,UI_GROUP=9,F1_GROUP=10,THEME_PREVIEW=11,MENU_STYLE=12,MEDIA_NOTICES=13,MEDIA_BUTTONS=29,MEDIA_BUTTON_STYLE=30,PAGE_GROUP=31,THEME_SETTINGS=32,MENU_SHAPE=33;
    public static final int OVERVIEW_GROUP=36,OVERVIEW_SIGNALS=37,OVERVIEW_ORDER=38,OVERVIEW_RESET=39;
    public static final int OVERVIEW_MIGRATE=41;
    public static final int REDUCE_MOTION=42,SHORTCUT_KEY=43;
    private com.veloster.dashboard.engine.canvas.core.WidgetInteractionController interactionController;
    private long interactionNowMs;
    public void setInteractionContext(com.veloster.dashboard.engine.canvas.core.WidgetInteractionController controller,long nowMs){interactionController=controller;interactionNowMs=nowMs;widgetBridge.setInteractionContext(controller,nowMs);}
    public static final int WALLPAPER=14,DIAGNOSTICS=15,MENU_DOCK=16;
    static final int LIQUID_GLASS=17,LIQUID_GLASS_TRANSPARENCY=18,LIQUID_GLASS_BLUR=19,LIQUID_GLASS_HIGHLIGHT=27;
    static final int ACCENT_PALETTE=28;
    static final int WALLPAPER_COLUMNS=3;
    public static final int GAUGE_MENU=20,GAUGE_SIGNAL=21,GAUGE_STYLE=22,GAUGE_SWAP=23,GAUGE_RESET=24;
    public static final int GRAPH_SIGNAL=25,TRANSMISSION=26;
    private static final int TITLE_TEXT_SIZE=22,ROW_TEXT_SIZE=18,HEADER_ACTION_TEXT_SIZE=16;
    private static final int ITEM_HORIZONTAL_INSET=12;
    private static final int HEADER_ACTION_INSET=12;
    private static final int GROUP_INSET=0;
    /** Group page of the Glass Dock settings that a page belongs to. */
    public static int glassRoot(int screen){
        switch(screen){
        case PAGE_GROUP:case PAGE_MENU:case F1_GROUP:case SHIFT_TARGET:case PEDAL_BAR:case BRAKE_BAR:case F1_ORDER:
        case OVERVIEW_GROUP:case OVERVIEW_SIGNALS:case OVERVIEW_ORDER:case OVERVIEW_MIGRATE:return PAGE_GROUP;
        case VEHICLE_SETTINGS:case TRANSMISSION:case SHORTCUT_KEY:return VEHICLE_SETTINGS;case LANGUAGE:case DIAGNOSTICS:return screen;default:return UI_GROUP;}
    }
    static final int[] GLASS_GROUPS={UI_GROUP,PAGE_GROUP,VEHICLE_SETTINGS,LANGUAGE,DIAGNOSTICS};
    /** Hits beside the rows: a group of the list and a theme picture. */
    static final int SIDE_HIT=-20,TILE_HIT=-30;
    public static boolean choicePage(int screen){return screen==REDUCE_MOTION||screen==SHORTCUT_KEY||screen>=0&&screen<=8||screen==MENU_STYLE||screen==MENU_SHAPE||screen==MEDIA_NOTICES||screen==MEDIA_BUTTONS||screen==MEDIA_BUTTON_STYLE||screen==OVERVIEW_SIGNALS||screen==OVERVIEW_MIGRATE||screen==MENU_DOCK||screen==LIQUID_GLASS_TRANSPARENCY||screen==LIQUID_GLASS_BLUR||screen==LIQUID_GLASS_HIGHLIGHT||screen==ACCENT_PALETTE||screen>=GAUGE_SIGNAL&&screen<=GAUGE_SWAP||screen==GRAPH_SIGNAL||screen==TRANSMISSION;}
    private static boolean applyPage(int screen){return choicePage(screen)||screen==GAUGE_RESET;}
    /** Stable page identifiers are independent of translated titles and positions. */
    private static String pageId(int screen){
        switch(screen){
        case REDUCE_MOTION:return "reduce_motion";case SHORTCUT_KEY:return "shortcut_key";case -1:return "root";case LANGUAGE:return "language";case THEME:return "theme";case SHIFT_TARGET:return "shift_target";
        case MEDIA_BAR:return "media_bar";case PAGE_MENU:return "page_menu";case MENU_POSITION:return "menu_position";
        case PEDAL_BAR:return "pedal_bar";case BRAKE_BAR:return "brake_bar";case F1_ORDER:return "f1_order";
        case UI_GROUP:return "ui";case F1_GROUP:return "f1";case THEME_PREVIEW:return "theme_preview";case MENU_STYLE:return "menu_style";case MEDIA_NOTICES:return "media_notices";
        case WALLPAPER:return "wallpaper";case DIAGNOSTICS:return "diagnostics";case MENU_DOCK:return "menu_dock";
        case LIQUID_GLASS:return "liquid_glass";case LIQUID_GLASS_TRANSPARENCY:return "glass_transparency";
        case LIQUID_GLASS_BLUR:return "glass_blur";case LIQUID_GLASS_HIGHLIGHT:return "glass_highlight";
        case ACCENT_PALETTE:return "accent_palette";case MEDIA_BUTTONS:return "media_buttons";case MEDIA_BUTTON_STYLE:return "media_button_style";
        case PAGE_GROUP:return "pages";case THEME_SETTINGS:return "theme_settings";case MENU_SHAPE:return "menu_shape";
        case OVERVIEW_GROUP:return "overview";case OVERVIEW_SIGNALS:return "overview_signals";case OVERVIEW_ORDER:return "overview_order";
        case OVERVIEW_MIGRATE:return "overview_migrate";
        case OVERVIEW_RESET:return "overview_reset";case VEHICLE_SETTINGS:return "vehicle";case GAUGE_MENU:return "gauge";
        case GAUGE_SIGNAL:return "gauge_signal";case GAUGE_STYLE:return "gauge_style";case GAUGE_SWAP:return "gauge_swap";
        case GAUGE_RESET:return "gauge_reset";case GRAPH_SIGNAL:return "graph_signal";case TRANSMISSION:return "transmission";
        default:throw new IllegalArgumentException("unknown settings page");
        }
    }
    public static final class Editor {
        public interface Preview {void draw(Canvas canvas,int width,int height);void tap(float x,float y,int width,int height);}
        public int screen=-1,parent=-1,selected;public boolean[] checked;
        /** The Glass Dock design: two panes, and switches that act at once. A null entry is an ordinary row. */
        public boolean glass,diagnostics;public String language="";public Boolean[] switches;
        float pageScrollY=Float.NaN;
        public Preview preview;
        public ThemeSpec.Wallpaper[] wallpapers=new ThemeSpec.Wallpaper[0];
        public Bitmap[] wallpaperThumbnails=new Bitmap[0];
        boolean[] wallpaperThumbnailTried=new boolean[0];
        public int[] swatches;
        public String title="",message="";public String[] labels=new String[0],values=new String[0];public int[] actions=new int[0];
        String[] rowIds=new String[0];
        public int[] sectionStarts={0};public String[] sectionTitles={""},sectionIds={""};
        public void page(int id,int parent,String title,String[] labels,String[] values,int[] actions){
            this.screen=id;this.parent=parent;this.title=title;this.labels=labels;this.values=values;this.actions=actions;pageScrollY=Float.NaN;checked=null;switches=null;message="";preview=null;
            rowIds=new String[0];
            sectionStarts=new int[]{0};sectionTitles=new String[]{""};sectionIds=new String[]{""};
            wallpapers=new ThemeSpec.Wallpaper[0];wallpaperThumbnails=new Bitmap[0];wallpaperThumbnailTried=new boolean[0];swatches=null;
        }
        void sections(int[] starts,String[] titles,String[] ids){sectionStarts=starts.clone();sectionTitles=titles.clone();sectionIds=ids.clone();}
        void root(String language,boolean js){root(language,js,true);}
        void root(String language,boolean js,boolean diagnosticsEnabled){
            if(js&&diagnosticsEnabled)page(-1,-1,UiText.t("설정"),UiText.list(new String[]{"UI 설정","페이지 설정","차량 설정","언어","진단"}),
                new String[]{"","","",language,""},new int[]{UI_GROUP,PAGE_GROUP,VEHICLE_SETTINGS,LANGUAGE,DIAGNOSTICS});
            else if(js)page(-1,-1,UiText.t("설정"),UiText.list(new String[]{"UI 설정","페이지 설정","차량 설정","언어"}),
                new String[]{"","","",language},new int[]{UI_GROUP,PAGE_GROUP,VEHICLE_SETTINGS,LANGUAGE});
            else page(-1,-1,UiText.t("설정"),UiText.list(new String[]{"UI 설정","페이지 설정","언어"}),
                new String[]{"","",language},new int[]{UI_GROUP,PAGE_GROUP,LANGUAGE});
            if(js&&diagnosticsEnabled)rowIds=new String[]{"ui","pages","vehicle","language","diagnostics"};
            else if(js)rowIds=new String[]{"ui","pages","vehicle","language"};
            else rowIds=new String[]{"ui","pages","language"};
        }
        void wallpaperPage(ThemeSpec.Wallpaper[] items,int selected,int parent){
            page(WALLPAPER,parent,UiText.t("배경화면"),new String[items.length],new String[0],new int[0]);
            wallpapers=items;this.selected=selected;
            wallpaperThumbnails=new Bitmap[items.length];wallpaperThumbnailTried=new boolean[items.length];
            for(int i=0;i<items.length;i++)labels[i]=items[i].name;
        }
        void swatchPage(String title,String[] labels,int[] colors,int selected,int parent){
            page(ACCENT_PALETTE,parent,title,labels,new String[0],new int[0]);
            this.selected=selected;swatches=colors.clone();
        }
    }
    /** One page-level scroll viewport containing one or more independent list groups. */
    public static final class Layout {
        public final Bounds area,back,apply,previewButton,preview,viewport;
        /** Pane of the Glass Dock design; null in the shared design. */
        public final Bounds pane;public final boolean tiles;
        public final int gap,offset,count,rowPad,sectionCount,columns;
        final float tileGap,tileWidth,tileHeight;
        public final float rowHeight,firstRowY,pageScrollY,maxPageScroll,contentHeight;
        public final float[] rowTops,sectionHeaderTops,sectionBodyTops,sectionBottoms;
        public final boolean wallpaperGrid;
        public Layout(ThemeSpec theme,DashboardPage.Content content,Editor editor){
            boolean glass=editor.glass;int screen=editor.screen;
            // Editors of a gauge or graph card and the theme preview use the whole width.
            boolean wide=glass&&(editor.preview!=null||screen>=GAUGE_MENU&&screen<=GRAPH_SIGNAL);
            pane=!glass?null:wide?new Bounds(88,7,705,466):new Bounds(333,7,460,466);
            tiles=glass&&screen==UI_GROUP;
            area=glass?new Bounds(pane.x+12,pane.y+7,pane.width-24,pane.height-19):content.padded(theme).inset(GROUP_INSET);
            gap=glass?12:theme.layoutSpacing().gap;
            rowPad=ITEM_HORIZONTAL_INSET;
            float header=40;
            float button=Math.min(area.width*.23f,96+2*HEADER_ACTION_INSET);
            if(glass){
                boolean root=screen==UI_GROUP||screen==PAGE_GROUP||screen==VEHICLE_SETTINGS||screen==LANGUAGE;
                boolean act=applyPage(screen)||screen==WALLPAPER;float w=screen==WALLPAPER?118:88;
                back=new Bounds(area.x+2,area.y,root?0:88,header);
                apply=new Bounds(area.right()-(act?w:0),area.y+1,act?w:0,38);
                previewButton=new Bounds(apply.x-(screen==THEME?106:0),area.y+1,screen==THEME?96:0,38);
            }else{
            back=new Bounds(area.x,area.y,button,header);
            apply=new Bounds(area.right()-button,area.y,button,header);
            previewButton=new Bounds(apply.x-button-theme.layoutSpacing().gap,area.y,button,header);
            }
            float top=tiles?180:back.bottom()+gap+(editor.screen==F1_ORDER||editor.screen==OVERVIEW_ORDER||editor.preview!=null&&!glass?24:0);
            float message=editor.message.length()>0?24:0;
            viewport=new Bounds(area.x,top,area.width,Math.max(0,area.bottom()-top-message));
            preview=new Bounds(area.x,top,(int)area.width,(int)Math.max(0,area.bottom()-top));
            wallpaperGrid=editor.screen==WALLPAPER;
            columns=wallpaperGrid?WALLPAPER_COLUMNS:1;
            sectionCount=wallpaperGrid||editor.sectionStarts.length==0?1:editor.sectionStarts.length;
            rowTops=new float[editor.labels.length];
            sectionHeaderTops=new float[sectionCount];sectionBodyTops=new float[sectionCount];sectionBottoms=new float[sectionCount];
            int rows=(editor.labels.length+columns-1)/columns;
            if(wallpaperGrid){
                tileGap=Math.max(8,Math.min(16,gap));
                tileWidth=Math.max(1,(viewport.width-(columns-1)*tileGap)/columns);
                tileHeight=26+Math.max(1,Math.min(tileWidth*.56f,128));
                rowHeight=tileHeight+tileGap;
                sectionHeaderTops[0]=0;sectionBodyTops[0]=0;
                for(int i=0;i<rows;i++)rowTops[i]=i*rowHeight;
                sectionBottoms[0]=Math.max(0,rows*rowHeight-tileGap);
                contentHeight=sectionBottoms[0];
            }else{
                tileGap=tileWidth=tileHeight=0;
                rowHeight=glass?56.2f:44;
                float cursor=0;
                for(int s=0;s<sectionCount;s++){
                    int start=editor.sectionStarts.length==0?0:editor.sectionStarts[s];
                    int end=s+1<sectionCount?editor.sectionStarts[s+1]:editor.labels.length;
                    if(s>0)cursor+=gap;
                    sectionHeaderTops[s]=cursor;
                    boolean hasTitle=editor.sectionTitles.length>s&&editor.sectionTitles[s].length()>0;
                    if(hasTitle)cursor+=28;
                    sectionBodyTops[s]=cursor;
                    for(int i=start;i<end&&i<rowTops.length;i++)rowTops[i]=cursor+(i-start)*rowHeight;
                    cursor+=(end-start)*rowHeight;
                    sectionBottoms[s]=cursor;
                }
                contentHeight=cursor;
            }
            maxPageScroll=viewport.height>0?Math.max(0,contentHeight-viewport.height):0;
            float selectedTop=editor.selected>=0&&editor.selected<editor.labels.length
                    ?(wallpaperGrid?(editor.selected/columns)*rowHeight:rowTops[editor.selected]):0;
            float initial=(wallpaperGrid||choicePage(editor.screen))&&editor.selected>=0
                    ?selectedTop+rowHeight*.5f-viewport.height*.5f:0;
            pageScrollY=clampScroll(Float.isNaN(editor.pageScrollY)?initial:editor.pageScrollY);
            int firstRow=wallpaperGrid?(int)(pageScrollY/rowHeight):0;
            offset=firstRow*columns;
            firstRowY=viewport.y+(wallpaperGrid?firstRow*rowHeight:0)-pageScrollY;
            int visibleRows=(int)Math.ceil((pageScrollY+viewport.height)/rowHeight)-firstRow;
            count=wallpaperGrid?Math.max(0,Math.min(editor.labels.length-offset,visibleRows*columns)):editor.labels.length;
        }
        public int hit(Editor editor,float x,float y){
            if(back.contains(x,y))return -2;
            if(pane!=null){
                if(pane.x>300)for(int i=0;i<(editor.diagnostics?5:4);i++)if(GlassSettings.side(i).contains(x,y))return SIDE_HIT-i;
                if(tiles)for(int i=0;i<3;i++)if(GlassSettings.tile(i).contains(x,y))return TILE_HIT-i;
            }
            if(editor.screen==WALLPAPER&&apply.contains(x,y))return -8;
            if(applyPage(editor.screen)&&apply.contains(x,y))return -3;
            if(editor.screen==THEME&&previewButton.contains(x,y))return -6;
            if(editor.preview!=null)return preview.contains(x,y)?-7:-1;
            if(!viewport.contains(x,y))return -1;
            float pageY=y-viewport.y+pageScrollY;
            if(editor.screen==WALLPAPER){
                int gridRow=(int)(pageY/rowHeight),column=(int)((x-viewport.x)/(tileWidth+tileGap));
                int index=gridRow*columns+column;
                return column>=0&&column<columns&&index<editor.labels.length&&wallpaperTile(index).contains(x,y)?index:-1;
            }
            for(int i=0;i<rowTops.length;i++)if(pageY>=rowTops[i]&&pageY<rowTops[i]+rowHeight)return i;
            return -1;
        }
        public Bounds wallpaperTile(int index){
            int column=index%WALLPAPER_COLUMNS,row=index/WALLPAPER_COLUMNS;
            return new Bounds(viewport.x+column*(tileWidth+tileGap),viewport.y+row*rowHeight-pageScrollY,tileWidth,tileHeight);
        }
        public Bounds rowBounds(int index){return new Bounds(viewport.x,viewport.y+rowTops[index]-pageScrollY,viewport.width,rowHeight);}
        private float clampScroll(float position){return Math.max(0,Math.min(maxPageScroll,position));}
        boolean scrollPageBy(Editor editor,float delta){
            float next=clampScroll(pageScrollY+delta);
            if(next==pageScrollY)return false;
            editor.pageScrollY=next;
            return true;
        }
        /** Dispatch an existing settings hit without changing its precedence or result. */
        public boolean dispatch(Editor editor,float x,float y,ControlActionRouter.Listener listener){
            int result=hit(editor,x,y);
            if(result==-1||listener==null)return false;
            return ControlActionRouter.activate(new ControlWidget(x,y,1,1,"",Integer.toString(result),true,false),x,y,listener);
        }
        public void tapPreview(Editor editor,float x,float y){
            editor.preview.tap(x-preview.x,y-preview.y,(int)preview.width,(int)preview.height);
        }
    }
    public void draw(Canvas c,ThemeSpec theme,ThemeResources resources,Editor editor,DashboardPage.Content content){
        this.theme=theme;
        Layout l=new Layout(theme,content,editor);
        String page="settings."+pageId(editor.screen);
        float pad=HEADER_ACTION_INSET;
        String backLabel="‹ "+UiText.t("돌아가기");
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
            Bounds backBox=headerActionBox(l.back,resources,page+".back",backLabel,HEADER_ACTION_TEXT_SIZE,false);
            drawHeaderAction(c,resources,backBox,page+".back",backLabel,HEADER_ACTION_TEXT_SIZE,"settings.back");
            Bounds applyBox=null;
            if(applyPage(editor.screen)){
                String label=UiText.t(editor.screen==GAUGE_RESET?"복원":"적용");
                applyBox=headerActionBox(l.apply,resources,page+".apply",label,ROW_TEXT_SIZE,true);
                drawHeaderAction(c,resources,applyBox,page+".apply",label,ROW_TEXT_SIZE,"settings.apply");
            }else if(editor.screen==WALLPAPER){
                String label=UiText.t("테마 기본값");
                applyBox=headerActionBox(l.apply,resources,page+".default",label,HEADER_ACTION_TEXT_SIZE,true);
                drawHeaderAction(c,resources,applyBox,page+".default",label,HEADER_ACTION_TEXT_SIZE,"settings.apply");
            }
            Bounds previewBox=null;
            if(editor.screen==THEME){
                String label=UiText.t("미리보기");
                previewBox=headerActionBox(l.previewButton,resources,page+".preview",label,HEADER_ACTION_TEXT_SIZE,true);
                drawHeaderAction(c,resources,previewBox,page+".preview",label,HEADER_ACTION_TEXT_SIZE,"settings.preview");
            }
            float titleLeft=backBox.right()+theme.layoutSpacing().gap;
            float titleRight=previewBox!=null?previewBox.x-theme.layoutSpacing().gap:applyBox!=null?applyBox.x-theme.layoutSpacing().gap:l.area.right();
            float titleBaseline=elementBaseline(l.back,resources,page+".title",TITLE_TEXT_SIZE);
            element(c,resources,page+".title",editor.title,titleLeft,titleBaseline,TITLE_TEXT_SIZE,Math.max(1,titleRight-titleLeft),theme.textPrimary);
        }else{
        float backBaseline=elementBaseline(l.back,resources,page+".back",HEADER_ACTION_TEXT_SIZE);
        element(c,resources,page+".back",backLabel,l.back.x+pad,backBaseline,HEADER_ACTION_TEXT_SIZE,Float.MAX_VALUE,theme.accent);
        float titleLeft=l.back.right()+theme.layoutSpacing().gap;
        float titleRight=editor.screen==THEME?l.previewButton.x:
            (applyPage(editor.screen)||editor.screen==WALLPAPER)?l.apply.x:l.area.right();
        float titleBaseline=elementBaseline(l.back,resources,page+".title",TITLE_TEXT_SIZE);
        element(c,resources,page+".title",editor.title,titleLeft,titleBaseline,TITLE_TEXT_SIZE,Math.max(1,titleRight-titleLeft),theme.textPrimary);
        if(applyPage(editor.screen)){
            String applyLabel=UiText.t(editor.screen==GAUGE_RESET?"복원":"적용");
            element(c,resources,page+".apply",applyLabel,l.apply.x+pad,elementBaseline(l.apply,resources,page+".apply",ROW_TEXT_SIZE),ROW_TEXT_SIZE,Float.MAX_VALUE,theme.accent);
        }
        if(editor.screen==WALLPAPER){String label=UiText.t("테마 기본값");element(c,resources,page+".default",label,l.apply.x+pad,elementBaseline(l.apply,resources,page+".default",HEADER_ACTION_TEXT_SIZE),HEADER_ACTION_TEXT_SIZE,Float.MAX_VALUE,theme.accent);}
        if(editor.screen==THEME){String label=UiText.t("미리보기");element(c,resources,page+".preview",label,l.previewButton.x+pad,elementBaseline(l.previewButton,resources,page+".preview",HEADER_ACTION_TEXT_SIZE),HEADER_ACTION_TEXT_SIZE,Float.MAX_VALUE,theme.accent);}
        }
        if(editor.preview!=null){
            element(c,resources,page+".preview_note",UiText.t("예시 데이터"),l.preview.x+pad,l.preview.y-6,14,Float.MAX_VALUE,theme.textSecondary);
            c.save();c.clipRect(l.preview.x,l.preview.y,l.preview.right(),l.preview.bottom());
            c.translate(l.preview.x,l.preview.y);editor.preview.draw(c,(int)l.preview.width,(int)l.preview.height);c.restore();
            return;
        }
        if(editor.screen==WALLPAPER){
            c.save();c.clipRect(l.viewport.x,l.viewport.y,l.viewport.right(),l.viewport.bottom());
            drawWallpapers(c,resources,editor,l);c.restore();
            return;
        }
        if(editor.rowIds.length!=editor.labels.length)throw new IllegalStateException("settings row IDs must match labels: "+page);
        if(editor.screen==F1_ORDER)element(c,resources,page+".hint",UiText.t("왼쪽 → 오른쪽"),l.viewport.x+l.rowPad,l.viewport.y-6,14,Float.MAX_VALUE,theme.textSecondary);
        if(editor.screen==OVERVIEW_ORDER)element(c,resources,page+".hint",UiText.t("카드를 누르면 한 칸 위로 이동"),l.viewport.x+l.rowPad,l.viewport.y-6,14,Float.MAX_VALUE,theme.textSecondary);
        c.save();c.clipRect(l.viewport.x,l.viewport.y,l.viewport.right(),l.viewport.bottom());
        for(int section=0;section<l.sectionCount;section++){
            int start=editor.sectionStarts.length==0?0:editor.sectionStarts[section];
            int end=section+1<l.sectionCount?editor.sectionStarts[section+1]:editor.labels.length;
            float headerTop=l.viewport.y+l.sectionHeaderTops[section]-l.pageScrollY;
            float bodyTop=l.viewport.y+l.sectionBodyTops[section]-l.pageScrollY;
            float bodyBottom=l.viewport.y+l.sectionBottoms[section]-l.pageScrollY;
            if(editor.sectionTitles.length>section&&editor.sectionTitles[section].length()>0)
                element(c,resources,page+".section."+editor.sectionIds[section],UiText.t(editor.sectionTitles[section]),l.viewport.x+l.rowPad,headerTop+19,15,Float.MAX_VALUE,theme.textSecondary);
            if(end>start){
                if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
                    widgetBridge.updateBackdrop(resources,theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP,0,0,1);
                    widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).drawBox(c,new BoxWidget(l.viewport.x,bodyTop,l.viewport.width,Math.max(0,bodyBottom-bodyTop)),widgetBridge.boxStyle(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP,theme.panel,theme.stroke,-1,1),widgetBridge.paint());
                }else surface.settingsGroup(c,theme,l.viewport.x,bodyTop,l.viewport.width,bodyBottom-bodyTop);
            }
            for(int index=start;index<end;index++){
                float top=l.viewport.y+l.rowTops[index]-l.pageScrollY;
                if(top+l.rowHeight<=l.viewport.y||top>=l.viewport.bottom())continue;
                if(index>start){paint.setColor(theme.stroke);paint.setStrokeWidth(1);c.drawLine(l.viewport.x+l.rowPad,top,l.viewport.right()-l.rowPad,top,paint);}
            int rowSave=-1;
            Bounds rb=l.rowBounds(index);
            com.veloster.dashboard.engine.canvas.core.InteractionFeedback rowFeedback=interactionController==null?com.veloster.dashboard.engine.canvas.core.InteractionFeedback.NONE:interactionController.feedbackFor("settings.row."+index,interactionNowMs);
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
                rowSave=widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).beginInteraction(c,rb.x,rb.y,rb.width,rb.height,rowFeedback);
            }
            String value=editor.values.length>index?editor.values[index]:"";
            if(choicePage(editor.screen))value=editor.checked!=null?(editor.checked[index]?"✓":""):(editor.selected==index?"✓":"");
            boolean arrowSlot=!choicePage(editor.screen)&&editor.screen!=GAUGE_RESET||editor.screen==VEHICLE_SETTINGS;
            boolean showChevron=arrowSlot&&(editor.screen!=VEHICLE_SETTINGS||editor.actions.length<=index||editor.actions[index]!=0);
            String rowId=page+".row."+editor.rowIds[index];
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
                boolean multiple=editor.checked!=null;
                boolean chosen=choicePage(editor.screen)&&(multiple?editor.checked[index]:editor.selected==index);
                if(chosen)selectedRow(c,rb,index==start,index==end-1,multiple&&index>start&&editor.checked[index-1],multiple&&index+1<end&&editor.checked[index+1]);
                else widgetControl(c,rb,"",rowId,false);
            }
            if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)&&rowFeedback.active&&rowFeedback.press>0){
                int pressTint=com.veloster.dashboard.engine.canvas.material.MaterialSurfaceTokens.scaleAlpha(theme.accent,0.14f*rowFeedback.press);
                widgetBridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(rb.x,rb.y,rb.width,rb.height),com.veloster.dashboard.engine.canvas.style.WidgetStyle.of(pressTint,0,0,0,0),widgetBridge.paint());
            }
            row(c,theme,resources,rowId,editor.labels[index],value,l,top,showChevron,arrowSlot);
            if(editor.swatches!=null&&index<editor.swatches.length){
                float cx=l.viewport.right()-l.rowPad-16,cy=top+l.rowHeight*.5f,radius=Math.min(12,l.rowHeight*.25f);
                paint.setColor(editor.swatches[index]);paint.setStyle(Paint.Style.FILL);c.drawCircle(cx,cy,radius,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(index==editor.selected?3:1);
                paint.setColor(index==editor.selected?theme.accent:theme.stroke);c.drawCircle(cx,cy,radius+2,paint);paint.setStyle(Paint.Style.FILL);
            }
            if(rowSave>=0)widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).endInteraction(c,rowSave);
            }
        }
        c.restore();
        if(editor.message.length()>0)element(c,resources,page+".message",editor.message,l.viewport.x+pad,l.viewport.bottom()+19,16,l.viewport.width-2*pad,theme.critical);
    }
    private Bounds headerActionBox(Bounds slot,ThemeResources resources,String elementId,String label,int baseSize,boolean alignRight){
        boolean bold=theme.textElementBold(elementId,"settings");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(elementId,"settings"));
        paint.setTextSize(theme.textElementSize(elementId,baseSize,"settings"));
        float w=Math.min(slot.width,Math.max(72f,paint.measureText(label)+2f*HEADER_ACTION_INSET));
        float h=Math.min(32f,slot.height);
        float x=alignRight?slot.right()-w:slot.x;
        return new Bounds(x,slot.y+(slot.height-h)*.5f,w,h);
    }
    private void drawHeaderAction(Canvas c,ThemeResources resources,Bounds box,String elementId,String label,int baseSize,String interactionKey){
        widgetBridge.updateBackdrop(resources,theme,ThemeSpec.SurfaceRole.CONTROL_BUTTON,0,0,1);
        com.veloster.dashboard.engine.canvas.style.WidgetStyle style=widgetBridge.boxStyle(theme,ThemeSpec.SurfaceRole.CONTROL_BUTTON,theme.navigationFill(false),theme.stroke,-1,1);
        widgetBridge.drawBoxInteractive(c,theme,ThemeSpec.SurfaceRole.CONTROL_BUTTON,new BoxWidget(box.x,box.y,box.width,box.height),style,interactionKey);
        boolean bold=theme.textElementBold(elementId,"settings");
        paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(elementId,"settings"));
        paint.setTextSize(theme.textElementSize(elementId,baseSize,"settings"));
        float availW=Math.max(1f,box.width-2f*HEADER_ACTION_INSET);
        float measured=paint.measureText(label);
        if(measured>availW){paint.setTextSize(paint.getTextSize()*availW/measured);measured=paint.measureText(label);}
        Paint.FontMetrics metrics=paint.getFontMetrics();
        float textX=box.x+(box.width-measured)*.5f;
        float baseline=box.y+box.height*.5f-(metrics.ascent+metrics.descent)*.5f;
        element(c,resources,elementId,label,textX,baseline,baseSize,availW,theme.accent);
    }
    private void widgetControl(Canvas c,Bounds b,String label,String id,boolean selected){
        if(b.width<=0||b.height<=0)return;
        widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).drawControl(c,new ControlWidget(b.x,b.y,b.width,b.height,label,id,true,false,selected),widgetBridge.settingsRowControlStyle(theme,selected,Math.min(10f,theme.materialFor(ThemeSpec.SurfaceRole.SETTINGS_GROUP).radius),14),widgetBridge.paint());
    }
    /** Neighbouring checked rows read as one block, and the group's cut corners stay cut. */
    private void selectedRow(Canvas c,Bounds b,boolean first,boolean last,boolean joinsAbove,boolean joinsBelow){
        if(b.width<=0||b.height<=0)return;
        com.veloster.dashboard.engine.canvas.style.WidgetStyle group=widgetBridge.boxStyle(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP,theme.panel,theme.stroke,-1,1);
        com.veloster.dashboard.engine.canvas.style.CornerShape shape=group.cornerShape;
        boolean cut=shape==com.veloster.dashboard.engine.canvas.style.CornerShape.CHAMFER_4||shape==com.veloster.dashboard.engine.canvas.style.CornerShape.CHAMFER_DIAG;
        float radius=cut?group.cornerRadius:Math.min(10f,theme.materialFor(ThemeSpec.SurfaceRole.SETTINGS_GROUP).radius);
        float top=!cut&&joinsAbove?radius:0,bottom=!cut&&joinsBelow?radius:0;
        com.veloster.dashboard.engine.canvas.style.WidgetStyle fill=com.veloster.dashboard.engine.canvas.style.WidgetStyle.of(theme.settingsRowFill(true),0,0,radius,0);
        if(cut)fill=fill.withCornerShape(shape).withCornerMask(group.effectiveCornerMask()&((first?3:0)|(last?12:0)));
        int save=c.save();c.clipRect(b.x,b.y,b.right(),b.bottom());
        widgetBridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(b.x,b.y-top,b.width,b.height+top+bottom),fill,widgetBridge.paint());
        c.restoreToCount(save);
    }
    private void drawWallpapers(Canvas c,ThemeResources resources,Editor editor,Layout layout){
        for(int i=0;i<layout.count;i++){
            int index=layout.offset+i;
            Bounds tile=layout.wallpaperTile(index);
            Bitmap thumbnail=editor.wallpaperThumbnails[index];
            float imageHeight=tile.height-26;
            if(thumbnail!=null&&imageHeight>0&&WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
                WidgetAssetLoader.LoadedImage image=WidgetAssetLoader.fromBitmap(thumbnail,false,0);
                widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).drawImage(c,new ImageWidget(image.bitmap,tile.x,tile.y,tile.width,imageHeight,image.status),ImageStyle.of(theme.panelRaised,0x5510151c,8,ImageStyle.Fit.COVER),widgetBridge.paint());
            }else if(thumbnail!=null&&imageHeight>0){
                float scale=Math.max(tile.width/thumbnail.getWidth(),imageHeight/thumbnail.getHeight());
                float dx=(tile.width-thumbnail.getWidth()*scale)/2,dy=(imageHeight-thumbnail.getHeight()*scale)/2;
                c.save();
                surface.clipRoundRect(c,theme,new android.graphics.RectF(tile.x,tile.y,tile.right(),tile.y+imageHeight),8);
                paint.setColor(0xffffffff);
                c.drawBitmap(thumbnail,null,new android.graphics.RectF(tile.x+dx,tile.y+dy,tile.right()-dx,tile.y+imageHeight-dy),paint);
                c.restore();
            }
            else if(editor.wallpapers[index].color!=null&&imageHeight>0){
                c.save();
                surface.clipRoundRect(c,theme,new android.graphics.RectF(tile.x,tile.y,tile.right(),tile.y+imageHeight),8);
                c.translate(tile.x,tile.y);
                wallpaperSurface.wallpaperPreview(c,editor.wallpapers[index],Math.max(1,(int)tile.width),Math.max(1,(int)imageHeight));
                c.restore();
            }else{
                paint.setColor(theme.panelRaised);
                surface.roundRect(c,theme,new android.graphics.RectF(tile.x,tile.y,tile.right(),tile.y+tile.height-26),8,8,paint);
            }
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(index==editor.selected?3:1);
            paint.setColor(index==editor.selected?theme.accent:theme.stroke);
            surface.roundRect(c,theme,new android.graphics.RectF(tile.x,tile.y,tile.right(),tile.y+tile.height-26),8,8,paint);
            paint.setStyle(Paint.Style.FILL);
            String wallpaperId=wallpaperElementId(editor.wallpapers[index].id);
            wallpaperElement(c,resources,wallpaperId+".title",UiText.t(editor.labels[index]),tile.x+4,tile.y+tile.height-5,15,tile.width-8,theme.textPrimary);
            if(index==editor.selected){
                float x=tile.right()-22,y=tile.y+(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)?20:6);
                paint.setColor(theme.accent);c.drawCircle(x,y,11,paint);
                wallpaperElement(c,resources,wallpaperId+".selected","✓",x-6,y+6,14,Float.MAX_VALUE,WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)?MediaBar.onAccent(theme.accent):0xffffffff);
            }
        }
    }
    /** Catalog IDs can contain paths or punctuation; encode them without collisions. */
    private static String wallpaperElementId(String id){
        try{
            byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(id.getBytes("UTF-8"));
            StringBuilder result=new StringBuilder("settings.wallpaper.item.w_");
            for(byte value:digest)result.append(String.format(java.util.Locale.US,"%02x",value&255));
            return result.toString();
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
        catch(java.io.UnsupportedEncodingException e){throw new IllegalStateException(e);}
    }
    public static String menuPositionLabel(int position){
        return UiText.t(position==ThemeSpec.MENU_TOP?"상단":position==ThemeSpec.MENU_LEFT?"왼쪽":"테마 기본값");
    }

    public void draw(Canvas canvas,ThemeSpec theme,ThemeResources resources,String language,boolean js,DashboardPage.Content content){
        Editor editor=new Editor();
        editor.root(language,js);
        draw(canvas,theme,resources,editor,content);
    }

    private void row(Canvas c,ThemeSpec t,ThemeResources r,String id,String label,String value,Layout l,float top,boolean chevron,boolean reserveChevron){
        float x=l.viewport.x+l.rowPad,y=top+l.rowHeight*.65f,right=l.viewport.right()-l.rowPad;
        float split=l.viewport.atX(.54f);
        element(c,r,id+".title",label,x,y,ROW_TEXT_SIZE,Math.max(1,split-x),t.textPrimary);
        float size=t.textElementSize(id+".value",ROW_TEXT_SIZE,"settings");
        boolean bold=t.textElementBold(id+".value","settings");
        paint.setTypeface(r==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):r.fontForElement(id+".value","settings"));paint.setTextSize(size);
        float max=Math.max(1,right-split-(reserveChevron?20:0));
        float w=paint.measureText(value);
        if(w>max){size*=max/w;paint.setTextSize(size);w=paint.measureText(value);}
        paint.setColor(t.textSecondary);com.veloster.dashboard.theme.ThemeTextMetrics.record(id+".value",paint.getTextSize());
        c.drawText(value,right-(reserveChevron?20:0)-w,y,paint);
        if(chevron){float mid=top+l.rowHeight*.5f;paint.setStrokeWidth(2);c.drawLine(right-7,mid-5,right,mid,paint);c.drawLine(right,mid,right-7,mid+5,paint);}
    }
    private void element(Canvas c,ThemeResources resources,String id,String value,float x,float y,float size,float width,int color){
        elementWithScopes(c,resources,id,value,x,y,size,width,color,"settings");
    }
    private void wallpaperElement(Canvas c,ThemeResources resources,String id,String value,float x,float y,float size,float width,int color){
        elementWithScopes(c,resources,id,value,x,y,size,width,color,"settings","settings.wallpaper.item");
    }
    private void elementWithScopes(Canvas c,ThemeResources resources,String id,String value,float x,float y,float size,float width,int color,String... scopes){
        boolean bold=theme.textElementBold(id,scopes);paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,scopes));
        paint.setTextSize(theme.textElementSize(id,size,scopes));float measured=paint.measureText(value);
        if(measured>width)paint.setTextSize(paint.getTextSize()*width/measured);
        paint.setColor(color);com.veloster.dashboard.theme.ThemeTextMetrics.record(id,paint.getTextSize());
        if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.SETTINGS)){
            widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.SETTINGS_GROUP).drawText(c,
                new TextWidget(x,y,id,value,paint.getTextSize()).withLayout(Paint.Align.LEFT,bold,Math.max(0,width),paint.getTypeface()),
                widgetBridge.textStyle(theme,color),widgetBridge.paint());
        }else c.drawText(value,x,y,paint);
    }
    private float elementBaseline(Bounds bounds,ThemeResources resources,String id,int size){
        boolean bold=theme.textElementBold(id,"settings");paint.setTypeface(resources==null?(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(id,"settings"));
        paint.setTextSize(theme.textElementSize(id,size,"settings"));Paint.FontMetrics metrics=paint.getFontMetrics();
        return bounds.y+bounds.height/2-(metrics.ascent+metrics.descent)/2;
    }
}
