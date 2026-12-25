import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeSpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextElementStyleTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static String read(Path path)throws Exception{return new String(Files.readAllBytes(path),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception {
        Path root=Paths.get(System.getProperty("dashboard.test.themes"));
        String catalog=read(root.resolve("catalog.json"));
        Matcher ids=Pattern.compile("\"([a-z][a-z0-9_]*)\"").matcher(catalog.substring(catalog.indexOf("\"themeIds\"")+11));
        Map<String,String> docs=new LinkedHashMap<String,String>();
        while(ids.find()){
            String id=ids.group(1);Path folder=root.resolve(id);String manifest=read(folder.resolve("manifest.json"));docs.put(id,manifest);
            Matcher files=Pattern.compile("\"[a-zA-Z0-9_]+\"\\s*:\\s*\"([^\"]+\\.json)\"").matcher(manifest.substring(manifest.indexOf("\"files\"")+7));
            while(files.find())docs.put(id+"/"+files.group(1),read(folder.resolve(files.group(1))));
        }
        String fonts=docs.get("f1_2/fonts.json");
        Map<String,String> actualDocs=new LinkedHashMap<String,String>(docs);
        String inheritedFont=fonts.replace("\"f1.speed.value\": {\n        \"weight\": 700\n      },", "\"f1.speed.value\": {\n        \"weight\": 700,\n        \"fontId\": \"inter_mono\"\n      },");
        inheritedFont=inheritedFont.replace("\"elements\": {","\"elements\": {\"test.element\":{\"weight\":700,\"sizeScale\":110},");
        docs.put("f1_2/fonts.json",fonts.replace("\"f1.speed.value\": {\n        \"weight\": 700,\n        \"fontId\": \"inter_mono\"\n      },", "\"f1.speed.value\": {\n        \"weight\": 700\n      },").replace("\"elements\": {","\"elements\": {\"test.element\":{\"weight\":700,\"sizeScale\":110},"));
        ThemeSpec theme=ThemeCatalog.fromJsonDocuments(catalog,docs).find("f1_2");
        check(theme!=null,"theme catalog loads with element overrides");
        check("pretendard".equals(theme.effectiveTextStyle("f1.speed.value").fontId)
            &&theme.textElementBold("f1.speed.value"),"F1 speed inherits the common font and retains its own weight");
        check("pretendard".equals(theme.effectiveTextStyle("f1.clock").fontId),"clock inherits the common font");
        check(theme.textElementBold("test.element"),"element weight override is independent");
        check(theme.textElementSize("test.element",20)==22f,"element size override is independent");
        System.out.println("PASS TextElementStyleTest");
    }
}
