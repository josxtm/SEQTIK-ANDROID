// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** Native Canvas section strategy. All gestures use the inverse transform.
 * Coordinates are normalized logical units, never device pixels. */
final class StyleGeometry {
 static final int NAV=0,TOOLS=1,BODY=2,PLAY=3,RAIL=4;
 static final int LEFT=0,RIGHT=1,HORIZONTAL=2;
 record Band(float y,float height){}
 record Rect(float x,float y,float w,float h){boolean contains(float a,float b){return a>=x&&a<x+w&&b>=y&&b<y+h;}}
 static final int[] FIRST={0,48,98,664}, LAST={48,98,664,720};
 // Header, editing controls, content, transport, optional horizontal rail.
 // Each row gives the real section order and allocated normalized heights.
 static final int[][] ORDER={{0,1,2,3},{3,1,2,0},{0,3,1,2},{3,0,2,1},{0,1,2,4,3},{0,1,2,3},{3,2,1,0},{0,3,4,2,1},{3,1,2,0}};
 static final int[][] HEIGHTS={{46,46,572,56,0},{52,54,538,76,0},{46,46,572,56,0},{48,52,548,72,0},{52,50,510,56,52},{48,50,566,56,0},{50,54,560,56,0},{48,50,510,60,52},{52,50,550,68,0}};
 static final int[] SIDES={LEFT,RIGHT,LEFT,RIGHT,HORIZONTAL,RIGHT,LEFT,HORIZONTAL,RIGHT};
 static final int[] RAIL_W={68,72,60,64,0,80,54,0,66};
 static final int[] LANE={184,238,202,224,188,256,172,212,230};
 static final int[] CORNER={15,5,2,4,22,2,0,8,11};
 static final int[] NOTE={6,2,1,1,9,0,12,3,5};
 static final int[] TRANSPORT={0,1,2,3,4,5,6,7,8};
 final int style,side; final float contentX,contentW; final Band[] bands=new Band[5];
 StyleGeometry(int ix){
  if(ix<0||ix>=9)throw new IllegalArgumentException("style");style=ix;side=SIDES[ix];contentX=side==LEFT?RAIL_W[ix]:0;contentW=1280-RAIL_W[ix];float y=0;
  for(int area:ORDER[ix]){bands[area]=new Band(y,HEIGHTS[ix][area]);y+=HEIGHTS[ix][area];}
  if(y!=720)throw new IllegalStateException("profile height "+y);
 }
 private static final StyleGeometry[] PROFILES=new StyleGeometry[9];
 static {for(int i=0;i<9;i++)PROFILES[i]=new StyleGeometry(i);}
 static StyleGeometry of(int ix){if(ix<0||ix>=9)throw new IllegalArgumentException("style");return PROFILES[ix];}
 float x(float logical){return contentX+logical*contentW/1280;}
 float invX(float physical){return (physical-contentX)*1280/contentW;}
 float y(int part,float logical){Band b=bands[part];return b.y+(logical-FIRST[part])*b.height/(LAST[part]-FIRST[part]);}
 float invY(int part,float physical){if(part<0||part>=4)return -100;Band b=bands[part];return FIRST[part]+(physical-b.y)*(LAST[part]-FIRST[part])/b.height;}
 int region(float px,float py){
  if(px<contentX||px>=contentX+contentW)return RAIL;
  for(int i=0;i<5;i++){Band b=bands[i];if(b!=null&&py>=b.y&&py<b.y+b.height)return i;}
  return -1;
 }
 Rect railButton(int index,int count){
  if(index<0||index>=count||count<1||count>11)throw new IllegalArgumentException("rail");
  if(side==HORIZONTAL){Band b=bands[RAIL];float w=Math.min(64,1240f/count),x=(1280-count*w)/2+index*w;return new Rect(x,b.y,w,b.height);}
  float w=RAIL_W[style],step=50,y=(720-count*step)/2+index*step;
  return new Rect(side==LEFT?0:1280-w,y,w,step);
 }
 Rect railBounds(int count){Rect a=railButton(0,count),b=railButton(count-1,count);return new Rect(a.x,a.y,b.x+b.w-a.x,b.y+b.h-a.y);}
 float noteRadius(){return NOTE[style];}
 float controlRadius(){return CORNER[style];}
 float laneLeft(){return LANE[style];}
 int panelWidth(String key){int base=HybridLayout.panelWidthDp(key);if("performance-pad".equals(key)||"pad-assign".equals(key)||"color-wheel".equals(key))return base;
  return Math.max(300,Math.min(900,base+new int[]{0,48,-20,20,60,84,-32,40,52}[style]));}
 float mixerStride(){return new int[]{168,180,168,184,190,192,168,176,186}[style];}
 int dialogRadius(){return CORNER[style]+(style==6?0:3);}
 String signature(){return Arrays.toString(ORDER[style])+Arrays.toString(HEIGHTS[style])+"/"+side+"/"+contentW+"/"+LANE[style]+"/"+CORNER[style]+"/"+NOTE[style];}
 int insetBottom(int height){Band play=bands[PLAY];return play.y+play.height>=720?Math.round(height*play.height/720):0;}
}
