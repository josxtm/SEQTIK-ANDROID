package org.mwave.seqtik.soundlab;
import java.util.*;
import java.lang.reflect.*;
public class TestP0 {
 static void require(boolean value,String m){if(!value)throw new AssertionError(m);}
 static void test(String n,Runnable r,List<String> bad){try{r.run();System.out.println(n+" PASS");}catch(Throwable e){bad.add(n);System.out.println(n+" FAIL "+e);}}
 static int activeUnreleased(Sampler p)throws Exception{
  Field f=Sampler.class.getDeclaredField("voices");f.setAccessible(true);Object[] vs=(Object[])f.get(p);int n=0;
  for(Object v:vs){var wav=v.getClass().getDeclaredField("wav");var off=v.getClass().getDeclaredField("release");wav.setAccessible(true);off.setAccessible(true);if(wav.get(v)!=null&&off.getInt(v)<0)n++;}
  return n;
 }
 static void sharedPcm(){
  try{
   Plan p=Plan.initial();Arrays.fill(p.parts,-1);Output o=new Output(null,p);
   // Opaque fixture, never read/rendered as audio.
   o.samples[0]=new Sampler.Sample(60,new byte[0]);
   Live l=o.live;
   int a=l.press(0,List.of(60,64),80,1000),b=l.press(0,List.of(64),90,1000);
   require(a>0&&b>0,"contact admission");l.pump(o::dispatch);require(activeUnreleased(o.pcm)==2,"two routes");
   l.up(a);for(int i=0;i<38;i++)l.pump(o::dispatch);
   require(activeUnreleased(o.pcm)==1,"shared pitch released prematurely");l.up(b);for(int i=0;i<38;i++)l.pump(o::dispatch);require(activeUnreleased(o.pcm)==0,"last release");
  }catch(Exception e){throw new RuntimeException(e);}
 }
 static void distinct(){Live a=new Live(),b=new Live();int old=a.press(0,List.of(60),64,1000),now=b.press(0,List.of(60),64,1000);require(old>0&&now>0&&old!=now,"generation collision");List<Sampler.Event> sent=new ArrayList<>();b.pump(sent::add);b.up(old);for(int i=0;i<40;i++)b.pump(sent::add);require(sent.size()==1,"stale up altered new contact");}
 static void bound(){Live l=new Live();List<Sampler.Event> sent=new ArrayList<>();for(int i=0;i<32;i++)require(l.press(0,List.of(60),64,1000)>0,"existing gate");require(l.press(0,List.of(61,62),64,1000)==0,"33rd gate admitted");l.pump(sent::add);require(sent.size()==1&&sent.get(0).pitch()==60,"partial admission");}
 static void unknown(){Live l=new Live();List<Sampler.Event> sent=new ArrayList<>();l.route(new Sampler.Event(0,42,0,1,60,0,1),sent::add);require(sent.isEmpty(),"unknown off emitted");}
 public static void main(String[] args){List<String> bad=new ArrayList<>();test("P0-01 shared PCM",TestP0::sharedPcm,bad);test("P0-02 generation/stale",TestP0::distinct,bad);test("P0-03 queue saturation",TestP0::bound,bad);test("P0-04 unknown off",TestP0::unknown,bad);if(!bad.isEmpty())throw new AssertionError(bad);}
}
