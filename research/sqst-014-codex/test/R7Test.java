package org.mwave.seqtik.soundlab;

import android.content.*;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.nio.file.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.BatchTest.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,shadows={R4Test.Proc.class,R4Test.OS.class})
public class R7Test {
    R6Test rig;
    @Before public void fixture(){rig=new R6Test();rig.init();rig.space();}
    Recipe recipe(int ch,int note,int velocity){
        String id=Profiles.identity(witness,Profiles.FACTORY.parts().get(ch-1));
        return Policy.recipe(flash,witness,id,note,velocity,1000);
    }
    SoundIndex.Row row(int ch,int note,int velocity){
        return new SoundIndex.Row(recipe(ch,note,velocity),UUID.randomUUID().toString(),true);
    }
    @Test public void factoryIdentity(){
        assertEquals(pilot.key(),recipe(1,60,64).key());
        Set<String> keys=new HashSet<>();
        for(int ch=1;ch<=4;ch++){
            Recipe r=recipe(ch,60,64);
            assertTrue(keys.add(r.key()));assertEquals(ch,Profiles.part(r).channel());
            assertEquals(ch==1?Pin.LIB:RoutePin.LIB,r.runtimeSha());
        }
        assertThrows(IllegalArgumentException.class,()->Profiles.FACTORY.resolve(witness,pilot.soundId()+"-P5"));
        assertThrows(IllegalArgumentException.class,()->Profiles.FACTORY.resolve(flash,pilot.soundId()));
    }
    @Test public void selectionAndGate(){
        rig.ready(false);
        LinearLayout l=getField(rig.a,"choices");assertEquals(4,l.getChildCount());
        ((CheckBox)l.getChildAt(2)).setChecked(true);assertFalse(rig.start().isEnabled());
        assertThrows(IllegalArgumentException.class,rig.a::begin);
        ((CheckBox)l.getChildAt(0)).setChecked(false);assertTrue(rig.start().isEnabled());
        rig.a.begin();assertEquals(recipe(3,60,64).soundId(),rig.pending().getString("id"));
        rig.a.cancel();
        assertEquals(recipe(3,60,64).soundId(),((SharedPreferences)getField(rig.a,"prefs")).getString("state",""));
    }
    @Test public void indexed(){
        rig.a.chooseFolder(R4Test.A,R4Test.RW);
        R6Test.Nested provider=new R6Test.Nested();
        provider.attachInfo(rig.a,rig.a.getPackageManager().resolveContentProvider(LOCAL_AUTHORITY,0));
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(LOCAL_AUTHORITY,provider);
        var lib=new Library(rig.a,true,R4Test.A);
        var x=row(2,60,64);
        try{
            lib.catalog.rows.put(x.recipe().key(),x);lib.catalog.save();
            var again=new Library(rig.a,true,R4Test.A).catalog;again.load();
            assertEquals(x,again.rows.get(x.recipe().key()));
            String marker="ready-"+x.attempt()+".commit";
            var target=new TreeStore(lib).prepare(x.recipe(),x.attempt());
            lib.put(target.control(),marker,marker,"{}".getBytes());
            assertThrows(IllegalArgumentException.class,()->again.verified(x));
            rig.a.chooseFolder(R4Test.B,R4Test.RW);
            assertThrows(java.io.FileNotFoundException.class,()->new Library(rig.a,true,R4Test.B).catalog.load());
        }catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void drums(){
        rig.ready(false);
        LinearLayout l=getField(rig.a,"choices");
        ((CheckBox)l.getChildAt(0)).setChecked(false);
        ((CheckBox)l.getChildAt(3)).setChecked(true);
        rig.a.begin();
        assertEquals(36,rig.pending().getInt("note"));
        assertEquals(recipe(4,36,64).soundId(),rig.pending().getString("id"));
        rig.a.cancel();
    }
    @Test public void layers(){
        var x=row(2,60,64);var y=row(2,60,112);var z=row(2,72,64);
        assertEquals(x.bank(),y.bank());assertNotEquals(x.bank(),row(1,60,64).bank());
        assertSame(y,Sampler.nearest(List.of(x,y,z),61,103));assertSame(z,Sampler.nearest(List.of(x,y,z),71,104));
        assertThrows(IllegalArgumentException.class,()->Sampler.nearest(List.of(row(4,36,90)),37,90));
        assertEquals(2.0,Sampler.step(72,60,48000)/Sampler.step(60,60,48000),1e-10);
    }
    @Test public void voiceLifecycleWithoutPcm(){
        Sampler mix=new Sampler(48000,0.7f);
        Sampler.Sample control=new Sampler.Sample(row(1,60,64),new byte[0]);
        for(int i=0;i<24;i++)mix.event(new Sampler.Event(0,i,i%2,1,60,64,1),control);
        assertEquals(0,mix.steals);
        mix.event(new Sampler.Event(30,3,1,1,60,0,1),null);
        Sampler.Voice v=mix.allocate();assertEquals(3,v.owner);assertEquals(0,v.release);
        v.age=240;v.release=1560;assertEquals(0.5,v.envelope(mix.attack,mix.tail),0);
        v.release=3120;assertEquals(0,v.envelope(mix.attack,mix.tail),0);
        assertEquals(32767,Sampler.limit(100000));assertEquals(-32768,Sampler.limit(-100000));
        mix.panic();assertNull(mix.allocate().wav);
    }
    Score score()throws Exception{return ScoreInput.decode(Files.readAllBytes(Path.of("test/score-v2.json")));}
    @Test public void time()throws Exception{
        var s=score();assertEquals(2,s.getTracks().size());assertEquals(960,s.getPpqn());
        var events=ScoreInput.timeline(s,48000,CodePin.SHA,FIRMWARE_SHA);
        long prev=-1;Set<Integer> active=new HashSet<>();Set<Integer> simultaneous=new HashSet<>();
        for(var e:events){
            assertTrue(e.getFrame()>=prev);prev=e.getFrame();
            if(e.getOwner()<0)continue;
            if(e.getVelocity()>0){
                assertTrue(active.add(e.getOwner()));
                if(e.getFrame()==8)simultaneous.add(e.getChannel());
            }else assertTrue(active.remove(e.getOwner()));
        }
        assertEquals(Set.of(1,2),simultaneous);assertTrue(active.isEmpty());
        assertTrue(events.stream().anyMatch(e->e.getFrame()==144016&&e.getVelocity()>0));
    }
    @Test public void rejectBadScore()throws Exception{
        String raw=Files.readString(Path.of("test/score-v2.json"));
        for(String bad:List.of(raw.replace("960","480"),raw.replace("\"version\":2","\"version\":2,\"version\":2"),raw+"[]",raw.replace("\"channel\":1","\"channel\":17")))
            assertThrows(Exception.class,()->ScoreInput.decode(bad.getBytes()));
    }
    @Test public void assignment()throws Exception{
        Intent intent=new Intent(rig.a,Studio.class).putExtra("tree",R4Test.A.toString());
        Studio a=Robolectric.buildActivity(Studio.class,intent).setup().get();
        var x=row(1,60,64);var y=row(2,60,64);
        a.bind(score(),"control",Map.of(x.bank(),List.of(x),y.bank(),List.of(y)));
        List<Spinner> rows=getField(a,"selectors");
        assertEquals(2,rows.size());assertEquals(3,rows.get(0).getCount());
        rows.get(0).setSelection(1);rows.get(1).setSelection(2);
        assertNotEquals(rows.get(0).getSelectedItem(),rows.get(1).getSelectedItem());
    }
}
