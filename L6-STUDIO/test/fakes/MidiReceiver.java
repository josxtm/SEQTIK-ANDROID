package android.media.midi;
public abstract class MidiReceiver {
    public abstract void onSend(byte[] bytes,int off,int len,long timestamp);
}
