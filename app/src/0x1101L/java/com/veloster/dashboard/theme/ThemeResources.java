package com.veloster.dashboard.theme;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;
import java.io.InputStream;

/** Eagerly loads and caches optional bundle assets before a renderer starts drawing. */
public final class ThemeResources {
    private final ThemeSpec spec;
    private final Bitmap background;
    private final int backdropColor;
    private final ThemeSpec.Backdrop backdrop;
    private final Typeface defaultFont;
    private final Map<String,Typeface> weightedFaces;
    private final Map<String,String> weightedPaths;
    private Map<String,Bitmap> art=new HashMap<String,Bitmap>();

    private ThemeResources(ThemeSpec spec,Bitmap background,int backdropColor,ThemeSpec.Backdrop backdrop,Typeface defaultFont,Map<String,Typeface> weightedFaces,Map<String,String> weightedPaths){
        this.spec=spec;this.background=background;
        this.backdropColor=backdropColor;this.backdrop=backdrop;
        this.defaultFont=defaultFont;
        this.weightedFaces=weightedFaces;
        this.weightedPaths=weightedPaths;
    }

    private static Typeface bold(Typeface face){return face==null?null:face==Typeface.DEFAULT?Typeface.DEFAULT_BOLD:Typeface.create(face,Typeface.BOLD);}

    public static ThemeResources load(Context context,ThemeSpec spec){
        return load(context,spec,null);
    }

    public static ThemeResources load(Context context,ThemeSpec spec,ThemeSpec.Wallpaper selectedWallpaper){
        if(context==null||spec==null)throw new IllegalArgumentException("context and theme are required");
        AssetManager assets=context.getAssets();
        boolean color=selectedWallpaper!=null&&selectedWallpaper.color!=null;
        Bitmap background=selectedWallpaper==null||color?null:bitmap(assets,selectedWallpaper.owner,selectedWallpaper.asset);
        if(background==null&&!color)background=bitmap(assets,spec.backgroundAssetOwner,spec.backgroundAsset);
        Typeface defaultFont=defaultFont(assets);
        Map<String,Typeface> loadedWeights=new HashMap<String,Typeface>();
        Map<String,String> loadedPaths=new HashMap<String,String>();
        for(ThemeSpec.FontDefinition definition:spec.fontCatalog().values()){
            for(Map.Entry<Integer,ThemeSpec.FontFile> entry:definition.weights.entrySet()){
                ThemeSpec.FontFile file=entry.getValue();
                Typeface face=file.path.isEmpty()?defaultFont:font(assets,file.owner,file.path);
                if(file.path.isEmpty()&&entry.getKey().intValue()>=700)face=bold(face);
                if(face!=null){
                    String key=definition.id+":"+entry.getKey();
                    loadedWeights.put(key,face);
                    loadedPaths.put(key,file.path.isEmpty()?(defaultFont==Typeface.DEFAULT?"Android default":"fonts/SourceHanSansK-Regular.otf"):assetPath(file.owner,file.path));
                }
            }
        }
        ThemeResources result=new ThemeResources(spec,background,color?selectedWallpaper.color.intValue():spec.background,
                color?selectedWallpaper.backdrop:spec.backdrop,defaultFont,loadedWeights,loadedPaths);
        result.art=art(assets,spec);
        return result;
    }

    public static Bitmap loadThumbnail(Context context,ThemeSpec.Wallpaper wallpaper){
        if(context==null||wallpaper==null)return null;
        AssetManager assets=context.getAssets();
        Bitmap thumbnail=bitmap(assets,wallpaper.owner,wallpaper.thumbnail);
        if(thumbnail!=null)return thumbnail;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        bitmap(assets,wallpaper.owner,wallpaper.asset,options);
        int longest=Math.max(options.outWidth,options.outHeight);
        if(longest<=0)return null;
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(longest/options.inSampleSize>=640)options.inSampleSize*=2;
        return bitmap(assets,wallpaper.owner,wallpaper.asset,options);
    }

    private static Bitmap bitmap(AssetManager assets,String themeId,String path){
        return bitmap(assets,themeId,path,null);
    }

    private static Bitmap bitmap(AssetManager assets,String themeId,String path,BitmapFactory.Options options){
        if(path==null||path.length()==0)return null;
        InputStream input=null;try{input=assets.open(assetPath(themeId,path));return BitmapFactory.decodeStream(input,null,options);}
        catch(Exception ignored){return null;}finally{if(input!=null)try{input.close();}catch(Exception ignored){}}
    }

    /** Drawings that belong to one theme's own screen; null when that theme has none of that name. */
    public Bitmap art(String name){return art.get(name);}
    public Typeface face(String fontId,int weight){return resolveFontFile(fontId,weight).face;}
    private static final String[] ART={"car","glow","shadow"};
    private static Map<String,Bitmap> art(AssetManager assets,ThemeSpec spec){
        Map<String,Bitmap> result=new HashMap<String,Bitmap>();
        if(spec.id.startsWith("glass_dock"))for(String name:ART)result.put(name,bitmap(assets,spec.id,"art/"+name+".png"));
        // "name":"theme/picture" in the screen of a theme file.
        Object images=spec.screen()==null?null:spec.screen().get("images");
        if(images instanceof Map)for(Map.Entry<?,?> image:((Map<?,?>)images).entrySet()){
            String[] path=((String)image.getValue()).split("/");
            result.put((String)image.getKey(),bitmap(assets,path[0],"art/"+path[1]+".png"));
        }
        return result;
    }

