// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.json.*;
import java.util.*;
import java.io.*;
import java.nio.*;
import java.security.*;

final class Plan {
    static final String DSP=Pin.DSP, R2="bb7d9a2a42db8a32f726fed177b53b077d834c491e997c6ccccbe5a26f54d143", NS006="7ccf0d4e7731528f6e6eda6a4197f8b00b26dfbfcbacbbf80f6a0566828e8cda";
    static void req(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
    static String sha(byte[] b)throws Exception{
        StringBuilder s=new StringBuilder();
        for(byte v:MessageDigest.getInstance("SHA-256").digest(b))s.append(String.format(Locale.ROOT,"%02x",v&255));
        return s.toString();
    }
    static byte[] read(InputStream source,int limit)throws IOException{
        try(InputStream in=source;ByteArrayOutputStream o=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];
            for(int n;(n=in.read(buf))!=-1;){req(o.size()+n<=limit,"Archivo demasiado grande");o.write(buf,0,n);}
            return o.toByteArray();
        }
    }
    static void wav(byte[] bytes){
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        req(bytes.length>=52&&bytes.length%4==0&&b.getInt(0)==0x46464952&&b.getInt(4)==bytes.length-8&&
            b.getInt(8)==0x45564157&&b.getInt(12)==0x20746d66&&b.getInt(16)==16&&b.getShort(20)==1&&
            b.getShort(22)==2&&b.getInt(24)==44100&&b.getInt(28)==176400&&b.getShort(32)==4&&
            b.getShort(34)==16&&b.getInt(36)==0x61746164&&b.getInt(40)==bytes.length-44,
            "Se requiere WAV PCM16 estéreo 44100 Hz · cabecera estándar de 44 bytes");
    }
    record Note(int start,int length,int velocity,List<Integer> pitches){}
    static class Track {
        String name,file="";
        SampleRange trim;
        int id,root=60,volume=100,pan=0;
        boolean mute,solo;
        int[] params;
        static final int DEFAULT=-999;
        List<Note> notes=new ArrayList<>();
        final NoteWindow window=new NoteWindow();
        private List<Note> durationSource=List.of();private int durationSize=-1,durationEnd;
        int maximumEnd(){if(durationSource!=notes||durationSize!=notes.size()){long end=0;for(Note n:notes)end=Math.max(end,(long)n.start+n.length);durationEnd=(int)Math.min(Integer.MAX_VALUE,end);durationSource=notes;durationSize=notes.size();}return durationEnd;}
        Track(String n,int i){name=n;id=i;FmxManifest.loadTrack(this);}
        boolean pcm(){return !file.isEmpty();}
    }
    int bpm=120,master=100;
    List<Automation.Point> automation=List.of();
    ClipArrangement arrangement;
    List<List<Note>> effectiveNotes(){return arrangement!=null&&arrangement.enabled?arrangement.project().notes():tracks.stream().map(t->t.notes).toList();}
    Plan materialized(Set<Integer> ids)throws Exception{Plan p=open(save(),ids);if(p.arrangement!=null&&p.arrangement.enabled){var notes=p.effectiveNotes();for(int i=0;i<p.tracks.size();i++)p.tracks.get(i).notes=new ArrayList<>(notes.get(i));}p.arrangement=null;return p;}
    int usedBars(){
        if(arrangement!=null&&arrangement.enabled)return arrangement.project().bars();
        long last=0;
        for(Track t:tracks)last=Math.max(last,t.maximumEnd());
        return (int)Math.min(CoreLimits.BARS,(last+3839)/3840);
    }
    static boolean mixRange(int volume,int pan){return volume>=0&&volume<=100&&pan>=-64&&pan<=63;}
    ArrayList<Track> tracks=new ArrayList<>();
    static Plan initial(){
        Plan p=new Plan();
        String[] names={"DRUMS","Bass","Lead","Pad","Vox","Extra"};
        int[] ids={2560,2,0,1,1280,0};
        for(int i=0;i<6;i++)p.tracks.add(new Track(names[i],ids[i]));
        return p;
    }
    boolean expanded(){long pitches=0;boolean large=tracks.size()>CoreLimits.LEGACY_TRACKS||usedBars()>CoreLimits.LEGACY_BARS;
        for(Track t:tracks)for(Note n:t.notes){pitches+=n.pitches().size();req(pitches<=CoreLimits.PITCHES,"Máximo 1.000.000 de alturas de nota");if((long)n.start()+n.length()>CoreLimits.LEGACY_END)large=true;}return large||pitches>CoreLimits.LEGACY_PITCHES||arrangement!=null&&arrangement.expanded();}
    String save()throws Exception{
        req(tracks.size()>0&&tracks.size()<=CoreLimits.TRACKS,"128 pistas máximo");boolean packed=expanded();
        JSONArray a=new JSONArray();
        for(Track t:tracks){
            Dsp008Catalog.validateTrack(t.id,t.file,t.params);
            if(FmxManifest.drum(t.id))req(t.notes.stream().allMatch(n->n.pitches.stream().allMatch(k->FmxManifest.note(t.id,k))),"DRUM: MIDI no admitido");
            JSONArray notes=new JSONArray();
            if(packed)for(String chunk:PackedNotes.pack(t.notes,t.pcm()))notes.put(chunk);else for(Note n:t.notes)notes.put(new JSONArray().put(n.start).put(n.length).put(n.velocity).put(new JSONArray(n.pitches)));
            JSONObject row=new JSONObject().put("name",t.name).put("engine",t.id>>8).put("preset",t.id&255)
                .put("E",new JSONArray(Arrays.copyOf(t.params,FmxManifest.count(t.id)))).put("wav",t.file).put("root",t.root)
                .put("mute",t.mute).put("solo",t.solo).put("volume",t.volume).put("pan",t.pan).put("notes",notes);
            if(t.trim!=null){req(t.pcm(),"Trim sin WAV");row.put("trim",new JSONArray().put(t.trim.start()).put(t.trim.end()));}a.put(row);
        }
        JSONObject result=new JSONObject().put("version",packed?3:2).put("ppqn",960).put("dsp",DSP).put("bpm",bpm).put("master",master).put("tracks",a);
        if(!automation.isEmpty()){
            JSONArray points=new JSONArray();for(var p:Automation.validate(automation,tracks)){JSONArray row=new JSONArray().put(p.tick()).put(p.lane()).put(p.instrument()).put(p.param()).put(p.value());if(p.linear())row.put(true);points.put(row);}
            result.put("automation",points);
        }
        if(arrangement!=null){req(arrangement.lanes==tracks.size(),"Pistas de clips cambiadas");result.put("arrangement",new JSONObject(arrangement.encode(packed)));}
        return result.toString();
    }
    static Plan open(String json,Set<Integer> ids)throws Exception{
        JSONObject o=new JSONObject(json);
        int version=o.getInt("version");boolean packed=version==3;req((version==2||packed)&&o.getInt("ppqn")==960&&(DSP.equals(o.getString("dsp"))||Pin.R1.equals(o.getString("dsp"))||R2.equals(o.getString("dsp"))||NS006.equals(o.getString("dsp"))),"Versión incompatible");
        Plan p=new Plan();p.bpm=o.getInt("bpm");p.master=o.has("master")?o.getInt("master"):100;req(mixRange(p.master,0),"Volumen maestro");
        JSONArray a=o.getJSONArray("tracks");
        req(a.length()>0&&a.length()<=(packed?CoreLimits.TRACKS:CoreLimits.LEGACY_TRACKS)&&p.bpm>=30&&p.bpm<=300,"Proyecto inválido");
        int pitchCount=0;for(int i=0;i<a.length();i++){
            JSONObject x=a.getJSONObject(i);
            int engine=x.getInt("engine"),preset=x.getInt("preset");req(engine>=0&&engine<=255&&preset>=0&&preset<=255,"ID de instrumento inválido");
            Track t=new Track(x.getString("name"),256*engine+preset);
            t.file=x.getString("wav");t.root=x.getInt("root");
            if(x.has("trim")){JSONArray range=x.getJSONArray("trim");req(t.pcm()&&range.length()==2,"Trim inválido");t.trim=new SampleRange(range.getInt(0),range.getInt(1));}
            req(Dsp008Catalog.ids(ids).contains(t.id)&&(!t.pcm()||t.file.matches("[a-f0-9]{64}"))&&t.root>=1&&t.root<=127,"Instrumento desconocido");
            req(FmxManifest.length(t.id,x.getJSONArray("E").length()),"Parámetros");
            for(int k=0;k<x.getJSONArray("E").length();k++)t.params[k]=x.getJSONArray("E").getInt(k);
            Dsp008Catalog.validateTrack(t.id,t.file,t.params);
            t.mute=x.getBoolean("mute");t.solo=x.getBoolean("solo");
            t.volume=x.has("volume")?x.getInt("volume"):100;t.pan=x.has("pan")?x.getInt("pan"):0;req(mixRange(t.volume,t.pan),"Mezcla fuera de rango");
            JSONArray ns=x.getJSONArray("notes");
            if(packed){var chunks=new ArrayList<String>();for(int j=0;j<ns.length();j++){req(ns.get(j) instanceof String,"Bloque inválido");chunks.add(ns.getString(j));}
                t.notes=PackedNotes.unpack(chunks,t.pcm(),CoreLimits.PITCHES-pitchCount);pitchCount+=CoreLimits.count(t.notes);
            }else for(int j=0;j<ns.length();j++){
                JSONArray n=ns.getJSONArray(j),keys=n.getJSONArray(3);
                List<Integer> pitches=new ArrayList<>();
                for(int k=0;k<keys.length();k++)pitches.add(keys.getInt(k));
                pitchCount+=pitches.size();req(pitchCount<=CoreLimits.LEGACY_PITCHES&&n.getInt(0)>=0&&n.getInt(1)>0&&(long)n.getInt(0)+n.getInt(1)<=CoreLimits.LEGACY_END,"Proyecto v2 fuera de límites");t.notes.add(new Note(n.getInt(0),n.getInt(1),n.getInt(2),pitches));
            }
            if(FmxManifest.drum(t.id))req(t.notes.stream().allMatch(n->n.pitches.stream().allMatch(k->FmxManifest.note(t.id,k))),"DRUM: MIDI no admitido");
            p.tracks.add(t);
        }
        if(o.has("automation")){
            JSONArray points=o.getJSONArray("automation");req(points.length()<=Automation.MAX,"Demasiados puntos");ArrayList<Automation.Point> parsed=new ArrayList<>();
            for(int j=0;j<points.length();j++){JSONArray x=points.getJSONArray(j);req(x.length()==5||x.length()==6&&x.get(5) instanceof Boolean,"Punto inválido");parsed.add(new Automation.Point(x.getInt(0),x.getInt(1),x.getInt(2),x.getInt(3),x.getInt(4),x.length()==6&&x.getBoolean(5)));}
            p.automation=Automation.validate(parsed,p.tracks);
        }
        if(o.has("arrangement"))p.arrangement=ClipArrangement.decode(((Map<?,?>)BackupJson.parse(json.getBytes("UTF-8"))).get("arrangement"),p.tracks.size());
        return p;
    }
    int[] parts=new int[CoreLimits.TRACKS];
    Plan(){Arrays.fill(parts,-1);}
    final boolean[] dspParts=new boolean[CoreLimits.TRACKS];
    boolean dspReserved(int lane){return lane>=0&&lane<dspParts.length&&dspParts[lane];}
    boolean nativeReserved(int lane){return lane>=0&&lane<tracks.size()&&(parts[lane]>=0||dspReserved(lane));}
    // Called only during owner preparation, BEFORE publishing readyForKeys.
    // The score and REC already own their slots; never steal or remap them.
    boolean fmxReserved(){return fmxReserved(FmxPilot.ID);}
    boolean fmxReserved(int id){for(int i=0;i<tracks.size();i++)if(dspParts[i]&&FmxManifest.sameMotor(id,tracks.get(i).id))return true;return false;}
    boolean reserveEditorRoute(int lane){
        req(lane>=0&&lane<tracks.size(),"Pista inválida");
        if(nativeReserved(lane))return true;
        Track t=tracks.get(lane);if(t.pcm())return false;
        if(Dsp008Catalog.candidate(t.id)){
            if(!Dsp008Catalog.AUDIO_ADMITTED||dspCount()>=Dsp008Bus.MAX||FmxManifest.fmx(t.id)&&fmxReserved(t.id))return false;
            dspParts[lane]=true;return true;
        }
        boolean[] used=new boolean[4];
        for(int p:parts)if(p>=0){req(p<used.length,"Parte inválida");used[p]=true;}
        for(int p=0;p<used.length;p++)if(!used[p]){parts[lane]=p;return true;}
        return false;
    }
    List<Integer> editorOrder(Collection<Integer> priority,boolean all){
        LinkedHashSet<Integer> order=new LinkedHashSet<>();
        for(int i:priority)if(i>=0&&i<tracks.size())order.add(i);
        if(all)for(int i=0;i<tracks.size();i++)order.add(i);
        return List.copyOf(order);
    }
    // A logical Part already belongs to EVERY Track in timeline(), even if
    // empty. The first draw (or re-draw) replaces only that track's note list
    // in the candidate snapshot; never creates a second pattern or placement.
    void replaceNotes(int lane,List<Note> next){
        req(lane>=0&&lane<tracks.size(),"Pista inválida");
        Edit.validate(next);
        Track t=tracks.get(lane);
        req(t.pcm()||next.stream().noneMatch(n->n.pitches.contains(0)),"MIDI 0 solo en PCM");
        req(next.stream().allMatch(n->n.pitches.stream().allMatch(k->FmxManifest.note(t.id,k))),"DRUM: MIDI no admitido");
        long total=CoreLimits.count(next);for(Track other:tracks)if(other!=t){total+=CoreLimits.count(other.notes);req(total<=CoreLimits.PITCHES,"Máximo 1.000.000 de alturas de nota");}
        t.notes=new ArrayList<>(next);
    }
    int dspCount(){int n=0;for(boolean x:dspParts)if(x)n++;return n;}
    int end;long period;
    // Keep the admitted historical path. Reserve masked routes when the complete
    // project fits all original part/voice limits; otherwise keep its audible subset.
    // No rerouting or silent replacement of an existing voice.
    List<Edge7> playbackTimeline(){
        boolean soloed=tracks.stream().anyMatch(t->t.solo);
        var audible=effectiveNotes();req(java.util.stream.IntStream.range(0,tracks.size()).anyMatch(i->!audible.get(i).isEmpty()&&!tracks.get(i).mute&&(!soloed||tracks.get(i).solo)),"Añade notas a una pista audible");
        try{return timeline(true);}catch(IllegalArgumentException ex){return timeline(false);}
    }
    List<Edge7> timeline(){return timeline(false);}
    List<Edge7> timeline(boolean reserveMasked){return timeline(reserveMasked,i->true);}
    // Playback revisions may reserve masked lanes only when their physical
    // route was actually prepared. The model still owns their original notes.
    List<Edge7> timeline(boolean reserveMasked,java.util.function.IntPredicate preparedMasked){
        boolean solo=tracks.stream().anyMatch(t->t.solo);
        List<Lane> lanes=new ArrayList<>();List<Part> patterns=new ArrayList<>();
        List<Placement> clips=new ArrayList<>();
        Arrays.fill(parts,-1);Arrays.fill(dspParts,false);int used=0;end=0;var effective=effectiveNotes();boolean expanded=expanded();int owners=0;List<Edge7> extended=new ArrayList<>();
        for(int i=0;i<tracks.size();i++){Track t=tracks.get(i);String key="t"+i;
            List<Hit> hits=new ArrayList<>();if(expanded)extended.add(new Edge7(0,-1,i,i+1,0,0,1f));
            boolean audible=!t.mute&&(!solo||t.solo);
            boolean reserve=reserveMasked&&preparedMasked.test(i)&&(!Dsp008Catalog.candidate(t.id)||Dsp008Catalog.AUDIO_ADMITTED);
            if((reserve||audible)&&!effective.get(i).isEmpty()){
                if(!t.pcm()){
                    if(Dsp008Catalog.candidate(t.id)){req(!FmxManifest.fmx(t.id)||!fmxReserved(t.id),"FMX: una pista por motor (SYNTH y DRUM independientes)");req(dspCount()<Dsp008Bus.MAX,"Pista "+(i+1)+" · "+t.name+": sin contexto DSP libre ("+CoreLimits.audioBudget()+"). No se silencia ninguna pista; ajusta Mute/Solo o espera perfil multiinstancia.");dspParts[i]=true;}
                    else{req(used<CoreLimits.NATIVE_PARTS,"Pista "+(i+1)+" · "+t.name+": sin parte Felucca libre ("+CoreLimits.audioBudget()+"). No se silencia ninguna pista; ajusta Mute/Solo o espera perfil multiinstancia.");parts[i]=used++;}
                }
                for(Note n:effective.get(i)){
                    req(t.pcm()||!n.pitches.contains(0),"MIDI 0 no admitido por esta ruta nativa");

                    if(expanded){Edit.validateGeometry(n);long at=CoreTimeline.frame(n.start,bpm),off=CoreTimeline.frame(n.start+n.length,bpm);req(off>at,"Nota inferior a un frame");for(int pitch:n.pitches){req(++owners<=CoreLimits.PLAYBACK_PITCHES,"Partitura editable; presupuesto experimental de planificación "+CoreLimits.PLAYBACK_PITCHES+" notas audibles excedido");extended.add(new Edge7(at,owners,i,i+1,pitch,n.velocity,1f));extended.add(new Edge7(off,owners,i,i+1,pitch,0,1f));}}
                    else hits.add(new Hit("h"+hits.size(),n.pitches.size()>1?Form.CHORD:Form.NOTE,
                        ""+n.start,""+n.length,n.pitches,n.velocity,"0"));
                    end=Math.max(end,n.start+n.length);
                }
            }
            if(expanded)continue;
            var candidate=Dsp008Catalog.get(t.id);
            lanes.add(new Lane(key,t.name,i+1,t.pcm()?"pcm":"native",new Voice(key,t.pcm()?"PCM":candidate==null?"Felucca 1.8.4":candidate.firmware(),
                t.pcm()?t.file:candidate==null?DSP:candidate.sha(),t.pcm()?"root"+t.root:(t.id>>8)+"/"+(t.id&255),""),List.of(new Point("0","1"))));
            patterns.add(new Part(key,"122880",hits));clips.add(new Placement(key,key,key,"0"));
        }
        req(end>0,"Añade notas a una pista audible");
        List<Edge7> edges;
        if(expanded){edges=CoreTimeline.seal(extended);period=CoreTimeline.frame(usedBars()*3840,bpm);}
        else{Score s=new Score(2,960,"studio",1,Map.of(),List.of(new Change("0",""+bpm)),List.of(new Meter("0",4,4)),lanes,patterns,clips,"");edges=ScoreInput.timeline(s,44100,Pin.PCM,DSP);long wholeBars=usedBars()*3840L;period=(Multi.INSTANCE.frame(s,MultiKt.q(""+wholeBars),MultiKt.q("44100"))+64)/128*128;}
        Map<Integer,Integer> held=new HashMap<>();
        for(Edge7 e:edges)if(e.getOwner()>0&&parts[e.getLane()]>=0){
            int k=e.getLane()*128+e.getNote();
            if(e.getVelocity()>0){
                req(held.put(k,e.getOwner())==null,"Nota solapada en pista "+(e.getLane()+1));
                req(held.size()<=8,"Más de 8 notas nativas simultáneas");
            }else req(Objects.equals(held.remove(k),e.getOwner()),"Note Off sin propietario");
        }
        req(held.isEmpty(),"Notas sin cierre");
        // PCM allocator has 24 voices. Do not silently admit a score
        // exceeding that physical gate budget (release tails remain backend-owned).
        Map<Integer,Integer> pcmHeld=new HashMap<>();
        for(Edge7 e:edges)if(e.getOwner()>0&&tracks.get(e.getLane()).pcm()){
            int k=e.getLane()*128+e.getNote();
            if(e.getVelocity()>0)req(pcmHeld.put(k,e.getOwner())==null&&pcmHeld.size()<=24,"Más de 24 notas PCM simultáneas");
            else req(Objects.equals(pcmHeld.remove(k),e.getOwner()),"Note Off PCM sin propietario");
        }req(pcmHeld.isEmpty(),"Notas PCM sin cierre");
        Map<Integer,Integer> candidateHeld=new HashMap<>();Map<Integer,Long> fmxStarts=new HashMap<>(),drumAttacks=new HashMap<>();int[] usage=new int[CoreLimits.TRACKS];
        for(Edge7 e:edges)if(e.getOwner()>0&&dspReserved(e.getLane())){int lane=e.getLane(),k=lane*128+e.getNote();
            if(e.getVelocity()>0){
                Track route=tracks.get(lane);var engine=Dsp008Catalog.get(route.id);String context="Pista "+(lane+1)+" · "+route.name+" · "+engine.name();
                req(FmxManifest.note(route.id,e.getNote()),context+": MIDI no admitido");
                if(FmxManifest.drum(route.id)){long group=e.getFrame()/128;req(!Objects.equals(drumAttacks.put(k,group),group),context+": dos golpes de igual nota en un bloque de 128 frames; separa ataques");}
                req(!candidateHeld.containsKey(k),context+": nota "+Edit.name(e.getNote())+" solapada; recorta la duración");
                int simultaneous=usage[lane]+1;
                req(simultaneous<=engine.voices(),context+": "+simultaneous+"/"+engine.voices()+" notas simultáneas. "+(engine.voices()==1?"Motor monofónico; recorta solapes o usa notas consecutivas.":"Reduce las notas superpuestas.")+" · "+Edit.name(e.getNote()));
                candidateHeld.put(k,e.getOwner());if(FmxManifest.fmx(route.id))fmxStarts.put(k,e.getFrame());usage[lane]=simultaneous;
            }
            else{req(Objects.equals(candidateHeld.remove(k),e.getOwner()),"Note Off DSP sin propietario");if(FmxManifest.fmx(tracks.get(lane).id))req(e.getFrame()-fmxStarts.remove(k)>=(FmxManifest.drum(tracks.get(lane).id)?128:256),"FMX: golpe inferior a un bloque DAW / nota SYNTH inferior a 256 frames");usage[lane]--;}
        }req(candidateHeld.isEmpty(),"Notas DSP sin cierre");
        return edges;
    }
}
