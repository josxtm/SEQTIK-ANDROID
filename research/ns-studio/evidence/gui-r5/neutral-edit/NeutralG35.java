package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
final class NeutralG35 {
    static int checks=0;
    static void ok(boolean b){if(!b)throw new AssertionError("Control "+(checks+1));checks++;}
    static Note note(int at,int len,int v,Integer... k){return new Note(at,len,v,List.of(k));}
    static void rejects(Runnable r){boolean done=false;try{r.run();}catch(IllegalArgumentException ex){done=true;}ok(done);}
    public static void main(String[] args)throws Exception {
        Studio s=new Studio();Edit e=new Edit(s);
        s.track().notes=new ArrayList<>(List.of(note(100,180,70,60),note(520,300,91,64),note(1800,240,83,67)));
        e.selectRectangle(Set.of(0,1),false);ok(e.selected.equals(Set.of(0,1)));
        var delta=e.boundedDelta(480,2,0,100,240);
        ok(delta.equals(new Edit.Delta(380,2)));
        e.commit(e.shifted(delta,0));
        ok(e.notes().get(0).equals(note(480,180,70,62)));
        ok(e.notes().get(1).equals(note(900,300,91,66)));
        ok(e.notes().get(2).equals(note(1800,240,83,67)));
        ok(s.transactions==1);
        e.copy();e.paste(2400);ok(e.notes().size()==5);ok(s.transactions==2);
        e.duplicate(240);ok(e.notes().size()==7);ok(s.transactions==3);
        e.duration(120);e.velocity(100);ok(s.transactions==5);
        e.cut();ok(e.clip.size()==2);ok(e.notes().size()==5);ok(s.transactions==6);
        e.paste(8000);ok(s.transactions==7);e.remove();ok(s.transactions==8);
        s.track().notes=new ArrayList<>(List.of(note(0,120,75,60),note(480,120,80,62),note(960,240,90,60)));
        e.restore(Set.of(0,1));var prior=new ArrayList<>(e.notes());
        rejects(()->e.shifted(new Edit.Delta(960,0),0));ok(e.notes().equals(prior));ok(s.transactions==8);
        e.copy();s.lane=1;
        boolean denied=false;try{e.paste(0);}catch(IllegalArgumentException ex){denied=true;}ok(denied);ok(e.notes().isEmpty());
        e.paste(0,true);ok(e.notes().size()==2);ok(s.tracks[0].notes.equals(prior));
        s.track().notes=new ArrayList<>(List.of(note(0,120,60,1),note(Edit.END-120,120,110,127)));e.selectAll();
        ok(e.boundedDelta(240,3,0,0,240).equals(new Edit.Delta(0,0)));
        ok(e.boundedDelta(-240,-3,0,0,240).equals(new Edit.Delta(0,0)));
        try{e.duration(240);throw new AssertionError();}catch(IllegalArgumentException ex){checks++;}
        ok(e.notes().get(1).length()==120);
        System.out.println("G35 Edit neutral stub controls: "+checks+"/"+checks+" PASS; no Android runtime or audio");
    }
}