    private static Typeface font(AssetManager assets,String themeId,String path){
        if(path==null||path.length()==0)return null;
        try{
            String asset=assetPath(themeId,path);
            Typeface primary=Typeface.createFromAsset(assets,asset);
            return withCjkFallback(assets,asset,primary,0);
        }catch(Exception ignored){return null;}
    }

    private static Typeface defaultFont(AssetManager assets){
        try{return Typeface.createFromAsset(assets,"fonts/SourceHanSansK-Regular.otf");}
        catch(Exception ignored){return Typeface.DEFAULT;}
    }

    /** Android 10+ can keep a theme face first and append the bundled Korean CJK face. */
    private static Typeface withCjkFallback(AssetManager assets,String primaryPath,Typeface primary,int weight){
        try{
            Class<?> fontType=Class.forName("android.graphics.fonts.Font");
            Class<?> fontBuilderType=Class.forName("android.graphics.fonts.Font$Builder");
            Object primaryBuilder=fontBuilderType.getConstructor(AssetManager.class,String.class).newInstance(assets,primaryPath);
            if(weight>0)fontBuilderType.getMethod("setWeight",Integer.TYPE).invoke(primaryBuilder,Integer.valueOf(weight));
            Object primaryFont=primaryBuilder.getClass().getMethod("build").invoke(primaryBuilder);
            Class<?> familyType=Class.forName("android.graphics.fonts.FontFamily");
            Class<?> familyBuilderType=Class.forName("android.graphics.fonts.FontFamily$Builder");
            Object primaryFamilyBuilder=familyBuilderType.getConstructor(fontType).newInstance(primaryFont);
            Object primaryFamily=primaryFamilyBuilder.getClass().getMethod("build").invoke(primaryFamilyBuilder);
            Object fallbackBuilder=fontBuilderType.getConstructor(AssetManager.class,String.class)
                    .newInstance(assets,"fonts/SourceHanSansK-Regular.otf");
            Object fallbackFont=fallbackBuilder.getClass().getMethod("build").invoke(fallbackBuilder);
            Object fallbackFamilyBuilder=familyBuilderType.getConstructor(fontType).newInstance(fallbackFont);
            Object fallbackFamily=fallbackFamilyBuilder.getClass().getMethod("build").invoke(fallbackFamilyBuilder);
            Class<?> customBuilderType=Class.forName("android.graphics.Typeface$CustomFallbackBuilder");
            Object customBuilder=customBuilderType.getConstructor(familyType).newInstance(primaryFamily);
            customBuilder=customBuilderType.getMethod("addCustomFallback",familyType).invoke(customBuilder,fallbackFamily);
            return (Typeface)customBuilderType.getMethod("build").invoke(customBuilder);
        }catch(Exception unsupported){return primary;}
    }

    private static String assetPath(String themeId,String path){return ThemeCatalog.ASSET_ROOT+themeId+"/"+path;}

    public ThemeSpec spec(){return spec;}
    public Bitmap background(){return background;}
    public int backdropColor(){return backdropColor;}
    public ThemeSpec.Backdrop backdrop(){return backdrop;}
    public Typeface defaultFont(){return defaultFont;}
    public static final class FontResolution {
        public final Typeface face;
        public final String path;
        public final boolean fallback,synthetic;
        FontResolution(Typeface face,String path,boolean fallback,boolean synthetic){
            this.face=face;this.path=path;this.fallback=fallback;this.synthetic=synthetic;
        }
    }
    public FontResolution resolveFont(String element,String... scopes){
        ThemeSpec.TextStyle style=spec.effectiveTextStyle(element,scopes);
        return resolveFontFile(style.fontId,style.weight.intValue());
    }
    public FontResolution resolveFontFile(String fontId,int weight){
        String key=fontId+":"+weight;
        Typeface face=weightedFaces.get(key);
        ThemeSpec.FontDefinition definition=spec.fontDefinition(fontId);
        ThemeSpec.FontFile file=definition==null?null:definition.file(weight);
        if(face==null)return new FontResolution(defaultFont,defaultFont==Typeface.DEFAULT?"Android default":"fonts/SourceHanSansK-Regular.otf",true,false);
        if(file!=null&&file.path.isEmpty()&&defaultFont==Typeface.DEFAULT)return new FontResolution(face,"Android default",true,false);
        return new FontResolution(face,weightedPaths.get(key),false,file!=null&&file.path.isEmpty()&&weight>=700);
    }
    public Typeface fontForElement(String element,String... scopes){
        ThemeSpec.TextStyle style=spec.effectiveTextStyle(element,scopes);
        Typeface face=weightedFaces.get(style.fontId+":"+style.weight);
        return face==null?defaultFont:face;
    }
}
