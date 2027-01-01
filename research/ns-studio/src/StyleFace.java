// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;

/** Decoration stays inside existing control bounds. No input, transport or model state. */
final class StyleFace {
 static final int[] ORDER={6,0,1,2,3,4,5,7,8};
 static final String[] LABEL={"Lienzo","Máquina · LCD","Grafito","Ámbar","Pastel","Rack","Papel · Blanco y negro","Angular","Contador"};
 static final String[] FONT={"sans-serif","sans-serif-medium","sans-serif-condensed","monospace","sans-serif-medium","sans-serif-condensed","serif","sans-serif-black","serif"};
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path cut=new Path();
 private void stroke(int ink,float width){p.setStyle(Paint.Style.STROKE);p.setColor(ink);p.setStrokeWidth(width);}
 void face(Canvas c,int st,float l,float t,float r,float b,int fill,int ink,boolean active){
  if(r<=l||b<=t)return;
  float u=Math.min(1,Math.min(r-l,b-t)/26),a=2*u,z=6*u;
  int fine=HybridTheme.blend(fill,ink,active?.75f:.42f);
  p.setStyle(Paint.Style.FILL);p.setColor(fill);
  switch(st){
   case 0 -> {float q=Math.min(24,Math.min(r-l,b-t)/2);c.drawRoundRect(l,t,r,b,q,q,p);}
   case 1 -> {
    p.setColor(HybridTheme.blend(fill,Color.BLACK,.36f));c.drawRoundRect(l,t,r,b,z,z,p);
    p.setColor(fill);c.drawRoundRect(l+a,t+u,r-a,b-4*u,z,z,p);
    stroke(HybridTheme.blend(fill,Color.WHITE,.65f),a);c.drawLine(l+z,t+a,r-z,t+a,p);
    stroke(fine,u);c.drawLine(l+z,b-4*u,r-z,b-4*u,p);
   }
   case 2 -> {
    c.drawRect(l,t,r,b,p);stroke(fine,u);c.drawLine(l,b-u,r,b-u,p);
    if(active){stroke(ink,a);c.drawLine(l+u,t,l+u,b,p);}
   }
   case 3 -> {
    c.drawRoundRect(l,t,r,b,a,a,p);stroke(fine,a);c.drawRect(l+u,t+u,r-u,b-u,p);
    stroke(ink,u);c.drawLine(l+z,t+4*u,r-z,t+4*u,p);
    for(int k=0;k<3;k++)c.drawLine(r-z-k*3*u,b-5*u,r-z-k*3*u,b-a,p);
   }
   case 4 -> {
    float q=Math.min(28,Math.min((r-l)*.42f,(b-t)*.48f));
    c.drawRoundRect(l,t,r,b,q,q,p);stroke(fine,a);
    c.drawArc(l+a,t+a,l+2*q-a,t+2*q-a,112,135,false,p);
   }
   case 5 -> {
    c.drawRect(l,t,r,b,p);stroke(fine,a);c.drawLine(l,t+u,r,t+u,p);c.drawLine(l,b-u,r,b-u,p);
    for(int k=0;k<3;k++)c.drawLine(l+3*u+k*3*u,t+3*u,l+3*u+k*3*u,t+z,p);
    stroke(ink,u);c.drawCircle(r-5*u,b-5*u,a,p);
   }
   case 6 -> {
    c.drawRect(l,t,r,b,p);stroke(ink,active?a:u);c.drawRect(l+u,t+u,r-u,b-u,p);
    for(float x=l+a;x<r-5*u;x+=5*u)c.drawLine(x,b-a,x+3*u,b-5*u,p);
   }
   case 7 -> {
    cut.rewind();cut.moveTo(l+z,t+u);cut.lineTo(r-u,t+u);cut.lineTo(r-u,b-z);
    cut.lineTo(r-z,b-u);cut.lineTo(l+u,b-u);cut.lineTo(l+u,t+z);cut.close();
    c.drawPath(cut,p);stroke(fine,u);c.drawPath(cut,p);
    stroke(ink,a);c.drawLine(l+z,t+a,l+(r-l)*.38f,t+a,p);
   }
   case 8 -> {
    c.drawRoundRect(l,t,r,b,z,z,p);stroke(fine,a);c.drawRoundRect(l+u,t+u,r-u,b-u,z,z,p);
    stroke(ink,u);c.drawRoundRect(l+4*u,t+4*u,r-4*u,b-4*u,3*u,3*u,p);
   }
  }
 }
 void dial(Canvas c,int st,float x,float y,float radius,int ink){
  if(st==0||radius<6)return;
  int ticks=switch(st){case 1->13;case 2->3;case 3->11;case 4->5;case 5->21;case 6->9;case 7->4;default->17;};
  stroke(ink,Math.max(1,radius*.055f));
  c.save();c.rotate(135,x,y);
  for(int i=0;i<ticks;i++){
   if(st==4)c.drawCircle(x+radius*.8f,y,radius*.06f,p);
   else c.drawLine(x+radius*(i%4==0?.64f:.77f),y,x+radius*.89f,y,p);
   c.rotate(270f/(ticks-1),x,y);
  }
  c.restore();
 }
 void grid(Canvas c,int st,float x,float t,float b,int tick,int color,float width){
  stroke(color,width*(st==2?.55f:st==5?1.2f:1));
  if(st==6&&tick%3840!=0){
   for(float y=t;y<b;y+=8)c.drawLine(x,y,x,Math.min(b,y+3),p);
  }else if(st!=0&&st!=4||tick%960==0)c.drawLine(x,t,x,b,p);
  else {c.drawLine(x,t,x,t+4,p);c.drawLine(x,b-4,x,b,p);}
  if(tick%3840==0){
   if(st==1||st==5||st==8)c.drawLine(x+3,t,x+3,b,p);
   if(st==3||st==7)c.drawLine(x,t+8,x+6,t+2,p);
   if(st==4)c.drawCircle(x,t+3,2,p);
  }
 }
}
