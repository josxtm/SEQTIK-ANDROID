// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** Fit every pad within the actual measured content, never a scroll extent. */
final class PadLayout {
 record Fit(int count,int columns,int rows,float cellW,float cellH,boolean minimum){
  int rowCount(int row){return Math.min(columns,count-row*columns);}
  // Incomplete final rows retain the same column positions as full rows.
  float offset(int row){return 0f;}
  float left(int index){return offset(index/columns)+(index%columns)*cellW;}
  int hit(float x,float y){if(x<0||y<0||x>=columns*cellW||y>=rows*cellH||cellW<=0||cellH<=0)return -1;int row=(int)(y/cellH);float local=x-offset(row);if(local<0||local>=rowCount(row)*cellW)return -1;return row*columns+(int)(local/cellW);}

 }
 static int columns(int count){return count<=4?2:4;}
 static int rows(int count){return (count+columns(count)-1)/columns(count);}
 static Fit fit(int count,int width,int height,int min){return fitPreferred(count,width,height,min,columns(count));}
 static Fit fitStyle(int count,int width,int height,int min,int style){int preferred=switch(style){case 1,5,8->Math.min(4,count);case 4->count<=6?3:count<=12?4:5;case 6->count<=6?2:3;case 7->count<=8?4:5;default->columns(count);};return fitPreferred(count,width,height,min,preferred);}
 private static Fit fitPreferred(int count,int width,int height,int min,int preferred){
  Plan.req(count>=4&&count<=16&&width>=0&&height>=0&&min>0,"Geometría Pad");
  // Prefer reference 4-column layout; if a narrow viewport cannot fit it,
  // choose a feasible geometry closest to that layout without scrolling.
  int cols=preferred,best=Integer.MAX_VALUE;
  for(int c=1;c<=count;c++){int r=(count+c-1)/c;if(width/c>=min&&height/r>=min){int cost=Math.abs(c-preferred)*100+Math.abs(r-rows(count));if(cost<best){best=cost;cols=c;}}}
  int r=(count+cols-1)/cols;return new Fit(count,cols,r,width/(float)cols,height/(float)r,best!=Integer.MAX_VALUE);
 }
 static final int[] COLORS={0xffffa45c,0xffee8ca6,0xff65c9bc,0xffa9d65b,0xff70b5ee,0xffae9ae4,0xffdec55f,0xff67c9de};
 static int color(int i){return COLORS[i%COLORS.length];}
}
