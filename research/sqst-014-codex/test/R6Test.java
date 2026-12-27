package org.mwave.seqtik.soundlab;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.junit.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowStatFs;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;
import static org.mwave.seqtik.soundlab.BatchTest.*;
import static android.provider.DocumentsContract.*;

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,shadows={R4Test.Proc.class,R4Test.OS.class})
public class R6Test extends R4Test {
    @Before public void space(){
        ShadowStatFs.registerStats(Environment.getExternalStorageDirectory(),1000000,900000,900000);
    }
    static class Nested extends Provider {
        @Override public Cursor query(Uri u,String[] cols,String sel,String[] args,String order){
            MatrixCursor c=new MatrixCursor(cols);
            String parent=getDocumentId(u);
            if(u.getLastPathSegment().equals("children")){
                for(String id:files.keySet())if(id.startsWith(parent+"/")&&id.lastIndexOf('/')==parent.length())
                    c.addRow(new Object[]{id});
            }else c.addRow(new Object[]{parent,Document.MIME_TYPE_DIR,Document.FLAG_DIR_SUPPORTS_CREATE});
            return c;
        }
    }
    @Test public void nestedAndLegacy()throws Exception{
        Nested store=new Nested();
        var pi=a.getPackageManager().resolveContentProvider(SoundContract.LOCAL_AUTHORITY,0);
        store.attachInfo(a,pi);org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(SoundContract.LOCAL_AUTHORITY,store);
        a.chooseFolder(A,RW);
        Library lib=new Library(a,true,A);
        byte[] neutral="{}".getBytes();
        lib.put("qa-old.json",neutral);
        String id=UUID.randomUUID().toString();
        TreeStore tree=new TreeStore(lib);
        var target=tree.prepare(pilot,id);
        assertEquals("primary:Documents/SEQTIK PCM/Felucca 1.8.4/"+pilot.soundId()+"/_CONTROL/"+id,getDocumentId(target.control()));
        assertEquals("N060_V064_"+id+".wav",target.file());
        assertThrows(IllegalArgumentException.class,()->tree.prepare(pilot,id));
        assertThrows(IllegalArgumentException.class,()->tree.child(target.control(),"../old"));
        lib.put(target.control(),TreeStore.RECORD,"take-"+id+".json",neutral);
        for(int i=0;i<1100;i++)store.files.put(getTreeDocumentId(A)+"/qa-"+i+".json",new File("unused"));
        Library recovered=new Library(a,true,A);recovered.scan();
        assertEquals(1101,recovered.children.size());assertTrue(recovered.entries.isEmpty());
        assertArrayEquals(neutral,recovered.get("qa-old.json",2));
        String marker="ready-"+id+".commit";
        lib.put(target.control(),marker,marker,neutral);
        Library corrupt=new Library(a,true,A);corrupt.scan();
        assertEquals(1,corrupt.rejected);assertTrue(corrupt.entries.isEmpty());
        assertArrayEquals(neutral,corrupt.get("qa-old.json",2));
    }
    @Test public void selection(){
        Selection s=new Selection();
        s.add(pilot);
        var other=Policy.recipe(flash,Policy.digest("neutral B"),Policy.observedId(Policy.digest("neutral B")),60,64,1000);
        s.add(other);s.toggle(pilot.key(),true);
        assertEquals(List.of(pilot),s.jobs(Set.of()));
        s.toggle(other.key(),true);assertEquals(2,s.jobs(Set.of()).size());
        s.all(false);assertTrue(s.jobs(Set.of()).isEmpty());
        s.all(true);assertEquals(List.of(other),s.jobs(Set.of(pilot.key())));
        assertThrows(IllegalArgumentException.class,()->s.toggle("unobserved",true));
        assertEquals("Parcial · 1/2",Selection.state(1,2));
    }
    Bundle pending(){return getField(a,"pending");}
    Button start(){return getField(a,"primary");}
    void reply(Bundle b){Message m=Message.obtain(null,3);m.setData(b);a.receive(m);}
    void importOnly(boolean success){
        a.chooseFolder(A,RW);((CheckBox)getField(a,"owner")).setChecked(true);
        Bundle j=new Bundle();j.putString("action","import");j.putString("fw","content://neutral");
        a.submit(j);Bundle ok=new Bundle();ok.putBoolean("verified",success);reply(ok);
    }
    void ready(boolean existing){
        importOnly(true);assertEquals("analyze",pending().getString("action"));
        Bundle b=new Bundle();b.putString("flash",flash);b.putString("witness",witness);
        b.putByteArray("lcd",new byte[115200]);reply(b);
        assertEquals("scan",pending().getString("action"));
        Bundle scan=new Bundle();
        scan.putStringArrayList("keys",new ArrayList<>(existing?List.of(pilot.key()):List.of()));
        scan.putStringArrayList("labels",new ArrayList<>(existing?List.of("Neutral"):List.of()));
        reply(scan);assertFalse(start().isEnabled());
        ((CheckBox)getField(a,"confirm")).setChecked(true);
        assertFalse(start().isEnabled());
        ((CheckBox)((LinearLayout)getField(a,"choices")).getChildAt(0)).setChecked(true);
    }
    @Test public void rejectedFirmware(){
        importOnly(false);assertFalse(start().isEnabled());assertNull(getField(a,"verifiedUri"));
        assertThrows(IllegalArgumentException.class,()->Policy.verifyFirmware(new byte[Policy.SIZE]));
    }
    @Test public void existing(){
        ready(true);assertFalse(start().isEnabled());assertThrows(IllegalArgumentException.class,a::begin);
        assertEquals(100,((ProgressBar)getField(a,"bar")).getProgress());
    }
    @Test public void progressAndRecovery(){
        ready(false);assertTrue(start().isEnabled());a.begin();
        assertEquals("capture",pending().getString("action"));
        assertEquals("DETENER",start().getText().toString());
        assertEquals(60,pending().getInt("note"));assertEquals(64,pending().getInt("velocity"));
        ProgressBar bar=getField(a,"bar");assertEquals(0,bar.getProgress());
        for(int i=1;i<=3;i++){
            Message m=Message.obtain(null,2);m.getData().putInt("completed",i);a.receive(m);
            assertEquals(25*i,bar.getProgress());
        }
        SharedPreferences journal=getField(a,"prefs");a.cancel();
        assertTrue(journal.contains("job"));assertEquals(0,bar.getProgress());
        a.recover();assertEquals("scan",pending().getString("action"));a.cancel();
    }
    @Test @Config(qualifiers="w1280dp-h800dp-land-hdpi") public void preview()throws Exception{
        ready(false);
        ((TextView)getField(a,"firmware")).setText("Prueba de interfaz · datos neutros");
        ((ImageView)getField(a,"lcd")).setBackgroundColor(0xff303641);
        ((ImageView)getField(a,"lcd")).setImageDrawable(null);
        ScreenTest.render(a,1920,1200,"seleccion-neutra");
    }
    @Test public void manualAndCommit(){
        ready(false);a.advancedMode(true);
        assertEquals(View.VISIBLE,((View)getField(a,"advanced")).getVisibility());
        a.start("capture");assertFalse(pending().getBoolean("auto"));
        Bundle b=new Bundle();b.putBoolean("committed",true);b.putString("last",pilot.key());reply(b);
        assertEquals(100,((ProgressBar)getField(a,"bar")).getProgress());
        assertFalse(start().isEnabled());
        a.start("last");assertEquals(pilot.key(),pending().getString("key"));a.cancel();
    }
    @Test public void planBound(){
        Batch q=new Batch(p,pilot,Set.of());q.check(100000,0,Long.MAX_VALUE);
        assertThrows(IllegalArgumentException.class,()->q.check(0,1,Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,Batch::authorize);
    }
    @Test public void workerGate(){
        Worker w=Robolectric.buildService(Worker.class).create().get();
        Bundle j=new Bundle();j.putString("action","capture");j.putBoolean("auto",true);
        try{
            var perform=Worker.class.getDeclaredMethod("perform",Bundle.class);
            perform.setAccessible(true);
            var e=assertThrows(java.lang.reflect.InvocationTargetException.class,()->perform.invoke(w,j));
            assertTrue(e.getCause().getMessage().contains("SQST-015"));
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
}
