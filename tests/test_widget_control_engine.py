"""Host contract tests for the semantic control/button widget."""
import subprocess
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
DASHBOARD_VIEW = ROOT / "app/src/main/java/com/veloster/dashboard/view/DashboardView.java"


class WidgetControlEngineTests(unittest.TestCase):
    def test_dashboard_controls_require_unblocked_matching_hit_and_button_listener(self):
        source = DASHBOARD_VIEW.read_text(encoding="utf-8")
        self.assertIn("button.setOnClickListener", source)
        self.assertIn("if(!dash.blocked) dash.showDashboard();", source)
        self.assertIn("if(action==MotionEvent.ACTION_DOWN)", source)
        self.assertIn("if(action==MotionEvent.ACTION_UP", source)
        self.assertIn("pressed==mediaAction", source)
        self.assertIn("!blocked", source)

    def test_control_tree_draws_state_and_routes_enabled_hit(self):
        import sys
        sys.path.insert(0, str(ROOT / "tests"))
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-control-engine-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void reset(){} public void addRoundRect(RectF r,float x,float y,Direction d){} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public enum Align {LEFT,CENTER,RIGHT} int color; float size; Style style=Style.FILL; Align align=Align.LEFT; Typeface type=Typeface.DEFAULT; public Paint(int f){} public void setColor(int c){color=c;} public int getColor(){return color;} public void setTextSize(float s){size=s;} public float getTextSize(){return size;} public void setStyle(Style s){style=s;} public Style getStyle(){return style;} public float getStrokeWidth(){return 0;} public void setStrokeWidth(float w){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*size*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics m=new FontMetrics();m.ascent=-size*.8f;m.descent=size*.2f;return m;} }",
                "Canvas.java": "package android.graphics; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public int calls,fill,textColor; public String text; public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawCircle(float x,float y,float r,Paint p){calls++;} public void drawRoundRect(RectF r,float x,float y,Paint p){calls++;fill=p.getColor();} public void drawText(String s,float x,float y,Paint p){calls++;text=s;textColor=p.getColor();} public void drawLine(float x,float y,float a,float b,Paint p){calls++;} public void drawArc(RectF r,float s,float a,boolean c,Paint p){calls++;} public void drawBitmap(Bitmap b,RectF s,RectF d,Paint p){calls++;} }",
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 20;} public int getHeight(){return 10;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            }
            sources = []
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            # WidgetMaterial variants compile against a few unused shader methods.
            (graphics / "Shader.java").write_text("package android.graphics; public class Shader { public enum TileMode {CLAMP} }", encoding="utf-8")
            (graphics / "LinearGradient.java").write_text("package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }", encoding="utf-8")
            (graphics / "BitmapShader.java").write_text("package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }", encoding="utf-8")
            (graphics / "Matrix.java").write_text("package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }", encoding="utf-8")
            sources.extend(graphics / (name + ".java") for name in ("Shader", "LinearGradient", "BitmapShader", "Matrix"))
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in (
                "WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial", "LiquidGlassMaterial",
                "WidgetStyle", "BoxWidget", "TextWidget", "GaugeStyle", "GaugeWidget",
                "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget",
                "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "CanvasWidgetEngine"))
            sources.append(engine / "tree/WidgetNode.java")
            plugins = engine / "plugins"
            sources.extend(plugins / (name + ".java") for name in (
                "WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin",
                "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            harness = out / "WidgetControlContractTest.java"
            harness.write_text('''import android.graphics.*; import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.renderer.ControlActionRouter; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.ControlWidget; import com.veloster.dashboard.engine.canvas.style.ControlStyle; import com.veloster.dashboard.engine.canvas.material.FlatMaterial; import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import java.util.*;
public final class WidgetControlContractTest { public static void main(String[] args) {
 CanvasWidgetEngine e=new CanvasWidgetEngine(new FlatMaterial()); if(e.plugins().find("media")==null||e.plugins().find("control")==null||e.plugins().find("shift_indicator")==null||e.plugins().all().size()!=8)throw new AssertionError("control registration");
 ControlStyle s=ControlStyle.of(0xff224466,0xff112233,0xff334455,0xffabcdef,0xff445566,0xff778899,6,14);
 ControlWidget w=new ControlWidget(10,12,80,32,"Connect","wifi.connect",true,false); Canvas c=new Canvas(120,70); e.drawTree(c,WidgetNode.control(w,s),new Paint(3));
 if(c.calls!=2||c.fill!=0xff224466||!"Connect".equals(c.text)||c.textColor!=0xffabcdef)throw new AssertionError("normal draw mismatch");
 Canvas pressed=new Canvas(120,70); e.drawTree(pressed,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",true,true),s),new Paint(3));
 if(pressed.fill!=0xff112233)throw new AssertionError("pressed styling mismatch");
 Canvas pressedFocused=new Canvas(120,70); e.drawTree(pressedFocused,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",true,true,true),s),new Paint(3));
 if(pressedFocused.fill!=0xff112233)throw new AssertionError("pressed style must take precedence over focus");
 Canvas focused=new Canvas(120,70); e.drawTree(focused,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",true,false,true),s),new Paint(3));
 if(focused.fill!=0xff334455)throw new AssertionError("focused styling mismatch");
 Canvas d=new Canvas(120,70); e.drawTree(d,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",false,false),s),new Paint(3));
 if(d.fill!=0xff445566||d.textColor!=0xff778899)throw new AssertionError("disabled styling mismatch");
 Canvas disabledPressedOnly=new Canvas(120,70); e.drawTree(disabledPressedOnly,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",false,true),s),new Paint(3));
 if(disabledPressedOnly.fill!=0xff445566||disabledPressedOnly.textColor!=0xff778899)throw new AssertionError("disabled fill and text must take precedence over pressed without focus");
 Canvas disabledPressed=new Canvas(120,70); e.drawTree(disabledPressed,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",false,true,true),s),new Paint(3));
 if(disabledPressed.fill!=0xff445566||disabledPressed.textColor!=0xff778899)throw new AssertionError("disabled style must take precedence over pressed and focus");
 Canvas disabledFocused=new Canvas(120,70); e.drawTree(disabledFocused,WidgetNode.control(new ControlWidget(10,12,80,32,"Connect","wifi.connect",false,false,true),s),new Paint(3));
 if(disabledFocused.fill!=0xff445566)throw new AssertionError("disabled style must take precedence over focus");
 final List<String> actions=new ArrayList<String>(); ControlActionRouter.Listener l=new ControlActionRouter.Listener(){public void onAction(String id){actions.add(id);}};
 if(!ControlActionRouter.activate(w,20,20,l)||actions.size()!=1||!"wifi.connect".equals(actions.get(0)))throw new AssertionError("enabled route mismatch");
 if(ControlActionRouter.activate(new ControlWidget(10,12,80,32,"Connect","wifi.connect",false,false),20,20,l)||actions.size()!=1)throw new AssertionError("disabled routed");
 if(ControlActionRouter.activate(w,100,20,l)||actions.size()!=1||ControlActionRouter.activate(w,20,20,null))throw new AssertionError("invalid hit routed");
 System.out.println("PASS: normal/pressed/focused/disabled rendering and enabled-only callback routing"); } }''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True)
            result = subprocess.run([java, "-cp", folder, "WidgetControlContractTest"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)


if __name__ == "__main__":
    unittest.main()
