package com.veloster.dashboard.engine.canvas.material;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import com.veloster.dashboard.engine.canvas.style.CornerShape;
public final class ShapePathBuilder {
 private ShapePathBuilder() {}
 public static float clampRadius(float radius,float width,float height) { return Math.max(0f,Math.min(radius,Math.max(0f,Math.min(width,height)*.5f))); }
 public static float insetRadius(float radius,float inset,CornerShape shape) { return Math.max(0f,radius-inset*((shape==CornerShape.CHAMFER_4||shape==CornerShape.CHAMFER_DIAG)?.41421356f:1f)); }
 public static void buildPath(Path out,RectF rect,float radius,CornerShape shape) {
  buildPath(out,rect,radius,shape,-1);
 }
 public static void buildPath(Path out,RectF rect,float radius,CornerShape shape,int cornerMask) {
  float c=clampRadius(radius,rect.width(),rect.height()),l=rect.left,t=rect.top,r=rect.right,b=rect.bottom; out.reset();
  if(c<=0f) { out.addRect(l,t,r,b,Path.Direction.CW); return; }
  if((shape==CornerShape.SQUIRCLE||shape==CornerShape.ROUND||shape==null)&&cornerMask<0) {
   if(shape==CornerShape.SQUIRCLE) LiquidGlassOptics.buildSquirclePath(out,rect,c);
   else out.addRoundRect(rect,c,c,Path.Direction.CW);
   return;
  }
  int mask=cornerMask>=0?(cornerMask&15):CornerShape.defaultMask(shape);
  float tl=(mask&CornerShape.TOP_LEFT)!=0?c:0f;
  float tr=(mask&CornerShape.TOP_RIGHT)!=0?c:0f;
  float br=(mask&CornerShape.BOTTOM_RIGHT)!=0?c:0f;
  float bl=(mask&CornerShape.BOTTOM_LEFT)!=0?c:0f;
  if(tl==0f&&tr==0f&&br==0f&&bl==0f) { out.addRect(l,t,r,b,Path.Direction.CW); return; }
  out.moveTo(l+tl,t); out.lineTo(r-tr,t); if(tr>0f)out.lineTo(r,t+tr);
  out.lineTo(r,b-br); if(br>0f)out.lineTo(r-br,b); out.lineTo(l+bl,b);
  if(bl>0f)out.lineTo(l,b-bl); out.lineTo(l,t+tl); out.close();
 }
 public static void drawShape(Canvas canvas,Path scratch,RectF rect,float radius,CornerShape shape,Paint paint) {
  drawShape(canvas,scratch,rect,radius,shape,-1,paint);
 }
 public static void drawShape(Canvas canvas,Path scratch,RectF rect,float radius,CornerShape shape,int cornerMask,Paint paint) {
  float r=clampRadius(radius,rect.width(),rect.height());
  if(r<=0f)canvas.drawRect(rect.left,rect.top,rect.right,rect.bottom,paint);
  else if((shape==null||shape==CornerShape.ROUND)&&cornerMask<0)canvas.drawRoundRect(rect,r,r,paint);
  else {buildPath(scratch,rect,r,shape,cornerMask);canvas.drawPath(scratch,paint);}
 }
}
