package org.mwave.seqtik.soundlab;

import android.os.Bundle;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

final class Engine {
    interface Updates { void update(String text); default void metrics(String line){} }
    final Bundle result=new Bundle();
    final ByteArrayOutputStream pcm=new ByteArrayOutputStream();
    final JSONArray blocks=new JSONArray();
    final Recipe recipe;
    final Updates progress;
    final int number;
    final Metrics meter=new Metrics();
    long start;
    long[] report;
    Engine(Recipe r,int number,Updates u){recipe=r;this.number=number;progress=u;}
    private native int run(byte[] fw,int n,int v,int gate);
    private native int timed(byte[] fw,int n,int v,int gate,int lead,int tail);
    private byte[] trace;
    private native int preset(byte[] fw,int n,int v,int gate,int lead,int tail,int address);
    private native int routed(byte[] fw,int n,int v,int gate,int lead,int tail,int channel);
    void execute(byte[] fw){
        int status=Profiles.usb(recipe)
            ?preset(fw,recipe.note(),recipe.velocity(),recipe.gateMs(),recipe.leadMs(),recipe.tailMs(),Profiles.address(recipe))
            :recipe!=null&&recipe.runtimeSha().equals(RoutePin.LIB)
            ?routed(fw,recipe.note(),recipe.velocity(),recipe.gateMs(),recipe.leadMs(),recipe.tailMs(),Profiles.part(recipe).channel())
            :recipe!=null&&recipe.runtimeSha().equals(TimedPin.LIB)
            ?timed(fw,recipe.note(),recipe.velocity(),recipe.gateMs(),recipe.leadMs(),recipe.tailMs())
            :run(fw,recipe==null?-1:recipe.note(),recipe==null?0:recipe.velocity(),recipe==null?0:recipe.gateMs());
        req(status==0,switch(status){
            case 1 -> "FWSC rechazado por STOCK";
            case 2 -> "Arranque sin LCD o DMA válidos";
            case 3 -> "Reinicio, descarte MIDI o parada en arranque";
            case 7 -> "El editor no respondió a la consulta ROUT · toma detenida";
            case 6 -> "USB virtual sin respuesta o interrumpido · vuelve a verificar";
            case 4 -> "Extracción incompleta · revisa UART, DMA, reloj y tiempo límite";
            default -> "Fallo JNI o motor "+status;
        });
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
            case 4 -> {
                req(trace==null&&pcm.size()==0&&a[0]>start,"Orden de verificación USB");
                Profiles.verify(recipe,bytes);
                trace=bytes;start=a[0];
                progress.update("Toma "+number+"/2 · "+Profiles.label(recipe)+" · ROUT CH1-4 verificada · capturando");
            }
            case 2 -> {
                req(!Profiles.usb(recipe)||trace!=null,"PCM sin verificación de preset");
                req(bytes.length==4*a[1]&&pcm.size()==4*a[0]&&pcm.size()+bytes.length<=4*MAX_FRAMES,"DMA");
                meter.append(bytes,0);pcm.write(bytes);
                if(blocks.length()%32==0)progress.metrics(meter.line());
                blocks.put(new JSONArray(Arrays.copyOf(a,5)));
                if(blocks.length()%32==1)progress.update("Toma "+number+"/2  ·  "+
                    Math.min(99,(a[3]-start)*100/(((long)recipe.leadMs()+recipe.tailMs()+recipe.gateMs())*240000))+" %");
            }
            case 3 -> { report=a;progress.metrics(meter.line());req(meter.frames==a[4],"Contador DAC distinto"); }
            default -> {return false;}
        }
        return true;
    }
    byte[] stamps() throws Exception {
        JSONArray stamps=new JSONArray().put(new JSONArray(Arrays.copyOf(report,6))).put(blocks)
            .put(android.util.Base64.encodeToString(result.getByteArray("lcd"),android.util.Base64.NO_WRAP))
            .put(result.getString("boot"));
        if(Profiles.usb(recipe)){
            req(trace!=null&&report[0]==start,"Inicio distinto del verificado");
            stamps.put(android.util.Base64.encodeToString(trace,android.util.Base64.NO_WRAP)).put(start);
        }
        return stamps.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
}
