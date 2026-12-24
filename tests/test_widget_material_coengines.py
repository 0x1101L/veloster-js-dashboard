"""Host verification of Material surface tokens and Liquid Glass rendering."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
from dashboard_runtime import compile_runtime
from test_quick_entry_runtime import java_tools


class MaterialCoengineTests(unittest.TestCase):
    def test_surface_and_glass_contract(self):
        with tempfile.TemporaryDirectory(prefix='coengine-') as folder:
            _, classes = compile_runtime(folder)
            source = Path(folder) / 'CoengineHost.java'
            source.write_text('''
import android.graphics.*;
import com.veloster.dashboard.engine.canvas.material.*;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import java.lang.reflect.*;
import com.veloster.dashboard.theme.*;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import java.util.Map;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.overview.OverviewLayout;
import com.veloster.dashboard.vehicle.Telemetry;
public class CoengineHost {
 static void ok(boolean v,String m){if(!v)throw new AssertionError(m);}
 static class RecordingCanvas extends Canvas {
  Paint target; int bridgeShapes;
  RecordingCanvas(Paint p){super(800,480);target=p;}
  public void drawRoundRect(RectF r,float x,float y,Paint p){if(p==target)bridgeShapes++;super.drawRoundRect(r,x,y,p);}
  public void drawPath(Path path,Paint p){if(p==target)bridgeShapes++;super.drawPath(path,p);}
 }
 static void rendererContracts(ThemeCatalog catalog,android.content.Context context)throws Exception {
  WidgetEngineFlags.setEngineMode(WidgetEngineFlags.ENGINE_WIDGET_CANVAS);
  for(String id:new String[]{"material_auto_cowork","f1_2"}) for(boolean js:new boolean[]{false,true}) {
   ThemeSpec theme=catalog.find(id);ok(theme.shell().left()&&theme.shell().dock(),id+" dock fixture");
   Object renderer=js?new JsPitRenderer():new PitRenderer();Class<?> type=renderer.getClass();
   type.getMethod("setTheme",ThemeSpec.class,ThemeResources.class).invoke(renderer,theme,ThemeResources.load(context,theme));
   Field bf=type.getDeclaredField("widgetBridge");bf.setAccessible(true);WidgetThemeBridge bridge=(WidgetThemeBridge)bf.get(renderer);
   Method button=type.getDeclaredMethod("menuButton",Canvas.class,String.class,int.class,boolean.class);button.setAccessible(true);
   RecordingCanvas off=new RecordingCanvas(bridge.paint()),on=new RecordingCanvas(bridge.paint());
   button.invoke(renderer,off,"Overview",DashboardPage.OVERVIEW,false);button.invoke(renderer,on,"Overview",DashboardPage.OVERVIEW,true);
   ok(off.bridgeShapes==0,id+" "+type.getSimpleName()+" unselected dock has no box");
   Field mf=type.getDeclaredField("pageMenu");mf.setAccessible(true);
   DashboardPage.Bounds bounds=DashboardPage.navigationBounds(theme,(DashboardPage.Menu)mf.get(renderer),DashboardPage.OVERVIEW);
   int edgeX=Math.round(bounds.x+5),edgeY=Math.round(bounds.y+5);
   ok((off.pixel(edgeX,edgeY)>>>24)==0,id+" "+type.getSimpleName()+" unselected icon has no opaque background");
   ok(on.bridgeShapes>0,id+" "+type.getSimpleName()+" selected dock highlight");
   int subtle=0;for(int y=0;y<480;y++)for(int x=0;x<800;x++){
    int pixel=on.pixel(x,y);if(pixel!=off.pixel(x,y)&&(pixel>>>24)>0&&(pixel>>>24)<255)subtle++;
   }
   ok(subtle>0,id+" "+type.getSimpleName()+" selected highlight has translucent pixels");
   Telemetry telemetry=new Telemetry();telemetry.profile(!js,js,false);telemetry.speed(75,1000);
   RecordingCanvas full=new RecordingCanvas(bridge.paint());
   type.getMethod("draw",Canvas.class,int.class,int.class,boolean.class,Telemetry.class,long.class).invoke(renderer,full,800,480,false,telemetry,1000L);
   ok(full.bridgeShapes>on.bridgeShapes,id+" "+type.getSimpleName()+" dock surface rendered through widgetBridge");
  }
  for(String id:new String[]{"glass_dock","glass_dock_dark","auto_rail"}) for(boolean js:new boolean[]{false,true}) {
   ThemeSpec theme=catalog.find(id);ok(theme!=null&&theme.shell().left()&&theme.shell().dock(),id+" dock fixture");
   Object renderer=js?new JsPitRenderer():new PitRenderer();Class<?> type=renderer.getClass();String label=id+" "+type.getSimpleName();
   type.getMethod("setTheme",ThemeSpec.class,ThemeResources.class).invoke(renderer,theme,ThemeResources.load(context,theme));
   Field mf=type.getDeclaredField("pageMenu");mf.setAccessible(true);DashboardPage.Menu menu=(DashboardPage.Menu)mf.get(renderer);menu.icons(true);
   Method button=type.getDeclaredMethod("menuButton",Canvas.class,String.class,int.class,boolean.class);button.setAccessible(true);
   for(int page:new int[]{DashboardPage.PERFORMANCE,DashboardPage.OVERVIEW,DashboardPage.F1,DashboardPage.GAUGES,DashboardPage.GRAPHS,DashboardPage.SETTINGS,DashboardPage.BACK}) {
    Canvas off=new Canvas(800,480),on=new Canvas(800,480);button.invoke(renderer,off,"",page,false);button.invoke(renderer,on,"",page,true);
    DashboardPage.Bounds b=DashboardPage.navigationBounds(theme,menu,page),dock=DashboardPage.leftMenuBounds(theme);
    int painted=0,marked=0;for(int y=0;y<480;y++)for(int x=0;x<800;x++) {
     boolean ink=(off.pixel(x,y)>>>24)!=0;if(ink) {painted++;ok(b.contains(x+.5f,y+.5f),label+" button stays inside its touch area: "+page);}
     if(on.pixel(x,y)!=off.pixel(x,y)) {marked++;ok(x>=dock.x&&x<dock.x+dock.width,label+" page marker stays on the dock");}
    }
    ok(painted>100,label+" draws page "+page);if(page!=DashboardPage.BACK)ok(marked>0,label+" marks page "+page);
   }
  }
  ThemeSpec original=catalog.find("original");ok(original.overviewCardTopLine(),"original stripe fixture");
  OverviewLayout layout=new OverviewLayout();layout.theme(original);layout.viewport(800,480);
  Class<?> cards=Class.forName("com.veloster.dashboard.view.overview.OverviewCardRenderer");
  Constructor<?> ctor=cards.getDeclaredConstructors()[0];ctor.setAccessible(true);
  Object instance=ctor.newInstance(new com.veloster.dashboard.theme.ThemeSurface());
  Method frame=cards.getDeclaredMethod("frame",Canvas.class,OverviewLayout.class,int.class,ThemeSpec.OverviewCardStyle.class,int.class);frame.setAccessible(true);
  Canvas stripe=new Canvas(800,480);int accent=0xff12e456;
  frame.invoke(instance,stripe,layout,0,original.overviewCardStyle(ThemeSpec.OverviewCardKind.STANDARD),accent);
  int x=Math.round(layout.leftAt(0)),y=Math.round(layout.topAt(0));
  int right=Math.round(x+layout.widthAt(0))-1,bottom=Math.round(y+layout.heightAt(0))-1;
  ok((stripe.pixel(right,y)>>>24)==0 && (stripe.pixel(x,bottom)>>>24)==0,
     "original diagonal chamfers transparent");
  ok((stripe.pixel(x,y)>>>24)>0 && (stripe.pixel(right,bottom)>>>24)>0,
     "original other corners filled");
  ok(stripe.pixel(x,y)==accent && stripe.pixel(x+52,y+1)==accent,"53x2 accent stripe");
  ok(stripe.pixel(x+53,y+1)!=accent && stripe.pixel(x,y+2)!=accent,"stripe dimensions");
 }
 public static void main(String[] args)throws Exception {
  System.setProperty("dashboard.assets",System.getProperty("user.dir")+"/themes/assets");
  ThemeCatalog catalog=ThemeCatalog.load(new android.content.Context()); WidgetThemeBridge bridge=new WidgetThemeBridge();
  String[] ids={"material_auto_cowork","f1_2","f1_2_optics","original"};
  Class[] types={MaterialAutoMaterial.class,LiquidGlassMaterial.class,LiquidGlassMaterial.class,FlatMaterial.class};
  for(int i=0;i<ids.length;i++) { ThemeSpec t=catalog.find(ids[i]); ok(t!=null,"theme "+ids[i]); Object engine=bridge.engineFor(t,ThemeSpec.SurfaceRole.DATA_CARD); ok(types[i].isInstance(((com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine)engine).getMaterial()),"route "+ids[i]); }
  ok(bridge.engineFor(catalog.find("f1_2"),ThemeSpec.SurfaceRole.DATA_CARD)!=bridge.engineFor(catalog.find("f1_2_optics"),ThemeSpec.SurfaceRole.DATA_CARD),"separate glass and blurred flat engines");
  int previous=0;
  for(int i=0;i<4;i++){int v=MaterialSurfaceTokens.tonalSurfaceColor(0xff171b20,0xff9ccbff,i);if(i>0)ok(v!=previous,"tonal levels");previous=v;}
  ok(MaterialSurfaceTokens.clampShapeRadius(24,80,80)==24,"extra large radius");
  Paint p=new Paint(3);p.setColor(0xff123456);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setTextSize(19);
  Shader shader=new LinearGradient(0,0,10,10,0xff000000,0xffffffff,Shader.TileMode.CLAMP);p.setShader(shader);
  MaterialAutoMaterial m=new MaterialAutoMaterial();Canvas mc=new Canvas(100,100);
  m.drawBox(mc,new BoxWidget(10,10,80,80),WidgetStyle.of(0xff171b20,0,0,24,0),p);
  ok(mc.pixel(50,50)!=0xff171b20,"tonal fill");
  ok(p.getShader()==shader&&p.getColor()==0xff123456&&p.getStyle()==Paint.Style.STROKE&&p.getStrokeWidth()==3&&p.getTextSize()==19,"material paint");
  LiquidGlassMaterial glass=new LiquidGlassMaterial(); Bitmap backdrop=new Bitmap(120,80);
  for(int radius=2;radius<=10;radius+=2){glass.setBackdrop(backdrop,radius);glass.drawBox(new Canvas(100,100),new BoxWidget(5,5,80,80),WidgetStyle.of(0x88102030,0,0,24,0),p);}
  Field f=LiquidGlassMaterial.class.getDeclaredField("cache");f.setAccessible(true);ok(((Map)f.get(glass)).size()==4,"LRU bound");
  glass.setOpticalProfile(0xf0ffffff,0x40000000,0,0,false,false);glass.setBackdrop(null,0);
  Canvas c=new Canvas(100,100);glass.drawBox(c,new BoxWidget(5,5,80,80),WidgetStyle.of(0x88102030,0,0,0,0),p);
  ok(c.pixel(40,15)!=c.pixel(40,75),"frost gradient");
  glass.setOpticalProfile(0x10102030,0x10102030,0,0,true,true);Canvas reduced=new Canvas(100,100);
  glass.drawBox(reduced,new BoxWidget(5,5,80,80),WidgetStyle.of(0x10102030,0,0,24,0),p);
  ok((reduced.pixel(40,40)>>>24)>=236,"reduced transparency");
  ok(p.getShader()==shader&&p.getColor()==0xff123456&&p.getStyle()==Paint.Style.STROKE&&p.getStrokeWidth()==3&&p.getTextSize()==19,"glass paint");
  rendererContracts(catalog,new android.content.Context());
  ThemeSpec f12=catalog.find("f1_2");
  ThemeResources f12Res=ThemeResources.load(new android.content.Context(),f12);
  WidgetThemeBridge f12Bridge=new WidgetThemeBridge();
  f12Bridge.pushViewport(0,0,1,800,480);
  try{
   f12Bridge.updateBackdrop(f12Res,f12,ThemeSpec.SurfaceRole.DATA_CARD,0,0,1);
   LiquidGlassMaterial realGlass=(LiquidGlassMaterial)((com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine)
     f12Bridge.engineFor(f12,ThemeSpec.SurfaceRole.DATA_CARD)).getMaterial();
   Canvas blurred=new Canvas(240,140);blurred.drawColor(0xff0b1218);
   f12Bridge.engineFor(f12,ThemeSpec.SurfaceRole.DATA_CARD).drawBox(
     blurred,new BoxWidget(20,20,200,100),f12Bridge.boxStyle(f12,ThemeSpec.SurfaceRole.DATA_CARD,0,0,-1,1),f12Bridge.paint());
   Field cacheField=LiquidGlassMaterial.class.getDeclaredField("cache");cacheField.setAccessible(true);
   ok(((Map)cacheField.get(realGlass)).size()>0,"bundled f1_2 populates blur cache");
   ThemeSpec f12BlurOff=f12.withLiquidGlassOptions(f12.liquidGlassTransparencyLevel(),3,f12.liquidGlassHighlightLevel());
   WidgetThemeBridge offBridge=new WidgetThemeBridge();offBridge.pushViewport(0,0,1,800,480);
   try{
    offBridge.updateBackdrop(f12Res,f12BlurOff,ThemeSpec.SurfaceRole.DATA_CARD,0,0,1);
    Canvas noBlur=new Canvas(240,140);noBlur.drawColor(0xff0b1218);
    offBridge.engineFor(f12BlurOff,ThemeSpec.SurfaceRole.DATA_CARD).drawBox(
      noBlur,new BoxWidget(20,20,200,100),offBridge.boxStyle(f12BlurOff,ThemeSpec.SurfaceRole.DATA_CARD,0,0,-1,1),offBridge.paint());
    int blurDiff=0;
    for(int y=24;y<116;y++)for(int x=24;x<216;x++)if(blurred.pixel(x,y)!=noBlur.pixel(x,y))blurDiff++;
    ok(blurDiff>0,"bundled f1_2 blurred render differs from blurLevel=3 off state");
    Method effectiveBlur=WidgetThemeBridge.class.getDeclaredMethod("effectiveBlurRadius",ThemeSpec.class,ThemeSpec.SurfaceRole.class);
    effectiveBlur.setAccessible(true);
    ThemeSpec f12Standard=f12.withLiquidGlassOptions(f12.liquidGlassTransparencyLevel(),1,f12.liquidGlassHighlightLevel());
    ok(!f12Standard.hasExplicitBlur(ThemeSpec.SurfaceRole.DATA_CARD)&&!f12Standard.hasExplicitBlur(ThemeSpec.SurfaceRole.NAVIGATION_DOCK),"bundled f1_2 omits explicit surfaceBlur");
    ok(((Integer)effectiveBlur.invoke(null,f12Standard,ThemeSpec.SurfaceRole.DATA_CARD)).intValue()==10,"omitted DATA_CARD glass defaults to radius 10");
    ok(((Integer)effectiveBlur.invoke(null,f12Standard,ThemeSpec.SurfaceRole.NAVIGATION_DOCK)).intValue()==14,"omitted NAVIGATION_DOCK glass defaults to radius 14");
    Method setSurfaceBlur=ThemeSpec.class.getDeclaredMethod("surfaceBlur",Map.class);setSurfaceBlur.setAccessible(true);
    ThemeSpec explicitZero=f12.withLiquidGlassOptions(f12.liquidGlassTransparencyLevel(),1,f12.liquidGlassHighlightLevel());
    java.util.EnumMap<ThemeSpec.SurfaceRole,Integer> zeroMap=new java.util.EnumMap<ThemeSpec.SurfaceRole,Integer>(ThemeSpec.SurfaceRole.class);
    zeroMap.put(ThemeSpec.SurfaceRole.DATA_CARD,0);
    setSurfaceBlur.invoke(explicitZero,zeroMap);
    ok(explicitZero.hasExplicitBlur(ThemeSpec.SurfaceRole.DATA_CARD)&&explicitZero.blurFor(ThemeSpec.SurfaceRole.DATA_CARD)==0,"explicit zero surfaceBlur preserved");
    ok(((Integer)effectiveBlur.invoke(null,explicitZero,ThemeSpec.SurfaceRole.DATA_CARD)).intValue()==0,"explicit surfaceBlur=0 keeps glass blur off");
    ok(((Integer)effectiveBlur.invoke(null,explicitZero,ThemeSpec.SurfaceRole.NAVIGATION_DOCK)).intValue()==14,"other omitted glass role still uses default radius");
    WidgetThemeBridge zeroBridge=new WidgetThemeBridge();zeroBridge.pushViewport(0,0,1,800,480);
    try{
     zeroBridge.updateBackdrop(f12Res,explicitZero,ThemeSpec.SurfaceRole.DATA_CARD,0,0,1);
     LiquidGlassMaterial zeroGlass=(LiquidGlassMaterial)((com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine)
       zeroBridge.engineFor(explicitZero,ThemeSpec.SurfaceRole.DATA_CARD)).getMaterial();
     Canvas explicitZeroCanvas=new Canvas(240,140);explicitZeroCanvas.drawColor(0xff0b1218);
     zeroBridge.engineFor(explicitZero,ThemeSpec.SurfaceRole.DATA_CARD).drawBox(
       explicitZeroCanvas,new BoxWidget(20,20,200,100),zeroBridge.boxStyle(explicitZero,ThemeSpec.SurfaceRole.DATA_CARD,0,0,-1,1),zeroBridge.paint());
     ok(((Map)cacheField.get(zeroGlass)).size()==0,"explicit surfaceBlur=0 skips blur cache");
     int zeroVsOffDiff=0;
     for(int y=24;y<116;y++)for(int x=24;x<216;x++)if(explicitZeroCanvas.pixel(x,y)!=noBlur.pixel(x,y))zeroVsOffDiff++;
     ok(zeroVsOffDiff==0,"explicit surfaceBlur=0 matches blurLevel=3 off pixels");
    }finally{zeroBridge.popViewport();}
    ThemeSpec explicitEight=f12.withLiquidGlassOptions(f12.liquidGlassTransparencyLevel(),1,f12.liquidGlassHighlightLevel());
    java.util.EnumMap<ThemeSpec.SurfaceRole,Integer> eightMap=new java.util.EnumMap<ThemeSpec.SurfaceRole,Integer>(ThemeSpec.SurfaceRole.class);
    eightMap.put(ThemeSpec.SurfaceRole.DATA_CARD,8);
    setSurfaceBlur.invoke(explicitEight,eightMap);
    ok(((Integer)effectiveBlur.invoke(null,explicitEight,ThemeSpec.SurfaceRole.DATA_CARD)).intValue()==8,"explicit positive surfaceBlur is preserved over glass default");
   }finally{offBridge.popViewport();}
  }finally{f12Bridge.popViewport();}
  ThemeSpec mat=catalog.find("material_auto_cowork");
  WidgetThemeBridge matBridge=new WidgetThemeBridge();
  ThemeSpec.SurfaceRole[] roles={
    ThemeSpec.SurfaceRole.DATA_CARD,ThemeSpec.SurfaceRole.PANEL,
    ThemeSpec.SurfaceRole.MEDIA_CONTAINER,ThemeSpec.SurfaceRole.NAVIGATION_DOCK
  };
  float prevLum=-1f; int cardBorder=0, cardFill=0;
  for(ThemeSpec.SurfaceRole role:roles){
   Canvas rc=new Canvas(100,100);
   matBridge.engineFor(mat,role).drawBox(
     rc,new BoxWidget(10,10,80,80),matBridge.boxStyle(mat,role,mat.panel,mat.stroke,12,1),matBridge.paint());
   int center=rc.pixel(50,50);
   float lum=(((center>>>16)&255)*.2126f)+(((center>>>8)&255)*.7152f)+((center&255)*.0722f);
   ok(lum>prevLum,"material_auto_cowork tonal brightness increases with role elevation: "+role);
   prevLum=lum;
   if(role==ThemeSpec.SurfaceRole.DATA_CARD){cardFill=center;cardBorder=rc.pixel(50,10);}
  }
  ok(MaterialSurfaceTokens.outlineVariantColor(cardFill,mat.stroke)!=mat.stroke,"outlineVariant softens explicit stroke");
  ok(cardBorder!=cardFill&&cardBorder!=mat.stroke,"resting DATA_CARD draws softened outlineVariant border");
  Canvas activeCanvas=new Canvas(100,100);
  matBridge.engineFor(mat,ThemeSpec.SurfaceRole.NAVIGATION_BUTTON).drawBox(
    activeCanvas,new BoxWidget(10,10,80,80),matBridge.boxStyle(mat,ThemeSpec.SurfaceRole.NAVIGATION_BUTTON,mat.panel,mat.accent,12,1),matBridge.paint());
  ok(activeCanvas.pixel(50,10)!=cardBorder,"emphasized outline differs from resting outlineVariant");
  Paint flatStrokePaint=new Paint(0);MaterialAutoMaterial outlineUnit=new MaterialAutoMaterial();
  Canvas restUnit=new Canvas(60,60),emphUnit=new Canvas(60,60);
  outlineUnit.setTonalProfile(0xff9ccbff,1,0,false);
  outlineUnit.drawBox(restUnit,new BoxWidget(10,10,40,40),WidgetStyle.of(0xff171b20,0xff405060,0,4,1),flatStrokePaint);
  outlineUnit.setTonalProfile(0xff9ccbff,1,0,true);
  outlineUnit.drawBox(emphUnit,new BoxWidget(10,10,40,40),WidgetStyle.of(0xff171b20,0xff9ccbff,0,4,1),flatStrokePaint);
  ok(restUnit.pixel(30,10)==MaterialSurfaceTokens.outlineVariantColor(restUnit.pixel(30,30),0xff405060),"unit resting outlineVariant");
  ok(emphUnit.pixel(30,10)==0xff9ccbff,"unit emphasized outline");
  System.out.println("PASS coengine surfaces, cache, gradients, paint and renderer contracts");
 }
}''', encoding='utf-8')
            java, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], check=True)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes), 'CoengineHost'], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == '__main__':
    unittest.main()
