package studio.l6;

import java.nio.file.*;
import java.util.*;

public final class RefineBench {
    public static void main(String[] args)throws Exception{
        byte[] raw=StudioBench.parse(Files.readAllLines(Paths.get("test/capture.txt")).get(0));
        for(int flag:new int[]{0,1,2,127}){
            raw[9]=(byte)flag;
            Snapshot s=new Snapshot(raw);
            assert s.midiControl()==(flag<=1?flag:-1);
            assert s.at(107)==317&&s.at(108)==2;
            assert Snapshot.limit(4)<0;
        }
        raw[9]=0;
        for(int pos:new int[]{0,4,5,9,25,108,138}){
            byte[] bad=raw.clone();bad[pos]=(byte)128;
            try{new Snapshot(bad);throw new AssertionError(pos);}catch(IllegalArgumentException expected){}
        }
        Studio m=new Studio(bytes->{throw new AssertionError("TX inesperado");});
        BankFollow f=new BankFollow(m);
        m.load(new Snapshot(raw));
        for(int i=0;i<54;i++){
            int old=m.cc(i);
            m.receive(m.channel,old,84);
            m.set(i,42);
            m.scene();f.reset();
            assert m.get(i)<0&&m.rxCount()==0&&m.mapLabel().equals("MAPA ANTERIOR");
            raw[25]=(byte)(i%16);
            int channel=1+raw[25];
            int other=(i+11)%54;
            byte tmp=raw[26+i];raw[26+i]=raw[26+other];raw[26+other]=tmp;
            int cc=raw[26+i];
            m.receive(channel,cc,0);
            assert f.receive(channel,cc,0,i,true)==-1;
            m.load(new Snapshot(raw));
            assert f.resolve()==i&&m.received(i)&&m.get(i)==0&&m.rxCount()==1;
            assert m.mapLabel().equals("MAPA L6");
            m.tick(500*i);
        }
        m.reset();assert m.mapLabel().equals("CC DE FÁBRICA");
        System.out.println("OK R06.1 · offset 4 Off/On/desconocido, 7 tramas inválidas, FX 14 bits, 54 cambios de mapa y canal tras escena sin TX");
    }
}
