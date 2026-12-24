package com.veloster.dashboard.view.glass;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;

/** App icons and small symbols of the Glass Dock screens; all of them are drawn for this app. */
final class GlassIcons {
    static final int DASH=0,F1=1,MUSIC=2,GAUGE=3,GRAPH=4,SETTINGS=5,PHONE=6,CAR=7,APPS=8,BLUETOOTH=9,WIFI=10,USB=11,DIAGNOSTICS=12,RESTART=13;
    /** Groups of the settings list. */
    static final int SCREEN=14,PAGES=15,VEHICLE=16,LANGUAGE=17;
    static final int COUNT=18;
    private static final int[] TOP={0x4aa8ff,0x45464c,0xfc5d72,0x5be077,0xffffff,0xb5b7be,0x5fe07a,0x59617a,0xffc24a,0x5b9dff,0x4fd6e8,0x8f9bff,0x5d6470,0xff8a7a,0x45aaff,0xffa640,0x5fe07a,0x7d8cff};
    private static final int[] BOTTOM={0x0a66f2,0x151517,0xf4203a,0x22b14a,0xe6e9f0,0x74767e,0x1fae45,0x262b3a,0xf08a00,0x1f57e0,0x0c93b5,0x4b45e0,0x262a31,0xd93a2b,0x0a63f0,0xf26a05,0x1fae45,0x4b45e0};
    private final Shader[] tiles=new Shader[COUNT],symbols=new Shader[6];
    private final GlassInk g;
    GlassIcons(GlassInk ink){g=ink;}

    /** One 50 px app icon around a centre, scaled. */
    void app(int id,float x,float y,float scale,float press){
        Canvas c=g.c;float k=scale*(1-.08f*press);
        c.save();c.translate(x,y);c.scale(k,k);
        if(tiles[id]==null)tiles[id]=GlassInk.vertical(-25,25,0xff000000|TOP[id],0xff000000|BOTTOM[id]);
        g.round(-25,-25,50,50,11.5f,g.shade(tiles[id],1));
        glyph(id,BOTTOM[id]);
        if(press>0)g.round(-25,-25,50,50,11.5f,g.fill(0,.25f*press));
        c.restore();
    }
    private void glyph(int id,int hole){
        Canvas c=g.c;final int w=GlassInk.WHITE;
        switch(id){
        case DASH:
            g.round(-16,-15,18.5f,30,4.5f,g.fill(w,1));g.round(5.5f,-15,10.5f,13.3f,3.6f,g.fill(w,1));g.round(5.5f,1.7f,10.5f,13.3f,3.6f,g.fill(w,1));break;
        case F1:
            flag();break;
        case MUSIC:
            note(GlassInk.WHITE);break;
        case GAUGE:
            g.arc(0,0,16.5f,135,270,g.stroke(w,1,5));c.drawLine(0,1,8,-7.5f,g.stroke(w,1,4));c.drawCircle(0,1,4.2f,g.fill(w,1));break;
        case GRAPH:
            for(int i=-1;i<2;i++)c.drawRect(-17,i*10+.4f,17,i*10+1.6f,g.fill(0xc9ced9,1));
            g.curve(WAVE_X,WAVE_A,5,Float.NaN,g.stroke(0xff7a1a,1,4.2f));g.curve(WAVE_X,WAVE_B,5,Float.NaN,g.stroke(0x2f8bff,1,4.2f));break;
        case SETTINGS:
            g.stroke(w,1,7);g.p.setStrokeCap(Paint.Cap.BUTT);
            for(int i=0;i<4;i++){double a=Math.PI*i/4;float dx=(float)Math.cos(a)*17.4f,dy=(float)Math.sin(a)*17.4f;c.drawLine(-dx,-dy,dx,dy,g.p);}
            c.drawCircle(0,0,13.4f,g.fill(w,1));c.drawCircle(0,0,5.6f,g.fill(hole,1));break;
        default:
            c.save();c.scale(1.17f,1.17f);function(id);c.restore();
        }
    }
    private static final float[] WAVE_X={-17,-8,0,8,17},WAVE_A={9,-1.5f,4,-3,-13},WAVE_B={-2,1,11,6,5};

