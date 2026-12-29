// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.media.midi.*;
import java.io.IOException;
import java.util.List;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Real API adapter, not connected to production. Caller must be serialized
 * owner; async open/remove callbacks in a future admitted coordinator must
 * transfer ownership and close unclaimed devices. No auto-open/reconnect. */
final class AndroidMidiTransport implements MidiLink.Port{
 private final MidiDevice device;private MidiInputPort out;private MidiOutputPort in;private MidiReceiver receiver;private MidiLink link;
 private AndroidMidiTransport(MidiDevice d){device=d;}
 static MidiLink bind(MidiDevice d,int input,int output,Live live,Live.Sink sink,List<MidiLink.Route> routes){
  req(MidiLink.PORTS_ADMITTED,"Puertos Android no admitidos");
  req(d!=null&&input>=0&&output>=0,"Dispositivo/puerto inválido");
  int type=d.getInfo().getType();req(type==MidiDeviceInfo.TYPE_USB||type==MidiDeviceInfo.TYPE_VIRTUAL,"Tipo de dispositivo no admitido");
  AndroidMidiTransport a=new AndroidMidiTransport(d);
  try{
   a.out=d.openInputPort(output);a.in=d.openOutputPort(input);req(a.out!=null&&a.in!=null,"Puerto MIDI ocupado");
   a.link=new MidiLink(true,a,live,sink,routes);long lease=a.link.lease();
   a.receiver=new MidiReceiver(4096){@Override public void onSend(byte[] bytes,int off,int len,long timestamp){a.link.offer(lease,bytes,off,len);}@Override public void onFlush(){a.link.disconnect(lease);}};
   a.in.connect(a.receiver);return a.link;
  }catch(RuntimeException e){try{if(a.link!=null)a.link.close();else a.close();}catch(RuntimeException x){if(e!=x)e.addSuppressed(x);}throw e;}
 }
 @Override public void send(byte[] bytes){req(out!=null,"MIDI OUT no disponible");try{out.send(bytes,0,bytes.length);}catch(IOException e){throw new IllegalStateException("MIDI OUT desconectado",e);}}
 @Override public void close(){IOException error=null;try{if(in!=null&&receiver!=null)in.disconnect(receiver);}finally{try{if(in!=null)in.close();}catch(IOException e){error=e;}finally{try{if(out!=null)out.close();}catch(IOException e){if(error==null)error=e;}finally{try{device.close();}catch(IOException e){if(error==null)error=e;}in=null;out=null;receiver=null;}}}if(error!=null)throw new IllegalStateException("Cierre MIDI no confirmado",error);}
}
