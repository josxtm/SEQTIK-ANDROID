// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
final class PanelGeometry {
 record Bounds(int x,int y,int w,int h){}
 static Bounds clamp(Bounds r,int width,int height,int top,int minW,int minH){
  width=Math.max(1,width);height=Math.max(1,height);top=Math.max(0,Math.min(top,height-1));
  int w=Math.min(width,Math.max(minW,r.w)),h=Math.min(height-top,Math.max(minH,r.h));
  return new Bounds(Math.max(0,Math.min(width-w,r.x)),Math.max(top,Math.min(height-h,r.y)),w,h);
 }
 static int dock(String edge,boolean collapsed,int size){
  if(!edge.equals("bottom")&&!edge.equals("left")&&!edge.equals("right"))throw new IllegalArgumentException("Borde Dock");
  return collapsed?Math.max(1,size/2):size;
 }
}
