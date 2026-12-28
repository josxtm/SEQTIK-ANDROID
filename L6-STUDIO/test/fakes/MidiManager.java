package android.media.midi;
import android.os.Handler;
public class MidiManager {
    public static class DeviceCallback {
        public void onDeviceAdded(MidiDeviceInfo info){}
        public void onDeviceRemoved(MidiDeviceInfo info){}
    }
    public interface OnDeviceOpenedListener {void onDeviceOpened(MidiDevice d);}
    public DeviceCallback changes;
    public OnDeviceOpenedListener pending;
    public void registerDeviceCallback(DeviceCallback c,Handler h){ changes=c; }
    public void unregisterDeviceCallback(DeviceCallback c){ changes=null; }
    public MidiDeviceInfo[] getDevices(){return new MidiDeviceInfo[]{new MidiDeviceInfo(7),new MidiDeviceInfo(8)};}
    public void openDevice(MidiDeviceInfo info,OnDeviceOpenedListener callback,Handler h){pending=callback;}
}
