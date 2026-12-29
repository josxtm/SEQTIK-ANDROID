package studio.l6;

import java.io.*;

public class Captures {
    public static void main(String[] args)throws IOException{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
        Studio model=new Studio(bytes->{throw new AssertionError("TX inesperado");});
        int[] original=new int[66];
        for(int i=0;i<66;i++)original[i]=model.cc(i);
        for(int row=0;row<38;row++){
            Snapshot s=new Snapshot(StudioBench.parse(in.readLine()));
            model.load(s);
            for(int i=0;i<66;i++)assert original[i]==model.cc(i):row+" slot "+i;
            for(int i=95;i<115;i+=2)assert s.at(i)<=Snapshot.limit(i);
            if(row==2)assert s.midiControl()==0; // 03-mixer-control-via-midi
            if(row==3)assert s.midiControl()==1; // 04-midi-channel
            if(row==0){assert s.at(107)==317&&s.at(111)==755;}
            if(row==5){assert s.at(107)==2000&&s.at(111)==2000;}
            int probe=row-9;
            if(probe==3)assert model.channel==5;
            if(probe==4)assert model.channel==1;
            if(probe==7||probe==8)assert s.at(5)==8-probe;
            if(probe>=15&&probe<=26)assert s.at(115+probe-15)==0;
            if(probe==27)assert s.at(91)==1;
            if(probe==28)assert s.at(91)==0&&s.at(87)==60;
            model.tick(row*100);
        }
        System.out.println("OK Companion d97fb14: 9 tramas L6 + 29 capturas de sonda. 66 CC por lectura, Control MIDI 03/04 Off/On, canal, FX, AUX, REC y pads sin TX");
    }
}
