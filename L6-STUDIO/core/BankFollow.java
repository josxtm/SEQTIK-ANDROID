package studio.l6;

import java.util.Arrays;

/** Selection follows the most recent eligible encoder CC, not a panel button message. */
public final class BankFollow {
    private static final int ECHO_MS=600;
    private final Studio model;
    private final long[] buffered=new long[16*128], sentAt=new long[128];
    private final int[] sentValue=new int[128];
    private long sequence;
    public BankFollow(Studio model){this.model=model;reset();}
    public void reset(){
        clearBuffer();
        Arrays.fill(sentValue,-1);
    }
    public void clearBuffer(){
        Arrays.fill(buffered,0);
        sequence=0;
    }
    public void outgoing(byte[] b,long now){
        if(b.length==3&&(b[0]&255)==0xaf+model.channel){
            int cc=b[1]&127;
            sentAt[cc]=now;
            sentValue[cc]=b[2]&127;
        }
    }
    public int receive(int channel,int cc,int value,long now,boolean waiting){
        if(channel<1||channel>16||cc<1||cc>119||value<0||value>127)return -1;
        if(channel==model.channel&&sentValue[cc]==value&&now-sentAt[cc]<=ECHO_MS)return -1;
        if(waiting){
            buffered[128*(channel-1)+cc]=++sequence;
            return -1;
        }
        if(channel!=model.channel)return -1;
        for(int i=0;i<54;i++)if(model.cc(i)==cc&&!model.mods[i].active)return i;
        return -1;
    }
    public int resolve(){
        int slot=-1;
        long last=0;
        for(int i=0;i<54;i++){
            int cc=model.cc(i);
            if(cc<1||model.mods[i].active)continue;
            long order=buffered[(model.channel-1)*128+cc];
            if(order>last){last=order;slot=i;}
        }
        clearBuffer();
        return slot;
    }
}
