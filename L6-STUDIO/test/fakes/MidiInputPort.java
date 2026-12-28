package android.media.midi;
public class MidiInputPort implements java.io.Closeable {
    public byte[] sent;
    public boolean closed;
    public void send(byte[] b,int off,int len) throws java.io.IOException {
        sent=java.util.Arrays.copyOfRange(b,off,off+len);
    }
    public void close(){closed=true;}
}
