// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;

/** TIK edits commit once at pointer-up. No rounding of untouched edges. */
final class Edit {
    static final int END=32*3840;
    static final String[] NAMES={"C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B"};
    static String name(int key){return NAMES[key%12]+(key/12-1);}
    static final String[] CHORD={"Nota","Mayor","Menor","7","Maj7","m7","Sus2","Sus4","Dim","Dim7"};
    static final int[][] SHAPES={{0},{0,4,7},{0,3,7},{0,4,7,10},{0,4,7,11},{0,3,7,10},{0,2,7},{0,5,7},{0,3,6},{0,3,6,9}};
    // Felucca 1.8.4 eng_drum.c DRUM_LANE_NOTE, DK_SWAP and DK_PLAYS.
    static final int[] DRUM={36,38,39,42,46,45,37,56};
    static String drumName(Track t,int i){
        int kit=t.params[0];
        if(kit==Track.DEFAULT)kit=(t.id&255)==0?0:8+(t.id&255);
        int swaps=switch(kit){case 1,6->1;case 2,5,9->4;case 3,8->6;case 11->3;default->0;};
        return switch(i){
            case 0->"Kick";case 1->"Snare";case 2->"Clap";case 3->"Hat CL";case 4->"Hat OP";
            case 5->(swaps&1)==0?"Tom":"Conga";case 6->(swaps&2)==0?"Rim":"Clave";
            default->(swaps&4)==0?"Bell":"Cym";
        };
    }
    static List<Integer> chord(int root,int shape){
        List<Integer> keys=new ArrayList<>();
        for(int i:SHAPES[shape]){req(root+i<=127&&root>0,"Acorde fuera del teclado");keys.add(root+i);}
        return keys;
    }
    static int clamp(int n,int a,int b){return Math.max(a,Math.min(n,b));}
    static Note shift(Note n,int dt,int dy,int edge){
        int at=n.start(),len=n.length();
        if(edge<0){at+=dt;len-=dt;}else if(edge>0)len+=dt;else at+=dt;
        req(at>=0&&len>=30&&at+len<=END,"Fuera de la cuadrícula");
        List<Integer> pitches=new ArrayList<>();
        for(int k:n.pitches()){
            int moved=k+(edge==0?dy:0);req(moved>0&&moved<128,"Nota fuera del teclado");pitches.add(moved);
        }
        return new Note(at,len,n.velocity(),pitches);
    }
    static void validate(List<Note> notes){
        Map<Integer,TreeMap<Integer,Integer>> spans=new HashMap<>();
        for(Note n:notes)for(int k:n.pitches()){
            req(n.start()>=0&&n.length()>=1&&n.start()+n.length()<=END,"Fin de proyecto");
            var map=spans.computeIfAbsent(k,x->new TreeMap<>());
            var left=map.floorEntry(n.start());var right=map.ceilingKey(n.start());
            req((left==null||left.getValue()<=n.start())&&(right==null||n.start()+n.length()<=right),"Nota solapada · "+name(k));
            map.put(n.start(),n.start()+n.length());
        }
    }
    final Studio s;
    final TreeSet<Integer> selected=new TreeSet<>();
    List<Note> clip=new ArrayList<>();
    Edit(Studio s){this.s=s;}
    List<Note> notes(){return s.track().notes;}
    void clear(){selected.clear();s.index=-1;}
    void select(int i,boolean multi){
        if(!multi)clear();
        if(i>=0&&!selected.add(i)&&multi)selected.remove(i);
        s.index=selected.isEmpty()?-1:selected.first();
    }
    void commit(List<Note> next)throws Exception{
        if(next.equals(notes()))return;
        validate(next);s.remember();s.track().notes=next;
    }
    void add(Note n)throws Exception{
        List<Note> next=new ArrayList<>(notes());next.add(n);commit(next);select(next.size()-1,false);
    }
    void quantize()throws Exception{
        req(!selected.isEmpty(),"Selecciona las notas para cuantizar");
        List<Note> next=new ArrayList<>(notes());
        for(int i:selected){
            Note n=notes().get(i);
            int at=Math.round(n.start()/(float)s.step)*s.step;
            next.set(i,shift(n,at-n.start(),0,0));
        }
        commit(next);
    }
    void velocity(int v)throws Exception{
        List<Note> next=new ArrayList<>(notes());
        for(int i:selected){Note n=next.get(i);next.set(i,new Note(n.start(),n.length(),v,n.pitches()));}
        commit(next);
    }
    void remove()throws Exception{
        req(!selected.isEmpty(),"Selecciona notas");List<Note> next=new ArrayList<>(notes());
        for(int i:selected.descendingSet())next.remove(i);commit(next);clear();
    }
    void copy(){
        req(!selected.isEmpty(),"Selecciona notas");clip=new ArrayList<>();
        for(int i:selected)clip.add(notes().get(i));
    }
    void paste(int at)throws Exception{
        req(!clip.isEmpty(),"Copia primero");
        int first=clip.stream().mapToInt(Note::start).min().getAsInt(),n=notes().size();
        List<Note> next=new ArrayList<>(notes());
        for(Note v:clip)next.add(shift(v,at-first,0,0));
        commit(next);clear();for(int i=n;i<next.size();i++)selected.add(i);s.index=n;
    }
    void split(int tick)throws Exception{
        List<Note> next=new ArrayList<>(notes());
        for(int i:selected){
            Note n=notes().get(i);int l=tick-n.start();
            if(l>=30&&l<=n.length()-30){
                next.set(i,new Note(n.start(),l,n.velocity(),n.pitches()));
                next.add(new Note(tick,n.length()-l,n.velocity(),n.pitches()));
            }
        }
        req(next.size()>notes().size(),"Corta dentro de la nota");commit(next);clear();
    }
}
