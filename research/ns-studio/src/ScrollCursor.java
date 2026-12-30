// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** Display-only linear cursor. All musical values are owned by Viewport/Roll. */
final class ScrollCursor {
 static int shift(float delta,float row,int sensitivity){return Math.round(delta * Edit.clamp(sensitivity,20,150)/100f/Math.max(1,row));}
 static float position(int value,int min,int max,float start,float end){
  return max<=min?start:start+(end-start)*(Edit.clamp(value,min,max)-min)/(max-min);
 }
 static int value(float pos,int min,int max,float start,float end){
  if(max<=min||end<=start)return min;
  return Edit.clamp(Math.round(min+(max-min)*Math.max(0,Math.min(1,(pos-start)/(end-start)))),min,max);
 }
}
