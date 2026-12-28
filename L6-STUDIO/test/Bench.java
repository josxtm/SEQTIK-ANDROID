package studio.l6;
import java.util.*;
import static studio.l6.L6.Control.*;

public class Bench {
    public static void main(String[] args) {
        int[][] expected={{93,94,95,102,103,104},{83,84,85,86,87,88},{73,74,75,76,77,78}};
        int n=0;
        for(L6.Control c:values()) for(int strip=1;strip<=6;strip++)
            for(int v=0;v<=127;v+=c==MUTE?127:1) {
                byte[] data=c.message(strip,v);
                int number=expected[c.ordinal()][strip-1];
                assert Arrays.equals(data,new byte[]{-80,(byte)number,(byte)v});
                List<String> rx=new ArrayList<>();
                new L6.Decoder().feed(data,0,3,(ch,id,val)->rx.add(ch+"/"+id+"/"+val));
                assert rx.equals(Collections.singletonList("1/"+number+"/"+v));
                n++;
            }
        L6.Decoder decoder=new L6.Decoder();
        List<String> got=new ArrayList<>();
        L6.Listener listener=(ch,id,v)->got.add(ch+"/"+id+"/"+v);
        decoder.feed(new byte[]{1,-80,93,0},1,2,listener);
        byte[] stream={-8,127,93,0,-112,93,127,-65,83,64,-16,93,0,-9,73,4};
        decoder.feed(stream,0,stream.length,listener);
        assert got.equals(Arrays.asList("1/93/127","1/93/0","16/83/64"));
        for(Runnable invalid:new Runnable[]{()->MUTE.message(0,0),()->LEVEL.message(7,0),
            ()->PAN.message(1,-1),()->LEVEL.message(1,128),()->MUTE.message(1,1)}){
            try { invalid.run(); throw new AssertionError(); } catch(IllegalArgumentException ok){}
        }
        System.out.println("OK: "+n+" TX/RX simulados, flujo MIDI y 5 entradas inválidas");
    }
}
