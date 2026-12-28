package android.media.midi;
public class MidiDevice implements java.io.Closeable {
    public MidiInputPort in=new MidiInputPort();
    public MidiOutputPort out=new MidiOutputPort();
    public boolean closed;
    public int rx=-1,tx=-1;
    public MidiInputPort openInputPort(int i){tx=i;return in;}
    public MidiOutputPort openOutputPort(int i){rx=i;return out;}
    public void close(){closed=true;}
}
