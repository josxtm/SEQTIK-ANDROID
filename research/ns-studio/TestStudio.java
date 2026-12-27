package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.graphics.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE)
public class TestStudio {
    Note note(int at,Integer... keys){return new Note(at,960,93,Arrays.asList(keys));}
    @Test public void clock(){
        Plan p=initial();
        p.tracks.get(0).notes.add(note(0,36));
        p.tracks.get(1).notes.add(note(0,38));
        p.tracks.get(2).notes.add(note(0,48,52,55));
        p.tracks.get(3).notes.add(note(960,60));
        p.tracks.get(4).file="a".repeat(64);p.tracks.get(4).notes.add(note(960,65));
        var events=p.timeline();assertEquals(88192L,p.period);
        assertArrayEquals(new int[]{0,1,2,3,-1,-1},Arrays.copyOf(p.parts,6));
        Set<Integer> owners=new HashSet<>();int n=0;
        for(var e:events)if(e.getOwner()>0){
            assertEquals(0,e.getFrame()%128);
            if(e.getVelocity()>0){
                assertEquals(93,e.getVelocity());assertTrue(owners.add(e.getOwner()));
                if(e.getLane()>=3){assertEquals(22016,e.getFrame());assertEquals(n++,owners.size()-1);}
            }else assertTrue(owners.remove(e.getOwner()));
        }
        assertTrue(owners.isEmpty());assertEquals(2,n);
        p.bpm=60;assertEquals(88192,p.timeline().get(events.size()-1).getFrame());
    }
    @Test public void ownership(){
        Plan p=initial();p.tracks.get(0).notes.add(note(0,36));p.tracks.get(0).notes.add(note(960,36));
        var e=p.timeline();int i=e.size()-3;assertEquals(0,e.get(i).getVelocity());assertEquals(93,e.get(i+1).getVelocity());
        assertNotEquals(e.get(i).getOwner(),e.get(i+1).getOwner());
        p.tracks.get(0).notes.clear();p.tracks.get(0).notes.add(new Note(0,1,93,List.of(50)));
        assertThrows(IllegalArgumentException.class,p::timeline);
    }
    @Test public void limits(){
        Plan p=initial();
        for(Track t:p.tracks)t.notes.add(note(0,50));
        assertThrows(IllegalArgumentException.class,p::timeline);
        p.tracks.get(5).mute=p.tracks.get(4).mute=true;p.timeline();
        Track t=p.tracks.get(0);t.notes.add(note(480,50));
        assertThrows(IllegalArgumentException.class,p::timeline);
        t.notes.clear();t.notes.add(note(0,40,41,42,43,44,45));
        assertThrows(IllegalArgumentException.class,p::timeline);
        t.solo=true;p.timeline();
        t.notes.clear();assertThrows(IllegalArgumentException.class,p::timeline);
        assertThrows(IllegalArgumentException.class,()->wav(new byte[64]));
    }
    @Test public void roundtrip()throws Exception{
        Plan p=initial();Track t=p.tracks.get(2);t.params[1]=31;t.notes.add(note(240,60,67));
        p.tracks.get(4).file="b".repeat(64);p.tracks.get(4).root=46;
        String snapshot=p.save();
        Plan restored=open(snapshot,Set.of(2560,0,1,2,1280));
        assertEquals(snapshot,restored.save());assertEquals(p.timeline(),restored.timeline());
        assertThrows(IllegalArgumentException.class,()->open(snapshot,Set.of(0)));
    }
    @Test public void gui()throws Exception{
        var c=Robolectric.buildActivity(Studio.class);
        Studio a=c.get();
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
        c.setup();
        assertEquals(0,a.getWindow().getAttributes().flags&8192);
        assertEquals(10,a.engines.size());assertEquals(62,a.sounds.size());
        for(int id:a.sounds.keySet()){
            assertFalse(Set.of(4,8,13).contains(id>>8));a.track().id=id;
            assertEquals(id,open(a.project.save(),a.sounds.keySet()).tracks.get(0).id);
        }
        a.screen.layout(0,0,1920,1200);
        a.screen.draw(new Canvas(Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888)));
        assertTrue(a.screen.zones.size()>40);
        a.arm();a.capture(1);a.capture(1);a.arm();assertEquals(960,a.project.tracks.get(1).notes.get(1).start());
        assertEquals(38,(int)a.project.tracks.get(1).notes.get(0).pitches().get(0));
        a.lane=0;
        a.remember();a.track().notes.add(note(0,60));a.history(true);assertEquals(0,a.track().notes.size());
        a.history(false);assertEquals(1,a.track().notes.size());
        c.pause().stop().destroy();
    }
}
