"""Host contract tests for responsive layout primitives in the new widget engine."""
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
LAYOUT = ENGINE / "layout/WidgetLayout.java"
SOURCE_NAMES = (
    "WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter",
    "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "BoxWidget", "TextWidget", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "CanvasWidgetEngine",
)
PLUGIN_NAMES = (
    "WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin",
    "WidgetPluginRegistry", "WidgetPluginLoader",
)


class WidgetLayoutTests(unittest.TestCase):
    def test_layout_tree_builder_places_absolute_children_and_draw_tree_preserves_style(self):
        from tests.test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-tree-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public enum Align { LEFT,CENTER,RIGHT } private int color; private float textSize; private Style style=Style.FILL; private Align align=Align.LEFT; private Typeface type=Typeface.DEFAULT; public Paint(int f){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setStyle(Style s){style=s;} public Style getStyle(){return style;} public void setColor(int c){color=c;} public int getColor(){return color;} public float getStrokeWidth(){return 0;} public void setStrokeWidth(float f){} public void setTextSize(float f){textSize=f;} public float getTextSize(){return textSize;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics fm=new FontMetrics();fm.ascent=-textSize*.8f;fm.descent=textSize*.2f;return fm;} }",
                "Canvas.java": "package android.graphics; import java.util.*; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public final List<String> events=new ArrayList<String>(); public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){drawRoundRect(new RectF(a,b,c,d),0,0,p);} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF s,RectF d,Paint p){} public void drawCircle(float x,float y,float r,Paint p){} public void drawArc(RectF r,float s,float a,boolean c,Paint p){events.add(\"arc:\"+r.left+\",\"+r.top+\",\"+r.right+\",\"+r.bottom+\",\"+s+\",\"+a);} public void drawLine(float x,float y,float a,float b,Paint p){events.add(\"line:\"+x+\",\"+y+\",\"+a+\",\"+b);} public void drawRoundRect(RectF r,float x,float y,Paint p){events.add(\"box:\"+r.left+\",\"+r.top+\",\"+r.right+\",\"+r.bottom+\":\"+p.getColor());} public void drawText(String s,float x,float y,Paint p){events.add(\"text:\"+s+\",\"+x+\",\"+y+\",\"+p.getTextSize()+\",\"+p.getColor());} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void reset(){} public void addRoundRect(RectF r,float x,float y,Direction d){} }",
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 10;} public int getHeight(){return 10;} }",
            }
            sources = []
            stubs.update({
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode {CLAMP} }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            })
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            sources.extend(next(ENGINE.rglob(name + ".java")) for name in SOURCE_NAMES)
            sources.extend((ENGINE / "style/ImageStyle.java", ENGINE / "widget/ImageWidget.java"))
            sources.extend((ENGINE / "tree/WidgetNode.java", ENGINE / "core/WidgetScreenNode.java",
                            ENGINE / "core/WidgetScreenAdapter.java", ENGINE / "screen/F1WidgetScreenFactory.java",
                            LAYOUT,
                            ENGINE / "layout/WidgetTreeBuilder.java"))
            plugins = ENGINE / "plugins"
            sources.extend(plugins / (name + ".java") for name in PLUGIN_NAMES)
            sources.extend((ENGINE / "material/MaterialSurfaceTokens.java", ENGINE / "material/LiquidGlassOptics.java", ENGINE / "material/MaterialAutoMaterial.java", ENGINE / "material/LiquidGlassMaterial.java"))
            harness = out / "WidgetTreeContract.java"
            harness.write_text('''import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.WidgetScreenAdapter; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.core.WidgetScreenNode; import com.veloster.dashboard.engine.canvas.widget.TextWidget; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.widget.GaugeWidget; import com.veloster.dashboard.engine.canvas.layout.WidgetTreeBuilder; import com.veloster.dashboard.engine.canvas.style.GaugeStyle; import com.veloster.dashboard.engine.canvas.style.WidgetStyle; import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreenFactory;
import com.veloster.dashboard.engine.canvas.layout.WidgetTreeBuilder;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
import android.graphics.*;
public final class WidgetTreeContract {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static WidgetNode text(String value,float size,float baseline,int color){return WidgetNode.of("text",new TextWidget(10,baseline,"label",value,size),WidgetStyle.of(0,0,color,0,0));}
 public static void main(String[] args){
  WidgetNode root=WidgetTreeBuilder.row(new BoxWidget(0,0,300,120),WidgetStyle.of(0xff000000,0,0,0,0),text("A",12,5,0xff112233),text("B",20,9,0xff445566));
  check(root.children.size()==2,"row child count");
  TextWidget first=(TextWidget)root.children.get(0).widget,second=(TextWidget)root.children.get(1).widget;
  check(first.x==10&&first.baseline==5,"first child keeps parent-relative origin");
  check(second.x==160&&second.baseline==9,"second child gets second absolute cell origin");
  check(root.children.get(0).style.textColor==0xff112233&&root.children.get(1).style.textColor==0xff445566,"style preservation");
  WidgetNode nested=WidgetTreeBuilder.row(new BoxWidget(20,30,120,60),WidgetStyle.of(0,0,0,0,0),text("N",8,3,7));
  TextWidget nestedText=(TextWidget)nested.children.get(0).widget;
  check(nestedText.x==30&&nestedText.baseline==33,"nested position composes parent absolute origin");
  WidgetNode nestedLocal=WidgetTreeBuilder.row(new BoxWidget(0,0,120,60),WidgetStyle.of(0,0,0,0,0),text("NN",8,3,7));
  WidgetNode nestedParent=WidgetTreeBuilder.column(new BoxWidget(50,60,200,120),WidgetStyle.of(0,0,0,0,0),nestedLocal);
  WidgetNode nestedChild=nestedParent.children.get(0);
  check(nestedChild!=nestedLocal,"nested local tree is copied into the parent's coordinate space");
  WidgetNode nestedSmall=WidgetTreeBuilder.row(new BoxWidget(4,6,100,40),WidgetStyle.of(0,0,0,0,0),WidgetTreeBuilder.row(new BoxWidget(0,0,50,10),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(2,3,5,4),WidgetStyle.of(0xff123456,0,0,0,0)),text("S",8,5,44)),text("tail",8,2,55));
  WidgetNode nestedLarge=WidgetTreeBuilder.row(new BoxWidget(8,10,200,80),WidgetStyle.of(0,0,0,0,0),WidgetTreeBuilder.row(new BoxWidget(0,0,100,10),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(2,3,5,4),WidgetStyle.of(0xff123456,0,0,0,0)),text("S",8,5,44)),text("tail",8,2,55));
  BoxWidget nestedSmallRoot=(BoxWidget)nestedSmall.children.get(0).widget,nestedLargeRoot=(BoxWidget)nestedLarge.children.get(0).widget;
  BoxWidget nestedSmallBox=(BoxWidget)nestedSmall.children.get(0).children.get(0).widget,nestedLargeBox=(BoxWidget)nestedLarge.children.get(0).children.get(0).widget;
  TextWidget nestedSmallText=(TextWidget)nestedSmall.children.get(0).children.get(1).widget,nestedLargeText=(TextWidget)nestedLarge.children.get(0).children.get(1).widget;
  check(nestedSmallRoot.width==50&&nestedLargeRoot.width==100,"nested root reflows to both outer sizes");
  check(nestedSmallBox.x==6&&nestedLargeBox.x==10&&nestedSmallBox.width==25&&nestedLargeBox.width==50,"nested descendant bounds reflow once");
  check(nestedSmallText.x==39&&nestedLargeText.x==68&&nestedSmallText.baseline==11&&nestedLargeText.baseline==15,"nested text reflows without double translation: "+nestedSmallText.x+","+nestedLargeText.x+","+nestedSmallText.baseline+","+nestedLargeText.baseline);
  check(nestedSmall.children.get(0).children.get(0).style.fillColor==0xff123456&&nestedLarge.children.get(0).children.get(0).style.fillColor==0xff123456,"nested style survives both rebuilds");
  CanvasWidgetEngine renderer=new CanvasWidgetEngine();
  Canvas nestedSmallCanvas=new Canvas(240,120),nestedLargeCanvas=new Canvas(240,120);
  renderer.drawTree(nestedSmallCanvas,nestedSmall,new Paint(3));renderer.drawTree(nestedLargeCanvas,nestedLarge,new Paint(3));
  check(nestedSmallCanvas.events.contains("box:6.0,9.0,31.0,13.0:-15584170")&&nestedLargeCanvas.events.contains("box:10.0,13.0,60.0,17.0:-15584170")&&nestedSmallCanvas.events.contains("text:S,39.0,11.0,8.0,44")&&nestedLargeCanvas.events.contains("text:S,68.0,15.0,8.0,44"),"nested Canvas records resized box/text without double translation");
  WidgetScreenNode screenSmall=new WidgetScreenNode("container",4,6,100,40,0xff000000,null,new WidgetScreenNode("container",0,0,50,10,0xff010203,null,new WidgetScreenNode("box",2,3,5,4,0xff123456,null),new WidgetScreenNode("text",29,5,0,8,0xffeeeeee,"SMALL")),new WidgetScreenNode("text",8,2,8,8,0xffdddddd,"small-tail"));
  WidgetScreenNode screenLarge=new WidgetScreenNode("container",8,10,200,80,0xff000000,null,new WidgetScreenNode("container",0,0,100,10,0xff010203,null,new WidgetScreenNode("box",2,3,5,4,0xff123456,null),new WidgetScreenNode("text",58,5,0,8,0xffeeeeee,"LARGE")),new WidgetScreenNode("text",8,2,8,8,0xffdddddd,"large-tail"));
  WidgetStyle screenStyle=WidgetStyle.of(0xff000000,0,0xffffffff,0,0);
  WidgetNode productionSmall=WidgetTreeBuilder.row(new BoxWidget(screenSmall.x,screenSmall.y,screenSmall.width,screenSmall.height),screenStyle,WidgetScreenAdapter.from(screenSmall.children[0],screenStyle),WidgetScreenAdapter.from(screenSmall.children[1],screenStyle));
  WidgetNode productionLarge=WidgetTreeBuilder.row(new BoxWidget(screenLarge.x,screenLarge.y,screenLarge.width,screenLarge.height),screenStyle,WidgetScreenAdapter.from(screenLarge.children[0],screenStyle),WidgetScreenAdapter.from(screenLarge.children[1],screenStyle));
  Canvas productionSmallCanvas=new Canvas(240,120),productionLargeCanvas=new Canvas(240,120);
  renderer.drawTree(productionSmallCanvas,productionSmall,new Paint(3));renderer.drawTree(productionLargeCanvas,productionLarge,new Paint(3));
  check(productionSmallCanvas.events.contains("box:4.0,6.0,54.0,16.0:-16777216")&&productionLargeCanvas.events.contains("box:8.0,10.0,108.0,20.0:-16777216"),"production screen factory child bounds in both sizes");
  check(productionSmallCanvas.events.contains("text:SMALL,33.0,11.0,8.0,-1")&&productionLargeCanvas.events.contains("text:LARGE,66.0,15.0,8.0,-1"),"production screen factory text value and one-time coordinates in both sizes");
  WidgetNode f1Small=F1WidgetScreenFactory.create(320,180,"108","3");
  WidgetNode f1Large=F1WidgetScreenFactory.create(640,360,"214","5");
  WidgetNode f1Rpm=F1WidgetScreenFactory.create(320,180,"108","3",4200,"normal");
  WidgetNode f1Shift=F1WidgetScreenFactory.create(320,180,"108","3",4200,"normal",12,true,true,6500);
  WidgetNode f1ShiftStale=F1WidgetScreenFactory.create(320,180,"108","3",4200,"normal",12,true,true,6500,false);
  Canvas f1SmallCanvas=new Canvas(700,400),f1LargeCanvas=new Canvas(700,400);
  renderer.drawTree(f1SmallCanvas,f1Small,new Paint(3));renderer.drawTree(f1LargeCanvas,f1Large,new Paint(3));
  Canvas f1RpmCanvas=new Canvas(700,400);renderer.drawTree(f1RpmCanvas,f1Rpm,new Paint(3));
  Canvas f1ShiftCanvas=new Canvas(700,400);renderer.drawTree(f1ShiftCanvas,f1Shift,new Paint(3));
  Canvas f1ShiftStaleCanvas=new Canvas(700,400);renderer.drawTree(f1ShiftStaleCanvas,f1ShiftStale,new Paint(3));
  check(f1SmallCanvas.events.toString().contains("SHIFT / LED")&&f1LargeCanvas.events.toString().contains("SHIFT / LED"),"F1 factory draws the shared shift indicator");
  check(f1Small.children.get(0).children.size()==4&&f1Large.children.get(0).children.size()==4,"F1 factory includes the shared shift-indicator role in its tree");
  check(f1RpmCanvas.events.toString().contains("text:4200"),"F1 factory renders RPM value through gauge role");
  check(f1RpmCanvas.events.toString().contains("arc:"),"F1 factory renders RPM arc through gauge role");
  check(f1ShiftCanvas.events.toString().contains("text:SHIFT ↑")&&f1ShiftCanvas.events.toString().contains("text:6500 rpm"),"F1 factory passes caller shift cue and target through the production tree");
  check(f1ShiftStaleCanvas.events.toString().contains("text:SHIFT / LED —")&&!f1ShiftStaleCanvas.events.toString().contains("text:SHIFT ↑"),"F1 factory renders stale shift telemetry as explicitly unavailable");
  WidgetNode f1Missing=F1WidgetScreenFactory.create(320,180,"108","3",Float.NaN,"missing");
  WidgetNode f1Stale=F1WidgetScreenFactory.create(320,180,"108","3",4200,"stale");
  Canvas missingCanvas=new Canvas(700,400),staleCanvas=new Canvas(700,400);
  renderer.drawTree(missingCanvas,f1Missing,new Paint(3));renderer.drawTree(staleCanvas,f1Stale,new Paint(3));
  check(missingCanvas.events.toString().contains("text:—")&&!missingCanvas.events.toString().contains("text:STALE"),"missing RPM stays distinct from stale");
  check(staleCanvas.events.toString().contains("text:STALE"),"stale RPM renders explicit stale state");
  check(f1SmallCanvas.events.contains("box:0.0,0.0,320.0,180.0:-15722464")&&f1LargeCanvas.events.contains("box:0.0,0.0,640.0,360.0:-15722464"),"F1 root bounds and color independently match viewport");
  check(f1SmallCanvas.events.contains("box:8.0,8.0,312.0,172.0:-14997453")&&f1LargeCanvas.events.contains("box:16.0,16.0,624.0,344.0:-14997453"),"F1 panel bounds and color scale with viewport");
  WidgetNode f1Changed=F1WidgetScreenFactory.create(320,180,"999","R");
  Canvas changedCanvas=new Canvas(700,400);renderer.drawTree(changedCanvas,f1Changed,new Paint(3));
  check(changedCanvas.events.contains("text:999,16.0,27.0,24.0,-1")&&changedCanvas.events.contains("text:R,160.0,90.0,24.0,-12409355"),"F1 factory updates both text inputs independently of size");
  boolean invalidWidth=false;try{F1WidgetScreenFactory.create(0,180,"1","1");}catch(IllegalArgumentException expected){invalidWidth=true;}check(invalidWidth,"F1 factory rejects non-positive width");
  boolean invalidHeight=false;try{F1WidgetScreenFactory.create(320,Float.NaN,"1","1");}catch(IllegalArgumentException expected){invalidHeight=true;}check(invalidHeight,"F1 factory rejects non-finite height");
  boolean nullSpeed=false;try{F1WidgetScreenFactory.create(320,180,null,"1");}catch(IllegalArgumentException expected){nullSpeed=true;}check(nullSpeed,"F1 factory rejects null speed");
  boolean nullGear=false;try{F1WidgetScreenFactory.create(320,180,"1",null);}catch(IllegalArgumentException expected){nullGear=true;}check(nullGear,"F1 factory rejects null gear");
  check(f1SmallCanvas.events.contains("text:108,16.0,27.0,24.0,-1")&&f1LargeCanvas.events.contains("text:214,32.0,54.0,48.0,-1"),"F1 production factory sizes and speed text position");
  check(f1SmallCanvas.events.contains("text:3,160.0,90.0,24.0,-12409355")&&f1LargeCanvas.events.contains("text:5,320.0,180.0,48.0,-12409355"),"F1 production factory gear values and scaled position");
  WidgetNode rowBoxSmall=WidgetTreeBuilder.row(new BoxWidget(5,7,120,60),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(2,3,4,5),WidgetStyle.of(0xff000001,0,0,0,0)),text("S",8,6,21));
  WidgetNode rowBoxLarge=WidgetTreeBuilder.row(new BoxWidget(5,7,480,240),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(2,3,4,5),WidgetStyle.of(0xff000001,0,0,0,0)),text("L",8,6,21));
  WidgetNode rowBoxTiny=WidgetTreeBuilder.row(new BoxWidget(1,2,40,20),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(-4,-3,90,5),WidgetStyle.of(0xff000004,0,0,0,0)),text("T",8,1,20));
  BoxWidget rowSmall=(BoxWidget)rowBoxSmall.children.get(0).widget,rowLarge=(BoxWidget)rowBoxLarge.children.get(0).widget;
  check(rowSmall.x==7&&rowSmall.y==10&&rowSmall.width==60&&rowSmall.height==5,"row assigns cell width and preserves child height/local offset");
  check(rowLarge.width==240&&rowBoxLarge.children.get(0).style.fillColor==0xff000001,"large row cell bounds and style");
  Canvas rowCanvas=new Canvas(480,240);new CanvasWidgetEngine().drawTree(rowCanvas,rowBoxSmall,new Paint(3));
  check(rowCanvas.events.contains("box:7.0,10.0,67.0,15.0:-16777215"),"row box reaches draw at cell bounds");
  Canvas largeRowCanvas=new Canvas(480,240);new CanvasWidgetEngine().drawTree(largeRowCanvas,rowBoxLarge,new Paint(3));
  check(largeRowCanvas.events.contains("box:7.0,10.0,247.0,15.0:-16777215"),"large row box reaches draw at resized cell bounds");
  check(largeRowCanvas.events.contains("text:L,255.0,13.0,8.0,21"),"large row text reaches draw after resize");
  BoxWidget overflowBox=(BoxWidget)rowBoxTiny.children.get(0).widget;
  check(overflowBox.x==-3&&overflowBox.y==-1&&overflowBox.width==20&&overflowBox.height==5,"negative local axes and oversized child use declared overflow policy");
  Canvas overflowCanvas=new Canvas(80,40);new CanvasWidgetEngine().drawTree(overflowCanvas,rowBoxTiny,new Paint(3));
  check(overflowCanvas.events.contains("box:-3.0,-1.0,17.0,4.0:-16777212"),"overflow box draw bounds are not clipped");
  check(overflowCanvas.events.contains("text:T,31.0,3.0,8.0,20"),"tiny row sibling text reaches draw with cell origin");
  WidgetNode colBoxSmall=WidgetTreeBuilder.column(new BoxWidget(2,4,80,60),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(3,1,8,5),WidgetStyle.of(0xff000002,0,0,0,0)),text("CS",8,2,22));
  WidgetNode colBoxLarge=WidgetTreeBuilder.column(new BoxWidget(4,6,200,180),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("box",new BoxWidget(3,1,8,5),WidgetStyle.of(0xff000002,0,0,0,0)),text("CL",8,2,22));
  BoxWidget colSmall=(BoxWidget)colBoxSmall.children.get(0).widget,colLarge=(BoxWidget)colBoxLarge.children.get(0).widget;
  check(colSmall.x==5&&colSmall.y==5&&colSmall.width==8&&colSmall.height==30,"column assigns cell height and preserves width/local offset");
  check(colLarge.height==90&&colBoxLarge.children.get(0).style.fillColor==0xff000002,"large column cell bounds and style");
  Canvas colCanvas=new Canvas(480,240);new CanvasWidgetEngine().drawTree(colCanvas,colBoxLarge,new Paint(3));
  check(colCanvas.events.contains("box:7.0,7.0,15.0,97.0:-16777214"),"column box reaches draw at cell bounds");
  WidgetNode grid=WidgetTreeBuilder.grid(new BoxWidget(0,0,100,60),WidgetStyle.of(0,0,0,0,0),2,4,text("1",8,2,1),text("2",8,2,2),text("3",8,2,3));
  WidgetNode partialGrid=WidgetTreeBuilder.grid(new BoxWidget(10,20,100,60),WidgetStyle.of(0,0,0,0,0),2,4,text("P1",8,2,31),text("P2",8,2,32),text("P3",8,2,33));
  TextWidget last=(TextWidget)partialGrid.children.get(2).widget;check(last.x==20&&last.baseline==54,"partial grid uses first column of final row");
  WidgetNode column=WidgetTreeBuilder.column(new BoxWidget(10,20,90,60),WidgetStyle.of(0,0,0,0,0),text("C1",8,3,11),text("C2",9,4,12));
  TextWidget columnSecond=(TextWidget)column.children.get(1).widget;
  check(columnSecond.x==20&&columnSecond.baseline==54,"column places child in second vertical cell");
  WidgetNode wideRow=WidgetTreeBuilder.row(new BoxWidget(5,7,480,240),WidgetStyle.of(0,0,0,0,0),text("W1",11,6,21),text("W2",13,8,22),text("W3",15,10,23));
  TextWidget wideThird=(TextWidget)wideRow.children.get(2).widget;
  check(wideThird.x==335&&wideThird.baseline==17,"wide row positions final child within bounds");
  WidgetNode wideGrid=WidgetTreeBuilder.grid(new BoxWidget(10,20,240,160),WidgetStyle.of(0,0,0,0,0),2,8,text("G1",8,2,31),text("G2",8,2,32),text("G3",8,2,33));
  TextWidget gridSecond=(TextWidget)wideGrid.children.get(1).widget;
  check(gridSecond.x==144&&gridSecond.baseline==22,"wide grid positions second child in first row");
  Canvas canvas=new Canvas(300,120);new CanvasWidgetEngine().drawTree(canvas,root,new Paint(3));
  check(canvas.events.size()==3,"drawTree emits parent and both children");
  check(canvas.events.get(1).equals("text:A,10.0,5.0,12.0,-15654349"),"first absolute-positioned text draw");
  check(canvas.events.get(2).equals("text:B,160.0,9.0,20.0,-12298906"),"second absolute-positioned text draw");
  Canvas secondCanvas=new Canvas(480,240);
  renderer.drawTree(secondCanvas,column,new Paint(3));renderer.drawTree(secondCanvas,grid,new Paint(3));renderer.drawTree(secondCanvas,wideRow,new Paint(3));renderer.drawTree(secondCanvas,wideGrid,new Paint(3));
  Canvas nestedCanvas=new Canvas(480,240);renderer.drawTree(nestedCanvas,nestedParent,new Paint(3));
  check(nestedCanvas.events.contains("text:NN,60.0,63.0,8.0,7"),"nested tree composes local and parent cell translations exactly once");
  check(secondCanvas.events.contains("text:C2,20.0,54.0,9.0,12"),"column child reaches actual draw call");
  check(secondCanvas.events.contains("text:G2,144.0,22.0,8.0,32"),"grid child reaches actual draw call");
  check(secondCanvas.events.contains("text:W3,335.0,17.0,15.0,23"),"wide row child reaches actual draw call");
  Canvas partialCanvas=new Canvas(480,240);renderer.drawTree(partialCanvas,partialGrid,new Paint(3));
  check(partialCanvas.events.contains("text:P3,20.0,54.0,8.0,33"),"partial grid final child actual draw position and baseline: "+partialCanvas.events.toString());
  WidgetNode gridBoxSmall=WidgetTreeBuilder.grid(new BoxWidget(10,20,100,60),WidgetStyle.of(0,0,0,0,0),2,4,WidgetNode.of("box",new BoxWidget(2,1,1,1),WidgetStyle.of(0xff000003,0,0,0,0)),text("GS",8,2,23),text("GP",8,2,24));
  WidgetNode gridBoxLarge=WidgetTreeBuilder.grid(new BoxWidget(10,20,240,160),WidgetStyle.of(0,0,0,0,0),2,8,WidgetNode.of("box",new BoxWidget(2,1,1,1),WidgetStyle.of(0xff000003,0,0,0,0)),text("GL",8,2,23),text("GQ",8,2,24));
  BoxWidget gridSmall=(BoxWidget)gridBoxSmall.children.get(0).widget,gridLarge=(BoxWidget)gridBoxLarge.children.get(0).widget;
  check(gridSmall.x==12&&gridSmall.y==21&&gridSmall.width==48&&gridSmall.height==28,"small grid box receives exact cell dimensions: "+gridSmall.x+","+gridSmall.y+","+gridSmall.width+","+gridSmall.height);
  check(gridLarge.width==116&&gridLarge.height==76&&gridBoxLarge.children.get(0).style.fillColor==0xff000003,"large grid box bounds and style");
  Canvas gridCanvas=new Canvas(480,240);new CanvasWidgetEngine().drawTree(gridCanvas,gridBoxLarge,new Paint(3));
  check(gridCanvas.events.contains("box:12.0,21.0,128.0,97.0:-16777213"),"grid box reaches draw at cell bounds");
  boolean rejected=false;try{WidgetTreeBuilder.row(new BoxWidget(0,0,1,1),WidgetStyle.of(0,0,0,0,0),new WidgetNode[]{null});}catch(IllegalArgumentException expected){rejected=true;}check(rejected,"null child rejected");
  WidgetNode empty=WidgetNode.of("text",new TextWidget(0,0,"label","",8),WidgetStyle.of(0,0,1,0,0));
  boolean emptyRejected=false;try{WidgetTreeBuilder.row(new BoxWidget(0,0,1,1),WidgetStyle.of(0,0,0,0,0),new WidgetNode[0]);}catch(IllegalArgumentException expected){emptyRejected=true;}check(emptyRejected,"empty layouts are explicitly rejected");
  GaugeWidget sourceGauge=new GaugeWidget(3,4,20,30,55,0,100,"%","normal");
  WidgetNode gauge=WidgetNode.gauge(sourceGauge,GaugeStyle.dashboard());
  WidgetNode gaugeTree=WidgetTreeBuilder.row(new BoxWidget(10,15,90,40),WidgetStyle.of(0,0,0,0,0),gauge);
  GaugeWidget placedGauge=(GaugeWidget)gaugeTree.children.get(0).widget;
  check(placedGauge.x==13&&placedGauge.y==19&&placedGauge.width==20&&placedGauge.height==30&&placedGauge.value==55&&placedGauge.min==0&&placedGauge.max==100,"gauge geometry and values survive placement: "+placedGauge.x+","+placedGauge.y+","+placedGauge.width+","+placedGauge.height+","+placedGauge.value+","+placedGauge.min+","+placedGauge.max);
  check("%".equals(placedGauge.unit)&&"normal".equals(placedGauge.status)&&gaugeTree.children.get(0).gaugeStyle==gauge.gaugeStyle,"gauge style/status/unit preserved");
  Canvas gaugeCanvas=new Canvas(120,60);new CanvasWidgetEngine().drawTree(gaugeCanvas,gaugeTree,new Paint(3));
  check(gaugeCanvas.events.toString().contains("arc:15.2"),"gauge reaches actual draw call at cell-centered geometry: "+gaugeCanvas.events.toString());
  check(empty.widget instanceof TextWidget&&"".equals(((TextWidget)empty.widget).value),"empty text primitive remains valid");
  boolean nonFiniteRejected=false;try{WidgetTreeBuilder.row(new BoxWidget(0,0,1,1),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("text",new TextWidget(Float.NaN,0,"label","bad",8),WidgetStyle.of(0,0,1,0,0)));}catch(IllegalArgumentException expected){nonFiniteRejected=true;}check(nonFiniteRejected,"non-finite child coordinate rejected");
  boolean translatedOverflowRejected=false;try{WidgetTreeBuilder.row(new BoxWidget(Float.MAX_VALUE,0,1.0E32f,1),WidgetStyle.of(0,0,0,0,0),WidgetNode.of("text",new TextWidget(1.0E32f,0,"label","overflow",8),WidgetStyle.of(0,0,1,0,0)));}catch(IllegalArgumentException expected){translatedOverflowRejected=true;}check(translatedOverflowRejected,"translated coordinate overflow rejected");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=30)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "WidgetTreeContract"], capture_output=True, text=True, timeout=15)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_row_column_and_grid_distribute_children_inside_available_bounds(self):
        from tests.test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-layout-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public enum Align { LEFT,CENTER,RIGHT } private Style style=Style.FILL; private float textSize; private Align align=Align.LEFT; private Typeface type=Typeface.DEFAULT; public Paint(int f){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setStyle(Style s){style=s;} public Style getStyle(){return style;} public void setColor(int c){} public int getColor(){return 0;} public float getStrokeWidth(){return 0;} public void setStrokeWidth(float f){} public void setTextSize(float f){textSize=f;} public float getTextSize(){return textSize;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics fm=new FontMetrics();fm.ascent=-textSize*.8f;fm.descent=textSize*.2f;return fm;} }",
                "Canvas.java": "package android.graphics; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){drawRoundRect(new RectF(a,b,c,d),0,0,p);} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF s,RectF d,Paint p){} public void drawCircle(float x,float y,float r,Paint p){} public void drawLine(float x,float y,float a,float b,Paint p){} public void drawArc(RectF r,float s,float a,boolean c,Paint p){} public void drawRoundRect(RectF r,float x,float y,Paint p){} public void drawText(String s,float x,float y,Paint p){} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void reset(){} public void addRoundRect(RectF r,float x,float y,Direction d){} }",
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 10;} public int getHeight(){return 10;} }",
            }
            sources = []
            stubs.update({
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode {CLAMP} }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            })
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            sources.extend(next(ENGINE.rglob(name + ".java")) for name in SOURCE_NAMES)
            sources.extend((ENGINE / "style/ImageStyle.java", ENGINE / "widget/ImageWidget.java"))
            sources.append(ENGINE / "tree/WidgetNode.java")
            sources.extend((ENGINE / "widget/GraphSample.java", ENGINE / "widget/GraphSeries.java", ENGINE / "widget/GraphWidget.java", ENGINE / "style/GraphStyle.java"))
            plugins = ENGINE / "plugins"
            sources.extend(plugins / (name + ".java") for name in PLUGIN_NAMES)
            sources.extend((ENGINE / "material/MaterialSurfaceTokens.java", ENGINE / "material/LiquidGlassOptics.java", ENGINE / "material/MaterialAutoMaterial.java", ENGINE / "material/LiquidGlassMaterial.java"))
            sources.append(LAYOUT)
            harness = out / "WidgetLayoutContract.java"
            harness.write_text('''import com.veloster.dashboard.engine.canvas.layout.WidgetLayout;
public final class WidgetLayoutContract {
 static void near(float actual,float expected){if(Math.abs(actual-expected)>.001f)throw new AssertionError(actual+" != "+expected);}
 public static void main(String[] args){
  WidgetLayout.Rect[] row=WidgetLayout.row(10,20,100,30,3,5);
  near(row[0].x,10);near(row[0].width,30);near(row[1].x,45);near(row[2].x,80);
  WidgetLayout.Rect[] narrowRow=WidgetLayout.row(0,0,20,200,3,10);
  near(narrowRow[0].width,0);near(narrowRow[1].x,10);near(narrowRow[2].x,20);
  WidgetLayout.Rect[] col=WidgetLayout.column(4,8,60,90,3,6);
  near(col[0].y,8);near(col[0].height,26);near(col[1].y,40);near(col[2].y,72);
  WidgetLayout.Rect[] shortColumn=WidgetLayout.column(0,0,500,20,3,10);
  near(shortColumn[0].height,0);near(shortColumn[2].y,20);
  WidgetLayout.Rect[] grid=WidgetLayout.grid(0,0,100,60,6,2,4,4);
  near(grid[0].x,0);near(grid[1].x,52);near(grid[2].y,21.333334f);near(grid[3].x,52);
  for(WidgetLayout.Rect r:grid)if(r.x<0||r.y<0||r.x+r.width>100.001f||r.y+r.height>60.001f)throw new AssertionError("child escaped parent bounds");
  WidgetLayout.Rect[] partial=WidgetLayout.grid(0,0,100,60,5,2,4,4);
  near(partial[4].x,0);near(partial[4].y,42.666668f);near(partial[4].width,48);
  boolean rejected=false;try{WidgetLayout.grid(0,0,1,1,2,0,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("zero columns accepted");
  rejected=false;try{WidgetLayout.row(0,0,10,500,3,6);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("horizontal over-gap ignored the narrow width");
  rejected=false;try{WidgetLayout.column(0,0,500,10,3,6);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("vertical over-gap ignored the short height");
  rejected=false;try{WidgetLayout.grid(0,0,5,10,4,2,6,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("horizontal grid over-gap accepted");
  rejected=false;try{WidgetLayout.row(0,0,Float.NaN,10,2,1);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("NaN bounds accepted");
  rejected=false;try{WidgetLayout.row(Float.POSITIVE_INFINITY,0,10,10,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("infinite x accepted");
  rejected=false;try{WidgetLayout.column(0,Float.NaN,10,10,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("NaN y accepted");
  rejected=false;try{WidgetLayout.row(0,0,10,-1,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("negative row height accepted");
  rejected=false;try{WidgetLayout.column(0,0,-1,10,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("negative column width accepted");
  WidgetLayout.Rect[] negativeAxes=WidgetLayout.grid(-5,-7,10,10,1,1,0,0);
  near(negativeAxes[0].x,-5);near(negativeAxes[0].y,-7);

  rejected=false;try{WidgetLayout.row(Float.MAX_VALUE,0,1.0E32f,10,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("generated row coordinate overflow accepted");
  rejected=false;try{WidgetLayout.column(0,Float.MAX_VALUE,10,1.0E32f,2,0);}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("generated column coordinate overflow accepted");

 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=30)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "WidgetLayoutContract"], capture_output=True, text=True, timeout=15)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
