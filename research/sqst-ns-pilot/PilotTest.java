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
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(p.getAssets(),new java.io.File("out/r2/ui.zip").getAbsolutePath());
        c.setup();
        assertEquals(0,p.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE);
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
    @Test public void visibleMetrics()throws Exception{
        var c=Robolectric.buildActivity(Pilot.class);
        Pilot p=c.get();
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(p.getAssets(),new java.io.File("out/r2/ui.zip").getAbsolutePath());
        c.setup();
        for(var t:p.metrics)assertEquals("—",t.getText().toString());
        p.showMetrics(11.25,131072,2902494,0,3,-1,0.125f,0);
        assertEquals(Pilot.GREEN,p.metrics[2].getCurrentTextColor());
        assertEquals(Pilot.GREEN,p.metrics[3].getCurrentTextColor());
        assertEquals("—",p.metrics[5].getText().toString());
        p.showMetrics(99.5,131072,3100000,14,8,12.5,0.125f,2);
        String[] expected={"99.5 %","128.0 MiB","3.100 ms","14","8 / 8","12.5 ms","0.125","2"};
        for(int i=0;i<8;i++)assertEquals(expected[i],p.metrics[i].getText().toString());
        for(int i:new int[]{2,3,7})assertEquals(Pilot.RED,p.metrics[i].getCurrentTextColor());
        View root=((ViewGroup)p.findViewById(android.R.id.content)).getChildAt(0);
        for(int w:new int[]{960,600}){
            int h=w==960?600:960;
            root.measure(View.MeasureSpec.makeMeasureSpec(p.dp(w),View.MeasureSpec.EXACTLY),
                         View.MeasureSpec.makeMeasureSpec(p.dp(h),View.MeasureSpec.EXACTLY));
            root.layout(0,0,p.dp(w),p.dp(h));
            assertTrue(p.keys.getHeight()>=p.dp(100));
            for(var t:p.metrics){
                assertEquals(1,t.getLineCount());
                assertTrue(t.getPaint().measureText(t.getText().toString())<=t.getWidth()-t.getPaddingLeft()-t.getPaddingRight());
            }
        }
        p.stopped();assertEquals("14",p.metrics[3].getText().toString());
        p.resetMetrics();assertEquals("—",p.metrics[3].getText().toString());
        c.pause().stop().destroy();
    }
}
