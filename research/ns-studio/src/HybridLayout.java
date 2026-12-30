// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** One transform shared by drawing, editing, scroll, mixer and all touch events. */
final class HybridLayout {
 static final float WIDTH=1280,HEIGHT=720,RAIL=58,FX_TOP=602,FX_HEIGHT=54,TRANSPORT_TOP=664;
 static float contentScale(){return (WIDTH-RAIL)/WIDTH;}
 static float canvasX(float x){return RAIL+x*contentScale();}
 static float logicalX(float x,float width){return (x*WIDTH/Math.max(1,width)-RAIL)/contentScale();}
 static float logicalWidth(float px,float width){return px*WIDTH/Math.max(1,width)/contentScale();}
 static int bottomInset(int height){return Math.max(0,Math.round(height*(HEIGHT-TRANSPORT_TOP)/HEIGHT));}
 static String time(int tick,int bpm){long ms=Math.max(0,Math.round(tick*60000.0/(Math.max(1,bpm)*960)));return String.format(java.util.Locale.ROOT,"%02d:%02d.%01d",ms/60000,ms/1000%60,ms/100%10);}
}
