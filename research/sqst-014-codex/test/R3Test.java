package org.mwave.seqtik.soundlab;

import android.content.Intent;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE)
public class R3Test {
    Lab a;
    @Before public void init(){
        a=Robolectric.buildActivity(Lab.class).setup().get();
    }
    TextView find(View v,String label){
        if(v instanceof TextView t && t.getText().toString().contains(label))return t;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            TextView found=find(g.getChildAt(i),label);
            if(found!=null)return found;
        }
        return null;
    }
    TextView view(String label){
        TextView t=find(a.getWindow().getDecorView(),label);
        assertNotNull(label,t);return t;
    }
    @Test public void privateAndPublic(){
        assertNotEquals(0,a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
        view("Diagnóstico visible").performClick();
        Intent i=shadowOf(a).getNextStartedActivity();
        assertEquals(1,i.getExtras().size());assertEquals(0,i.getIntExtra("code",-1));
        var d=Robolectric.buildActivity(Diagnostics.class,i).setup().get();
        assertEquals(0,d.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
        assertNotNull(find(d.getWindow().getDecorView(),"Sin operación terminada"));
        assertEquals(Diagnostics.label(0),Diagnostics.label(-1));
    }
    @Test public void guard(){
        view("Escuchar última").performClick();view("Confirma primero");
        view("Extraer dos").performClick();view("valida primero");
        view("Biblioteca ·").performClick();view("Confirma primero");
        view("Cancelar trabajo").performClick();view("No hay trabajo");
    }
    void submit(String action){
        Bundle b=new Bundle();b.putString("action",action);a.submit(b);
    }
    void reply(int code,String key){
        Message msg=Message.obtain(null,3);Bundle b=msg.getData();
        b.putInt("code",code);b.putString("text",Diagnostics.label(code));
        if(key!=null){b.putBoolean("committed",true);b.putString("last",key);}
        a.receive(msg);
    }
    @Test public void commitThenFail(){
        submit("capture");view("extracción silenciosa");
        Message m=Message.obtain(null,2);m.getData().putString("meter","DAC pendiente");a.receive(m);
        view("DAC pendiente");reply(3,"key-A");
        view("WAV · WAV verificado");
        var prefs=a.getSharedPreferences("pilot",0);
        assertEquals("key-A",prefs.getString("last",null));
        submit("capture");reply(13,null);
        view("Fallo de almacenamiento");assertEquals("key-A",prefs.getString("last",null));
        reply(3,"stale");assertEquals("key-A",prefs.getString("last",null));
    }
    @Test public void playbackOutcomes(){
        for(int code:new int[]{14,6,4}){
            submit("play");reply(code,null);view("WAV · "+Diagnostics.label(code));
        }
    }
    @Test public void cancelledBeforeConnection(){
        submit("capture");view("Cancelar trabajo").performClick();view("Servicio detenido");
        view("Diagnóstico visible").performClick();
        assertEquals(15,shadowOf(a).getNextStartedActivity().getIntExtra("code",0));
    }
    @Test public void gate(){
        assertThrows(IllegalArgumentException.class,()->Metrics.quality(0,0,0));
        assertThrows(IllegalArgumentException.class,()->Metrics.quality(0,32,0));
        assertThrows(IllegalArgumentException.class,()->Metrics.quality(0,66,33));
        assertThrows(IllegalArgumentException.class,()->Metrics.quality(1,99,0));
        Metrics.quality(0,67,33);
    }
    @Test public void routeAndWrites(){
        assertThrows(IllegalArgumentException.class,()->Preview.volume(0,false));
        assertThrows(IllegalArgumentException.class,()->Preview.volume(2,true));
        Preview.volume(1,false);
        for(int n:new int[]{-6,1,6})assertThrows(IllegalArgumentException.class,()->Preview.advance(2,n,6));
        assertEquals(2,Preview.advance(2,0,6));assertEquals(6,Preview.advance(2,4,6));
    }
    @Test public void clock(){
        for(int rate:new int[]{32000,44100,48000,96000,192000}){
            assertEquals(rate*17/10,Preview.frameCount(75000,rate));
            int frames=88235,total=Preview.frameCount(frames,rate);
            assertTrue(Policy.position(total-1)<frames*17L*rate);
            assertTrue(Policy.position(total)>=frames*17L*rate);
        }
        assertThrows(IllegalArgumentException.class,()->Preview.frameCount(0,48000));
    }
    @Test public void aggregateOnly(){
        Metrics m=new Metrics();m.frames=75000;m.squares=150000L*16384*16384;m.peak=32768;
        assertTrue(m.line().contains("1.700 s · RMS 0.500000 · pico 1.00000"));
        assertThrows(IllegalArgumentException.class,()->m.append(new byte[0],1));
    }
}
