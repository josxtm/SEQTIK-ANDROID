package studio.l6;
import java.util.*;
import java.nio.file.*;

public final class StudioBench {
    static byte[] parse(String s){
        String[] parts=s.split(" ");
        byte[] b=new byte[parts.length];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(parts[i],16);
        return b;
    }
    public static void main(String[] args)throws Exception{
        List<byte[]> tx=new ArrayList<>();
        Studio a=new Studio(tx::add);
        assert a.get(48)==-1;
        new L6.Decoder().feed(new byte[]{-80,83,117},0,3,a::receive);
        a.tick(0);
        assert a.get(48)==117&&a.received(48)&&tx.isEmpty();
        a.receive(2,83,4);
        assert a.get(48)==117;
        List<String> capture=Files.readAllLines(Paths.get("test/capture.txt"));
        byte[] f=parse(capture.get(0));
        Snapshot s=new Snapshot(f);
        for(int i=0;i<66;i++){
            assert a.cc(i)==s.at(21+i);
            a.receive(1,a.cc(i),0);
            assert a.get(i)==0;
            a.set(i,127);
            a.tick(25*i);
            assert tx.size()==i+1&&tx.get(i)[1]==a.cc(i);
        }
        a.load(s);
        for(int i=0;i<54;i++){a.receive(1,a.cc(i),64);a.toggle(i,2000);}
        tx.clear();
        for(int i=2000;i<3000;i++)a.tick(i);
        assert tx.size()<=40&&tx.size()>0;
        a.stop();tx.clear();a.tick(4000);assert tx.isEmpty();
        byte[] other=f.clone();
        other[26]=other[27]=10;
        a.load(new Snapshot(other));
        assert a.cc(0)==-1&&a.cc(1)==-1&&a.get(48)==-1;
        other[5]=46;
        try{new Snapshot(other);throw new AssertionError();}catch(IllegalArgumentException ok){}
        assert Arrays.equals(Snapshot.edit(107,915),parse("F0 52 00 00 31 13 03 00 13 07 F7"));
        for(int i=0;i<133;i++){
            int max=Snapshot.limit(i);
            if(max>=0)assert Snapshot.edit(i,max)[4]==49;
            try{Snapshot.edit(i,max+1);throw new AssertionError();}catch(IllegalArgumentException ok){}
        }
        List<String> done=new ArrayList<>();
        EditorLink link=new EditorLink(new EditorLink.Host(){
            public void transmit(byte[] b){tx.add(b);}
            public void loaded(Snapshot state){a.load(state);}
            public void finish(String msg){done.add(msg);}
        });
        byte[] identity=parse("F0 7E 00 06 02 52 72 00 0B 00 31 2E 32 30 F7");
        link.start(0,null,-1,0);link.accept(identity,1);
        Snapshot.Frames frames=new Snapshot.Frames();
        for(byte b:f)frames.feed(new byte[]{b},msg->link.accept(msg,2));
        for(int p=0;p<4;p++)link.accept(Snapshot.command(69,2,p,127,127,0,0),3);
        assert !link.busy()&&a.snapshot!=null&&tx.size()==6;
        link.start(0,s,95,11);link.accept(identity,1);link.accept(f,2);
        assert Arrays.equals(tx.get(tx.size()-1),Snapshot.edit(95,11));
        link.accept(Snapshot.command(0,19),3);
        f[100]=11;link.accept(f,4);
        assert done.get(1).equals("Cambio verificado");
        link.start(0,s,95,11);link.tick(2000);assert !link.busy();
        System.out.println("OK: 117 sin eco, 66 CC, LFO, mapa, límites, captura MIT, sesión y ACK simulados");
    }
}
