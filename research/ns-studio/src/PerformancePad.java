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
 final Map<Integer,Held> held=new LinkedHashMap<>();
 final Map<Integer,List<Plan.Note>> recorded=new LinkedHashMap<>();
 record Held(PadConfig.Pad pad,int token,Output output,Output.Stamp stamp,boolean record){}
 PerformancePad(Studio s){this.s=s;}
 void load(){
  if(bank!=null)return;
  try{bank=PadConfig.decode(s.getSharedPreferences("performance-pad",0).getString("bank",""));}catch(Exception e){bank=PadConfig.initial(s.project,8);}
  try{var a=new org.json.JSONArray(s.getSharedPreferences("performance-pad",0).getString("library","[]"));for(int i=0;i<Math.min(a.length(),24);i++){var b=PadConfig.decode(a.getString(i));library.putIfAbsent(b.name(),b);}}catch(Exception e){library.clear();}
 }
 void save()throws Exception{var a=new org.json.JSONArray();for(var b:library.values())a.put(PadConfig.encode(b));req(s.getSharedPreferences("performance-pad",0).edit().putString("bank",PadConfig.encode(bank)).putString("library",a.toString()).commit(),"No se guardó el banco");}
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
 void replace(PadConfig.Bank b)throws Exception{cancel();bank=b;save();}
 Set<Integer> routes(Plan p){
  if(bank==null)return Set.of();Set<Integer> set=new TreeSet<>();for(var a:bank.pads())if(a.matches(p))set.add(a.lane());return set;
 }
 void menu()throws Exception{
  load();cancel();SeqDialog d=new SeqDialog(s,"PERFORMANCE PAD",true);d.floating("performance-pad");
  d.grid(List.of(SeqDialog.card("Configurar","params",this::settings),SeqDialog.card("Importar","open",this::importBank),SeqDialog.card("Exportar","save",this::exportBank),SeqDialog.card("Bancos","tracks",this::banks)),4);
  d.toggle("REC / Overdub",rec,on->{rec=on;if(!on)cancel();});
  d.paragraph("Mantén o golpea · las pistas deben estar preparadas. REC usa el tiempo del transporte, sin duplicar la escucha.");
  Grid g=new Grid();grid=g;d.add(g);d.setOnDismissListener(x->{if(grid==g){cancel();grid=null;}});d.showWindow();
 }
 void settings(){
  cancel();SeqDialog d=new SeqDialog(s,"PAD · configuración",true);d.floating("pad-settings");
  ArrayList<SeqDialog.Card> count=new ArrayList<>();for(int n=4;n<=16;n++) {int k=n;count.add(SeqDialog.caption(""+n,"pads","",bank.pads().size()==n,()->{
   ArrayList<PadConfig.Pad> a=new ArrayList<>(bank.pads());var defaults=PadConfig.initial(s.project,k);while(a.size()<k)a.add(defaults.pads().get(a.size()));while(a.size()>k)a.remove(a.size()-1);replace(new PadConfig.Bank(bank.name(),a,bank.quant(),bank.overdub()));settings();
  }));}d.grid(count,7);
  ArrayList<SeqDialog.Card> timing=new ArrayList<>();for(int q:new int[]{0,960,480,240,120})timing.add(SeqDialog.caption(q==0?"OFF":"1/"+(3840/q),"Cuantización","",bank.quant()==q,()->{replace(new PadConfig.Bank(bank.name(),bank.pads(),q,bank.overdub()));settings();}));
  d.grid(timing,5);d.toggle("Overdub (conservar notas existentes)",bank.overdub(),on->s.safe(()->replace(new PadConfig.Bank(bank.name(),bank.pads(),bank.quant(),on))));
  d.grid(List.of(SeqDialog.card("Nombre del banco","edit",()->s.edit("Banco",bank.name(),n->{replace(new PadConfig.Bank(n,bank.pads(),bank.quant(),bank.overdub()));settings();}))),1);
  ArrayList<SeqDialog.Card> a=new ArrayList<>();for(int i=0;i<bank.pads().size();i++){int k=i;var p=bank.pads().get(i);a.add(SeqDialog.caption(p.name(),(p.matches(s.project)?s.project.tracks.get(p.lane()).name:"Reasignar")+" · MIDI "+p.pitch(),"params",false,()->assign(k)));}d.grid(a,4);
  d.showWindow();
 }
 void assign(int i){
  var old=bank.pads().get(i);SeqDialog d=new SeqDialog(s,"Asignación · "+old.name(),true);d.floating("pad-assign");
  EditText name=d.input(old.name()),hex=d.input(SmartTheme.hex(old.color()));d.label("Nombre y color HEX");d.paired(name,hex);
  Spinner route=new Spinner(s);ArrayList<String> lanes=new ArrayList<>();for(var t:s.project.tracks)lanes.add(t.name+" · "+s.instrumentName(t.id));route.setAdapter(new ArrayAdapter<>(s,android.R.layout.simple_spinner_dropdown_item,lanes));route.setSelection(Math.min(s.project.tracks.size()-1,old.lane()));d.label("Pista e instrumento real (no reasigna la pista)");d.add(route);
  SeekBar pitch=d.seek(1,127,old.pitch()),vel=d.seek(1,127,old.velocity());TextView pl=d.text("Nota MIDI "+old.pitch(),14,d.fg,true),vl=d.text("Velocity "+old.velocity(),14,d.fg,true);d.add(pl);d.add(pitch);d.add(vl);d.add(vel);
  pitch.setOnSeekBarChangeListener(values(pl,"Nota MIDI "));vel.setOnSeekBarChangeListener(values(vl,"Velocity "));
  Switch hold=d.toggleControl("Mantener hasta soltar",old.hold(),on->{});d.add(hold);
  Plan project=s.project;d.footer("Guardar",()->{req(project==s.project,"Proyecto cambiado");int lane=route.getSelectedItemPosition();var t=s.project.tracks.get(lane);ArrayList<PadConfig.Pad> a=new ArrayList<>(bank.pads());a.set(i,new PadConfig.Pad(name.getText().toString().trim(),SmartTheme.parse(hex.getText().toString()),lane,t.id,t.file,t.root,pitch.getProgress()+1,vel.getProgress()+1,hold.isChecked()));replace(new PadConfig.Bank(bank.name(),a,bank.quant(),bank.overdub()));d.dismiss();settings();});d.showWindow();
 }
 SeekBar.OnSeekBarChangeListener values(TextView v,String title){return new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean u){v.setText(title+(n+1));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};}
 void down(int pointer,int index)throws Exception{
  if(held.containsKey(pointer))return;var p=bank.pads().get(index);req(p.matches(s.project),"Reasigna el pad: instrumento/pista cambió");
  var track=s.project.tracks.get(p.lane());if(!track.pcm()&&Dsp008Catalog.drum(track.id))req(Arrays.stream(Edit.DRUM).anyMatch(k->k==p.pitch()),"Nota fuera del kit Drum Grid");
  Output out=s.output;boolean recording=rec&&out!=null&&s.canEdit();req(!rec||recording,"REC necesita PLAY en una pista activa");
  Output.Stamp stamp=recording?out.stamp():null;
  int token=s.padContact(p.lane(),List.of(p.pitch()),p.velocity(),p.hold());req(token>0,"Contacto no admitido");
  held.put(pointer,new Held(p,token,out,stamp,recording));if(grid!=null)grid.invalidate();
 }
 void up(int pointer)throws Exception{
  Held h=held.remove(pointer);if(h==null)return;s.up(h.token());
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
 void cancel(){for(Held h:held.values())s.up(h.token());held.clear();recorded.clear();if(grid!=null)grid.invalidate();}
 void importBank(){cancel();s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),IMPORT);}
 void exportBank(){cancel();pending=bank;s.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),EXPORT);}
 boolean handle(int request,int result,Intent data){
  if(request!=IMPORT&&request!=EXPORT)return false;var b=pending;pending=null;if(result!=Activity.RESULT_OK||data==null)return true;
  s.safe(()->{Uri u=data.getData();if(request==IMPORT){AppearanceUi.local(u);var imported=PadConfig.decode(new String(Plan.read(s.getContentResolver().openInputStream(u),PadConfig.LIMIT),StandardCharsets.UTF_8));SeqDialog confirm=new SeqDialog(s,"Importar banco de pads");confirm.paragraph("Sustituye solamente el banco activo. No cambia instrumentos ni proyectos. Las referencias incompatibles deberán reasignarse.");confirm.footer("Importar",()->{replace(imported);menu();});confirm.showWindow();}
   else {req(b!=null,"Sin banco");var folder=new ProjectBackupUi.Saf(s.getContentResolver(),u);String base=b.name(),target=base+".seqpad";for(int i=2;folder.contains(target)&&i<=100;i++)target=base.substring(0,Math.min(base.length(),40))+"-"+i+".seqpad";byte[] bytes=PadConfig.encode(b).getBytes(StandardCharsets.UTF_8);folder.publishPad(target,bytes);req(PadConfig.decode(new String(Plan.read(folder.read(target),PadConfig.LIMIT),StandardCharsets.UTF_8)).equals(b),"Relectura de banco falló");s.msg("Banco exportado · "+target);}
  });return true;
 }
 final class Grid extends View{
  final Paint p=new Paint(3);int columns=4,rows=2;float cellW,cellH;
  Grid(){super(s);setContentDescription("Pads musicales multitáctiles");setFocusable(true);}
  @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w),min=Math.max(1,(int)(76*getResources().getDisplayMetrics().density));columns=Math.max(1,Math.min(4,width/min));rows=(bank.pads().size()+columns-1)/columns;int desired=rows*Math.max(min,(int)(94*getResources().getDisplayMetrics().density));setMeasuredDimension(width,desired);}
  @Override protected void onDraw(Canvas c){cellW=getWidth()/(float)columns;cellH=getHeight()/(float)rows;
   for(int i=0;i<bank.pads().size();i++){var pad=bank.pads().get(i);float x=i%columns*cellW,y=i/columns*cellH;boolean pressed=held.values().stream().anyMatch(h->h.pad==pad);
    p.setColor(pressed?s.appearance.current.color("accent"):pad.color());c.drawRoundRect(x+5,y+5,x+cellW-5,y+cellH-5,10,10,p);
    p.setColor(SmartTheme.contrast(pressed?s.appearance.current.color("accent"):pad.color(),0xff000000)>=4.5?0xff000000:0xffffffff);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(Math.min(cellW/7,22*getResources().getDisplayMetrics().scaledDensity));String name=pad.name();while(name.length()>1&&p.measureText(name)>cellW-12)name=name.substring(0,name.length()-1);c.drawText(name,x+cellW/2,y+cellH*.42f,p);p.setTextSize(p.getTextSize()*.7f);c.drawText(pad.matches(s.project)?Edit.name(pad.pitch()):"Reasignar",x+cellW/2,y+cellH*.70f,p);
   }
  }
  @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked(),i=e.getActionIndex(),id=e.getPointerId(i);
   if(a==MotionEvent.ACTION_DOWN||a==MotionEvent.ACTION_POINTER_DOWN){getParent().requestDisallowInterceptTouchEvent(true);int k=(int)(e.getY(i)/Math.max(1,cellH))*columns+(int)(e.getX(i)/Math.max(1,cellW));if(k>=0&&k<bank.pads().size())s.safe(()->down(id,k));}
   else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){s.safe(()->up(id));if(a==MotionEvent.ACTION_UP)getParent().requestDisallowInterceptTouchEvent(false);}
   else if(a==MotionEvent.ACTION_CANCEL){cancel();getParent().requestDisallowInterceptTouchEvent(false);}
   return true;
  }
  @Override protected void onDetachedFromWindow(){cancel();super.onDetachedFromWindow();}
  @Override protected void onVisibilityChanged(View v,int visibility){if(visibility!=VISIBLE)cancel();super.onVisibilityChanged(v,visibility);}
 }
}
