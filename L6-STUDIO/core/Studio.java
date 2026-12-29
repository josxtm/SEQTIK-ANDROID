package studio.l6;

import java.util.Arrays;

/** Single-threaded API. Slots follow the original L6 snapshot order (Companion MIT). */
public final class Studio {
    public interface Sender { void send(byte[] data); }
    public static final String[] BANK={"HIGH","MID FREQ","MID","LOW","AUX 1","AUX 2","EFX","PAN","LEVEL","MUTE"};
    public static final String[] EXTRA={"MONO 3","MONO 4","USB 1/2","USB 3/4","FX TYPE","COMP"};
    public static final String[] FX={"Hall","Room","Spring","Delay","Echo"};
    public static final int[] TYPES={1,26,51,80,105};
    public static String name(int slot){
        return slot<60?BANK[slot/6]+" · CH"+(1+slot%6):EXTRA[slot-60];
    }
    private final Sender sink;
    private final int[] map=new int[66], value=new int[66], pending=new int[66];
    private final boolean[] rx=new boolean[66];
    public int channel=1;
    public Snapshot snapshot;
    private long next;
    private int cursor;
    // Keep only the newest pre-map value for each MIDI address, never replay on TX.
    private final int[] early=new int[16*128], history=new int[66];
    public int previous(int i){return history[i];}
    public void remember(int i,int v){
        if(v>=0&&v<128&&value[i]<0&&map[i]>0)history[i]=v;
    }
    public String profile(){return channel+Arrays.toString(map);}
    public int rxCount(){
        int n=0;
        for(boolean seen:rx)if(seen)n++;
        return n;
    }
    public static int effect(int v){
        if(v<0)return -1;
        for(int i=TYPES.length-1;i>0;i--)if(v>=TYPES[i])return i;
        return 0;
    }
    public void abandon(){
        stop();
        Arrays.fill(pending,-1);
    }
    public void scene(){
        forget();
        snapshot=null;
    }
    public final Mod[] mods=new Mod[54];
    public Studio(Sender output){
        sink=output;
        for(int i=0;i<54;i++) mods[i]=new Mod();
        reset();
    }
    public void reset(){
        snapshot=null;
        channel=1;
        int[] first={1,11,21,33,43,53,63};
        for(int i=0;i<42;i++) map[i]=first[i/6]+i%6;
        for(int i=0;i<6;i++){
            map[42+i]=L6.Control.PAN.cc(i+1);
            map[48+i]=L6.Control.LEVEL.cc(i+1);
            map[54+i]=L6.Control.MUTE.cc(i+1);
        }
        System.arraycopy(new int[]{109,110,113,114,117,119},0,map,60,6);
        forget();
    }
    public void forget(){
        abandon();
        Arrays.fill(early,-1);
        Arrays.fill(history,-1);
        Arrays.fill(value,-1);
        Arrays.fill(rx,false);
        Arrays.fill(pending,-1);
    }
    public void load(Snapshot s){
        int[] fresh=new int[66];
        for(int i=0;i<66;i++){
            int cc=s.at(21+i);
            fresh[i]=cc>0 && cc<=119?cc:-1;
            for(int j=0;j<i;j++) if(cc==s.at(21+j)) fresh[i]=fresh[j]=-1;
        }
        boolean changed=channel!=1+s.at(20)||!Arrays.equals(map,fresh);
        if(changed){
            abandon();
            Arrays.fill(history,-1);
            for(int i=0;i<66;i++){
                int v=snapshot==null&&fresh[i]>0?early[s.at(20)*128+fresh[i]]:-1;
                value[i]=v;
                rx[i]=v>=0;
            }
        }
        Arrays.fill(early,-1);
        System.arraycopy(fresh,0,map,0,66);
        channel=1+s.at(20);
        snapshot=s;
    }
    public int cc(int slot){return map[slot];}
    public int get(int slot){return value[slot];}
    public static boolean binary(int i){return (i>=54&&i<=63)||i==65;}
    public int target(int i){return pending[i]>=0?pending[i]:value[i];}
    public String origin(int i){
        if(pending[i]>=0)return "…";
        return value[i]<0?"":rx[i]?"RX":"TX";
    }
    // A second tap before the next tick reverses the queued intent.
    public boolean flip(int i){
        if(!binary(i)||map[i]<1||target(i)<0)return false;
        int nextValue=target(i)>=64?0:127;
        pending[i]=value[i]>=0&&(value[i]>=64)==(nextValue>=64)?-1:nextValue;
        return true;
    }
    public boolean received(int slot){return rx[slot];}
    public void receive(int ch,int cc,int v){
        if(ch<1||ch>16||cc<1||cc>119||v<0||v>127)return;
        if(snapshot==null)early[(ch-1)*128+cc]=v;
        if(ch!=channel)return;
        for(int i=0;i<66;i++) if(map[i]==cc){
            value[i]=v;
            history[i]=-1;
            rx[i]=true;
        }
    }
    public void set(int i,int v){
        if(map[i]<1||v<0||v>127) return;
        if(i<54) mods[i].active=false;
        pending[i]=v;
    }
    public static final class Mod {
        public int shape,rate=5,depth=8;
        public boolean active;
        private int base;
        private long start;
        int sample(long now){
            double t=((now-start)*rate%10000)/10000.0;
            double wave=shape==0?Math.sin(2*Math.PI*t):shape==1?1-4*Math.abs(t-.5):t<.5?1:-1;
            return Math.max(0,Math.min(127,base+(int)Math.round(wave*depth)));
        }
    }
    public boolean running(){
        for(Mod m:mods) if(m.active)return true;
        return false;
    }
    public void toggle(int i,long now){
        Mod m=mods[i];
        if(value[i]<0||map[i]<1)return;
        m.active=!m.active;
        pending[i]=-1;
        m.base=value[i];
        m.start=now;
    }
    public void stop(){for(Mod m:mods)m.active=false;}
    // Latest gesture wins per slot. No backlog for modulation or RX.
    public void tick(long now){
        if(now<next)return;
        for(int pass=0;pass<2;pass++) for(int k=0;k<66;k++){
            int i=(cursor+k)%66;
            int v=pass==0?pending[i]:i<54 && mods[i].active?mods[i].sample(now):-1;
            if(v<0 || (pass==1 && v==value[i]))continue;
            pending[i]=-1;
            history[i]=-1;
            early[(channel-1)*128+map[i]]=-1;
            value[i]=v;
            rx[i]=false;
            next=now+25;
            cursor=(i+1)%66;
            sink.send(new byte[]{(byte)(0xaf+channel),(byte)map[i],(byte)v});
            return;
        }
    }
}
