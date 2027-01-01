// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;

/** TIK edits commit once at pointer-up. No rounding of untouched edges. */
final class Edit {
    static final int END=CoreLimits.END;
    static final String[] NAMES={"C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B"};
    static String name(int key){return NAMES[key%12]+(key/12-1);}
    static final String[] CHORD={"Nota","Mayor","Menor","7","Maj7","m7","Sus2","Sus4","Dim","Dim7"};
    static final int[][] SHAPES={{0},{0,4,7},{0,3,7},{0,4,7,10},{0,4,7,11},{0,3,7,10},{0,2,7},{0,5,7},{0,3,6},{0,3,6,9}};
    // Felucca 1.8.4 eng_drum.c DRUM_LANE_NOTE, DK_SWAP and DK_PLAYS.
    static final int[] DRUM={36,38,39,42,46,45,37,56};
    // Felucca 1.8.4 eng_drum.c DRUM_GM and DV_TYPE_LANE; aliases
    // display on the same row but retain their actual MIDI pitch.
    static final int[] FELUCCA_DRUM_LANES={
        0,0,6,1,2,1,5,3,5,3,5,4,5,5,7,5,7,7,
        7,3,7,7,7,6,7,5,5,5,5,5,5,5,7,7,3,3,
        6,6,3,3,6,6,6,5,5,7,7};
    // SLOOP 2.8 original dsp-lab-004/src/sloop.inc DS_LANES,
    // DS_MAP and ds_lane: exact MIDI -> lane, including alternate pitches.
    static final int[] SLOOP_PITCH={36,38,39,42,46,43,48,49,51,70,63,37,56,75,35,40};
    static final String[] SLOOP_NAME={"Kick","Snare","Clap","Hat CL","Hat OP","Tom LO","Tom HI","Crash","Ride","Shaker","Conga","Rim","Cowbell","Clave","Kick 2","Snare 2"};
    static final int[] SLOOP_MAP={14,0,11,1,2,15,5,3,5,3,5,4,6,6,7,6,8,7,8,9,7,12,7,9,8,10,10,10,10,10,6,6,12,12,9,9,13,13,9,9,13,13,13,10,10,8,8,9};
    static int drumCount(Track t){return t.id==Dsp008Catalog.DRUM*256?16:8;}
    static int drumPitch(Track t,int i){return (t.id==Dsp008Catalog.DRUM*256?SLOOP_PITCH:DRUM)[i];}
    static int drumRow(Track t,int pitch){
        if(pitch<0||pitch>127)return -1;
        if(FmxManifest.drum(t.id))return FmxManifest.route(pitch);
        if(t.id==Dsp008Catalog.DRUM*256)return pitch<35?0:pitch>=83?9:SLOOP_MAP[pitch-35];
        if(t.id>>8==10){
            int n=pitch>=35&&pitch<=81?pitch:36+(pitch+120-36)%12;
            return FELUCCA_DRUM_LANES[n-35];
        }
        return -1;
    }
    static String pitchLabel(Track t,int pitch){
        int row=t.pcm()?-1:drumRow(t,pitch);
        return "MIDI "+pitch+" · "+name(pitch)+(row>=0?" · "+drumName(t,row):"");
    }
    static String drumName(Track t,int i){
        if(FmxManifest.drum(t.id))return i>=0&&i<8?FmxManifest.SOUND[i]:"—";
        if(t.id==Dsp008Catalog.DRUM*256)return SLOOP_NAME[i];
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
        for(int i:SHAPES[shape]){req(root+i<=127&&root>=0,"Acorde fuera del teclado");keys.add(root+i);}
        return keys;
    }
    static int clamp(int n,int a,int b){return Math.max(a,Math.min(n,b));}
    static Note shift(Note n,int dt,int dy,int edge){
        int at=n.start(),len=n.length();
        if(edge<0){at+=dt;len-=dt;}else if(edge>0)len+=dt;else at+=dt;
        req(at>=0&&len>=(edge==0?1:30)&&(long)at+len<=END,"Fuera de la cuadrícula");
        List<Integer> pitches=new ArrayList<>();
        for(int k:n.pitches()){
            int moved=k+(edge==0?dy:0);req(moved>=0&&moved<128,"Nota fuera del teclado");pitches.add(moved);
        }
        return new Note(at,len,n.velocity(),pitches);
    }
    static void validateGeometry(Note n){
        req(n.pitches()!=null&&!n.pitches().isEmpty()&&n.pitches().size()<=16,"Acorde inválido");
        req(n.start()>=0&&n.length()>=1&&(long)n.start()+n.length()<=END,"Fin de proyecto");
        req(n.velocity()>=1&&n.velocity()<=127,"Nota o velocidad fuera de rango");long low=0,high=0;
        for(int p:n.pitches()){req(p>=0&&p<=127,"Nota o velocidad fuera de rango");long mask=1L<<(p&63);if(p<64){req((low&mask)==0,"Acorde inválido");low|=mask;}else{req((high&mask)==0,"Acorde inválido");high|=mask;}}
    }
    static void validate(List<Note> notes){
        int[] counts=new int[128];int total=0;for(Note n:notes){validateGeometry(n);for(int k:n.pitches()){counts[k]++;req(++total<=CoreLimits.PITCHES,"Máximo 1.000.000 de alturas de nota");}}
        long[][] spans=new long[128][];for(int k=0;k<128;k++)if(counts[k]>0)spans[k]=new long[counts[k]];Arrays.fill(counts,0);
        for(Note n:notes){long span=((long)n.start()<<32)|(n.start()+n.length()&0xffffffffL);for(int k:n.pitches())spans[k][counts[k]++]=span;}
        for(int k=0;k<128;k++)if(spans[k]!=null){Arrays.sort(spans[k]);int prior=-1;for(long span:spans[k]){int start=(int)(span>>>32);req(prior<=start,"Nota solapada · "+name(k));prior=(int)span;}}
    }
    final Studio s;
    final TreeSet<Integer> selected=new TreeSet<>();
    List<Note> clip=new ArrayList<>();
    int clipLane=-1,clipInstrument=-1;
    String clipFile="",clipTrackName="";
    int clipRoot=60;
    record Delta(int tick,int pitch){}
    // Selection belongs exclusively to the current track. Identity is by
    // immutable position in its note list; commits never reorder the list.
    void restore(Collection<Integer> indices){
        selected.clear();
        for(int i:indices)if(i>=0&&i<notes().size())selected.add(i);
        s.index=selected.isEmpty()?-1:selected.first();
    }
    void selectAll(){
        ArrayList<Integer> all=new ArrayList<>();
        for(int i=0;i<notes().size();i++)all.add(i);
        restore(all);
    }
    void selectRectangle(Collection<Integer> hit,boolean accumulate){
        TreeSet<Integer> set=new TreeSet<>();
        if(accumulate)set.addAll(selected);
        set.addAll(hit);restore(set);
    }
    /** A single bounded delta for the whole cohort. Snap is relative to the
        dragged anchor (not the starts of its neighbours). At project and MIDI
        limits the group stops together. Collisions are rejected atomically. */
    Delta boundedDelta(int requestedTick,int requestedPitch,int edge,int anchor,int quantum){
        req(!selected.isEmpty(),"Selecciona notas");
        req(edge==0||selected.size()==1,"Duración colectiva: usa Grupo");
        int lo=-END,hi=END,low=-127,high=127;
        for(int i:selected){
            Note n=notes().get(i);
            if(edge<0){lo=Math.max(lo,-n.start());hi=Math.min(hi,n.length()-30);}
            else if(edge>0){lo=Math.max(lo,30-n.length());hi=Math.min(hi,END-n.start()-n.length());}
            else {
                lo=Math.max(lo,-n.start());hi=Math.min(hi,END-n.start()-n.length());
                for(int k:n.pitches()){low=Math.max(low,-k);high=Math.min(high,127-k);}
            }
        }
        req(lo<=hi&&low<=high,"Grupo fuera de rango");
        int dt=clamp(requestedTick,lo,hi);
        if(quantum>0&&requestedTick!=0){
            int minGrid=-Math.floorDiv(-(anchor+lo),quantum),maxGrid=Math.floorDiv(anchor+hi,quantum);
            // No legal snapped target: preserve the entire group instead of
            // quantizing individual events or silently deforming intervals.
            req(minGrid<=maxGrid,"No hay destino Snap dentro del límite");
            int grid=clamp(Math.round((anchor+requestedTick)/(float)quantum),minGrid,maxGrid);
            dt=grid*quantum-anchor;
        }
        return new Delta(dt,edge==0?clamp(requestedPitch,low,high):0);
    }
    List<Note> shifted(Delta d,int edge){
        req(edge==0||selected.size()==1,"Duración colectiva: usa Grupo");
        ArrayList<Note> next=new ArrayList<>(notes());
        for(int i:selected)next.set(i,shift(next.get(i),d.tick,d.pitch,edge));
        if(s.overlap==Overlap.Mode.BLOCK)validate(next);
        return next;
    }
    void duration(int length)throws Exception{
        req(length>=1&&length<=END,"Duración fuera de rango");
        req(!selected.isEmpty(),"Selecciona notas");
        ArrayList<Note> next=new ArrayList<>(notes());
        for(int i:selected){
            Note n=next.get(i);next.set(i,new Note(n.start(),length,n.velocity(),n.pitches()));
        }
        commit(next);
    }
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
        s.editNotes(java.util.Map.of(s.lane,next));
    }
    void add(Note n)throws Exception{
        List<Note> next=new ArrayList<>(notes());next.add(n);commit(next);int at=notes().lastIndexOf(n);select(at,false);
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
        req(v>=1&&v<=127,"Velocidad fuera de rango");
        req(!selected.isEmpty(),"Selecciona notas");
        List<Note> next=new ArrayList<>(notes());
        for(int i:selected){Note n=next.get(i);next.set(i,new Note(n.start(),n.length(),v,n.pitches()));}
        commit(next);
    }
    void remove()throws Exception{
        req(!selected.isEmpty(),"Selecciona notas");List<Note> next=new ArrayList<>(notes());
        for(int i:selected.descendingSet())next.remove(i);commit(next);clear();
    }
    List<Note> snapshotSelection(){
        req(!selected.isEmpty(),"Selecciona notas");
        ArrayList<Note> values=new ArrayList<>();
        for(int i:selected){Note v=notes().get(i);values.add(new Note(v.start(),v.length(),v.velocity(),List.copyOf(v.pitches())));}
        return values;
    }
    void storeClip(List<Note> values){
        clip=new ArrayList<>(values);
        clipLane=s.lane;clipInstrument=s.track().id;clipRoot=s.track().root;clipFile=s.track().file;clipTrackName=s.track().name;
    }
    void copy(){storeClip(snapshotSelection());}
    void cut()throws Exception{
        List<Note> values=snapshotSelection();
        remove(); // single transaction; clipboard changes only after success
        storeClip(values);
    }
    boolean originalDestination(){
        return clipLane==s.lane&&clipInstrument==s.track().id&&clipRoot==s.track().root&&clipFile.equals(s.track().file);
    }
    void paste(int at)throws Exception{paste(at,false);}
    void paste(int at,boolean explicitDestination)throws Exception{
        req(!clip.isEmpty(),"Copia primero");
        // R4 permits copying to another lane. Keep this deliberate operation,
        // but require a visible confirmation before changing the association.
        req(originalDestination()||explicitDestination,"Confirma el nuevo destino de la copia");
        // The original drum engines map GM aliases. Display in the Piano Roll
        // or the corresponding Felucca drum row, retaining exact MIDI pitches.
        appendAt(clip,at);
    }
    private void appendAt(List<Note> values,int at)throws Exception{
        int first=values.stream().mapToInt(Note::start).min().getAsInt(),n=notes().size();
        ArrayList<Note> next=new ArrayList<>(notes());
        for(Note v:values)next.add(shift(v,at-first,0,0));
        commit(next);
        ArrayList<Integer> appended=new ArrayList<>();
        for(int i=n;i<next.size();i++)appended.add(i);
        if(notes().equals(next))restore(appended);else clear();
    }
    void duplicate(int quantum)throws Exception{
        List<Note> values=snapshotSelection();
        int at=values.stream().mapToInt(v->v.start()+v.length()).max().getAsInt();
        if(quantum>0)at=(at+quantum-1)/quantum*quantum;
        appendAt(values,at);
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
