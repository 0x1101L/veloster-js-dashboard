"""Host contract tests for the graph role in the independent widget engine."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
sys.path.insert(0, str(ROOT / "tests"))


class WidgetGraphEngineTests(unittest.TestCase):
    def test_graph_segment_clipping_avoids_per_segment_temporary_arrays(self):
        source = (ENGINE / "plugins/GraphWidgetPlugin.java").read_text(encoding="utf-8")
        clipping = source.split("private void drawClippedLine(", 1)[1].split(
            "private float clamp(", 1
        )[0]
        self.assertNotIn("float[]", clipping, "segment clipping should not allocate arrays per line")

    def test_graph_series_orders_samples_and_applies_timestamp_status_policy(self):
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-graph-series-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode { CLAMP } }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public void postTranslate(float x,float y){} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public enum Align { LEFT, CENTER, RIGHT } public int color; public float strokeWidth, textSize; public Style style=Style.FILL; public Align align=Align.LEFT; public Typeface type=Typeface.DEFAULT; public Paint(int f){} public void setStyle(Style s){style=s;} public Style getStyle(){return style;} public void setColor(int c){color=c;} public int getColor(){return color;} public void setStrokeWidth(float w){strokeWidth=w;} public float getStrokeWidth(){return strokeWidth;} public void setTextSize(float s){textSize=s;} public float getTextSize(){return textSize;} public Align getTextAlign(){return align;} public void setTextAlign(Align a){align=a;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics m=new FontMetrics();m.ascent=-textSize*.8f;m.descent=textSize*.2f;return m;} }",
                "Canvas.java": "package android.graphics; import java.util.*; public class Canvas { public void drawRect(float l,float t,float r,float b,Paint p){} public void translate(float x,float y){} public void scale(float x,float y){} public final List<String> lines=new ArrayList<String>(); public final List<String> clips=new ArrayList<String>(); public final List<String> events=new ArrayList<String>(); public Canvas(int w,int h){} public int save(){events.add(\"save\");return 1;} public void restoreToCount(int n){events.add(\"restore:\"+n);} public void clipRect(RectF r){clips.add(r.left+\",\"+r.top+\",\"+r.right+\",\"+r.bottom);events.add(\"clip\");} public void clipRect(float l,float t,float r,float b){clipRect(new RectF(l,t,r,b));} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF s,RectF d,Paint p){} public void drawCircle(float x,float y,float r,Paint p){} public void drawLine(float x,float y,float xx,float yy,Paint p){lines.add(x+\",\"+y+\",\"+xx+\",\"+yy+\",\"+p.getColor()+\",\"+p.getStrokeWidth());events.add(\"line\");} public void drawRoundRect(RectF r,float a,float b,Paint p){} public void drawArc(RectF r,float a,float b,boolean u,Paint p){} public void drawText(String t,float x,float y,Paint p){} public void drawColor(int c){} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void addRoundRect(RectF r,float x,float y,Direction d){} public void reset(){} }",
                "Bitmap.java": "package android.graphics; public class Bitmap { public int getWidth(){return 10;} public int getHeight(){return 10;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            }
            sources = []
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            metrics = out / "com/veloster/dashboard/theme/ThemeTextMetrics.java"
            metrics.parent.mkdir(parents=True)
            metrics.write_text("package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){return null;} }", encoding="utf-8")
            sources.append(metrics)
            names = ("GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "MaterialSurfaceTokens", "LiquidGlassOptics", "WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "BoxWidget", "TextWidget", "CanvasWidgetEngine")
            sources.extend(next(ENGINE.rglob(name + ".java")) for name in names)
            plugins = ENGINE / "plugins"
            plugin_names = ("WidgetPlugin", "GraphWidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader")
            sources.extend(plugins / (name + ".java") for name in plugin_names)
            sources.append(ENGINE / "tree/WidgetNode.java")
            harness = out / "GraphSeriesContractTest.java"
            harness.write_text('''import android.graphics.*;import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.GraphSample; import com.veloster.dashboard.engine.canvas.widget.GraphSeries; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.widget.GraphWidget; import com.veloster.dashboard.engine.canvas.style.GraphStyle; import com.veloster.dashboard.engine.canvas.style.WidgetStyle;import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class GraphSeriesContractTest {
 public static void main(String[] args){
  GraphSeries s=new GraphSeries(new GraphSample[]{new GraphSample(30,3,"normal"),new GraphSample(10,1,"normal"),new GraphSample(20,2,"stale"),new GraphSample(30,4,"normal"),new GraphSample(40,Float.NaN,"normal"),new GraphSample(50,5,"missing")});
  if(s.size()!=5||s.sample(0).timestampMillis!=10||s.sample(2).value!=4||s.sample(1).isValid()||s.sample(3).isValid()||s.sample(4).isValid())throw new AssertionError("series ordering, duplicate, or status policy");
  GraphWidget allInvalid=GraphWidget.fromSeries(0,0,10,10,new GraphSeries(new GraphSample[]{new GraphSample(123456789,1,"missing"),new GraphSample(123456799,2,"stale")}));
  if(allInvalid.xAt(0)!=0||allInvalid.xAt(1)!=10)throw new AssertionError("first sample origin");
  GraphWidget maxBoundary=GraphWidget.fromSeries(0,0,10,10,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(1L<<24,1,"normal")}));
  if(maxBoundary.xAt(0)!=0||maxBoundary.xAt(1)!=(1<<24))throw new AssertionError("2^24 ms boundary must remain exact");
  boolean spanRejected=false;
  try{GraphWidget.fromSeries(0,0,10,10,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample((1L<<24)+1,1,"normal")}));}catch(IllegalArgumentException expected){spanRejected=true;}
  if(!spanRejected)throw new AssertionError("span above 2^24 ms must be rejected");
  GraphWidget nearMax=GraphWidget.fromSeries(0,0,10,10,new GraphSeries(new GraphSample[]{new GraphSample(Long.MAX_VALUE-10,0,"normal"),new GraphSample(Long.MAX_VALUE,1,"normal")}));
  if(nearMax.xAt(0)!=0||nearMax.xAt(1)!=10)throw new AssertionError("near Long.MAX_VALUE delta must not overflow");
  boolean longSpanRejected=false;
  try{GraphWidget.fromSeries(0,0,10,10,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(Long.MAX_VALUE,1,"normal")}));}catch(IllegalArgumentException expected){longSpanRejected=true;}
  if(!longSpanRejected)throw new AssertionError("Long.MAX_VALUE span must be rejected");
  GraphSeries plotted=new GraphSeries(new GraphSample[]{new GraphSample(1,0,"normal"),new GraphSample(2,10,"normal"),new GraphSample(3,0,"stale"),new GraphSample(4,10,"normal")});
  CanvasWidgetEngine engine=new CanvasWidgetEngine(); Canvas canvas=new Canvas(120,80);
  engine.drawTree(canvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,new GraphSeries(new GraphSample[]{new GraphSample(1,0,"normal"),new GraphSample(2,5,"normal"),new GraphSample(3,10,"normal"),new GraphSample(4,-5,"normal"),new GraphSample(5,15,"normal")})),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(canvas.lines.size()!=7||!canvas.lines.get(3).startsWith("10.0,60.0,35.0,35.0,")||!canvas.lines.get(4).startsWith("35.0,35.0,60.0,10.0,")||!canvas.lines.get(5).startsWith("60.0,10.0,85.0,60.0,")||!canvas.lines.get(6).startsWith("85.0,60.0,110.0,10.0,"))throw new AssertionError("explicit graph min/mid/max and clamped out-of-range coordinates: "+canvas.lines);
  GraphWidget windowGraph=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39999,0,"normal"),new GraphSample(40000,1,"normal"),new GraphSample(41000,2,"normal"),new GraphSample(99000,3,"normal"),new GraphSample(100000,4,"normal"),new GraphSample(100001,5,"normal")}));
  Canvas windowCanvas=new Canvas(120,80);engine.drawTree(windowCanvas,WidgetNode.graph(windowGraph,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(windowGraph.sampleCount()!=5||windowCanvas.lines.size()!=6||!windowCanvas.lines.get(3).startsWith("10.0,55.0,10.0,55.0,")||!windowCanvas.lines.get(4).startsWith("10.0,55.0,11.666667,50.0,")||!windowCanvas.lines.get(5).startsWith("108.333336,45.0,110.0,40.0,"))throw new AssertionError("fixed 60s window preserves a <=2s boundary predecessor, inclusive/excluded samples and gap policy: "+windowCanvas.lines);
  boolean badDuration=false;try{GraphWidget.fromWindowSeries(0,0,10,10,10000,0,new GraphSeries(new GraphSample[0]));}catch(IllegalArgumentException expected){badDuration=true;}
  if(!badDuration)throw new AssertionError("non-positive explicit time window must reject");
  boolean badNow=false;try{GraphWidget.fromWindowSeries(0,0,10,10,-1,60000,new GraphSeries(new GraphSample[0]));}catch(IllegalArgumentException expected){badNow=true;}
  if(!badNow)throw new AssertionError("negative now must reject");
  GraphWidget earlyWindow=GraphWidget.fromWindowSeries(0,0,100,50,10000,60000,new GraphSeries(new GraphSample[]{new GraphSample(6000,0,"normal"),new GraphSample(8000,5,"normal"),new GraphSample(10000,10,"normal")}));
  if(earlyWindow.xAt(0)!=56000||earlyWindow.xAt(2)!=60000||earlyWindow.timestampWindowDuration()!=60000)throw new AssertionError("early-epoch window must keep its full labelled duration");
  Canvas earlyWindowCanvas=new Canvas(120,80);engine.drawTree(earlyWindowCanvas,WidgetNode.graph(earlyWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(earlyWindowCanvas.lines.size()!=5||!earlyWindowCanvas.lines.get(4).startsWith("96.666664,25.0,100.0,0.0,"))throw new AssertionError("early-epoch now sample must map to the right edge: "+earlyWindowCanvas.lines);
  GraphWidget exactWindow=GraphWidget.fromWindowSeries(0,0,10,10,1L<<24,1L<<24,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(1L<<24,1,"normal")}));
  if(exactWindow.xAt(0)!=0||exactWindow.xAt(1)!=(1<<24)||exactWindow.timestampWindowDuration()!=(1<<24))throw new AssertionError("maximum exact fixed window must preserve its time axis");
  boolean oversizedWindowRejected=false;try{GraphWidget.fromWindowSeries(0,0,10,10,Long.MAX_VALUE,Long.MAX_VALUE,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(Long.MAX_VALUE,1,"normal")}));}catch(IllegalArgumentException expected){oversizedWindowRejected=true;}
  if(!oversizedWindowRejected)throw new AssertionError("window beyond exact float millisecond span must reject rather than change to index coordinates");
  GraphWidget longWindow=GraphWidget.fromWindowSeries(10,10,100,50,300000,300000,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(2000,1,"normal"),new GraphSample(298000,9,"normal"),new GraphSample(300000,10,"normal")}));
  Canvas longWindowCanvas=new Canvas(120,80);engine.drawTree(longWindowCanvas,WidgetNode.graph(longWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(longWindow.sampleCount()!=4||!longWindow.hasTimestampGapPolicy()||longWindow.timestampWindowDuration()!=300000||longWindowCanvas.lines.size()!=5||!longWindowCanvas.lines.get(3).startsWith("10.0,60.0,10.666667,55.0,")||!longWindowCanvas.lines.get(4).startsWith("109.333336,15.0,110.0,10.0,"))throw new AssertionError("300s window must preserve full timeline and legacy gap breaks through tree drawing: "+longWindowCanvas.lines);
  GraphWidget edgeWindow=GraphWidget.fromWindowSeries(10,10,100,50,Long.MAX_VALUE,10000,new GraphSeries(new GraphSample[]{new GraphSample(Long.MAX_VALUE-10000,0,"normal"),new GraphSample(Long.MAX_VALUE-8000,1,"normal"),new GraphSample(Long.MAX_VALUE-2000,9,"normal"),new GraphSample(Long.MAX_VALUE,10,"normal")}));
  Canvas edgeWindowCanvas=new Canvas(120,80);engine.drawTree(edgeWindowCanvas,WidgetNode.graph(edgeWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(edgeWindow.timestampWindowDuration()!=10000||edgeWindowCanvas.lines.size()!=5||!edgeWindowCanvas.lines.get(3).startsWith("10.0,60.0,30.0,55.0,")||!edgeWindowCanvas.lines.get(4).startsWith("90.0,15.0,110.0,10.0,"))throw new AssertionError("window arithmetic near Long.MAX_VALUE must preserve the fixed right edge: "+edgeWindowCanvas.lines);
  GraphWidget emptyWindow=GraphWidget.fromWindowSeries(10,10,100,50,60000,60000,new GraphSeries(new GraphSample[0]));
  Canvas emptyWindowCanvas=new Canvas(120,80);engine.drawTree(emptyWindowCanvas,WidgetNode.graph(emptyWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(emptyWindow.sampleCount()!=0||emptyWindowCanvas.lines.size()!=3)throw new AssertionError("empty fixed window draws grid only: "+emptyWindowCanvas.lines);
  GraphWidget singleWindow=GraphWidget.fromWindowSeries(10,10,100,50,60000,60000,new GraphSeries(new GraphSample[]{new GraphSample(60000,5,"normal")}));
  Canvas singleWindowCanvas=new Canvas(120,80);engine.drawTree(singleWindowCanvas,WidgetNode.graph(singleWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(singleWindow.sampleCount()!=1||singleWindowCanvas.lines.size()!=3)throw new AssertionError("single-sample fixed window draws grid only: "+singleWindowCanvas.lines);
  GraphWidget zeroNow=GraphWidget.fromWindowSeries(10,10,100,50,0,60000,new GraphSeries(new GraphSample[]{new GraphSample(0,5,"normal")}));
  Canvas zeroNowCanvas=new Canvas(120,80);engine.drawTree(zeroNowCanvas,WidgetNode.graph(zeroNow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(zeroNow.sampleCount()!=1||zeroNow.timestampWindowDuration()!=60000||zeroNowCanvas.lines.size()!=3)throw new AssertionError("now=0 fixed window must be empty-span-safe and draw no data segment: "+zeroNowCanvas.lines);
  GraphWidget outsideOnly=GraphWidget.fromWindowSeries(10,10,100,50,60000,60000,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(59998,10,"normal"),new GraphSample(60001,5,"normal")}));
  Canvas outsideCanvas=new Canvas(120,80);engine.drawTree(outsideCanvas,WidgetNode.graph(outsideOnly,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(outsideOnly.sampleCount()!=2||outsideOnly.xAt(0)!=0||outsideOnly.xAt(1)!=59998||outsideCanvas.lines.size()!=3)throw new AssertionError("out-of-window sample is filtered and remaining 59998ms gap does not connect: "+outsideCanvas.lines);
  GraphWidget boundaryGap=GraphWidget.fromWindowSeries(10,10,100,50,60000,60000,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(2000,2,"normal"),new GraphSample(4001,4,"normal"),new GraphSample(6001,6,"normal"),new GraphSample(60000,10,"normal")}));
  Canvas boundaryGapCanvas=new Canvas(120,80);engine.drawTree(boundaryGapCanvas,WidgetNode.graph(boundaryGap,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(boundaryGapCanvas.lines.size()!=5||!boundaryGapCanvas.lines.get(3).startsWith("10.0,60.0,13.333334,50.0,")||!boundaryGapCanvas.lines.get(4).startsWith("16.668333,40.0,20.001667,29.999998,"))throw new AssertionError("fixed-window exact 2000ms connects; 2001ms and out-of-window segments split: "+boundaryGapCanvas.lines);
  GraphSeries crossingWindowSeries=new GraphSeries(new GraphSample[]{new GraphSample(38000,4,"normal"),new GraphSample(40000,5,"normal"),new GraphSample(42000,6,"normal")});
  GraphWidget crossingWindow=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,crossingWindowSeries);
  Canvas crossingCanvas=new Canvas(120,80);engine.drawTree(crossingCanvas,WidgetNode.graph(crossingWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(crossingWindow.sampleCount()!=3||crossingWindow.xAt(0)!=-2000||crossingWindow.xAt(1)!=0||crossingWindow.xAt(2)!=2000||crossingCanvas.lines.size()!=5||!crossingCanvas.lines.get(3).startsWith("10.0,35.0,10.0,35.0,"))throw new AssertionError("fixed-window segment is clipped at the visible left boundary: "+crossingCanvas.lines);
  if(crossingCanvas.clips.size()!=1||!crossingCanvas.clips.get(0).equals("10.0,10.0,110.0,60.0"))throw new AssertionError("graph data segments must be clipped to the graph plot bounds: "+crossingCanvas.clips);
  if(crossingCanvas.events.size()!=8||!crossingCanvas.events.get(3).equals("save")||!crossingCanvas.events.get(4).equals("clip")||!crossingCanvas.events.get(7).equals("restore:1"))throw new AssertionError("graph clip must enclose line draws and restore canvas afterward: "+crossingCanvas.events);
  GraphWidget halfCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39000,0,"normal"),new GraphSample(41000,10,"normal")}));
  Canvas halfCanvas=new Canvas(120,80);engine.drawTree(halfCanvas,WidgetNode.graph(halfCrossing,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(halfCanvas.lines.size()!=4||!halfCanvas.lines.get(3).startsWith("10.0,35.0,11.666667,10.0,"))throw new AssertionError("boundary-crossing pair must begin at interpolated value 5: "+halfCanvas.lines);
  float boundaryValue=0+(10-0)*(1000f/2000f);
  if(boundaryValue!=5f)throw new AssertionError("left graph boundary must intersect crossing segment at value 5: "+boundaryValue);
  GraphWidget boundaryOnly=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39000,0,"normal"),new GraphSample(41000,10,"normal")}));
  Canvas boundaryOnlyCanvas=new Canvas(120,80);
  engine.drawTree(boundaryOnlyCanvas,WidgetNode.of("box",new BoxWidget(10,10,100,50),WidgetStyle.of(0xff000000,0xff000000,0,0)),new Paint(3));
  engine.drawTree(boundaryOnlyCanvas,WidgetNode.graph(boundaryOnly,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(boundaryOnlyCanvas.lines.size()!=4||!boundaryOnlyCanvas.lines.get(3).startsWith("10.0,35.0,11.666667,10.0,"))throw new AssertionError("clipped left boundary segment must expose exact interpolated value 5: "+boundaryOnlyCanvas.lines);

  GraphWidget exactLeft=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(38000,4,"normal"),new GraphSample(40000,5,"normal"),new GraphSample(42000,6,"normal")}));
  if(exactLeft.sampleCount()!=3||exactLeft.xAt(0)!=-2000||exactLeft.xAt(1)!=0||exactLeft.xAt(2)!=2000)throw new AssertionError("sample exactly at left boundary remains included after the connected predecessor");
  GraphWidget brokenCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39000,4,"normal"),new GraphSample(41000,5,"normal",true)}));
  if(brokenCrossing.sampleCount()!=1||brokenCrossing.xAt(0)!=1000)throw new AssertionError("explicit breakBefore blocks boundary predecessor segment");
  GraphWidget missingCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39000,4,"missing"),new GraphSample(41000,5,"normal")}));
  GraphWidget staleCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(39000,4,"normal"),new GraphSample(41000,5,"stale")}));
  if(missingCrossing.sampleCount()!=1||staleCrossing.sampleCount()!=1)throw new AssertionError("missing or stale boundary samples cannot extend the visible series");
  GraphWidget farCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(37999,4,"normal"),new GraphSample(40000,5,"normal")}));
  if(farCrossing.sampleCount()!=1||farCrossing.xAt(0)!=0)throw new AssertionError("2001ms outside predecessor must not be included");
  GraphWidget outsideOnlyCrossing=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,new GraphSeries(new GraphSample[]{new GraphSample(37000,4,"normal"),new GraphSample(39000,5,"normal")}));
  if(outsideOnlyCrossing.sampleCount()!=0)throw new AssertionError("outside-only samples remain excluded");
  GraphWidget statusWindow=GraphWidget.fromWindowSeries(10,10,100,50,60000,60000,new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(10000,5,"missing"),new GraphSample(20000,6,"stale"),new GraphSample(30000,10,"normal")}));
  Canvas statusWindowCanvas=new Canvas(120,80);engine.drawTree(statusWindowCanvas,WidgetNode.graph(statusWindow,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(statusWindowCanvas.lines.size()!=3)throw new AssertionError("missing/stale samples in fixed window must not bridge adjacent segments: "+statusWindowCanvas.lines);
  boolean badAxisRejected=false;try{GraphStyle.of(0,0,0,-Float.MAX_VALUE,Float.MAX_VALUE,2);}catch(IllegalArgumentException expected){badAxisRejected=true;}
  if(!badAxisRejected)throw new AssertionError("finite axis endpoints with overflowing range must reject");
  canvas=new Canvas(120,80);
  engine.drawTree(canvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,plotted),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(canvas.lines.size()!=4||!canvas.lines.get(3).startsWith("10.0,60.0,43.333336,10.0,"))throw new AssertionError("tree graph dispatch or coordinates: "+canvas.lines);
  GraphSeries leadingMissing=new GraphSeries(new GraphSample[]{new GraphSample(0,9,"missing"),new GraphSample(10,0,"normal"),new GraphSample(20,10,"normal")});
  Canvas leadingCanvas=new Canvas(120,80);
  engine.drawTree(leadingCanvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,leadingMissing),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(leadingCanvas.lines.size()!=4||!leadingCanvas.lines.get(3).startsWith("60.0,60.0,110.0,10.0,"))throw new AssertionError("leading missing must not shift the first-sample time origin or draw a bridge: "+leadingCanvas.lines);
  GraphSeries missingAndStale=new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(10,7,"missing"),new GraphSample(20,10,"normal"),new GraphSample(30,7,"stale"),new GraphSample(40,5,"normal"),new GraphSample(50,0,"normal")});
  Canvas gapsCanvas=new Canvas(120,80);
  engine.drawTree(gapsCanvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,missingAndStale),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(gapsCanvas.lines.size()!=4||!gapsCanvas.lines.get(3).startsWith("90.0,35.0,110.0,60.0,"))throw new AssertionError("missing and stale gaps must break adjacent segments independently: "+gapsCanvas.lines);
  GraphSeries atTwoSeconds=new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(2000,10,"normal")});
  Canvas exactGapCanvas=new Canvas(120,80);
  engine.drawTree(exactGapCanvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,atTwoSeconds),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(exactGapCanvas.lines.size()!=4||!exactGapCanvas.lines.get(3).startsWith("10.0,60.0,110.0,10.0,"))throw new AssertionError("exactly 2000ms adjacent samples remain connected: "+exactGapCanvas.lines);
  GraphSeries overTwoSeconds=new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal"),new GraphSample(2001,10,"normal")});
  Canvas overGapCanvas=new Canvas(120,80);
  engine.drawTree(overGapCanvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,overTwoSeconds),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(overGapCanvas.lines.size()!=3)throw new AssertionError("a gap above 2000ms must not draw an inter-sample segment: "+overGapCanvas.lines);
  GraphWidget rawCoordinates=new GraphWidget(10,10,100,50,new float[]{0,2500},new float[]{0,10},new boolean[]{true,true});
  Canvas rawCanvas=new Canvas(120,80);
  engine.drawTree(rawCanvas,WidgetNode.graph(rawCoordinates,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(rawCanvas.lines.size()!=4||!rawCanvas.lines.get(3).startsWith("10.0,60.0,110.0,10.0,"))throw new AssertionError("raw-array x coordinates are not timestamps and must retain continuous rendering: "+rawCanvas.lines);
  GraphWidget rawExplicitBreak=new GraphWidget(10,10,100,50,new float[]{0,10},new float[]{0,10},new boolean[]{true,true},new boolean[]{false,true});
  Canvas rawBreakCanvas=new Canvas(120,80);
  engine.drawTree(rawBreakCanvas,WidgetNode.graph(rawExplicitBreak,GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(rawBreakCanvas.lines.size()!=3)throw new AssertionError("raw-array explicit breakBefore remains honored without timestamp gap policy: "+rawBreakCanvas.lines);
  GraphSeries explicitBreak=new GraphSeries(new GraphSample[]{new GraphSample(0,0,"normal",false),new GraphSample(10,10,"normal",true)});
  Canvas explicitBreakCanvas=new Canvas(120,80);
  engine.drawTree(explicitBreakCanvas,WidgetNode.graph(GraphWidget.fromSeries(10,10,100,50,explicitBreak),GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),new Paint(3));
  if(explicitBreakCanvas.lines.size()!=3)throw new AssertionError("explicit breakBefore must not connect otherwise valid adjacent samples: "+explicitBreakCanvas.lines);
  System.out.println("PASS graph tree dispatch and status gap contract");
 }
}''', encoding="utf-8")
            sources.append(harness)
            compiled = subprocess.run([javac, "-encoding", "UTF-8", "-source", "8", "-target", "8", "-d", folder, *map(str, sources)], capture_output=True, text=True, timeout=60)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run([java, "-cp", folder, "GraphSeriesContractTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS graph tree dispatch", result.stdout)


if __name__ == "__main__":
    unittest.main()
