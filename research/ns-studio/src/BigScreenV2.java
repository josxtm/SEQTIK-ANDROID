// SPDX-License-Identifier: GPL-3.0-only
/* Upstream MIT notice:
 * Copyright (c) 2026 David Konsumer. Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in the Software without restriction,
 * including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following
 * conditions: The above copyright notice and this permission notice shall be included in all copies or substantial
 * portions of the Software. THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED,
 * INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE
 * SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE. */
package org.mwave.seqtik.soundlab;
import java.util.*;
/** Receive-only port of the RGB565 cache/run protocol by David Konsumer
 * (MIT, foma bigscreen.h), as used by Joakim Eriksson's DOCK mirror.c
 * GPL-3.0-only, pinned 859f94a8efa8e7261e910ccb53dc173446d187ea.
 * No generated firmware screenshots, no USB/TX; synthetic controls only. */
final class BigScreenV2{
 enum Result{INFO,RECT,FRAME,WAIT_FULL,REJECTED,IGNORED}
 private final short[] stage=new short[240*240];
 private final BitSet covered=new BitSet(stage.length);
 private short[] published;private boolean ready;
 void disconnect(){ready=false;published=null;covered.clear();Arrays.fill(stage,(short)0);}
 short[] frame(){return published==null?null:published.clone();}
 private static int u(byte[] b,int at){return b[at]&255;}
 private static int g14(byte[] b,int p){return u(b,p)|(u(b,p+1)<<7);}
 private static int hash(int c){return ((c>>11)*3+((c>>5)&63)*5+(c&31)*7)&63;}
 private Result bad(){disconnect();return Result.REJECTED;}
 Result accept(byte[] m){
  if(m==null||m.length<6||u(m,0)!=0xf0||u(m,1)!=0x7d||u(m,2)!=0x42||u(m,3)!=0x53)return Result.IGNORED;
  int n=m.length;if(n>256||u(m,n-1)!=0xf7)return bad();
  for(int i=1;i<n-1;i++)if(u(m,i)>=128)return bad();
  int cmd=u(m,4);
  if(cmd==1){if(n!=12||u(m,5)!=2||g14(m,6)!=240||g14(m,8)!=240||u(m,10)!=0)return bad();ready=true;return Result.INFO;}
  if(!ready)return bad();
  if(cmd==3){
   if(n!=6)return bad();
   if(covered.cardinality()!=stage.length)return Result.WAIT_FULL;
   published=stage.clone();return Result.FRAME;
  }
  if(cmd!=2||n<15)return bad();
  int x=g14(m,5),y=g14(m,7),w=g14(m,9),h=g14(m,11);
  if(w<1||h<1||x+w>240||y+h>240)return bad();
  int last=0,count=0,p=13;short[] rect=new short[w*h],cache=new short[64];
  while(p<n-1){
   int code=u(m,p++),run=1;
   if(code<64)last=cache[code]&65535;
   else if(code<96)run=(code&31)+1;
   else if(code<112){if(p>=n-1)return bad();run=((code&15)<<7|u(m,p++))+33;}
   else if(code<116){if(p+1>=n-1)return bad();last=((code&3)<<14)|(u(m,p++)<<7)|u(m,p++);cache[hash(last)]=(short)last;}
   else return bad();
   if(run>rect.length-count)return bad();Arrays.fill(rect,count,count+run,(short)last);count+=run;
  }
  if(count!=rect.length)return bad();
  for(int row=0;row<h;row++){int dest=(y+row)*240+x;System.arraycopy(rect,row*w,stage,dest,w);covered.set(dest,dest+w);}
  return Result.RECT;
 }
}
