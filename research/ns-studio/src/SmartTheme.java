// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import org.json.*;
import java.util.*;

/** Versioned, data-only appearance. No executable content or project state. */
record SmartTheme(String name,boolean light,Map<String,Integer> colors,int density,int textScale,int radius) {
 static final String[] PRESETS={"Lima","Azul","Cian","Violeta","Naranja","Rojo","Esmeralda","Plata"};
 static final String[] ROLES={"background","surface","card","text","muted","accent","border","grid","note","track0","track1","track2","track3","track4","track5","track6","track7","icons","button"};
 static final int LIMIT=16384;
 SmartTheme {
  require(name!=null&&!name.isBlank()&&name.length()<=48&&!name.codePoints().anyMatch(Character::isISOControl),"Nombre 1–48 caracteres");
  require(colors!=null&&colors.keySet().equals(Set.of(ROLES)),"Roles obligatorios");
  colors=Map.copyOf(colors);for(int c:colors.values())require((c>>>24)==255,"Color opaco");
  require(density>=80&&density<=120&&textScale>=85&&textScale<=125&&radius>=0&&radius<=24,"Rangos de apariencia");
  for(String bg:List.of("background","surface","card","button"))for(String fg:List.of("text","muted","accent","icons"))require(contrast(colors.get(bg),colors.get(fg))>=4.5,"Contraste insuficiente: "+fg+" / "+bg);
 }
 static void require(boolean b,String m){if(!b)throw new IllegalArgumentException(m);}
 static double channel(int x){double a=x/255.;return a<=.04045?a/12.92:Math.pow((a+.055)/1.055,2.4);}
 static double luminance(int c){return .2126*channel(c>>16&255)+.7152*channel(c>>8&255)+.0722*channel(c&255);}
 static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
 int color(String role){return colors.get(role);}
 record NoticeColors(int surface,int text,int border,int ripple){}
 NoticeColors noticeColors(){return new NoticeColors(color("surface"),color("text"),color("accent"),(color("accent")&0x00ffffff)|(light?0x22000000:0x30000000));}
 int onAccent(){return contrast(color("accent"),0xff000000)>=contrast(color("accent"),0xffffffff)?0xff000000:0xffffffff;}
 int tint(int a,int b,float f){int out=0xff000000;for(int shift:new int[]{0,8,16})out|=Math.round(((a>>shift)&255)*(1-f)+((b>>shift)&255)*f)<<shift;return out;}
 SmartTheme withColor(String role,int c){var m=new LinkedHashMap<>(colors);require(m.containsKey(role),"Rol desconocido");m.put(role,c);return new SmartTheme(name,light,m,density,textScale,radius);}
 SmartTheme rename(String n){return new SmartTheme(n,light,colors,density,textScale,radius);}
 SmartTheme metrics(int d,int t,int r){return new SmartTheme(name,light,colors,d,t,r);}
 static SmartTheme preset(boolean light,String name){
  int i=Arrays.asList(PRESETS).indexOf(name);require(i>=0,"Tema de fábrica desconocido");
  int[] dark={0xffbcff00,0xff85baff,0xff69e4ef,0xffd5a5ff,0xffffb45c,0xffff999f,0xff66d3bb,0xffd7dbe3};
  int[] bright={0xff527000,0xff245c9e,0xff006773,0xff6941a0,0xffa43e00,0xffa21c31,0xff08705b,0xff525966};
  int[] vals=light?new int[]{0xfff8f8fa,0xffffffff,0xffffffff,0xff191b20,0xff4b505b,bright[i],0xffadb2bc,0xff7d8795,bright[i],0xffa65b07,0xffb22e60,0xff087964,0xff58760e,0xff275ea7,0xff7954aa,0xff926700,0xff087985,0xff191b20,0xffffffff}:new int[]{0xff06070a,0xff101116,0xff1a1b22,0xfff4f4f7,0xffb8bac5,dark[i],0xff4a4b55,0xff7b8792,dark[i],0xfff0a34a,0xffed779b,0xff66d3bb,0xffb3df5e,0xff85baff,0xffd5a5ff,0xffffd66b,0xff80dce5,0xfff4f4f7,0xff1a1b22};
  var m=new LinkedHashMap<String,Integer>();for(int k=0;k<ROLES.length;k++)m.put(ROLES[k],vals[k]);return new SmartTheme(name+" "+(light?"claro":"oscuro"),light,m,100,100,7);
 }
 static String hex(int c){return String.format(Locale.ROOT,"#%06X",c&0xffffff);}
 static int parse(String s){require(s!=null&&s.matches("#[0-9a-fA-F]{6}"),"Usa #RRGGBB");return 0xff000000|Integer.parseInt(s.substring(1),16);}
 String encode(){try{
  JSONObject o=new JSONObject();o.put("version",1);o.put("name",name);o.put("light",light);o.put("density",density);o.put("textScale",textScale);o.put("radius",radius);
  JSONObject c=new JSONObject();for(String r:ROLES)c.put(r,hex(color(r)));o.put("colors",c);return o.toString();
 }catch(JSONException e){throw new IllegalArgumentException(e);}}
 static int integer(JSONObject o,String key)throws JSONException{Object v=o.get(key);require(v instanceof Integer,"Entero requerido: "+key);return (Integer)v;}
 static SmartTheme decode(String raw){try{
  require(raw!=null&&raw.length()<=LIMIT,"Tema demasiado grande");new Strict(raw).validate();JSONTokener tok=new JSONTokener(raw);Object val=tok.nextValue();require(val instanceof JSONObject&&tok.nextClean()==0,"JSON inválido");
  JSONObject o=(JSONObject)val;require(keys(o).equals(Set.of("version","name","light","density","textScale","radius","colors"))&&integer(o,"version")==1,"Esquema .seqtheme v1");
  require(o.get("name") instanceof String&&o.get("light") instanceof Boolean,"Tipos de tema");JSONObject c=o.getJSONObject("colors");require(keys(c).equals(Set.of(ROLES)),"Roles");
  var m=new LinkedHashMap<String,Integer>();for(String r:ROLES){require(c.get(r) instanceof String,"Color");m.put(r,parse(c.getString(r)));}
  return new SmartTheme(o.getString("name"),o.getBoolean("light"),m,integer(o,"density"),integer(o,"textScale"),integer(o,"radius"));
 }catch(JSONException e){throw new IllegalArgumentException("Tema inválido",e);}}
 // Reject Android JSON's permissive extensions, duplicates, arrays and excessive nesting.
 static final class Strict{
  final String raw;int pos;Strict(String r){raw=r;}
  void ws(){while(pos<raw.length()&&" \t\r\n".indexOf(raw.charAt(pos))>=0)pos++;}
  boolean eat(char ch){ws();if(pos<raw.length()&&raw.charAt(pos)==ch){pos++;return true;}return false;}
  void expect(char c){require(eat(c),"JSON estricto: "+c);}
  String string(){ws();int start=pos;expect('"');while(pos<raw.length()){char ch=raw.charAt(pos++);if(ch=='"'){try{return (String)new JSONTokener(raw.substring(start,pos)).nextValue();}catch(JSONException e){throw new IllegalArgumentException(e);}}require(ch>=32,"Control JSON");if(ch=='\\'){require(pos<raw.length(),"Escape truncado");char next=raw.charAt(pos++);require("\"\\/bfnrtu".indexOf(next)>=0,"Escape JSON");if(next=='u'){require(pos+4<=raw.length()&&raw.substring(pos,pos+4).matches("[0-9a-fA-F]{4}"),"Escape Unicode");pos+=4;}}}throw new IllegalArgumentException("Cadena truncada");}
  void value(int depth){ws();require(pos<raw.length(),"Valor ausente");char ch=raw.charAt(pos);if(ch=='{'){object(depth);return;}if(ch=='"'){string();return;}if(raw.startsWith("true",pos)){pos+=4;return;}if(raw.startsWith("false",pos)){pos+=5;return;}int a=pos;if(ch=='-')pos++;require(pos<raw.length()&&raw.charAt(pos)>='0'&&raw.charAt(pos)<='9',"Número");if(raw.charAt(pos)=='0')pos++;else while(pos<raw.length()&&raw.charAt(pos)>='0'&&raw.charAt(pos)<='9')pos++;require(pos-a<=11,"Número demasiado largo");}
  void object(int depth){require(depth<=1,"Profundidad JSON");expect('{');Set<String> found=new HashSet<>();if(eat('}'))return;do{String key=string();require(found.add(key),"Clave duplicada: "+key);expect(':');value(depth+1);}while(eat(','));expect('}');}
  void validate(){object(0);ws();require(pos==raw.length(),"Contenido adicional");}
 }
 static Set<String> keys(JSONObject o){var keys=new HashSet<String>();o.keys().forEachRemaining(keys::add);return keys;}
}
