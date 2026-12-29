package studio.l6;

import java.util.*;

public final class SwitchBench {
    public static void main(String[] args){
        List<byte[]> sent=new ArrayList<>();
        Studio m=new Studio(sent::add);
        long now=0;
        for(int i=0;i<66;i++){
            if(i<54||i==64){assert !m.flip(i);continue;}
            m.remember(i,127);
            assert !m.flip(i)&&m.origin(i).isEmpty();
            int cc=m.cc(i);
            m.receive(1,cc,63);
            assert m.flip(i)&&m.target(i)==127&&m.origin(i).equals("…");
            assert m.flip(i)&&m.target(i)==63;
            m.tick(now+=30);
            assert sent.isEmpty();
            for(int expected:new int[]{127,0}){
                assert m.flip(i);
                m.tick(now+=30);
                assert Arrays.equals(sent.remove(0),new byte[]{-80,(byte)cc,(byte)expected});
                assert m.origin(i).equals("TX");
            }
            m.receive(2,cc,127);
            assert m.origin(i).equals("TX");
            m.receive(1,cc,64);
            assert m.origin(i).equals("RX")&&m.flip(i)&&m.target(i)==0;
            m.reset();m.tick(now+=30);
            assert sent.isEmpty()&&!m.flip(i);
            System.out.println(Studio.name(i)+" CC"+cc+" OK");
        }
        System.out.println("PASS · history, unknown, double tap, TX ON/OFF, RX override, disconnect");
    }
}
