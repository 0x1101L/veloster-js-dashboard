package com.veloster.dashboard.view.overview;

import com.veloster.dashboard.engine.canvas.core.WidgetTransitionState;
import com.veloster.dashboard.engine.canvas.core.WidgetInteractionController;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.CornerShape;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.dashboard.theme.ThemeResources;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.theme.ThemeSpec.OverviewCardKind;
import com.veloster.dashboard.theme.ThemeSpec.OverviewCardStyle;
import com.veloster.dashboard.theme.ThemeSurface;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;

import com.veloster.dashboard.engine.canvas.screen.WidgetCanvasAdapter;

import com.veloster.i18n.UiText;

/** Shared Canvas geometry for the overview page's standard and compound cards. */
final class OverviewCardRenderer {
    private static boolean sharedGaugeEnabled(){return "true".equals(System.getProperty("dashboard.widget.overview.gauge"));}
    private static final WidgetCanvasAdapter SHARED_GAUGE=createSharedGauge();
    private static WidgetCanvasAdapter createSharedGauge(){
        return new WidgetCanvasAdapter(new FlatMaterial());
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final WidgetThemeBridge widgetBridge=new WidgetThemeBridge();
    private WidgetInteractionController interactionController; private long interactionNowMs;
    private WidgetTransitionState transitions; private int gaugeSlot;
    public void setInteractionContext(WidgetInteractionController controller,long nowMs){interactionController=controller;interactionNowMs=nowMs;widgetBridge.setInteractionContext(controller,nowMs);}
    public void setTransitions(WidgetTransitionState value,long nowMs){transitions=value;interactionNowMs=nowMs;}
    private final ThemeSurface surface;
    private final OverviewCardStyle[] styles=new OverviewCardStyle[OverviewCardKind.values().length];
    private ThemeSpec theme;
    private ThemeResources resources;

    OverviewCardRenderer(ThemeSurface surface){this.surface=surface;setTheme(ThemeSpec.original(),null);}
    void setTheme(ThemeSpec theme,ThemeResources resources){
        this.theme=theme;this.resources=resources;
        for(OverviewCardKind kind:OverviewCardKind.values())styles[kind.ordinal()]=theme.overviewCardStyle(kind);
    }

    void standard(Canvas c,OverviewLayout layout,int slot,String title,String value,String unit,int color,int accent,
            int mode,boolean position,float fraction,float zero){
        standard(c,layout,slot,title,value,unit,color,accent,mode,position,fraction,zero,null,0,1);
    }
    void standard(Canvas c,OverviewLayout layout,int slot,String title,String value,String unit,int color,int accent,
            int mode,boolean position,float fraction,float zero,Telemetry.Sample sample,float min,float max){
        OverviewCardStyle s=styles[OverviewCardKind.STANDARD.ordinal()];
        gaugeSlot=slot;
        Area a=frame(c,layout,slot,s,accent);
        if(a.w<=0||a.h<=0)return;
        boolean bar=mode==1,dialMode=mode==0;
        float diameter=dialMode?Math.min(s.dialSize,a.w*.42f):0;
        float gaugeGap=dialMode?Math.min(s.valueGaugeGap,(a.w-diameter)*.5f):0;
        int signal=layout.signalAt(slot);
        String instance=layout.textInstanceIdAt(slot);
        String card=instance==null?"overview.signal."+signal:"overview.instance."+instance;
        String instanceScope=instance==null?null:"overview.instance."+instance;
        String elementBase="overview.signal."+signal;
        Line suffix=unit.isEmpty()?null:line(card+".unit",unit,s.unitSize,a.w,theme.textSecondary,"overview.card.standard",instanceScope,elementBase);
        boolean unitAtTop=suffix!=null&&"topRight".equals(s.unitPosition);
        boolean unitBesideValue=suffix!=null&&"valueRight".equals(s.unitPosition);
        float valueUnitGap=unitBesideValue?s.valueUnitGap:0;
        float titleWidth=unitAtTop?Math.max(0,a.w-suffix.width-s.titleUnitGap):a.w;
        Line heading=line(card+".title",title,s.titleSize,titleWidth,theme.textSecondary,"overview.card.standard",instanceScope,elementBase);
        float numberWidth=Math.max(0,a.w-diameter-gaugeGap-(unitBesideValue?suffix.width+valueUnitGap:0));
        Line number=line(card+".value",value,s.valueSize,numberWidth,glassValues()?theme.textPrimary:color,
            "overview.card.standard",instanceScope,elementBase,ThemeSurface.signalReadoutFormat(signal));
        float headingHeight=Math.max(heading.height(),unitAtTop?suffix.height():0);
        float bodyHeight=Math.max(number.height(),diameter)+(bar?s.valueGaugeGap+s.barHeight:0);
        float bottomUnitHeight=suffix!=null&&!unitAtTop&&!unitBesideValue?suffix.height():0;
        float bottomGap=bottomUnitHeight==0?0:s.valueUnitGap;
        float scale=fit(a.h,headingHeight+s.titleValueGap+bodyHeight+bottomGap+bottomUnitHeight);
        heading.draw(c,a.x,a.y,headingHeight*scale,scale,false,titleWidth);
        if(unitAtTop)suffix.draw(c,a.x,a.y,headingHeight*scale,scale,true,a.w);
        float valueTop=a.y+(headingHeight+s.titleValueGap)*scale;
        float sharedGaugeAreaHeight=Math.max(0,a.h-(headingHeight+s.titleValueGap+bottomGap+bottomUnitHeight)*scale);
        if(!WidgetEngineFlags.isOverviewFullEnabled()&&sharedGaugeEnabled()&&(signal==0||signal==1||signal==2||signal==7)&&sample!=null&&mode==0){
            String status=sample.valid&&!Float.isNaN(sample.value)&&!Float.isInfinite(sample.value)?"normal":sample.seen?"stale":"missing";
            int gaugeColor=glassValues()?theme.textPrimary:color;
            int variant=GaugeStyle.ARC;
            float gaugeTop=valueTop+Math.max(0,(sharedGaugeAreaHeight-bodyHeight*scale)/2);
            float gaugeHeight=Math.max(0,Math.max(number.height(),diameter)*scale);
            float gaugeX=mode==0?a.x+diameter*scale+gaugeGap:a.x;
            float gaugeY=mode==0?gaugeTop+(gaugeHeight-diameter*scale)/2:gaugeTop;
            float gaugeW=mode==0?a.w-diameter*scale-gaugeGap:a.w;
            float gaugeH=mode==0?diameter*scale:gaugeHeight;
            GaugeStyle gaugeStyle=widgetBridge.gaugeStyle(theme,theme.stroke,gaugeColor,theme.textPrimary,theme.textSecondary,Math.max(1,s.dialSize*.14f),variant);
            float gaugeValue=Telemetry.displayValue(signal,sample.value);
            SHARED_GAUGE.drawGauge(c,new GaugeWidget(gaugeX,gaugeY,gaugeW,gaugeH,gaugeValue,min,max,unit,status),gaugeStyle,paint);

            if(mode==0)drawDial(c,a.x,gaugeTop,diameter*scale,position,fraction);
            if(mode==1&&zero>0&&zero<1)stroke(c,a.x,gaugeTop+gaugeHeight*zero,a.x+a.w,gaugeTop+gaugeHeight*zero,theme.textSecondary,1);
            if(bottomUnitHeight>0)suffix.draw(c,a.x,a.y+a.h-bottomUnitHeight*scale,bottomUnitHeight*scale,scale,"bottomRight".equals(s.unitPosition),a.w);
            return;
        }
        float valueAreaHeight=Math.max(0,a.h-(headingHeight+s.titleValueGap+bottomGap+bottomUnitHeight)*scale);
        float valueHeight=Math.max(number.height(),diameter)*scale;
        float y=valueTop+Math.max(0,(valueAreaHeight-bodyHeight*scale)/2);
        if(dialMode){
            if(WidgetEngineFlags.isOverviewFullEnabled())widgetGauge(c,a.x,y+(valueHeight-diameter*scale)/2,diameter*scale,diameter*scale,position,fraction,0,GaugeStyle.ARC,sample,min,max,value,unit);
            else drawDial(c,a.x,y+(valueHeight-diameter*scale)/2,diameter*scale,position,fraction);
        }
        float numberTop=y+(valueHeight-number.height()*scale)/2;
        float unitTop=0;
        if(unitBesideValue){
            float rowAscent=Math.max(number.ascent,suffix.ascent);
            float rowDescent=Math.max(number.descent,suffix.descent);
            float baseline=y+(valueHeight-(rowAscent+rowDescent)*scale)/2+rowAscent*scale;
            numberTop=baseline-number.ascent*scale;
            unitTop=baseline-suffix.ascent*scale;
        }
        number.draw(c,a.x+diameter*scale+gaugeGap,numberTop,number.height()*scale,scale,false,a.w-diameter*scale-gaugeGap);
        if(unitBesideValue){
            suffix.draw(c,a.x+diameter*scale+gaugeGap+number.width*scale+valueUnitGap*scale,
                unitTop,suffix.height()*scale,scale,false,a.w);
        }
        y+=valueHeight;
        if(bar){
            y+=s.valueGaugeGap*scale;
            float h=s.barHeight*scale;
            if(WidgetEngineFlags.isOverviewFullEnabled())widgetGauge(c,a.x,y-h*3,a.w,h*4,position,fraction,zero,GaugeStyle.LINEAR,sample,min,max,value,unit);
            else{
                box(c,a.x,y,a.x+a.w,y+h,theme.stroke);
                if(position)box(c,a.x,y,a.x+a.w*fraction,y+h,theme.accent);
                if(zero>0&&zero<1)stroke(c,a.x+a.w*zero,y,a.x+a.w*zero,y+h,theme.textSecondary,1);
            }
            y+=h;
        }
        if(bottomUnitHeight>0){
            float unitY=a.y+a.h-bottomUnitHeight*scale;
            suffix.draw(c,a.x,unitY,bottomUnitHeight*scale,scale,"bottomRight".equals(s.unitPosition),a.w);
        }
    }

    void tirePressure(Canvas c,OverviewLayout layout,int slot,String[] values,boolean bold){
        drawGroup(c,layout,slot,OverviewCardKind.TIRE_PRESSURE,UiText.t("타이어 공기압")," (psi)",
            new String[]{"front_left","front_right","rear_left","rear_right"},new String[]{"","","",""},values,null,null,"",2,bold,null);
    }
    void stability(Canvas c,OverviewLayout layout,int slot,int first,Telemetry.Sample[] samples){
        boolean enabled=first==Telemetry.PD_TCS_ENABLED;
        String[] labels=new String[3],values=new String[3];
        int[] colors=new int[3];
        for(int n=0;n<3;n++){
            Telemetry.Sample sample=samples[first+n];
            boolean known=sample.valid&&(!enabled||sample.value==0||sample.value==1);
            labels[n]=enabled?(n==0?"TCS":n==1?"ESC":"ABS"):UiText.t(Telemetry.LABELS[first+n]);
            values[n]=!known?"—":enabled?(sample.value==1?"ON":"OFF"):UiText.t(sample.value==1?"작동":"비작동");
            boolean warning=enabled?(n<2?sample.value==0:sample.value==1):sample.value==1;
            colors[n]=known&&warning?theme.critical:theme.accent;
        }
        drawGroup(c,layout,slot,OverviewCardKind.STABILITY,UiText.t(enabled?"TCS · ESC · ABS 상태":"TCS · ESC · ABS"),"",
            new String[]{"tcs","esc","abs"},labels,values,null,colors,"",1,!enabled,null);
    }
    void fuelEconomy(Canvas c,OverviewLayout layout,int slot,String cluster,boolean clusterKnown,String range,boolean rangeKnown){
        drawGroup(c,layout,slot,OverviewCardKind.FUEL_ECONOMY,UiText.t("연비"),"",
            new String[]{"cluster","range"},
            new String[]{UiText.t("계기판"),UiText.t("주행가능")},
            new String[]{cluster,range},new String[]{clusterKnown?" km/L":"",rangeKnown?" km":""},null,"",1,false,null);
    }
    void dctTemperature(Canvas c,OverviewLayout layout,int slot,Telemetry.DctTemperatures dct,String odd,String even){
        String[] labels=dct.single?new String[]{""}:new String[]{"L","R"};
        String[] values=dct.single?new String[]{odd}:new String[]{odd,even};
        int[] colors=dct.single?new int[]{Float.isNaN(dct.oddC)?theme.textSecondary:theme.accent}:
            new int[]{Float.isNaN(dct.oddC)?theme.textSecondary:theme.accent,Float.isNaN(dct.evenC)?theme.textSecondary:theme.accent};
        drawGroup(c,layout,slot,OverviewCardKind.DCT_TEMPERATURE,UiText.t("DCT 온도"),"",
            dct.single?new String[]{"single"}:new String[]{"left","right"},labels,values,null,colors,"",1,false,dct);
    }
    private void drawGroup(Canvas c,OverviewLayout layout,int slot,OverviewCardKind kind,String title,String titleUnit,String[] itemIds,String[] labels,
            String[] values,String[] units,int[] colors,String unit,int columns,boolean bold,Telemetry.DctTemperatures dct){
        OverviewCardStyle s=styles[kind.ordinal()];
        gaugeSlot=slot;
        Area a=frame(c,layout,slot,s,theme.accent);
        if(a.w<=0||a.h<=0)return;
        float gaugeWidth=dct==null?0:Math.min(s.gaugeWidth,a.w*.32f);
        float gaugeGap=dct==null?0:Math.min(s.valueGaugeGap,(a.w-gaugeWidth)*.35f);
        float columnGap=Math.min(s.columnGap,a.w*.25f);
        float colWidth=(a.w-gaugeWidth-gaugeGap-(columns-1)*columnGap)/columns;
        boolean tire=kind==OverviewCardKind.TIRE_PRESSURE;
        boolean sharedHeaders=kind==OverviewCardKind.STABILITY||kind==OverviewCardKind.FUEL_ECONOMY;
        int headerSize=Math.max(styles[OverviewCardKind.STABILITY.ordinal()].labelSize,
            styles[OverviewCardKind.FUEL_ECONOMY.ordinal()].labelSize);
        int titleSize=sharedHeaders?styles[OverviewCardKind.STANDARD.ordinal()].titleSize:s.titleSize;
        float labelGap=tire?0:Math.min(s.labelValueGap,colWidth*.15f);
        float labelWidth=tire?0:(colWidth-labelGap)*(columns==1?.43f:.35f);
        float valueWidth=colWidth-labelWidth-labelGap;
        int rows=(values.length+columns-1)/columns;
        float[] heights=new float[rows];
        Line[] names=new Line[values.length],readings=new Line[values.length],readingUnits=new Line[values.length];
        String cardId=kind.name().toLowerCase(java.util.Locale.US);
        String instance=layout.textInstanceIdAt(slot);
        String kindScope="overview.card."+cardId;
        String instanceScope=instance==null?null:"overview.instance."+instance;
        String card=instance==null?kindScope:instanceScope;
        Line suffix=unit.isEmpty()?null:line(card+".unit",unit,s.unitSize,a.w,theme.textSecondary,kindScope,instanceScope,kindScope);
        for(int i=0;i<values.length;i++){
            names[i]=line(card+".label."+itemIds[i],labels[i],sharedHeaders?headerSize:s.labelSize,labelWidth,theme.textSecondary,kindScope,instanceScope,kindScope);
            int valueColor=colors==null?(glassValues()?theme.textPrimary:theme.accent):colors[i];
            if(glassValues()&&!(WidgetEngineFlags.isOverviewFullEnabled()&&colors!=null&&colors[i]==theme.critical))valueColor=theme.textPrimary;
            String unitText=units==null?null:units[i];
            if(kind==OverviewCardKind.FUEL_ECONOMY)unitText=i==0?" km/L":" km";
            Line reservedUnit=unitText==null?null:line(card+".unit."+itemIds[i],unitText,s.unitSize,valueWidth,theme.textSecondary,kindScope,instanceScope,kindScope);
            if(units!=null&&!units[i].isEmpty())readingUnits[i]=reservedUnit;
            float readingWidth=Math.max(0,valueWidth-(reservedUnit==null?0:reservedUnit.width));
            String format=tire?"000":dct!=null?"+000":kind==OverviewCardKind.FUEL_ECONOMY?i==0?"000.0":"0000":null;
            readings[i]=line(card+".value."+itemIds[i],values[i],s.valueSize,readingWidth,valueColor,kindScope,instanceScope,kindScope,format);
            heights[i/columns]=Math.max(heights[i/columns],Math.max(names[i].height(),Math.max(readings[i].height(),reservedUnit==null?0:reservedUnit.height())));
        }
        Line headingUnit=titleUnit.isEmpty()?null:line(card+".title_unit",titleUnit,titleSize,a.w,theme.textSecondary,kindScope,instanceScope,kindScope);
        Line heading=line(card+".title",title,titleSize,Math.max(0,a.w-(headingUnit==null?0:headingUnit.width)),theme.textSecondary,kindScope,instanceScope,kindScope);
        float bodyHeight=(rows-1)*s.rowGap;
        for(float height:heights)bodyHeight+=height;
        float scale=fit(a.h,heading.height()+s.titleValueGap+bodyHeight+(suffix==null?0:s.valueUnitGap+suffix.height()));
        float readingScale=scale;
        float tireRowHeight=0;
        if(tire){
            float valueTop=a.y+heading.height()+s.titleValueGap;
            float availableHeight=Math.max(0,a.y+a.h-valueTop);
            tireRowHeight=availableHeight/rows;
            float maxTextHeight=0;
            for(int i=0;i<readings.length;i++){
                maxTextHeight=Math.max(maxTextHeight,readings[i].height());
            }
            readingScale=maxTextHeight==0?1:Math.min(1,tireRowHeight/maxTextHeight);
        }
        heading.draw(c,a.x,a.y,heading.height()*scale,scale,false,a.w);
        if(headingUnit!=null)headingUnit.draw(c,a.x+heading.width*scale,a.y,heading.height()*scale,scale,false,a.w);
        float y=a.y+(heading.height()+s.titleValueGap)*scale;
        if(dct!=null){
            bodyHeight=Math.max(0,a.y+a.h-y);
            if(rows>0)for(int row=0;row<rows;row++)heights[row]=bodyHeight/rows;
            drawDctGauge(c,a.x+a.w-gaugeWidth,y,gaugeWidth,bodyHeight,dct);
        }
        for(int row=0;row<rows;row++){
            float height=tire?tireRowHeight:heights[row]*scale;
            for(int col=0;col<columns;col++){
                int i=row*columns+col;
                if(i>=values.length)break;
                float x=a.x+col*(colWidth+columnGap);
                names[i].draw(c,x,y,height,scale,false,labelWidth);
                if(tire){
                    float textHeight=readings[i].height()*readingScale;
                    float drawY=row==0?y+(height-textHeight)/2:y+height-textHeight;
                    readings[i].draw(c,x+(valueWidth-readings[i].width*readingScale)/2,drawY,
                        textHeight,readingScale,false,valueWidth);
                }else if(readingUnits[i]!=null){
                    float factor=dct==null?scale:1,unitWidth=readingUnits[i].width*factor;
                    readings[i].draw(c,x+labelWidth+labelGap,y,height,factor,true,Math.max(0,valueWidth-unitWidth));
                    readingUnits[i].draw(c,x+labelWidth+labelGap+valueWidth-unitWidth,y,height,factor,false,unitWidth);
                }else readings[i].draw(c,x+labelWidth+labelGap,y,height,dct==null?scale:1,true,valueWidth);
            }
            y+=height+(row+1<rows&&!tire&&dct==null?s.rowGap*scale:0);
        }
        if(suffix!=null)suffix.draw(c,a.x,y+s.valueUnitGap*scale,suffix.height()*scale,scale,false,a.w);
    }
    /** Readings stay in the primary ink; Material Auto joins Liquid Glass in the new engine, as on Android Auto. */
    private boolean glassValues(){return theme!=null&&(theme.id.startsWith("f1_2")||WidgetEngineFlags.isOverviewFullEnabled()&&WidgetThemeBridge.androidAuto(theme));}
    private void drawDctGauge(Canvas c,float x,float y,float w,float h,Telemetry.DctTemperatures dct){
        float oddC=dct.oddC,evenC=dct.evenC;
        if(WidgetEngineFlags.isOverviewFullEnabled()&&transitions!=null){
            oddC=transitions.dampGauge(Math.min(31,Math.max(0,gaugeSlot)),oddC,!Float.isNaN(oddC),interactionNowMs);
            if(!dct.single)evenC=transitions.dampGauge(16,evenC,!Float.isNaN(evenC),interactionNowMs);
        }
        float half=w/2,top=y,bottom=y+h;
        box(c,x,top,x+w,bottom,theme.stroke);
        float inset=Math.min(1,Math.min(w,h)*.1f);
        box(c,x+inset,top+inset,x+w-inset,bottom-inset,theme.panel);
        if(dct.single)dctFill(c,oddC,x+inset,x+w-inset,top+inset,bottom-inset);
        else{
            dctFill(c,oddC,x+inset,x+half-inset,top+inset,bottom-inset);
            dctFill(c,evenC,x+half+inset,x+w-inset,top+inset,bottom-inset);
        }
    }
    private void dctFill(Canvas c,float temp,float l,float r,float t,float b){
        if(Float.isNaN(temp)||r<=l||b<=t)return;
        float lo=Telemetry.DctTemperatures.MIN_C,hi=Telemetry.DctTemperatures.MAX_C;
        float fraction=Math.max(0,Math.min(1,(temp-lo)/(hi-lo)));
        float fill=Math.min(b-t,Math.max(1,fraction*(b-t)));
        box(c,l,b-fill,r,b,theme.accent);
    }
    private void drawDial(Canvas c,float x,float y,float size,boolean position,float fraction){
        if(size<1)return;
        float width=Math.min(3,size*.14f),radius=(size-width)/2,cx=x+size/2,cy=y+size/2;
        RectF arc=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setColor(theme.stroke);
        c.drawArc(arc,150,240,false,paint);
        if(position){paint.setColor(theme.accent);c.drawArc(arc,150,240*fraction,false,paint);}
        paint.setStyle(Paint.Style.FILL);
        if(position){
            double angle=Math.toRadians(150+240*fraction);
            stroke(c,cx,cy,cx+(float)Math.cos(angle)*radius*.74f,cy+(float)Math.sin(angle)*radius*.74f,theme.textPrimary,Math.min(1.5f,width));
            paint.setColor(theme.accent);c.drawCircle(cx,cy,Math.min(2,radius*.25f),paint);
        }
    }

    private void widgetGauge(Canvas c,float x,float y,float w,float h,boolean valid,float fraction,float zero,int variant,Telemetry.Sample sample,float min,float max,String formatted,String unit){
        GaugeStyle style=widgetBridge.gaugeStyle(theme,theme.stroke,theme.accent,0,0,Math.max(1,variant==GaugeStyle.ARC?w*.14f:h*.12f),variant).withZeroFraction(sample==null?zero:WidgetThemeBridge.centerFraction(min,max)).withDialDecorations(false,variant==GaugeStyle.ARC).withShowText(false);
        String status=valid?"normal":sample!=null&&sample.seen?"stale":"missing";
        float smoothed=transitions==null?fraction:transitions.dampGauge(Math.min(31,Math.max(0,gaugeSlot)),fraction,valid,interactionNowMs);
        float gaugeValue=sample==null?smoothed:min+smoothed*(max-min);
        float lo=sample==null?0:min,hi=sample==null?1:max;
        GaugeWidget gauge=new GaugeWidget(x,y,Math.max(0,w),Math.max(0,h),gaugeValue,lo,hi,unit,status).withFormattedValue(formatted);
        widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawGauge(c,gauge,style,widgetBridge.paint());
    }
    private Area frame(Canvas c,OverviewLayout layout,int slot,OverviewCardStyle s,int accent){
        float x=layout.leftAt(slot),y=layout.topAt(slot),w=layout.widthAt(slot),h=layout.heightAt(slot);
        if(w>0&&h>0){
            if(WidgetEngineFlags.isOverviewFullEnabled()){
                ThemeSpec.SurfaceRole role=ThemeSpec.SurfaceRole.DATA_CARD;
                widgetBridge.updateBackdrop(resources,theme,role,0,0,1);
                WidgetStyle cardStyle=widgetBridge.boxStyle(theme,role,0,0,-1,1);
                int interactionId=layout.signalAt(slot);
                widgetBridge.drawBoxInteractive(c,theme,role,new BoxWidget(x,y,w,h),cardStyle,interactionId>=0?"overview.card."+interactionId:null);
                int mask=cardStyle.effectiveCornerMask();
                boolean chamfered=cardStyle.cornerShape==CornerShape.CHAMFER_4||cardStyle.cornerShape==CornerShape.CHAMFER_DIAG||cardStyle.cornerMask>=0;
                float cut=chamfered?Math.min(cardStyle.cornerRadius,Math.min(w,h)*.5f):0f;
                float leftCut=(mask&CornerShape.TOP_LEFT)!=0?cut:0f;
                float rightCut=(mask&CornerShape.TOP_RIGHT)!=0?cut:0f;
                if(theme.overviewCardTopLine()) widgetBridge.engineForMaterialName("flat").drawBox(c,new BoxWidget(x+leftCut,y,Math.min(53f,Math.max(0f,w-leftCut-rightCut)),Math.min(2f,h)),
                    com.veloster.dashboard.engine.canvas.style.WidgetStyle.of(accent,0,accent,0,0),widgetBridge.paint());
            }else surface.overviewCard(c,theme,paint,x,y,w,h,accent);
        }
        return new Area(x+s.padding.left,y+s.padding.top,
            Math.max(0,w-s.padding.left-s.padding.right),Math.max(0,h-s.padding.top-s.padding.bottom));
    }
    private static float fit(float available,float desired){return desired>available?available/desired:1;}
    private void box(Canvas c,float l,float t,float r,float b,int color){
        if(r<=l||b<=t)return;
        paint.setColor(color);c.drawRect(l,t,r,b,paint);
    }
    private void stroke(Canvas c,float x,float y,float x2,float y2,int color,float width){
        paint.setColor(color);paint.setStrokeWidth(width);c.drawLine(x,y,x2,y2,paint);
    }
    private Line line(String element,String text,float base,float width,int color,String kindScope,String instanceScope,String parentElementBase){
        return line(element,text,base,width,color,kindScope,instanceScope,parentElementBase,null);
    }
    private Line line(String element,String text,float base,float width,int color,String kindScope,String instanceScope,String parentElementBase,String format){
        String parent=instanceScope==null?null:"@element:"+parentElementBase+element.substring(instanceScope.length());
        boolean selectedBold=theme.textElementBold(element,"overview",kindScope,parent,instanceScope);
        Typeface face=resources==null?(selectedBold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT):resources.fontForElement(element,"overview",kindScope,parent,instanceScope);
        float size=theme.textElementSize(element,base,"overview",kindScope,parent,instanceScope);
        paint.setTypeface(face);paint.setTextSize(size);
        size*=fit(width,ThemeSurface.readoutWidth(paint,text,format));paint.setTextSize(size);
        Paint.FontMetrics metrics=paint.getFontMetrics();
        return new Line(text,element,face,size,-metrics.ascent,metrics.descent,paint.measureText(text),color);
    }
    private final class Line {
        final String text;
        final String element;
        final Typeface face;
        final float size,ascent,descent,width;
        final int color;
        Line(String text,String element,Typeface face,float size,float ascent,float descent,float width,int color){
            this.text=text;this.element=element;this.face=face;this.size=size;this.ascent=ascent;this.descent=descent;this.width=width;this.color=color;
        }
        float height(){return ascent+descent;}
        void draw(Canvas c,float x,float y,float height,float scale,boolean right,float slotWidth){
            if(text.isEmpty())return;
            paint.setTypeface(face);paint.setTextSize(size*scale);paint.setColor(color);
            com.veloster.dashboard.theme.ThemeTextMetrics.record(element,paint.getTextSize());
            float textX=x+(right?slotWidth-width*scale:0),baseline=y+(height-height()*scale)/2+ascent*scale;
            if(WidgetEngineFlags.isOverviewFullEnabled()){
                TextWidget widget=new TextWidget(textX,baseline,element,text,size*scale).withLayout(Paint.Align.LEFT,false,0,face);
                widgetBridge.engineFor(theme,ThemeSpec.SurfaceRole.DATA_CARD).drawText(c,widget,widgetBridge.textStyle(theme,color),widgetBridge.paint());
            }else c.drawText(text,textX,baseline,paint);
        }
    }
    private static final class Area {
        final float x,y,w,h;
        Area(float x,float y,float w,float h){this.x=x;this.y=y;this.w=w;this.h=h;}
    }
}
