// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/** Immutable UI-prepared score revisions. Stable gate IDs across revisions,
 * never reused within a playback session. Time and physical route stay fixed. */
final class LiveScore {
    record Key(int lane,int pitch,long onset,int ordinal){}
    record Gate(Sampler.Event on,Sampler.Event off){}
    record Snapshot(List<Sampler.Event> events,Map<Integer,Gate> gates,long period,int bars){
        Snapshot {events=List.copyOf(events);gates=Map.copyOf(gates);Plan.req(period>=128&&period%128==0,"Periodo inválido");}
    }
    static final class Builder {
        private Map<Key,Integer> ids=Map.of(); private int serial;
        Snapshot prepare(List<Sampler.Event> events,long period,int bars){
            Plan.req(events.size()<=CoreLimits.PLAYBACK_EDGES&&bars>=0&&bars<=CoreLimits.BARS,"Revisión fuera de límites");
            long previous=-1;
            Map<Key,Integer> next=new HashMap<>();Map<Key,Integer> counts=new HashMap<>();
            Map<Long,Sampler.Event> held=new HashMap<>();Map<Integer,Gate> gates=new HashMap<>();ArrayList<Sampler.Event> result=new ArrayList<>();
            for(Sampler.Event e:events){
                Plan.req(e.frame()>=previous&&e.frame()>=0&&e.frame()<=period&&e.frame()%128==0&&e.owner()>0,"Evento fuera de revisión");previous=e.frame();
                long key=((long)e.owner()<<14)|((long)e.lane()<<7)|e.pitch();
                if(e.velocity()>0){
                    Key base=new Key(e.lane(),e.pitch(),e.frame(),0);
                    Key k=new Key(e.lane(),e.pitch(),e.frame(),counts.merge(base,1,Integer::sum));
                    Integer old=ids.get(k);int id=old==null?++serial:old;
                    Plan.req(id>0&&held.put(key,new Sampler.Event(e.frame(),id,e.lane(),e.channel(),e.pitch(),e.velocity(),1))==null,"Puerta repetida");
                    next.put(k,id);result.add(held.get(key));
                }else{
                    Sampler.Event on=held.remove(key);Plan.req(on!=null,"Cierre sin nota");
                    Sampler.Event off=new Sampler.Event(e.frame(),on.owner(),e.lane(),e.channel(),e.pitch(),0,1);
                    gates.put(on.owner(),new Gate(on,off));result.add(off);
                }
            }
            Plan.req(held.isEmpty(),"Notas sin cierre");ids=Map.copyOf(next);return new Snapshot(result,gates,period,bars);
        }
    }
    final AtomicReference<Snapshot> inbox=new AtomicReference<>();
}
