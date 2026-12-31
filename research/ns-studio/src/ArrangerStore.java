// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Private, bounded, revision-bound draft banks; never writes .seq or external
 * storage. SHA check detects accidental corruption, not authenticity. Up to
 * four banks retained, no automatic eviction of a user's patterns. */
final class ArrangerStore{
 static final String PREFIX="arranger.v1.";
 static final int BANKS=4,MAX=16<<20;
 record Bank(List<Arranger.Pattern> patterns,List<Arranger.Scene> scenes){}
 static String key(String revision){req(revision!=null&&revision.matches("[0-9a-f]{64}"),"Revisión inválida");return PREFIX+revision;}
 static String encode(String revision,Bank bank)throws Exception{
  key(revision);req(bank.patterns.size()<=CoreLimits.PATTERNS&&bank.scenes.size()<=CoreLimits.SCENES,"Banco fuera de rango");
  JSONArray patterns=new JSONArray(),scenes=new JSONArray();boolean packed=bank.patterns.size()>32||bank.scenes.size()>32;long total=0;for(var p:bank.patterns){packed|=p.ticks()>CoreLimits.LEGACY_END||p.notes().size()>CoreLimits.LEGACY_TRACKS;for(var lane:p.notes()){total+=CoreLimits.count(lane);req(total<=CoreLimits.PITCHES,"Banco excede eventos");}}packed|=total>CoreLimits.LEGACY_PITCHES||bank.scenes.stream().anyMatch(x->x.repetitions()>16);
  for(var p:bank.patterns){
   JSONArray lanes=new JSONArray();
   for(var lane:p.notes()){JSONArray notes=new JSONArray();if(packed)for(String chunk:PackedNotes.pack(lane,true))notes.put(chunk);else for(var n:lane)notes.put(new JSONArray().put(n.start()).put(n.length()).put(n.velocity()).put(new JSONArray(n.pitches())));lanes.put(notes);}
   patterns.put(new JSONObject().put("name",p.name()).put("ticks",p.ticks()).put("lanes",lanes));
  }
  for(var sc:bank.scenes){int i=bank.patterns.indexOf(sc.pattern());req(i>=0,"Escena huérfana");scenes.put(new JSONArray().put(i).put(sc.repetitions()));}
  byte[] bytes=new JSONObject().put("format",packed?"seqtik.arranger.draft/v2":"seqtik.arranger.draft/v1").put("revision",revision).put("patterns",patterns).put("scenes",scenes).toString().getBytes("UTF-8");
  req(bytes.length<=MAX,"Banco supera 16 MiB");return Plan.sha(bytes)+":"+new String(bytes,"UTF-8");
 }
 static Bank decode(String revision,String raw,int laneCount)throws Exception{
  key(revision);req(raw!=null&&raw.length()<=MAX+65&&raw.length()>65&&raw.charAt(64)==':',"Banco inválido");
  String data=raw.substring(65);byte[] bytes=data.getBytes("UTF-8");req(bytes.length<=MAX&&Plan.sha(bytes).equals(raw.substring(0,64)),"SHA de banco incorrecto");
  JSONObject o=new JSONObject(data);String format=o.getString("format");boolean packed=format.equals("seqtik.arranger.draft/v2");req(o.length()==4&&(packed||format.equals("seqtik.arranger.draft/v1"))&&o.getString("revision").equals(revision),"Banco de otro proyecto");
  JSONArray ps=o.getJSONArray("patterns"),ss=o.getJSONArray("scenes");req(ps.length()<=(packed?CoreLimits.PATTERNS:32)&&ss.length()<=(packed?CoreLimits.SCENES:32),"Banco fuera de rango");
  ArrayList<Arranger.Pattern> patterns=new ArrayList<>();ArrayList<Arranger.Scene> scenes=new ArrayList<>();int total=0;
  for(int i=0;i<ps.length();i++){JSONObject p=ps.getJSONObject(i);req(p.length()==3,"Patrón inválido");JSONArray a=p.getJSONArray("lanes");req(a.length()==laneCount,"Número de pistas cambiado");
   ArrayList<List<Plan.Note>> lanes=new ArrayList<>();
   for(int j=0;j<a.length();j++){JSONArray nn=a.getJSONArray(j);req(nn.length()<=(packed?10001:8192),"Demasiadas notas");List<Plan.Note> notes=new ArrayList<>();
    if(packed){var chunks=new ArrayList<String>();for(int k=0;k<nn.length();k++)chunks.add(nn.getString(k));notes=PackedNotes.unpack(chunks,true,CoreLimits.PITCHES-total);total+=CoreLimits.count(notes);}else for(int k=0;k<nn.length();k++){JSONArray n=nn.getJSONArray(k);req(n.length()==4,"Evento inválido");JSONArray pp=n.getJSONArray(3);req(pp.length()>=1&&pp.length()<=16,"Acorde inválido");ArrayList<Integer> pitches=new ArrayList<>();for(int x=0;x<pp.length();x++)pitches.add(pp.getInt(x));notes.add(new Plan.Note(n.getInt(0),n.getInt(1),n.getInt(2),pitches));total+=pitches.size();req(total<=CoreLimits.PITCHES,"Banco excede eventos");}lanes.add(notes);}
   patterns.add(new Arranger.Pattern(p.getString("name"),p.getInt("ticks"),lanes));}
  for(int i=0;i<ss.length();i++){JSONArray v=ss.getJSONArray(i);req(v.length()==2&&v.getInt(0)>=0&&v.getInt(0)<patterns.size(),"Escena inválida");scenes.add(new Arranger.Scene(patterns.get(v.getInt(0)),v.getInt(1)));}
  if(!scenes.isEmpty())Arranger.flatten(laneCount,scenes);return new Bank(List.copyOf(patterns),List.copyOf(scenes));
 }
 static Bank load(SharedPreferences prefs,String rev,int lanes)throws Exception{
  String raw=prefs.getString(key(rev),null);return raw==null?new Bank(List.of(),List.of()):decode(rev,raw,lanes);
 }
 static void save(SharedPreferences prefs,String rev,Bank bank)throws Exception{
  String k=key(rev);if(!prefs.contains(k))req(prefs.getAll().keySet().stream().filter(n->n.startsWith(PREFIX)).count()<BANKS,"Cuatro bancos guardados; elimina un borrador de forma explícita");
  req(prefs.edit().putString(k,encode(rev,bank)).commit(),"Banco no guardado");
 }
 static void remove(SharedPreferences prefs,String rev){req(prefs.edit().remove(key(rev)).commit(),"Banco no eliminado");}
}
