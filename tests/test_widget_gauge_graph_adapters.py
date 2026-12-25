"""Host checks for the gauge and graph pages."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
sys.path.insert(0, str(ROOT / 'tests'))
from dashboard_runtime import compile_runtime
from test_quick_entry_runtime import java_tools


class GaugeGraphAdapterTests(unittest.TestCase):
    def test_real_renderers(self):
        with tempfile.TemporaryDirectory(prefix='gauge-graph-adapters-') as folder:
            java, classes = compile_runtime(folder)
            source = Path(folder) / 'GaugeGraphAdapterHostTest.java'
            source.write_text('''import android.graphics.Canvas;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.gauge.*;
import com.veloster.dashboard.view.graph.*;
public class GaugeGraphAdapterHostTest {
 static void put(Telemetry t,int signal,float value,boolean valid,long time){try{java.lang.reflect.Method m=Telemetry.class.getDeclaredMethod("put",int.class,float.class,boolean.class,long.class);m.setAccessible(true);m.invoke(t,signal,value,valid,time);}catch(Exception e){throw new RuntimeException(e);}}
 static int count(Canvas c,String value){int n=0;for(String s:c.texts)if(s.equals(value))n++;return n;}
 static int[] pixels(Canvas c){return c.image().getRGB(0,0,800,480,null,0,800);}
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int diff(int[] a,int[] b){int n=0;for(int i=0;i<a.length;i++)if(a[i]!=b[i])n++;return n;}
 static Canvas gauge(Telemetry t,GaugeLayout l,long now){Canvas c=new Canvas(800,480);new JsGaugeRenderer().draw(c,t,now,l);return c;}
 static Canvas graph(Telemetry t,GraphLayout l,long now){Canvas c=new Canvas(800,480);new GraphRenderer().draw(c,t,now,l);return c;}
 public static void main(String[] args){
  {
   Telemetry t=new Telemetry();t.profile(false,true,false);t.rpm(new byte[]{0,0x22,0x38,0,0,0,0,0},1000);
   for(boolean dense:new boolean[]{false,true}){
    GaugeLayout l=new GaugeLayout();l.dense(dense);l.set(0,0,0);l.set(1,Telemetry.STEERING,1);l.set(2,7,2);
    for(int style=0;style<2;style++){
     for(int i=0;i<l.count();i++)l.set(i,0,style);
     Canvas normal=gauge(t,l,1000);check(normal.texts.size()==2+5*l.count(),"duplicate gauge text style="+style+" dense="+dense+" got="+normal.texts.size());
     Canvas missing=gauge(new Telemetry(),l,1000);check(count(missing,"—")==l.count(),"missing readout count");
     Canvas stale=gauge(t,l,100000);check(stale.texts.size()==2+5*l.count(),"duplicate stale gauge text");
     check(count(stale,"—")==0,"JS keeps its last reading");
     check(diff(pixels(normal),pixels(missing))>0,"normal differs from missing");
    }
   }
  }
  Telemetry t=new Telemetry();t.profile(true,false,false);t.rpm(new byte[]{0,0x22,0x38,0,0,0,0,0},39000);t.rpm(new byte[]{0,0x23,0x38,0,0,0,0,0},41000);
  GraphLayout l=new GraphLayout();l.signal(0,0);
  check(diff(pixels(graph(t,l,100000)),pixels(graph(new Telemetry(),l,100000)))>0,"graph draws its samples");
  Telemetry cross=new Telemetry();put(cross,0,1000,true,39000);put(cross,0,2000,true,41000);
  Telemetry gap=new Telemetry();put(gap,0,1000,true,38750);put(gap,0,2000,true,41000);
  Telemetry invalid=new Telemetry();put(invalid,0,1000,true,39000);put(invalid,0,0,false,40000);put(invalid,0,2000,true,41000);
  Canvas a=graph(cross,l,100000),b=graph(gap,l,100000),d=graph(invalid,l,100000);
  int left=(int)(l.card(0).x+64),top=(int)(l.card(0).y+25),bottom=(int)(l.card(0).bottom()-16);boolean found=false;
  for(int y=top+1;y<bottom;y++)for(int x=left;x<left+8;x++)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y)){found=true;}
  check(found,"2000ms boundary predecessor must draw inside plot");
  for(int y=top+1;y<bottom;y++)for(int x=left-5;x<left;x++)check(a.image().getRGB(x,y)==b.image().getRGB(x,y),"plot crossing leaks left");
  check(diff(pixels(b),pixels(d))==0,"invalid sample breaks crossing segment");
  Telemetry bipolar=new Telemetry();put(bipolar,11,-1,true,99000);put(bipolar,11,1,true,100000);
  GraphLayout signed=new GraphLayout();signed.signal(0,11);Canvas sc=graph(bipolar,signed,100000);
  boolean zero=false,positiveZero=false;
  for(int y=top;y<bottom;y++)for(int x=left+20;x<left+100;x++){
   if(sc.image().getRGB(x,y)==0xff49616c)zero=true;
   if(a.image().getRGB(x,y)==0xff49616c)positiveZero=true;
  }
  check(zero,"bipolar graph zero line");check(!positiveZero,"positive graph must not draw zero line");
 }
}''', encoding='utf-8')
            _, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], check=True, capture_output=True, text=True)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes), 'GaugeGraphAdapterHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_preview_renderer_compiles(self):
        from js_ui_preview import Renderer
        with tempfile.TemporaryDirectory(prefix='gauge-graph-preview-') as folder:
            renderer = Renderer(folder)
            try:
                renderer.compile()
            finally:
                renderer.close()
