package studio.l6;
import android.content.Context;
import android.media.midi.*;
import java.util.*;

public class EngineBench extends Context implements MidiEngine.Events {
    private final MidiManager manager=new MidiManager();
    private boolean open,tx;
    private int received,frames,notes;
    public void note(int ch,int n,int v){
        assert ch==3&&n==60&&v==(notes==0?100:0);notes++;
    }
    public void frame(byte[] data){
        assert Snapshot.matches(data,42);
        frames++;
    }
    static class Pair extends MidiDevice {
        final MidiInputPort sxIn=new MidiInputPort();
        final MidiOutputPort sxOut=new MidiOutputPort();
        public MidiInputPort openInputPort(int i){
            if(i==2)return sxIn;
            assert i==1;
            return super.openInputPort(i);
        }
        public MidiOutputPort openOutputPort(int i){
            if(i==2)return sxOut;
            assert i==1;
            return super.openOutputPort(i);
        }
    }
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
        // Open USB 1 and 2 at once, fragment editor packets around a normal CC.
        e.open(p.get(4),p.get(1));
        Pair pair=new Pair();
        manager.pending.onDeviceOpened(pair);
        List<Integer> ports=new ArrayList<>();
        assert e.monitor((port,data)->ports.add(port));
        pair.sxOut.listener.onSend(mute,0,3,0);
        pair.out.listener.onSend(new byte[]{-8},0,1,0);
        assert ports.equals(Arrays.asList(2,1))&&pair.sxIn.sent==null&&pair.in.sent==null;
        e.stopMonitor();
        pair.sxOut.listener.onSend(mute,0,3,0);
        assert ports.size()==2&&!pair.out.closed;
        System.out.println("OK R06 · captura pasiva USB 1 y 2 sin TX, cierre y descarte tardío");
        assert e.editor();
        byte[] query=Snapshot.command(43);
        e.sysex(query);
        assert Arrays.equals(pair.sxIn.sent,query)&&pair.in.sent==null;
        byte[] reply=Snapshot.command(42,3);
        pair.sxOut.listener.onSend(reply,0,3,0);
        pair.out.listener.onSend(mute,0,3,0);
        pair.sxOut.listener.onSend(reply,3,reply.length-3,0);
        assert received==2&&frames==1;
        pair.out.listener.onSend(new byte[]{-110,60},0,2,0);
        pair.out.listener.onSend(new byte[]{100,60,0},0,3,0);
        assert notes==2&&pair.in.sent==null;
        System.out.println("OK R07 · Note On y Note Off fragmentados USB 1, sin eco durante sesión USB 2");
        e.closeEditor();
        pair.sxOut.listener.onSend(reply,0,reply.length,0);
        assert frames==1&&pair.sxIn.closed&&pair.sxOut.closed&&!pair.out.closed;
        e.send(mute);
        assert Arrays.equals(pair.in.sent,mute);
        manager.changes.onDeviceRemoved(p.get(0).device);
        e.open(p.get(10),p.get(7));
        Pair replacement=new Pair();
        manager.pending.onDeviceOpened(replacement);
        assert replacement.in.sent==null&&replacement.sxIn.sent==null;
        pair.out.listener.onSend(mute,0,3,0);
        assert received==2;
        replacement.out.listener.onSend(mute,0,3,0);
        assert received==3;
        System.out.println("OK R02: USB 1 y 2 simultáneos, SysEx fragmentado, cierre aislado y cambio de ID");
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
