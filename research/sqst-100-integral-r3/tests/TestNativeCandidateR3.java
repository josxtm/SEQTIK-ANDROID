package org.mwave.seqtik.soundlab;
public class TestNativeCandidateR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static boolean reject(Runnable r){try{r.run();return false;}catch(RuntimeException e){return true;}}
 static class Fake implements NativeCandidate.Backend{int opens,notes,closes;public long create(int type,int preset){opens++;return 9;}public boolean note(long h,int p,int v){notes++;return true;}public boolean release(long h){return true;}public boolean close(long h){closes++;return true;}}
 public static void main(String[] args)throws Exception{
  var f=new Fake();ok(reject(()->NativeCandidate.production(NativeCandidate.Kind.KEYS,0,true))&&f.opens==0,"production gate denies before native load");
  ok(reject(()->new NativeCandidate(NativeCandidate.Kind.SCINTILLA,0,f,true))&&f.opens==0,"SCINTILLA unapproved patch denied");
  ok(reject(()->new NativeCandidate(NativeCandidate.Kind.KEYS,10,f,true))&&f.opens==0,"KEYS preset bounds");
  var c=new NativeCandidate(NativeCandidate.Kind.KEYS,9,f,true);c.note(60,90);ok(f.notes==1&&c.blockFrames()==128,"KEYS control and host geometry");
  final boolean[] denied={false};Thread t=new Thread(()->denied[0]=reject(()->c.note(60,0)));t.start();t.join();ok(denied[0]&&f.notes==1,"owner rejects cross-thread");
  c.close();c.close();ok(f.closes==1&&reject(()->c.note(60,0)),"close idempotent and stale handle denied");
  var d=new NativeCandidate(NativeCandidate.Kind.CS1,0,f,true);ok(d.blockFrames()==256&&reject(()->d.note(0,100)),"CS1 native 256 frame boundary not hidden as 128");d.close();
 }
}
