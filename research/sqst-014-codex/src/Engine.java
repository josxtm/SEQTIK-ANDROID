package org.mwave.seqtik.soundlab;

import android.os.Bundle;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Engine {
    interface Updates { void update(String text); }
    final Bundle result=new Bundle();
    final ByteArrayOutputStream pcm=new ByteArrayOutputStream();
    final JSONArray blocks=new JSONArray();
    final Recipe recipe;
    final Updates progress;
    final int number;
    long start;
    long[] report;
    Engine(Recipe r,int number,Updates u){recipe=r;this.number=number;progress=u;}
    private native int run(byte[] fw,int n,int v,int gate);
    void execute(byte[] fw){
        int status=run(fw,recipe==null?-1:recipe.note(),recipe==null?0:recipe.velocity(),recipe==null?0:recipe.gateMs());
        req(status==0,"Motor "+status+" · comprobar FWSC, LCD, DMA y ciclos");
        req(recipe==null||report!=null,"Sin informe");
    }
    // Called synchronously on the engine thread. JNI propagates rejection to the supervisor.
    boolean accept(int kind,byte[] bytes,long[] a) throws Exception {
        switch(kind){
            case 0 -> result.putString("flash",hash(bytes));
            case 1 -> {
                start=a[0];
                result.putString("boot",Arrays.toString(a));
                String witness=Policy.digest(hash(bytes)+Arrays.toString(a));
                result.putString("witness",witness);
                result.putByteArray("lcd",bytes);
                if(recipe!=null)req(recipe.initialFlashSha().equals(result.getString("flash"))
                    &&recipe.presetWitnessSha().equals(witness),"Estado LCD/flash cambiado");
            }
            case 2 -> {
                req(bytes.length==4*a[1]&&pcm.size()==4*a[0]&&pcm.size()+bytes.length<=4*MAX_FRAMES,"DMA");
                pcm.write(bytes);
                blocks.put(new JSONArray(Arrays.copyOf(a,5)));
                if(blocks.length()%32==1)progress.update("Toma "+number+"/2  ·  "+
                    Math.min(99,(a[3]-start)*100/((1000L+recipe.gateMs())*240000))+" %");
            }
            case 3 -> report=a;
            default -> {return false;}
        }
        return true;
    }
    byte[] stamps() throws Exception {
        return new JSONArray().put(new JSONArray(Arrays.copyOf(report,6))).put(blocks)
            .put(android.util.Base64.encodeToString(result.getByteArray("lcd"),android.util.Base64.NO_WRAP))
            .put(result.getString("boot")).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}
