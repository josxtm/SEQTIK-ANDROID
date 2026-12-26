package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;
public class ContractTest {
    static int ok;
    static void yes(boolean value,String name){if(!value) throw new AssertionError(name);ok++;System.out.println("PASS "+name);}
    static void no(Runnable call,String name){try{call.run();}catch(IllegalArgumentException ex){yes(true,name);return;}throw new AssertionError("not rejected: "+name);}
    static final String A="a".repeat(64),B="b".repeat(64),C="c".repeat(64);
    static LocalGrant g(String authority,String tree,boolean signed,boolean read,boolean write,boolean tablet,boolean sync,boolean volume){return new LocalGrant(authority,tree,signed,read,write,tablet,sync,volume);}
    static final LocalGrant LOCAL=g(LOCAL_AUTHORITY,TREE,true,true,true,true,true,true);
    static Recipe recipe(int note,int v,String flash,String witness){return new Recipe(STOCK_REV,A,FIRMWARE_SHA,A,flash,A,witness,A,"documental-id",note,v,200,1000,800,"STOCK_240MHz_INTERPRETER_DAC_PCM16");}
    static Receipt receipt(Recipe r,long bytes,long on,long off,long end,long midi,long starved,long resets,boolean verified,boolean quality){return new Receipt(r.key(),A,B,C,88000,bytes,0,on,off,end,0,5000,44,midi,starved,resets,true,true,true,verified,quality);}
    public static void main(String[] args) throws Exception {
        LOCAL.verify();yes(true,"local exact");
        no(()->g("com.google.android.apps.docs.storage",TREE,true,true,true,true,true,true).verify(),"Drive remote");
        no(()->g("com.dropbox.android",TREE,true,true,true,true,true,true).verify(),"Dropbox remote");
        no(()->g(LOCAL_AUTHORITY,"1234:Documents/SEQTIK-SOUND-LAB",true,true,true,true,true,true).verify(),"removable");
        no(()->g(LOCAL_AUTHORITY,TREE+"/../other",true,true,true,true,true,true).verify(),"wrong tree");
        no(()->g(LOCAL_AUTHORITY,TREE,false,true,true,true,true,true).verify(),"unsigned provider");
        no(()->g(LOCAL_AUTHORITY,TREE,true,false,true,true,true,true).verify(),"read grant absent");
        no(()->g(LOCAL_AUTHORITY,TREE,true,true,false,true,true,true).verify(),"write grant absent");
        no(()->g(LOCAL_AUTHORITY,TREE,true,true,true,false,true,true).verify(),"tablet not admitted");
        no(()->g(LOCAL_AUTHORITY,TREE,true,true,true,true,false,true).verify(),"sync unresolved");
        no(()->g(LOCAL_AUTHORITY,TREE,true,true,true,true,true,false).verify(),"volume unresolved");
        Recipe r=recipe(60,64,A,B);
        yes(r.key().equals(recipe(60,64,A,B).key()),"stable identity");
        yes(!r.key().equals(recipe(61,64,A,B).key()),"note invalidation");
        yes(!r.key().equals(recipe(60,100,A,B).key()),"velocity invalidation");
        yes(!r.key().equals(recipe(60,64,C,B).key()),"flash invalidation");
        yes(!r.key().equals(recipe(60,64,A,C).key()),"preset witness invalidation");
        no(()->recipe(128,64,A,B),"invalid note");
        no(()->recipe(60,0,A,B),"zero velocity");
        no(()->recipe(60,64,"unverified",B),"unverified state");
        byte[] h=header(88000);
        yes(h.length==44&&ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN).getInt(24)==44118,"WAV header rounded rate");
        verifyHeader(h,88000,352044);yes(true,"header geometry");
        no(()->verifyHeader(h,88000,352043),"truncated length");byte[] bad=h.clone();bad[24]=0;
        no(()->verifyHeader(bad,88000,352044),"altered header");
        no(()->header(0),"empty header");no(()->header(MAX_FRAMES+1),"cap exceeded");
        yes(frameAtTicks(960,120,1)==22058 && frameAtTicks(960L*17,120,1)==375000,"exact absolute timing");
        no(()->frameAtTicks(-1,120,1),"negative ticks");
        long bytes=352044,on=48_000_000,off=288_000_000,end=480_000_000;
        Receipt pass=receipt(r,bytes,on,off,end,0,0,0,true,true);
        pass.verify(r);yes(true,"metadata-only verified");
        no(()->pass.verify(recipe(61,64,A,B)),"cross recipe");
        no(()->receipt(r,bytes-4,on,off,end,0,0,0,true,true).verify(r),"length mismatch");
        no(()->receipt(r,bytes,on+1,off,end,0,0,0,true,true).verify(r),"event coordinate mismatch");
        no(()->receipt(r,bytes,on,off,end-1,0,0,0,true,true).verify(r),"tail not covered");
        no(()->receipt(r,bytes,on,off,end,1,0,0,true,true).verify(r),"MIDI drop");
        no(()->receipt(r,bytes,on,off,end,0,1,0,true,true).verify(r),"DAC starved");
        no(()->receipt(r,bytes,on,off,end,0,0,1,true,true).verify(r),"reset");
        no(()->receipt(r,bytes,on,off,end,0,0,0,false,true).verify(r),"no readback");
        no(()->receipt(r,bytes,on,off,end,0,0,0,true,false).verify(r),"quality pending");
        Job j=new Job(r);yes(j.visible()==null,"queued invisible");j.start(LOCAL);j.staged();
        no(()->j.commit(LOCAL,pass,false),"publication marker absent");
        yes(j.visible()==null,"partial invisible");j.pause();j.start(LOCAL);j.staged();j.cancel();
        no(()->j.commit(LOCAL,pass,true),"cancelled cannot publish");yes(j.visible()==null,"cancel invisible");
        Job w=new Job(r);w.start(LOCAL);w.staged();w.commit(LOCAL,pass,true);
        yes(w.visible()==pass,"verified visible");no(()->w.commit(LOCAL,pass,true),"no duplicate commit");
        no(w::cancel,"committed immutable");
        Job f=new Job(r);f.start(LOCAL);f.fail();no(()->f.start(LOCAL),"failed terminal");
        var marker=new CommitIndex.Marker(r.key(),"00000000-0000-0000-0000-000000000001",B,C,A);
        yes(CommitIndex.Marker.parse(marker.encode()).equals(marker),"marker round trip");
        byte[] mt=marker.encode(); mt[25]=(byte)(mt[25]=='a'?'b':'a');
        no(()->CommitIndex.Marker.parse(mt),"marker modified");
        no(()->CommitIndex.Marker.parse(Arrays.copyOf(marker.encode(),marker.encode().length-1)),"partial marker");
        no(()->new CommitIndex.Marker(r.key(),"../other",B,C,A),"unsafe attempt");
        var index=new CommitIndex();
        yes(index.select(r.key())==null,"no unsealed record");
        no(()->index.admit(marker,r,pass,B,LOCAL),"wrong stamps");
        yes(index.admit(marker,r,pass,A,LOCAL)==CommitIndex.Result.INSERTED,"marker verified");
        yes(index.admit(marker,r,pass,A,LOCAL)==CommitIndex.Result.DUPLICATE,"dedup marker");
        var m2=new CommitIndex.Marker(r.key(),"00000000-0000-0000-0000-000000000002",B,C,A);
        yes(index.admit(m2,r,pass,A,LOCAL)==CommitIndex.Result.CONFLICT,"conflicting attempt quarantine");
        yes(index.select(r.key())==null,"no playback conflict");
        var parallel=new CommitIndex();
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var latch=new java.util.concurrent.CountDownLatch(1);
            var f1=pool.submit(()->{latch.await();return parallel.admit(marker,r,pass,A,LOCAL);});
            var f2=pool.submit(()->{latch.await();return parallel.admit(marker,r,pass,A,LOCAL);});
            latch.countDown();
            var results=List.of(f1.get(),f2.get());
            yes(Collections.frequency(results,CommitIndex.Result.INSERTED)==1&&Collections.frequency(results,CommitIndex.Result.DUPLICATE)==1,"one in-memory concurrent insert");
        } finally {pool.shutdownNow();}
        System.out.println("TOTAL "+ok+" PASS; no audio bodies, firmware, Android, network or filesystem SAF used.");
    }
}
