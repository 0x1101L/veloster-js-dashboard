"""Host contracts for padded widget boxes."""
import ast
import subprocess
import tempfile
import unittest
from pathlib import Path

from tests.test_widget_layout import ENGINE, SOURCE_NAMES, PLUGIN_NAMES
from tests.test_quick_entry_runtime import java_tools


class WidgetBoxPaddingTests(unittest.TestCase):
    def test_padding_contract(self):
        java, javac = java_tools()
        # Reuse the existing layout test's Android graphics substitutes.
        tree = ast.parse((Path(__file__).parent / 'test_widget_layout.py').read_text())
        method = next(n for n in ast.walk(tree) if isinstance(n, ast.FunctionDef)
                      and n.name == 'test_layout_tree_builder_places_absolute_children_and_draw_tree_preserves_style')
        stubs = {}
        for node in ast.walk(method):
            if isinstance(node, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'stubs' for t in node.targets):
                stubs.update(ast.literal_eval(node.value))
            if isinstance(node, ast.Call) and isinstance(node.func, ast.Attribute) and node.func.attr == 'update' and isinstance(node.func.value, ast.Name) and node.func.value.id == 'stubs':
                stubs.update(ast.literal_eval(node.args[0]))
        with tempfile.TemporaryDirectory(prefix='widget-padding-') as folder:
            root = Path(folder)
            graphics = root / 'android/graphics'
            graphics.mkdir(parents=True)
            sources = []
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body)
                sources.append(path)
            sources.extend(next(ENGINE.rglob(name + '.java')) for name in SOURCE_NAMES)
            sources.extend((ENGINE / 'tree/WidgetNode.java', ENGINE / 'layout/WidgetLayout.java', ENGINE / 'layout/WidgetTreeBuilder.java'))
            sources.extend(ENGINE / 'plugins' / (name + '.java') for name in PLUGIN_NAMES)
            sources.extend(ENGINE / 'material' / (name + '.java') for name in ('MaterialSurfaceTokens', 'LiquidGlassOptics', 'MaterialAutoMaterial', 'LiquidGlassMaterial'))
            harness = root / 'PaddingContract.java'
            harness.write_text(HARNESS)
            sources.append(harness)
            compiled = subprocess.run([javac, '-source', '8', '-target', '8', '-encoding', 'UTF-8', '-d', folder, *map(str, sources)], timeout=30, capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run([java, '-cp', folder, 'PaddingContract'], capture_output=True, text=True, timeout=15)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


HARNESS = r'''
import com.veloster.dashboard.engine.canvas.layout.*;
import com.veloster.dashboard.engine.canvas.style.*;
import com.veloster.dashboard.engine.canvas.tree.*;
import com.veloster.dashboard.engine.canvas.widget.*;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import android.graphics.*;
public class PaddingContract {
 static WidgetStyle s=WidgetStyle.of(0,0,7,0,0), p=s.withPadding(2,3,4,5);
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void rect(WidgetLayout.Rect r,float x,float y,float w,float h){check(Math.abs(r.x-x)<.001f && Math.abs(r.y-y)<.001f && Math.abs(r.width-w)<.001f && Math.abs(r.height-h)<.001f);}
 static WidgetNode text(){return WidgetNode.of("text",new TextWidget(1,2,"label","T",8),s);}
 static WidgetNode box(){return WidgetNode.of("box",new BoxWidget(0,0,1,1),s);}
 static BoxWidget b(WidgetNode n){return (BoxWidget)n.widget;}
 static void bounds(WidgetNode n,float x,float y,float w,float h){BoxWidget q=b(n);rect(WidgetLayout.contentBounds(n),x,y,w,h);check(q.x==x && q.y==y && q.width==w && q.height==h);}
 interface Action {void run();}
 static void reject(Action a){try{a.run();throw new AssertionError("accepted invalid input");}catch(IllegalArgumentException expected){}}
 public static void main(String[] args){
  BoxWidget outer=new BoxWidget(10,20,100,80);
  rect(WidgetLayout.inset(10,20,100,80,0,0,0,0),10,20,100,80);
  rect(WidgetLayout.contentBounds(outer,s),10,20,100,80);
  rect(WidgetLayout.contentBounds(outer,p),12,23,94,72);
  rect(WidgetLayout.inset(WidgetLayout.contentBounds(outer,p),1,2,3,4),13,25,90,66);
  rect(WidgetLayout.inset(WidgetLayout.inset(WidgetLayout.contentBounds(outer,p),1,2,3,4),1,1,1,1),14,26,88,64);
  check(!s.hasPadding() && p.hasPadding());
  WidgetStyle c=p.withCornerShape(CornerShape.ROUND).withCornerMask(3);
  check(c.paddingLeft==2 && c.paddingTop==3 && c.paddingRight==4 && c.paddingBottom==5);
  check(s.withPadding(3).paddingBottom==3 && s.withPadding(4,5).paddingRight==4 && s.withPadding(4,5).paddingTop==5);
  bounds(WidgetTreeBuilder.box(outer,s,box()).children.get(0),10,20,100,80);
  bounds(WidgetTreeBuilder.box(outer,p,box()).children.get(0),12,23,94,72);
  bounds(WidgetTreeBuilder.row(outer,s,box()).children.get(0),10,20,100,1);
  bounds(WidgetTreeBuilder.column(outer,s,box()).children.get(0),10,20,1,80);
  bounds(WidgetTreeBuilder.grid(outer,s,1,0,box()).children.get(0),10,20,100,80);
  bounds(WidgetTreeBuilder.row(outer,p,2,box(),box()).children.get(1),60,23,46,1);
  bounds(WidgetTreeBuilder.column(outer,p,2,box(),box()).children.get(1),12,60,1,35);
  bounds(WidgetTreeBuilder.grid(outer,p,2,2,4,box(),box(),box()).children.get(2),12,61,46,34);
  WidgetNode nested=WidgetTreeBuilder.box(new BoxWidget(0,0,50,40),s.withPadding(2),text());
  WidgetNode middle=WidgetTreeBuilder.row(new BoxWidget(0,0,80,60),s.withPadding(3),nested);
  WidgetNode top=WidgetTreeBuilder.column(outer,s.withPadding(4),middle);
  TextWidget t=(TextWidget)top.children.get(0).children.get(0).children.get(0).widget;
  check(t.x==20 && t.baseline==31);
  Canvas canvas=new Canvas(200,200);new CanvasWidgetEngine().drawTree(canvas,top,new Paint(3));
  check(canvas.events.contains("text:T,20.0,31.0,8.0,7"));
  rect(WidgetLayout.inset(1,2,10,8,4,3,6,5),5,5,0,0);
  rect(WidgetLayout.inset(1,2,10,8,30,30,0,0),11,10,0,0);
  rect(WidgetLayout.inset(1,2,10,8,30,6,10,10),8.5f,5,0,0);
  rect(WidgetLayout.inset(1,2,0,0,3,4,2,1),1,2,0,0);
  final float[] invalid={-1,Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY};
  for(int i=0;i<invalid.length;i++){final float v=invalid[i];
   reject(new Action(){public void run(){s.withPadding(v);}});
   reject(new Action(){public void run(){WidgetLayout.inset(0,0,1,1,v,0,0,0);}});
  }
  reject(new Action(){public void run(){WidgetLayout.inset(0,0,1,1,Float.MAX_VALUE,0,Float.MAX_VALUE,0);}});
  reject(new Action(){public void run(){WidgetLayout.inset(Float.NaN,0,1,1,0,0,0,0);}});
  reject(new Action(){public void run(){WidgetLayout.inset(0,0,-1,1,0,0,0,0);}});
  reject(new Action(){public void run(){WidgetLayout.inset((WidgetLayout.Rect)null,0,0,0,0);}});
  reject(new Action(){public void run(){WidgetLayout.contentBounds((WidgetNode)null);}});
  reject(new Action(){public void run(){WidgetLayout.contentBounds(text());}});
  reject(new Action(){public void run(){WidgetLayout.contentBounds(null,s);}});
  reject(new Action(){public void run(){WidgetNode.of("text",new TextWidget(0,0,"label","x",8),p);}});
  reject(new Action(){public void run(){WidgetNode.of("container",new BoxWidget(0,0,1,1),s);}});
  check(box().isBox() && box().boxWidget()!=null && !text().isBox() && text().boxWidget()==null);
  check(WidgetNode.of("box",new BoxWidget(0,0,1,1),p).paddingRight()==4);
  reject(new Action(){public void run(){WidgetTreeBuilder.row(new BoxWidget(0,0,10,10),s.withPadding(5),1,box(),box());}});
  reject(new Action(){public void run(){WidgetTreeBuilder.column(new BoxWidget(0,0,10,10),s.withPadding(5),1,box(),box());}});
  reject(new Action(){public void run(){WidgetTreeBuilder.grid(new BoxWidget(0,0,10,10),s.withPadding(5),2,1,1,box(),box());}});
 }
}
'''
