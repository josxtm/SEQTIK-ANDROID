// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;

/** Owner-thread timeline. The output head is mapped by actual written-frame
 * epochs; toggling LOOP never reinterprets the absolute AudioTrack counter. */
final class TransportCycle {
    static final int BLOCK=128;
    static final long TAIL=(2*44100L+BLOCK-1)/BLOCK*BLOCK;
    List<Sampler.Event> events;
    long period;
    long frame,written;
    int cursor;
    final ArrayDeque<Long> epochs=new ArrayDeque<>();
    private long anchor;
    long heardEpoch;
    private LiveScore.Snapshot revision;
    private final Sampler.Event[] sounding=new Sampler.Event[4096];
    private int soundingCount;
    private final java.util.ArrayList<Sampler.Event> dispatchBuffer=new java.util.ArrayList<>(4096);
    private int index(int owner){for(int i=0;i<soundingCount;i++)if(sounding[i].owner()==owner)return i;return -1;}
    private void removeAt(int i){sounding[i]=sounding[--soundingCount];sounding[soundingCount]=null;}
    private void clearSounding(){java.util.Arrays.fill(sounding,0,soundingCount,null);soundingCount=0;}
    void adoptInitial(LiveScore.Snapshot first){revision=first;}
    /** Only at an owner block boundary. Past attacks never replay. Stable
     * gates retain their physical token; deleted/shortened gates release. */
    void replace(LiveScore.Snapshot next,Consumer<List<Sampler.Event>> send){
        if(next==null||next==revision)return;
        dispatchBuffer.clear();
        for(int i=soundingCount-1;i>=0;i--){
            var on=sounding[i];var gate=next.gates().get(on.owner());
            if(gate==null||gate.off().frame()<=frame||gate.on().frame()>=frame){
                // Off is dispatched NOW at the boundary, not scheduled by
                // its old frame metadata. Reuse the precomputed immutable edge.
                dispatchBuffer.add(revision.gates().get(on.owner()).off());removeAt(i);
            }
        }
        if(!dispatchBuffer.isEmpty())send.accept(dispatchBuffer);dispatchBuffer.clear();
        revision=next;events=next.events();period=next.period();int lo=0,hi=events.size();while(lo<hi){int mid=(lo+hi)>>>1;if(events.get(mid).frame()<frame)lo=mid+1;else hi=mid;}cursor=lo;
    }
    TransportCycle(List<Sampler.Event> events,long period){
        Plan.req(period>0&&period%BLOCK==0&&!events.isEmpty(),"Transporte vacío");
        this.events=List.copyOf(events);this.period=period;
        Plan.req(events.get(events.size()-1).frame()<=period,"Evento fuera del límite");
    }
    void restart(Runnable release){
        release.run();
        frame=0;cursor=0;clearSounding();
        // Already queued blocks are still played in order. The new zero
        // belongs to the first block written after the restart.
        if(epochs.isEmpty()||epochs.peekLast()!=written)epochs.addLast(written);
    }
    boolean begin(boolean loop,boolean rewind,Consumer<Sampler.Event> send,Runnable release){
        return beginGroup(loop,rewind,group->group.forEach(send),release);
    }
    boolean beginGroup(boolean loop,boolean rewind,Consumer<List<Sampler.Event>> send,Runnable release){
        return beginGroup(loop,rewind,send,release,f->{});
    }
    boolean beginGroup(boolean loop,boolean rewind,Consumer<List<Sampler.Event>> send,Runnable release,java.util.function.LongConsumer before){
        if(rewind)restart(release);
        before.accept(frame);
        drain(send); // note offs at exact end before a new note on
        if(loop&&frame>=period){restart(release);before.accept(frame);drain(send);}
        return frame<period+TAIL;
    }
    private void drain(Consumer<List<Sampler.Event>> send){
        int start=cursor;
        while(cursor<events.size()&&events.get(cursor).frame()==frame)cursor++;
        if(cursor>start){
            if(revision==null){send.accept(events.subList(start,cursor));return;}
            dispatchBuffer.clear();
            for(int i=start;i<cursor;i++){
                var e=events.get(i);
                if(e.velocity()>0){Plan.req(soundingCount<sounding.length,"Puertas score agotadas");sounding[soundingCount++]=e;dispatchBuffer.add(e);}
                else{int k=index(e.owner());if(k>=0){removeAt(k);dispatchBuffer.add(e);}}
            }
            if(!dispatchBuffer.isEmpty())send.accept(dispatchBuffer);dispatchBuffer.clear();
        }
    }
    void blockWritten(){frame+=BLOCK;written+=BLOCK;}
    long position(long playbackHead){
        while(!epochs.isEmpty()&&epochs.peekFirst()<=playbackHead){anchor=epochs.removeFirst();heardEpoch++;}
        return Math.max(0,Math.min(period,playbackHead-anchor));
    }
}
