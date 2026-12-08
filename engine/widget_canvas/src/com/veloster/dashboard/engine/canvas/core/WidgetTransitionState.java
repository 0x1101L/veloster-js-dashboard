package com.veloster.dashboard.engine.canvas.core;

public final class WidgetTransitionState {
    private boolean reduce, mediaInit, mediaTarget, navInit;
    private float mediaFrom, mediaTo;
    private long mediaStart, navStart;
    private int navPage;
    private final float[] navFrom = new float[4], navTo = new float[4];
    private final float[] gauge = new float[32], gaugeTarget = new float[32];
    private final long[] gaugeTime = new long[32];
    private final boolean[] gaugeInit = new boolean[32];
    private final float[] leds = new float[15], ledFrom = new float[15];
    private final long[] ledStart = new long[15];
    private final boolean[] ledFading = new boolean[15];
    public void setReduceMotion(boolean value) { reduce = value; }
    public boolean isReduceMotion() { return reduce; }
    public void reset() {
        mediaInit = navInit = false;
        for (int i=0;i<32;i++) gaugeInit[i]=false;
        for (int i=0;i<15;i++) { leds[i]=0; ledFading[i]=false; }
    }
    public void setMediaExpanded(boolean expanded,long now) {
        if (!mediaInit || reduce) { mediaInit=true;mediaTarget=expanded;mediaFrom=mediaTo=expanded?1:0;mediaStart=now;return; }
        if (expanded!=mediaTarget) { mediaFrom=mediaProgress(now);mediaTo=expanded?1:0;mediaTarget=expanded;mediaStart=now; }
    }
    public float mediaProgress(long now) { return (reduce||!mediaInit||now<mediaStart)?mediaTo:WidgetMotion.lerp(mediaFrom,mediaTo,WidgetMotion.easeOutCubic((now-mediaStart)/220f)); }
    public boolean isMediaAnimating(long now) { return !reduce && mediaInit && mediaFrom!=mediaTo && now>=mediaStart && now-mediaStart<220; }
    private float nav(int i,long now) { return (reduce||!navInit||now<navStart)?navTo[i]:WidgetMotion.lerp(navFrom[i],navTo[i],WidgetMotion.easeOutCubic((now-navStart)/180f)); }
    public void setActiveNav(int pageId,float x,float y,float w,float h,long now) {
        boolean snap=!navInit||reduce||(navTo[0]!=x&&navTo[1]!=y);
        if (!snap && pageId==navPage && navTo[0]==x && navTo[1]==y) return;
        for(int i=0;i<4;i++) navFrom[i]=snap?0:nav(i,now);
        navTo[0]=x;navTo[1]=y;navTo[2]=w;navTo[3]=h;
        if(snap)for(int i=0;i<4;i++)navFrom[i]=navTo[i];
        navInit=true;navPage=pageId;navStart=now;
    }
    public float navX(long now){return nav(0,now);} public float navY(long now){return nav(1,now);}
    public float navW(long now){return nav(2,now);} public float navH(long now){return nav(3,now);}
    public boolean isNavSliding(long now){return !reduce&&navInit&&now>=navStart&&now-navStart<180&&(navFrom[0]!=navTo[0]||navFrom[1]!=navTo[1]||navFrom[2]!=navTo[2]||navFrom[3]!=navTo[3]);}
    public float dampGauge(int slot,float target,boolean valid,long now) {
        if(slot<0||slot>=32)throw new IllegalArgumentException("gauge slot must be 0..31");
        if(!valid||Float.isNaN(target)||Float.isInfinite(target)){gaugeInit[slot]=false;gauge[slot]=target;gaugeTarget[slot]=target;return target;}
        if(!gaugeInit[slot]||reduce||now<gaugeTime[slot]){gauge[slot]=target;gaugeInit[slot]=true;} else gauge[slot]=WidgetMotion.damp(gauge[slot],target,now-gaugeTime[slot],95f);
        gaugeTime[slot]=now;gaugeTarget[slot]=target;return gauge[slot];
    }
    public boolean hasActiveGauges(long now){if(reduce)return false;for(int i=0;i<32;i++)if(gaugeInit[i]&&now-gaugeTime[i]<400L&&now>=gaugeTime[i]&&Math.abs(gaugeTarget[i]-gauge[i])>=.001f)return true;return false;}
    public float[] updateShiftLeds(int count,boolean shift,boolean blinkOn,boolean fresh,long now){
        for(int i=0;i<15;i++){
            boolean lit=fresh&&(shift?blinkOn:i<count);
            if(reduce||!fresh){leds[i]=lit?1:0;ledFading[i]=false;}
            else if(lit){leds[i]=1;ledFading[i]=false;}
            else {if(!ledFading[i]&&leds[i]>0){ledFrom[i]=leds[i];ledStart[i]=now;ledFading[i]=true;}if(ledFading[i]){if(now<ledStart[i]||now-ledStart[i]>=70){leds[i]=0;ledFading[i]=false;}else leds[i]=ledFrom[i]*(1f-WidgetMotion.clamp01((now-ledStart[i])/70f));}}
        }return leds;
    }
    public boolean hasActive(long now){if(isMediaAnimating(now)||isNavSliding(now)||hasActiveGauges(now))return true;if(!reduce)for(int i=0;i<15;i++)if(ledFading[i]&&now>=ledStart[i]&&now-ledStart[i]<70)return true;return false;}
}
