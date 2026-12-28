package org.mwave.seqtik.soundlab;
import java.util.*;
final class Plan {
    static void req(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
    record Note(int start,int length,int velocity,List<Integer> pitches){}
    static class Track {
        String name="Pista",file="";int root=60,id;
        static final int DEFAULT=-999;
        int[] params=new int[16]; List<Note> notes=new ArrayList<>();
        boolean pcm(){return !file.isEmpty();}
    }
}
