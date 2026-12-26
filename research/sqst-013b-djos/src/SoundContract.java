package org.mwave.seqtik.soundlab;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Objects;

/** Pure, audio-free contract. Admission booleans must come from the trusted Android supervisor,
 * not a user-provided JSON or catalog. This module is not a security boundary. */
public final class SoundContract {
    public static final String FIRMWARE_SHA="fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe";
    public static final String STOCK_REV="6aa022580b3f264b58ff60a73896436c0775c5e8";
    public static final String LOCAL_AUTHORITY="com.android.externalstorage.documents";
    public static final String TREE="primary:Documents/SEQTIK-SOUND-LAB";
    public static final int DAC_NUM=750000, DAC_DEN=17, WAV_HZ=44118, CHANNELS=2, BITS=16;
    public static final long MAX_FRAMES=15L*WAV_HZ;
    static void req(boolean x,String why) { if(!x) throw new IllegalArgumentException(why); }
    static void sha(String x){req(x!=null&&x.matches("[0-9a-f]{64}"),"SHA");}
    static void id(String s){req(s!=null&&s.matches("[A-Za-z0-9_.:-]{1,128}"),"ID");}
    static String hex(byte[] b){StringBuilder s=new StringBuilder(b.length*2);for(byte x:b){s.append(Character.forDigit((x&255)>>>4,16)).append(Character.forDigit(x&15,16));}return s.toString();}
    static String hash(byte[] b){try{return hex(MessageDigest.getInstance("SHA-256").digest(b));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
    /** Inputs derived from actual SAF grant, platform signature and current tablet/sync admission. */
    public record LocalGrant(String authority,String docId,boolean systemSigned,
            boolean persistedRead,boolean persistedWrite,boolean admittedTablet,
            boolean noCloudSyncVerified,boolean localVolumeVerified) {
        public void verify(){
            req(LOCAL_AUTHORITY.equals(authority)&&TREE.equals(docId),"REMOTE_OR_WRONG_TREE");
            req(systemSigned&&persistedRead&&persistedWrite&&admittedTablet&&noCloudSyncVerified&&localVolumeVerified,"LOCAL_ADMISSION");
        }
    }
    /** Canonical key includes exact state and recipe, not a mutable display name. No preset assumed. */
    public record Recipe(String runtimeRevision,String runtimeSha,String firmwareSha,
            String resourceManifestSha,String initialFlashSha,String setupRecipeSha,
            String presetWitnessSha,String catalogRevisionSha,String soundId,
            int note,int velocity,int leadMs,int gateMs,int tailMs,String mode) {
        public Recipe {
            req(STOCK_REV.equals(runtimeRevision)&&FIRMWARE_SHA.equals(firmwareSha),"PIN");sha(runtimeSha);
            sha(resourceManifestSha);sha(initialFlashSha);sha(setupRecipeSha);
            sha(presetWitnessSha);sha(catalogRevisionSha);id(soundId);
            req(note>=0&&note<=127&&velocity>=1&&velocity<=127,"MIDI");
            req(leadMs>=200&&leadMs<=1000&&gateMs>=100&&gateMs<=4000&&tailMs>=200&&tailMs<=8000
                    &&(long)leadMs+gateMs+tailMs<=14_000,"DURATION");
            req("STOCK_240MHz_INTERPRETER_DAC_PCM16".equals(mode),"MODE");
        }
        /** SHA256 of versioned, length-prefixed UTF-8 fields and big endian i32; no ambiguous concatenation. */
        public String key(){
            try {
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                DataOutputStream d=new DataOutputStream(data);
                for(String f:new String[]{"fm1.sound.recipe/v1",runtimeRevision,runtimeSha,firmwareSha,
                        resourceManifestSha,initialFlashSha,setupRecipeSha,presetWitnessSha,catalogRevisionSha,soundId,mode}) {
                    byte[] b=f.getBytes(StandardCharsets.UTF_8);d.writeInt(b.length);d.write(b);
                }
                for(int n:new int[]{note,velocity,leadMs,gateMs,tailMs,DAC_NUM,DAC_DEN,CHANNELS,BITS}) d.writeInt(n);
                return hash(data.toByteArray());
            }catch(IOException impossible){throw new IllegalStateException(impossible);}
        }
    }
    public static long pcmBytes(long frames){req(frames>0&&frames<=MAX_FRAMES,"FRAMES");return Math.multiplyExact(frames,4);}
    /** Standard PCM RIFF header only, never generates samples. Integer WAV rate plus exact rational in sidecar. */
    public static byte[] header(long frames){
        long n=pcmBytes(frames);
        ByteBuffer b=ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt((int)(36+n))
                .put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short)1)
                .putShort((short)CHANNELS).putInt(WAV_HZ).putInt(WAV_HZ*4).putShort((short)4)
                .putShort((short)BITS).put("data".getBytes(StandardCharsets.US_ASCII)).putInt((int)n);
        return b.array();
    }
    public static void verifyHeader(byte[] first44,long frames,long actualFileBytes){
        req(actualFileBytes==44+pcmBytes(frames),"LENGTH");req(MessageDigest.isEqual(first44,header(frames)),"HEADER");
    }
    /** Local only, never exported. Receipt is immutable after readback and must distinguish command time and observed PCM. */
    public record Receipt(String recipeKey,String pcmSha,String wavSha,String sidecarSha,
            long frames,long wavBytes,long cycleStart,long commandOn,long commandOff,long cycleEnd,
            long firstDmaCycleLo,long firstDmaCycleHi,long halves,long midiDroppedDelta,long starvedDelta,
            long resetsDelta,boolean rawDac,boolean presetVerified,boolean rightsVerified,
            boolean reReadVerified,boolean qualityAccepted) {
        public void verify(Recipe recipe){
            sha(recipeKey);sha(pcmSha);sha(wavSha);sha(sidecarSha);
            req(recipe.key().equals(recipeKey),"RECIPE");
            req(wavBytes==44+pcmBytes(frames),"GEOMETRY");
            req(cycleStart>=0&&cycleEnd>=cycleStart&&cycleEnd-cycleStart<=15L*240_000_000L,"CYCLE_BUDGET");
            req(commandOn==cycleStart+240_000L*recipe.leadMs()
                &&commandOff==commandOn+240_000L*recipe.gateMs()
                &&cycleEnd>=commandOff+240_000L*recipe.tailMs(),"EVENT_TIMING");
            req(firstDmaCycleLo>=cycleStart&&firstDmaCycleHi>=firstDmaCycleLo&&firstDmaCycleHi<=cycleEnd&&halves>0,"DMA");
            req(midiDroppedDelta==0&&starvedDelta==0&&resetsDelta==0,"ENGINE_FAULT");
            req(rawDac&&presetVerified&&rightsVerified&&reReadVerified&&qualityAccepted,"EVIDENCE");
        }
    }
    /** Logical transaction; actual marker storage is SAF implementation gated separately.
     * Successful journal record requires full readback before admission. A crash before commit is not visible. */
    public enum State {QUEUED,CAPTURING,VERIFYING,PAUSED,CANCELLED,FAILED,COMMITTED}
    public static final class Job {
        private final Recipe recipe; private State state=State.QUEUED;private Receipt accepted;
        public Job(Recipe recipe){this.recipe=Objects.requireNonNull(recipe);}
        public synchronized State state(){return state;}
        public synchronized void start(LocalGrant grant){grant.verify();req(state==State.QUEUED||state==State.PAUSED,"STATE");state=State.CAPTURING;}
        public synchronized void staged(){req(state==State.CAPTURING,"STATE");state=State.VERIFYING;}
        public synchronized void pause(){req(state==State.QUEUED||state==State.CAPTURING||state==State.VERIFYING,"STATE");state=State.PAUSED;}
        public synchronized void cancel(){req(state!=State.COMMITTED&&state!=State.CANCELLED&&state!=State.FAILED,"STATE");state=State.CANCELLED;}
        public synchronized void fail(){req(state!=State.COMMITTED&&state!=State.CANCELLED,"STATE");state=State.FAILED;}
        // Atomicity applies only to this in-memory gate. Marker must be durably constructed and
        // independently verified under the app-wide lock before invoking this method.
        public synchronized void commit(LocalGrant grant,Receipt r,boolean markerReadBack){
            req(state==State.VERIFYING,"STATE");grant.verify();r.verify(recipe);
            req(markerReadBack,"MARKER");accepted=r;state=State.COMMITTED;
        }
        public synchronized Receipt visible(){return state==State.COMMITTED?accepted:null;}
    }
    /** Exact tempo geometry in frames: absolute calculation avoids accumulated rounding. */
    public static long frameAtTicks(long ticks,long bpmNum,long bpmDen){
        req(ticks>=0&&ticks<=100_000_000&&bpmNum>0&&bpmNum<=100_000&&bpmDen>0&&bpmDen<=1000,"TEMPO");
        var num=java.math.BigInteger.valueOf(ticks).multiply(java.math.BigInteger.valueOf(60L*DAC_NUM)).multiply(java.math.BigInteger.valueOf(bpmDen));
        var den=java.math.BigInteger.valueOf(960L*DAC_DEN).multiply(java.math.BigInteger.valueOf(bpmNum));
        return num.divide(den).longValueExact();
    }
}
