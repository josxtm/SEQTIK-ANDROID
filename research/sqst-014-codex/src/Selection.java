package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Only observed, executable states can be offered. Never derive MIDI addresses from list order. */
final class Selection {
    final Map<String,Recipe> available=new LinkedHashMap<>();
    final Set<String> chosen=new LinkedHashSet<>();
    void reset(){available.clear();chosen.clear();}
    void add(Recipe r){available.put(r.key(),r);}
    void toggle(String key,boolean checked){
        req(available.containsKey(key),"Estado sin acreditar");
        if(checked)chosen.add(key);else chosen.remove(key);
    }
    void all(boolean checked){
        chosen.clear();if(checked)chosen.addAll(available.keySet());
    }
    List<Recipe> jobs(Set<String> verified){
        List<Recipe> jobs=new ArrayList<>();
        for(String key:chosen)if(!Policy.exists(available.get(key),verified))jobs.add(available.get(key));
        return jobs;
    }
    // Rebuild a bounded pilot queue from the catalog order and verified library seals.
    // Consuming it is subject to the same release gate as the per-note batch.
    Deque<Recipe> sequence(Set<String> verified){
        Deque<Recipe> pending=new ArrayDeque<>();
        for(Recipe r:available.values())if(chosen.contains(r.key())&&!Policy.exists(r,verified)){
            req(Profiles.usb(r)&&pending.size()<71,"Plan fuera del catálogo");
            Policy.pilot(r,false);
            pending.addLast(r);
        }
        return pending;
    }
    static String state(int done,int total){
        return done==0?"Pendiente":done<total?"Parcial · "+done+"/"+total:"Extraído";
    }
    static int percent(int done,int total){return total==0?0:100*done/total;}
}
