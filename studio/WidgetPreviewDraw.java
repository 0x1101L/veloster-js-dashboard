import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.core.WidgetFrame;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreen;
import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreenFactory;
import com.veloster.dashboard.engine.canvas.screen.WidgetCanvasAdapter;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
import com.veloster.dashboard.vehicle.ShiftGuide;
import com.veloster.dashboard.vehicle.Telemetry;

/** Renders the synthetic widget samples in the desktop host. */
final class WidgetPreviewDraw {
    private static final WidgetCanvasAdapter ADAPTER = WidgetCanvasAdapter.createDefault();
    private static final CanvasWidgetEngine ENGINE = new CanvasWidgetEngine(new FlatMaterial());

    static void draw(Canvas c, int width, int height, long now, Telemetry telemetry, int shiftTarget) {
        Paint paint = new Paint(3);
        c.drawColor(0xff10151c);
        long captured=Long.getLong("dashboard.widget.rpm.captured",now);
        float rpm;
        try{rpm=Float.parseFloat(System.getProperty("dashboard.widget.rpm","0"));}
        catch(NumberFormatException ignored){rpm=0f;}
        String status=System.getProperty("dashboard.widget.rpm.status","missing");
        WidgetFrame frame=new WidgetFrame(
                width,height,captured,now,rpm,status,
                System.getProperty("dashboard.widget.title","Synthetic track"),"sample-album-art");
        if(Boolean.getBoolean("dashboard.widget.f1.factory")){
            WidgetNode tree;
            if(Boolean.getBoolean("dashboard.widget.f1.telemetry")){
                Telemetry.Sample[] samples=telemetry.snapshot(now);
                Telemetry.Sample rpmSample=samples[0];
                Telemetry.Sample speedSample=samples[7];
                Telemetry.Sample gearSample=samples[8];
                ShiftGuide.Cue cue=
                        ShiftGuide.evaluate(samples,shiftTarget,telemetry.pdLayoutProfile());
                boolean cueFresh=rpmSample.valid&&rpmSample.ageMs<=500;
                String rpmStatus=rpmSample.valid?"normal":rpmSample.seen?"stale":"missing";
                tree=F1WidgetScreenFactory.create(
                        width,height,speedSample.valid?String.valueOf(Math.round(speedSample.value)):"—",
                        gearSample.valid?Telemetry.gearLabel((int)gearSample.value):"—",
                        rpmSample.valid?rpmSample.value:Float.NaN,rpmStatus,cue.leds,cue.shift,
                        cue.shift&&(now/250)%2==0,shiftTarget,cueFresh);
            }else{
                tree=F1WidgetScreenFactory.create(
                        width,height,System.getProperty("dashboard.widget.speed","0"),
                        System.getProperty("dashboard.widget.gear","N"),
                        rpm,
                        frame.isRpmFresh(2000L)?"normal":("missing".equals(status)?"missing":"stale"),
                        Integer.getInteger("dashboard.widget.shift.leds",0),
                        Boolean.getBoolean("dashboard.widget.shift.active"),
                        Boolean.getBoolean("dashboard.widget.shift.blink"),
                        Integer.getInteger("dashboard.widget.shift.target",6000),
                        Boolean.parseBoolean(System.getProperty("dashboard.widget.shift.fresh","true")));
            }
            ENGINE.drawTree(c,tree,paint);
            return;
        }
        ADAPTER.draw(c,frame,F1WidgetScreen.create(),paint);
    }
}
