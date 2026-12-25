import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.SurfaceRole;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SurfaceMaterialOverrideTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static String read(Path path)throws Exception{return new String(Files.readAllBytes(path),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception {
        Path root=Paths.get(System.getProperty("dashboard.test.themes"));
        Map<String,String> files=new LinkedHashMap<String,String>();
        for(String id:new String[]{"original","aurora_focus","f1_2","f1_2_flat","f1_2_optics","material_auto_cowork","glass_dock","glass_dock_dark","auto_rail","split_window_dark","split_window_light","side_view_dark","side_view_light"}) {
            String manifest=read(root.resolve(id+"/manifest.json"));files.put(id,manifest);
            Matcher names=Pattern.compile("\\\"[a-zA-Z0-9_]+\\\"\\s*:\\s*\\\"([^\\\"]+\\.json)\\\"")
                .matcher(manifest.substring(manifest.indexOf("\"files\"")+7));
            while(names.find())files.put(id+"/"+names.group(1),read(root.resolve(id+"/"+names.group(1))));
        }
        String catalog=read(root.resolve("catalog.json"));
        ThemeSpec result=ThemeCatalog.fromJsonDocuments(catalog,files).find("f1_2_flat");
        check(result!=null,"existing Flat theme parses");
        check(result.materialFor(SurfaceRole.NAVIGATION_DOCK).radius==24,"Flat inherits Liquid Glass dock radius");
        check(result.materialFor(SurfaceRole.PANEL).style.equals("flat")&&result.materialFor(SurfaceRole.CONTROL_BUTTON).style.equals("flat"),
            "existing theme role styles resolve from inherited component declarations");
        check(result.materialFor(SurfaceRole.NAVIGATION_DOCK).topAlpha==217
            &&result.materialFor(SurfaceRole.NAVIGATION_DOCK).bottomAlpha==102
            &&result.materialFor(SurfaceRole.NAVIGATION_DOCK).highlight==0xd9ffffff,
            "omitted role material fields inherit common material values");
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("original")!=null,
            "existing Original theme loads with legacy surfaces");

        String component=files.get("material_auto_cowork/components.json");
        String inherited=component.replace("\"panel\": \"flat\"","\"panel\": \"glass\"")
            .replace("\n}",",\n  \"surfaceMaterials\": {\"panel\": {\"radius\": 19, \"topAlpha\": 99}}\n}");
        files.put("material_auto_cowork/components.json",inherited);
        ThemeSpec explicit=ThemeCatalog.fromJsonDocuments(catalog,files).find("material_auto_cowork");
        check(explicit!=null&&explicit.materialFor(SurfaceRole.PANEL).glass()
            &&explicit.materialFor(SurfaceRole.PANEL).radius==19,
            "role overrides resolve explicit style and radius");

        String withoutOverrides=component.replace("\"navigationButton\": \"flat\",\n","")
            .replace("\"controlButton\": \"flat\",\n","")
            .replace("\"mediaButton\": \"flat\",\n","")
            .replace("\"mediaContainer\": \"flat\",\n","")
            .replace("\"navigationDock\": \"flat\",\n","")
            .replace("\"dataCard\": \"flat\",\n","")
            .replace("\"gearCard\": \"flat\",\n","")
            .replace("\"panel\": \"flat\",\n","")
            .replace(",\n  \"surfaceStyles\": {\n  }","")
            .replace(",\n  \"surfaceStyles\": {\n    \"settingsGroup\": \"flat\"\n  }","");
        files.put("material_auto_cowork/components.json",withoutOverrides);
        ThemeSpec fallback=ThemeCatalog.fromJsonDocuments(catalog,files).find("material_auto_cowork");
        check(fallback!=null&&fallback.materialFor(SurfaceRole.PANEL).style.equals("flat"),
            "existing theme with no role overrides uses common flat material");

        files.put("material_auto_cowork/components.json",component.replace("\"panel\": \"flat\"","\"panel\": \"gloss\""));
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("material_auto_cowork")==null,
            "unsupported role style is rejected");
        files.put("material_auto_cowork/components.json",component.replace("\n}",",\n  \"surfaceMaterials\": {\"panel\": {\"unknown\": 1}}\n}"));
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("material_auto_cowork")==null,
            "unknown role material field is rejected");

        String parent=files.get("f1_2/components.json");
        files.put("f1_2/components.json",parent.replace("\"radius\": 24","\"radius\": -5"));
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("f1_2")==null,"negative role radius is rejected");
        files.put("f1_2/components.json",parent.replace("\"radius\": 24","\"radius\": 0"));
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("f1_2")==null,"zero role radius is rejected");
        files.put("f1_2/components.json",parent.replace("\"radius\": 32","\"radius\": 0"));
        check(ThemeCatalog.fromJsonDocuments(catalog,files).find("f1_2")==null,"zero common radius is rejected");
        System.out.println("PASS surface material override, fallback and existing-theme compatibility");
    }
}
