package studio.l6;
import java.nio.file.*;
import java.util.*;

public final class PadBench {
    public static void main(String[] args)throws Exception{
        List<byte[]> tx=new ArrayList<>();
        byte[] raw=StudioBench.parse(Files.readAllLines(Paths.get("test/capture.txt")).get(0));
        PadGate p=new PadGate(tx::add);
        for(int ch=1;ch<=16;ch++)for(int mode=0;mode<3;mode++){
            raw[25]=(byte)(ch-1);
            for(int i=0;i<4;i++){raw[11+i]=(byte)mode;raw[92+i]=(byte)(i==3?127:i*30);}
            Snapshot s=new Snapshot(raw);
            for(int i=0;i<4;i++){
                assert p.press(s,i,10+i,"file.wav",100);
                assert !p.press(s,i,20+i,"file.wav",101);
                assert p.down(i)&&p.recent(i,105)&&!p.recent(i,510);
                assert Arrays.equals(tx.get(i),new byte[]{(byte)(0x8f+ch),raw[92+i],100});
            }
            assert tx.size()==4&&p.busy();
            for(int i=3;i>=0;i--){
                p.release(10+i,4000);
                assert Arrays.equals(tx.get(7-i),new byte[]{(byte)(0x7f+ch),raw[92+i],0});
            }
            p.releaseAll(4001);
            assert !p.busy()&&tx.size()==8;tx.clear();
        }
        System.out.println("OK 192 pares Note On/Off, 16 canales, 4 pads simultáneos, 3 modos, notas 0 y 127");
        raw[25]=0;
        Snapshot s=new Snapshot(raw);
        assert !p.press(null,0,1,null,0)&&!p.press(s,0,1,"—",0);
        raw[96]=1;
        Snapshot none=new Snapshot(raw);
        assert !p.press(none,0,1,null,0)&&p.receive(none,1,0,90,0)==-1;
        raw[96]=0;raw[92]=30;
        Snapshot dup=new Snapshot(raw);
        assert !p.press(dup,0,1,null,0)&&p.receive(dup,1,30,90,0)==-1;
        assert p.press(s,2,20,null,50);
        p.reset();p.release(20,80);
        assert tx.size()==1&&!p.busy();tx.clear();
        List<String> rx=new ArrayList<>();
        L6.Decoder d=new L6.Decoder();
        for(byte b:StudioBench.parse("90 00 F8 64 00 00 1E 7F 80 1E 40 91 00 01 B0 53 75 C0 02 F0 00 F7 00 00"))
            d.feed(new byte[]{b},0,1,(ch,c,v)->rx.add("CC"+c),(ch,n)->rx.add("PC"+n),
                (ch,n,v)->rx.add(p.receive(s,ch,n,v,300)+"/"+v));
        assert rx.equals(Arrays.asList("0/100","0/0","1/127","1/0","-1/1","CC83","PC2")):rx;
        assert p.last(0).equals("RX OFF")&&tx.isEmpty();
        EditorLink link=new EditorLink(new EditorLink.Host(){
            public void transmit(byte[] b){tx.add(b);}
            public void loaded(Snapshot s){}
            public void finish(String msg){assert msg.contains("ocupada");}
        });
        raw[92]=0;
        link.start(0,s,87,18);
        link.accept(StudioBench.parse("F0 7E 00 06 02 52 72 00 0B 00 31 2E 32 30 F7"),1);
        raw[93]=18;link.accept(raw,2);
        assert tx.size()==2&&!link.busy();
        System.out.println("OK CC/PC/notas fragmentadas, running status, reloj, Note On cero, nota duplicada, sin WAV, desconexión y conflicto previo sin escritura");
        TapTime t=new TapTime();
        t.tap(100);assert t.ms()<0;
        t.tap(600);t.tap(620);assert t.ms()==500;
        t.tap(1120);assert t.ms()==510;
        t.tap(3500);assert t.ms()==-1;
        t.tap(5500);assert t.ms()==2000;
        for(int i:new int[]{107,111}){
            for(int v:new int[]{0,9,2001})try{Snapshot.edit(i,v);throw new AssertionError();}catch(IllegalArgumentException ok){}
            byte[] edit=Snapshot.edit(i,2000);
            assert edit[6]==(i==107?3:4)&&edit[7]==0&&edit[8]+128*edit[9]==2000;
        }
        System.out.println("OK TAP local, rebote, pausa y rango Delay/Echo · 10–2000 ms");
    }
}
