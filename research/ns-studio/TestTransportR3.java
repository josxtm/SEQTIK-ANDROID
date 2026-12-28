package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.json.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE)
public class TestTransportR3 {
    private static Note note(int at,int len,Integer... pitches){return new Note(at,len,96,List.of(pitches));}
    private static List<Sampler.Event> events(Plan p){
        var out=new ArrayList<Sampler.Event>();
        for(var e:p.playbackTimeline())if(e.getOwner()>0)
            out.add(new Sampler.Event(e.getFrame(),e.getOwner(),e.getLane(),e.getChannel(),e.getNote(),e.getVelocity(),1));
        return out;
    }
    static class Gates {
        final Map<Integer,Integer> held=new HashMap<>();
        int on,off,flush;
        void send(Sampler.Event e){
            int k=e.lane()*128+e.pitch();
            if(e.velocity()>0){assertNull(held.put(k,e.owner()));on++;}
            else{assertEquals(Integer.valueOf(e.owner()),held.remove(k));off++;}
        }
        void release(){
            flush++;off+=held.size();held.clear();
        }
    }
    @Test public void usedBarsAndExactEnd(){
        for(int bars:new int[]{1,2,4,8}){
            Plan p=initial();
            p.tracks.get(0).notes.add(note(0,480,36,38));
            p.tracks.get(1).notes.add(note((bars-1)*3840+1920,1920,60));
            assertEquals(bars,p.usedBars());
            var ev=events(p);
            assertEquals(p.period,ev.get(ev.size()-1).frame());
            assertEquals((bars*88200L+64)/128*128,p.period);
            TransportCycle c=new TransportCycle(ev,p.period);
            Gates g=new Gates();
            int blocks=0;
            while(c.begin(false,false,g::send,g::release)){c.blockWritten();blocks++;}
            assertEquals((p.period+TransportCycle.TAIL)/128,blocks);
            assertTrue(g.held.isEmpty());assertEquals(3,g.on);assertEquals(3,g.off);
        }
    }
    @Test public void gapsSustainsAndEmpty(){
        Plan p=initial();
        assertEquals(0,p.usedBars());assertThrows(IllegalArgumentException.class,p::playbackTimeline);
        p.tracks.get(0).notes.add(note(0,120,36));
        p.tracks.get(2).notes.add(note(3*3840+3360,960,60,64,67));
        assertEquals(5,p.usedBars());events(p);
        p.tracks.get(2).notes.clear();assertEquals(1,p.usedBars());
        p.tracks.get(0).notes.clear();assertEquals(0,p.usedBars());
    }
    @Test public void loopBoundarySafeToggleAndOutputEpoch(){
        Plan p=initial();p.tracks.get(1).notes.add(note(0,3840,60));
        TransportCycle c=new TransportCycle(events(p),p.period);Gates g=new Gates();
        do{assertTrue(c.begin(true,false,g::send,g::release));c.blockWritten();}while(c.frame<p.period);
        long boundary=c.written;assertEquals(1,g.on);
        assertTrue(c.begin(true,false,g::send,g::release));
        assertEquals(1,g.off);assertEquals(2,g.on);assertEquals(1,g.held.size());
        assertEquals(p.period-128,c.position(boundary-128));
        assertEquals(0,c.position(boundary));
        c.blockWritten();assertEquals(128,c.position(boundary+128));
        while(c.frame<p.period){assertTrue(c.begin(false,false,g::send,g::release));c.blockWritten();}
        assertTrue(c.begin(false,false,g::send,g::release));assertTrue(g.held.isEmpty());
        c.blockWritten();
        assertTrue(c.begin(true,false,g::send,g::release));assertEquals(3,g.on);
        assertEquals(1,g.held.size());assertEquals(0,c.frame);
    }
    @Test public void rewindReleasesGatesAndMapsOnlyAfterQueue(){
        var e=List.of(new Sampler.Event(0,1,0,1,60,100,1),new Sampler.Event(384,1,0,1,60,0,1));
        TransportCycle c=new TransportCycle(e,512);Gates g=new Gates();
        c.begin(false,false,g::send,g::release);c.blockWritten();c.blockWritten();
        long epoch=c.written;c.begin(false,true,g::send,g::release);
        assertEquals(2,g.on);assertEquals(1,g.off);assertEquals(1,g.held.size());
        assertEquals(128,c.position(epoch-128));assertEquals(0,c.position(epoch));
        while(c.begin(false,false,g::send,g::release))c.blockWritten();
        assertEquals(g.on,g.off);assertTrue(g.held.isEmpty());
    }
    @Test public void oldR2AndOneDrumKit(){
        try{
            Plan p=initial();assertEquals("DRUMS",p.tracks.get(0).name);
            assertEquals(1,p.tracks.stream().filter(t->(t.id>>8)==10).count());
            Set<Integer> ids=new HashSet<>();for(Track t:p.tracks)ids.add(t.id);
            p.tracks.add(new Track("Snare separado",2560));p.tracks.get(6).notes.add(note(0,480,38));
            JSONObject old=new JSONObject(p.save());old.put("dsp",R2);old.remove("master");
            for(int i=0;i<old.getJSONArray("tracks").length();i++){
                JSONObject t=old.getJSONArray("tracks").getJSONObject(i);t.remove("volume");t.remove("pan");
            }
            Plan restored=open(old.toString(),ids);
            assertEquals(7,restored.tracks.size());assertEquals("Snare separado",restored.tracks.get(6).name);
            assertEquals(p.tracks.get(6).notes,restored.tracks.get(6).notes);
            assertEquals(100,restored.master);assertEquals(100,restored.tracks.get(6).volume);assertEquals(0,restored.tracks.get(6).pan);
            restored.master=83;restored.tracks.get(6).volume=42;restored.tracks.get(6).pan=-31;
            Plan r2=open(restored.save(),ids);
            assertEquals(83,r2.master);assertEquals(42,r2.tracks.get(6).volume);assertEquals(-31,r2.tracks.get(6).pan);
            JSONObject bad=new JSONObject(restored.save());bad.getJSONArray("tracks").getJSONObject(0).put("pan",64);
            assertThrows(IllegalArgumentException.class,()->open(bad.toString(),ids));
        }catch(Exception e){throw new AssertionError(e);}
    }
    @Test public void playbackReservesMaskedWithinBudget(){
        Plan p=initial();
        for(int i=0;i<4;i++){p.tracks.get(i).notes.add(note(0,480,60));p.tracks.get(i).mute=i!=0;}
        events(p);assertArrayEquals(new int[]{0,1,2,3},Arrays.copyOf(p.parts,4));
        p.tracks.get(4).notes.add(note(0,480,60));p.tracks.get(4).mute=true;
        events(p);assertArrayEquals(new int[]{0,-1,-1,-1,-1},Arrays.copyOf(p.parts,5));
        p.tracks.get(0).mute=true;assertThrows(IllegalArgumentException.class,p::playbackTimeline);
    }
    @Test public void mixMailboxAndNeutralBalance(){
        Plan p=initial();Output o=new Output(null,p);
        Arrays.fill(p.parts,-1);p.parts[0]=0;
        assertFalse(o.mix(0,80,0,false,false));
        o.readyForKeys=true;assertTrue(o.mixAvailable(0));assertFalse(o.mixAvailable(1));
        assertFalse(o.mix(1,80,0,false,false));
        assertFalse(o.mix(0,101,0,false,false));
        assertFalse(o.mix(0,80,64,false,false));
        assertTrue(o.mix(0,25,-40,false,true));assertTrue(o.mix(0,80,5,true,false));
        assertTrue(o.master(73));assertTrue(o.mixPending());
        assertEquals(80,o.pendingMix[0].volume());assertTrue(o.pendingMix[0].mute());assertFalse(o.pendingMix[0].solo());
        assertEquals(100,p.tracks.get(0).volume);assertEquals(100,p.master); // not applied by UI caller
        assertTrue(o.rewind());o.pause=true;assertFalse(o.rewind());assertFalse(o.master(22));
        assertEquals(1f,Sampler.leftBalance(-64),0f);assertEquals(0f,Sampler.rightBalance(-64),0f);
        assertEquals(0f,Sampler.leftBalance(63),0f);assertEquals(1f,Sampler.rightBalance(63),0f);
        assertEquals(1f,Sampler.leftBalance(0),0f);assertEquals(1f,Sampler.rightBalance(0),0f);
        assertEquals(24,Sampler.POLYPHONY); // no audio generation/render
    }
}
