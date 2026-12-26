package org.mwave.seqtik.soundlab;

import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Rebuild the remaining work from verified markers, never from a saved cursor. */
final class Batch {
    // Release decision, independent of the manual listening confirmation.
    static boolean released(){return false;}
    static void authorize(){
        req(released(),"Extracción automática bloqueada · pendiente SQST-015");
    }
    static final int FILE_LIMIT=1024;
    record Plan(int first,int last,int step,String velocities,int lead,int gate,int tail){
        Plan {
            req(first>=0&&last<=127&&first<=last,"Rango MIDI 0–127 en orden ascendente");
            req(step>=1&&step<=127,"Intervalo 1–127 semitonos");
            req(lead>=200&&lead<=1000&&gate>=100&&gate<=4000&&tail>=200&&tail<=8000,
                "Preparación 200–1000 · nota 100–4000 · liberación 200–8000 ms");
            req(velocities.length()<=512,"Lista demasiado larga");
            TreeSet<Integer> vs=new TreeSet<>();
            for(String s:velocities.trim().split("[, ]+")){
                int v=Integer.parseInt(s);
                req(v>=1&&v<=127,"Velocidades MIDI 1–127");
                vs.add(v);
            }
            req(!vs.isEmpty(),"Faltan velocidades");
            StringJoiner joined=new StringJoiner(",");
            for(int v:vs)joined.add(Integer.toString(v));
            velocities=joined.toString();
        }
        String encode(){return first+"/"+last+"/"+step+"/"+velocities+"/"+lead+"/"+gate+"/"+tail;}
        static Plan decode(String value){
            String[] p=value.split("/",-1);
            req(p.length==7,"Plan incompleto");
            return new Plan(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),p[3],
                Integer.parseInt(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]));
        }
        int count(){return ((last-first)/step+1)*velocities.split(",").length;}
        long reserve(int n){
            // Two WAVs with DMA margin, two bounded stamp files, metadata and SAF overhead.
            long frames=((lead+gate+tail)*44118L+999)/1000+16384;
            return n*(8*frames+2*2097152L+131072);
        }
        String estimate(int n){
            // Approximate 7x slowdown from PERF 011, two cold boots (3 s guest each).
            long minutes=(14L*n*(3000+lead+gate+tail)+59999)/60000;
            return count()+" muestras · "+n+" pendientes · "+2*n+" tomas · reservar "+
                ((reserve(n)+1048575)/1048576)+" MiB · ≈ "+minutes+" min sin E/S";
        }
    }
    final Plan plan;
    final Deque<Recipe> todo=new ArrayDeque<>();
    private boolean paused;
    Batch(Plan plan,Recipe preset,Set<String> verified){
        this.plan=plan;
        String[] speeds=plan.velocities.split(",");
        for(int note=plan.first;note<=plan.last;note+=plan.step)
            for(String speed:speeds){
                Recipe r=Policy.recipe(preset.initialFlashSha(),preset.presetWitnessSha(),preset.soundId(),
                    note,Integer.parseInt(speed),plan.gate,plan.lead,plan.tail);
                if(!verified.contains(r.key()))todo.addLast(r);
            }
    }
    String progress(){return (plan.count()-todo.size())+"/"+plan.count()+" verificadas";}
    void check(int files,int rejected,long free){
        req(rejected==0,"Biblioteca con marcadores rechazados");
        req(files+6L*todo.size()<=FILE_LIMIT,"Supera 1024 archivos · reduce la cola o cambia de carpeta");
        req(free>33554432L+plan.reserve(todo.size()),"Espacio insuficiente para la cola");
    }
    void pause(){paused=true;}
    Recipe next(){return paused?null:todo.peekFirst();}
    void committed(String key){
        req(!todo.isEmpty()&&todo.getFirst().key().equals(key),"Respuesta ajena a la cola");
        todo.removeFirst();
    }
}
