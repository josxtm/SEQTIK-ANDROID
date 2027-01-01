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
 final Studio s;int style=0;StylePalettes palettes=StylePalettes.initial();SmartTheme current=palettes.actual(),saved=current,pending;
 static final String PALETTE_STATE="palettes-v1";String preserveLegacyActive,preserveBrokenState,preserveBrokenLibrary;
 final LinkedHashMap<String,SmartTheme> library=new LinkedHashMap<>();
 AppearanceUi(Studio s){this.s=s;}
 SharedPreferences prefs(){return s.getSharedPreferences("smart-themes",0);}
 void restore(){
  var pref=prefs();String legacy=pref.getString("active",""),raw=pref.getString(PALETTE_STATE,"");
  SmartTheme old=HybridTheme.factory(0,null,null);boolean oldValid=false;
  try{if(!legacy.isEmpty()){old=SmartTheme.decode(legacy);oldValid=true;}else if(s.getPreferences(0).contains("light")){old=SmartTheme.preset(s.light,s.light?"Naranja":"Lima");oldValid=true;}}catch(Exception invalid){preserveLegacyActive=legacy;}
  int selected=Math.max(0,Math.min(8,pref.getInt("style",HybridTheme.styleIndex(old))));
  if(!raw.isEmpty()){
   try{palettes=StylePalettes.decode(raw);}catch(Exception invalid){preserveBrokenState=raw;palettes=oldValid?StylePalettes.migrate(selected,old):StylePalettes.initial().select(selected);}
  }else{if(!legacy.isEmpty())preserveLegacyActive=legacy;palettes=oldValid?StylePalettes.migrate(selected,old):StylePalettes.initial().select(selected);}
  // Read every valid named theme independently; retain the raw library if any
  // entry was damaged so a later repair can recover it.
  String named=pref.getString("library","[]");
  try{JSONArray a=new JSONArray(named);for(int i=0;i<Math.min(MAX,a.length());i++){try{SmartTheme t=SmartTheme.decode(a.getString(i));library.putIfAbsent(t.name(),t);}catch(Exception invalid){preserveBrokenLibrary=named;}}if(a.length()>MAX)preserveBrokenLibrary=named;}catch(Exception invalid){preserveBrokenLibrary=named;}
  style=palettes.style();saved=current=palettes.actual();s.light=current.light();
 }
 void refresh(){s.light=current.light();if(s.screen!=null)s.screen.invalidate();if(s.dock!=null){for(var e:s.dock.entries.values())e.dialog.retheme();s.dock.refresh();}if(s.pads.bank!=null)s.pads.refreshControls();if(s.pads.grid!=null)s.pads.grid.invalidate();}
 void apply(SmartTheme t){current=t;refresh();}
 void checkDraft(StylePalettes origin){SmartTheme.require(palettes==origin,"Ha cambiado el estilo o tema; vuelve a abrir el editor");}
 void setPalette(StylePalettes next){
  SmartTheme theme=next.actual();writeState(next,theme);boolean geometry=next.style()!=style;if(geometry){if(s.screen!=null)s.screen.profileChanged();if(s.pads!=null)s.pads.cancel();}
  // No transport, project, undo, instrument or audio restart here.
  palettes=next;style=next.style();saved=theme;apply(saved);s.saveGuiPreferences();if(geometry&&s.dock!=null)s.dock.reflowStyle();
 }
 void selectStyle(int index){setPalette(palettes.select(index));}
 void restoreOriginal(){setPalette(palettes.original());s.msg("Colores originales de "+HybridTheme.STYLES[style]+" · personalización conservada");}
 void recoverPersonal(){setPalette(palettes.recover());}
 void persist(){writeState(palettes,saved);s.saveGuiPreferences();}
 void writeState(StylePalettes state,SmartTheme theme){
  JSONArray a=new JSONArray();for(var t:library.values())a.put(t.encode());
  var pref=prefs();var editor=pref.edit().putInt("style",state.style()).putString("active",theme.encode()).putString(PALETTE_STATE,state.encode()).putString("library",a.toString());
  if(preserveLegacyActive!=null&&!pref.contains("legacy-active-r3"))editor.putString("legacy-active-r3",preserveLegacyActive);
  if(preserveBrokenState!=null&&!pref.contains("palette-state-recovery"))editor.putString("palette-state-recovery",preserveBrokenState);
  if(preserveBrokenLibrary!=null&&!pref.contains("theme-library-recovery"))editor.putString("theme-library-recovery",preserveBrokenLibrary);
  if(!editor.commit())throw new IllegalArgumentException("No se guardó el tema");
 }
 void activate(SmartTheme t){setPalette(palettes.personalize(t));}
 void setMode(boolean light){activate(SmartTheme.preset(light,light?"Naranja":"Lima"));}
 void menu(){
  SeqDialog d=new SeqDialog(s,"APARIENCIA · Mis temas",true);d.floating("appearance");d.paragraph("Estilo: "+HybridTheme.STYLES[style]+" · "+(palettes.personalized()?"Personalizados":"Colores originales del estilo")+" · "+saved.name());
  paletteChoices(d,this::menu);
  d.grid(List.of(SeqDialog.card("Estilos HYBRID · MONOCHROME","theme",this::styles),SeqDialog.card("Acento independiente","theme",this::accent),SeqDialog.card("Modo oscuro","moon",()->presets(false)),SeqDialog.card("Modo claro","sun",()->presets(true)),SeqDialog.card("Editar apariencia","params",()->editor(saved,"")),SeqDialog.card("Mis temas","tracks",this::personal),SeqDialog.card("Importar .seqtheme","open",this::importFile),SeqDialog.card("Exportar tema activo","save",()->exportFile(saved)),SeqDialog.card("Restaurar colores originales del estilo","home",()->{restoreOriginal();menu();}),SeqDialog.card("Dock","settings",()->s.dock.settings()),SeqDialog.card("Colores de pista de fábrica","theme",this::resetTrackColors)),4);d.showWindow();
 }
 void paletteChoices(SeqDialog d,Runnable reopen){
  d.grid(List.of(SeqDialog.caption("Colores originales del estilo","Sin heredar otros estilos","theme",!palettes.personalized(),()->{restoreOriginal();reopen.run();}),
    palettes.hasPersonalization()?SeqDialog.caption("Personalizados","Recuperar los de este estilo","params",palettes.personalized(),()->{recoverPersonal();reopen.run();}):SeqDialog.optional("Personalizados","params",false,"Sin personalización guardada",()->{})),2);
 }
 void styles(){SeqDialog d=new SeqDialog(s,"HYBRID · Estilos",true);d.floating("hybrid-styles");ArrayList<SeqDialog.Card> a=new ArrayList<>();
  for(int i:StyleFace.ORDER){int k=i;SmartTheme t=StylePalettes.factory(i,palettes.density(),palettes.textScale());a.add(SeqDialog.caption(t.name(),StyleFace.LABEL[k],"face"+k,style==k,()->{selectStyle(k);styles();}));}
  d.grid(a.subList(0,1),1);d.grid(a.subList(1,a.size()),2);d.label("PALETA DE "+HybridTheme.STYLES[style]);paletteChoices(d,this::styles);d.paragraph("Al elegir cualquier estilo se cargan todos sus colores originales. Recupera los personalizados solo si lo deseas. Restaurar no borra temas ni colores de pistas o pads.");d.showWindow();
 }
 void previewCanvas(SmartTheme t){current=t;s.light=t.light();if(s.screen!=null)s.screen.invalidate();if(s.dock!=null){s.dock.root.setBackgroundColor(t.color("background"));s.dock.workspace.setBackgroundColor(t.color("background"));}}
 void accent(){StylePalettes origin=palettes;SmartTheme before=saved;HybridColorPicker.show(s,"Acento · "+HybridTheme.STYLES[style],before.color("accent"),color->{checkDraft(origin);activate(HybridTheme.accent(before,color));},color->{if(palettes==origin)previewCanvas(HybridTheme.accent(before,color));},()->{if(palettes==origin)apply(saved);});}
 int trackColorValue(int lane){int base=current.color("track"+(lane%8));if(lane>=8)base=HybridTheme.blend(base,current.color("text"),.27f);return prefs().getInt("track-color-"+lane,base);}
 void trackColor(int lane){HybridColorPicker.show(s,"Color de pista "+(lane+1)+" · preferencia visual local",trackColorValue(lane),color->{prefs().edit().putInt("track-color-"+lane,color).apply();refresh();});}
 void resetTrackColors(){var e=prefs().edit();for(int i=0;i<CoreLimits.TRACKS;i++)e.remove("track-color-"+i);e.apply();refresh();s.msg("Colores del tema restaurados");}
 void presets(boolean light){SeqDialog d=new SeqDialog(s,light?"Temas claros":"Temas oscuros",true);d.floating("theme-presets");ArrayList<SeqDialog.Card> a=new ArrayList<>();for(String p:SmartTheme.PRESETS){SmartTheme t=SmartTheme.preset(light,p);a.add(SeqDialog.caption(p,SmartTheme.hex(t.color("accent")),"theme",saved.equals(t),()->{activate(t);menu();}));}d.grid(a,4);d.showWindow();}
 void personal(){SeqDialog d=new SeqDialog(s,"MIS TEMAS · "+library.size()+"/"+MAX,true);d.floating("themes");ArrayList<SeqDialog.Card> a=new ArrayList<>();for(SmartTheme t:library.values())a.add(SeqDialog.caption(t.name(),t.light()?"Claro":"Oscuro","theme",saved.equals(t),()->manage(t)));if(a.isEmpty())d.paragraph("Crea un tema a partir del activo.");else d.grid(a,4);d.grid(List.of(SeqDialog.card("Crear","new",()->editor(saved,"")),SeqDialog.card("Importar","open",this::importFile)),2);d.showWindow();}
 void manage(SmartTheme t){SeqDialog d=new SeqDialog(s,t.name(),true);d.floating("theme-detail");d.grid(List.of(SeqDialog.card("Activar","theme",()->{activate(t);personal();}),SeqDialog.card("Editar","edit",()->editor(t,t.name())),SeqDialog.card("Duplicar","copy",()->editor(t,"")),SeqDialog.card("Exportar","save",()->exportFile(t)),SeqDialog.card("Eliminar","erase",()->{SeqDialog c=new SeqDialog(s,"Eliminar tema");c.paragraph("Solo la entrada del tema personal "+t.name()+"; la copia personalizada por estilo se conserva y ningún proyecto cambia.");c.footer("Eliminar",()->{library.remove(t.name());persist();personal();});c.showWindow();})),3);d.showWindow();}
 static String unique(Map<String,SmartTheme> map,String name){if(!map.containsKey(name))return name;for(int i=2;i<=MAX+2;i++){String base=name.substring(0,Math.min(name.length(),40))+" ("+i+")";if(!map.containsKey(base))return base;}throw new IllegalArgumentException("Sin nombre libre");}
 void store(SmartTheme t,String replacing){
  if(!replacing.isEmpty()&&!replacing.equals(t.name())){SmartTheme.require(!library.containsKey(t.name()),"Ya existe ese nombre");library.remove(replacing);}
  else if(replacing.isEmpty())t=t.rename(unique(library,t.name()));
  SmartTheme.require(library.containsKey(t.name())||library.size()<MAX,"Máximo 24 temas");
  library.put(t.name(),t);activate(t);
 }
 // All edits remain in a reversible draft until explicit Guardar. The editor itself is modal.
 void editor(SmartTheme initial,String replacing){
  StylePalettes origin=palettes;final SmartTheme[] draft={initial}; final Map<String,EditText> inputs=new LinkedHashMap<>();SeqDialog d=new SeqDialog(s,"EDITOR DE TEMA",true);d.floating("theme-editor");
  d.paragraph("Ajusta HEX o abre la rueda HSV. La vista del DAW cambia como previsualización. Cancelar restaura el tema anterior.");
  EditText name=d.input(replacing.isEmpty()?initial.name()+" copia":initial.name());d.add(name);
  for(String role:SmartTheme.ROLES){
   LinearLayout row=new LinearLayout(s);TextView title=d.text(role,14,d.fg,true);EditText hex=d.input(SmartTheme.hex(initial.color(role)));hex.setSelectAllOnFocus(true);inputs.put(role,hex);
   row.addView(title,new LinearLayout.LayoutParams(0,-2,1));row.addView(hex,new LinearLayout.LayoutParams(0,-2,1));
   TextView set=d.button("Vista",false);row.addView(set,new LinearLayout.LayoutParams(d.dp(78),-2));
   set.setOnClickListener(v->s.safe(()->{checkDraft(origin);draft[0]=draft[0].withColor(role,SmartTheme.parse(hex.getText().toString()));apply(draft[0]);}));
   TextView rgb=d.button("◉",false);rgb.setContentDescription("Rueda de color "+role);row.addView(rgb,new LinearLayout.LayoutParams(d.dp(48),-2));rgb.setOnClickListener(v->s.safe(()->s.dock.navigate(d.panelKey,()->{checkDraft(origin);SmartTheme before=draft[0];HybridColorPicker.show(s,"Color · "+role,before.color(role),color->{checkDraft(origin);draft[0]=before.withColor(role,color);hex.setText(SmartTheme.hex(color));apply(draft[0]);},color->{if(palettes==origin)try{previewCanvas(before.withColor(role,color));}catch(IllegalArgumentException invalid){}},()->{if(palettes==origin)apply(before);});})));d.add(row);
  }
  SeekBar density=d.seek(80,120,initial.density()),size=d.seek(85,125,initial.textScale()),radius=d.seek(0,24,initial.radius());d.label("Densidad 80–120%");d.add(density);d.label("Texto 85–125%");d.add(size);d.label("Esquinas 0–24");d.add(radius);
  TextView preview=d.button("Previsualizar medidas",false);preview.setOnClickListener(v->s.safe(()->{checkDraft(origin);draft[0]=draft[0].metrics(80+density.getProgress(),85+size.getProgress(),radius.getProgress());apply(draft[0]);}));d.add(preview);
  d.setOnDismissListener(x->{if(palettes==origin)apply(saved);});
  TextView save=d.button("Guardar tema",true);save.setOnClickListener(v->s.safe(()->{checkDraft(origin);var colors=new LinkedHashMap<String,Integer>();for(var entry:inputs.entrySet())colors.put(entry.getKey(),SmartTheme.parse(entry.getValue().getText().toString()));SmartTheme t=new SmartTheme(name.getText().toString().trim(),initial.light(),colors,80+density.getProgress(),85+size.getProgress(),radius.getProgress());store(t,replacing);d.dismiss();menu();}));d.add(save);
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
