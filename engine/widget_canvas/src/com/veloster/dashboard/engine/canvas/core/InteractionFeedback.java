package com.veloster.dashboard.engine.canvas.core;
public final class InteractionFeedback {
 public static final InteractionFeedback NONE=new InteractionFeedback(0,0,0,0,1,false);
 public float press,ripple,touchX,touchY,scale; public boolean active;
 InteractionFeedback() { scale=1f; }
 void set(float press,float ripple,float touchX,float touchY,float scale,boolean active) { this.press=press;this.ripple=ripple;this.touchX=touchX;this.touchY=touchY;this.scale=scale;this.active=active; }
 private InteractionFeedback(float p,float r,float x,float y,float s,boolean a) { press=p;ripple=r;touchX=x;touchY=y;scale=s;active=a; }
 public static InteractionFeedback of(float press,float ripple,float touchX,float touchY,float scale) { return new InteractionFeedback(press,ripple,touchX,touchY,scale,true); }
}
