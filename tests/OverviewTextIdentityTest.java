import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.overview.OverviewLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OverviewTextIdentityTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static String read(Path path)throws Exception{return new String(Files.readAllBytes(path),StandardCharsets.UTF_8);}
    private static String card(String id,int column){
        return "{\"id\":\""+id+"\",\"source\":7,\"column\":"+column+",\"row\":0,\"columnSpan\":1,\"rowSpan\":1}";
    }
    private static String overview(String cards){
        return "{\"overview\":{\"grid\":{\"columns\":5,\"rows\":4,\"itemGapX\":8,\"itemGapY\":0},\"cards\":["+cards+"]}}";
    }
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(System.getProperty("dashboard.test.themes"));
        String catalog=read(root.resolve("catalog.json"));
        Matcher ids=Pattern.compile("\"([a-z][a-z0-9_]*)\"").matcher(catalog.substring(catalog.indexOf("\"themeIds\"")+11));
        Map<String,String> docs=new LinkedHashMap<String,String>();
        while(ids.find()){
            String id=ids.group(1);Path folder=root.resolve(id);String manifest=read(folder.resolve("manifest.json"));docs.put(id,manifest);
            Matcher files=Pattern.compile("\"[a-zA-Z0-9_]+\"\\s*:\\s*\"([^\"]+\\.json)\"").matcher(manifest.substring(manifest.indexOf("\"files\"")+7));
            while(files.find())docs.put(id+"/"+files.group(1),read(folder.resolve(files.group(1))));
        }
        String fonts=docs.get("f1_2/fonts.json")
            .replace("\"scopes\": {", "\"scopes\": {\"overview.instance.speed_a\":{\"sizeScale\":130},")
            .replace("\"elements\": {", "\"elements\": {\"overview.instance.speed_a.value\":{\"weight\":500},\"overview.instance.speed_b.value\":{\"weight\":700},");
        docs.put("f1_2/fonts.json",fonts);
        docs.put("f1_2/layouts/overview.json",overview(card("speed_a",0)+","+card("speed_b",1)));
        ThemeSpec theme=ThemeCatalog.fromJsonDocuments(catalog,docs).find("f1_2");
        check(theme!=null,"theme with duplicate sources loads");
        OverviewLayout layout=new OverviewLayout();layout.theme(theme);
        check(layout.signalAt(0)==layout.signalAt(1),"both cards use the same signal");
        check("speed_a".equals(layout.textInstanceIdAt(0))&&"speed_b".equals(layout.textInstanceIdAt(1)),"each card has its own identity");
        check(theme.effectiveTextStyle("overview.instance.speed_a.value","overview").weight==500
              &&theme.effectiveTextStyle("overview.instance.speed_b.value","overview").weight==700,"individual styles remain distinct");
        ThemeSpec.TextStyle inherited=theme.effectiveTextStyle("overview.instance.speed_a.value","overview","overview.card.standard",
            "@element:overview.signal.7.value","overview.instance.speed_a");
        check("pretendard".equals(inherited.fontId)&&inherited.weight==500&&inherited.sizeScale==130,
            "card inherits signal value style, then its scope and individual element override independently");
        check(layout.selectableCardIds().length==2&&layout.selectedCardIndex("speed_a")==0&&layout.selectedCardIndex("speed_b")==1,"duplicate signals remain separately selectable");
        boolean ambiguous=false;try{layout.configuredSignals(new int[]{7});}catch(IllegalArgumentException expected){ambiguous=true;}
        check(ambiguous&&layout.configuredSignals()==null,"ambiguous legacy signals do not select an arbitrary card or mutate the layout");
        layout.configuredCards(new String[]{"speed_b"},new int[]{7});
        check(layout.selectedCardIndex("speed_a")==-1&&layout.selectedCardIndex("speed_b")==0,"one of two identical signals can be removed independently");
        layout.configuredCards(new String[]{"speed_b","speed_a"},new int[]{7,7});
        check("speed_b".equals(layout.textInstanceIdAt(0))&&"speed_a".equals(layout.textInstanceIdAt(1)),"a removed card can be restored by its own ID");
        layout.configuredSignals(null);
        layout.moveUp(1);
        check("speed_b".equals(layout.textInstanceIdAt(0))&&"speed_a".equals(layout.textInstanceIdAt(1)),"runtime order moves identities even when source numbers match");
        OverviewLayout restored=new OverviewLayout();restored.theme(theme);
        restored.configuredCards(layout.configuredCardIds(),layout.configuredSignals());
        check("speed_b".equals(restored.textInstanceIdAt(0))&&"speed_a".equals(restored.textInstanceIdAt(1)),"saved card order can be restored without guessing from signal numbers");
        restored.profile(false,true,false);
        restored.configuredCards(new String[]{"speed_b","speed_a"},new int[]{0,7});
        restored.theme(theme);
        check(restored.signalAt(0)==0&&"speed_b".equals(restored.textInstanceIdAt(0)),"a user-selected signal remains associated with its card after restore and refresh");
        docs.put("f1_2/layouts/overview.json",overview(card("speed_b",0)+","+card("speed_a",1)));
        theme=ThemeCatalog.fromJsonDocuments(catalog,docs).find("f1_2");layout.theme(theme);
        check("speed_b".equals(layout.textInstanceIdAt(0))&&"speed_a".equals(layout.textInstanceIdAt(1)),"identity follows the card after rearrangement");
        check(theme.effectiveTextStyle("overview.instance."+layout.textInstanceIdAt(0)+".value","overview").weight==700,"style follows its card after rearrangement");
        docs.put("f1_2/layouts/overview.json",overview(card("speed_b",0)));
        theme=ThemeCatalog.fromJsonDocuments(catalog,docs).find("f1_2");layout.theme(theme);
        check(layout.count()==1&&"speed_b".equals(layout.textInstanceIdAt(0)),"deleted card IDs are discarded while valid customized cards remain aligned");
        OverviewLayout legacy=new OverviewLayout();legacy.theme(theme);legacy.configuredSignals(new int[]{7});
        check("speed_b".equals(legacy.textInstanceIdAt(0))&&legacy.configuredCardIds().length==1,"unique legacy signal maps to the only matching card ID");
        boolean missing=false;try{legacy.configuredSignals(new int[]{0});}catch(IllegalArgumentException expected){missing=true;}
        check(missing&&"speed_b".equals(legacy.textInstanceIdAt(0)),"unmatched legacy signals do not overwrite an existing card selection");
        System.out.println("PASS OverviewTextIdentityTest");
    }
}
