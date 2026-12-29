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
        default void frame(byte[] bytes){}
        default void note(int ch,int note,int velocity){}
        default void scene(int ch,int program){}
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
    private MidiInputPort editorIn;
    private MidiOutputPort editorOut;
    private int editorGeneration;
    static boolean original(String name){
        if(name==null)return false;
        String n=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return n.matches("(zoom)?(livetrak)?l6(usb|midi|usbmidi)?");
    }
    static List<Endpoint> candidates(List<Endpoint> ports){
        List<Endpoint> result=new ArrayList<>();
        for(Endpoint e:ports){
            if(e.tx||e.index!=1)continue;
            Bundle props=e.device.getProperties();
            if(!original(props.getString(MidiDeviceInfo.PROPERTY_PRODUCT,props.getString(MidiDeviceInfo.PROPERTY_NAME,""))))continue;
            int mask=0;
            for(Endpoint p:ports)if(p.device.getId()==e.device.getId()&&p.index>=0&&p.index<=2)
                mask|=1<<(p.index+(p.tx?3:0));
            if(mask==63&&e.device.getPorts().length==6)result.add(e);
        }
        return result;
    }
    // Passive diagnostics never open a transmit port or feed editor transactions.
    interface Monitor {void packet(int port,byte[] data);}
    private Monitor monitor;
    private MidiOutputPort tap;
    void stopMonitor(){
        monitor=null;
        release(tap);
        tap=null;
    }
    boolean monitor(Monitor target){
        stopMonitor();
        if(device==null||output==null)return false;
        monitor=target;
        try{
            tap=device.openOutputPort(2);
            if(tap==null)return false;
            tap.connect(new MidiReceiver(){
                public void onSend(byte[] bytes,int off,int len,long timestamp){
                    byte[] copy=Arrays.copyOfRange(bytes,off,off+len);
                    main.post(()->{if(monitor==target)target.packet(2,copy);});
                }
            });
            return true;
        }catch(RuntimeException ex){
            release(tap);tap=null;
            events.log("Monitor USB 2: "+ex);
            return false;
        }
    }
    void closeEditor(){
        editorGeneration++;
        release(editorIn); release(editorOut);
        editorIn=null; editorOut=null;
    }
    boolean editor(){
        closeEditor();
        if(device==null)return false;
        int token=editorGeneration;
        try{
            editorOut=device.openOutputPort(2);
            editorIn=device.openInputPort(2);
            if(editorOut==null||editorIn==null)throw new IOException("Puerto 2 ocupado");
            Snapshot.Frames frames=new Snapshot.Frames();
            editorOut.connect(new MidiReceiver(){
                public void onSend(byte[] bytes,int off,int len,long timestamp){
                    byte[] copy=Arrays.copyOfRange(bytes,off,off+len);
                    main.post(()->{
                        if(token!=editorGeneration)return;
                        frames.feed(copy,f->{
                            if(token!=editorGeneration)return;
                            events.log("SX RX "+L6.hex(f,0,f.length));
                            events.frame(f);
                        });
                    });
                }
            });
            return true;
        }catch(IOException|RuntimeException ex){events.log(ex.toString());closeEditor();return false;}
    }
    void sysex(byte[] data){
        try{
            if(editorIn==null)return;
            editorIn.send(data,0,data.length);
            events.log("SX TX "+L6.hex(data,0,data.length));
        }catch(IOException|RuntimeException ex){closeEditor();events.log(ex.toString());}
    }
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
        closeEditor();
        selected=-1;
        stopMonitor();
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
                                    if(monitor!=null)monitor.packet(rx.index,copy);
                                    events.log("RX "+L6.hex(copy,0,len));
                                    decoder.feed(copy,0,len,events::cc,events::scene,events::note);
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
            events.log("TX "+L6.hex(data,0,data.length));
        } catch(IOException|RuntimeException e){ close("Error TX: "+e.getMessage()); }
    }
}
