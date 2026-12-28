// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.Context;
import android.media.midi.*;
import android.os.Build;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** User-visible discovery only, no MidiDevice open or port TX/RX.
 * Persist a local draft of a CC mapping, not a live mapping. */
final class ConnectUi{
 final Studio s;int channel=0,cc=74,param=Automation.VOL;
 ConnectUi(Studio s){this.s=s;}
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
  SeqDialog d=new SeqDialog(s,"FM1 CONNECT · Laboratorio",true);
  d.paragraph("Enumeración MIDI Android (USB/virtual). Puertos cerrados: ninguna transmisión, escucha ni sincronización externa se activa automáticamente. Bluetooth no admitido.");
  try{var found=devices();if(found.isEmpty())d.paragraph("No hay dispositivos MIDI enumerados.");
   for(var x:found)d.paragraph(x.name()+" · "+(x.type()==MidiDeviceInfo.TYPE_USB?"USB":"Virtual")+" · IN "+x.inputs()+" · OUT "+x.outputs());
  }catch(RuntimeException refused){d.paragraph("Enumeración no disponible: "+refused.getClass().getSimpleName());}
  d.grid(List.of(SeqDialog.card("Actualizar","resources",this::menu),SeqDialog.card("MIDI Learn · preparar","params",this::learn)),2);
  d.paragraph("BIG SCREEN V2: receptor RGB565 candidato sin USB físico. Reutiliza contrato DOCK; no se abre una sesión SYNOPTIK paralela. Clock: 24 pulsos/negra = 40 ticks/pulso; sincronización de audio externa pendiente. Bancos/presets requieren perfil y autorización de dispositivo.");d.showWindow();
 }
 void learn(){
  s.idle();SeqDialog d=new SeqDialog(s,"MIDI LEARN · Borrador",true);
  d.paragraph("Asocia manualmente un CC a la pista actual. No escucha dispositivos ni activa control hasta aceptación física.");
  d.grid(List.of(
   SeqDialog.caption("Canal",""+(channel+1),"",false,()->s.edit("Canal 1–16",""+(channel+1),v->{int a=Integer.parseInt(v);req(a>=1&&a<=16,"Canal inválido");channel=a-1;learn();})),
   SeqDialog.caption("CC",""+cc,"",false,()->s.edit("CC 0–119",""+cc,v->{int a=Integer.parseInt(v);req(a>=0&&a<120,"CC inválido");cc=a;learn();})),
   SeqDialog.caption("Destino",AutomationUi.name(param),"",false,()->{
    ArrayList<Integer> allowed=new ArrayList<>(List.of(Automation.VOL,Automation.PAN));if(!s.track().pcm())for(int p=0;p<16;p++)if(LiveParams.supports(s.track().id>>8,p))allowed.add(p);
    s.choose("Destino",allowed.stream().map(AutomationUi::name).toArray(String[]::new),i->{param=allowed.get(i);learn();});
   })),3);
  d.footer("Guardar borrador",()->{
   req(param<0||!s.track().pcm(),"Ruta PCM no admite parámetro nativo");
   var map=new MidiWire.Learn(channel,cc,s.lane,param,s.track().id);
   s.getPreferences(android.app.Activity.MODE_PRIVATE).edit().putString("midi.learn.draft",map.channel()+":"+map.cc()+":"+map.lane()+":"+map.param()+":"+map.instrument()).apply();
   s.msg("Asignación local preparada · inactiva");
  });d.showWindow();
 }
}
