package com.veloster.dashboard.vehicle;

import com.veloster.dashboard.view.DashboardView;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;
import android.os.Bundle;

/** Passive subscription to the same OEM broadcasts consumed by the home widget. */
public final class MediaReceiver {
    private static final String MODE_CHANGED="com.hkmc.intent.action.MODE_CHANGED";
    private final MediaState state;
    private Context registered;
    private BroadcastReceiver receiver;
    public MediaReceiver(MediaState state){this.state=state;}
    public synchronized void start(Context context){
        if(registered!=null)return;
        state.reset();
        IntentFilter filter=new IntentFilter();for(String action:MediaState.ACTIONS)filter.addAction(action);
        filter.addAction(MODE_CHANGED);
        final BroadcastReceiver next=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
            synchronized(MediaReceiver.this){if(receiver==this)receive(c,i);}
        }};
        receiver=next;
        try{
            // Establish the active source first: registerReceiver may synchronously
            // deliver matching sticky media state, which must not be cleared afterward.
            try{
                Class<?> type=Class.forName("com.hkmc.mode.ModeManager");
                Object manager=type.getConstructor(Context.class).newInstance(context);
                int mode=((Integer)type.getMethod("getCurrentMode").invoke(manager)).intValue();
                state.mode(mode);if(mode>=0)DashboardView.diagEvent("carplay.media.mode",mode==0x73?"active":"inactive");
            }catch(Exception e){android.util.Log.i("VehicleDash","Initial media mode unavailable; waiting for mode broadcast");}
            // Android supplies an OEM update here only when that action is sticky.
            // The same receive path handles it; no playback state is inferred otherwise.
            context.registerReceiver(next,filter);registered=context;DashboardView.diagEvent("binding.media","registered");mediaSources("registered");
        }
        catch(RuntimeException e){receiver=null;state.reset();DashboardView.diagEvent("binding.media",e instanceof SecurityException?"permission denied":"error");mediaSources(e instanceof SecurityException?"permission denied":"error");android.util.Log.e("VehicleDash","Media receiver unavailable",e);}
    }
    public synchronized void stop(){
        if(registered==null){state.reset();return;}
        BroadcastReceiver old=receiver;receiver=null;
        try{registered.unregisterReceiver(old);DashboardView.diagEvent("binding.media","stopped");mediaSources("stopped");}
        catch(RuntimeException e){DashboardView.diagEvent("binding.media",e instanceof SecurityException?"permission denied":"error");mediaSources(e instanceof SecurityException?"permission denied":"error");android.util.Log.e("VehicleDash","Media receiver detach failed",e);}
        finally{registered=null;state.reset();}
    }
    private void mediaSources(String status){
        DashboardView.diagEvent("binding.media.mode",status);
        for(int i=0;i<MediaState.ACTIONS.length;i++)DashboardView.diagEvent("binding.media."+i,status);
    }
    private void receive(Context context,Intent intent){
        if(intent==null)return;
        if(MODE_CHANGED.equals(intent.getAction())){
            DashboardView.diagEvent("binding.media.mode","received");
            try{if(intent.hasExtra("com.hkmc.mode.EXTRA_MODE_TYPE")){int mode=intent.getIntExtra("com.hkmc.mode.EXTRA_MODE_TYPE",-1);state.mode(mode);if(mode>=0)DashboardView.diagEvent("carplay.media.mode",mode==0x73?"active":"inactive");DashboardView.diagEvent("binding.media.mode","processed");}
                else DashboardView.diagEvent("binding.media.mode","invalid");}
            catch(RuntimeException e){DashboardView.diagEvent("binding.media.mode","invalid");android.util.Log.e("VehicleDash","Malformed mode update",e);}
            return;
        }
        int source=MediaState.source(intent.getAction());if(source<0)return;
        DashboardView.diagEvent("binding.media."+source,"received");
        try{
            // Android Auto uses start_time/end_time; the other widget producers use audio_*.
            String position=source==4?"start_time":"audio_current_time";
            String duration=source==4?"end_time":"audio_total_time";
            boolean invisible=intent.getBooleanExtra("invisible",false);
            state.update(source,intent.hasExtra("filename"),intent.getStringExtra("filename"),
                intent.hasExtra("artist"),intent.getStringExtra("artist"),
                intent.hasExtra(position),intent.getLongExtra(position,-1),
                intent.hasExtra(duration),intent.getLongExtra(duration,-1),
                invisible,SystemClock.elapsedRealtime());
            // A source disappearing clears playback too; stale fields in that same update
            // must not turn a playing-only footer back on.
            if(invisible){
                if(source==3)DashboardView.diagEvent("carplay.media.visibility","hidden");
                DashboardView.diagEvent("binding.media."+source,"processed");return;
            }
            state.artwork(source,intent.hasExtra("artwork_uri"),intent.getStringExtra("artwork_uri"),
                intent.getByteArrayExtra("artwork_raw_image"),intent.getBooleanExtra("default",false));
            if(source==1&&intent.hasExtra("playing_state")){
                // Some OEM builds publish this field as a Boolean, others as 0/1.
                // Typed getBooleanExtra throws when the sender uses an integer Bundle value.
                Bundle extras=intent.getExtras();Object value=extras==null?null:extras.get("playing_state");
                if(value instanceof Boolean)state.playback(source,((Boolean)value).booleanValue()?1:0);
                else if(value instanceof Number){int status=((Number)value).intValue();state.playback(source,status==1?1:status==0?0:-1);}
            }
            else if(source==4&&intent.hasExtra("state")){
                int status=intent.getIntExtra("state",0);state.playback(source,status==2?1:status==1?0:-1);
            }else if(source!=1&&source!=4&&intent.hasExtra("playstate")){
                // OEM partial widget broadcasts use -1 for an omitted field.
                int status=intent.getIntExtra("playstate",-1);
                if(status!=-1)state.playback(source,status==0||status==1?status:-1);
            }
            if(source==3){
                if(intent.hasExtra("invisible"))DashboardView.diagEvent("carplay.media.visibility",intent.getBooleanExtra("invisible",false)?"hidden":"visible");
                if(intent.hasExtra("playstate")){
                    int status=intent.getIntExtra("playstate",-1);
                    if(status==0||status==1)DashboardView.diagEvent("carplay.media.playback",status==1?"playing":"paused");
                }
            }
            DashboardView.diagEvent("binding.media."+source,"processed");
        }catch(RuntimeException e){DashboardView.diagEvent("binding.media."+source,"invalid");android.util.Log.e("VehicleDash","Malformed media update",e);}
    }
}
