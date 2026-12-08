import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.performance.*;
import com.veloster.dashboard.debugger.*;
import com.veloster.dashboard.debugger.view.*;
import com.veloster.dashboard.view.f1.*;
import com.veloster.dashboard.view.graph.*;
import com.veloster.dashboard.view.gauge.*;
import com.veloster.dashboard.view.overview.*;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.i18n.UiText;import android.graphics.Canvas;
public class JsDiagnosticsPreview {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static int pixelDifference(Canvas a,Canvas b){int different=0;for(int y=60;y<480;y+=2)for(int x=0;x<800;x+=2)if(a.pixel(x,y)!=b.pixel(x,y))different++;return different;}
 static Telemetry fixture(String state){return fixture(state,"js");}
 static Telemetry fixture(String state,String vehicle){
  boolean pd=vehicle.equals("pd"),jsn=vehicle.equals("js_n"),js=vehicle.equals("js");
  Telemetry t=new Telemetry();t.profile(pd,js,jsn);
  if(state.equals("waiting"))return t;
  if(!state.equals("invalid")){
   if(js){
    t.hscanJs(0xc7,0,new byte[]{0,0,70,0,0,0,0,0},1000);
    t.hscanJs(0xc7,0x0a,new byte[]{0,0,0,(byte)142,0,0,0,0},1000);
    t.hscanJs(0xc7,0x20,new byte[]{0,1,32,33,34,35},1000);
    t.hscanJs(0xc7,0x0d,new byte[]{0,0,0,0,(byte)120,0,0,0},1000);
   }else if(pd){
    t.hscanPd(0xc7,8,new byte[]{0,0,70,0,0,0,0,0},1000);
    t.hscanPd(0xc7,2,new byte[]{0,70,0,0},1000);
   }else{
    t.hscanJsn(0xc7,7,new byte[]{0,0,74,8,32,0,0,0},1000);
    t.hscanJsn(0xc7,0x23,new byte[]{0,0,100,0,0,0,0,0},1000);
   }
   byte[] additional=new byte[40];additional[1]=94;additional[4]=4;additional[6]=1;additional[7]=0;
   additional[20]=1;additional[21]=44;additional[22]=1;
   for(int i=0;i<4;i++)additional[28+i*2]= (byte)(32+i);
   t.additional(additional,1000);
   t.gforce(new byte[]{(byte)0x89,0x31,0,20,0x7d,0x1f,0,0},1000);
  }
  if(state.equals("invalid")||state.equals("held")){
   if(js){
    t.hscanJs(0xc7,0,new byte[]{0,0,70,0,0,0,(byte)255,(byte)255},2000);
    t.hscanJs(0xc7,0x0a,new byte[]{0,0,0,(byte)255,0,0,0,0},2000);
    t.hscanJs(0xc7,0x20,new byte[]{0,0,(byte)255,(byte)255,(byte)255,(byte)255},2000);
   }else if(pd){
    t.hscanPd(0xc7,8,new byte[]{0,0,70,0,0,0,(byte)255,(byte)255},2000);
   }else{
    t.hscanJsn(0xc7,7,new byte[]{0,0,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255,(byte)255},2000);
   }
  }
  return t;
 }
 static JsDiagState observations(String state){
  JsDiagState d=new JsDiagState();
  if(state.equals("waiting"))return d;
  d.event("dct.service",state.equals("received")?"connected":state.equals("invalid")?"error":"stopped",1000);
  d.event("navigation.route.starting","start");d.event("navigation.route.source","sticky");d.event("navigation.route_state","3",1000);
  d.event("navigation.route.observer","registered");d.event("navigation.observer","registered");
  d.event("navigation.state_destination","-1",1300);d.event("navigation.notification","notice",1500);
  d.event("cluster.service","present; matching descriptor");d.event("class","com.hkmc.cluster.NavigationCluster");
  d.event("method","updateTBTInfo");d.event("micom.service","present");d.wifi(1,1,1,1,1);d.event("navigation.dipo.service","present");d.event("navigation.dipo.status","stat=1 turnByTurn=1",1400);d.hscan(1);d.event("binding.bcm","registered",1000);d.event("binding.bcm","received",1500);
  if(state.equals("received")||state.equals("held")) { d.lighting(0x80,0xe0,1700);d.lighting(0x00,0x00,1900); }
  if(state.equals("invalid")){d.event("navigation.route.invalid","bad payload");d.event("navigation.state.error","SecurityException");}
  if(state.equals("unknown")){d.event("navigation.route.source","future-source");d.event("navigation.route_state","not-an-integer",1000);}
  return d;
 }
