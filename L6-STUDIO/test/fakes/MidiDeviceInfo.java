package android.media.midi;
import android.os.Bundle;
public class MidiDeviceInfo {
    public static final int TYPE_USB=1;
    public static final String PROPERTY_PRODUCT="product",PROPERTY_NAME="name";
    private final int id;
    public MidiDeviceInfo(int id){this.id=id;}
    public int getType(){return TYPE_USB;}
    public int getId(){return id;}
    public Bundle getProperties(){return new Bundle();}
    public PortInfo[] getPorts(){
        PortInfo[] p=new PortInfo[6];
        for(int i=0;i<6;i++) p[i]=new PortInfo(i);
        return p;
    }
    public static class PortInfo {
        public static final int TYPE_INPUT=1;
        private final int i;
        PortInfo(int i){this.i=i;}
        public int getPortNumber(){return i%3;}
        public int getType(){return i<3?1:2;}
        public String getName(){return null;}
    }
}
