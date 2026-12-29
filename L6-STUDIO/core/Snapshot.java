package studio.l6;

import java.util.Arrays;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Restricted editor vocabulary adapted from Companion PROTOCOL.md (MIT). */
public final class Snapshot {
    private final byte[] data;
    public Snapshot(byte[] frame){
        if(frame.length!=139 || !matches(frame,42) || frame[5]!=3 || frame[25]>15)
            throw new IllegalArgumentException("Formato ajeno a L6");
        data=Arrays.copyOfRange(frame,5,138);
        for(byte b:data)if(b<0)throw new IllegalArgumentException("Datos de 8 bits");
    }
    // Companion layout 03: payload offset 4 (full frame byte 9). Not USB link status.
    public int midiControl(){return data[4]<=1?data[4]:-1;}
    public String midiLabel(){
        return midiControl()<0?"Desconocido ("+data[4]+")":midiControl()==1?"On":"Off";
    }
    public int at(int index){
        return index>=95&&index<115&&(index&1)==1?data[index]+128*data[index+1]:data[index];
    }
    public boolean conflict(int pad,int note){
        for(int j=0;j<4;j++)if(j!=pad&&at(91+j)==0&&at(87+j)==note)return true;
        return false;
    }
    public static boolean matches(byte[] f,int cmd){
        return f.length>=6&&f[0]==-16&&f[1]==82&&f[2]==0&&f[3]==0&&f[4]==cmd&&f[f.length-1]==-9;
    }
    public static byte[] command(int... bytes){
        byte[] f=new byte[bytes.length+5];
        f[0]=-16; f[1]=82; f[f.length-1]=-9;
        for(int i=0;i<bytes.length;i++){
            if(bytes[i]<0||bytes[i]>127)throw new IllegalArgumentException();
            f[i+4]=(byte)bytes[i];
        }
        return f;
    }
    public static int limit(int i){
        if(i>=95&&i<115&&i%2==1)return i==107||i==111?2000:100;
        if(i>=115&&i<=126||i==5)return 1;
        if(i>=6&&i<=9)return 2;
        if(i>=10&&i<=13)return 59;
        if(i>=87&&i<=90)return 127;
        return -1;
    }
    public static byte[] edit(int i,int v){
        if(v<0||v>limit(i)||((i==107||i==111)&&v<10))throw new IllegalArgumentException();
        if(i==5)return command(49,4,v);
        if(i<10)return command(49,6,i-6,v);
        if(i<14)return command(49,7,i-10,v);
        if(i<91)return command(49,15,i-87,v,0);
        if(i<115)return command(49,19,(i-95)/4,(i-95)/2%2,v%128,v/128);
        return command(49,20,(i-115)%6,(i-115)/6,v);
    }
    public static String file(byte[] f){
        if(f.length<12 || !matches(f,69)||f[5]!=2)return "?";
        if(f[7]==127&&f[8]==127)return "—";
        int n=f[9]+128*f[10];
        if(n<1||11+n>=f.length)return "?";
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(int i=11;i<11+n;i+=8){
            for(int k=0;k<7&&i+k+1<11+n;k++)
                out.write(f[i+k+1]|(((f[i]>>k)&1)<<7));
        }
        return new String(out.toByteArray(),StandardCharsets.UTF_16LE).replace("\0","");
    }
    public static final class Frames {
        public interface Target {void frame(byte[] bytes);}
        private final ByteArrayOutputStream buf=new ByteArrayOutputStream();
        public void feed(byte[] bytes,Target target){
            for(byte b:bytes){
                int v=b&255;
                if(v>=248)continue;
                if(v==240)buf.reset();
                else if(buf.size()==0)continue;
                else if(buf.size()>=1024 || v>=128&&v!=247){buf.reset();continue;}
                buf.write(v);
                if(v==247){byte[] f=buf.toByteArray();buf.reset();target.frame(f);}
            }
        }
    }
}
