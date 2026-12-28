"""Non-audio diagnostic of exact R7 classes. Usage: python probe-r7.py <ns-studio-dir>
Combines original neutral Java classes in a temporary source unit; Plan guards are
minimal equivalents. No AudioTrack, JNI, renderer, firmware or R7 changes."""
import pathlib, re, subprocess, tempfile, sys, hashlib
root=pathlib.Path(sys.argv[1])
pins={
'Live.java': 'b71269f1a341edb4c8b276c243a5c039cdc48b9ef3744203c468a004865810da',
'Sampler.java':'161b90487b2dc06c7a7a3e9470898bca710d4d7c6bc2b7e73fd1ee996c93e036',
'TransportCycle.java':'ccb779e973e08f7ea2dc1391931d25aa84ca9416933cc71c9b416cacf27271d6'
}
sources=[]
for name in pins:
    raw=(root/'src'/name).read_bytes()
    digest=hashlib.sha256(raw).hexdigest()
    if digest!=pins[name]: raise SystemExit("Pin mismatch: "+name)
    print(name,digest,flush=True)
    s=raw.decode()
    s=re.sub(r'^package .*;\n|^import .*;\n','',s,flags=re.M)
    sources.append(s)
code='''package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
class Probe {
 static Sampler.Event e(int owner,int lane,int key,int vel){return new Sampler.Event(0,owner,lane,lane+1,key,vel,1);}
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 public static void main(String[] args)throws Exception{
  var events=new ArrayList<Sampler.Event>();var l=new Live();
  l.route(e(1,0,60,90),events::add);l.route(e(2,0,60,100),events::add);
  l.route(e(1,0,60,0),events::add);check(events.size()==1,"premature release");
  l.route(e(2,0,60,0),events::add);check(events.size()==2&&events.get(1).owner()==1,"physical owner");
  System.out.println("PASS_REFERENCE overlap single pitch, final release uses first physical owner");
  events.clear();l=new Live();l.route(e(1,0,60,90),events::add);l.route(e(2,1,60,90),events::add);
  check(events.size()==2,"distinct lanes");System.out.println("PASS_REFERENCE lane isolation");
  l=new Live();try{l.route(e(99,0,60,0),events::add);throw new AssertionError("unknown accepted");}
  catch(IllegalArgumentException ex){System.out.println("GAP unmatched off throws; future generation/duplicate policy required");}
  var a=new Live();var b=new Live();int old=a.press(0,List.of(60),64,90);int next=b.press(0,List.of(60),64,90);
  check(old==next,"token reuse");System.out.println("GAP separate Live sessions reuse token "+old+"; generation must scope dispatch");
  l=new Live();for(int i=0;i<33;i++)l.press(0,List.of(60),64,90);
  try{l.pump(x->{});throw new AssertionError("capacity accepted");}
  catch(IllegalArgumentException ex){System.out.println("GAP 33rd active gate throws after partial dispatch; clean abort needs proof");}
  var sampler=new Sampler(44100,.42f);var sample=new Sampler.Sample(60,new byte[0]); // metadata only, no PCM bytes
  l=new Live();Live.Sink sink=x->sampler.event(x,sample);
  int chord=l.press(0,List.of(60,64),80,100);int other=l.press(0,List.of(64),90,200);
  l.pump(sink);l.up(chord);
  for(int i=0;i<36;i++)l.pump(sink);
  var field=Sampler.class.getDeclaredField("voices");field.setAccessible(true);
  Sampler.Voice[] voices=(Sampler.Voice[])field.get(sampler);
  long released=Arrays.stream(voices).filter(v->v.wav!=null&&v.release>=0).count();
  check(l.refs[0][64]==1 && released==2,"PCM chord collision reproduction");
  System.out.println("GAP PCM chord gate shares token; off 60 also releases held 64; refs64=1 releasedVoices="+released+" (metadata only)");
  System.out.println("6/6 diagnostic expectations reproduced; 2 reference controls, 4 integration gaps; not 6 product PASS");
 }
}
class Plan {
 static void req(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
 static boolean mixRange(int v,int p){return v>=0&&v<=100&&p>=-64&&p<=63;}
}
'''
with tempfile.TemporaryDirectory() as d:
 p=pathlib.Path(d)/'Probe.java';p.write_text(code+'\n'+'\n'.join(sources))
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d,'org.mwave.seqtik.soundlab.Probe'],check=True)
