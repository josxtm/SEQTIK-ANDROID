// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.json.*;
import java.util.*;

/** Independently persisted color choice. Selecting geometry always returns
 * its immutable factory palette. A complete customization is a saved
 * per-style snapshot, never an implicit input to another factory. */
record StylePalettes(int style,boolean personalized,int density,int textScale,Map<Integer,SmartTheme> overrides) {
 static final int LIMIT=160000;
 StylePalettes {
  SmartTheme.require(style>=0&&style<HybridTheme.STYLES.length,"Estilo");
  SmartTheme.require(density>=80&&density<=120&&textScale>=85&&textScale<=125,"Medidas");
  SmartTheme.require(overrides!=null&&overrides.size()<=9,"Paletas por estilo");
  overrides=Map.copyOf(overrides);
  for(int id:overrides.keySet())SmartTheme.require(id>=0&&id<9,"Estilo guardado");
  SmartTheme.require(!personalized||overrides.containsKey(style),"Personalización no guardada");
 }
 static StylePalettes initial(){return new StylePalettes(0,false,100,100,Map.of());}
 static SmartTheme factory(int id,int density,int textScale){
  SmartTheme t=HybridTheme.factory(id,null,null);return t.metrics(density,textScale,t.radius());
 }
 static StylePalettes migrate(int id,SmartTheme previous){
  SmartTheme original=factory(id,previous.density(),previous.textScale());
  // An old custom palette is NOT discarded, but does not silently opt in.
  Map<Integer,SmartTheme> keep=previous.equals(original)?Map.of():Map.of(id,previous);
  return new StylePalettes(id,false,previous.density(),previous.textScale(),keep);
 }
 SmartTheme actual(){return personalized?overrides.get(style):factory(style,density,textScale);}
 StylePalettes select(int id){return new StylePalettes(id,false,density,textScale,overrides);}
 StylePalettes original(){return select(style);}
 StylePalettes personalize(SmartTheme t){
  Map<Integer,SmartTheme> saved=new LinkedHashMap<>(overrides);saved.put(style,t);
  return new StylePalettes(style,true,t.density(),t.textScale(),saved);
 }
 boolean hasPersonalization(){return overrides.containsKey(style);}
 StylePalettes recover(){
  SmartTheme.require(hasPersonalization(),"No hay personalización guardada para este estilo");
  SmartTheme t=overrides.get(style);return new StylePalettes(style,true,t.density(),t.textScale(),overrides);
 }
 String encode(){
  try{
   JSONObject o=new JSONObject(),a=new JSONObject();
   for(int i=0;i<9;i++)if(overrides.containsKey(i))a.put(""+i,overrides.get(i).encode());
   return o.put("version",1).put("style",style).put("personalized",personalized).put("density",density).put("textScale",textScale).put("overrides",a).toString();
  }catch(JSONException e){throw new IllegalArgumentException(e);}
 }
 static StylePalettes decode(String raw){
  try{
   SmartTheme.require(raw!=null&&raw.length()<=LIMIT,"Estado de paleta demasiado grande");
   new SmartTheme.Strict(raw).validate();JSONObject o=new JSONObject(raw);
   SmartTheme.require(SmartTheme.keys(o).equals(Set.of("version","style","personalized","density","textScale","overrides"))&&SmartTheme.integer(o,"version")==1&&o.get("personalized") instanceof Boolean,"Estado de paleta incompatible");
   JSONObject a=o.getJSONObject("overrides");Map<Integer,SmartTheme> m=new LinkedHashMap<>();
   for(String k:SmartTheme.keys(a)){SmartTheme.require(k.matches("[0-8]")&&a.get(k) instanceof String,"Estilo guardado inválido");m.put(Integer.parseInt(k),SmartTheme.decode(a.getString(k)));}
   return new StylePalettes(SmartTheme.integer(o,"style"),o.getBoolean("personalized"),SmartTheme.integer(o,"density"),SmartTheme.integer(o,"textScale"),m);
  }catch(JSONException e){throw new IllegalArgumentException("Estado de paleta inválido",e);}
 }
}
