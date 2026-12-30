// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** Pure velocity transaction: select a complete snapshot, then publish once. */
final class VelocityGesture {
 static int value(int initial,float deltaDp){return Edit.clamp(initial+Math.round(deltaDp*.65f),1,127);}
 static int boundedDelta(List<Plan.Note> before,Set<Integer> selected,int delta){
  int lo=1-127,hi=126;
  for(int i:selected){var n=before.get(i);lo=Math.max(lo,1-n.velocity());hi=Math.min(hi,127-n.velocity());}
  return Edit.clamp(delta,lo,hi);
 }
 static List<Plan.Note> relative(List<Plan.Note> before,Set<Integer> selected,int delta){
  ArrayList<Plan.Note> next=new ArrayList<>(before);int change=boundedDelta(before,selected,delta);
  for(int i:selected){var n=before.get(i);next.set(i,new Plan.Note(n.start(),n.length(),n.velocity()+change,n.pitches()));}
  return next;
 }
}
