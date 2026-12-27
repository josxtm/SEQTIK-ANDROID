// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.concurrent.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Short taps have a minimum gate. Each contact owns its own release. */
final class Live {
    record Gate(int token,int lane,List<Integer> pitches,int velocity,int blocks){}
    interface Sink {void send(Sampler.Event e);}
    final ArrayBlockingQueue<Gate> incoming=new ArrayBlockingQueue<>(128);
    final Gate[] active=new Gate[32];
    final int[] since=new int[32],until=new int[32];
    final int[][] refs=new int[16][128];
    final int[][] owners=new int[16][128];
    int serial=100000,count;
    volatile boolean panic;
    int press(int lane,List<Integer> notes,int v,int blocks){
        int id=++serial;
        if(!incoming.offer(new Gate(id,lane,notes,v,blocks)))panic=true;
        return id;
    }
    void up(int token){if(!incoming.offer(new Gate(token,0,null,0,0)))panic=true;}
    void route(Sampler.Event e,Sink sink){
        int l=e.lane(),k=e.pitch();
        if(e.velocity()!=0){
            if(refs[l][k]++==0){owners[l][k]=e.owner();sink.send(e);}
        }else{
            req(refs[l][k]>0,"Cierre sin pulsación");
            if(--refs[l][k]==0)sink.send(new Sampler.Event(e.frame(),owners[l][k],l,e.channel(),k,0,1));
        }
    }
    void fire(Gate g,int v,Sink sink){
        for(int k:g.pitches)route(new Sampler.Event(0,g.token,g.lane,g.lane+1,k,v,1),sink);
    }
    void flush(Sink sink){
        incoming.clear();
        for(int i=0;i<active.length;i++)if(active[i]!=null){
            fire(active[i],0,sink);active[i]=null;
        }
    }
    boolean pump(Sink sink){
        count++;
        if(panic){panic=false;flush(sink);}
        Gate g;
        while((g=incoming.poll())!=null){
            if(g.velocity==0){
                for(int i=0;i<active.length;i++)if(active[i]!=null&&active[i].token==g.token)
                    until[i]=Math.max(since[i]+36,count);
            }else{
                int i=0;while(i<active.length&&active[i]!=null)i++;
                req(i<active.length,"Límite de pulsaciones");
                active[i]=g;since[i]=count;until[i]=count+g.blocks;fire(g,g.velocity,sink);
            }
        }
        boolean held=false;
        for(int i=0;i<active.length;i++)if(active[i]!=null){
            if(count>=until[i]){fire(active[i],0,sink);active[i]=null;}
            else held=true;
        }
        return held;
    }
}
