package studio.l6;

import java.nio.file.*;
import java.util.*;

public final class ReconnectBench {
    public static void main(String[] args)throws Exception{
        List<byte[]> tx=new ArrayList<>();
        Studio model=new Studio(tx::add);
        byte[] raw=StudioBench.parse(Files.readAllLines(Paths.get("test/capture.txt")).get(0));
        Snapshot factory=new Snapshot(raw);
        for(int i=0;i<66;i++)assert factory.at(21+i)==model.cc(i);
        AutoRead plan=new AutoRead();
        plan.arm(0,false);
        assert !plan.take(200,false);
        plan.arm(0,true);
        assert !plan.take(179,false)&&!plan.take(180,true)&&plan.take(181,false);
        assert !plan.take(2780,false)&&plan.take(2781,false)&&!plan.take(8000,false);
        plan.arm(0,true);
        assert plan.take(200,false);
        plan.cancel();
        assert !plan.pending()&&!plan.take(5000,false);

        // A non-default map, CH 3, with CC events arriving before EditorOpenReply.
        raw[25]=2;
        raw[26+48]=90;
        model.receive(1,83,3);
        model.receive(3,90,116);
        model.receive(3,90,117);
        model.receive(3,93,0);
        model.receive(3,119,127);
        model.receive(3,117,80);
        model.load(new Snapshot(raw));
        assert model.channel==3&&model.get(48)==117&&model.get(54)==0;
        assert model.get(65)==127&&model.get(64)==80&&model.rxCount()==4;
        model.tick(3000);assert tx.isEmpty();
        model.set(48,22);model.tick(3100);
        assert Arrays.equals(tx.get(0),new byte[]{-78,90,22});
        assert !model.received(48);
        model.receive(3,90,23);model.tick(3300);
        assert model.received(48)&&model.get(48)==23&&tx.size()==1;
        model.toggle(48,3500);model.set(8,100);
        model.reset();model.tick(4000);
        assert tx.size()==1&&!model.running()&&model.rxCount()==0;
        model.load(new Snapshot(raw));
        assert model.get(48)==-1;
        model.remember(48,23);model.toggle(48,5000);
        assert model.get(48)==-1&&!model.running()&&model.previous(48)==23;
        model.receive(3,90,0);
        assert model.get(48)==0&&model.previous(48)==-1;
        model.scene();model.tick(5100);
        assert model.get(48)==-1&&model.snapshot==null&&tx.size()==1;
        for(int i=0;i<128;i++)assert Studio.effect(i)==(i<26?0:i<51?1:i<80?2:i<105?3:4);
        assert Studio.effect(-1)==-1;
        tx.clear();
        List<String> done=new ArrayList<>();
        EditorLink link=new EditorLink(new EditorLink.Host(){
            public void transmit(byte[] b){tx.add(b);}
            public void loaded(Snapshot s){model.load(s);plan.cancel();}
            public void finish(String msg){done.add(msg);}
        });
        link.start(0,null,-1,0);
        byte[] ident=StudioBench.parse("F0 7E 00 06 02 52 72 00 0B 00 31 2E 32 30 00 F7");
        link.accept(ident,200);
        assert link.firmware.equals("1.20")&&tx.size()==2;
        link.accept(raw,400);
        assert link.readingFiles()&&!link.writing();
        link.tick(500);link.tick(2300);
        assert link.readingFiles()&&link.files[0]==null;
        link.accept(Snapshot.command(69,2,0,127,127,0,0),2310); // too late, still waiting for P2
        assert link.files[0]==null&&link.files[1]==null;
        for(int pad=1;pad<4;pad++){
            link.accept(Snapshot.command(69,2,pad,127,127,0,0),2320+pad);
            assert "—".equals(link.files[pad]);
        }
        System.out.println("OK R07 · P1 timeout, respuesta tardía descartada, P2–P4 completados");
        assert !link.busy()&&model.snapshot!=null&&done.get(0).contains("parciales");
        for(byte[] b:tx)assert b[1]==126||b[4]==43||b[4]==70||Arrays.equals(b,Snapshot.command(49,11));
        System.out.println("OK R02: 66 CC, 128 valores FX, lectura automática, reintento, RX antes del mapa, historial, reconexión y archivos parciales");
    }
}