    /** Chequered flag; the cloth leans by seven degrees. */
    private void flag(){
        g.c.save();g.c.translate(.5f,1);
        cloth(-10,-13,28,18.6f,0x0c0c0e);
        for(int row=0;row<3;row++)for(int col=row%2;col<4;col+=2)cloth(-10+7*col,-13+6.2f*row,7,6.2f,GlassInk.WHITE);
        g.poly(true,g.stroke(GlassInk.WHITE,1,1),-10,lean(-10,-13),18,lean(18,-13),18,lean(18,5.6f),-10,lean(-10,5.6f));
        g.round(-14.2f,-14,3.7f,33,1.85f,g.fill(GlassInk.WHITE,1));
        g.c.restore();
    }
    private static float lean(float x,float y){return y-.1228f*x;}
    private void cloth(float x,float y,float w,float h,int rgb){g.poly(true,g.fill(rgb,1),x,lean(x,y),x+w,lean(x+w,y),x+w,lean(x+w,y+h),x,lean(x,y+h));}

    void note(int rgb){
        Canvas c=g.c;g.fill(rgb,1);
        for(int i=0;i<2;i++){c.save();c.translate(i==0?-9:9.5f,i==0?11.5f:8);c.rotate(-20);g.r.set(-6.4f,-5,6.4f,5);c.drawRoundRect(g.r,6.4f,5,g.p);c.restore();}
        g.poly(true,g.p,-6,11.5f,-6,-12.2f,-5.2f,-13.2f,14.2f,-17.1f,15.4f,-16.1f,15.4f,8,12.3f,8,12.3f,-8.3f,-2.9f,-5.2f,-2.9f,11.5f);
    }
    private void function(int id){
        Canvas c=g.c;final int w=GlassInk.WHITE;
        switch(id){
        case PHONE:g.round(-7.5f,-12.5f,15,25,3.5f,g.stroke(w,1,2.5f));c.drawLine(-1.8f,8.5f,1.8f,8.5f,g.stroke(w,1,1.8f));break;
        case CAR:g.round(-13,-9.5f,26,17,3.5f,g.stroke(w,1,2.4f));g.poly(false,g.stroke(w,1,2.2f),2.5f,-5,-3,-1,2.5f,3);c.drawLine(-3,-1,6,-1,g.p);c.drawLine(-5,11.5f,5,11.5f,g.stroke(w,1,2.4f));break;
        case APPS:g.fill(w,1);for(int a=-9;a<=9;a+=9)for(int b=-9;b<=9;b+=9)c.drawCircle(a,b,2.9f,g.p);break;
        case BLUETOOTH:g.poly(false,g.stroke(w,1,2.5f),-6.5f,-6,6.5f,6,0,12.5f,0,-12.5f,6.5f,-6,-6.5f,6);break;
        case WIFI:g.arc(0,9,17,225,90,g.stroke(w,1,2.7f));g.arc(0,9.8f,10.5f,224.5f,91,g.p);c.drawCircle(0,8,2.4f,g.fill(w,1));break;
        case USB:
            g.stroke(w,1,2.3f);c.drawLine(0,11,0,-11,g.p);g.poly(false,g.p,-3.5f,-7.5f,0,-12,3.5f,-7.5f);g.poly(false,g.p,0,7,-6.5f,2,-6.5f,-2);g.poly(false,g.p,0,3,6.5f,-1,6.5f,-4);
            g.fill(w,1);c.drawCircle(0,11,2.7f,g.p);c.drawCircle(-6.5f,-3,2.2f,g.p);c.drawRect(4.5f,-7,8.5f,-3,g.p);break;
        case DIAGNOSTICS:g.poly(false,g.stroke(w,1,2.7f),-13,1,-7,1,-3,-9,3,9,6.5f,1,13,1);break;
        case SCREEN:g.round(-11.5f,-10,23,16.5f,3.2f,g.stroke(w,1,3));c.drawLine(-6,12,6,12,g.p);break;
        case PAGES:g.round(-11.5f,-7.5f,14,18,3.2f,g.fill(w,1));g.stroke(w,1,3);c.drawLine(-3,-11.5f,7,-11.5f,g.p);g.arc(7,-7.5f,4,270,90,g.p);c.drawLine(11,-7.5f,11,5,g.p);break;
        case VEHICLE:
            g.poly(true,g.fill(w,1),-12.5f,7.5f,-12.5f,0,-8.8f,-8.2f,8.8f,-8.2f,12.5f,0,12.5f,7.5f);g.poly(true,g.fill(BOTTOM[VEHICLE],1),-8,-1.2f,-6.2f,-5.2f,6.2f,-5.2f,8,-1.2f);
            g.round(-11.4f,6,5,5.2f,1.3f,g.fill(w,1));g.round(6.4f,6,5,5.2f,1.3f,g.p);break;
        case LANGUAGE:g.stroke(w,1,2.5f);c.drawCircle(0,0,11.4f,g.p);c.drawLine(-11.4f,0,11.4f,0,g.p);g.r.set(-5.2f,-11.4f,5.2f,11.4f);c.drawRoundRect(g.r,5.2f,11.4f,g.p);break;
        default:g.arc(0,0,11,5,306,g.stroke(w,1,2.7f));g.poly(false,g.p,9.5f,-13,9.5f,-7,3.5f,-7);
        }
    }

