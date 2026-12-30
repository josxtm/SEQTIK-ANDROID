// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import org.json.*;
/** Portable, local-only controller references. No embedded samples or executable data. */
final class PadConfig {
 static final int LIMIT=16384;
 record Pad(String name,int color,int lane,int instrument,String file,int root,int pitch,int velocity,boolean hold){
  Pad {Plan.req(name!=null&&!name.isBlank()&&name.length()<=32&&name.chars().noneMatch(Character::isISOControl),"Nombre de pad");
   Plan.req((color>>>24)==255&&lane>=0&&lane<16&&instrument>=0&&instrument<=65535&&file!=null&&(file.isEmpty()||file.matches("[a-f0-9]{64}"))&&root>=1&&root<=127&&pitch>=0&&pitch<=127&&velocity>=1&&velocity<=127,"Asignación inválida");}
  boolean matches(Plan p){if(lane>=p.tracks.size())return false;var t=p.tracks.get(lane);return t.id==instrument&&t.file.equals(file)&&t.root==root;}
 }
 record Bank(String name,List<Pad> pads,int quant,boolean overdub){
  Bank {Plan.req(BackupTransfer.projectName(name)&&pads.size()>=4&&pads.size()<=16&&Set.of(0,120,240,480,960).contains(quant),"Configuración inválida");pads=List.copyOf(pads);}
 }
 static Bank initial(Plan p,int count){
  ArrayList<Pad> a=new ArrayList<>();int[] gm={36,38,42,46,39,45,37,56,36,38,42,46,39,45,37,56};
  for(int i=0;i<count;i++){
   int lane=0;var t=p.tracks.get(0);
   if(i>=12&&p.tracks.size()>1&&t.id>>8==10){
    for(int k=1;k<p.tracks.size();k++)if(!Dsp008Catalog.drum(p.tracks.get(k).id)){lane=k;t=p.tracks.get(k);break;}
   }
   int pitch;String name;
   if(Dsp008Catalog.drum(t.id)){
    if(i<Edit.drumCount(t)){pitch=Edit.drumPitch(t,i);name=Edit.drumName(t,i);}
    else if(i<12){pitch=new int[]{64,75,51,49}[i-8];name=Edit.drumName(t,Edit.drumRow(t,pitch));}
    else{pitch=Edit.drumPitch(t,i%Edit.drumCount(t));name=Edit.drumName(t,i%Edit.drumCount(t));}
   }else{pitch=i>=12?new int[]{48,52,55,60}[i-12]:48+i;name=Edit.name(pitch);}
   a.add(new Pad(name,PadLayout.color(i),lane,t.id,t.file,t.root,pitch,96,false));
  }
  return new Bank("Performance",a,240,true);
 }
 static String encode(Bank b)throws Exception{
  JSONArray a=new JSONArray();for(Pad p:b.pads)a.put(new JSONObject().put("name",p.name).put("color",SmartTheme.hex(p.color)).put("lane",p.lane).put("instrument",p.instrument).put("file",p.file).put("root",p.root).put("pitch",p.pitch).put("velocity",p.velocity).put("hold",p.hold));
  return new JSONObject().put("version",1).put("name",b.name).put("quant",b.quant).put("overdub",b.overdub).put("pads",a).toString();
 }
 static Bank decode(String raw)throws Exception{
  Plan.req(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=LIMIT,"Banco demasiado grande");
  Object parsed=BackupJson.parse(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));Plan.req(parsed instanceof Map,"Banco inválido");
  JSONObject o=new JSONObject(raw);Plan.req(keys(o).equals(Set.of("version","name","quant","overdub","pads"))&&exact(o,"version")==1&&o.get("name") instanceof String&&o.get("overdub") instanceof Boolean,"Versión o campos inválidos");
  JSONArray a=o.getJSONArray("pads");Plan.req(a.length()>=4&&a.length()<=16,"Cantidad de pads");ArrayList<Pad> pads=new ArrayList<>();
  for(int i=0;i<a.length();i++){JSONObject p=a.getJSONObject(i);Plan.req(keys(p).equals(Set.of("name","color","lane","instrument","file","root","pitch","velocity","hold"))&&p.get("name") instanceof String&&p.get("color") instanceof String&&p.get("file") instanceof String&&p.get("hold") instanceof Boolean,"Campos de pad");
   pads.add(new Pad(p.getString("name"),SmartTheme.parse(p.getString("color")),exact(p,"lane"),exact(p,"instrument"),p.getString("file"),exact(p,"root"),exact(p,"pitch"),exact(p,"velocity"),p.getBoolean("hold")));}
  return new Bank(o.getString("name"),pads,exact(o,"quant"),o.getBoolean("overdub"));
 }
 static Set<String> keys(JSONObject o){Set<String> r=new HashSet<>();Iterator<String> it=o.keys();while(it.hasNext())r.add(it.next());return r;}
 static int exact(JSONObject o,String k)throws Exception{Object a=o.get(k);Plan.req(a instanceof Integer||a instanceof Long,"Entero requerido");long n=((Number)a).longValue();Plan.req(n>=Integer.MIN_VALUE&&n<=Integer.MAX_VALUE,"Entero fuera de rango");return (int)n;}
 static List<Plan.Note> capture(int start,int elapsed,int q,int velocity,int pitch,int limit,boolean wrapped){
  Plan.req(limit>0&&limit<=Edit.END&&start>=0&&start<limit&&elapsed>=0,"Toma fuera del ciclo");
  if(!wrapped)return List.of(recorded(start,elapsed,q,velocity,pitch));
  // One crossing only: preserve the two musical segments, never fill a
  // second full loop with duplicate gates. Snap may extend duration only
  // within the segment boundary.
  int first=limit-start,rest=Math.max(0,elapsed-first);Plan.req(rest<limit,"Toma supera dos ciclos");
  ArrayList<Plan.Note> result=new ArrayList<>();
  int at=q==0?start:start/q*q;
  if(limit-at>=30)result.add(new Plan.Note(at,limit-at,velocity,List.of(pitch)));
  if(rest>=30){var second=recorded(0,rest,q,velocity,pitch);int end=Math.min(second.length(),at);if(end>=30)result.add(new Plan.Note(0,end,velocity,List.of(pitch)));}
  return List.copyOf(result);
 }
 static Plan.Note recorded(int start,int elapsed,int q,int velocity,int pitch){
  Plan.req(start>=0&&start<Edit.END&&elapsed>=0,"Posición inválida");
  int at=q==0?start:start/q*q;
  int duration=Math.max(30,elapsed);if(q>0)duration=Math.max(q,Math.round(duration/(float)q)*q);
  duration=Math.min(duration,Edit.END-at);
  Plan.req(duration>=30,"Fin del proyecto");return new Plan.Note(at,duration,velocity,List.of(pitch));
 }
}
