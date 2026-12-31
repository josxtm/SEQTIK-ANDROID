// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Strict subset of the existing Score v2/TIK960 interface, via ScoreInput
 * and Multi, not a second score parser. No analysis receipt promoted. */
final class UniverseScore {
 static final int LIMIT=524288;
 private record Group(int start,int length,int velocity){}
 static int exact(org.mwave.seqtik.tik.Rational value){
  req(value.getDenominator().equals(java.math.BigInteger.ONE)&&value.getNumerator().signum()>=0&&value.getNumerator().compareTo(java.math.BigInteger.valueOf(CoreLimits.LEGACY_END))<=0,"Tick fraccional o fuera de proyecto");
  return value.getNumerator().intValueExact();
 }
 static Plan read(byte[] json,Set<Integer> instruments){
  return toPlan(ScoreInput.decode(json),instruments);
 }
 static Plan toPlan(Score score,Set<Integer> instruments){
  Multi.INSTANCE.validate(score);req(score.getTempos().size()==1&&score.getMeters().size()==1,"Tempo/compás variable no admitido");
  String bpm=score.getTempos().get(0).getBpm();req(bpm.matches("[0-9]{2,3}"),"Tempo entero requerido");
  var meter=score.getMeters().get(0);req(meter.getBeats()==4&&meter.getUnit()==4,"Compás no admitido");
  Plan result=new Plan();result.bpm=Integer.parseInt(bpm);req(result.bpm>=30&&result.bpm<=300,"Tempo fuera de rango");
  Map<String,Integer> indices=new LinkedHashMap<>();
  for(var lane:score.getTracks()){
   var v=lane.getVoice();req(lane.getRoute().equals("native")&&v.getSnapshotSha().isEmpty()&&v.getPreset().matches("[0-9]{1,3}/[0-9]{1,3}"),"Perfil no admitido: no se sustituye el timbre");
   String[] p=v.getPreset().split("/");int e=Integer.parseInt(p[0]),preset=Integer.parseInt(p[1]);req(e<=255&&preset<=255,"Instrumento fuera de rango");int id=e*256+preset;req(Dsp008Catalog.ids(instruments).contains(id),"Instrumento no disponible");var candidate=Dsp008Catalog.get(id);req(candidate==null?v.getFirmware().equals("Felucca 1.8.4")&&v.getSha256().equals(Plan.DSP):v.getFirmware().equals(candidate.firmware())&&v.getSha256().equals(candidate.sha()),"Identidad de instrumento incorrecta");
   req(lane.getGain().size()==1&&lane.getGain().get(0).getTick().equals("0")&&lane.getGain().get(0).getValue().equals("1"),"Ganancia de Score no soportada");
   req(lane.getName().length()<=128&&lane.getName().codePoints().noneMatch(Character::isISOControl),"Nombre de pista inválido");
   indices.put(lane.getId(),result.tracks.size());result.tracks.add(new Plan.Track(lane.getName(),id));
  }
  // Existing expansion preserves placement, ARP stride and exact rational
  // timing. Group only simultaneous equal duration/velocity notes. No clipping.
  var grouped=new ArrayList<TreeMap<Group,List<Integer>>>();
  for(int i=0;i<result.tracks.size();i++)grouped.add(new TreeMap<>(Comparator.comparingInt(Group::start).thenComparingInt(Group::length).thenComparingInt(Group::velocity)));
  int count=0;for(var cue:Multi.INSTANCE.cues(score))if(cue.getOn()){
   req(++count<=8192,"Demasiadas notas");int start=exact(cue.getTick()),len=exact(cue.getDuration());req(len>0&&start+len<=CoreLimits.LEGACY_END&&cue.getPitch()>=1,"Evento no admitido");
   var m=grouped.get(indices.get(cue.getTrack()));m.computeIfAbsent(new Group(start,len,cue.getVelocity()),k->new ArrayList<>()).add(cue.getPitch());
  }
  req(count>0,"Score vacío");int occupied=0;
  for(int i=0;i<result.tracks.size();i++){
   var t=result.tracks.get(i);for(var e:grouped.get(i).entrySet()){var g=e.getKey();var pitches=e.getValue().stream().sorted().toList();req(pitches.size()<=16&&new HashSet<>(pitches).size()==pitches.size(),"Acorde incompatible");t.notes.add(new Plan.Note(g.start,g.length,g.velocity,pitches));}
   Edit.validate(t.notes);if(!t.notes.isEmpty())t.mute=++occupied>4;
  }
  return result;
 }
 static byte[] write(Plan p)throws Exception{
  req(p.master==100&&p.automation.isEmpty(),"Score v2 no conserva master ni automatización de esta versión");
  req(p.tracks.size()<=CoreLimits.LEGACY_TRACKS&&p.usedBars()<=CoreLimits.LEGACY_BARS,"Score v2 de intercambio conserva 16 pistas/32 compases; usa copia .seq v3");JSONArray tracks=new JSONArray(),patterns=new JSONArray(),clips=new JSONArray();
  int total=0;
  for(int i=0;i<p.tracks.size();i++){
   var t=p.tracks.get(i);req(!t.pcm()&&t.volume==100&&t.pan==0&&!t.mute&&!t.solo&&Arrays.stream(t.params).allMatch(v->v==Plan.Track.DEFAULT),"Score no conserva muestras/mezcla/parámetros; usa copia .seq");
   String k="t"+i;Edit.validate(t.notes);JSONArray hits=new JSONArray();
   for(var n:t.notes){total+=n.pitches().size();req(total<=8192,"Demasiadas notas");
    hits.put(new JSONObject().put("id","h"+hits.length()).put("form",n.pitches().size()>1?"CHORD":"NOTE").put("start",""+n.start()).put("duration",""+n.length()).put("velocity",n.velocity()).put("pitches",new JSONArray(n.pitches())).put("stride","0"));
   }
   var candidate=Dsp008Catalog.get(t.id);tracks.put(new JSONObject().put("id",k).put("name",t.name).put("channel",i+1).put("route","native").put("voice",new JSONObject().put("instance",k).put("firmware",candidate==null?"Felucca 1.8.4":candidate.firmware()).put("sha256",candidate==null?Plan.DSP:candidate.sha()).put("preset",(t.id>>8)+"/"+(t.id&255)).put("snapshotSha","")).put("gain",new JSONArray().put(new JSONObject().put("tick","0").put("value","1"))));
   patterns.put(new JSONObject().put("id",k).put("length",""+CoreLimits.LEGACY_END).put("hits",hits));clips.put(new JSONObject().put("id",k).put("lane",k).put("pattern",k).put("tick","0"));
  }
  req(total>0,"Score vacío");
  byte[] out=new JSONObject().put("version",2).put("ppqn",960).put("id","seqtik-studio-local").put("revision",1).put("metadata",new JSONObject().put("origin","owner-local-editable-score")).put("tempos",new JSONArray().put(new JSONObject().put("tick","0").put("bpm",""+p.bpm))).put("meters",new JSONArray().put(new JSONObject().put("tick","0").put("beats",4).put("unit",4))).put("tracks",tracks).put("patterns",patterns).put("clips",clips).put("original","").toString().getBytes("UTF-8");
  req(out.length<=LIMIT,"Score demasiado grande");ScoreInput.decode(out);return out;
 }
}
