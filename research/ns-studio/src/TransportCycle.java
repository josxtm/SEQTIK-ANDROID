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
    final List<Sampler.Event> events;
    final long period;
    long frame,written;
    int cursor;
    final ArrayDeque<Long> epochs=new ArrayDeque<>();
    private long anchor;
    TransportCycle(List<Sampler.Event> events,long period){
        Plan.req(period>0&&period%BLOCK==0&&!events.isEmpty(),"Transporte vacío");
        this.events=List.copyOf(events);this.period=period;
        Plan.req(events.get(events.size()-1).frame()<=period,"Evento fuera del límite");
    }
    void restart(Runnable release){
        release.run();
        frame=0;cursor=0;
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
        if(cursor>start)send.accept(events.subList(start,cursor));
    }
    void blockWritten(){frame+=BLOCK;written+=BLOCK;}
    long position(long playbackHead){
        while(!epochs.isEmpty()&&epochs.peekFirst()<=playbackHead)anchor=epochs.removeFirst();
        return Math.max(0,Math.min(period,playbackHead-anchor));
    }
}
