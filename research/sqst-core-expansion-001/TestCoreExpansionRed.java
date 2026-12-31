package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestCoreExpansionRed {
 public static void main(String[] args)throws Exception{
    if(Edit.END!=2048*3840)throw new AssertionError("R2 no admite el horizonte 2048");
    Plan p=new Plan();for(int i=0;i<128;i++)p.tracks.add(new Plan.Track("P"+i,0));
    p.tracks.get(127).notes.add(new Plan.Note(167*3840,960,90,List.of(60)));
    Plan q=Plan.open(p.save(),Set.of(0));
    if(q.tracks.size()!=128||q.usedBars()!=168)throw new AssertionError("R2 no admite 128 pistas y 168 compases");
 }
}
