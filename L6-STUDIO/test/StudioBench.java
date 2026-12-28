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
        assert "260303_190013.WAV".equals(Snapshot.file(parse(capture.get(1))));
        List<Integer> scenes=new ArrayList<>();
        new L6.Decoder().feed(new byte[]{-64,0,1,-8,2},0,5,a::receive,(ch,pc)->scenes.add(pc));
        assert scenes.equals(Arrays.asList(0,1,2));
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
        int count=tx.size();
        identity[12]=49;
        link.start(0,s,95,11);link.accept(identity,1);
        assert tx.size()==count+1&&!link.busy();
        identity[12]=50;
        link.start(0,s,95,11);link.accept(identity,1);link.accept(f,2);
        assert tx.size()==count+3&&!link.busy();
        int changes=0;
        for(int i=0;i<133;i++){
            int max=Snapshot.limit(i);
            if(max<0)continue;
            byte[] baseline=parse(capture.get(0));
            Snapshot previous=new Snapshot(baseline);
            int next=previous.at(i)==max?0:max;
            link.start(0,previous,i,next);
            link.accept(identity,1);
            link.accept(baseline,2);
            byte[] sent=tx.get(tx.size()-1);
            int op=i==5?4:i<10?6:i<14?7:i<91?15:i<115?19:20;
            assert sent[4]==49&&sent[5]==op;
            if(op==19)assert 95+4*sent[6]+2*sent[7]==i&&sent[8]+128*sent[9]==next;
            if(op==20)assert 115+sent[6]+6*sent[7]==i&&sent[8]==next;
            if(op==15)assert 87+sent[6]==i&&sent[7]==next&&sent[8]==0;
            if(op==6||op==7)assert (op==6?6:10)+sent[6]==i&&sent[7]==next;
            link.accept(Snapshot.command(0,11),3);
            assert link.busy()&&tx.get(tx.size()-1)==sent;
            link.accept(Snapshot.command(0,op),4);
            baseline[5+i]=(byte)(next%128);
            if(op==19)baseline[6+i]=(byte)(next/128);
            link.accept(baseline,5);
            assert done.get(done.size()-1).equals("Cambio verificado")&&!link.busy();
            changes++;
        }
        assert changes==35;
        System.out.println("OK: 35 ajustes individuales, ACK ajeno ignorado y relectura simulada");
        for(int shape=0;shape<3;shape++){
            a.reset();a.receive(1,83,4);a.mods[48].shape=shape;
            a.mods[48].depth=63;a.toggle(48,5000);
            for(int t=0;t<2000;t+=25){a.tick(5000+shape*2000+t);assert a.get(48)>=0&&a.get(48)<=127;}
        }
        a.reset();tx.clear();
        a.set(48,50);a.set(48,117);a.tick(12000);
        assert tx.size()==1&&tx.get(0)[2]==117;
        System.out.println("OK: 117 sin eco, 66 CC, LFO, mapa, límites, captura MIT, sesión y ACK simulados");
    }
}
