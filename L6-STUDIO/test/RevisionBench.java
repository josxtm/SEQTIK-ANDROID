package studio.l6;

import java.util.ArrayList;
import java.util.List;

public final class RevisionBench {
    public static void main(String[] args){
        List<byte[]> sent=new ArrayList<>();
        Studio m=new Studio(sent::add);
        int[] defaults={64,64,64,64,0,0,0,64,100};
        for(int i=0;i<54;i++)assert Studio.nominal(i)==defaults[i/6];
        assert Studio.nominal(54)==-1;
        assert Studio.note(60).equals("C3")&&Studio.note(61).equals("C#3");
        assert Studio.padLevel(0).equals("−∞ dB")&&Studio.padLevel(49).equals("0 dB");
        assert Studio.padLevel(59).equals("+10 dB");
        for(int i=0;i<66;i++){
            int t=i*100;
            assert m.get(i)<0&&!m.requested(i)&&!m.received(i)&&!m.flip(i);
            m.receive(1,m.cc(i),0);
            assert m.received(i);
            if(i>=54&&i!=64){
                assert m.flip(i)&&m.get(i)==127;
                assert m.flip(i)&&m.get(i)==0;
            }else assert !m.flip(i);
            m.set(i,64);
            assert m.requested(i)&&m.get(i)==64&&!m.received(i)&&m.confirmed(i)==0;
            m.abandon();
            assert m.get(i)==0&&m.received(i);
            m.set(i,85);
            m.receive(1,m.cc(i),28);
            assert m.get(i)==85&&m.requested(i);
            m.set(i,99);
            m.tick(t);
            assert sent.size()==i+1&&sent.get(i)[2]==99&&m.requested(i);
            m.receive(1,m.cc(i),34);
            assert m.received(i)&&m.get(i)==34&&!m.requested(i);
            m.tick(t+30);
            assert sent.size()==i+1;
        }
        assert m.rxCount()==66;
        m.reset();
        assert m.rxCount()==0&&m.get(48)==-1;
        System.out.println("OK R05 · 66 estados RX/solicitud/TX/RX, cancelación, 11 interruptores, 54 nominales, notas y dB de pads");
    }
}
