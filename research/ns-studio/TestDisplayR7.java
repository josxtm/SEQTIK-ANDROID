package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.JSONObject;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;
import static org.mwave.seqtik.soundlab.InstrumentIcon.Role.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestDisplayR7 {
    static void tap(TestMenusR6.Fixture f,float x,float y){
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            MotionEvent e=MotionEvent.obtain(100,120,action,x*1.5f,y*1200/720,0);
            f.d.onTouchEvent(e);e.recycle();
        }
        f.draw();
    }
    static void hold(TestMenusR6.Fixture f,float x,float y){
        MotionEvent down=MotionEvent.obtain(100,100,MotionEvent.ACTION_DOWN,x*1.5f,y*1200/720,0);
        f.d.onTouchEvent(down);down.recycle();
        MotionEvent up=MotionEvent.obtain(100,700,MotionEvent.ACTION_UP,x*1.5f,y*1200/720,0);
        f.d.onTouchEvent(up);up.recycle();f.draw();
    }
    static SeqDialog dialog(){return TestMenusR6.dialog();}
    static void click(String starts){
        SeqDialog d=dialog();View hit=d.choices.stream().filter(x->x.getContentDescription()!=null&&x.getContentDescription().toString().startsWith(starts)).findFirst().orElseThrow();
        assertTrue(hit.performClick());
    }
    static void acceptName(String value){
        SeqDialog d=dialog();EditText input=TestMenusR6.field(d.body,EditText.class);assertNotNull(input);input.setText(value);assertTrue(d.accept.performClick());
    }
    static void shot(TestMenusR6.Fixture f,String name,boolean dialog)throws Exception{
        f.draw();
        if(dialog){
            SeqDialog box=dialog();View decor=box.getWindow().getDecorView();int w=box.windowWidth();
            decor.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1120,View.MeasureSpec.AT_MOST));
            int h=decor.getMeasuredHeight();assertTrue(h>100&&h<=1120);decor.layout(0,0,w,h);
            Canvas c=new Canvas(f.image);c.drawColor(Color.argb(Math.round(box.getWindow().getAttributes().dimAmount*255),0,0,0));
            c.save();c.translate((1920-w)/2f,(1200-h)/2f);decor.draw(c);c.restore();
        }
        File output=new File("evidence/gui-r7/"+name+".png");output.getParentFile().mkdirs();
        try(var os=new FileOutputStream(output)){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,os));}
    }
    @Test public void actualAssignmentAndNameNeverOverrideIcon()throws Exception{
        try(var f=new TestMenusR6.Fixture()){
            Studio a=f.a;assertEquals("DRUMS",a.track().name);assertEquals(DRUMS,InstrumentIcon.kind(a.track()));
            // Actual contextual instrument menu -> TRIO -> ARP LEAD, no physical preview.
            tap(f,100,167);click("TRIO");click("ARP LEAD");
            assertEquals(6*256+1,a.track().id);assertEquals("DRUMS",a.track().name);assertEquals(KEYS,InstrumentIcon.kind(a.track()));
            assertNull(a.audition);
            a.track().name="Bajo";assertEquals(KEYS,InstrumentIcon.kind(a.track()));
            a.track().name="Vox";assertEquals(KEYS,InstrumentIcon.kind(a.track()));
            a.track().name="DRUMS";assertEquals(KEYS,InstrumentIcon.kind(a.track()));
            // PCM wins over obsolete native engine ID.
            Track pcm=new Track("Kick",2560);pcm.file="a".repeat(64);assertEquals(NOTE,InstrumentIcon.kind(pcm));
            Track kit=new Track("Lead",2560);assertEquals(DRUMS,InstrumentIcon.kind(kit));
            assertEquals(BASS,InstrumentIcon.kind(new Track("Lead",2)));
            assertEquals(WAVE,InstrumentIcon.kind(new Track("Bass",1)));
            assertEquals(MIC,InstrumentIcon.kind(new Track("Pad",1280)));
            assertEquals(KEYS,InstrumentIcon.kind(new Track("Extra",1537)));
            f.d.roll.open(Roll.ARRANGE);
            for(boolean light:new boolean[]{false,true}){
                String t=light?"light":"dark";a.light=light;f.d.roll.open(Roll.ARRANGE);shot(f,"assigned-pistas-"+t,false);
                f.d.roll.open(Roll.MIXER);shot(f,"assigned-mixer-"+t,false);
                a.pickTrack(f.d.roll::lane);SeqDialog d=dialog();
                SeqDialog.Icon icon=(SeqDialog.Icon)((LinearLayout)d.choices.get(0)).getChildAt(0);
                assertSame(a.track(),icon.data.track());assertEquals(KEYS,InstrumentIcon.kind(icon.data.track()));
                shot(f,"assigned-selector-"+t,true);d.dismiss();
            }
        }
    }
    @Test public void renameContextRealWidgetSaveReopenUndoOnlyName()throws Exception{
        try(var f=new TestMenusR6.Fixture()){
            Studio a=f.a;Track t=a.track();t.id=1537;t.params[2]=31;t.volume=73;t.pan=-22;t.mute=true;t.solo=true;
            t.notes.add(new Note(120,480,88,List.of(60,64,67)));t.notes.add(new Note(960,120,50,List.of(64)));
            String before=a.project.save();int edits=a.undo.size();
            f.draw();hold(f,100,168);
            assertEquals(before,a.project.save());assertEquals(edits,a.undo.size());
            // Cancel via X preserves the complete project and never opens presets.
            assertTrue(dialog().heading.getText().toString().startsWith("Renombrar pista"));
            dialog().close.performClick();assertEquals(before,a.project.save());
            hold(f,100,168);
            assertEquals("DRUMS",TestMenusR6.field(dialog().body,EditText.class).getText().toString());
            shot(f,"rename-context-dark",true);acceptName("Arp de prueba");
            JSONObject expected=new JSONObject(before);expected.getJSONArray("tracks").getJSONObject(0).put("name","Arp de prueba");
            assertEquals(expected.toString(),a.project.save());assertEquals(edits+1,a.undo.size());
            String renamed=a.project.save();a.history(true);assertEquals(before,a.project.save());a.history(false);assertEquals(renamed,a.project.save());
            // Second direct contextual route via main menu Pistas.
            tap(f,35,24);click("Pistas");click("Renombrar pista activa");
            assertEquals("Arp de prueba",TestMenusR6.field(dialog().body,EditText.class).getText().toString());
            a.light=true;shot(f,"rename-context-light",true);dialog().close.performClick();assertEquals(renamed,a.project.save());
            // No-op and invalid names create no transaction.
            int history=a.undo.size();tap(f,100,168);click("Renombrar pista");acceptName("Arp de prueba");assertEquals(history,a.undo.size());
            a.renameTrack(0);acceptName("   ");assertEquals(history,a.undo.size());assertEquals(renamed,a.project.save());
            // Real save and reopen actions via the existing Android dialogs.
            tap(f,498,24);acceptName("R7 Nombre QA");
            assertTrue(new File(a.getFilesDir(),"R7 Nombre QA.seq").isFile());
            assertEquals(renamed,new String(new android.util.AtomicFile(new File(a.getFilesDir(),"R7 Nombre QA.seq")).readFully(),"UTF-8"));
            a.track().name="Alterado";tap(f,444,24);click("R7 Nombre QA.seq");
            assertEquals(renamed,a.project.save());assertEquals(KEYS,InstrumentIcon.kind(a.track()));
        }
    }
    @Test public void separatorsGroupsMaintainAllTouchAreas()throws Exception{
        try(var f=new TestMenusR6.Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.d.roll.open(Roll.ARRANGE);f.draw();
                List<Desk.Zone> z=f.d.zones.stream().filter(v->v.r().top>=53&&v.r().bottom<=93&&v.r().centerX()>=856).toList();
                assertEquals(10,z.size());
                for(int i=0;i<10;i++){
                    assertEquals(Desk.editX(i),z.get(i).r().centerX(),.01f);assertEquals(40f,z.get(i).r().width(),.01f);
                    assertEquals(40f,z.get(i).r().height(),.01f);assertNotNull(z.get(i).help());assertEquals(i<4,f.d.editEnabled(i));
                }
                // Lines outside the enclosures survive scaling and contrast in both palettes.
                int y=Math.round(50*1200f/720),base=f.image.getPixel(Math.round((Desk.editX(0)+21)*1.5f),y);
                for(int boundary:new int[]{3,7}){
                    int x=(int)((Desk.editX(boundary)+21)*1.5f);
                    assertTrue(f.image.getPixel(x,y)!=base||f.image.getPixel(x+1,y)!=base);
                    assertFalse(z.stream().anyMatch(v->v.r().contains(Desk.editX(boundary)+21,73)));
                }
                // Restore original entry point semantics, including actual enabled tool tap.
                tap(f,Desk.editX(0),73);assertTrue(f.d.editActive(0));
                shot(f,"toolbar-groups-"+(light?"light":"dark"),false);
            }
        }
    }
}
