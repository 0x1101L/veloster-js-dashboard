package com.veloster.dashboard.engine.canvas.screen;

import android.graphics.Path;

/** Turns the path text of an icon (the M L H V C Q A Z commands of SVG) into a Path, once, when a layout is loaded. */
final class VectorPath {
    private final String text;
    private final Path path=new Path();
    private int at;
    private float x,y,startX,startY;

    private VectorPath(String text){this.text=text;}

    static Path parse(String text){
        VectorPath parser=new VectorPath(text);
        parser.read();
        return parser.path;
    }

    private void read(){
        char command=0;
        while(more()){
            char c=text.charAt(at);
            if(Character.isLetter(c)){command=c;at++;}
            else if(command==0||command=='Z'||command=='z')throw error();
            boolean relative=Character.isLowerCase(command);
            float ox=relative?x:0,oy=relative?y:0;
            switch(Character.toUpperCase(command)){
            case 'M':
                x=startX=ox+number();y=startY=oy+number();path.moveTo(x,y);
                command=relative?'l':'L';break;
            case 'L':line(ox+number(),oy+number());break;
            case 'H':line(ox+number(),y);break;
            case 'V':line(x,oy+number());break;
            case 'C':curve(ox+number(),oy+number(),ox+number(),oy+number(),ox+number(),oy+number());break;
            case 'Q':{
                float qx=ox+number(),qy=oy+number(),ex=ox+number(),ey=oy+number();
                curve(x+(qx-x)*2/3,y+(qy-y)*2/3,ex+(qx-ex)*2/3,ey+(qy-ey)*2/3,ex,ey);break;
            }
            case 'A':{
                float rx=number(),ry=number(),turn=number();boolean large=digit(),sweep=digit();
                arc(rx,ry,turn,large,sweep,ox+number(),oy+number());break;
            }
            case 'Z':path.close();x=startX;y=startY;break;
            default:throw error();
            }
        }
    }
    private void line(float ex,float ey){path.lineTo(ex,ey);x=ex;y=ey;}
    private void curve(float ax,float ay,float bx,float by,float ex,float ey){path.cubicTo(ax,ay,bx,by,ex,ey);x=ex;y=ey;}

    /** Endpoint form to centre form, then one curve for each quarter turn or less. */
    private void arc(double rx,double ry,double turn,boolean large,boolean sweep,float ex,float ey){
        if(rx==0||ry==0){line(ex,ey);return;}
        if(ex==x&&ey==y)return;
        rx=Math.abs(rx);ry=Math.abs(ry);
        double t=Math.toRadians(turn),cos=Math.cos(t),sin=Math.sin(t),dx=(x-ex)/2.0,dy=(y-ey)/2.0;
        double px=cos*dx+sin*dy,py=-sin*dx+cos*dy,grow=px*px/(rx*rx)+py*py/(ry*ry);
        if(grow>1){rx*=Math.sqrt(grow);ry*=Math.sqrt(grow);}
        double below=rx*rx*py*py+ry*ry*px*px,k=Math.sqrt(Math.max(0,(rx*rx*ry*ry-below)/below))*(large==sweep?-1:1);
        double cx=k*rx*py/ry,cy=-k*ry*px/rx,mx=cos*cx-sin*cy+(x+ex)/2.0,my=sin*cx+cos*cy+(y+ey)/2.0;
        double from=Math.atan2((py-cy)/ry,(px-cx)/rx),angle=Math.atan2((-py-cy)/ry,(-px-cx)/rx)-from;
        if(sweep&&angle<0)angle+=2*Math.PI;else if(!sweep&&angle>0)angle-=2*Math.PI;
        int parts=(int)Math.ceil(Math.abs(angle)/(Math.PI/2)-1e-6);
        double step=angle/parts,reach=4.0/3*Math.tan(step/4);
        for(int i=0;i<parts;i++){
            double a=from+i*step,b=a+step,ca=Math.cos(a),sa=Math.sin(a),cb=Math.cos(b),sb=Math.sin(b);
            double ax=rx*(ca-reach*sa),ay=ry*(sa+reach*ca),bx=rx*(cb+reach*sb),by=ry*(sb-reach*cb),qx=rx*cb,qy=ry*sb;
            boolean last=i==parts-1;
            curve((float)(cos*ax-sin*ay+mx),(float)(sin*ax+cos*ay+my),(float)(cos*bx-sin*by+mx),(float)(sin*bx+cos*by+my),
                last?ex:(float)(cos*qx-sin*qy+mx),last?ey:(float)(sin*qx+cos*qy+my));
        }
    }

    private boolean more(){
        while(at<text.length()&&(text.charAt(at)<=' '||text.charAt(at)==','))at++;
        return at<text.length();
    }
    /** Arc flags may stand without a separator. */
    private boolean digit(){
        if(!more())throw error();
        char c=text.charAt(at++);
        if(c!='0'&&c!='1')throw error();
        return c=='1';
    }
    private float number(){
        if(!more())throw error();
        int start=at;boolean dot=false;
        while(at<text.length()){
            char c=text.charAt(at);
            if(c=='-'||c=='+'){if(at!=start)break;}
            else if(c=='.'){if(dot)break;dot=true;}
            else if(c<'0'||c>'9')break;
            at++;
        }
        try{return Float.parseFloat(text.substring(start,at));}catch(NumberFormatException e){throw error();}
    }
    private IllegalArgumentException error(){return new IllegalArgumentException("invalid icon path at character "+at+": "+text);}
}
