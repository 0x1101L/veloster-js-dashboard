package com.veloster.dashboard.engine.canvas.core;
public final class WidgetMotion {
 private WidgetMotion() {}
 public static float clamp01(float v) { return Math.max(0f,Math.min(1f,v)); }
 public static float easeOutCubic(float t) { t=1f-clamp01(t);return 1f-t*t*t; }
 public static float easeInOutCubic(float t) { t=clamp01(t);return t<.5f?4f*t*t*t:1f-(float)Math.pow(-2f*t+2f,3)/2f; }
 public static float lerp(float a,float b,float t) { return a+(b-a)*clamp01(t); }
 public static int lerpColor(int a,int b,float t) { int c=0;for(int n=0;n<32;n+=8)c|=Math.round(lerp((a>>>n)&255,(b>>>n)&255,t))<<n;return c; }
 public static float damp(float current,float target,float dtMs,float tauMs) { if(dtMs<=0)return current;if(tauMs<=0||Math.abs(target-current)<.001f)return target;float next=current+(target-current)*(1f-(float)Math.exp(-dtMs/tauMs));return Math.abs(target-next)<.001f?target:next; }
}
