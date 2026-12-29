// SPDX-License-Identifier: GPL-3.0-only
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.mwave.seqtik.lab006.LabBridge.*;

/** Replay control metadata only, without advancing voices or measuring time. */
final class Plan {
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        List<String> rows=Files.readAllLines(Paths.get("campaign/performance.csv"));
        List<String> events=Files.readAllLines(Paths.get("campaign/events.csv"));
        Map<String,String> profiles=new HashMap<>();
        profiles.put("BASS303","2"); profiles.put("SLOOP","5");
        profiles.put("PROPHET","3"); profiles.put("CZ1","4"); profiles.put("MIX4","2+5+3+4");
        Set<String> seen=new HashSet<>();
        ByteBuffer b=ByteBuffer.allocateDirect(2048).order(ByteOrder.nativeOrder());
        for (String line:rows.subList(1,rows.size())) {
            String[] r=line.split(",",-1);
            int f=Integer.parseInt(r[3]), rep=Integer.parseInt(r[4]);
            if (!r[0].equals(r[1]+"-"+f+"-"+rep) || !seen.add(r[0]) ||
                !r[2].equals(profiles.get(r[1])) || (f!=128 && f!=256) ||
                rep<1 || rep>3 || !r[5].equals("NOT_RUN")) throw new AssertionError(line);
            for (int i=6;i<r.length;i++) if (!r[i].isEmpty()) throw new AssertionError(line);
            if (rep!=1) continue;
            int[] keys=Arrays.stream(r[2].split("[+]")).mapToInt(Integer::parseInt).toArray();
            long[] h=new long[keys.length];
            for (int i=0;i<h.length;i++) {
                h[i]=open(keys[i],44100,0);
                if (h[i]<=0) throw new AssertionError();
            }
            int prev=-1, applied=0;
            for (String e:events.subList(1,events.size())) {
                String[] x=e.split(",");
                int frame=Integer.parseInt(x[0]), k=Integer.parseInt(x[1]);
                if (frame<prev || frame%f!=0 || frame>=88064) throw new AssertionError(e);
                prev=frame;
                int a=Integer.parseInt(x[3]), v=Integer.parseInt(x[4]);
                for (int i=0;i<h.length;i++) if (k==keys[i]) {
                    int result;
                    switch (x[2]) {
                        case "on": result=noteOn(h[i],k,a,v); break;
                        case "off": result=noteOff(h[i],k,a); break;
                        case "release": result=release(h[i],k); break;
                        default: throw new AssertionError(e);
                    }
                    if (result!=OK) throw new AssertionError(e);
                    applied++;
                }
            }
            int steps=h.length==4 ? 1+3*f/32 : keys[0]==2 ? 1 : f/32;
            if (applied!=4*h.length || probe(h,b,f)!=steps) throw new AssertionError(line);
            for (int i=0;i<h.length;i++) if (close(h[i],keys[i])!=OK) throw new AssertionError();
        }
        if (seen.size()!=30) throw new AssertionError();
        System.out.println("PASS 10 dry control plans, 30 physical rows NOT_RUN");
    }
}
