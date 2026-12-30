// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** One transform shared by drawing, editing, scroll, mixer and all touch events. */
final class HybridLayout {
 static final float WIDTH=1280,HEIGHT=720,RAIL=58,FX_TOP=602,FX_HEIGHT=54,TRANSPORT_TOP=664;
 static final float LANE_LEFT=212,LANE_RIGHT=1268,LANE_WIDTH=LANE_RIGHT-LANE_LEFT;
 static final float TRANSPORT_WIDTH=690,TRANSPORT_LEFT=(WIDTH-TRANSPORT_WIDTH)/2,TRANSPORT_RIGHT=TRANSPORT_LEFT+TRANSPORT_WIDTH;
 static final float RAIL_STEP=50,RAIL_PAD=5;
 static float railHeight(int count){return count*RAIL_STEP+2*RAIL_PAD;}
 static float railTop(int count){return (HEIGHT-railHeight(count))/2;}
 static float railCenter(int i,int count){return railTop(count)+RAIL_PAD+(i+.5f)*RAIL_STEP;}
 static int panelWidthDp(String key){
  if(key==null)return 640;
  return switch(key){
   case "tempo"->340;case "spectrum"->396;case "track-picker"->550;
   case "instrument"->692;case "presets","parameter","swing","humanizer"->500;
   case "performance-pad"->820;case "pad-assign"->700;case "color-wheel"->390;
   case "menu"->800;case "appearance","theme-presets","hybrid-styles","themes"->610;
   case "parameter-editor","parameters"->540;default->600;
  };
 }
 static int dockReserveDp(int count,boolean labels,int density){
  if(count==0)return 0;return Math.max(48,Math.round((labels?58:48)*density/100f))+8;
 }
 static int clampPanelHeight(int body,int chrome,int available,int minimum){return Math.max(1,Math.min(Math.max(1,available),Math.max(minimum,body+chrome)));}
 static float contentScale(){return (WIDTH-RAIL)/WIDTH;}
 static float canvasX(float x){return RAIL+x*contentScale();}
 static float logicalX(float x,float width){return (x*WIDTH/Math.max(1,width)-RAIL)/contentScale();}
 static float logicalWidth(float px,float width){return px*WIDTH/Math.max(1,width)/contentScale();}
 static int bottomInset(int height){return Math.max(0,Math.round(height*(HEIGHT-TRANSPORT_TOP)/HEIGHT));}
 static String time(int tick,int bpm){long ms=Math.max(0,Math.round(tick*60000.0/(Math.max(1,bpm)*960)));return String.format(java.util.Locale.ROOT,"%02d:%02d.%01d",ms/60000,ms/1000%60,ms/100%10);}
}