    static final int COOLANT=0,OUTSIDE=1,BATTERY=2,CLUTCH=3;
    private static final int[] SYMBOL_TOP={0xffffb340,0xffffd34d,0xff5be077,0xff7d8cff},SYMBOL_BOTTOM={0xffff7a00,0xffff9d0a,0xff22b14a,0xff4b45e0};
    /** 56 px tile at the head of a card. */
    void symbol(int id,float x,float y){
        Canvas c=g.c;final int w=GlassInk.WHITE;
        c.save();c.translate(x+28,y+28);
        if(symbols[id]==null)symbols[id]=GlassInk.vertical(-28,28,SYMBOL_TOP[id],SYMBOL_BOTTOM[id]);
        g.round(-28,-28,56,56,13.2f,g.shade(symbols[id],1));
        switch(id){
        case COOLANT:
            g.round(-3.7f,-17.2f,7.4f,22,3.7f,g.fill(w,1));c.drawCircle(0,10,8.6f,g.p);
            c.drawLine(0,-8,0,9,g.stroke(0xff7a00,1,2.6f));c.drawCircle(0,10,4.3f,g.fill(0xff7a00,1));break;
        case OUTSIDE:
            c.drawCircle(0,0,6.5f,g.fill(w,1));g.stroke(w,1,3);
            for(int i=0;i<8;i++){double a=Math.PI*i/4;float dx=(float)Math.cos(a),dy=(float)Math.sin(a);c.drawLine(dx*10.5f,dy*10.5f,dx*14.5f,dy*14.5f,g.p);}break;
        case BATTERY:
            g.round(-14,-9,25,19,4,g.stroke(w,1,3));g.round(13,-3.5f,3.5f,8,1.5f,g.fill(w,1));
            g.poly(true,g.p,1,-6,-6,1.8f,-1.5f,1.8f,-3,7.5f,4,-.5f,-.5f,-.5f);break;
        default:
            c.drawCircle(0,0,13,g.stroke(w,1,5));c.drawCircle(0,0,4.5f,g.fill(w,1));
        }
        c.restore();
    }
    /** Previous, play or pause, next around a centre. */
    void transport(float x,float y,float k,float gap,int rgb,boolean playing,int pressed){
        for(int side=-1;side<=1;side+=2){
            float o=pressed==side?.5f:1;
            triangle(x+side*(gap+14*k),y,k,side,rgb,o);triangle(x+side*(gap-k),y,k,side,rgb,o);
        }
        float o=pressed==0?.5f:1;
        if(playing){g.round(x-9*k,y-13*k,6.5f*k,26*k,1.8f,g.fill(rgb,o));g.round(x+2.5f*k,y-13*k,6.5f*k,26*k,1.8f,g.p);}
        else g.poly(true,g.fill(rgb,o),x-9*k,y-13*k,x+13*k,y,x-9*k,y+13*k);
    }
    private void triangle(float x,float y,float k,int side,int rgb,float opacity){g.poly(true,g.fill(rgb,opacity),x,y,x-side*15*k,y-10*k,x-side*15*k,y+10*k);}
}
