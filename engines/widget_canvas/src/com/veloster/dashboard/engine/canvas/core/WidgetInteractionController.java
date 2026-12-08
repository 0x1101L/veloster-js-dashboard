package com.veloster.dashboard.engine.canvas.core;
public final class WidgetInteractionController {
 public static final long PRESS_MS=80L, RELEASE_MS=180L, CANCEL_MS=110L;
 private static final class Slot { String id;float x,y,startPress;long start;int phase;final InteractionFeedback feedback=new InteractionFeedback(); }
 private final Slot[] slots=new Slot[8]; private boolean reduceMotion;
 public WidgetInteractionController(){for(int i=0;i<slots.length;i++)slots[i]=new Slot();}
 public void setReduceMotion(boolean v){reduceMotion=v;} public boolean isReduceMotion(){return reduceMotion;}
 public void clear(){for(Slot s:slots)s.id=null;}
 private float press(Slot s,long now){float t=Math.max(0,now-s.start);return s.phase==0?0.25f+0.75f*WidgetMotion.easeOutCubic(t/(float)PRESS_MS):s.startPress*(1f-WidgetMotion.clamp01(t/(s.phase==1?RELEASE_MS:CANCEL_MS)));}
 private Slot find(String id,long now){if(id==null)return null;for(Slot s:slots){if(s.id!=null&&(now<s.start||(s.phase!=0&&now-s.start>=(s.phase==1?RELEASE_MS:CANCEL_MS))))s.id=null;if(id.equals(s.id))return s;}return null;}
 public void onPress(String id,float x,float y,long now){if(id==null)return;Slot s=find(id,now);if(s==null){for(Slot v:slots)if(v.id==null){s=v;break;}}if(s==null)s=slots[0];s.id=id;s.x=x;s.y=y;s.start=now;s.phase=0;}
 private void finish(String id,long now,int phase){Slot s=find(id,now);if(s!=null){s.startPress=phase==1?Math.max(0.35f,press(s,now)):press(s,now);s.start=now;s.phase=phase;}}
 public void onRelease(String id,long now){finish(id,now,1);} public void onCancel(String id,long now){finish(id,now,2);}
 public boolean hasActive(long now){boolean active=false;for(Slot s:slots){if(s.id!=null&&(now<s.start||(s.phase!=0&&now-s.start>=(s.phase==1?RELEASE_MS:CANCEL_MS))))s.id=null;if(s.id!=null)active=true;}return !reduceMotion&&active;}
 public InteractionFeedback feedbackFor(String id,long now){Slot s=find(id,now);if(reduceMotion||s==null)return InteractionFeedback.NONE;float p=press(s,now),r=s.phase==1?WidgetMotion.clamp01((now-s.start)/(float)RELEASE_MS):0f;s.feedback.set(p,r,s.x,s.y,1f-.022f*p,true);return s.feedback;}
}
