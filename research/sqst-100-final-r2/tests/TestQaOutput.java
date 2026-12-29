package org.mwave.seqtik.soundlab;
import java.util.*;
public final class TestQaOutput {
 public static void main(String[] args)throws Exception{
  // Exercise existing Output factory and inbox without Activity or AudioTrack.
  // Its play() entry intentionally cannot be invoked in this neutral host.
  for(var engine:Dsp008Catalog.ENGINES){
   var report=new Dsp008Admission.Report("SEALED_LOAD_VERIFIED","neutral fake",List.of(-7,-7,-7,-7));
   int[] values=new int[16];Arrays.fill(values,Plan.Track.DEFAULT);
   var p=new Dsp008Qa.Receipt(report,System::nanoTime).confirm(engine.id(),values,true,true,true);
   var o=Output.individualQa(null,p);
   if(!o.isQa()||o.plan.tracks.size()!=1||o.plan.tracks.get(0).id!=engine.id()||o.plan.master!=20||o.plan.tracks.get(0).volume!=40||o.offline!=null||o.audition!=0||o.armed!=-1||o.loop||o.readyForKeys||o.live.incoming.size()!=1)throw new AssertionError("QA output shape");
   var event=o.live.incoming.peek();
   if(event.lane()!=0||event.pitches().size()!=1||event.velocity()!=64||event.blocks()!=90)throw new AssertionError("QA input");
   if(o.master(100)||o.mix(0,100,0,false,false))throw new AssertionError("gain override");
   o.cancelQa();o.stop=true;
   try{p.bindOwner(o.plan);throw new AssertionError("cancel accepted");}catch(IllegalArgumentException expected){}
   System.out.println("PASS "+engine.name()+" Output factory, sole bounded note, no project/export/REC/loop or gain override, cancellation before owner");
  }
 }
}
