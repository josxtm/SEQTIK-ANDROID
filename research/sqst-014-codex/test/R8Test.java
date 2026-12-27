package org.mwave.seqtik.soundlab;

import android.os.Bundle;
import android.widget.*;
import android.content.SharedPreferences;
import android.app.AlertDialog;
import android.provider.DocumentsContract;
import java.nio.file.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;
import static org.mwave.seqtik.soundlab.BatchTest.*;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,shadows={R4Test.Proc.class,R4Test.OS.class})
public class R8Test {
    R6Test rig;
    static FirmwareDiscovery f;
    @BeforeClass public static void register()throws Exception{
        f=new FirmwareDiscovery(Files.readAllBytes(Path.of("out/assets/"+FirmwareDiscovery.ASSET)),FIRMWARE_SHA);
        Profiles.install(new FirmwareDiscovery(f));
    }
    @Before public void init(){
        rig=new R6Test();rig.init();rig.space();
    }
    Recipe recipe(int engine,int id){
        var p=f.rows.stream().filter(x->x.engine()==engine&&x.id()==id).findFirst().orElseThrow();
        return Policy.recipe(flash,witness,Profiles.id(f,p),engine==10?36:60,64,1000);
    }
    @Test public void studioBindings()throws Exception{
        var intent=new android.content.Intent(rig.a,Studio.class).putExtra("tree",R4Test.A.toString());
        var controller=Robolectric.buildActivity(Studio.class,intent).setup();
        var studio=controller.get();
        var score=ScoreInput.decode(Files.readAllBytes(Path.of("test/score-v2.json")));
        var a=new SoundIndex.Row(recipe(0,0),"a",true);
        var b=new SoundIndex.Row(recipe(0,1),"b",true);
        var c=new SoundIndex.Row(recipe(4,2),"c",true);
        var d=new SoundIndex.Row(pilot,"d",true);
        studio.bind(score,"fixture",Map.of(a.bank(),List.of(a),b.bank(),List.of(b),c.bank(),List.of(c),d.bank(),List.of(d)));
        List<Spinner> selectors=getField(studio,"selectors");
        List<String> ids=getField(studio,"ids");
        assertEquals(2,selectors.size());
        assertEquals(5,selectors.get(0).getCount());
        selectors.get(0).setSelection(ids.indexOf(b.bank()));
        selectors.get(1).setSelection(ids.indexOf(c.bank()));
        assertTrue(selectors.get(0).getSelectedItem().toString().contains("SOFT PAD"));
        assertTrue(selectors.get(1).getSelectedItem().toString().contains("FLUTE"));
        controller.pause().stop().destroy();
    }
    @Test public void keysAndQueue(){
        Selection s=new Selection();
        Set<String> banks=new HashSet<>();
        for(var p:f.rows){
            Recipe r=recipe(p.engine(),p.id());
            assertEquals(DiscoveryPin.LIB,r.runtimeSha());
            assertEquals(p.engine()*256+p.id(),Profiles.address(r));
            assertEquals(1,Profiles.part(r).channel());
            assertTrue(banks.add(new SoundIndex.Row(r,"test",true).bank()));
            assertTrue(r.soundId().matches("USB-[0-9]+-[A-Z0-9]+-P[0-9]+-[A-Z0-9_]+"));
            s.add(r);
        }
        s.all(true);
        assertEquals(71,s.sequence(Set.of()).size());
        var q=s.sequence(Set.of(recipe(0,0).key(),recipe(10,3).key()));
        assertEquals(69,q.size());assertEquals(recipe(0,1),q.getFirst());
        assertThrows(IllegalArgumentException.class,Batch::authorize);
        assertThrows(IllegalArgumentException.class,()->Policy.recipe(flash,witness,"USB-4-SAMPLE-P1-PIANO",60,64,1000));
        assertEquals(Pin.LIB,pilot.runtimeSha());
        assertEquals(24,Sampler.POLYPHONY);
        var drum=new SoundIndex.Row(recipe(10,2),"kit",true);
        assertThrows(IllegalArgumentException.class,()->Sampler.nearest(List.of(drum),37,64));
        assertEquals(drum,Sampler.nearest(List.of(drum),36,64));
    }
    @Test public void rejectsUnverifiedCapture()throws Exception{
        Engine e=new Engine(recipe(4,2),1,t->{});
        assertThrows(IllegalArgumentException.class,()->e.accept(2,new byte[0],new long[7]));
        assertThrows(IllegalArgumentException.class,()->e.accept(4,new byte[0],new long[]{9}));
        assertNull(e.report);assertEquals(0,e.pcm.size());
    }
    @Test public void folderAndIndex()throws Exception{
        rig.a.chooseFolder(R4Test.A,R4Test.RW);
        var provider=new R6Test.Nested();
        provider.attachInfo(rig.a,rig.a.getPackageManager().resolveContentProvider(LOCAL_AUTHORITY,0));
        ShadowContentResolver.registerProviderInternal(LOCAL_AUTHORITY,provider);
        Library lib=new Library(rig.a,true,R4Test.A);
        TreeStore store=new TreeStore(lib);
        byte[] old="{}".getBytes();lib.put("qa-old.json",old);
        var r=recipe(4,2);
        String id=UUID.randomUUID().toString();
        var target=store.prepare(r,id);
        assertEquals(store.location(r,false),target.preset());
        assertTrue(DocumentsContract.getDocumentId(target.preset()).endsWith("/Felucca 1.8.4/USB-4-SAMPLE/USB-4-SAMPLE-P2-FLUTE"));
        assertEquals("N060_V064_"+id+".wav",target.file());
        assertThrows(IllegalArgumentException.class,()->store.prepare(r,id));
        assertNotEquals(target.preset(),store.location(recipe(4,3),false));
        assertNotEquals(target.preset(),store.location(recipe(0,0),false));
        var row=new SoundIndex.Row(r,id,true);
        lib.catalog.rows.put(r.key(),row);lib.catalog.save();
        var restored=new SoundIndex(lib);restored.load();assertEquals(row,restored.rows.get(r.key()));
        lib.put(target.control(),TreeStore.RECORD,"take-"+id+".json",old);
        String marker="ready-"+id+".commit";
        lib.put(target.control(),marker,marker,old);
        Library again=new Library(rig.a,true,R4Test.A);again.scan();
        assertEquals(1,again.rejected);assertTrue(again.entries.isEmpty());
        assertArrayEquals(old,again.get("qa-old.json",2));
    }
    @Test public void selectAndCancel()throws Exception{
        rig.importOnly(true);
        Bundle b=new Bundle();b.putString("flash",flash);b.putString("witness",witness);
        b.putByteArray("lcd",new byte[115200]);rig.reply(b);
        Bundle scan=new Bundle();scan.putStringArrayList("keys",new ArrayList<>());
        scan.putStringArrayList("labels",new ArrayList<>());rig.reply(scan);
        Selection s=getField(rig.a,"selection");
        assertEquals(71,s.available.size());
        rig.a.presets();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        FirmwareDiscovery model=getField(rig.a,"catalog");
        model.toggle(model.rows.get(1),true);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals(Set.of(recipe(0,1).key()),s.chosen);
        assertFalse(rig.start().isEnabled());
        ((CheckBox)getField(rig.a,"confirm")).setChecked(true);
        assertTrue(rig.start().isEnabled());
        s.all(true);rig.a.syncHome();assertFalse(rig.start().isEnabled());
        assertThrows(IllegalArgumentException.class,rig.a::begin);
        s.all(false);s.toggle(recipe(0,1).key(),true);rig.a.syncHome();
        rig.a.begin();
        assertEquals(recipe(0,1).soundId(),rig.pending().getString("id"));
        rig.a.cancel();
        SharedPreferences prefs=getField(rig.a,"prefs");
        assertEquals(recipe(0,1).key(),prefs.getString("job",""));
        rig.a.loadChoices(false);assertEquals(Set.of(recipe(0,1).key()),s.chosen);
        rig.a.loadChoices(true);assertEquals(4,s.available.size());
    }
}
