// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import java.util.function.Consumer;
import static org.mwave.seqtik.soundlab.Plan.req;

/** MIDI1 byte-stream parser for future admitted Android USB device. No port
 * is opened and no message is sent. Call from one serialized RX owner. */
final class MidiWire {
 record Message(byte[] bytes){
  Message{bytes=bytes.clone();req(bytes.length>0&&bytes.length<=256&&(bytes[0]&255)>=128,"Mensaje MIDI inválido");}
  public byte[] bytes(){return bytes.clone();}
  int status(){return bytes[0]&255;}
  int data(int i){return bytes[i]&255;}
  boolean noteOff(){return bytes.length==3&&((status()&0xf0)==0x80||(status()&0xf0)==0x90&&data(2)==0);}
 }
 private final Consumer<Message> sink;
 private final byte[] pending=new byte[256];private int running=-1,status=-1,n,need;
 MidiWire(Consumer<Message> sink){this.sink=Objects.requireNonNull(sink);}
 void reset(){running=status=-1;n=need=0;}
 private void fail(String why){reset();throw new IllegalArgumentException(why);}
 void receive(byte[] bytes,int off,int count){
  req(bytes!=null&&off>=0&&count>=0&&off<=bytes.length-count&&count<=4096,"Bloque MIDI inválido");
  for(int i=off;i<off+count;i++)accept(bytes[i]&255);
 }
 private void accept(int v){
  if(v>=0xf8){sink.accept(new Message(new byte[]{(byte)v}));return;}
  if(status==0xf0){
   if(v==0xf7){if(n==pending.length)fail("SysEx demasiado larga");pending[n++]=(byte)v;sink.accept(new Message(Arrays.copyOf(pending,n)));reset();return;}
   if(v>=128||n>=pending.length-1)fail("SysEx inválida o demasiado larga");pending[n++]=(byte)v;return;
  }
  if(v>=128){
   if(status!=-1&&n<need)fail("Mensaje MIDI incompleto");
   if(v==0xf0){reset();status=v;pending[0]=(byte)v;n=1;return;}
   if(v>=0xf0){running=-1;fail("Sistema común fuera de alcance");}
   running=status=v;n=1;pending[0]=(byte)v;need=(v&0xf0)==0xc0||(v&0xf0)==0xd0?2:3;return;
  }
  if(status<0){if(running<0)fail("Dato MIDI sin estado");status=running;n=1;pending[0]=(byte)status;need=(status&0xf0)==0xc0||(status&0xf0)==0xd0?2:3;}
  pending[n++]=(byte)v;if(n==need){sink.accept(new Message(Arrays.copyOf(pending,n)));status=-1;n=0;}
 }
 record Learn(int channel,int cc,int lane,int param,int instrument){
  Learn{
   req(channel>=0&&channel<16&&cc>=0&&cc<120&&lane>=0&&lane<16&&instrument>=0&&instrument<=65535&&param>=-2&&param<FmxManifest.count(instrument)&&(param<0||LiveParams.supports(instrument>>8,param)),"MIDI Learn no admitido");
  }
  Integer value(Message m){
   if(m.bytes.length!=3||m.status()!=(0xb0|channel)||m.data(1)!=cc||m.data(2)>127)return null;
   int x=m.data(2);return param==Automation.VOL?(x*100+63)/127:param==Automation.PAN?x-64:Dsp008Catalog.candidate(instrument)?scaled(x,Dsp008Catalog.param(instrument,param)):x;
  }
 }
 private static int scaled(int x,Dsp008Catalog.Param p){req(p!=null,"Destino DSP no válido");return p.min()+(x*(p.max()-p.min())+63)/127;}
 static long clockTick(long pulses){req(pulses>=0&&pulses<=Long.MAX_VALUE/CoreTransport.TICKS_PER_PULSE,"Reloj desbordado");return pulses*CoreTransport.TICKS_PER_PULSE;}
}
