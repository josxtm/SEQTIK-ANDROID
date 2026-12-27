// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.nativeprobe;
import java.nio.*;
import android.content.res.AssetManager;
import android.view.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE)
public class PilotTest {
    @Test public void buffer(){
        assertEquals(-1,NativeSynth.render(null,128));
        assertEquals(-1,NativeSynth.render(ByteBuffer.allocate(1024),128));
        ByteBuffer b=ByteBuffer.allocateDirect(1024).order(ByteOrder.nativeOrder());
        assertEquals(-1,NativeSynth.render(b,129));
        assertEquals(-1,NativeSynth.render(b.asReadOnlyBuffer(),128));
        b.position(4);assertEquals(-1,NativeSynth.render(b,127));
        assertEquals(-1,NativeSynth.render(b,0));
    }
    @Test public void controls()throws Exception{
        var c=Robolectric.buildActivity(Pilot.class);
        Pilot p=c.get();
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(p.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
        c.setup();
        assertEquals(10,p.engines.size());
        java.util.Set<Integer> ids=new java.util.HashSet<>();
        for(int i=0;i<10;i++){
            p.populate(i);assertFalse(java.util.Set.of(1,4,8,13,14).contains(p.engine));
            for(int j=0;j<p.presets.size();j++){p.preset=j;assertTrue(ids.add(p.id()));}
        }
        assertEquals(62,ids.size());p.populate(0);
        assertEquals(0,p.id());
        p.populate(9);p.preset=2;p.change();
        assertEquals("TIGHT KIT",p.presets.get(2).optString("name"));assertEquals(10*256+2,p.id());
        p.keys.layout(0,0,1400,300);
        assertEquals(36,p.keys.hit(50,201));assertEquals(37,p.keys.hit(100,28));
        assertEquals(-1,p.keys.hit(-1,200));
        Bus b=new Bus(p,p.id());p.bus=b;b.ready=true;
        p.keys.touch(1,36);p.keys.touch(2,36);p.keys.touch(3,38);p.keys.touch(1,-1);
        assertEquals(2,b.queue.size());
        p.keys.touch(2,-1);assertEquals(3,b.queue.size());
        assertEquals(90,b.queue.remove().value());assertEquals(38,b.queue.remove().note());
        assertEquals(0,b.queue.remove().value());
        for(int i=0;i<129;i++)b.send(60,64);
        assertTrue(b.panic.get());
        p.populate(0);p.change();assertFalse(b.ready);assertEquals(60,p.base);
        p.bus=null;c.pause().stop().destroy();
    }
}
