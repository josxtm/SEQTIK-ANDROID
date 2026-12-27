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
public class R9Test {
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
    void ready(){
        rig.importOnly(true);
        Bundle b=new Bundle();b.putString("flash",flash);b.putString("witness",witness);
        b.putByteArray("lcd",new byte[115200]);rig.reply(b);
        Bundle scan=new Bundle();scan.putStringArrayList("keys",new ArrayList<>());
        scan.putStringArrayList("labels",new ArrayList<>());rig.reply(scan);
    }
    void select(int engine,int id)throws Exception{
        rig.a.presets();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        FirmwareDiscovery model=getField(rig.a,"catalog");
        if(Boolean.getBoolean("r8"))model.group(null,false);else assertEquals(0,model.count());
        for(var p:model.rows)if(p.engine()==engine&&p.id()==id)model.toggle(p,true);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        Selection s=getField(rig.a,"selection");
        assertEquals(Set.of(recipe(engine,id).key()),s.chosen);
    }
    void capture(int engine,int id,int note){
        assertTrue(rig.start().isEnabled());rig.start().performClick();
        assertEquals("capture",rig.pending().getString("action"));
        assertEquals(recipe(engine,id).soundId(),rig.pending().getString("id"));
        assertEquals(note,rig.pending().getInt("note"));
        Bundle done=new Bundle();done.putBoolean("committed",true);
        done.putString("last",recipe(engine,id).key());rig.reply(done);
        assertFalse(rig.start().isEnabled());
    }
    @Test public void transition()throws Exception{
        ready();
        CheckBox confirm=getField(rig.a,"confirm");
        boolean old=Boolean.getBoolean("r8");
        select(0,0);
        if(old)confirm.setChecked(true);
        capture(0,0,60);
        select(10,2);
        if(old){
            assertFalse(confirm.isChecked());
            assertFalse(rig.start().isEnabled());
            assertEquals("Confirma ROUT CH1-4 y pulsa EMPEZAR",((TextView)getField(rig.a,"status")).getText().toString());
            confirm.setChecked(true);
            System.out.println("R8 reproduced: TIGHT KIT selected, checkbox reset, start disabled. Checking ROUT alone enables start.");
        }else assertFalse(confirm.isShown());
        capture(10,2,36);
        select(0,1);
        if(old)confirm.setChecked(true);
        capture(0,1,60);
        System.out.println("PASS neutral service requests SAW LEAD N60 -> TIGHT KIT N36 -> SOFT PAD N60");
    }
    @Test public void visibleAndBlocked()throws Exception{
        Assume.assumeFalse(Boolean.getBoolean("r8"));
        int secure=android.view.WindowManager.LayoutParams.FLAG_SECURE;
        assertEquals(0,rig.a.getWindow().getAttributes().flags&secure);
        var intent=new android.content.Intent(rig.a,Studio.class).putExtra("tree",R4Test.A.toString());
        var studio=Robolectric.buildActivity(Studio.class,intent).setup();
        assertEquals(0,studio.get().getWindow().getAttributes().flags&secure);
        studio.pause().stop().destroy();
        ready();
        Selection s=getField(rig.a,"selection");
        s.toggle(recipe(10,2).key(),true);
        assertEquals("",rig.a.startBlock());
        setField(rig.a,"conflict",true);assertTrue(rig.a.startBlock().contains("integridad"));
        setField(rig.a,"conflict",false);setField(rig.a,"accessible",false);
        assertTrue(rig.a.startBlock().contains("acceso"));
        setField(rig.a,"accessible",true);
        s.toggle(recipe(0,0).key(),true);rig.a.syncHome();
        assertTrue(rig.a.startBlock().contains("SQST-015"));assertFalse(rig.start().isEnabled());
        assertThrows(IllegalArgumentException.class,rig.a::begin);
        assertThrows(IllegalArgumentException.class,Batch::authorize);
        rig.a.loadChoices(true);s.toggle(pilot.key(),true);
        assertTrue(rig.a.startBlock().contains("ROUT"));
        ((CheckBox)getField(rig.a,"confirm")).setChecked(true);
        assertEquals("",rig.a.startBlock());
        System.out.println("PASS visible Lab and Studio, SAF, conflict, mass lock, legacy confirmation");
    }
    @Test public void history()throws Exception{
        Assume.assumeFalse(Boolean.getBoolean("r8"));
        Recipe current=recipe(0,0);
        Recipe old=Policy.stored(current,Policy.USB8);
        assertNotEquals(current.key(),old.key());
        var obj=Proof.obj("runtimeSha",Policy.USB8,"flashSha",flash,"presetWitnessSha",witness,
            "soundId",old.soundId(),"note",60,"velocity",64,"gateMs",1000,"leadMs",200,"tailMs",800);
        assertEquals(old,Proof.decode(obj.toString().getBytes()));
        assertThrows(IllegalArgumentException.class,()->Policy.stored(current,flash));
        rig.a.chooseFolder(R4Test.A,R4Test.RW);
        var lib=new Library(rig.a,true,R4Test.A);
        var item=new SoundIndex.Row(old,UUID.randomUUID().toString(),true);
        lib.catalog.rows.put(old.key(),item);lib.catalog.save();
        var index=new SoundIndex(lib);index.load();
        assertEquals(item,index.rows.get(old.key()));
        assertTrue(Policy.exists(current,index.rows.keySet()));
        assertFalse(Policy.exists(recipe(10,2),index.rows.keySet()));
        System.out.println("PASS R8 metadata and indexed key preserved, duplicate suppressed");
    }
    @Test public void route()throws Exception{
        Assume.assumeFalse(Boolean.getBoolean("r8"));
        Recipe r=recipe(10,2);
        var p=f.rows.stream().filter(x->x.engine()==10&&x.id()==2).findFirst().orElseThrow();
        org.json.JSONArray all=new org.json.JSONObject(Files.readString(Path.of("out/assets/"+FirmwareDiscovery.ASSET))).getJSONArray("engines");
        DiscoveryTest.Trace t=new DiscoveryTest.Trace();
        t.start(1);t.name("FELUCCA v1.8.4",24);
        for(int v:new int[]{14,114,27,64,106})t.write(v);
        for(int e=0;e<14;e++)t.name(f.engines.getOrDefault(e,"-"),8);
        t.write(4);t.write(85);t.write(1);t.write(3);t.end();
        for(int e=0;e<14;e++)for(int j=0;j<all.length();j++){
            org.json.JSONObject o=all.getJSONObject(j);
            if(o.getInt("engineId")!=e)continue;
            org.json.JSONArray ps=o.getJSONArray("presets");
            t.start(10,e,ps.length());
            for(int k=0;k<ps.length();k++){
                org.json.JSONObject row=ps.getJSONObject(k);
                t.name(row.getString("name"),12);
            }
            for(int k=0;k<2;k++)t.name(o.getJSONArray("pages").getString(k),8);
            t.end();
        }
        t.start(27,0,4);for(int k=0;k<24;k++)t.write(0);t.end();
        t.start(8,10,2);t.end();t.start(29,0,10,2);
        for(int i=0;i<114;i++){
            int v=8192+(i<106?0:p.values().getInt(i-106));
            t.write(v&127);t.write(v>>7);
        }
        t.end();
        byte[] before=t.toByteArray();
        Profiles.verify(Policy.stored(r,Policy.USB8),before);
        assertThrows(IllegalArgumentException.class,()->Profiles.verify(r,before));
        t.start(2,1,14,0,64);t.end();
        for(int route=1;route<=5;route++){
            byte[] wrong=t.toByteArray();wrong[wrong.length-3]=(byte)route;
            assertTrue(assertThrows(IllegalArgumentException.class,()->Profiles.verify(r,wrong)).getMessage().contains("ROUT"));
        }
        byte[] wrongId=t.toByteArray();wrongId[wrongId.length-4]=12;
        assertThrows(IllegalArgumentException.class,()->Profiles.verify(r,wrongId));
        for(int take=1;take<=2;take++){
            Engine e=new Engine(r,take,line->{});
            assertThrows(IllegalArgumentException.class,()->e.accept(4,before,new long[]{100}));
            assertTrue(e.accept(4,t.toByteArray(),new long[]{100}));
            assertEquals(0,e.pcm.size());
        }
        System.out.println("PASS TIGHT KIT two independent control callbacks, GET 1/14, missing/wrong ID and ROUT 1..5 rejected, R8 read only");
    }
}
