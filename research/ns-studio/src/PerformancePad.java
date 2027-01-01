// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Pointer-specific contacts; no synthetic audio or parallel DSP owner. */
final class PerformancePad {
 static final int IMPORT=631,EXPORT=632;
 final Studio s;PadConfig.Bank bank,pending;final LinkedHashMap<String,PadConfig.Bank> library=new LinkedHashMap<>();Grid grid;boolean rec;
 final Map<Integer,Held> held=new LinkedHashMap<>();final Set<Integer> padTokens=new HashSet<>();
 final Map<Integer,List<Plan.Note>> recorded=new LinkedHashMap<>();
 record Held(PadConfig.Pad pad,int token,Output output,Output.Stamp stamp,boolean record){}
 PerformancePad(Studio s){this.s=s;}
 void load(){
  if(bank!=null)return;
  try{bank=PadConfig.decode(s.getSharedPreferences("performance-pad",0).getString("bank",""));}catch(Exception e){bank=PadConfig.initial(s.project,8);}
  try{var a=new org.json.JSONArray(s.getSharedPreferences("performance-pad",0).getString("library","[]"));for(int i=0;i<Math.min(a.length(),24);i++){var b=PadConfig.decode(a.getString(i));library.putIfAbsent(b.name(),b);}}catch(Exception e){library.clear();}
 }
 void save()throws Exception{save(bank);}
 void save(PadConfig.Bank candidate)throws Exception{var a=new org.json.JSONArray();for(var b:library.values())a.put(PadConfig.encode(b));req(s.getSharedPreferences("performance-pad",0).edit().putString("bank",PadConfig.encode(candidate)).putString("library",a.toString()).commit(),"No se guardó el banco");}
 void storeBank()throws Exception{req(library.size()<24||library.containsKey(bank.name()),"Máximo 24 bancos");
  if(library.containsKey(bank.name())){SeqDialog d=new SeqDialog(s,"Actualizar banco");d.paragraph("Sustituye solamente la configuración guardada "+bank.name()+".");d.footer("Guardar",()->{library.put(bank.name(),bank);save();s.msg("Banco guardado");});d.showWindow();}
  else{library.put(bank.name(),bank);save();s.msg("Banco guardado");}
 }
 void banks(){
  SeqDialog d=new SeqDialog(s,"Bancos locales de pads",true);d.floating("pad-banks");
  if(library.isEmpty())d.paragraph("Aún no tienes bancos guardados.");
  var a=new ArrayList<SeqDialog.Card>();for(var b:library.values())a.add(SeqDialog.caption(b.name(),b.pads().size()+" pads","DRUM",bank.equals(b),()->{replace(b);menu();}));d.grid(a,3);
  d.grid(List.of(SeqDialog.card("Guardar configuración","save",this::storeBank)),1);d.showWindow();
 }
 void replace(PadConfig.Bank b)throws Exception{save(b);cancel();s.stopPadAudition();bank=b;if(grid!=null){grid.requestLayout();grid.invalidate();}if(s.dock!=null){var e=s.dock.entries.get("performance-pad");if(e!=null)s.dock.apply(e,s.dock.bounds(e));}if(grid!=null&&grid.isShown())s.warmPad();}
 Set<Integer> routes(Plan p){
  if(bank==null)return Set.of();Set<Integer> set=new TreeSet<>();for(var a:bank.pads())if(a.matches(p))set.add(a.lane());return set;
 }
 int dp(float v){return Math.max(1,Math.round(v*s.getResources().getDisplayMetrics().density));}
 TextView compact(SeqDialog d,String text,String desc,Studio.Action action){
  TextView v=d.text(text,14,d.fg,true);v.setGravity(Gravity.CENTER);v.setSingleLine();v.setMinWidth(dp(48));v.setMinHeight(dp(48));
  v.setContentDescription(desc);v.setOnClickListener(x->s.safe(()->{if(d.internal)s.dock.navigate(d.panelKey,action);else action.run();}));return v;
 }
 View icon(SeqDialog d,String title,String glyph,Studio.Action action){
  FrameLayout box=new FrameLayout(s);SeqDialog.Icon v=d.new Icon(SeqDialog.card(title,glyph,action));box.addView(v,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
  box.setContentDescription(title);box.setOnClickListener(x->s.safe(()->s.dock.navigate(d.panelKey,action)));box.setOnLongClickListener(x->{s.msg(title);return true;});return box;
 }
 void addIcon(LinearLayout line,SeqDialog d,String title,String glyph,Studio.Action action){line.addView(icon(d,title,glyph,action),new LinearLayout.LayoutParams(dp(48),dp(48)));}
 LinearLayout line(){LinearLayout r=new LinearLayout(s);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
 String quantLabel(){return bank.quant()==0?"OFF":"1/"+(3840/bank.quant());}
 void quantMenu()throws Exception{
  SeqDialog d=new SeqDialog(s,"Cuantización de pads",true);d.floating("pad-quant");
  d.grid(Arrays.stream(new int[]{0,960,480,240,120}).mapToObj(q->SeqDialog.caption(q==0?"OFF":"1/"+(3840/q),"","",bank.quant()==q,()->{replace(new PadConfig.Bank(bank.name(),bank.pads(),q,bank.overdub()));if(s.dock!=null){var entry=s.dock.entries.get(d.panelKey);if(entry!=null)s.dock.back(entry);}d.dismiss();refreshControls();})).toList(),5);d.showWindow();
 }
 TextView countText,quantText,recText,overdubText;final Map<Integer,TextView> shortcuts=new LinkedHashMap<>();
 void refreshControls(){for(var e:shortcuts.entrySet()){e.getValue().setTextColor(e.getKey()==bank.pads().size()?s.appearance.current.color("accent"):s.appearance.current.color("text"));e.getValue().setSelected(e.getKey()==bank.pads().size());}if(countText!=null)countText.setText(""+bank.pads().size());if(quantText!=null)quantText.setText(quantLabel());if(recText!=null){android.text.SpannableString label=new android.text.SpannableString(rec?"● REC":"○ REC");label.setSpan(new android.text.style.ForegroundColorSpan(0xffff6666),0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);recText.setText(label);recText.setTextColor(s.appearance.current.color("text"));}if(overdubText!=null){overdubText.setText(bank.overdub()?"OD✓":"OD");overdubText.setSelected(bank.overdub());overdubText.setTextColor(bank.overdub()?s.appearance.current.color("accent"):s.appearance.current.color("muted"));}}
 void count(int k)throws Exception{
  k=Math.max(4,Math.min(16,k));if(k==bank.pads().size())return;
  ArrayList<PadConfig.Pad> a=new ArrayList<>(bank.pads());var defaults=PadConfig.initial(s.project,k);
  while(a.size()<k)a.add(defaults.pads().get(a.size()));while(a.size()>k)a.remove(a.size()-1);
  replace(new PadConfig.Bank(bank.name(),a,bank.quant(),bank.overdub()));refreshControls();
 }
 void menu()throws Exception{
  load();cancel();SeqDialog d=new SeqDialog(s,"PERFORMANCE PAD",true);d.floating("performance-pad");
  LinearLayout toolbar=line();
  recText=compact(d,"○ REC","Grabar durante PLAY",()->{rec=!rec;if(!rec)cancel();refreshControls();});
  recText.setOnLongClickListener(v->{s.msg("REC: captura los golpes durante PLAY en la pista asignada.");return true;});
  toolbar.addView(recText,new LinearLayout.LayoutParams(dp(64),dp(48)));
  overdubText=compact(d,"OD","Overdub",()->{replace(new PadConfig.Bank(bank.name(),bank.pads(),bank.quant(),!bank.overdub()));refreshControls();});overdubText.setOnLongClickListener(v->{s.msg("OD añade eventos sin borrar los existentes; OFF reemplaza coincidencias.");return true;});toolbar.addView(overdubText,new LinearLayout.LayoutParams(dp(48),dp(48)));
  toolbar.addView(new View(s),new LinearLayout.LayoutParams(0,1,1));
  quantText=compact(d,quantLabel(),"Cuantización",this::quantMenu);quantText.setOnLongClickListener(v->{s.msg("Cuantización ajusta el tiempo capturado; OFF conserva el tiempo tocado.");return true;});toolbar.addView(quantText,new LinearLayout.LayoutParams(dp(52),dp(48)));
  addIcon(toolbar,d,"Bancos","open",this::banks);addIcon(toolbar,d,"Guardar banco","save",this::storeBank);addIcon(toolbar,d,"Importar","import",this::importBank);addIcon(toolbar,d,"Exportar","export",this::exportBank);
  d.body.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(48)));
  Grid g=new Grid();grid=g;d.body.addView(g,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout bottom=line();bottom.setGravity(Gravity.CENTER);
  bottom.addView(compact(d,"−","Quitar un pad",()->count(bank.pads().size()-1)),new LinearLayout.LayoutParams(dp(48),dp(48)));
  countText=compact(d,"","Cantidad actual",()->{});bottom.addView(countText,new LinearLayout.LayoutParams(dp(48),dp(48)));
  bottom.addView(compact(d,"+","Añadir un pad",()->count(bank.pads().size()+1)),new LinearLayout.LayoutParams(dp(48),dp(48)));
  shortcuts.clear();for(int k:new int[]{4,8,12,16}){TextView key=compact(d,""+k,k+" pads",()->count(k));shortcuts.put(k,key);bottom.addView(key,new LinearLayout.LayoutParams(dp(48),dp(48)));}
  d.body.addView(bottom,new LinearLayout.LayoutParams(-1,dp(48)));refreshControls();
  d.setOnDismissListener(x->{if(grid==g){cancel();grid=null;s.stopPadAudition();}});d.showWindow();if(grid==g)s.safe(s::warmPad);
 }
 void settings(){
  cancel();SeqDialog d=new SeqDialog(s,"PAD · configuración",true);d.floating("pad-settings");
  LinearLayout step=line();step.setGravity(Gravity.CENTER);TextView value=compact(d,""+bank.pads().size(),"Cantidad de pads",()->{});
  step.addView(compact(d,"−","Quitar un pad",()->{count(bank.pads().size()-1);settings();}),new LinearLayout.LayoutParams(dp(48),dp(48)));step.addView(value,new LinearLayout.LayoutParams(dp(48),dp(48)));step.addView(compact(d,"+","Añadir un pad",()->{count(bank.pads().size()+1);settings();}),new LinearLayout.LayoutParams(dp(48),dp(48)));
  for(int k:new int[]{4,8,12,16}){TextView key=compact(d,""+k,k+" pads",()->{count(k);settings();});key.setTextColor(k==bank.pads().size()?d.accent:d.fg);key.setSelected(k==bank.pads().size());step.addView(key,new LinearLayout.LayoutParams(dp(48),dp(48)));}d.add(step);
  d.grid(List.of(SeqDialog.card("Cuantización · "+quantLabel(),"params",this::quantMenu),SeqDialog.card("Nombre del banco","edit",()->s.edit("Banco",bank.name(),n->{replace(new PadConfig.Bank(n,bank.pads(),bank.quant(),bank.overdub()));settings();}))),2);
  d.toggle("Overdub",bank.overdub(),on->s.safe(()->{replace(new PadConfig.Bank(bank.name(),bank.pads(),bank.quant(),on));refreshControls();}));
  ArrayList<SeqDialog.Card> a=new ArrayList<>();for(int i=0;i<bank.pads().size();i++){int k=i;var p=bank.pads().get(i);a.add(SeqDialog.caption(String.format(Locale.ROOT,"%02d · %s",i+1,p.name()),(p.matches(s.project)?s.project.tracks.get(p.lane()).name:"Reasignar")+" · MIDI "+p.pitch(),"padconfig",false,()->assign(k)));}d.grid(a,4);
  d.showWindow();
 }
 void assign(int i){
  var old=bank.pads().get(i);var original=bank;Plan project=s.project;var tracks=List.copyOf(project.tracks);int[] ids=tracks.stream().mapToInt(t->t.id).toArray();String[] files=tracks.stream().map(t->t.file).toArray(String[]::new);
  SeqDialog d=new SeqDialog(s,"Asignación · "+old.name(),true);d.floating("pad-assign");
  EditText name=d.input(old.name()),hex=d.input(SmartTheme.hex(old.color()));name.setHint("Nombre");hex.setHint("HEX");
  for(EditText f:new EditText[]{name,hex}){f.setTextSize(15);f.setPadding(dp(6),0,dp(6),0);}
  CheckBox automatic=new CheckBox(s);automatic.setText("Auto");automatic.setTextColor(d.fg);automatic.setChecked(old.automatic(project));automatic.setContentDescription("Nombre automático según sonido; desactívalo para personalizar");
  TextView swatch=d.text("●",22,old.color(),true);swatch.setGravity(Gravity.CENTER);swatch.setContentDescription("Muestra del color");
  LinearLayout identity=line();identity.addView(name,new LinearLayout.LayoutParams(0,dp(48),1));identity.addView(automatic,new LinearLayout.LayoutParams(dp(85),dp(48)));identity.addView(hex,new LinearLayout.LayoutParams(dp(94),dp(48)));identity.addView(swatch,new LinearLayout.LayoutParams(dp(48),dp(48)));swatch.setContentDescription("Abrir rueda de color del pad");swatch.setOnClickListener(v->s.safe(()->s.dock.navigate(d.panelKey,()->HybridColorPicker.show(s,"Color del pad",SmartTheme.parse(hex.getText().toString()),c->hex.setText(SmartTheme.hex(c))))));d.add(identity);
  Runnable color=()->{try{swatch.setTextColor(SmartTheme.parse(hex.getText().toString()));}catch(RuntimeException invalid){swatch.setTextColor(d.muted);}};
  hex.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence x,int a,int b,int c){}public void onTextChanged(CharSequence x,int a,int b,int c){color.run();}public void afterTextChanged(android.text.Editable e){}});color.run();
  LinearLayout palette=new LinearLayout(s);palette.setOrientation(LinearLayout.VERTICAL);LinearLayout paletteA=line(),paletteB=line();palette.addView(paletteA,new LinearLayout.LayoutParams(-1,dp(48)));palette.addView(paletteB,new LinearLayout.LayoutParams(-1,dp(48)));ArrayList<TextView> chips=new ArrayList<>();for(int c:PadLayout.COLORS){TextView chip=d.text("●",22,c,true);chip.setGravity(Gravity.CENTER);chip.setContentDescription("Color "+SmartTheme.hex(c));chip.setOnClickListener(v->hex.setText(SmartTheme.hex(c)));d.tones.remove(chip);chips.add(chip);paletteA.addView(chip,new LinearLayout.LayoutParams(0,dp(48),1));}paletteB.setVisibility(View.GONE);d.add(palette);d.tones.remove(swatch);
  Spinner route=new Spinner(s);ArrayList<String> lanes=new ArrayList<>();for(var t:tracks)lanes.add(t.name+" · "+(t.pcm()?"PCM":s.instrumentName(t.id)));route.setAdapter(new ArrayAdapter<>(s,android.R.layout.simple_spinner_dropdown_item,lanes));route.setSelection(Math.min(tracks.size()-1,old.lane()));route.setMinimumHeight(dp(48));route.setContentDescription("Pista e instrumento real");
  Spinner sound=new Spinner(s);sound.setMinimumHeight(dp(48));sound.setContentDescription("Sonido de percusión por nombre y MIDI");
  LinearLayout routing=line();routing.addView(route,new LinearLayout.LayoutParams(0,dp(48),1));routing.addView(sound,new LinearLayout.LayoutParams(0,dp(48),1));d.add(routing);
  NumericField pitch=new NumericField(d,0,127,old.pitch(),n->Edit.pitchLabel(tracks.get(Math.max(0,route.getSelectedItemPosition())),n),true);
  NumericField vel=new NumericField(d,1,127,old.velocity(),n->"Velocity "+n,true);
  CheckBox hold=new CheckBox(s);hold.setText("Mantener hasta soltar");hold.setTextColor(d.fg);hold.setChecked(old.hold());hold.setContentDescription("Activado: mantener hasta soltar. Desactivado: golpe único.");
  TextView mode=d.text(old.hold()?"Mantener":"Golpe único",14,d.fg,true);
  hold.setOnCheckedChangeListener((b,on)->mode.setText(on?"Mantener":"Golpe único"));
  LinearLayout modes=line();modes.addView(mode,new LinearLayout.LayoutParams(0,dp(48),1));modes.addView(hold,new LinearLayout.LayoutParams(0,dp(48),2));d.add(modes);
  ArrayList<Integer> choices=new ArrayList<>();boolean[] updating={false};
  String[] customName={old.name()};boolean[] autoBefore={automatic.isChecked()};
  Runnable nameRefresh=()->{name.setEnabled(!automatic.isChecked());if(automatic.isChecked())try{name.setText(PadConfig.soundName(tracks.get(route.getSelectedItemPosition()),pitch.value()));}catch(RuntimeException ignored){}};
  Runnable sync=()->{try{var t=tracks.get(route.getSelectedItemPosition());int n=pitch.value();pitch.label.setText(Edit.pitchLabel(t,n));nameRefresh.run();if(!updating[0]&&sound.getVisibility()==View.VISIBLE){updating[0]=true;int k=choices.indexOf(n);sound.setSelection(Math.max(0,k),false);updating[0]=false;}}catch(RuntimeException invalid){updating[0]=false;}};
  Runnable rebuild=()->{updating[0]=true;var t=tracks.get(Math.max(0,route.getSelectedItemPosition()));choices.clear();ArrayList<String> names=new ArrayList<>();boolean drum=!t.pcm()&&Dsp008Catalog.drum(t.id);sound.setVisibility(drum?View.VISIBLE:View.GONE);if(drum){
   int start=35,end=t.id==Dsp008Catalog.DRUM*256?82:81;
   choices.add(-1);names.add("Nota MIDI manual");
   for(int n=start;n<=end;n++){if(!FmxManifest.note(t.id,n))continue;choices.add(n);names.add(PadConfig.soundName(t,n)+" · MIDI "+n+" · "+Edit.name(n));}
   sound.setAdapter(new ArrayAdapter<>(s,android.R.layout.simple_spinner_dropdown_item,names));try{sound.setSelection(Math.max(0,choices.indexOf(pitch.value())),false);}catch(RuntimeException ignored){}
  }updating[0]=false;sync.run();};
  pitch.changed=sync;automatic.setOnCheckedChangeListener((b,on)->{if(on&&!autoBefore[0])customName[0]=name.getText().toString();if(!on&&autoBefore[0])name.setText(customName[0]);autoBefore[0]=on;nameRefresh.run();});
  route.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> v,View row,int pos,long id){rebuild.run();}public void onNothingSelected(AdapterView<?> v){}});
  sound.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> v,View row,int pos,long id){if(!updating[0]&&pos==sound.getSelectedItemPosition()&&pos>=0&&pos<choices.size()){int n=choices.get(pos);if(n<0)return;try{if(n!=pitch.value())pitch.set(n);}catch(RuntimeException invalid){pitch.set(n);}}}public void onNothingSelected(AdapterView<?> v){}});rebuild.run();
  Studio.Action check=()->{int lane=route.getSelectedItemPosition();req(project==s.project&&bank==original&&lane>=0&&lane<tracks.size()&&lane<project.tracks.size()&&tracks.get(lane)==project.tracks.get(lane)&&ids[lane]==tracks.get(lane).id&&files[lane].equals(tracks.get(lane).file),"Proyecto, banco o pista cambiados");req(pitch.value()!=0||tracks.get(lane).pcm(),"MIDI 0 solo en PCM");req(FmxManifest.note(tracks.get(lane).id,pitch.value()),"DRUM: selecciona una de las ocho notas");};
  d.setOnDismissListener(x->cancel());
  d.footer("Guardar",()->{check.run();int lane=route.getSelectedItemPosition();var t=tracks.get(lane);ArrayList<PadConfig.Pad> a=new ArrayList<>(bank.pads());String label=automatic.isChecked()?PadConfig.soundName(t,pitch.value()):name.getText().toString().trim();a.set(i,new PadConfig.Pad(label,SmartTheme.parse(hex.getText().toString()),lane,t.id,t.file,t.root,pitch.value(),vel.value(),hold.isChecked(),automatic.isChecked()));s.quiet();replace(new PadConfig.Bank(bank.name(),a,bank.quant(),bank.overdub()));d.dismiss();settings();});
  LinearLayout footer=(LinearLayout)d.panel.getChildAt(d.panel.getChildCount()-1);
  TextView preview=d.button("▶ Escuchar",false);preview.setContentDescription("Preescucha el sonido elegido antes de guardar");preview.setOnClickListener(v->s.safe(()->{check.run();int token=s.previewPadAssignment(route.getSelectedItemPosition(),pitch.value(),vel.value());if(token>0)padTokens.add(token);}));
  footer.addView(preview,0,new LinearLayout.LayoutParams(0,dp(48),1));for(int k=1;k<footer.getChildCount();k++)footer.getChildAt(k).setLayoutParams(new LinearLayout.LayoutParams(0,dp(48),1));
  boolean[] narrow={false};
  d.panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->{
   int width=r-l-dp(16);boolean small=width<dp(410);
   if(small!=narrow[0]){narrow[0]=small;d.panel.post(()->{
    paletteA.removeAllViews();paletteB.removeAllViews();for(int k=0;k<chips.size();k++)(small&&k>=4?paletteB:paletteA).addView(chips.get(k),new LinearLayout.LayoutParams(0,dp(48),1));paletteB.setVisibility(small?View.VISIBLE:View.GONE);
    routing.setOrientation(small?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);for(View q:new View[]{route,sound})q.setLayoutParams(small?new LinearLayout.LayoutParams(-1,dp(48)):new LinearLayout.LayoutParams(0,dp(48),1));
   });}
   if(r-l!=orr-ol||b-t!=ob-ot) d.panel.post(()->android.util.Log.i("SEQTIK_QA10","pad-assign panel="+d.panel.getWidth()+"x"+d.panel.getHeight()+" content="+d.body.getHeight()+" viewport="+d.scroll.getHeight()+" header="+d.header.getHeight()+" footer="+footer.getHeight()+" density="+s.getResources().getDisplayMetrics().density));
  });
  d.showWindow();
 }
 SeekBar.OnSeekBarChangeListener values(TextView v,String title,int offset){return new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean u){v.setText(title+(n+offset));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};}
 void down(int pointer,int index)throws Exception{
  if(held.containsKey(pointer))return;var p=bank.pads().get(index);req(p.matches(s.project),"Reasigna el pad: instrumento/pista cambió");
  var track=s.project.tracks.get(p.lane());req(p.pitch()!=0||track.pcm(),"MIDI 0 disponible solo en PCM; ruta nativa no acreditada");
  Output out=s.output;boolean recording=rec&&out!=null&&s.canEdit();req(!rec||recording,"REC necesita PLAY en una pista activa");
  Output.Stamp stamp=recording?out.stamp():null;
  int token=s.padContact(p.lane(),List.of(p.pitch()),p.velocity(),p.hold());req(token>0,"Contacto no admitido");
  padTokens.removeIf(t->!s.contactActive(t));padTokens.add(token);held.put(pointer,new Held(p,token,out,stamp,recording));if(grid!=null)grid.invalidate();
 }
 void up(int pointer)throws Exception{
  Held h=held.remove(pointer);if(h==null)return;if(h.pad.hold()){s.up(h.token());padTokens.remove(h.token());}
  if(h.record&&h.output==s.output&&s.canEdit()){
   var end=h.output.stamp();var start=h.stamp();
   long wraps=end.epoch()-start.epoch();
   if(end.seek()!=start.seek()||wraps<0||wraps>1||wraps==1&&end.limit()!=start.limit()||start.tick()>=start.limit()){
    s.msg("Pad: salto de transporte ambiguo; toma descartada");
   }else{
    int duration=h.pad.hold()?(int)Math.min(Edit.END,Math.max(0,end.head()-start.head())*s.project.bpm*960/(60*44100L)):Math.max(30,(int)(90L*128*s.project.bpm*960/(60*44100L)));
    var notes=PadConfig.capture(start.tick(),duration,bank.quant(),h.pad.velocity(),h.pad.pitch(),start.limit(),wraps==1&&h.pad.hold());
    recorded.computeIfAbsent(h.pad.lane(),k->new ArrayList<>()).addAll(notes);
   }
  }
  if(held.isEmpty()&&!recorded.isEmpty()){
   Map<Integer,List<Plan.Note>> next=new LinkedHashMap<>();
   try{for(var e:recorded.entrySet()){ArrayList<Plan.Note> notes=new ArrayList<>(s.project.tracks.get(e.getKey()).notes);
    if(!bank.overdub())for(var n:e.getValue()){
     for(int i=notes.size()-1;i>=0;i--){var v=notes.get(i);if(v.start()<n.start()+n.length()&&v.start()+v.length()>n.start()&&v.pitches().stream().anyMatch(n.pitches()::contains)){
       var remain=v.pitches().stream().filter(k->!n.pitches().contains(k)).toList();if(remain.isEmpty())notes.remove(i);else notes.set(i,new Plan.Note(v.start(),v.length(),v.velocity(),remain));
     }}
    }
    notes.addAll(e.getValue());next.put(e.getKey(),notes);}s.editNotes(next);}
   finally{recorded.clear();}
  }
  if(grid!=null)grid.invalidate();
 }
 void cancel(){for(int token:padTokens)s.cancelContact(token);padTokens.clear();held.clear();recorded.clear();if(grid!=null){grid.pointers.clear();grid.invalidate();}}
 void importBank(){cancel();s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),IMPORT);}
 void exportBank(){cancel();pending=bank;s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),EXPORT);}
 boolean handle(int request,int result,Intent data){
  if(request!=IMPORT&&request!=EXPORT)return false;var b=pending;pending=null;if(result!=Activity.RESULT_OK||data==null)return true;
  s.safe(()->{Uri u=data.getData();if(request==IMPORT){AppearanceUi.local(u);var imported=PadConfig.decode(new String(Plan.read(s.getContentResolver().openInputStream(u),PadConfig.LIMIT),StandardCharsets.UTF_8));SeqDialog confirm=new SeqDialog(s,"Importar banco de pads");confirm.paragraph("Sustituye solamente el banco activo. No cambia instrumentos ni proyectos. Las referencias incompatibles deberán reasignarse.");confirm.footer("Importar",()->{replace(imported);menu();});confirm.showWindow();}
   else {req(b!=null,"Sin banco");var folder=new ProjectBackupUi.Saf(s.getContentResolver(),u);String base=b.name(),target=base+".seqpad";for(int i=2;folder.contains(target)&&i<=100;i++)target=base.substring(0,Math.min(base.length(),40))+"-"+i+".seqpad";byte[] bytes=PadConfig.encode(b).getBytes(StandardCharsets.UTF_8);folder.publishPad(target,bytes);req(PadConfig.decode(new String(Plan.read(folder.read(target),PadConfig.LIMIT),StandardCharsets.UTF_8)).equals(b),"Relectura de banco falló");s.msg("Banco exportado · "+target);}
  });return true;
 }
 final class Grid extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Map<Integer,Integer> pointers=new HashMap<>();
  PadLayout.Fit fit=PadLayout.fit(8,0,0,1);
  Grid(){super(s);setContentDescription("Pads musicales multitáctiles");setFocusable(true);}
  @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);if(MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED)height=dp(70)*PadLayout.rows(bank.pads().size());setMeasuredDimension(width,height);}
  void label(Canvas c,String label,float x,float baseline,float max,float size,int color,boolean bold){
   p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(bold?Typeface.create(StyleFace.FONT[s.appearance.style],Typeface.BOLD):Typeface.create(StyleFace.FONT[s.appearance.style],Typeface.NORMAL));p.setTextSize(Math.max(dp(8),size));
   while(label.length()>1&&p.measureText(label)>max)label=label.substring(0,label.length()-1);
   c.drawText(label,x,baseline,p);
  }
  private final Path perimeter=new Path();
  private void padOutline(Canvas c,int style,float l,float t,float r,float b,int ink,boolean pressed){
   if(r<=l||b<=t)return;
   float u=Math.min(1,Math.min(r-l,b-t)/26),a=2*u,z=6*u;
   float width=Math.min(dp(pressed?2:1.5f),Math.min(r-l,b-t)/4);
   p.setStyle(Paint.Style.STROKE);p.setColor(ink);p.setStrokeWidth(width);
   if(style==7){
    perimeter.rewind();perimeter.moveTo(l+z,t+u);perimeter.lineTo(r-u,t+u);perimeter.lineTo(r-u,b-z);
    perimeter.lineTo(r-z,b-u);perimeter.lineTo(l+u,b-u);perimeter.lineTo(l+u,t+z);perimeter.close();
    c.drawPath(perimeter,p);
   }else{
    float q=switch(style){case 0->Math.min(24,Math.min(r-l,b-t)/2);case 1,8->z;case 3->a;case 4->Math.min(28,Math.min((r-l)*.42f,(b-t)*.48f));default->0;};
    float inset=width/2;
    c.drawRoundRect(l+inset,t+inset,r-inset,b-inset,Math.max(0,q-inset),Math.max(0,q-inset),p);
   }
   p.setStyle(Paint.Style.FILL);
  }
  @Override protected void onDraw(Canvas c){
   fit=PadLayout.fitStyle(bank.pads().size(),getWidth(),getHeight(),dp(48),s.appearance.style);float cw=fit.cellW(),ch=fit.cellH();int style=s.appearance.style;float gap=Math.min(dp(new int[]{3,5,2,4,5,2,3,4,5}[style]),Math.min(cw,ch)*.08f),radius=Math.min(dp(StyleGeometry.of(style).controlRadius()),ch*.18f);
   float scale=s.appearance.current.textScale()/100f;
   for(int i=0;i<bank.pads().size();i++){var pad=bank.pads().get(i);float x=fit.left(i),y=i/fit.columns()*ch;boolean pressed=pointers.containsValue(i);
    SmartTheme theme=s.appearance.current;int panel=HybridTheme.hardwarePad(theme);
    int rest=HybridTheme.padBevel(panel,theme.color("text"),.12f,theme.color("text")),fill=pressed?(style==6?theme.color("text"):pad.color()):rest;
    int ink=SmartTheme.contrast(fill,Color.BLACK)>=SmartTheme.contrast(fill,Color.WHITE)?Color.BLACK:Color.WHITE;
    if(!pressed&&SmartTheme.contrast(fill,theme.color("text"))>=4.5)ink=theme.color("text");
    int edge=style==6||pressed?ink:SmartTheme.contrast(rest,pad.color())>=4.5?pad.color():ink;
    // Distinguish every cap from the enclosing panel, including HYBRID DARK
    // whose shared face intentionally draws no perimeter. Retain style shapes.
    int outline=style!=6&&SmartTheme.contrast(panel,pad.color())>=3&&SmartTheme.contrast(fill,pad.color())>=3?pad.color():
      SmartTheme.contrast(panel,Color.BLACK)>=SmartTheme.contrast(panel,Color.WHITE)?Color.BLACK:Color.WHITE;
    float l=x+gap,t=y+gap,r=x+cw-gap,b=y+ch-gap;
    s.screen.faces.face(c,style,l,t,r,b,fill,outline,pressed);
    padOutline(c,style,l,t,r,b,outline,pressed);
    float max=Math.max(1,cw-2*gap-dp(8)),nameSize=Math.min(Math.min(cw/7,ch*.25f),dp(26)*scale),small=Math.min(Math.min(cw/10,ch*.16f),dp(13)*scale);
    label(c,String.format(Locale.ROOT,"%02d",i+1),x+cw/2,y+ch*.20f,max,small,edge,false);
    label(c,pad.name(),x+cw/2,y+ch*.47f,max,nameSize,ink,true);
    boolean matched=pad.matches(s.project);String actual="";
    if(matched){var track=s.project.tracks.get(pad.lane());int row=track.pcm()?-1:Edit.drumRow(track,pad.pitch());if(row>=0)actual=Edit.drumName(track,row);}
    String detail=matched?HybridTheme.padNoteLabel(pad.name(),actual,pad.pitch()):"Reasignar · MIDI "+pad.pitch();
    label(c,detail,x+cw/2,y+ch*.70f,max,small,ink,false);
    if(matched)label(c,pad.file().isEmpty()?s.instrumentName(pad.instrument()):"PCM",x+cw/2,y+ch*.88f,max,small,ink,false);
   }
  }
  @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked(),i=e.getActionIndex(),id=e.getPointerId(i);
   if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){getParent().requestDisallowInterceptTouchEvent(true);var layout=PadLayout.fitStyle(bank.pads().size(),getWidth(),getHeight(),dp(48),s.appearance.style);int k=layout.hit(e.getX(i),e.getY(i));if(k>=0){pointers.put(id,k);invalidate();s.safe(()->down(id,k));}}
   else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){pointers.remove(id);invalidate();s.safe(()->up(id));if(a==MotionEvent.ACTION_UP)getParent().requestDisallowInterceptTouchEvent(false);}
   else if(a==MotionEvent.ACTION_CANCEL){cancel();getParent().requestDisallowInterceptTouchEvent(false);}
   return true;
  }
  @Override protected void onDetachedFromWindow(){cancel();super.onDetachedFromWindow();}
  @Override protected void onVisibilityChanged(View v,int visibility){if(visibility!=VISIBLE)cancel();super.onVisibilityChanged(v,visibility);}
 }
}
