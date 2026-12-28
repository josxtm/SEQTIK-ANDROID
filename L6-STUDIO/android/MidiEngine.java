package studio.l6;

import android.content.Context;
import android.media.midi.*;
import android.os.*;
import java.io.*;
import java.util.*;

final class MidiEngine {
    interface Events {
        void log(String line);
        void state(String label, boolean connected, boolean writable);
        void cc(int channel,int number,int value);
        void refresh();
    }
    static final class Endpoint {
        final MidiDeviceInfo device;
        final int index;
        final boolean tx;
        final String label;
        Endpoint(MidiDeviceInfo d, MidiDeviceInfo.PortInfo p) {
            device=d;
            index=p.getPortNumber();
            tx=p.getType()==MidiDeviceInfo.PortInfo.TYPE_INPUT;
            Bundle props=d.getProperties();
            label=(tx?"TX → IN ":"RX ← OUT ")+index+" · ID "+d.getId()+" · "+
                props.getString(MidiDeviceInfo.PROPERTY_PRODUCT,props.getString(MidiDeviceInfo.PROPERTY_NAME,"MIDI"))+
                (p.getName()==null?"":" · "+p.getName());
        }
        public String toString(){ return label; }
    }

    private final MidiManager manager;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Events events;
    private MidiDevice device;
    private MidiInputPort input;
    private MidiOutputPort output;
    private int generation, selected=-1;
    private final MidiManager.DeviceCallback changes=new MidiManager.DeviceCallback(){
        public void onDeviceAdded(MidiDeviceInfo d){ events.refresh(); }
        public void onDeviceRemoved(MidiDeviceInfo d){
            if (selected==d.getId()) close("Dispositivo retirado");
            events.refresh();
        }
    };

    MidiEngine(Context context,Events events){
        manager=context.getSystemService(MidiManager.class);
        this.events=events;
    }
    void start(){
        if(manager!=null) manager.registerDeviceCallback(changes,main);
        events.refresh();
    }
    void stop(){
        if(manager!=null) manager.unregisterDeviceCallback(changes);
        close("Desconectado");
    }
    List<Endpoint> ports(){
        List<Endpoint> list=new ArrayList<>();
        if(manager==null) events.log("MidiManager no disponible");
        else for(MidiDeviceInfo d:manager.getDevices()){
            if(d.getType()!=MidiDeviceInfo.TYPE_USB) continue;
            for(MidiDeviceInfo.PortInfo p:d.getPorts()) list.add(new Endpoint(d,p));
        }
        return list;
    }
    private void release(Closeable c){
        if(c!=null) try { c.close(); } catch(IOException e){ events.log("Cierre: "+e); }
    }
    void close(String reason){
        generation++;
        selected=-1;
        release(output); release(input); release(device);
        output=null; input=null; device=null;
        events.state(reason,false,false);
    }
    void open(Endpoint rx,Endpoint tx){
        close("Abriendo…");
        if ((rx==null && tx==null) || (rx!=null && tx!=null && rx.device.getId()!=tx.device.getId())){
            close("Selecciona puertos del mismo dispositivo"); return;
        }
        MidiDeviceInfo info=(rx!=null?rx:tx).device;
        selected=info.getId();
        int token=generation;
        try {
            manager.openDevice(info,d->{
                if(token!=generation){ release(d); return; }
                device=d;
                try {
                    if(d==null) throw new IOException("No se pudo abrir el dispositivo");
                    if(tx!=null && (input=d.openInputPort(tx.index))==null)
                        throw new IOException("TX ocupado o inaccesible");
                    if(rx!=null){
                        output=d.openOutputPort(rx.index);
                        if(output==null) throw new IOException("RX inaccesible");
                        L6.Decoder decoder=new L6.Decoder();
                        output.connect(new MidiReceiver(){
                            public void onSend(byte[] bytes,int off,int len,long timestamp){
                                byte[] copy=Arrays.copyOfRange(bytes,off,off+len);
                                main.post(()->{
                                    if(token!=generation) return;
                                    events.log("RX "+L6.hex(copy,0,len));
                                    decoder.feed(copy,0,len,events::cc);
                                });
                            }
                        });
                    }
                    events.state("USB · ID "+selected+(rx==null?"":" · RX "+rx.index)+
                        (tx==null?"":" · TX "+tx.index),true,tx!=null);
                } catch(IOException|RuntimeException e){ close("Error: "+e.getMessage()); }
            },main);
        } catch(RuntimeException e){ close("Error: "+e.getMessage()); }
    }
    void send(byte[] data){
        if(input==null){ events.log("TX cerrado"); return; }
        try {
            input.send(data,0,data.length);
            events.log("TX "+L6.hex(data,0,data.length)+"CC"+(data[1]&127)+" = "+data[2]);
        } catch(IOException|RuntimeException e){ close("Error TX: "+e.getMessage()); }
    }
}
