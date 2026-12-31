// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Immutable arrangement saved alongside the original score, never replacing
 * notes. The project row indices are fixed while this bank exists. */
final class ClipArrangement{
 final int lanes;final boolean enabled;final List<Arranger.Pattern> patterns;final List<Arranger.Scene> scenes;
 private final Arranger.Result rendered;
 private ClipArrangement(int lanes,boolean enabled,List<Arranger.Pattern> p,List<Arranger.Scene> s){
  req(lanes>=1&&lanes<=CoreLimits.TRACKS&&p.size()>=1&&p.size()<=CoreLimits.PATTERNS&&s.size()>=1&&s.size()<=CoreLimits.SCENES,"Clips fuera de rango");
  this.lanes=lanes;this.enabled=enabled;patterns=List.copyOf(p);scenes=List.copyOf(s);
  long total=0;for(var a:patterns){req(a.notes().size()==lanes,"Pistas de patrón incompatibles");for(var lane:a.notes())for(var n:lane){total+=n.pitches().size();req(total<=CoreLimits.PITCHES,"Banco demasiado grande");}}
  for(var scene:scenes)req(patterns.contains(scene.pattern()),"Escena huérfana");
  rendered=Arranger.flatten(lanes,scenes);
 }
 static ClipArrangement create(int lanes,boolean enabled,List<Arranger.Pattern> p,List<Arranger.Scene> s){return new ClipArrangement(lanes,enabled,p,s);}
 ClipArrangement active(boolean value){return create(lanes,value,patterns,scenes);}
 Arranger.Result project(){return rendered;}
 private static List<?> list(Object o){req(o instanceof List<?>,"Lista requerida");return (List<?>)o;}
 private static Map<?,?> object(Object o,String...keys){req(o instanceof Map<?,?>,"Objeto requerido");Map<?,?> m=(Map<?,?>)o;req(m.keySet().equals(Set.of(keys)),"Campos de clips incompatibles");return m;}
 private static int i(Object o){req(o instanceof Long,"Entero requerido");return Math.toIntExact((Long)o);}
 private static String text(Object o){req(o instanceof String,"Cadena requerida");return (String)o;}
 static ClipArrangement decode(Object o,int lanes){
  var m=object(o,"version","enabled","patterns","scenes");int version=i(m.get("version"));boolean packed=version==2;req((version==1||packed)&&m.get("enabled") instanceof Boolean,"Versión clips");
  var ps=list(m.get("patterns"));var ss=list(m.get("scenes"));req(ps.size()>0&&ps.size()<=(packed?CoreLimits.PATTERNS:32)&&ss.size()>0&&ss.size()<=(packed?CoreLimits.SCENES:32),"Banco fuera de rango");
  List<Arranger.Pattern> patterns=new ArrayList<>();int total=0;
  for(Object raw:ps){var p=object(raw,"name","ticks","lanes");var rows=list(p.get("lanes"));req(rows.size()==lanes,"Pistas cambiadas");List<List<Plan.Note>> notes=new ArrayList<>();
   for(Object row:rows){List<Plan.Note> lane=new ArrayList<>();if(packed){lane=PackedNotes.unpack(list(row),true,CoreLimits.PITCHES-total);total+=CoreLimits.count(lane);}else for(Object value:list(row)){var n=list(value);req(n.size()==4,"Evento de clip inválido");var keys=list(n.get(3));req(!keys.isEmpty()&&keys.size()<=16,"Acorde inválido");total+=keys.size();req(total<=CoreLimits.LEGACY_PITCHES,"Banco excede eventos v1");
    var pitches=keys.stream().map(ClipArrangement::i).toList();lane.add(new Plan.Note(i(n.get(0)),i(n.get(1)),i(n.get(2)),pitches));}notes.add(lane);}patterns.add(new Arranger.Pattern(text(p.get("name")),i(p.get("ticks")),notes));}
  List<Arranger.Scene> scenes=new ArrayList<>();for(Object raw:ss){var s=list(raw);req(s.size()==2,"Escena inválida");int index=i(s.get(0));req(index>=0&&index<patterns.size(),"Patrón no existe");scenes.add(new Arranger.Scene(patterns.get(index),i(s.get(1))));}
  return create(lanes,(Boolean)m.get("enabled"),patterns,scenes);
 }
 boolean expanded(){long total=0;if(lanes>CoreLimits.LEGACY_TRACKS||patterns.size()>32||scenes.size()>32||rendered.bars()>CoreLimits.LEGACY_BARS)return true;
  for(var p:patterns){if(p.ticks()>CoreLimits.LEGACY_END)return true;for(var lane:p.notes()){total+=CoreLimits.count(lane);if(total>CoreLimits.LEGACY_PITCHES)return true;}}
  long placed=0;for(var scene:scenes){if(scene.repetitions()>16)return true;for(var lane:scene.pattern().notes()){placed+=(long)CoreLimits.count(lane)*scene.repetitions();if(placed>CoreLimits.LEGACY_PITCHES)return true;}}return false;
 }
 String encode(){return encode(expanded());}
 String encode(boolean packed){
  StringJoiner ps=new StringJoiner(",","[","]"),ss=new StringJoiner(",","[","]");
  for(var p:patterns){StringJoiner rows=new StringJoiner(",","[","]");for(var lane:p.notes()){StringJoiner notes=new StringJoiner(",","[","]");if(packed)for(String chunk:PackedNotes.pack(lane,true))notes.add(BackupJson.quote(chunk));else for(var n:lane){StringJoiner pitches=new StringJoiner(",","[","]");for(int k:n.pitches())pitches.add(""+k);notes.add("["+n.start()+","+n.length()+","+n.velocity()+","+pitches+"]");}rows.add(notes.toString());}
   ps.add("{\"name\":"+BackupJson.quote(p.name())+",\"ticks\":"+p.ticks()+",\"lanes\":"+rows+"}");}
  for(var s:scenes)ss.add("["+patterns.indexOf(s.pattern())+","+s.repetitions()+"]");
  return "{\"version\":"+(packed?2:1)+",\"enabled\":"+enabled+",\"patterns\":"+ps+",\"scenes\":"+ss+"}";
 }
}
