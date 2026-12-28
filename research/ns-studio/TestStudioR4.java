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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestStudioR4 {
    static Plan legacyInitial(){
        Plan p=new Plan();
        String[] names={"Kick","Snare","Bass","Lead","Pad","Vox"};
        int[] ids={2560,2560,2,0,1,1280};
        for(int i=0;i<6;i++)p.tracks.add(new Track(names[i],ids[i]));
        return p;
    }
    Note note(int at,Integer... keys){return new Note(at,960,93,Arrays.asList(keys));}
    @Test public void clock(){
        Plan p=legacyInitial();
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
        Plan p=legacyInitial();p.tracks.get(0).notes.add(note(0,36));p.tracks.get(0).notes.add(note(960,36));
        var e=p.timeline();int i=e.size()-3;assertEquals(0,e.get(i).getVelocity());assertEquals(93,e.get(i+1).getVelocity());
        assertNotEquals(e.get(i).getOwner(),e.get(i+1).getOwner());
        p.tracks.get(0).notes.clear();p.tracks.get(0).notes.add(new Note(0,1,93,List.of(50)));
        assertThrows(IllegalArgumentException.class,p::timeline);
    }
    @Test public void limits(){
        Plan p=legacyInitial();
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
        Plan p=legacyInitial();Track t=p.tracks.get(2);t.params[1]=31;t.notes.add(note(240,60,67));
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
        c.setup();a.project=legacyInitial();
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
    static class Fixture implements AutoCloseable{
        final org.robolectric.android.controller.ActivityController<Studio> c;
        final Studio a;
        final Desk d;final Roll r;
        final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(Studio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            c.setup();a.project=legacyInitial();d=a.screen;r=d.roll;d.layout(0,0,1920,1200);draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void shot(String name)throws Exception{
            draw();
            try(var out=new java.io.FileOutputStream("evidence/gui-r4/"+name+".png")){
                assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,out));
            }
        }
        void event(int action,float x,float y){
            var ev=android.view.MotionEvent.obtain(0,10,action,x*1.5f,y*1200/720,0);
            d.onTouchEvent(ev);ev.recycle();
        }
        void tap(float x,float y){event(0,x,y);event(1,x,y);draw();}
        void drag(float x,float y,float nx,float ny){event(0,x,y);event(2,nx,ny);event(1,nx,ny);draw();}
        public void close(){c.pause().stop().destroy();image.recycle();}
    }
    @Test public void captures()throws Exception{
        try(Fixture f=new Fixture()){
            for(int i=0;i<6;i++)for(int j=0;j<8;j++){
                f.a.project.tracks.get(i).notes.add(note(j*3840+i*240,i==0?36:i==1?38:60+i));
            }
            f.a.lane=3;f.shot("studio-dark");
            f.a.light=true;f.shot("studio-light");
            f.tap(163,116);f.shot("studio-folded-light");f.a.light=false;f.shot("studio-folded-dark");
            f.tap(163,116);f.tap(231,683);assertEquals(1,f.r.mode);
            f.shot("piano-dark");f.a.light=true;f.shot("piano-light");
            f.r.lane(0);f.r.open(2);f.a.light=false;f.shot("drum-dark");
            f.a.light=true;f.shot("drum-light");
            f.tap(533,683);f.a.light=false;f.shot("keys-dark");f.a.light=true;f.shot("keys-light");
        }
    }
    @Test public void piano()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.tap(231,683);assertEquals(1,f.r.mode);
            f.tap(190,551);
            var t=f.a.track();
            assertEquals(note(0,60).pitches(),t.notes.get(0).pitches());
            f.drag(260,551,545,487);
            assertEquals(new Note(960,960,96,List.of(62)),t.notes.get(0));
            f.drag(693,487,972,487);assertEquals(1920,t.notes.get(0).length());
            f.drag(424,487,706,487);
            assertEquals(new Note(1920,960,96,List.of(62)),t.notes.get(0));
            f.tap(496,73);assertFalse(f.a.snap);
            f.drag(802,487,830,487);int at=t.notes.get(0).start();assertNotEquals(1920,at);
            f.tap(496,73);f.drag(830,487,830,455);
            assertEquals(new Note(at,960,96,List.of(63)),t.notes.get(0));
            String before=f.a.project.save();f.event(0,830,455);f.event(2,535,423);f.event(3,535,423);
            assertEquals(before,f.a.project.save());
            f.tap(1250,605);assertEquals(80,t.notes.get(0).velocity());
            f.tap(191,521);f.tap(675,121);f.tap(830,455);
            assertEquals(2,f.r.e.selected.size());
            f.drag(830,455,830,422);assertEquals(List.of(64),t.notes.get(0).pitches());
            assertEquals(List.of(62),t.notes.get(1).pitches());
            f.tap(1093,73);f.tap(336,24);f.tap(177,122);f.tap(179,415);assertEquals(4,t.notes.size());
            f.tap(1141,73);assertEquals(2,t.notes.size());
            f.tap(1189,73);assertEquals(4,f.a.track().notes.size());
            f.tap(1237,73);assertEquals(2,f.a.track().notes.size());
            f.tap(41,122);f.tap(335,73);f.tap(1045,73);f.tap(275,488);
            assertEquals(3,f.a.track().notes.size());
            f.tap(997,73);f.tap(200,488);assertEquals(2,f.a.track().notes.size());
            f.tap(570,73);assertEquals(2,f.r.bars);f.tap(830,73);assertEquals(1,f.r.bars);
            f.tap(464,122);assertEquals(16,f.r.rows);f.tap(550,122);assertEquals(12,f.r.rows);
            f.tap(362,122);assertEquals(72,f.r.low);f.tap(265,122);assertEquals(60,f.r.low);
            assertEquals(4,f.a.project.timeline().stream().filter(e->e.getOwner()>0).count());
        }
    }
    @Test public void drums()throws Exception{
        try(Fixture f=new Fixture()){
            f.tap(382,683);assertEquals(2,f.r.mode);
            for(int i=0;i<8;i++)f.tap(155+71*i,202+49*i);
            List<Note> ns=f.a.track().notes;
            for(int i=0;i<8;i++){assertEquals(List.of(Edit.DRUM[i]),ns.get(i).pitches());assertEquals(240*i,ns.get(i).start());}
            f.drag(155,202,155,234);assertEquals(64,f.a.track().notes.get(0).velocity());
            f.tap(155,202);assertEquals(7,f.a.track().notes.size());
            f.tap(360,122);f.tap(187,202);assertEquals(120,f.a.track().notes.get(7).start());
            assertEquals(16,f.a.project.timeline().stream().filter(e->e.getOwner()>0).count());
            f.tap(260,122);assertEquals(16,f.r.steps);
            f.a.track().id=2563;assertEquals("Conga",Edit.drumName(f.a.track(),5));assertEquals("Clave",Edit.drumName(f.a.track(),6));
            f.a.track().id=2561;assertEquals("Cym",Edit.drumName(f.a.track(),7));
        }
    }
    @Test public void keyboard()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.tap(533,683);assertEquals(3,f.r.mode);
            f.tap(360,122);assertEquals(60,f.r.base);f.tap(265,122);
            f.tap(520,122);f.tap(206,184);f.tap(55,580);
            assertEquals(List.of(48,52,55),f.a.track().notes.get(0).pitches());
            f.tap(331,184);f.tap(100,300);assertEquals(List.of(49,52,56),f.a.track().notes.get(1).pitches());
            for(int k=0;k<10;k++){
                f.tap(75+125*k,185);assertEquals(k,f.r.shape);
                assertEquals(Edit.SHAPES[k].length,Edit.chord(60,k).size());
            }
            f.tap(75,185);f.tap(520,122);f.tap(789,25);assertTrue(f.a.record);
            f.r.touchKey(1,60);f.r.touchKey(3,64);assertEquals(2,f.r.held.size());
            f.event(3,60,510);assertTrue(f.r.held.isEmpty());
            assertEquals(1920,f.a.track().notes.get(2).start());assertEquals(1920,f.a.track().notes.get(3).start());
            assertEquals(16,f.a.project.timeline().stream().filter(e->e.getOwner()>0).count());
            f.tap(684,25);assertFalse(f.a.record);
        }
    }
    @Test public void liveOwnership(){
        Live l=new Live();List<Sampler.Event> sent=new ArrayList<>();
        int first=l.press(1,List.of(60,64,67),100,5200);
        int second=l.press(1,List.of(60),110,5200);
        l.up(first);assertTrue(l.pump(sent::add));assertEquals(3,sent.size());
        for(int i=0;i<36;i++)l.pump(sent::add);
        assertEquals(5,sent.size());l.up(second);l.pump(sent::add);
        assertEquals(6,sent.size());assertEquals(0,sent.get(5).velocity());
        assertEquals(sent.get(0).owner(),sent.get(5).owner());
        assertNotEquals(sent.get(0).owner(),sent.get(1).owner()); // per-pitch physical ownership
        l.press(2,List.of(42),75,2);l.pump(sent::add);l.pump(sent::add);assertFalse(l.pump(sent::add));
        l.press(0,List.of(50,53),110,5200);l.pump(sent::add);l.flush(sent::add);
        assertEquals(0,l.routes());assertEquals(0,l.logicalOwners());
        assertEquals(12,sent.size());
    }
    @Test public void legacy()throws Exception{
        Plan p=legacyInitial();p.tracks.get(0).params[1]=7;
        var old=new org.json.JSONObject(p.save()).put("dsp",Plan.NS006);
        for(int t=0;t<6;t++){
            var x=old.getJSONArray("tracks").getJSONObject(t);
            x.put("E",new org.json.JSONArray(Arrays.copyOf(p.tracks.get(t).params,8)));
        }
        var migrated=open(old.toString(),Set.of(0,1,2,1280,2560));
        assertEquals(p.save(),migrated.save());
        for(int i=8;i<16;i++)migrated.tracks.get(2).params[i]=20+i;
        String next=migrated.save();assertEquals(next,open(next,Set.of(0,1,2,1280,2560)).save());
    }
    static android.app.AlertDialog dialog(){
        var v=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(v);assertTrue(v.isShowing());return v;
    }
    static void chooseItem(int i){
        var box=dialog();var l=box.getListView();assertNotNull(l);
        l.performItemClick(null,i,l.getAdapter().getItemId(i));
        box.dismiss();
    }
    static android.view.View field(android.view.View view,Class<?> type){
        if(type.isInstance(view))return view;
        if(view instanceof android.view.ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            var hit=field(g.getChildAt(i),type);if(hit!=null)return hit;
        }
        return null;
    }
    static void apply(){
        var box=dialog();box.getButton(-1).performClick();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    }
    static void value(int v){
        var box=dialog();var seek=(android.widget.SeekBar)field(box.getWindow().getDecorView(),android.widget.SeekBar.class);
        assertNotNull(seek);seek.setProgress(v);apply();
    }
    @Test public void canonicalTransportGridAndSurface()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;assertEquals(8,a.zoom);
            float open=f.d.laneBottom();
            f.tap(163,116);assertFalse(a.panelExpanded);assertTrue(f.d.laneBottom()>open);
            f.tap(163,116);assertTrue(a.panelExpanded);assertEquals(open,f.d.laneBottom(),0);
            a.output=new Output(a,a.project);a.output.pause=true;
            f.tap(738,25);assertFalse(a.output.pause);f.tap(738,25);assertTrue(a.output.pause);
            f.tap(837,24);assertTrue(a.loop&&a.output.loop);
            f.tap(684,25);assertTrue(a.output.stop);a.output=null;
            f.tap(788,24);assertTrue(a.record);f.tap(788,24);assertFalse(a.record);
            f.tap(123,73);assertFalse(a.grid);
            for(int j=0;j<6;j++){f.tap(193+47*j,73);assertEquals(3840>>j,a.step);}
            f.tap(495,73);assertFalse(a.snap);
            f.tap(570,73);assertEquals(16,a.zoom);
            f.tap(793,73);assertEquals(100f,f.r.percent(),.01f);
            f.tap(52,116);assertEquals(32,a.zoom);assertEquals(0,a.bar);
            f.tap(604,24);value(77);assertEquals(107,a.project.bpm);
            f.tap(1244,24);chooseItem(0);assertFalse(f.r.listen);
            assertNotEquals(f.d.trackColor(0),f.d.trackColor(1));
            assertTrue(f.d.laneTop()>=137);
        }
    }
    @Test public void canonicalTracksAndEdit()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;
            for(int j=0;j<6;j++){
                f.tap(875,683);chooseItem(j);assertEquals(j,a.lane);
                f.tap(j<2?382:231,683);assertEquals(j<2?2:1,f.r.mode);
                f.tap(80,683);assertEquals(0,f.r.mode);
            }
            float y=f.d.laneTop()+(5.5f)*f.d.laneHeight();
            f.tap(181,y);assertTrue(a.track().mute);f.tap(181,y);
            f.tap(217,y);assertTrue(a.track().solo);f.tap(217,y);
            f.tap(36,74);assertEquals(7,a.project.tracks.size());
            chooseItem(0);chooseItem(3);assertEquals(3,a.track().id);
            f.draw();f.tap(80,683);
            for(int j=0;j<4;j++){
                f.tap(900+48*j,73);assertEquals(j,a.tool);assertEquals(1,f.r.mode);
                if(j==1)f.tap(195,551);
                f.tap(80,683);
            }
            f.tap(1092,73);assertEquals(1,f.r.e.clip.size());f.tap(336,24);f.tap(482,551);assertEquals(2,a.track().notes.size());
            f.tap(80,683);f.tap(1140,73);assertEquals(1,a.track().notes.size());
        }
    }
    @Test public void systemPersistenceAndTheme()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;
            f.tap(35,24);chooseItem(3);assertTrue(a.light);
            f.tap(1245,24);chooseItem(0);assertFalse(f.r.listen);
            f.tap(1098,24);assertTrue(ResourcePanel.describe(f.a).contains("N/D"));dialog().dismiss();
            a.track().notes.add(note(960,36));String expected=a.project.save();
            f.tap(498,24);apply();assertTrue(new java.io.File(a.getFilesDir(),"Proyecto.seq").isFile());
            f.tap(390,24);chooseItem(0);assertTrue(a.track().notes.isEmpty());
            f.tap(444,24);chooseItem(0);assertEquals(expected,a.project.save());
            f.tap(110,f.d.laneTop()+f.d.laneHeight()/2);chooseItem(0);chooseItem(1);assertEquals(1,a.track().id);
            assertNotNull(a.dialogContext().getTheme());
            var lightText=new android.util.TypedValue();var darkText=new android.util.TypedValue();
            assertTrue(a.dialogContext().getTheme().resolveAttribute(android.R.attr.colorBackground,lightText,true));
            a.light=false;
            assertTrue(a.dialogContext().getTheme().resolveAttribute(android.R.attr.colorBackground,darkText,true));
            assertTrue(lightText.data!=darkText.data||lightText.resourceId!=darkText.resourceId);
        }
    }
    @Test public void directGestureAndSafeLiveReceipt()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;f.r.lane(3);f.draw();
            int base=f.d.value(4);
            f.drag(62,570,62,630);assertTrue(f.d.value(4)<base);assertEquals(f.d.value(4),a.track().params[4]);
            for(int i=1;i<4;i++){
                int param=f.d.fx(i),before=f.d.value(param);float x=62+85*i;
                f.drag(x,600,x,540);assertTrue(f.d.value(param)>before);
            }
            int cancelValue=f.d.value(4);f.event(0,62,570);f.event(3,62,560);f.event(1,62,530);assertEquals(cancelValue,f.d.value(4));
            for(int i=0;i<3;i++){f.drag(966,544+i*44,1046,544+i*44);assertEquals(64,a.track().params[new int[]{14,15,13}[i]]);}
            String saved=a.project.save();assertEquals(saved,open(saved,a.sounds.keySet()).save());
            var historical=new org.json.JSONObject(saved).put("dsp",Pin.R1);
            assertEquals(saved,open(historical.toString(),a.sounds.keySet()).save());
            Output o=new Output(a,open(saved,a.sounds.keySet()));
            Arrays.fill(o.plan.parts,-1);o.plan.parts[3]=0;o.nativeOn=true;o.readyForKeys=true;o.head=24000;
            a.output=o;
            int old=a.track().params[14];
            f.drag(966,544,1126,544);assertEquals(127,a.directValue(3,14));assertEquals(old,a.track().params[14]);
            List<Integer> consumed=new ArrayList<>();
            o.applyChanges((part,param,v)->{assertEquals(0,part);assertEquals(14,param);consumed.add(v);return v;});
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(1,consumed.size());assertEquals(127,a.track().params[14]);assertEquals(24000,o.head);
            assertSame(o,a.output);assertFalse(o.stop);assertFalse(o.pause);
            f.drag(966,544,1006,544);
            o.applyChanges((part,param,v)->-1);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(127,a.track().params[14]);assertTrue(a.pendingParams.isEmpty());
            f.r.lane(0);f.draw();assertEquals(-1,f.d.fx(0));assertEquals(3,f.d.fx(3));
            assertThrows(IllegalArgumentException.class,()->a.direct(0,3,44,false));
            a.output=null;o.changes.close();assertNull(o.changes.offer(3,14,88));
            assertEquals(62,Arrays.stream(Factory.values).filter(Objects::nonNull).count());
            for(int id:a.sounds.keySet())assertEquals(16,Factory.values[id].length);
        }
    }
    @Test public void quantizeAndUndo()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.r.open(1);f.a.step=240;f.r.e.add(new Note(273,557,83,List.of(62)));f.draw();
            f.tap(716,121);assertEquals(new Note(240,557,83,List.of(62)),f.a.track().notes.get(0));
            f.tap(1191,73);assertEquals(273,f.a.track().notes.get(0).start());
            f.tap(364,122);assertEquals(72,f.r.low);
            f.tap(993,122);assertFalse(f.r.listen);
            f.tap(1165,122);value(77);assertEquals(78,f.r.vel);
            f.tap(870,683);chooseItem(4);assertEquals(4,f.a.lane);
        }
    }
    @Test public void multiPointer()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.r.open(3);f.draw();f.tap(517,122);
            var ids=new android.view.MotionEvent.PointerProperties[2];
            var xy=new android.view.MotionEvent.PointerCoords[2];
            for(int i=0;i<2;i++){
                ids[i]=new android.view.MotionEvent.PointerProperties();ids[i].id=i;
                xy[i]=new android.view.MotionEvent.PointerCoords();xy[i].x=83+i*270;xy[i].y=970;
            }
            for(int action:new int[]{0,261,262,1}){
                var ev=android.view.MotionEvent.obtain(0,20,action,action<2?1:2,ids,xy,0,0,1,1,0,0,4098,0);
                f.d.onTouchEvent(ev);ev.recycle();
            }
            assertTrue(f.r.held.isEmpty());assertEquals(2,f.a.track().notes.size());
            assertEquals(0,f.a.track().notes.get(1).start());
            assertEquals(List.of(52),f.a.track().notes.get(1).pitches());
            assertEquals(4,f.a.project.timeline().stream().filter(e->e.getOwner()>0).count());
        }
    }
    @Test public void cutClipboardAndMappings()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.r.open(1);f.draw();f.tap(200,551);
            f.event(0,1044,73);var ev=android.view.MotionEvent.obtain(0,600,1,1566,121,0);
            f.d.onTouchEvent(ev);ev.recycle();assertEquals(1,f.a.track().notes.size()); // Long press is help only.
            f.d.cutSelection();assertTrue(f.a.track().notes.isEmpty());
            f.tap(480,551);assertEquals(960,f.a.track().notes.get(0).start());
            f.a.track().id=6*256;assertEquals(5,f.d.fx(0));assertEquals(6,f.d.fx(1));
            f.a.track().id=11*256;assertEquals(2,f.d.fx(0));assertEquals(3,f.d.fx(1));
            f.a.track().file="a".repeat(64);for(int i=0;i<7;i++)assertEquals(-1,f.d.fx(i));
        }
    }
    @Test public void recordAgainstClock()throws Exception{
        try(Fixture f=new Fixture()){
            f.r.lane(3);f.r.open(3);f.draw();
            f.tap(175,122);assertEquals(3840,f.r.cursor);
            f.tap(520,122);f.tap(54,530);assertEquals(4800,f.r.cursor);
            f.tap(683,122);assertEquals(3840,f.r.cursor);
            f.tap(520,122);f.tap(42,122);f.tap(790,25);assertTrue(f.a.record);
            // Neutral playback-head input in frames, no AudioTrack and no JNI.
            Output o=new Output(f.a,open(f.a.project.save(),f.a.sounds.keySet()));
            o.head=24000;f.a.output=o;f.tap(235,550);
            Note n=f.a.track().notes.get(1);
            assertEquals(960,n.start());assertEquals(960,n.length());
            assertEquals(1,o.plan.tracks.get(3).notes.size());
            f.tap(738,25);assertTrue(o.pause);f.tap(738,25);assertFalse(o.pause);
            f.tap(837,25);assertTrue(o.loop);
            f.tap(684,25);assertTrue(o.stop);assertFalse(f.a.record);
            f.a.done(o,null);assertNull(f.a.output);
            assertEquals(4,f.a.project.timeline().stream().filter(e->e.getOwner()>0).count());
            f.tap(80,684);f.tap(181,f.d.laneTop()+3.5f*f.d.laneHeight());assertTrue(f.a.track().mute);f.tap(181,f.d.laneTop()+3.5f*f.d.laneHeight());
            f.tap(218,f.d.laneTop()+3.5f*f.d.laneHeight());assertTrue(f.a.track().solo);f.tap(218,f.d.laneTop()+3.5f*f.d.laneHeight());
            f.tap(36,74);assertEquals(7,f.a.project.tracks.size());dialog().dismiss();
        }
    }

    @Test public void r3ZoomAndPinch()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.project=initial();f.r.resetViews();f.draw();
            for(int i=0;i<7;i++){f.r.setPercent(25*(1<<i));assertEquals(122880>>i,f.r.span());}
            f.r.resetZoom();assertEquals(100,f.r.percent(),.01);
            f.tap(830,73);assertEquals(200,f.r.percent(),.01);f.tap(570,73);assertEquals(100,f.r.percent(),.01);
            f.drag(608,73,735,73);assertEquals(1600,f.r.percent(),.01);
            f.tap(773,73);assertEquals(100,f.r.percent(),.01);f.tap(42,116);assertEquals(25,f.r.percent(),.01);
            f.r.open(Roll.DRUMS);f.r.setPercent(400);f.r.steps=32;f.draw();
            String snapshot=f.a.project.save();int span=f.r.span();
            pinch(f,350,500,250,650);
            assertTrue(f.r.span()<span);assertEquals(32,f.r.steps);assertEquals(snapshot,f.a.project.save());
            float drums=f.r.percent();f.r.open(Roll.PIANO);f.r.setPercent(123);f.r.open(Roll.DRUMS);assertEquals(drums,f.r.percent(),.01);
            f.r.open(Roll.PIANO);assertEquals(123,f.r.percent(),.01);
            f.r.open(Roll.ARRANGE);assertEquals(25,f.r.percent(),.01);
            f.r.open(Roll.DRUMS);f.r.setPercent(800);f.r.setStart(0);f.draw();
            f.event(0,200,200);f.event(3,200,200);f.event(1,200,200);assertEquals(snapshot,f.a.project.save());
        }
    }
    void pinch(Fixture f,float a,float b,float na,float nb){
        var ids=new android.view.MotionEvent.PointerProperties[2];
        var coords=new android.view.MotionEvent.PointerCoords[2];
        for(int i=0;i<2;i++){ids[i]=new android.view.MotionEvent.PointerProperties();ids[i].id=i;
            coords[i]=new android.view.MotionEvent.PointerCoords();coords[i].x=(i==0?a:b)*1.5f;coords[i].y=400;}
        for(int act:new int[]{0,261,2,262,1}){
            if(act==2){coords[0].x=na*1.5f;coords[1].x=nb*1.5f;}
            var ev=android.view.MotionEvent.obtain(0,20,act,act<2?1:2,ids,coords,0,0,1,1,0,0,4098,0);
            f.d.onTouchEvent(ev);ev.recycle();
        }f.draw();
    }
    @Test public void r3MixerAndKit()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.project=initial();f.r.resetViews();assertEquals("DRUMS",f.a.project.tracks.get(0).name);
            long count=f.a.project.tracks.stream().filter(t->t.id>>8==10).count();assertEquals(1,count);
            f.r.open(Roll.DRUMS);f.draw();for(int i=0;i<8;i++)f.tap(155+71*i,202+49*i);
            f.a.project.timeline();assertEquals(0,f.a.project.parts[0]);assertEquals(8,f.a.track().notes.size());
            f.r.open(Roll.MIXER);f.draw();f.drag(60,323,60,419);assertEquals(50,f.a.track().volume);
            f.drag(94,251,200,251);assertEquals(63,f.a.track().pan);
            f.tap(54,576);f.tap(131,576);assertTrue(f.a.track().mute&&f.a.track().solo);
            f.tap(54,576);assertFalse(f.a.track().mute);assertTrue(f.a.track().solo);
            f.drag(1091,323,1091,419);assertEquals(50,f.a.project.master);
            var p=open(f.a.project.save(),f.a.sounds.keySet());assertEquals(50,p.master);assertEquals(50,p.tracks.get(0).volume);assertEquals(63,p.tracks.get(0).pan);
            assertEquals(8,p.tracks.get(0).notes.size());
        }
    }
    @Test public void r3ViewsAndControls()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.project=initial();f.r.resetViews();f.a.project.tracks.get(0).notes.add(note(0,36));
            f.a.project.tracks.get(1).notes.add(note(3840,48));
            f.a.project.tracks.get(1).notes.add(new Note(0,480,88,List.of(60)));
            f.a.project.tracks.get(1).notes.add(new Note(480,480,93,List.of(60)));
            f.a.project.tracks.get(1).notes.add(note(960,64,67));
            for(int j=1;j<8;j++)f.a.project.tracks.get(0).notes.add(new Note(j*240,120,72+j*5,List.of(Edit.DRUM[j])));
            f.r.lane(1);f.r.open(Roll.PIANO);f.draw();
            for(int i=0;i<4;i++){f.tap(900+48*i,73);assertEquals(i,f.a.tool);}
            f.r.open(Roll.ARRANGE);f.r.open(Roll.PIANO);assertEquals(3,f.a.tool);
            f.tap(495,73);f.tap(123,73);assertFalse(f.a.snap&&f.a.grid);f.a.grid=true;f.a.snap=true;
            f.r.open(Roll.ARRANGE);f.r.setPercent(800);f.r.manualNavigation=false;f.r.follow(4*3840);
            assertEquals(4*3840,f.r.viewStart());
            f.r.setStart(3840);f.r.follow(7*3840);assertEquals(3840,f.r.viewStart());
            f.a.home();assertEquals(0,f.r.viewStart());
            f.r.setPercent(100);f.shot("r4-pistas-dark");f.a.light=true;f.shot("r4-pistas-light");
            f.r.fullView();f.shot("r4-zoom-min-light");f.a.light=false;f.shot("r4-zoom-min-dark");
            f.r.setPercent(1600);f.shot("r4-zoom-max-dark");f.a.light=true;f.shot("r4-zoom-max-light");
            f.r.open(Roll.PIANO);f.a.tool=0;f.shot("r4-piano-light");f.a.light=false;f.a.tool=1;f.shot("r4-piano-dark");
            f.r.lane(0);f.r.open(Roll.DRUMS);f.shot("r4-drum-dark");f.a.light=true;f.a.tool=2;f.shot("r4-drum-light");
            f.r.open(Roll.MIXER);f.a.project.tracks.get(1).volume=72;f.a.project.tracks.get(1).pan=-28;f.a.project.tracks.get(3).mute=true;f.a.project.tracks.get(4).solo=true;f.shot("r4-mixer-light");f.a.light=false;f.shot("r4-mixer-dark");
        }
    }
}
