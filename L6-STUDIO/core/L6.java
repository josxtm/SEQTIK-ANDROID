package studio.l6;

import java.util.Locale;

public final class L6 {
    // Adapted from philmillman/zoom-l6-companion, src/config/midiConfig.ts (MIT).
    public enum Control {
        MUTE(93,94,95,102,103,104), LEVEL(83,84,85,86,87,88), PAN(73,74,75,76,77,78);
        private final int[] map;
        Control(int... map) { this.map = map; }
        public int cc(int strip) {
            if (strip < 1 || strip > map.length) throw new IllegalArgumentException();
            return map[strip-1];
        }
        public byte[] message(int strip, int value) {
            if (value < 0 || value > 127 || (this == MUTE && value != 0 && value != 127))
                throw new IllegalArgumentException();
            return new byte[]{(byte)0xb0, (byte)cc(strip), (byte)value};
        }
    }

    public static String hex(byte[] data, int offset, int count) {
        StringBuilder s = new StringBuilder();
        for (int i=0; i<Math.min(count,24); i++)
            s.append(String.format(Locale.ROOT,"%02X ",data[offset+i]&255));
        if (count>24) s.append("… (").append(count).append(" bytes)");
        return s.toString();
    }

    public interface Listener { void cc(int channel, int number, int value); }

    // One decoder per byte stream. Real-time bytes can interrupt any message.
    public interface Program {void scene(int channel,int program);}
    public interface Note {void note(int channel,int number,int velocity);}
    public static final class Decoder {
        private int kind;
        private int pc;
        private int channel, number = -1;
        public void feed(byte[] bytes, int offset, int length, Listener listener) {
            feed(bytes,offset,length,listener,(c,p)->{});
        }
        public void feed(byte[] bytes,int offset,int length,Listener listener,Program program){
            feed(bytes,offset,length,listener,program,(ch,n,v)->{});
        }
        public void feed(byte[] bytes,int offset,int length,Listener listener,Program program,Note note){
            for (int i=offset; i<offset+length; i++) {
                int b = bytes[i]&255;
                if (b >= 0xf8) continue;
                if (b >= 0x80) {
                    pc=(b&240)==192?(b&15)+1:0;
                    kind=b&240;
                    channel = kind==0xb0||kind==0x90||kind==0x80?(b&15)+1:0;
                    number = -1;
                } else if(pc!=0){program.scene(pc,b);}
                else if (channel != 0) {
                    if (number < 0) number = b;
                    else {
                        if(kind==0xb0)listener.cc(channel,number,b);
                        else note.note(channel,number,kind==0x80?0:b);
                        number = -1;
                    }
                }
            }
        }
    }
}
