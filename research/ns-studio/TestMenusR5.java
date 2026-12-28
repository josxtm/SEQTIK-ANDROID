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
public class TestMenusR5 {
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
            int width=1350;
            decor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1100,View.MeasureSpec.AT_MOST));
            int height=decor.getMeasuredHeight();assertTrue(height>100&&height<=1100);
            decor.layout(0,0,width,height);
            draw();Canvas canvas=new Canvas(image);
            canvas.drawColor(Color.argb(Math.round(w.getAttributes().dimAmount*255),0,0,0));
            canvas.save();canvas.translate((1920-width)/2f,(1200-height)/2f);decor.draw(canvas);canvas.restore();
            java.io.File f=new java.io.File("evidence/gui-r5/menus-"+name+(a.light?"-light":"-dark")+".png");f.getParentFile().mkdirs();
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
    @Test public void menuActionsAndCancellation()throws Exception{
        try(Fixture f=new Fixture()){
            f.a.project.tracks.get(0).notes.add(new Note(960,240,100,List.of(36)));
            String before=f.a.project.save();f.d.menu();assertEquals(12,dialog().choices.size());
            click(5);assertEquals("Nuevo proyecto",dialog().heading.getText().toString());
            dialog().close.performClick();assertEquals(before,f.a.project.save());
            f.d.menu();click(5);dialog().onBackPressed();assertFalse(ShadowDialog.getLatestDialog().isShowing());assertEquals(before,f.a.project.save());
            f.d.menu();click(8);assertTrue(f.a.light);
            f.d.menu();click(9);assertTrue(dialog().heading.getText().toString().contains("Recursos"));dialog().dismiss();
            f.d.menu();click(10);assertTrue(dialog().heading.getText().toString().contains("GUI R5"));dialog().dismiss();
            f.d.menu();click(11);assertEquals("Ajustes",dialog().heading.getText().toString());
        }
    }
    @Test public void trackCardsAndEnginesPresets()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;
            a.pickTrack(f.d.roll::lane);assertEquals(6,dialog().choices.size());assertTrue(dialog().choices.get(0).isSelected());
            click(3);assertEquals(3,a.lane);a.pickTrack(f.d.roll::lane);assertTrue(dialog().choices.get(3).isSelected());dialog().dismiss();
            List<Integer> keys=new ArrayList<>(a.engines.keySet());int[] counts={12,8,6,5,4,5,5,9,4,4};Set<Integer> covered=new HashSet<>();
            for(int i=0;i<keys.size();i++){
                a.instrument();assertEquals(13,dialog().choices.size());
                assertTrue(dialog().choices.get(i).getContentDescription().toString().contains(counts[i]+" presets"));
                click(i);assertEquals(counts[i],dialog().choices.size());
                for(int j=0;j<counts[i];j++){
                    if(j!=0)a.presets(keys.get(i));
                    click(j);assertEquals((int)keys.get(i),a.track().id>>8);assertTrue(covered.add(a.track().id));assertNull(a.audition);
                }
            }
            assertEquals(a.sounds.keySet(),covered);
        }
    }
    @Test public void settingsSwitchesAndActualSlider()throws Exception{
        try(Fixture f=new Fixture()){
            f.d.settings();SeqDialog box=dialog();Switch listen=(Switch)box.choices.get(0);
            boolean initial=f.d.roll.listen;listen.performClick();assertEquals(!initial,f.d.roll.listen);
            Switch fullscreen=(Switch)box.choices.get(1);boolean full=f.a.isFullscreen();
            fullscreen.performClick();assertEquals(!full,f.a.isFullscreen());
            fullscreen.performClick();assertEquals(full,f.a.isFullscreen());
            SeekBar seek=field(box.body,SeekBar.class);assertNotNull(seek);assertEquals(126,seek.getMax());
            seek.measure(View.MeasureSpec.makeMeasureSpec(700,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(80,View.MeasureSpec.EXACTLY));
            seek.layout(0,0,700,80);
            for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                MotionEvent e=MotionEvent.obtain(0,10,action,250,40,0);seek.onTouchEvent(e);e.recycle();
            }
            assertEquals(seek.getProgress()+1,f.d.roll.vel);assertTrue(f.d.roll.vel>=1&&f.d.roll.vel<=127);
            click(3);assertEquals(7,f.a.project.tracks.size());assertEquals(2560,f.a.track().id);
        }
    }
    @Test public void saveReopenAndSafetyDuringPlay()throws Exception{
        try(Fixture f=new Fixture()){
            Studio a=f.a;a.track().notes.add(new Note(0,960,90,List.of(36)));String before=a.project.save();
            f.d.menu();click(7);dialog().accept.performClick();assertTrue(new java.io.File(a.getFilesDir(),"Proyecto.seq").isFile());
            f.d.menu();click(5);click(0);assertTrue(a.track().notes.isEmpty());
            f.d.menu();click(6);click(0);assertEquals(before,a.project.save());
            a.output=new Output(a,a.project);try{a.instrument();fail("mutación durante PLAY");}catch(IllegalArgumentException expected){}finally{a.output=null;}
        }
    }
    @Test public void capturesBothPalettes()throws Exception{
        try(Fixture f=new Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.d.menu();f.shot("main");
                f.a.pickTrack(f.d.roll::lane);f.shot("tracks");
                f.a.instrument();f.shot("engines");
                f.a.presets(0);f.shot("presets");
                f.d.settings();f.shot("settings");
                f.a.slider("Tempo",30,300,120,n->{});f.shot("slider");
                f.a.metrics();f.shot("resources");
                f.d.help();f.shot("help");
                f.d.newProject();f.shot("confirm");
                f.a.edit("Guardar proyecto local","Proyecto",n->{});f.shot("input");
                f.a.choose("Parámetros",new String[]{"Filtro · 90","Resonancia · 30","No disponible"},i->{});f.shot("parameter-window-ui-test");
            }
        }
    }
}
