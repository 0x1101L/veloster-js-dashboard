package com.veloster.dashboard.engine.canvas.style;
import java.util.Locale;
public enum CornerShape { ROUND, SQUIRCLE, CHAMFER_4, CHAMFER_DIAG;
 public static final int TOP_LEFT = 1, TOP_RIGHT = 2, BOTTOM_RIGHT = 4, BOTTOM_LEFT = 8, ALL_CORNERS = 15, DIAG_CORNERS = TOP_RIGHT | BOTTOM_LEFT;
 public static int defaultMask(CornerShape shape) { return shape == CHAMFER_DIAG ? DIAG_CORNERS : ALL_CORNERS; }
 public static CornerShape fromName(String name) {
  String n=name==null?"":name.trim().toLowerCase(Locale.US);
  if(n.equals("squircle")||n.equals("sqircle"))return SQUIRCLE;
  if(n.equals("chamfer")||n.equals("chamfer4")||n.equals("chamfer_4")||n.equals("cut"))return CHAMFER_4;
  if(n.equals("chamfer_diag")||n.equals("chamferdiag")||n.equals("diagonal_chamfer"))return CHAMFER_DIAG;
  return ROUND;
 }
}
