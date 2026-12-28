package studio.l6;
import android.content.Context;
import android.media.midi.*;
import java.util.*;

public class EngineBench extends Context implements MidiEngine.Events {
    private final MidiManager manager=new MidiManager();
    private boolean open,tx;
    private int received;
    public <T> T getSystemService(Class<T> type){return type.cast(manager);}
    public void state(String label,boolean connected,boolean writable){open=connected;tx=writable;}
    public void refresh(){}
    public void log(String line){}
    public void cc(int ch,int cc,int v){assert ch==1 && cc==93 && v==127;received++;}

    public static void main(String[] args){ new EngineBench().run(); }
    void run(){
        MidiEngine e=new MidiEngine(this,this);
        e.start();
        List<MidiEngine.Endpoint> p=e.ports();
        assert MidiEngine.original("ZOOM LiveTrak L6") && !MidiEngine.original("ZOOM L6max");
        assert MidiEngine.candidates(p).size()==2;
        assert MidiEngine.candidates(p.subList(0,5)).isEmpty();
        assert MidiEngine.candidates(p.subList(6,12)).get(0).device.getId()==8;
        Set<String> labels=new HashSet<>();
        for(MidiEngine.Endpoint endpoint:p) labels.add(endpoint.label);
        assert p.size()==12 && labels.size()==12;
        e.open(p.get(3),p.get(6));
        assert manager.pending==null;
        e.open(p.get(4),null);
        MidiDevice first=new MidiDevice();
        manager.pending.onDeviceOpened(first);
        assert open && !tx && first.rx==1 && first.tx==-1;
        byte[] mute=L6.Control.MUTE.message(1,127);
        e.send(mute);
        assert first.in.sent==null;
        first.out.listener.onSend(mute,0,3,0);
        assert received==1;
        e.open(p.get(5),p.get(0));
        MidiDevice second=new MidiDevice();
        manager.pending.onDeviceOpened(second);
        assert first.closed && first.out.closed && open && tx && second.rx==2 && second.tx==0;
        assert second.in.sent==null;
        e.send(mute);
        assert Arrays.equals(second.in.sent,mute);
        manager.changes.onDeviceRemoved(p.get(0).device);
        assert !open && second.closed && second.in.closed && second.out.closed;
        second.out.listener.onSend(mute,0,3,0);
        assert received==1;
        e.open(null,p.get(2));
        MidiDevice busy=new MidiDevice();
        busy.in=null;
        manager.pending.onDeviceOpened(busy);
        assert busy.closed && !open;
        e.open(null,p.get(0));
        e.stop();
        MidiDevice late=new MidiDevice();
        manager.pending.onDeviceOpened(late);
        assert late.closed && !open && manager.changes==null;
        System.out.println("OK: motor simulado, puertos duplicados, RX, TX, retirada, ocupado y apertura tardía");
    }
}
