package org.mwave.seqtik.soundlab;
public class TestMidiOpenR3{
 static int n;static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static class Device implements AutoCloseable{int closed;public void close(){closed++;}}
 public static void main(String[] args)throws Exception{
  var c=new MidiOpenCoordinator<Device>();long first=c.request(3);
  Device obsolete=new Device();c.remove(3);c.deliver(first,obsolete);ok(obsolete.closed==1&&c.take(first)==null,"late device callback closes unclaimed handle");
  long second=c.request(4);Device accepted=new Device();c.deliver(second,accepted);ok(c.take(second)==accepted&&accepted.closed==0,"owner takes exact current request");
  c.bound(second,()->accepted.close());c.remove(3);ok(accepted.closed==0,"unrelated device removal ignored");c.remove(4);ok(accepted.closed==1,"removal signals bound link");
  long third=c.request(7);Device duplicate=new Device(),candidate=new Device();c.deliver(third,candidate);c.deliver(third,duplicate);ok(duplicate.closed==1&&candidate.closed==0,"duplicate callback rejected");
  c.close();ok(candidate.closed==1,"pending resource closed on session shutdown");
 }
}
