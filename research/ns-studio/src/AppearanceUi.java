// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.widget.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class AppearanceUi {
 static final int OPEN=601,EXPORT=602,MAX=24;
 final Studio s;SmartTheme current=SmartTheme.preset(false,"Lima"),saved=current,pending;
 final LinkedHashMap<String,SmartTheme> library=new LinkedHashMap<>();
 AppearanceUi(Studio s){this.s=s;}
 SharedPreferences prefs(){return s.getSharedPreferences("smart-themes",0);}
 void restore(){
  try{String active=prefs().getString("active","");if(!active.isEmpty())current=SmartTheme.decode(active);else current=SmartTheme.preset(s.light,s.light?"Naranja":"Lima");
   JSONArray a=new JSONArray(prefs().getString("library","[]"));for(int i=0;i<Math.min(MAX,a.length());i++){SmartTheme t=SmartTheme.decode(a.getString(i));library.putIfAbsent(t.name(),t);}
  }catch(Exception e){current=SmartTheme.preset(s.light,s.light?"Naranja":"Lima");library.clear();}
  saved=current;s.light=current.light();
 }
 void refresh(){s.light=current.light();if(s.screen!=null)s.screen.invalidate();if(s.dock!=null){for(var e:s.dock.entries.values())e.dialog.retheme();s.dock.refresh();}if(s.pads.bank!=null)s.pads.refreshControls();if(s.pads.grid!=null)s.pads.grid.invalidate();}
 void apply(SmartTheme t){current=t;refresh();}
 void persist(){JSONArray a=new JSONArray();for(var t:library.values())a.put(t.encode());if(!prefs().edit().putString("active",saved.encode()).putString("library",a.toString()).commit())throw new IllegalArgumentException("No se guardó el tema");s.saveGuiPreferences();}
 void activate(SmartTheme t){saved=t;apply(t);persist();}
 void setMode(boolean light){activate(SmartTheme.preset(light,light?"Naranja":"Lima"));}
 void menu(){
  SeqDialog d=new SeqDialog(s,"APARIENCIA · Mis temas",true);d.floating("appearance");d.paragraph("Activo: "+saved.name()+" · temas locales, sin modificar proyectos.");
  d.grid(List.of(SeqDialog.card("Modo oscuro","moon",()->presets(false)),SeqDialog.card("Modo claro","sun",()->presets(true)),SeqDialog.card("Editar apariencia","params",()->editor(saved,"")),SeqDialog.card("Mis temas","tracks",this::personal),SeqDialog.card("Importar .seqtheme","open",this::importFile),SeqDialog.card("Exportar tema activo","save",()->exportFile(saved)),SeqDialog.card("Restaurar fábrica","home",()->activate(SmartTheme.preset(s.light,s.light?"Naranja":"Lima"))),SeqDialog.card("Dock","settings",()->s.dock.settings())),4);d.showWindow();
 }
 void presets(boolean light){SeqDialog d=new SeqDialog(s,light?"Temas claros":"Temas oscuros",true);d.floating("theme-presets");ArrayList<SeqDialog.Card> a=new ArrayList<>();for(String p:SmartTheme.PRESETS){SmartTheme t=SmartTheme.preset(light,p);a.add(SeqDialog.caption(p,SmartTheme.hex(t.color("accent")),"theme",saved.equals(t),()->{activate(t);menu();}));}d.grid(a,4);d.showWindow();}
 void personal(){SeqDialog d=new SeqDialog(s,"MIS TEMAS · "+library.size()+"/"+MAX,true);d.floating("themes");ArrayList<SeqDialog.Card> a=new ArrayList<>();for(SmartTheme t:library.values())a.add(SeqDialog.caption(t.name(),t.light()?"Claro":"Oscuro","theme",saved.equals(t),()->manage(t)));if(a.isEmpty())d.paragraph("Crea un tema a partir del activo.");else d.grid(a,4);d.grid(List.of(SeqDialog.card("Crear","new",()->editor(saved,"")),SeqDialog.card("Importar","open",this::importFile)),2);d.showWindow();}
 void manage(SmartTheme t){SeqDialog d=new SeqDialog(s,t.name(),true);d.floating("theme-detail");d.grid(List.of(SeqDialog.card("Activar","theme",()->{activate(t);personal();}),SeqDialog.card("Editar","edit",()->editor(t,t.name())),SeqDialog.card("Duplicar","copy",()->editor(t,"")),SeqDialog.card("Exportar","save",()->exportFile(t)),SeqDialog.card("Eliminar","erase",()->{SeqDialog c=new SeqDialog(s,"Eliminar tema");c.paragraph("Solo el tema personal "+t.name()+"; ningún proyecto cambia.");c.footer("Eliminar",()->{library.remove(t.name());if(saved.equals(t))activate(SmartTheme.preset(t.light(),t.light()?"Naranja":"Lima"));else persist();personal();});c.showWindow();})),3);d.showWindow();}
 static String unique(Map<String,SmartTheme> map,String name){if(!map.containsKey(name))return name;for(int i=2;i<=MAX+2;i++){String base=name.substring(0,Math.min(name.length(),40))+" ("+i+")";if(!map.containsKey(base))return base;}throw new IllegalArgumentException("Sin nombre libre");}
 void store(SmartTheme t,String replacing){
  if(!replacing.isEmpty()&&!replacing.equals(t.name())){SmartTheme.require(!library.containsKey(t.name()),"Ya existe ese nombre");library.remove(replacing);}
  else if(replacing.isEmpty())t=t.rename(unique(library,t.name()));
  SmartTheme.require(library.containsKey(t.name())||library.size()<MAX,"Máximo 24 temas");
  library.put(t.name(),t);activate(t);
 }
 // All edits remain in a reversible draft until explicit Guardar. The editor itself is modal.
 void editor(SmartTheme initial,String replacing){
  final SmartTheme[] draft={initial}; final Map<String,EditText> inputs=new LinkedHashMap<>();SeqDialog d=new SeqDialog(s,"EDITOR DE TEMA",true);d.floating("theme-editor");
  d.paragraph("Ajusta HEX o desliza RGB. La vista del DAW cambia como previsualización. Cancelar restaura el tema anterior.");
  EditText name=d.input(replacing.isEmpty()?initial.name()+" copia":initial.name());d.add(name);
  for(String role:SmartTheme.ROLES){
   LinearLayout row=new LinearLayout(s);TextView title=d.text(role,14,d.fg,true);EditText hex=d.input(SmartTheme.hex(initial.color(role)));hex.setSelectAllOnFocus(true);inputs.put(role,hex);
   row.addView(title,new LinearLayout.LayoutParams(0,-2,1));row.addView(hex,new LinearLayout.LayoutParams(0,-2,1));
   TextView set=d.button("Vista",false);row.addView(set,new LinearLayout.LayoutParams(d.dp(78),-2));
   set.setOnClickListener(v->s.safe(()->{draft[0]=draft[0].withColor(role,SmartTheme.parse(hex.getText().toString()));apply(draft[0]);}));
   TextView rgb=d.button("RGB",false);row.addView(rgb,new LinearLayout.LayoutParams(d.dp(66),-2));rgb.setOnClickListener(v->{
    SeqDialog pick=new SeqDialog(s,"Color · "+role,true);int old=draft[0].color(role);SeekBar r=pick.seek(0,255,old>>16&255),g=pick.seek(0,255,old>>8&255),b=pick.seek(0,255,old&255);
    pick.label("Rojo");pick.add(r);pick.label("Verde");pick.add(g);pick.label("Azul");pick.add(b);
    pick.footer("Previsualizar",()->{int color=0xff000000|r.getProgress()<<16|g.getProgress()<<8|b.getProgress();draft[0]=draft[0].withColor(role,color);hex.setText(SmartTheme.hex(color));apply(draft[0]);});pick.showWindow();
   });d.add(row);
  }
  SeekBar density=d.seek(80,120,initial.density()),size=d.seek(85,125,initial.textScale()),radius=d.seek(0,24,initial.radius());d.label("Densidad 80–120%");d.add(density);d.label("Texto 85–125%");d.add(size);d.label("Esquinas 0–24");d.add(radius);
  TextView preview=d.button("Previsualizar medidas",false);preview.setOnClickListener(v->s.safe(()->{draft[0]=draft[0].metrics(80+density.getProgress(),85+size.getProgress(),radius.getProgress());apply(draft[0]);}));d.add(preview);
  d.setOnDismissListener(x->apply(saved));
  TextView save=d.button("Guardar tema",true);save.setOnClickListener(v->s.safe(()->{var colors=new LinkedHashMap<String,Integer>();for(var entry:inputs.entrySet())colors.put(entry.getKey(),SmartTheme.parse(entry.getValue().getText().toString()));SmartTheme t=new SmartTheme(name.getText().toString().trim(),initial.light(),colors,80+density.getProgress(),85+size.getProgress(),radius.getProgress());store(t,replacing);d.dismiss();menu();}));d.add(save);
  d.showWindow();
 }
 void importFile(){s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),OPEN);}
 void exportFile(SmartTheme t){pending=t;s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),EXPORT);}
 static void local(Uri u){SmartTheme.require(u!=null&&"content".equals(u.getScheme())&&"com.android.externalstorage.documents".equals(u.getAuthority())&&DocumentsContract.getDocumentId(u).startsWith("primary:")&&BackupTransfer.localTreeId(DocumentsContract.getDocumentId(u)),"Solo almacenamiento local interno");}
 boolean handle(int request,int result,Intent data){
  if(request!=OPEN&&request!=EXPORT)return false;SmartTheme t=pending;pending=null;if(result!=Activity.RESULT_OK||data==null)return true;
  s.safe(()->{Uri u=data.getData();
   if(request==OPEN){local(u);byte[] b=Plan.read(s.getContentResolver().openInputStream(u),SmartTheme.LIMIT);SmartTheme imported=SmartTheme.decode(new String(b,StandardCharsets.UTF_8));store(imported,"");s.msg("Tema importado sin sobrescribir");personal();}
   else {SmartTheme.require(t!=null,"Sin tema pendiente");byte[] b=t.encode().getBytes(StandardCharsets.UTF_8);
    ProjectBackupUi.Saf folder=new ProjectBackupUi.Saf(s.getContentResolver(),u);
    String base=t.name().replaceAll("[^\\p{L}0-9 _-]","_").trim();if(base.isEmpty())base="Tema";if(base.length()>48)base=base.substring(0,48).trim();
    String target=base+".seqtheme";for(int i=2;folder.contains(target)&&i<=100;i++)target=base.substring(0,Math.min(base.length(),40))+"-"+i+".seqtheme";
    folder.publishTheme(target,b);
    SmartTheme.require(SmartTheme.decode(new String(Plan.read(folder.read(target),SmartTheme.LIMIT),StandardCharsets.UTF_8)).equals(t),"Escritura no verificada");
    s.msg("Tema exportado y releído: "+target);
   }
  });return true;
 }
}
