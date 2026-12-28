// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.qa;
import java.util.*;

/** F01B control-only preparation. No calls from production app, MIDI I/O,
 * sampler, JNI or audio. A future adapter must bind physical routes/limits. */
public final class OwnershipCandidate {
  public record NoteId(long generation,String source,long event,int pitch){}
  public record Route(String instance,int lane,int channel,int pitch){}
  public record Event(NoteId id,Route route,int velocity){}
  public enum Status{OK,UNKNOWN,STALE,REJECTED,FULL,FAULT}
  public interface Sink{
    void on(Route r,long token,int velocity)throws Exception;void off(Route r,long token)throws Exception;void panic()throws Exception;
  }
  private record Physical(long token,Set<NoteId> owners){}
  private final Map<NoteId,Route> logical=new LinkedHashMap<>();
  private final Map<Route,Physical> physical=new LinkedHashMap<>();
  private final Sink sink;private final int ownerLimit,routeLimit;private long generation,token;
  private boolean fault;
  public OwnershipCandidate(long generation,int ownerLimit,int routeLimit,Sink sink){
    if(generation<=0||ownerLimit<1||ownerLimit>4096||routeLimit<1||routeLimit>4096)throw new IllegalArgumentException();
    this.generation=generation;this.ownerLimit=ownerLimit;this.routeLimit=routeLimit;this.sink=Objects.requireNonNull(sink);
  }
  int ownerCount(){return logical.size();}int routeCount(){return physical.size();}
  private boolean valid(Event e){
    if(e==null||e.id==null||e.route==null)return false;
    var a=e.id;var r=e.route;
    return a.source!=null&&!a.source.isBlank()&&a.source.length()<=64&&a.event>=0&&a.pitch>=1&&a.pitch<=127&&a.pitch==r.pitch
        &&r.instance!=null&&!r.instance.isBlank()&&r.instance.length()<=64&&r.lane>=0&&r.lane<16&&r.channel>=1&&r.channel<=16&&e.velocity>=1&&e.velocity<=127;
  }
  /** Single owner thread only. Preflight all logical and physical slots.
   * If downstream ON fails after any dispatch, attempt complete panic instead
   * of incorrectly claiming transactional physical MIDI or rollback. */
  Status onGroup(List<Event> group){
    if(fault)return Status.FAULT;if(group==null||group.isEmpty()||group.size()>ownerLimit)return Status.FULL;
    Set<NoteId> fresh=new HashSet<>();Set<Route> routes=new HashSet<>(physical.keySet());
    for(Event e:group){
      if(!valid(e))return Status.REJECTED;if(e.id.generation!=generation)return Status.STALE;
      if(logical.containsKey(e.id)||!fresh.add(e.id))return Status.REJECTED;routes.add(e.route);
    }
    if(fresh.size()>ownerLimit-logical.size()||routes.size()>routeLimit||token>Long.MAX_VALUE-group.size())return Status.FULL;
    try{
      for(Event e:group){
        Physical p=physical.get(e.route);
        if(p==null){p=new Physical(++token,new HashSet<>());physical.put(e.route,p);p.owners.add(e.id);logical.put(e.id,e.route);sink.on(e.route,p.token,e.velocity);}
        else{p.owners.add(e.id);logical.put(e.id,e.route);}
      }return Status.OK;
    }catch(Exception ex){fail();return Status.FAULT;}
  }
  Status off(NoteId id){
    if(id==null)return Status.UNKNOWN;if(id.generation!=generation)return Status.STALE;if(fault)return Status.FAULT;
    Route r=logical.get(id);if(r==null)return Status.UNKNOWN;
    Physical p=physical.get(r);
    try{
      if(p.owners.size()==1){sink.off(r,p.token);physical.remove(r);}else p.owners.remove(id);
      logical.remove(id);return Status.OK;
    }catch(Exception e){fail();return Status.FAULT;}
  }
  void releaseSource(String source){for(NoteId id:new ArrayList<>(logical.keySet()))if(id.source.equals(source))off(id);}
  private boolean releaseAll(){
    boolean ok=true;for(var e:new ArrayList<>(physical.entrySet()))try{sink.off(e.getKey(),e.getValue().token);}catch(Exception x){ok=false;}
    try{sink.panic();}catch(Exception x){ok=false;}
    physical.clear();logical.clear();return ok;
  }
  private void fail(){fault=true;releaseAll();}
  boolean advance(long next){if(fault||next<=generation)return false;if(!releaseAll()){fault=true;return false;}generation=next;return true;}
  /** A monotonic external-clock controller model only; timeout detection and
   * coupling of loss -> owner release are separate admission/adapter work. */
  static final class Clock {
    private long tick;private boolean running,lost;
    long tick(){return tick;}boolean running(){return running;}
    void midi(int status){
      switch(status){
        case 0xfa -> {tick=0;lost=false;running=true;}
        case 0xfb -> {if(!lost)running=true;}
        case 0xfc -> running=false;
        case 0xf8 -> {if(running){if(tick>Long.MAX_VALUE-40)loss();else tick+=40;}}
        default -> {}
      }
    }
    void loss(){running=false;lost=true;}
  }
}
