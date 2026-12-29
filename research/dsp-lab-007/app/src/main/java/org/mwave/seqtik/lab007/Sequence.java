// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import java.io.*;

/** Metadata only. Preserve row order, including simultaneous events. */
final class Sequence {
    static final int PERIOD=88064;
    private final int[][] rows=new int[16][5];
    Sequence(InputStream input) throws IOException {
        try (BufferedReader r=new BufferedReader(new InputStreamReader(input,"UTF-8"))) {
            if (!"frame,key,op,a,b".equals(r.readLine())) throw new IOException("Cabecera");
            for (int i=0;i<rows.length;i++) {
                String[] x=r.readLine().split(",");
                int[] e=rows[i];
                for (int j=0;j<5;j++) if (j!=2) e[j]=Integer.parseInt(x[j]);
                e[2]=x[2].equals("on") ? Rack.ON : x[2].equals("off") ? Rack.OFF :
                     x[2].equals("release") ? Rack.RELEASE : 0;
                if (e[2]==0 || e[0]!=(i/4)*22016 || e[1]!=Rack.ORDER[i%4])
                    throw new IOException("Plan");
            }
            if (r.readLine()!=null) throw new IOException("Filas");
        }
    }
    int apply(long frame,int profile,Rack rack) {
        int pos=(int)(frame%PERIOD), n=0;
        if (pos%22016!=0) return 0;
        for (int[] e:rows) if (e[0]==pos && (profile==0 || e[1]==profile)) {
            rack.event(e[2],e[1],e[3],e[4]);
            n++;
        }
        return n;
    }
}
