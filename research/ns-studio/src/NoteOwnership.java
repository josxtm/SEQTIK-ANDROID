// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.util.*;
import java.util.function.IntFunction;

/** F08/F00B ownership model bound to the existing native/PCM routes.
 * Only Output.owner may mutate this ledger. A contact, score note and
 * physical token are deliberately separate identities. No DSP code. */
final class NoteOwnership {
    enum Source { SCORE, CONTACT, MIDI, PREVIEW }
    enum Kind { NATIVE, DSP008, PCM, UNAVAILABLE }
    record Key(long generation,Source source,int event,int pitch) {}
    record Route(int lane,int channel,int pitch,Kind kind) {}
    record Admission(Key key,Route route,int velocity,long frame) {}
    record Physical(int token,Set<Key> owners) {}
    private final Map<Key,Route> logical=new LinkedHashMap<>();
    private final Map<Route,Physical> physical=new LinkedHashMap<>();
    private final IntFunction<Kind> classifier;
    private final java.util.function.IntUnaryOperator capacity;
    private final java.util.function.IntPredicate oneShot;
    private static final int OWNER_LIMIT=4096, NATIVE_LIMIT=8, PCM_LIMIT=24;
    private int token;
    boolean fault;
    long unknown,rejected,sharedScoreAttacks;
    NoteOwnership(IntFunction<Kind> classifier){this(classifier,lane->8);}
    NoteOwnership(IntFunction<Kind> classifier,java.util.function.IntUnaryOperator capacity){this(classifier,capacity,i->false);}
    NoteOwnership(IntFunction<Kind> classifier,java.util.function.IntUnaryOperator capacity,java.util.function.IntPredicate oneShot){this.classifier=Objects.requireNonNull(classifier);this.capacity=Objects.requireNonNull(capacity);this.oneShot=Objects.requireNonNull(oneShot);}
    int ownerCount(){return logical.size();}
    int routeCount(){return physical.size();}
    int refs(int lane,int pitch){return physical.entrySet().stream().filter(e->e.getKey().lane()==lane&&e.getKey().pitch()==pitch).mapToInt(e->e.getValue().owners().size()).sum();}
    Admission admission(long generation,Source source,Sampler.Event e){
        return new Admission(new Key(generation,source,e.owner(),e.pitch()),
            new Route(e.lane(),e.channel(),e.pitch(),classifier.apply(e.lane())),e.velocity(),e.frame());
    }
    private static Sampler.Event edge(Route r,int token,int velocity,long frame){
        return new Sampler.Event(frame,token,r.lane(),r.channel(),r.pitch(),velocity,1);
    }
    /** Check the complete group before any output; tails/engine allocation
     * remain the original backend's responsibility, not inferred voices. */
    boolean onGroup(List<Admission> group,Live.Sink sink){
        if(fault)return false;
        if(group.isEmpty())return true;
        Set<Key> fresh=new HashSet<>();Set<Route> routes=new HashSet<>(physical.keySet());
        for(Admission a:group){
            if(a.key().generation()<=0||a.key().event()<=0||a.key().pitch()<0||a.key().pitch()>127||a.key().pitch()==0&&a.route().kind()!=Kind.PCM||
                a.route().pitch()!=a.key().pitch()||a.route().channel()!=a.route().lane()+1||a.route().kind()==Kind.UNAVAILABLE||
                a.velocity()<1||a.velocity()>127||logical.containsKey(a.key())||!fresh.add(a.key())){
                rejected++;return false;
            }
            routes.add(a.route());
        }
        long nat=routes.stream().filter(r->r.kind()==Kind.NATIVE).count(),pcm=routes.stream().filter(r->r.kind()==Kind.PCM).count();
        int[] extra=new int[CoreLimits.TRACKS];for(Route r:routes)if(r.kind()==Kind.DSP008){if(r.lane()<0||r.lane()>=CoreLimits.TRACKS||++extra[r.lane()]>capacity.applyAsInt(r.lane())){rejected++;return false;}}
        if(Arrays.stream(extra).filter(n->n>0).count()>Dsp008Bus.MAX){rejected++;return false;}
        if(logical.size()+fresh.size()>OWNER_LIMIT||nat>NATIVE_LIMIT||pcm>PCM_LIMIT||token>Integer.MAX_VALUE-group.size()){rejected++;return false;}
        try{
            for(Admission a:group){
                Physical p=physical.get(a.route());
                if(p==null){
                    p=new Physical(++token,new HashSet<>());
                    // Record even the attempted route before invoking the sink.
                    physical.put(a.route(),p);p.owners().add(a.key());logical.put(a.key(),a.route());
                    sink.send(edge(a.route(),p.token(),a.velocity(),a.frame()));
                }else{p.owners().add(a.key());logical.put(a.key(),a.route());if(oneShot.test(a.route().lane()))sink.send(edge(a.route(),p.token(),a.velocity(),a.frame()));else if(a.key().source()==Source.SCORE)sharedScoreAttacks++;}
            }
            return true;
        }catch(RuntimeException e){fail(sink,e);throw e;}
    }
    void off(Key key,int lane,int channel,long frame,Live.Sink sink){
        Route r=logical.get(key);if(r!=null&&(r.lane()!=lane||r.channel()!=channel)){unknown++;return;}
        off(key,frame,sink);
    }
    private void off(Key key,long frame,Live.Sink sink){
        if(fault)return;
        Route route=logical.get(key);if(route==null){unknown++;return;}
        Physical p=physical.get(route);
        try{
            if(p.owners().size()==1){sink.send(edge(route,p.token(),0,frame));physical.remove(route);}
            else p.owners().remove(key);
            logical.remove(key);
        }catch(RuntimeException e){fail(sink,e);throw e;}
    }
    // A scheduled attack must not be masked by a short composition preview.
    // Contacts/MIDI remain independently owned; never cut a held key just
    // because a score uses the same physical route.
    void releasePreviewFor(List<Admission> score,Live.Sink sink){
        Set<Route> wanted=new HashSet<>();for(Admission a:score)wanted.add(a.route());
        for(var e:new ArrayList<>(logical.entrySet()))if(e.getKey().source()==Source.PREVIEW&&wanted.contains(e.getValue()))off(e.getKey(),0,sink);
    }
    void releaseSource(Source src,Live.Sink sink){
        for(Key k:new ArrayList<>(logical.keySet()))if(k.source()==src)off(k,0,sink);
    }
    void releaseAll(Live.Sink sink){
        if(fault)return;
        try{
            for(var e:new ArrayList<>(physical.entrySet()))sink.send(edge(e.getKey(),e.getValue().token(),0,0));
            physical.clear();logical.clear();
        }catch(RuntimeException e){fail(sink,e);throw e;}
    }
    /** Physical IO is not transactional. Try every off including failed ON,
     * then backend panic even if individual releases fail; never resume fault. */
    void fail(Live.Sink sink,RuntimeException cause){
        if(fault)return;
        fault=true;
        for(var e:new ArrayList<>(physical.entrySet()))try{sink.send(edge(e.getKey(),e.getValue().token(),0,0));}catch(RuntimeException x){if(x!=cause)cause.addSuppressed(x);}
        try{sink.panic();}catch(RuntimeException x){if(x!=cause)cause.addSuppressed(x);}
        physical.clear();logical.clear();
    }
}
