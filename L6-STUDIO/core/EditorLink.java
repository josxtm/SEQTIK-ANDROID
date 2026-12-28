package studio.l6;

import java.util.Arrays;
import static studio.l6.Snapshot.*;

/** A user-initiated read, or one confirmed change with fresh preflight and readback. */
public final class EditorLink {
    public interface Host {
        void transmit(byte[] bytes);
        void loaded(Snapshot s);
        void finish(String result);
    }
    private final Host host;
    public final String[] files=new String[4];
    private int phase, index, desired, pad;
    private Snapshot before;
    private long deadline, pulse;
    private byte[] change;
    public boolean busy(){return phase!=0;}
    public EditorLink(Host h){host=h;}
    public void start(long now,Snapshot previous,int setting,int target){
        if(busy())return;
        index=setting;
        desired=target;
        before=previous;
        change=index<0?null:edit(index,target);
        phase=1;
        deadline=now+1800;
        pulse=now+100;
        host.transmit(new byte[]{-16,126,0,6,1,-9});
    }
    public void cancel(){phase=0;before=null;change=null;}
    private void end(String s){cancel();host.finish(s);}
    public void tick(long now){
        if(!busy())return;
        if(now>=deadline){end("Sin respuesta · comprobar en L6");return;}
        if(phase>=3 && now>=pulse){pulse=now+100;host.transmit(command(49,11));}
    }
    public void accept(byte[] f,long now){
        if(phase==1){
            if(f.length!=15||f[0]!=-16||f[1]!=126||f[3]!=6||f[4]!=2||f[5]!=82||
                f[6]!=114||f[7]!=0||f[8]!=11||f[9]!=0||f[14]!=-9)return;
            if(change!=null && (f[10]!=49||f[11]!=46||f[12]!=50||f[13]!=48)){
                end("Escritura bloqueada · requiere 1.20");return;
            }
            phase=2;
            host.transmit(command(43));
        }else if((phase==2||phase==4)&&matches(f,42)){
            Snapshot s;
            try{s=new Snapshot(f);}catch(IllegalArgumentException ex){end(ex.getMessage());return;}
            host.loaded(s);
            if(phase==4){
                end(s.at(index)==desired && (index<87||index>90||s.at(index+4)==0)?
                    "Cambio verificado":"Sin verificar · releer");return;
            }
            if(change!=null){
                if(before==null||before.at(index)!=s.at(index)||
                    index>=87&&index<=90&&before.at(index+4)!=s.at(index+4)){
                    end("Ajuste cambiado · revisar");return;
                }
                phase=3;
                host.transmit(change);
            }else{
                phase=5;
                Arrays.fill(files,null);
                pad=0;
                host.transmit(command(70,2,pad));
            }
        }else if(phase==3 && f.length==7 && matches(f,0)&&f[5]==change[5]){
            phase=4;
            host.transmit(command(43));
        }else if(phase==5&&matches(f,69)&&f.length>=8&&f[5]==2&&f[6]==pad){
            files[pad]=file(f);
            if(++pad==4)end("Lectura completa");
            else host.transmit(command(70,2,pad));
        }else return;
        deadline=now+1800;
    }
}
