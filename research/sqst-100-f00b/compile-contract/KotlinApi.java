package org.mwave.seqtik.soundlab;
import java.util.*;
// Compile signatures only. No execution.
record Change(String tick,String bpm){}
record Meter(String tick,int beats,int unit){}
record Point(String tick,String value){}
record Voice(String instance,String firmware,String sha256,String preset,String snapshotSha){}
record Lane(String id,String name,int channel,String route,Voice voice,List<Point> gain){}
enum Form {NOTE,DRUM,CHORD,ARP}
record Hit(String id,Form form,String start,String duration,List<Integer> pitches,int velocity,String stride){}
record Part(String id,String length,List<Hit> hits){}
record Placement(String id,String lane,String pattern,String tick){}
record Score(int version,int ppqn,String id,long revision,Map<String,String> metadata,List<Change> tempos,List<Meter> meters,List<Lane> tracks,List<Part> patterns,List<Placement> clips,String original){}
class Edge7 {long getFrame(){throw new AssertionError();} int getOwner(){throw new AssertionError();} int getLane(){throw new AssertionError();} int getChannel(){throw new AssertionError();} int getNote(){throw new AssertionError();} int getVelocity(){throw new AssertionError();}}
class ScoreInput {static List<Edge7> timeline(Score s,int rate,String c,String f){throw new AssertionError();}}
class Multi {static final Multi INSTANCE=new Multi();long frame(Score s,Object t,Object h){throw new AssertionError();}}
class MultiKt {static Object q(String s){throw new AssertionError();}}
class Pin {static final String DSP="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469",R1="48c8bd5c934c46ae6a68fcb2909020f05d8792c03914de5b058ef29db8305f2b",PCM="compile-only";}
class Factory {static final int[][] values=new int[0][];}
