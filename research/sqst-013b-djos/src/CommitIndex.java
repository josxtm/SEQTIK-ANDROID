package org.mwave.seqtik.soundlab;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Rebuildable logical index, not a filesystem security boundary. Marker requires separate
 * validated SAF readback of WAV, sidecar, stamps, license and trusted admission. */
public final class CommitIndex {
    public record Marker(String recipeKey,String attempt,String wavSha,String sidecarSha,String stampsSha) {
        public Marker {
            sha(recipeKey);sha(wavSha);sha(sidecarSha);sha(stampsSha);
            req(attempt!=null&&attempt.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"),"ATTEMPT");
        }
        public String wavName(){return "take-"+attempt+".wav";}
        public String sidecarName(){return "take-"+attempt+".json";}
        public String stampsName(){return "take-"+attempt+".stamps.json";}
        public String markerName(){return "ready-"+attempt+".commit";}
        public byte[] encode(){
            String body=String.join("\n","FM1_SOUND_COMMIT_V1",recipeKey,attempt,wavSha,sidecarSha,stampsSha)+"\n";
            return (body+hash(body.getBytes(StandardCharsets.US_ASCII))+"\n").getBytes(StandardCharsets.US_ASCII);
        }
        public static Marker parse(byte[] b){
            req(b!=null&&b.length<512,"MARKER_SIZE");
            for(byte c:b)req(c==10||(c>=32&&c<=126),"MARKER_ASCII");
            String[] lines=new String(b,StandardCharsets.US_ASCII).split("\n",-1);
            req(lines.length==8&&"FM1_SOUND_COMMIT_V1".equals(lines[0])&&lines[7].isEmpty(),"MARKER_FORMAT");
            Marker m=new Marker(lines[1],lines[2],lines[3],lines[4],lines[5]);
            req(Arrays.equals(b,m.encode()),"MARKER_SHA");
            return m;
        }
    }
    public enum Result { INSERTED, DUPLICATE, CONFLICT }
    private final Map<String,Marker> entries=new HashMap<>();
    private final Set<String> conflicted=new HashSet<>();
    // Caller checked receipt, trusted provenance, current tablet admission and exact readback.
    // No overwrite. A conflicting marker quarantines the recipe (both originals retained).
    public synchronized Result admit(Marker m,Recipe recipe,Receipt receipt,String observedStampsSha,LocalGrant grant){
        grant.verify();receipt.verify(recipe);sha(observedStampsSha);
        req(m.recipeKey.equals(receipt.recipeKey()) && m.wavSha.equals(receipt.wavSha())
            && m.sidecarSha.equals(receipt.sidecarSha()) && m.stampsSha.equals(observedStampsSha),"MARKER_MISMATCH");
        if(conflicted.contains(m.recipeKey))return Result.CONFLICT;
        Marker prev=entries.get(m.recipeKey);
        if(prev==null){entries.put(m.recipeKey,m);return Result.INSERTED;}
        if(prev.equals(m))return Result.DUPLICATE;
        conflicted.add(m.recipeKey);return Result.CONFLICT;
    }
    public synchronized Marker select(String recipeKey){return conflicted.contains(recipeKey)?null:entries.get(recipeKey);}
}
