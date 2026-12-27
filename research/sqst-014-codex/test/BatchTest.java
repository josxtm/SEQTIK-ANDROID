package org.mwave.seqtik.soundlab;
import java.util.*;
import org.junit.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

public class BatchTest {
    static final String flash=Policy.digest("test"), witness=Policy.digest("test-state");
    static final Recipe pilot=Policy.recipe(flash,witness,Policy.observedId(witness),60,64,1000);
    static final Batch.Plan p=Batch.Plan.decode("48/72/12/100,64,64/200/1000/800");
    @Test public void manualIdentity(){
        assertEquals(Pin.LIB,pilot.runtimeSha());
        assertNotEquals(TimedPin.LIB,pilot.runtimeSha());
        Policy.pilot(pilot,false);
        Batch q=new Batch(p,pilot,Set.of(pilot.key()));
        assertEquals(5,q.todo.size());assertEquals(6,p.count());
        assertEquals(48,q.next().note());assertEquals(64,q.next().velocity());
        assertEquals(72,q.todo.getLast().note());assertEquals(100,q.todo.getLast().velocity());
    }
    @Test public void boundaries(){
        for(String invalid:List.of("128/128/1/1","-1/0/1/1","60/59/1/1","0/127/0/1","1/1/1/128","1/1/1/0","1/1/1/"))
            assertThrows(IllegalArgumentException.class,()->Batch.Plan.decode(invalid+"/200/1000/800"));
        for(String invalid:List.of("199/100/800","200/4001/800","200/100/199","1001/100/200","200/99/800","200/100/8001"))
            assertThrows(IllegalArgumentException.class,()->Batch.Plan.decode("0/127/1/127/"+invalid));
        assertEquals(128,Batch.Plan.decode("0/127/1/127/1000/4000/8000").count());
    }
    @Test public void customTiming(){
        Batch.Plan custom=Batch.Plan.decode("60/60/1/64/300/1000/900");
        Recipe r=new Batch(custom,pilot,Set.of(pilot.key())).next();
        assertEquals(300,r.leadMs());assertEquals(900,r.tailMs());
        assertEquals(TimedPin.LIB,r.runtimeSha());
        assertThrows(IllegalArgumentException.class,()->Policy.pilot(r,false));
        assertTrue(custom.reserve(1)>p.reserve(1));
    }
    @Test public void interruptResume(){
        Set<String> markers=new HashSet<>();
        Batch q=new Batch(p,pilot,markers);
        assertThrows(IllegalArgumentException.class,()->q.committed("stale"));
        String first=q.next().key();
        q.pause();markers.add(first);q.committed(first);assertNull(q.next());
        Batch resumed=new Batch(Batch.Plan.decode(p.encode()),pilot,markers);
        markers.add(resumed.next().key()); // interruption after marker, before UI response
        Batch recovered=new Batch(p,pilot,markers);
        while(recovered.next()!=null){
            String key=recovered.next().key();assertTrue(markers.add(key));recovered.committed(key);
        }
        assertEquals(p.count(),markers.size());
        assertNull(new Batch(p,pilot,markers).next());
    }
    @Test public void capacity(){
        Batch q=new Batch(p,pilot,Set.of());
        q.check(988,0,Long.MAX_VALUE);
        q.check(100000,0,Long.MAX_VALUE);
        Batch large=new Batch(Batch.Plan.decode("0/127/1/1,2,3/200/1000/800"),pilot,Set.of());
        assertThrows(IllegalArgumentException.class,()->large.check(0,0,Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,()->q.check(0,1,Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,()->q.check(0,0,p.reserve(6)));
        assertTrue(p.estimate(5).contains("10 tomas"));
        assertTrue(p.estimate(0).contains("0 MiB"));
    }
    @Test public void physicalGate(){
        assertFalse(Batch.released());
        assertThrows(IllegalArgumentException.class,Batch::authorize);
    }
}
