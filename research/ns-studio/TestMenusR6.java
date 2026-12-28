package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import android.content.res.AssetManager;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestMenusR6 {
    static final class Fixture implements AutoCloseable {
        final org.robolectric.android.controller.ActivityController<Studio> c;
        final Studio a;final Desk d;final Bitmap image=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);
        Fixture()throws Exception{
            c=Robolectric.buildActivity(Studio.class);a=c.get();
            AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
            c.setup();d=a.screen;d.layout(0,0,1920,1200);draw();
        }
        void draw(){d.draw(new Canvas(image));}
        void shot(String name)throws Exception{
            SeqDialog box=dialog();
            var w=box.getWindow();assertNotNull(w);
            View decor=w.getDecorView();
            int width=box.windowWidth();
            decor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1100,View.MeasureSpec.AT_MOST));
            int height=decor.getMeasuredHeight();assertTrue(height>100&&height<=1100);
            decor.layout(0,0,width,height);
            draw();Canvas canvas=new Canvas(image);
            canvas.drawColor(Color.argb(Math.round(w.getAttributes().dimAmount*255),0,0,0));
            canvas.save();canvas.translate((1920-width)/2f,(1200-height)/2f);decor.draw(canvas);canvas.restore();
            java.io.File f=new java.io.File("evidence/gui-r6/menus-"+name+(a.light?"-light":"-dark")+".png");f.getParentFile().mkdirs();
            try(var os=new java.io.FileOutputStream(f)){assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,os));}
            box.dismiss();
        }
        @Override public void close(){android.app.Dialog box=ShadowDialog.getLatestDialog();if(box!=null&&box.isShowing())box.dismiss();c.pause().stop().destroy();image.recycle();}
    }
    static SeqDialog dialog(){
        var v=ShadowDialog.getLatestDialog();assertTrue(v instanceof SeqDialog);assertTrue(v.isShowing());return (SeqDialog)v;
    }
    static void click(int i){SeqDialog d=dialog();assertTrue(d.choices.get(i).performClick());}
    static <T> T field(View view,Class<T> cls){
        if(cls.isInstance(view))return cls.cast(view);
        if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){T t=field(g.getChildAt(i),cls);if(t!=null)return t;}
        return null;
    }
    static void layout(SeqDialog d){
        View decor=d.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(d.windowWidth(),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1120,View.MeasureSpec.AT_MOST));
        decor.layout(0,0,d.windowWidth(),decor.getMeasuredHeight());
    }
    static void allVisible(SeqDialog d){
        assertEquals(0,d.scroll.getScrollY());
        Rect viewport=new Rect(0,0,d.scroll.getWidth(),d.scroll.getHeight());
        d.panel.offsetDescendantRectToMyCoords(d.scroll,viewport);
        for(View v:d.choices){
            Rect card=new Rect(0,0,v.getWidth(),v.getHeight());d.panel.offsetDescendantRectToMyCoords(v,card);
            assertTrue("Card not fully visible: "+v.getContentDescription()+" "+card+" within "+viewport,viewport.contains(card));
            if(v instanceof LinearLayout l&&l.getChildCount()==2&&l.getChildAt(0) instanceof SeqDialog.Icon){
                assertTrue("Icon and text need a real gap",l.getChildAt(1).getLeft()-l.getChildAt(0).getRight()>=d.dp(8));
            }
        }
        assertTrue("Unexpected vertical scroll",d.body.getHeight()<=d.scroll.getHeight());
    }
    @Test public void mainFourColumnsAndIconsBothPalettes()throws Exception{
        try(Fixture f=new Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.d.menu();SeqDialog box=dialog();layout(box);
                assertEquals(4,box.columns(4));assertEquals(12,box.choices.size());
                for(int row=0;row<3;row++){
                    var group=box.choices.get(row*4).getParent();
                    for(int i=1;i<4;i++)assertSame(group,box.choices.get(row*4+i).getParent());
                }
                List<String> expected=List.of("Nuevo","Abrir","Guardar","Pistas","Instrumento","Cortar selección","Pegar","Duplicar","Tema","Recursos","Ayuda","Ajustes");
                for(int i=0;i<12;i++)assertTrue(box.choices.get(i).getContentDescription().toString().startsWith(expected.get(i)));
                SeqDialog.Icon icon=(SeqDialog.Icon)((LinearLayout)box.choices.get(8)).getChildAt(0);
                assertEquals(light?"moon":"sun",icon.data.icon());
                allVisible(box);f.shot("main");
            }
        }
    }
    @Test public void settingsCompactRealControlsBothPalettes()throws Exception{
        try(Fixture f=new Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.d.settings();SeqDialog box=dialog();layout(box);allVisible(box);
                assertNull(box.accept);assertEquals(4,box.choices.size());
                Switch listen=(Switch)box.choices.get(0),fullscreen=(Switch)box.choices.get(1);
                assertEquals("Escucha previa",listen.getText().toString());assertEquals("Pantalla completa",fullscreen.getText().toString());
                assertSame(listen.getParent(),fullscreen.getParent());
                boolean initListen=f.d.roll.listen,full=f.a.isFullscreen();
                listen.performClick();assertEquals(!initListen,f.d.roll.listen);listen.performClick();assertEquals(initListen,f.d.roll.listen);
                fullscreen.performClick();assertEquals(!full,f.a.isFullscreen());fullscreen.performClick();assertEquals(full,f.a.isFullscreen());
                SeekBar seek=field(box.body,SeekBar.class);assertNotNull(seek);assertEquals(126,seek.getMax());
                int x=seek.getWidth()/3,y=seek.getHeight()/2;
                for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                    MotionEvent e=MotionEvent.obtain(0,10,action,x,y,0);seek.onTouchEvent(e);e.recycle();
                }
                assertEquals(seek.getProgress()+1,f.d.roll.vel);
                // Theme segments are actual vector tile buttons, not text glyphs.
                List<SeqDialog.Icon> icons=new ArrayList<>();collectIcons(box.body,icons);
                assertTrue(icons.stream().anyMatch(i->i.data.icon().equals("moon")&&i.data.selected()==!light));
                assertTrue(icons.stream().anyMatch(i->i.data.icon().equals("sun")&&i.data.selected()==light));
                f.shot("settings");
            }
            f.d.settings();SeqDialog box=dialog();box.close.performClick();assertFalse(box.isShowing());
            f.d.settings();box=dialog();box.onBackPressed();assertFalse(box.isShowing());
        }
    }
    static void collectIcons(View v,List<SeqDialog.Icon> found){if(v instanceof SeqDialog.Icon icon)found.add(icon);if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)collectIcons(g.getChildAt(i),found);}
    @Test public void trackManagementPreservesBothNavigationActions()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.project.tracks.add(new Track("Extra 2",0));f.d.menu();click(3);assertEquals(3,dialog().choices.size());click(2);assertEquals(1,f.a.first);
            f.d.menu();click(3);click(1);assertEquals(0,f.a.first);
            f.d.menu();click(3);click(0);assertEquals(7,dialog().choices.size());click(6);assertEquals(6,f.a.lane);
            for(boolean light:new boolean[]{false,true}){f.a.light=light;f.d.menu();click(3);f.shot("track-management");}
        }
    }
    @Test public void realMainMenuEditAndProjectActions()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;Roll roll=f.d.roll;roll.lane(2);roll.open(Roll.PIANO);
            a.track().notes.add(new Note(0,120,87,List.of(60)));
            roll.e.select(0,false);int beforeUndo=a.undo.size();
            f.d.menu();click(7);assertEquals(2,a.track().notes.size());assertEquals(beforeUndo+1,a.undo.size());assertEquals(120,a.track().notes.get(1).length());
            assertEquals(87,a.track().notes.get(1).velocity());assertEquals(List.of(60),a.track().notes.get(1).pitches());
            // Copy via the canonical existing button, then the menu must route
            // to exactly the same waiting-paste state without writing notes yet.
            f.d.tool(4);int count=a.track().notes.size();f.d.menu();click(6);assertEquals(4,a.tool);assertEquals(count,a.track().notes.size());
            String before=a.project.save();f.d.menu();click(2);dialog().accept.performClick();assertTrue(new java.io.File(a.getFilesDir(),"Proyecto.seq").isFile());
            f.d.menu();click(0);dialog().close.performClick();assertEquals(before,a.project.save());
            f.d.menu();click(0);click(0);assertTrue(a.track().notes.isEmpty());
            f.d.menu();click(1);click(0);assertEquals(before,a.project.save());
        }
    }
    @Test public void disabledSelectionActionsAreSafe()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;
            f.d.menu();SeqDialog box=dialog();
            String before=a.project.save();int undo=a.undo.size();
            for(int i=5;i<=7;i++){assertFalse(box.choices.get(i).isEnabled());assertFalse(box.choices.get(i).performClick());assertTrue(box.isShowing());}
            assertEquals(before,a.project.save());assertEquals(undo,a.undo.size());box.dismiss();
            a.track().notes.add(new Note(0,120,87,List.of(36)));f.d.roll.e.select(0,false);f.d.tool(4);
            f.d.menu();box=dialog();for(int i=5;i<=7;i++)assertTrue(box.choices.get(i).isEnabled());box.dismiss();
            a.output=new Output(a,a.project);
            f.d.menu();box=dialog();for(int i=5;i<=7;i++)assertFalse(box.choices.get(i).isEnabled());box.dismiss();a.output=null;
        }
    }
    @Test public void guiPreferencesSurviveActivityReopen()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.getPreferences(android.content.Context.MODE_PRIVATE).edit().clear().commit();
            f.a.setLight(true);f.a.setPreview(false);f.a.setEntryVelocity(41);
            if(f.a.isFullscreen())f.a.toggleFullscreen();
            assertTrue(f.a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("light",false));
            assertFalse(f.a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("preview",true));
            assertEquals(41,f.a.getPreferences(android.content.Context.MODE_PRIVATE).getInt("entryVelocity",0));
        }
        try(Fixture f=new Fixture()){
            assertTrue(f.a.light);assertFalse(f.d.roll.listen);assertFalse(f.a.isFullscreen());assertEquals(41,f.d.roll.vel);
            f.d.settings();SeqDialog box=dialog();
            assertFalse(((Switch)box.choices.get(0)).isChecked());assertFalse(((Switch)box.choices.get(1)).isChecked());
            assertEquals(40,field(box.body,SeekBar.class).getProgress());box.dismiss();
        }
    }
    @Test public void remainingGenericCardsAndWindows()throws Exception{
        try(Fixture f=new Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.d.menu();click(4);f.shot("engines");
                f.a.presets(0);f.shot("presets");
                f.a.pickTrack(f.d.roll::lane);f.shot("tracks");
                f.d.menu();click(9);assertNull(dialog().accept);f.shot("resources");
                f.d.menu();click(10);assertNull(dialog().accept);assertTrue(dialog().heading.getText().toString().contains("R6"));f.shot("help");
            }
        }
    }
}
