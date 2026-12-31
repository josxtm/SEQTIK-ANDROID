// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** UI-thread interval index. Notes retain original list identities/order.
 * Sorted primitive onset keys plus max-end tree; query touches only intersecting nodes. */
final class NoteWindow {
 static final int DRAW_LIMIT=4096;
 private List<Plan.Note> source=List.of();private long[] order=new long[0];private int[] maxEnd=new int[2];private int base=1;
 void bind(List<Plan.Note> notes){
  if(source==notes&&order.length==notes.size())return;
  source=notes;int n=notes.size();order=new long[n];for(int i=0;i<n;i++)order[i]=((long)notes.get(i).start()<<32)|(i&0xffffffffL);Arrays.sort(order);
  base=1;while(base<n)base*=2;maxEnd=new int[base*2];for(int i=0;i<n;i++){var v=notes.get((int)order[i]);maxEnd[base+i]=v.start()+v.length();}
  for(int i=base-1;i>0;i--)maxEnd[i]=Math.max(maxEnd[2*i],maxEnd[2*i+1]);
 }
 private int upper(int tick){int a=0,b=order.length;while(a<b){int m=(a+b)>>>1;if((order[m]>>>32)<tick)a=m+1;else b=m;}return a;}
 private void visit(int p,int l,int r,int end,int from,List<Integer> out){if(l>=end||maxEnd[p]<=from)return;if(r-l==1){out.add((int)order[l]);return;}int m=(l+r)>>>1;visit(p*2,l,m,end,from,out);visit(p*2+1,m,r,end,from,out);}
 List<Integer> exact(List<Plan.Note> notes,int from,int to){bind(notes);ArrayList<Integer> out=new ArrayList<>();if(to>from)visit(1,0,base,upper(to),from,out);Collections.sort(out);return out;}
 // At extreme overview, show a representative sample over the full visible
 // time window. Editing/hit testing uses exact() independently.
 List<Integer> draw(List<Plan.Note> notes,int from,int to){
  bind(notes);int end=upper(to),start=upper(from),visibleStarts=Math.max(0,end-start);
  if(visibleStarts<=DRAW_LIMIT){List<Integer> found=exact(notes,from,to);if(found.size()<=DRAW_LIMIT)return found;return sampled(found);}
  ArrayList<Integer> out=new ArrayList<>();int stride=(visibleStarts+DRAW_LIMIT-1)/DRAW_LIMIT;
  for(int i=start;i<end;i+=stride)out.add((int)order[i]); // all start within view
  var spanning=new ArrayList<Integer>();visit(1,0,base,start,from,spanning);for(int i=0;i<Math.min(128,spanning.size());i++)out.add(spanning.get(i));
  Collections.sort(out);return out;
 }
 private static List<Integer> sampled(List<Integer> all){int stride=(all.size()+DRAW_LIMIT-1)/DRAW_LIMIT;List<Integer> out=new ArrayList<>();for(int i=0;i<all.size();i+=stride)out.add(all.get(i));return out;}
}
