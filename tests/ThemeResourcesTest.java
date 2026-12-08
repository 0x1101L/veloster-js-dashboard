package com.veloster.dashboard.theme;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ThemeResourcesTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        ThemeResources empty=ThemeResources.load(new Context(),ThemeSpec.original());
        check(empty.fontForElement("clock")==Typeface.DEFAULT,"missing assets use platform font");
        AssetManager assets=new AssetManager(){public InputStream open(String path){return new ByteArrayInputStream(new byte[]{1});}};
        Context context=new Context(){public AssetManager getAssets(){return assets;}};
        ThemeSpec theme=ThemeSpec.original();
        Map<Integer,ThemeSpec.FontFile> weights=new LinkedHashMap<Integer,ThemeSpec.FontFile>();
        weights.put(400,new ThemeSpec.FontFile("fonts/regular.otf","parent"));
        weights.put(700,new ThemeSpec.FontFile("fonts/bold.otf","child"));
        Map<String,ThemeSpec.FontDefinition> catalog=new LinkedHashMap<String,ThemeSpec.FontDefinition>();
        catalog.put("chosen",new ThemeSpec.FontDefinition("chosen","Chosen",weights));
        theme.fontCatalog(catalog);
        theme.commonTextStyle(new ThemeSpec.TextStyle("chosen",400,100));
        Map<String,ThemeSpec.TextStyle> styles=new LinkedHashMap<String,ThemeSpec.TextStyle>();
        styles.put("value",new ThemeSpec.TextStyle(null,700,null));
        styles.put("missing",new ThemeSpec.TextStyle(null,500,null));
        theme.textStyles(styles);
        ThemeResources loaded=ThemeResources.load(context,theme);
        check("themes/parent/fonts/regular.otf".equals(loaded.fontForElement("clock").sourceAssetPath),"common face uses parent file");
        check("themes/child/fonts/bold.otf".equals(loaded.fontForElement("value").sourceAssetPath),"weight override uses child file");
        check("fonts/SourceHanSansK-Regular.otf".equals(loaded.fontForElement("missing").sourceAssetPath),"missing weight uses bundled fallback");
        check(loaded.resolveFont("missing").fallback&&"fonts/SourceHanSansK-Regular.otf".equals(loaded.resolveFont("missing").path),"fallback identifies the actual file");
        check(!loaded.resolveFont("value").fallback&&"themes/child/fonts/bold.otf".equals(loaded.resolveFont("value").path),"resolved face reports its actual owner and path");
        check(loaded.fontForElement("value")==loaded.fontForElement("value"),"loaded face is cached");
        System.out.println("PASS ThemeResourcesTest");
    }
}
