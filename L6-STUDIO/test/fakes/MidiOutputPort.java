package android.media.midi;
public class MidiOutputPort implements java.io.Closeable {
    public MidiReceiver listener;
    public boolean closed;
    public void connect(MidiReceiver r){listener=r;}
    public void close(){closed=true;}
}
