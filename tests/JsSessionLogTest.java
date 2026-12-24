import com.veloster.dashboard.debugger.JsDiagState;
import com.veloster.dashboard.debugger.JsSessionLog;
import com.veloster.dashboard.vehicle.Telemetry;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class JsSessionLogTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        final List<String> lines=new ArrayList<String>();
        Telemetry data=new Telemetry();data.profile(false,true,false);
        JsDiagState diagnostics=new JsDiagState();
        JsSessionLog.event(1,"ignition","on");
        check(lines.isEmpty(),"nothing is recorded without an output");
        JsSessionLog.setOutput(new JsSessionLog.Output(){public void line(String text){lines.add(text);}});
        diagnostics.event("binding.vehicle_source","legacy",900);
        diagnostics.event("binding.nmode","registered",900);diagnostics.event("binding.nmode","received",950);
        data.temperatures(new byte[]{100,120},950);
        JsSessionLog.event(960,"binding.nmode","permission denied");
        JsSessionLog.event(960,"binding.nmode","received");
        JsSessionLog.event(960,"binding.media.3","registered");
        JsSessionLog.event(960,"navigation.state_destination","1");
        check(lines.size()==1&&lines.get(0).equals("JS_SESSION v=1 E t=960 binding.nmode=permission_denied"),"only listed events "+lines);
        lines.clear();
        JsSessionLog.tick(1000,data,diagnostics);JsSessionLog.tick(1500,data,diagnostics);JsSessionLog.tick(2000,data,diagnostics);
        check(lines.size()==3&&lines.get(0).endsWith("gear=N"),"first gear state and one sample a second "+lines);
        String sample=lines.get(1);
        check(sample.contains(" S t=1000 path=legacy ")&&sample.contains(" nmode=registered:1:50 "),"path and binding "+sample);
        check(sample.contains("slots=0:N,1:V:")&&sample.contains(":50:nmode,")&&sample.endsWith(",35:N"),"slot states "+sample);
        lines.clear();
        // The js-api path fills the same line.
        data.externalInput(true);data.clear();diagnostics.event("binding.vehicle_source","js-api",3000);
        data.externalValue(8,-2,true,3000,"hscan");data.externalValue(7,0,false,3000,"hscan");
        JsSessionLog.tick(3100,data,diagnostics);
        check(lines.get(0).endsWith("E t=3100 gear=-2"),"gear change at once "+lines);
        check(lines.get(1).contains("path=js-api ")&&lines.get(1).contains(",7:I:na:100:hscan,8:V:-2.0:100:hscan,"),"refused and current values differ "+lines);
        JsSessionLog.setOutput(null);

        File directory=new File(System.getProperty("java.io.tmpdir"),"js-session-"+System.nanoTime());
        JsSessionLog log=new JsSessionLog(directory);
        StringBuilder wide=new StringBuilder();for(int i=0;i<1<<20;i++)wide.append('x');
        for(int i=0;i<17;i++)check(log.write(wide.toString()),"write");
        File current=new File(directory,JsSessionLog.CURRENT),previous=new File(directory,JsSessionLog.PREVIOUS);
        check(current.length()<=8L<<20&&previous.length()<=8L<<20&&current.length()>0,"two bounded files");
        check(current.delete()&&previous.delete()&&directory.delete(),"cleanup");
        System.out.println("PASS JsSessionLogTest");
    }
}
