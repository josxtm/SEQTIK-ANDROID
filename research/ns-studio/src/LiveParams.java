// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;

/** Only the Output owner drains; UI publishes coalesced latest values. */
final class LiveParams {
    record Change(int lane,int param,int value,long serial){}
    interface Sink { boolean apply(Change c); }
    interface Receipt { void complete(Change c,boolean accepted); }
    private final LinkedHashMap<Integer,Change> pending=new LinkedHashMap<>();
    private boolean closed;
    private long serial;
    synchronized Change offer(int lane,int param,int value){
        return offer(lane,param,value,-1);
    }
    synchronized Change offer(int lane,int param,int value,int instrument){
        if(closed||lane<0||lane>=CoreLimits.TRACKS||param<0||param>=FmxManifest.count(instrument)||!(Dsp008Catalog.candidate(instrument)?Dsp008Catalog.valid(instrument,param,value):value>=0&&value<=127))return null;
        Change c=new Change(lane,param,value,++serial);
        pending.put(lane*35+param,c);
        return c;
    }
    void drain(Sink sink,Receipt receipt){
        List<Change> batch;
        synchronized(this){
            if(closed||pending.isEmpty())return;
            batch=new ArrayList<>(pending.values());pending.clear();
        }
        for(Change c:batch)receipt.complete(c,sink.apply(c));
    }
    synchronized void close(){closed=true;pending.clear();}
    static boolean supports(int engine,int p){
        if(Dsp008Catalog.candidateEngine(engine))return Dsp008Catalog.param(engine*256,p)!=null;
        if(p==12||p>=13&&p<=15)return true;
        if(p==9)return engine!=10;
        return switch(engine){case 0 -> p==4||p==5;case 6 -> p==5||p==6;
            case 11 -> p==2||p==3;case 10 -> p==3;default -> false;};
    }
}
