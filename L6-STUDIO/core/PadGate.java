package studio.l6;

import java.util.Arrays;

/** MIDI key events only. A key release is not proof that a WAV stopped. */
public final class PadGate {
    public static final String[] MODES={"One Shot","Loop","Hold"};
    private final Studio.Sender send;
    private final int[] owner=new int[4], notes=new int[4], channels=new int[4];
    private final String[] last=new String[4];
    private final long[] at=new long[4];

    public PadGate(Studio.Sender sink){send=sink;reset();}
    public void reset(){
        Arrays.fill(owner,-1);
        Arrays.fill(last,"");
        Arrays.fill(at,0);
    }
    public boolean busy(){
        for(int p:owner)if(p>=0)return true;
        return false;
    }
    public boolean down(int i){return owner[i]>=0;}
    public String last(int i){return last[i];}
    public boolean recent(int i,long now){return !last[i].isEmpty()&&now-at[i]<400;}
    private void event(int i,String s,long now){last[i]=s;at[i]=now;}

    public static String blocked(Snapshot s,int i,String file){
        if(s==null)return "Leer USB 2";
        if(s.at(91+i)!=0)return "Sin nota";
        if(s.conflict(i,s.at(87+i)))return "Nota duplicada";
        if(s.at(6+i)>2)return "Modo desconocido";
        if("—".equals(file))return "Sin WAV";
        return "";
    }
    public boolean press(Snapshot s,int i,int pointer,String file,long now){
        if(i<0||i>3||pointer<0||down(i)||!blocked(s,i,file).isEmpty())return false;
        for(int p:owner)if(p==pointer)return false;
        int n=s.at(87+i),ch=1+s.at(20);
        owner[i]=pointer;notes[i]=n;channels[i]=ch;
        event(i,"TX ON",now);
        send.send(new byte[]{(byte)(0x8f+ch),(byte)n,100});
        return true;
    }
    public void release(int pointer,long now){
        if(pointer<0)return;
        for(int i=0;i<4;i++)if(owner[i]==pointer){
            owner[i]=-1;
            event(i,"TX OFF",now);
            send.send(new byte[]{(byte)(0x7f+channels[i]),(byte)notes[i],0});
            return;
        }
    }
    public void releaseAll(long now){
        for(int p:owner)release(p,now);
    }
    public int receive(Snapshot s,int ch,int note,int velocity,long now){
        if(s==null||ch!=1+s.at(20)||velocity<0||velocity>127)return -1;
        for(int i=0;i<4;i++)if(s.at(91+i)==0&&s.at(87+i)==note&&!s.conflict(i,note)){
            event(i,velocity==0?"RX OFF":"RX ON",now);
            return i;
        }
        return -1;
    }
}
