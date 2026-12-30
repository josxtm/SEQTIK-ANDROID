// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntFunction;

/** Bounded UI inbox; one owner thread dispatches whole groups. */
final class Live {
    record Gate(int token,int lane,List<Integer> pitches,int velocity,int blocks){}
    interface Sink {void send(Sampler.Event e);default void panic(){}}
    private static final AtomicInteger CONTACT_IDS=new AtomicInteger(100000);
    private static final AtomicLong GENERATIONS=new AtomicLong();
    private static long nextGeneration(){long g=GENERATIONS.incrementAndGet();if(g<=0)throw new IllegalStateException("Generación agotada");return g;}
    final ArrayBlockingQueue<Gate> incoming=new ArrayBlockingQueue<>(128);
    final Gate[] active=new Gate[32];
    final long[] since=new long[32],until=new long[32];
    private final Set<Integer> reserved=new HashSet<>(),closing=new HashSet<>();
    private final NoteOwnership ledger;
    private long generation=nextGeneration();
    long count;
    volatile boolean panic,closed;
    final AtomicLong rejected=new AtomicLong();
    Live(){this(i->NoteOwnership.Kind.PCM);}
    Live(IntFunction<NoteOwnership.Kind> classifier){ledger=new NoteOwnership(classifier);}
    Live(IntFunction<NoteOwnership.Kind> classifier,java.util.function.IntUnaryOperator capacity){ledger=new NoteOwnership(classifier,capacity);}
    synchronized int press(int lane,List<Integer> notes,int v,int blocks){
        if(closed||panic||lane<0||lane>=16||notes==null||notes.isEmpty()||notes.size()>16||v<1||v>127||blocks<1||blocks>5200||
            notes.stream().anyMatch(k->k==null||k<0||k>127)||new HashSet<>(notes).size()!=notes.size()||reserved.size()>=active.length){
            rejected.incrementAndGet();return 0;
        }
        int id=CONTACT_IDS.updateAndGet(x->x==Integer.MAX_VALUE?x:x+1);
        // Never wrap a contact token into another generation.
        if(id==Integer.MAX_VALUE){panic=true;rejected.incrementAndGet();return 0;}
        if(!incoming.offer(new Gate(id,lane,List.copyOf(notes),v,blocks))){panic=true;rejected.incrementAndGet();return 0;}
        reserved.add(id);return id;
    }
    synchronized void up(int token){
        if(closed||!reserved.contains(token)||!closing.add(token))return;
        if(!incoming.offer(new Gate(token,0,null,0,0)))panic=true;
    }
    synchronized void cancel(int token){
        if(closed||!reserved.contains(token))return;
        if(!incoming.offer(new Gate(token,0,null,0,-1)))panic=true;
        closing.add(token);
    }
    synchronized boolean hasContact(int token){return reserved.contains(token);}
    private synchronized void retire(int token){reserved.remove(token);closing.remove(token);}
    private synchronized void clearInbox(){incoming.clear();reserved.clear();closing.clear();}
    void requestPanic(){panic=true;}
    void checkPanic(Sink sink){
        if(closed&&!panic&&!ledger.fault)throw new IllegalStateException("Transporte cerrado");
        if(panic||ledger.fault){
            closed=true;clearInbox();Arrays.fill(active,null);
            IllegalStateException e=new IllegalStateException("Panic · transporte cerrado");
            ledger.fail(sink,e);throw e;
        }
    }
    private List<NoteOwnership.Admission> group(Gate g){
        ArrayList<NoteOwnership.Admission> a=new ArrayList<>(g.pitches.size());
        for(int k:g.pitches)a.add(ledger.admission(generation,NoteOwnership.Source.CONTACT,new Sampler.Event(0,g.token,g.lane,g.lane+1,k,g.velocity,1)));
        return a;
    }
    private void off(Gate g,Sink sink){
        for(int k:g.pitches)ledger.off(new NoteOwnership.Key(generation,NoteOwnership.Source.CONTACT,g.token,k),g.lane,g.lane+1,0,sink);
        retire(g.token);
    }
    /** Compatibility entry point; actual score adapter calls scoreBlock. */
    void route(Sampler.Event e,Sink sink){scoreBlock(List.of(e),sink);}
    void scoreBlock(List<Sampler.Event> events,Sink sink){
        sourceBlock(events,sink,NoteOwnership.Source.SCORE);
    }
    void restartScore(Sink sink){ledger.releaseSource(NoteOwnership.Source.SCORE,sink);}
    void endPreview(Sink sink){ledger.releaseSource(NoteOwnership.Source.PREVIEW,sink);}
    boolean previewBlock(List<Sampler.Event> events,Sink sink){
        checkPanic(sink);ArrayList<NoteOwnership.Admission> next=new ArrayList<>();
        for(var e:events){
            if(e.velocity()==0)ledger.off(new NoteOwnership.Key(generation,NoteOwnership.Source.PREVIEW,e.owner(),e.pitch()),e.lane(),e.channel(),e.frame(),sink);
            else next.add(ledger.admission(generation,NoteOwnership.Source.PREVIEW,e));
        }
        if(!ledger.onGroup(next,sink)){endPreview(sink);return false;}return true;
    }
    private long midiLease;
    long midiGeneration(){return generation;}
    void attachMidi(long lease){if(lease<=0||midiLease!=0||closed||panic)throw new IllegalStateException("MIDI ocupado o transporte cerrado");midiLease=lease;}
    void detachMidi(long lease,Sink sink){if(midiLease!=lease)return;try{ledger.releaseSource(NoteOwnership.Source.MIDI,sink);}finally{midiLease=0;}}
    void midiBlock(long lease,List<Sampler.Event> events,Sink sink){if(midiLease!=lease||lease<=0)throw new IllegalStateException("MIDI obsoleto");sourceBlock(events,sink,NoteOwnership.Source.MIDI);}
    private void sourceBlock(List<Sampler.Event> events,Sink sink,NoteOwnership.Source source){
        checkPanic(sink);
        ArrayList<NoteOwnership.Admission> on=new ArrayList<>();
        for(Sampler.Event e:events){
            if(e.owner()<0){if(source!=NoteOwnership.Source.SCORE)throw new IllegalArgumentException("Automatización MIDI no admitida");sink.send(e);continue;}
            if(e.velocity()==0)ledger.off(new NoteOwnership.Key(generation,source,e.owner(),e.pitch()),e.lane(),e.channel(),e.frame(),sink);
            else on.add(ledger.admission(generation,source,e));
        }
        if(source==NoteOwnership.Source.SCORE)ledger.releasePreviewFor(on,sink);
        boolean admitted=ledger.onGroup(on,sink);
        if(!admitted&&source==NoteOwnership.Source.SCORE){endPreview(sink);admitted=ledger.onGroup(on,sink);
            if(!admitted&&ledger.ownerCount()>0){flush(sink);admitted=ledger.onGroup(on,sink);}}
        if(!admitted){
            IllegalStateException e=new IllegalStateException("Bloque de notas supera recursos; transporte cerrado");
            closed=true;clearInbox();Arrays.fill(active,null);ledger.fail(sink,e);throw e;
        }
    }
    /** Pause releases only live contacts. Score state stays held while the
     * AudioTrack and render clock are suspended, allowing exact resume. */
    void flush(Sink sink){
        clearInbox();Arrays.fill(active,null);ledger.releaseSource(NoteOwnership.Source.CONTACT,sink);
    }
    void releaseAll(Sink sink){
        clearInbox();Arrays.fill(active,null);ledger.releaseAll(sink);generation=nextGeneration();
    }
    void finish(Sink sink){closed=true;releaseAll(sink);}
    int routes(){return ledger.routeCount();}
    int logicalOwners(){return ledger.ownerCount();}
    long rejectedCount(){return rejected.get()+ledger.rejected;}
    long sharedScoreAttacks(){return ledger.sharedScoreAttacks;}
    boolean faulted(){return ledger.fault;}
    int references(int lane,int pitch){return ledger.refs(lane,pitch);}
    boolean pump(Sink sink){
        checkPanic(sink);count++;
        Gate g;
        while((g=incoming.poll())!=null){
            checkPanic(sink);
            if(g.velocity==0){
                for(int i=0;i<active.length;i++)if(active[i]!=null&&active[i].token==g.token)
                    until[i]=g.blocks<0?count:Math.max(since[i]+(active[i].blocks==5200?1:36),count);
            }else{
                int i=0;while(i<active.length&&active[i]!=null)i++;
                if(i==active.length){retire(g.token);rejected.incrementAndGet();continue;}
                if(!ledger.onGroup(group(g),sink)){retire(g.token);continue;}
                active[i]=g;since[i]=count;until[i]=count+g.blocks;
            }
        }
        boolean held=false;
        for(int i=0;i<active.length;i++)if(active[i]!=null){
            if(count>=until[i]){off(active[i],sink);active[i]=null;}
            else held=true;
        }
        return held;
    }
}
