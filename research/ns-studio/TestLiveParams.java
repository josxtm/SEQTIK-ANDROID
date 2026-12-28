package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.*;
public final class TestLiveParams {
    static void req(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        LiveParams q=new LiveParams();
        req(q.offer(-1,4,0)==null&&q.offer(16,4,0)==null&&q.offer(0,16,0)==null&&q.offer(0,4,128)==null);
        for(int i=0;i<10000;i++)q.offer(0,4,i%128);
        List<LiveParams.Change> got=new ArrayList<>();
        q.drain(c->{got.add(c);return true;},(c,yes)->req(yes));
        req(got.size()==1&&got.get(0).value()==9999%128);
        // Multiple producer threads; bounded, last accepted serial per field.
        var pool=Executors.newFixedThreadPool(4);
        for(int k=0;k<4;k++){final int lane=k;pool.submit(()->{for(int j=0;j<10000;j++)q.offer(lane,14,j%128);});}
        pool.shutdown();req(pool.awaitTermination(10,TimeUnit.SECONDS));
        got.clear();q.drain(c->{got.add(c);return c.lane()!=2;},(c,yes)->req(yes==(c.lane()!=2)));
        req(got.size()==4&&got.stream().allMatch(c->c.value()==9999%128));
        req(LiveParams.supports(0,4)&&LiveParams.supports(10,3)&&!LiveParams.supports(10,9)&&!LiveParams.supports(12,7));
        q.offer(0,14,1);q.close();req(q.offer(0,14,2)==null);q.drain(c->{throw new AssertionError();},(c,yes)->{throw new AssertionError();});
        System.out.println("PASS range, coalescing 10000 moves, 4 producers/40000 requests, receipt rejection, live whitelist and close; audio=0");
    }
}
