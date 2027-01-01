// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.Context;
import android.media.midi.*;
import android.os.Build;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Read-only discovery; explicit local CC QA session, never opens Android MIDI ports. */
final class ConnectUi{
 final Studio s;int channel=0,cc=74,param=Automation.VOL;
 private MidiSession local;private Plan bound;private Plan.Track target;private MidiWire.Learn binding;
 ConnectUi(Studio s){this.s=s;}
 boolean localActive(){return local!=null;}
 void close(){if(local!=null){local.close();local=null;}bound=null;target=null;binding=null;}
 private MidiWire.Learn draft(){
  String[] fields=s.getPreferences(0).getString("midi.learn.draft","").split(":");
  req(fields.length==5,"Primero guarda una asignación");return new MidiWire.Learn(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2]),Integer.parseInt(fields[3]),Integer.parseInt(fields[4]));
 }
 void activateLocal(){
  s.idle();close();var map=draft();req(map.lane()<s.project.tracks.size(),"Pista ausente");var track=s.project.tracks.get(map.lane());
  req(track.id==map.instrument()&&(map.param()<0||!track.pcm()),"Instrumento cambiado");
  bound=s.project;target=track;binding=map;
  local=new MidiSession(true,new MidiSession.Port(){public void send(byte[] m){throw new IllegalStateException("TX no admitido");}public void close(){}},
   List.of(new MidiSession.Route(map.channel(),map.lane(),map.instrument())),List.of(map),new Live(),e->{throw new IllegalStateException("Notas no admitidas");},(m,value)->{
    try{if(m.param()==Automation.VOL)s.mixTrack(m.lane(),value,target.pan,target.mute,target.solo,true);
     else if(m.param()==Automation.PAN)s.mixTrack(m.lane(),target.volume,value,target.mute,target.solo,true);
     else s.direct(m.lane(),m.param(),value,true);}
    catch(Exception e){throw new IllegalStateException("CC rechazado",e);}
   });
 }
 void applyTestCc(int value){
  s.idle();req(local!=null&&value>=0&&value<=127,"Prueba CC no activa o valor inválido");
  if(bound!=s.project||binding.lane()>=s.project.tracks.size()||target!=s.project.tracks.get(binding.lane())||target.id!=binding.instrument()){close();throw new IllegalArgumentException("Proyecto o instrumento cambiado");}
  try{local.receive(new byte[]{(byte)(0xb0|binding.channel()),(byte)binding.cc(),(byte)value},Math.max(0,System.nanoTime()));}catch(RuntimeException e){close();throw e;}
  s.screen.invalidate();
 }
 record Device(int id,String name,int type,int inputs,int outputs){}
 List<Device> devices(){
  MidiManager manager=(MidiManager)s.getSystemService(Context.MIDI_SERVICE);if(manager==null)throw new IllegalStateException("Servicio MIDI no disponible");
  Collection<MidiDeviceInfo> list=Build.VERSION.SDK_INT>=33?manager.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM):Arrays.asList(manager.getDevices());
  ArrayList<Device> result=new ArrayList<>();for(var d:list){
   if(d.getType()!=MidiDeviceInfo.TYPE_USB&&d.getType()!=MidiDeviceInfo.TYPE_VIRTUAL)continue;
   String name=d.getProperties().getString(MidiDeviceInfo.PROPERTY_NAME,"MIDI");
   result.add(new Device(d.getId(),name,d.getType(),d.getInputPortCount(),d.getOutputPortCount()));
  }return List.copyOf(result);
 }
 void menu(){
  SeqDialog d=new SeqDialog(s,"FM1 CONNECT · Laboratorio",true);d.floating("connect");d.help("connect");
  d.paragraph("Enumeración MIDI Android (USB/virtual). Puertos cerrados: ninguna transmisión, escucha ni sincronización externa se activa automáticamente. Bluetooth no admitido.");
  try{var found=devices();if(found.isEmpty())d.paragraph("No hay dispositivos MIDI enumerados.");
   for(var x:found)d.paragraph(x.name()+" · "+(x.type()==MidiDeviceInfo.TYPE_USB?"USB":"Virtual")+" · IN "+x.inputs()+" · OUT "+x.outputs());
  }catch(RuntimeException refused){d.paragraph("Enumeración no disponible: "+refused.getClass().getSimpleName());}
  ArrayList<SeqDialog.Card> cards=new ArrayList<>(List.of(SeqDialog.card("Actualizar","resources",this::menu),SeqDialog.card("MIDI Learn · preparar","params",this::learn)));
  if(localActive()){cards.add(SeqDialog.card("Probar CC local","params",()->s.edit("CC local 0–127","64",v->{applyTestCc(Integer.parseInt(v));menu();})));cards.add(SeqDialog.card("Desactivar prueba local","stop",()->{close();menu();}));}
  else cards.add(SeqDialog.card("Activar prueba local","params",()->{activateLocal();menu();}));
  d.grid(cards,2);d.paragraph("Prueba local explícita: cambia parámetros del proyecto mediante bytes CC inyectados. No MIDI externo ni audio.");
  d.paragraph("BIG SCREEN V2: receptor RGB565 candidato sin USB físico. Reutiliza contrato DOCK; no se abre una sesión SYNOPTIK paralela. Clock: 24 pulsos/negra = 40 ticks/pulso; sincronización de audio externa pendiente. Bancos/presets requieren perfil y autorización de dispositivo.");d.showWindow();
 }
 void learn(){
  s.idle();SeqDialog d=new SeqDialog(s,"MIDI LEARN · Borrador",true);
  d.paragraph("Asocia manualmente un CC a la pista actual. Puedes activar una prueba local explícita; no escucha dispositivos.");
  d.grid(List.of(
   SeqDialog.caption("Canal",""+(channel+1),"",false,()->s.edit("Canal 1–16",""+(channel+1),v->{int a=Integer.parseInt(v);req(a>=1&&a<=16,"Canal inválido");channel=a-1;learn();})),
   SeqDialog.caption("CC",""+cc,"",false,()->s.edit("CC 0–119",""+cc,v->{int a=Integer.parseInt(v);req(a>=0&&a<120,"CC inválido");cc=a;learn();})),
   SeqDialog.caption("Destino",AutomationUi.name(param),"",false,()->{
    ArrayList<Integer> allowed=new ArrayList<>(List.of(Automation.VOL,Automation.PAN));if(!s.track().pcm())for(int p=0;p<FmxManifest.count(s.track().id);p++)if(LiveParams.supports(s.track().id>>8,p))allowed.add(p);
    s.choose("Destino",allowed.stream().map(AutomationUi::name).toArray(String[]::new),i->{param=allowed.get(i);learn();});
   })),3);
  d.footer("Guardar borrador",()->{
   close();req(param<0||!s.track().pcm(),"Ruta PCM no admite parámetro nativo");
   var map=new MidiWire.Learn(channel,cc,s.lane,param,s.track().id);
   s.getPreferences(android.app.Activity.MODE_PRIVATE).edit().putString("midi.learn.draft",map.channel()+":"+map.cc()+":"+map.lane()+":"+map.param()+":"+map.instrument()).apply();
   s.msg("Asignación local preparada · inactiva");
  });d.showWindow();
 }
}
