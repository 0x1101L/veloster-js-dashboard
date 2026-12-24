package com.veloster.dashboard.view.widget;

import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.core.WidgetInteractionController;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.style.CornerShape;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.ArrayList;
import android.graphics.Typeface;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial;
import com.veloster.dashboard.engine.canvas.material.MaterialAutoMaterial;
import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.theme.ThemePalette;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.vehicle.MediaState;

/**
 * Caches per-material shared widget engines and Paint, and translates ThemeSpec/ThemeResources/MediaState
 * snapshots into explicit shared-engine styles without leaking theme classes into engine/widget_canvas.
 */
public final class WidgetThemeBridge {
    private int inkAccent, inkPrimary, inkResult;
    private ThemeResources veilResources;
    private ThemeSpec veilTheme;
    private int veil, cachedBackdropVeil;
    private Bitmap cachedBackdropPhoto;
    private WidgetInteractionController interactionController;
    private long interactionNowMs;
    public void setInteractionContext(WidgetInteractionController controller, long nowMs) { interactionController=controller; interactionNowMs=nowMs; }
    public InteractionFeedback feedbackFor(String key) { return interactionController==null||key==null?InteractionFeedback.NONE:interactionController.feedbackFor(key,interactionNowMs); }
    public void drawBoxInteractive(Canvas canvas, ThemeSpec theme, ThemeSpec.SurfaceRole role, BoxWidget box, WidgetStyle style, String key) {
        InteractionFeedback feedback=feedbackFor(key);
        if(feedback==InteractionFeedback.NONE) engineFor(theme,role).drawBox(canvas,box,style,paint);
        else engineFor(theme,role).drawBoxWithFeedback(canvas,box,style,paint,feedback);
    }
    private static boolean isChamferSurface(ThemeSpec theme, ThemeSpec.Material m) {
        if (m != null && m.cornerShape != null && m.cornerShape.length() > 0) {
            CornerShape explicit = CornerShape.fromName(m.cornerShape);
            return explicit == CornerShape.CHAMFER_4 || explicit == CornerShape.CHAMFER_DIAG;
        }
        return theme != null && theme.cutPanels && (m == null || m.legacy());
    }
    public static int resolveCornerMask(ThemeSpec theme, ThemeSpec.SurfaceRole role) {
        if (theme == null) return -1;
        ThemeSpec.Material m = theme.materialFor(role == null ? ThemeSpec.SurfaceRole.PANEL : role);
        if (m == null || m.chamferMask < 0) return -1;
        if (m.chamferMask > 0 || isChamferSurface(theme, m)) return m.chamferMask;
        return -1;
    }
    public static CornerShape resolveCornerShape(ThemeSpec theme, ThemeSpec.SurfaceRole role) {
        if (theme == null) return CornerShape.ROUND;
        ThemeSpec.Material m = theme.materialFor(role == null ? ThemeSpec.SurfaceRole.PANEL : role);
        if (m != null && m.chamferMask > 0) return CornerShape.fromName(m.cornerShape) == CornerShape.CHAMFER_DIAG ? CornerShape.CHAMFER_DIAG : CornerShape.CHAMFER_4;
        if (m != null && m.cornerShape != null && m.cornerShape.length() > 0) return CornerShape.fromName(m.cornerShape);
        if ((m != null && m.glass()) || theme.shell().screenCorner == ThemeSpec.ScreenCorner.SQUIRCLE) return CornerShape.SQUIRCLE;
        if (theme.cutPanels && (m == null || m.legacy())) return CornerShape.CHAMFER_DIAG;
        return CornerShape.ROUND;
    }
    private static final class Viewport {
        final float x,y,scale,width,height;
        Viewport(float x,float y,float scale,float width,float height){this.x=x;this.y=y;this.scale=scale;this.width=width;this.height=height;}
    }
    private static final ThreadLocal<ArrayList<Viewport>> VIEWPORTS = new ThreadLocal<ArrayList<Viewport>>();
    public static void pushViewport(float x,float y,float scale,float width,float height){
        ArrayList<Viewport> stack=VIEWPORTS.get();
        if(stack==null){stack=new ArrayList<Viewport>();VIEWPORTS.set(stack);}
        stack.add(new Viewport(x,y,scale,width,height));
    }
    public static void popViewport(){
        ArrayList<Viewport> stack=VIEWPORTS.get();
        if(stack==null||stack.isEmpty())return;
        stack.remove(stack.size()-1);if(stack.isEmpty())VIEWPORTS.remove();
    }
    private static Viewport viewport(){ArrayList<Viewport> stack=VIEWPORTS.get();return stack==null||stack.isEmpty()?null:stack.get(stack.size()-1);}
    private ThemeSpec.Backdrop cachedBackdropSpec;
    private int cachedBackdropBase, cachedBackdropWidth, cachedBackdropHeight;
    private Bitmap cachedBackdrop;
    private final FlatMaterial flatMaterial = new FlatMaterial();
    private final MaterialAutoMaterial autoMaterial = new MaterialAutoMaterial();
    { autoMaterial.setTonalOutline(false); }
    private final LiquidGlassMaterial glassMaterial = new LiquidGlassMaterial(true);
    private final LiquidGlassMaterial blurredFlatMaterial = new LiquidGlassMaterial(false);
    private final CanvasWidgetEngine flatEngine = new CanvasWidgetEngine(flatMaterial);
    private final CanvasWidgetEngine autoEngine = new CanvasWidgetEngine(autoMaterial);
    private final CanvasWidgetEngine glassEngine = new CanvasWidgetEngine(glassMaterial);
    private final CanvasWidgetEngine blurredFlatEngine = new CanvasWidgetEngine(blurredFlatMaterial);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | 2);
    private final WidgetAssetLoader assetLoader = new WidgetAssetLoader();

    public Paint paint() {
        return paint;
    }

    public WidgetAssetLoader assetLoader() {
        return assetLoader;
    }

    public CanvasWidgetEngine engineFor(ThemeSpec theme, ThemeSpec.SurfaceRole role) {
        if (theme == null) return flatEngine;
        ThemeSpec.SurfaceRole effectiveRole = role == null ? ThemeSpec.SurfaceRole.PANEL : role;
        ThemeSpec.Material material = theme.materialFor(effectiveRole);
        if (material == null) return flatEngine;
        if (material.glass()) return glassEngine;
        if (effectiveBlurRadius(theme, effectiveRole) > 0) return blurredFlatEngine;
        if ("material".equals(material.style) || "auto".equals(material.style)
                || "material_auto".equals(material.style)
                || (!material.legacy() && theme.id != null && theme.id.startsWith("material_auto"))) {
            return autoEngine;
        }
        return flatEngine;
    }

    public CanvasWidgetEngine engineForMaterialName(String materialName) {
        if ("glass".equalsIgnoreCase(materialName) || "liquid_glass".equalsIgnoreCase(materialName)) {
            return glassEngine;
        }
        if ("auto".equalsIgnoreCase(materialName) || "material".equalsIgnoreCase(materialName)
                || "material_auto".equalsIgnoreCase(materialName)) {
            return autoEngine;
        }
        return flatEngine;
    }

    private static int defaultGlassBlurFor(ThemeSpec.SurfaceRole role) {
        if (role == ThemeSpec.SurfaceRole.NAVIGATION_DOCK
                || role == ThemeSpec.SurfaceRole.MEDIA_CONTAINER
                || role == ThemeSpec.SurfaceRole.PANEL
                || role == ThemeSpec.SurfaceRole.SETTINGS_GROUP) {
            return 14;
        }
        return 10;
    }

    private static int effectiveBlurRadius(ThemeSpec theme, ThemeSpec.SurfaceRole role) {
        if (theme == null) return 0;
        ThemeSpec.SurfaceRole effectiveRole=role==null?ThemeSpec.SurfaceRole.PANEL:role;
        ThemeSpec.Material m=theme.materialFor(effectiveRole);
        if(m==null||m.legacy())return 0;
        boolean explicitBlur=theme.hasExplicitBlur(effectiveRole);
        int strength=theme.blurFor(effectiveRole);
        if(m.glass()||theme.usesLiquidGlass()){
            int level=theme.liquidGlassBlurLevel();
            if(theme.liquidGlassTransparencyReduced()||level==3)return 0;
            if(!explicitBlur&&strength<=0)strength=m.glass()?defaultGlassBlurFor(effectiveRole):0;
            if(strength<=0)return 0;
            float factor=level==0?.5f:level==2?1.7f:level==4?3f:1f;
            return Math.max(0,Math.min(36,Math.round(strength*factor)));
        }
        if(strength<=0)return 0;
        return Math.max(0,Math.min(36,strength));
    }
    public void updateBackdrop(ThemeResources resources, ThemeSpec theme, ThemeSpec.SurfaceRole role,
                               float originX, float originY, float scale) {
        configureMaterials(theme,role,0);
        int blurRadius=effectiveBlurRadius(theme,role);
        Bitmap photo=resources==null?null:resources.background();
        int base=resources==null?(theme==null?0xff000000:theme.background):resources.backdropColor();
        ThemeSpec.Backdrop activeBackdrop=resources==null?(theme==null?null:theme.backdrop):resources.backdrop();
        Viewport v=viewport();
        float vw=v==null?0:v.width, vh=v==null?0:v.height;
        if(v!=null){originX=v.x;originY=v.y;scale=v.scale;}
        Bitmap backdrop=photo;
        boolean coverFit=photo!=null;
        int veil=wallpaperVeil(resources,theme);
        if(theme!=null&&(veil!=0||backdrop==null&&blurRadius>0)){
            backdrop=syntheticBackdrop(base,activeBackdrop,photo,veil,vw,vh);coverFit=false;
        }
        float safeScale=(!Float.isNaN(scale)&&!Float.isInfinite(scale)&&scale>0)?scale:1f;
        float safeX=Float.isNaN(originX)||Float.isInfinite(originX)?0f:originX;
        float safeY=Float.isNaN(originY)||Float.isInfinite(originY)?0f:originY;
        LiquidGlassMaterial[] materials={glassMaterial,blurredFlatMaterial};
        for(LiquidGlassMaterial material:materials){
            material.setBackdrop(backdrop,blurRadius);
            material.setBackdropViewport(vw,vh,coverFit);
            material.setViewportTransform(safeX,safeY,safeScale);
        }
    }
    private Bitmap syntheticBackdrop(int base,ThemeSpec.Backdrop backdrop,Bitmap photo,int veil,float vw,float vh){
        float shrink=vw>0&&vh>0?Math.min(1f,384f/Math.max(vw,vh)):0f;
        int sw=vw>0&&vh>0?Math.max(1,Math.round(vw*shrink)):160;
        int sh=vw>0&&vh>0?Math.max(1,Math.round(vh*shrink)):96;
        if(cachedBackdrop!=null&&cachedBackdropBase==base&&cachedBackdropSpec==backdrop&&cachedBackdropWidth==sw&&cachedBackdropHeight==sh&&cachedBackdropPhoto==photo&&cachedBackdropVeil==veil)return cachedBackdrop;
        Bitmap image=backdropImage(base,backdrop,photo,veil,sw,sh);
        cachedBackdropBase=base;cachedBackdropSpec=backdrop;cachedBackdropWidth=sw;cachedBackdropHeight=sh;cachedBackdropPhoto=photo;cachedBackdropVeil=veil;cachedBackdrop=image;return image;
    }
    private static Bitmap backdropImage(int base,ThemeSpec.Backdrop backdrop,Bitmap photo,int veil,int sw,int sh){
        Bitmap image=Bitmap.createBitmap(sw,sh,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.drawColor(base);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        if(backdrop!=null&&backdrop.mode==ThemeSpec.Backdrop.Mode.GRADIENT){
            int start=backdrop.startColor==null?base:backdrop.startColor.intValue();
            p.setColor(0xffffffff);
            p.setShader(new LinearGradient(0,0,8f*backdrop.endXPercent,480,start,backdrop.endColor,Shader.TileMode.CLAMP));
            canvas.save();canvas.scale(sw/800f,sh/480f);canvas.drawRect(0,0,800,480,p);canvas.restore();p.setShader(null);
        }
        if(backdrop!=null&&(backdrop.scanlineColor>>>24)!=0){
            canvas.save();canvas.scale(1,sh/480f);p.setColor(backdrop.scanlineColor);p.setStrokeWidth(1);
            for(int y=56;y<480;y+=8)canvas.drawLine(0,y,sw,y,p);
            canvas.restore();
        }
        if(photo!=null){
            float cover=Math.max(sw/(float)photo.getWidth(),sh/(float)photo.getHeight());
            float x=(sw-photo.getWidth()*cover)/2,y=(sh-photo.getHeight()*cover)/2;
            p.setColor(0xffffffff);canvas.drawBitmap(photo,null,new RectF(x,y,sw-x,sh-y),p);
        }
        if(veil!=0)canvas.drawColor(veil);
        return image;
    }

    /** Theme colour laid over a wallpaper whose brightness would hide the text drawn straight on it; 0 when none is needed. */
    public int wallpaperVeil(ThemeResources resources, ThemeSpec theme) {
        if (resources == null || theme == null) return 0;
        if (veilResources != resources || veilTheme != theme) {
            int[] pixels = new int[24 * 14];
            backdropImage(resources.backdropColor(), resources.backdrop(), resources.background(), 0, 24, 14)
                    .getPixels(pixels, 0, 24, 0, 0, 24, 14);
            veil = veilFor(pixels, theme.background, theme.textSecondary);
            veilResources = resources; veilTheme = theme;
        }
        return veil;
    }

    /** Weakest veil that gives nine tenths of the wallpaper 5:1 against the text. */
    public static int veilFor(int[] pixels, int background, int text) {
        if (readable(pixels, background, text, 0, 3.0) >= .5f) return 0;
        for (int percent = 40; percent < 95; percent += 5)
            if (readable(pixels, background, text, percent, 5.0) >= .9f) return veilColor(background, percent);
        return veilColor(background, 95);
    }
    private static int veilColor(int background, int percent) { return (255 * percent / 100) << 24 | background & 0xffffff; }
    private static float readable(int[] pixels, int background, int text, int percent, double ratio) {
        int count = 0;
        for (int pixel : pixels) {
            int mixed = 0xff000000;
            for (int shift = 0; shift <= 16; shift += 8)
                mixed |= ((pixel >> shift & 255) * (100 - percent) + (background >> shift & 255) * percent) / 100 << shift;
            if (contrast(mixed, text) >= ratio) count++;
        }
        return count / (float) Math.max(1, pixels.length);
    }
    private static int alpha(int color,float scale){
        int a=Math.max(0,Math.min(255,Math.round(((color>>>24)&255)*scale)));
        return (a<<24)|(color&0xffffff);
    }

    private static int materialElevation(ThemeSpec.SurfaceRole role) {
        if (role == ThemeSpec.SurfaceRole.NAVIGATION_DOCK
                || role == ThemeSpec.SurfaceRole.CONTROL_BUTTON
                || role == ThemeSpec.SurfaceRole.NAVIGATION_BUTTON
                || role == ThemeSpec.SurfaceRole.MEDIA_BUTTON) {
            return 4;
        }
        if (role == ThemeSpec.SurfaceRole.MEDIA_CONTAINER || role == ThemeSpec.SurfaceRole.GEAR_CARD) return 3;
        if (role == ThemeSpec.SurfaceRole.PANEL || role == ThemeSpec.SurfaceRole.SETTINGS_GROUP) return 2;
        return 1;
    }

    private void configureMaterials(ThemeSpec theme,ThemeSpec.SurfaceRole role,int fillOverride) {
        configureMaterials(theme,role,fillOverride,false);
    }

    private void configureMaterials(ThemeSpec theme,ThemeSpec.SurfaceRole role,int fillOverride,boolean emphasizedOutline) {
        if(theme==null)return;
        ThemeSpec.SurfaceRole r=role==null?ThemeSpec.SurfaceRole.PANEL:role;
        ThemeSpec.Material m=theme.materialFor(r);
        int elevation=materialElevation(r);
        autoMaterial.setTonalProfile(theme.accent,elevation,m.shadow==0?0x40101b2a:m.shadow,emphasizedOutline);
        autoMaterial.setStateOverlay(0);
        boolean reduced=theme.liquidGlassTransparencyReduced();
        int level=theme.liquidGlassTransparencyLevel(); float factor=level==2?.35f:level==3?.7f:level==4?1.35f:1f;
        int base=fillOverride!=0?fillOverride:theme.panel;
        int top=alpha((m.topAlpha<<24)|(base&0xffffff),factor), bottom=alpha((m.bottomAlpha<<24)|(base&0xffffff),factor);
        float highlight=theme.liquidGlassHighlightLevel()==0?.6f:theme.liquidGlassHighlightLevel()==2?1.25f:1f;
        boolean squircle=theme.shell().screenCorner==ThemeSpec.ScreenCorner.SQUIRCLE;
        boolean explicitShape=(m.cornerShape!=null&&m.cornerShape.length()>0)||resolveCornerMask(theme,r)>=0;
        glassMaterial.setOpticalProfile(top,bottom,m.shadow,alpha(m.highlight,highlight),!explicitShape&&(squircle||m.glass()),reduced);
        blurredFlatMaterial.setOpticalProfile(0,0,0,0,!explicitShape&&squircle,reduced);
    }

    private static final float ANDROID_AUTO_CARD_RADIUS=32f,CARPLAY_DOCK_RADIUS=38f,CARPLAY_MEDIA_RADIUS=30f;
    /** The Liquid Glass family is an homage to CarPlay. */
    public static boolean carPlay(ThemeSpec theme){return theme!=null&&("f1_2".equals(theme.id)||theme.id.startsWith("f1_2_"));}
    /** Material Auto is an homage to Android Auto; the matching tweaks exist only in the new engine. */
    public static boolean androidAuto(ThemeSpec theme){return theme!=null&&"material_auto_cowork".equals(theme.id);}
    private static boolean card(ThemeSpec.SurfaceRole role){
        return role==ThemeSpec.SurfaceRole.DATA_CARD||role==ThemeSpec.SurfaceRole.GEAR_CARD||role==ThemeSpec.SurfaceRole.PANEL
            ||role==ThemeSpec.SurfaceRole.SETTINGS_GROUP||role==ThemeSpec.SurfaceRole.MEDIA_CONTAINER;
    }

    public WidgetStyle boxStyle(ThemeSpec theme, ThemeSpec.SurfaceRole role,
                                int fillOverride, int strokeOverride,
                                float cornerRadiusOverride, float outlineWidth) {
        configureMaterials(theme,role,fillOverride,theme!=null&&strokeOverride!=0&&strokeOverride==theme.accent);
        int defaultFill = theme == null ? 0xff111415 : theme.panel;
        int defaultStroke = theme == null ? 0xff222a2e : theme.stroke;
        int textColor = theme == null ? 0xffeef4f6 : theme.textPrimary;
        CornerShape shape=resolveCornerShape(theme,role);
        int mask=resolveCornerMask(theme,role);
        float defaultRadius = 0f;
        ThemeSpec.Material effectiveMat = null;
        if (theme != null) {
            ThemeSpec.SurfaceRole effectiveRole = role == null ? ThemeSpec.SurfaceRole.PANEL : role;
            effectiveMat = theme.materialFor(effectiveRole);
            defaultRadius = Math.max(0f, effectiveMat.radius);
        }
        if(theme!=null&&(shape==CornerShape.CHAMFER_4||shape==CornerShape.CHAMFER_DIAG||mask>0)&&(defaultRadius==0f||(effectiveMat!=null&&(effectiveMat.cornerShape==null||effectiveMat.cornerShape.length()==0)&&theme.cutPanels&&effectiveMat.legacy()&&defaultRadius<=1f)))defaultRadius=12f;
        float radius = cornerRadiusOverride >= 0f ? cornerRadiusOverride : defaultRadius;
        float strokeWidth = Math.max(0f, outlineWidth);
        int fill = fillOverride != 0 ? fillOverride : defaultFill;
        int stroke = strokeOverride != 0 ? strokeOverride : defaultStroke;
        if(theme!=null&&theme.materialFor(role==null?ThemeSpec.SurfaceRole.PANEL:role).glass()){
            ThemeSpec.Material m=theme.materialFor(role==null?ThemeSpec.SurfaceRole.PANEL:role);
            boolean reduced=theme.liquidGlassTransparencyReduced();
            int top=reduced?Math.max(248,m.topAlpha):m.topAlpha;
            int bottom=reduced?Math.max(240,m.bottomAlpha):m.bottomAlpha;
            int level=theme.liquidGlassTransparencyLevel();
            float a=level==2?.35f:level==3?.7f:level==4?1.35f:1f;
            fill=alpha((((top+bottom)/2)<<24)|(fill&0xffffff),a);
            float highlight=reduced?.72f:theme.liquidGlassHighlightLevel()==0?.6f:theme.liquidGlassHighlightLevel()==2?1.25f:1f;
            stroke=alpha(m.highlight,highlight);
        } else if(theme!=null&&theme.usesLiquidGlass()){
            boolean reduced=theme.liquidGlassTransparencyReduced();
            int level=theme.liquidGlassTransparencyLevel();
            float a=level==2?.35f:level==3?.7f:level==4?1.35f:1f;
            float highlight=reduced?.72f:theme.liquidGlassHighlightLevel()==0?.6f:theme.liquidGlassHighlightLevel()==2?1.25f:1f;
            fill=reduced?(0xff000000|(fill&0xffffff)):alpha(fill,a);
            stroke=alpha(stroke,highlight);
        }
        if(carPlay(theme)&&cornerRadiusOverride!=0f&&(role==ThemeSpec.SurfaceRole.NAVIGATION_DOCK||role==ThemeSpec.SurfaceRole.MEDIA_CONTAINER))
            radius=Math.max(radius,role==ThemeSpec.SurfaceRole.NAVIGATION_DOCK?CARPLAY_DOCK_RADIUS:CARPLAY_MEDIA_RADIUS);
        if(androidAuto(theme)&&role!=null&&card(role)){
            // Android Auto cards are separated by tone and large corners, not outlines.
            if(stroke==theme.stroke)stroke=0;
            if(cornerRadiusOverride!=0f)radius=Math.max(radius,ANDROID_AUTO_CARD_RADIUS);
        }
        return WidgetStyle.of(fill, stroke, textColor, radius, strokeWidth).withCornerShape(shape).withCornerMask(mask);
    }

    /** Text style whose accent stays legible: see {@link #accentInk}. */
    public WidgetStyle textStyle(ThemeSpec theme, int textColor) {
        if (theme == null || textColor != theme.accent) return textStyle(textColor);
        if (inkAccent != textColor || inkPrimary != theme.textPrimary) {
            inkAccent = textColor; inkPrimary = theme.textPrimary;
            inkResult = accentInk(textColor, theme.textPrimary);
        }
        return textStyle(inkResult);
    }

    /** Darkens an accent used for text on light themes to 4:1 on white; fills and icons keep the chosen colour. */
    public static int accentInk(int accent, int textPrimary) {
        if (luminance(textPrimary) > .18) return accent;
        int ink = accent;
        for (int keep = 98; keep >= 40 && contrast(0xffffffff, ink) < 4.0; keep -= 2)
            ink = (accent & 0xff000000) | (((accent >> 16) & 255) * keep / 100) << 16
                    | (((accent >> 8) & 255) * keep / 100) << 8 | (accent & 255) * keep / 100;
        return ink;
    }

    public WidgetStyle textStyle(int textColor) {
        return WidgetStyle.of(0, 0, textColor, 0f, 0f);
    }

    public Typeface fontFor(ThemeSpec theme, ThemeResources resources, String element,
                            boolean defaultBold, String... scopes) {
        if (resources != null && element != null) {
            Typeface resolved = resources.fontForElement(element, scopes);
            if (resolved != null) return resolved;
        }
        boolean bold = theme != null && element != null
                ? theme.textElementBold(element, scopes)
                : defaultBold;
        return bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    /** Fill origin for left/right quantities (steering, G). One-sided ranges such as -40..160 °C fill from their minimum. */
    public static float centerFraction(float min,float max){return min<0&&max==-min?.5f:Float.NaN;}

    /** Keeps the preferred ink unless it falls below 3:1 on this fill and the other one reads better. */
    public static int readableInk(int fill, int preferred, int other) {
        double kept = contrast(fill, preferred);
        return kept < 3.0 && contrast(fill, other) > kept ? other : preferred;
    }

    private static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    private static double luminance(int color) {
        return .2126 * linear((color >> 16) & 255) + .7152 * linear((color >> 8) & 255) + .0722 * linear(color & 255);
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= .04045 ? value / 12.92 : Math.pow((value + .055) / 1.055, 2.4);
    }

    public ControlStyle controlStyle(ThemeSpec theme, boolean selected, float radius, float textSize) {
        int fill = theme == null ? (selected ? 0xff233b46 : 0xff111415)
                : (selected ? theme.panelRaised : theme.panel);
        int pressed = theme == null ? 0xff2f4f5e : theme.accent;
        int focused = theme == null ? 0xff3f6c80 : theme.navigationFill(true);
        int text = theme == null ? 0xffeef4f6 : theme.textPrimary;
        int disabledFill = theme == null ? 0xff14181a : theme.panel;
        int disabledText = theme == null ? 0xff5a6870 : theme.unavailable;
        return ControlStyle.of(fill, pressed, focused, text, disabledFill, disabledText,
                Math.max(0f, radius), Math.max(1f, textSize));
    }

    public ControlStyle settingsRowControlStyle(ThemeSpec theme, boolean selected, float radius, float textSize) {
        int fill = theme == null ? (selected ? 0x22a4d9ef : 0x00000000) : theme.settingsRowFill(selected);
        int pressed = theme == null ? 0xff2f4f5e : theme.accent;
        int focused = theme == null ? 0xff3f6c80 : theme.settingsRowFill(true);
        int text = theme == null ? 0xffeef4f6 : theme.textPrimary;
        int disabledFill = 0x00000000;
        int disabledText = theme == null ? 0xff5a6870 : theme.unavailable;
        return ControlStyle.of(fill, pressed, focused, text, disabledFill, disabledText,
                Math.max(0f, radius), Math.max(1f, textSize));
    }

    public MediaStyle mediaStyle(ThemeSpec theme, float cornerRadius, float padding) {
        return mediaStyle(theme, cornerRadius, padding, false);
    }

    public MediaStyle mediaStyle(ThemeSpec theme, float cornerRadius, float padding, boolean transparentBackground) {
        int bg = transparentBackground ? 0 : (theme == null ? 0xff111415 : theme.panel);
        int text = theme == null ? 0xffeef4f6 : theme.textPrimary;
        int muted = theme == null ? 0xff91a5ae : theme.textSecondary;
        int stale = 0x5510151c;
        return MediaStyle.of(bg, text, muted, stale, Math.max(0f, cornerRadius), Math.max(0f, padding)).withoutBadge();
    }

    public GaugeStyle gaugeStyle(ThemeSpec theme, float strokeWidth, int variant) {
        return gaugeStyle(theme, 0, strokeWidth, variant);
    }

    public GaugeStyle gaugeStyle(ThemeSpec theme, int valueColorOverride, float strokeWidth, int variant) {
        int track = theme == null ? 0xff293943 : theme.stroke;
        int value = valueColorOverride != 0 ? valueColorOverride : (theme == null ? 0xffa4d9ef : theme.accent);
        int text = theme == null ? 0xffe1edf2 : theme.textPrimary;
        int muted = theme == null ? 0xff8299a4 : theme.textSecondary;
        return gaugeStyle(theme, track, value, text, muted, strokeWidth, variant);
    }

    public GaugeStyle gaugeStyle(ThemeSpec theme, int trackColor, int valueColor, int textColor, int mutedColor, float strokeWidth, int variant) {
        float effectiveStroke = strokeWidth > 0f ? strokeWidth : (variant == GaugeStyle.LINEAR ? 12f : 5f);
        return GaugeStyle.of(trackColor, valueColor, textColor, mutedColor, effectiveStroke, variant);
    }

    public GraphStyle graphStyle(ThemeSpec theme, float minY, float maxY) {
        return graphStyle(theme, 0, ThemePalette.accent(theme, 0xffa4d9ef), 0, minY, maxY, 2f, 0xff49616c);
    }

    public GraphStyle graphStyle(ThemeSpec theme, int backgroundColor, int lineColor, int gridColor, float minY, float maxY, float strokeWidth, int zeroLineColor) {
        int effectiveLine = lineColor != 0 ? lineColor : ThemePalette.accent(theme, 0xffa4d9ef);
        float effectiveStroke = strokeWidth > 0f ? strokeWidth : 2f;
        return GraphStyle.of(backgroundColor, effectiveLine, gridColor, minY, maxY, effectiveStroke).withZeroLineColor(zeroLineColor);
    }

    public ImageStyle imageStyle(ThemeSpec theme, float cornerRadius, ImageStyle.Fit fit) {
        int placeholder = theme == null ? 0xff162129 : theme.panelRaised;
        return imageStyle(theme, placeholder, cornerRadius, fit);
    }

    public ImageStyle imageStyle(ThemeSpec theme, int placeholderColor, float cornerRadius, ImageStyle.Fit fit) {
        float radius = cornerRadius >= 0f ? cornerRadius : (theme == null ? 0f : Math.max(0f, theme.material.radius));
        ImageStyle.Fit effectiveFit = fit == null ? ImageStyle.Fit.CONTAIN : fit;
        return ImageStyle.of(placeholderColor, 0x5510151c, radius, effectiveFit);
    }

    /** Media artwork follows the theme's component outline, as the legacy renderer does. */
    public ImageStyle artworkStyle(ThemeSpec theme, int placeholderColor, float cornerRadius) {
        ImageStyle style = imageStyle(theme, placeholderColor, cornerRadius, ImageStyle.Fit.CONTAIN);
        return theme != null && theme.shell().screenCorner == ThemeSpec.ScreenCorner.SQUIRCLE
                ? style.withCornerShape(com.veloster.dashboard.engine.canvas.style.CornerShape.SQUIRCLE) : style;
    }

    public ShiftIndicatorStyle shiftIndicatorStyle(ThemeSpec theme) {
        if (theme == null) return ShiftIndicatorStyle.dashboard();
        return ShiftIndicatorStyle.of(theme.accent, theme.textPrimary, theme.critical, theme.stroke, theme.critical, theme.textPrimary, theme.textSecondary);
    }

    public static String mediaPlaybackState(MediaState.Snapshot media, long staleAfterMs) {
        if (media == null) return "unknown";
        if (media.hasProgress() && staleAfterMs > 0 && media.timeAgeMs > staleAfterMs) return "stale";
        if (media.playState == 1) return "playing";
        if (media.playState == 0) return "paused";
        return media.title != null && media.title.length() > 0 ? "paused" : "unknown";
    }
}
