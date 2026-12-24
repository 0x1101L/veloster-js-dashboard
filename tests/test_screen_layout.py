import pathlib
import subprocess
import sys
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "studio"))
from java_tools import java_tools

HARNESS = r'''
import java.util.*;
import com.veloster.dashboard.engine.screen.*;
public class ScreenHarness {
 static Map<String,Object> json(String s) { return ScreenJson.requireObject(ScreenJson.parse(s)); }
 static void ok(boolean b) { if(!b) throw new AssertionError(); }
 static void fail(Runnable r) { try { r.run(); throw new AssertionError("accepted invalid input"); } catch(IllegalArgumentException expected) {} }
 static void near(float a,float b) { if(Math.abs(a-b)>0.001f) throw new AssertionError(a+" != "+b); }
 static ScreenLayoutSpec spec(String nodes) { return new ScreenLayoutSpec(json("{\"schemaVersion\":1,\"screenId\":\"shell\",\"rootId\":\"r\",\"nodes\":"+nodes+"}")); }
 static class Source implements ScreenAssetSource { Map<String,String> files=new HashMap<String,String>(); public boolean exists(String p){return files.containsKey(p);} public String readText(String p){return files.get(p);} }
 public static void main(String[] args) throws Exception {
  final String[] ids={"shell","overview","f1","graphs","gauges","performance","pit","media_bar"}; Source s=new Source(); StringBuilder cat=new StringBuilder("{\"schemaVersion\":1,\"screens\":{");
  for(int i=0;i<ids.length;i++) { if(i>0) cat.append(','); cat.append('"').append(ids[i]).append("\":\"").append(ids[i]).append(".json\""); s.files.put("screens/"+ids[i]+".json","{\"schemaVersion\":1,\"screenId\":\""+ids[i]+"\",\"rootId\":\"r\",\"nodes\":{\"r\":{\"widgetType\":\"box\",\"layoutMode\":\"box\",\"padding\":{\"left\":2,\"right\":3},\"children\":[\"a\"]},\"a\":{\"widgetType\":\"text\"}}}"); }
  s.files.put("screens/catalog.json",cat.append("}}").toString()); ScreenLayoutCatalog catalog=ScreenLayoutCatalog.load(s); ok(catalog.screens.size()==8);
  s.files.put("parent.json","{\"schemaVersion\":1,\"nodes\":{\"r\":{\"padding\":{\"left\":5}}}}"); s.files.put("current.json","{\"schemaVersion\":1,\"screenId\":\"shell\",\"nodes\":{\"r\":{\"padding\":{\"top\":7}}}}");
  ScreenLayoutSpec merged=catalog.loadMerged(s,"shell",Arrays.asList("parent.json","current.json")); near(merged.nodes.get("r").padding.left,5); near(merged.nodes.get("r").padding.right,3); near(merged.nodes.get("r").padding.top,7);
  Map<String,ScreenLayoutSpec.ComputedRect> bounds=merged.computeBounds(4,10); near(bounds.get("a").x,2.5f); near(bounds.get("a").width,0); near(bounds.get("a").height,3);
  ScreenLayoutSpec row=spec("{\"r\":{\"widgetType\":\"box\",\"layoutMode\":\"row\",\"gap\":{\"horizontal\":2},\"children\":[\"a\",\"b\"]},\"a\":{\"widgetType\":\"text\"},\"b\":{\"widgetType\":\"text\",\"grid\":{\"columnSpan\":2}}}"); bounds=row.computeBounds(32,10); near(bounds.get("a").width,10); near(bounds.get("b").x,12); near(bounds.get("b").width,20);
  ScreenLayoutSpec column=spec("{\"r\":{\"widgetType\":\"box\",\"layoutMode\":\"column\",\"gap\":{\"vertical\":2},\"children\":[\"a\",\"b\"]},\"a\":{\"widgetType\":\"text\"},\"b\":{\"widgetType\":\"text\"}}"); bounds=column.computeBounds(10,22); near(bounds.get("b").y,12);
  ScreenLayoutSpec grid=spec("{\"r\":{\"widgetType\":\"box\",\"layoutMode\":\"grid\",\"grid\":{\"columns\":2,\"rows\":2,\"columnWeights\":[1,3],\"rowWeights\":[2,1]},\"children\":[\"a\"]},\"a\":{\"widgetType\":\"text\",\"grid\":{\"column\":1,\"row\":0,\"rowSpan\":2}}}"); bounds=grid.computeBounds(40,30); near(bounds.get("a").x,10); near(bounds.get("a").width,30); near(bounds.get("a").height,30);
  ScreenLayoutSpec abs=spec("{\"r\":{\"widgetType\":\"box\",\"layoutMode\":\"absolute\",\"padding\":{\"left\":2},\"children\":[\"a\"]},\"a\":{\"widgetType\":\"text\",\"rect\":{\"x\":3,\"y\":4,\"width\":5,\"height\":6}}}"); near(abs.computeBounds(20,20).get("a").x,5);
  final String[] invalid={"{\"a\":1,\"a\":2}","01","1e999","{} trailing","\"\n\""}; for(final String v:invalid) fail(new Runnable(){public void run(){ScreenJson.parse(v);}});
  final String[] paths={"../a","/a","a//b","a/../b","a\\b"}; for(final String p:paths) fail(new Runnable(){public void run(){ScreenAssetSource.Paths.validate(p);}});
  final String[] badNodes={"{\"r\":{\"widgetType\":\"text\",\"color\":1}}", "{\"r\":{\"widgetType\":\"text\",\"padding\":{}}}","{\"r\":{\"widgetType\":\"box\",\"children\":[\"missing\"]}}", "{\"r\":{\"widgetType\":\"box\",\"children\":[\"a\"]},\"a\":{\"widgetType\":\"box\",\"children\":[\"r\"]}}", "{\"r\":{\"widgetType\":\"box\",\"children\":[\"a\",\"b\"]},\"a\":{\"widgetType\":\"box\",\"children\":[\"b\"]},\"b\":{\"widgetType\":\"text\"}}"}; for(final String v:badNodes) fail(new Runnable(){public void run(){spec(v);}});
  ScreenRenderPipeline.Step[] steps=ScreenRenderPipeline.Step.values(); for(int state=-1;state<8;state++) for(int target=0;target<8;target++) { ScreenRenderPipeline p=new ScreenRenderPipeline(); for(int i=0;i<=state;i++) p.advanceTo(steps[i]); boolean valid=state<0?target==0:target==state+1||target==1||state==7&&target==5; try { p.advanceTo(steps[target]); if(!valid) throw new AssertionError("invalid transition accepted"); } catch(IllegalStateException e) { if(valid) throw e; } }
  System.out.println("screen harness passed");
 }
}
'''

class ScreenLayoutTest(unittest.TestCase):
    def test_host_harness(self):
        java, javac = java_tools()
        sources = sorted((ROOT / "engine/screen/src").rglob("*.java"))
        with tempfile.TemporaryDirectory() as directory:
            harness = pathlib.Path(directory) / "ScreenHarness.java"
            harness.write_text(HARNESS, encoding="utf-8")
            subprocess.run([javac, "-encoding", "UTF-8", "-d", directory, *map(str, sources), str(harness)], check=True)
            result = subprocess.run([java, "-cp", directory, "ScreenHarness"], check=True, capture_output=True, text=True)
            self.assertIn("screen harness passed", result.stdout)

    def test_isolation(self):
        for path in (ROOT / "engine/screen/src").rglob("*.java"):
            text = path.read_text(encoding="utf-8")
            for forbidden in ("import android.", "import org.json", "canvastheme", "java.nio.file", "java.util.stream", "StandardCharsets", "Optional<", "Objects.", "String.join", " -> ", "::"):
                self.assertNotIn(forbidden, text, str(path))
            for package in ("theme", "vehicle", "view"):
                self.assertNotIn("import com.veloster.dashboard." + package, text)

if __name__ == "__main__":
    unittest.main()
