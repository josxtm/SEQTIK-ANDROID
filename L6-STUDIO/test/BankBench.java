package studio.l6;

import java.util.*;
import java.nio.file.*;

public final class BankBench {
    private static final int[] FIRST={1,11,21,33,43,53,63,73,83};

    public static void main(String[] args)throws Exception{
        List<byte[]> tx=new ArrayList<>();
        Studio model=new Studio(tx::add);
        BankFollow follow=new BankFollow(model);
        L6.Decoder decoder=new L6.Decoder();
        byte[] raw=StudioBench.parse(Files.readAllLines(Paths.get("test/capture.txt")).get(0));
        long time=2000;
        for(int pass=0;pass<2;pass++){
            if(pass==1){
                raw[25]=3; // MIDI channel 4, reversed mapping.
                for(int i=0;i<54;i++)raw[26+i]=(byte)(FIRST[(53-i)/6]+(53-i)%6);
                model.load(new Snapshot(raw));follow.reset();
            }
            int channel=pass==0?1:4;
            for(int bank=0;bank<9;bank++){
                for(int strip=0;strip<6;strip++){
                    int slot=6*bank+strip,addr=pass==0?slot:53-slot;
                    int cc=FIRST[addr/6]+addr%6;
                    int[] got={-1};
                    final long now=time;
                    L6.Listener listener=(ch,n,v)->{
                        model.receive(ch,n,v);
                        got[0]=follow.receive(ch,n,v,now,false);
                    };
                    decoder.feed(new byte[]{(byte)(0xaf+channel),(byte)cc},0,2,listener);
                    decoder.feed(new byte[]{-8,0},0,2,listener);
                    assert got[0]==slot&&model.get(slot)==0;
                    model.tick(time);assert tx.isEmpty();
                    assert follow.receive(channel+1,cc,32,time,false)==-1;
                    model.set(slot,117);model.tick(time+30);
                    assert tx.size()==1;
                    assert Arrays.equals(tx.get(0),new byte[]{(byte)(0xaf+channel),(byte)cc,117});
                    follow.outgoing(tx.remove(0),time+30);
                    assert follow.receive(channel,cc,117,time+40,false)==-1;
                    assert follow.receive(channel,cc,116,time+50,false)==slot;
                    assert follow.receive(channel,cc,117,time+631,false)==slot;
                    model.toggle(slot,time+800);
                    assert follow.receive(channel,cc,40,time+900,false)==-1;
                    model.stop();
                    time+=1000;
                }
                System.out.println("OK "+Studio.BANK[bank]+" CH MIDI "+channel+" · 6 RX / 6 TX");
            }
            for(int i=54;i<66;i++)assert follow.receive(channel,model.cc(i),127,time,false)==-1;
        }
        model.reset();follow.reset();
        assert follow.receive(4,83,64,time,true)==-1;
        assert follow.receive(4,1,7,time,true)==-1;
        assert follow.receive(1,63,0,time,true)==-1;
        assert follow.receive(4,119,127,time,true)==-1;
        model.load(new Snapshot(raw));
        assert follow.resolve()==53&&follow.resolve()==-1;
        follow.receive(4,1,7,time,true);follow.clearBuffer();assert follow.resolve()==-1;
        raw[26]=raw[27]=8;model.load(new Snapshot(raw));
        assert follow.receive(4,8,7,time,false)==-1;
        assert follow.receive(4,0,1,time,false)==-1;
        assert follow.receive(4,127,1,time,false)==-1;
        assert tx.isEmpty();
        System.out.println("OK R03 · 108 rutas de ida y vuelta, exclusiones, temporización, mapa temprano y CC ambiguo");
    }
}
