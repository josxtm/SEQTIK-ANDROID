package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestQa9Red {
 public static void main(String[] args) {
  Live l=new Live(); List<Sampler.Event> ev=new ArrayList<>();
  l.press(0,List.of(36),100,90);l.pump(ev::add);
  l.press(0,List.of(36),96,90);l.pump(ev::add);
  long attacks=ev.stream().filter(e->e.velocity()>0).count();
  System.out.println("QA8: two pad taps, physical NoteOn="+attacks+", refs="+l.references(0,36));
  if(attacks!=2)throw new AssertionError("Retrigger masked by outstanding 90-block contact");
 }
}
