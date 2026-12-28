package org.mwave.seqtik.soundlab;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.Plan.*;
import static org.mwave.seqtik.soundlab.InstrumentIcon.Role.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestDisplayR5 {
    private static void shot(TestStudioR4.Fixture f,String name)throws Exception{
        f.draw();File p=new File("evidence/gui-r5/"+name+".png");p.getParentFile().mkdirs();
        try(var os=new FileOutputStream(p)){assertTrue(f.image.compress(Bitmap.CompressFormat.PNG,100,os));}
    }
    @Test public void stableRolesAfterGroupingAndReorder(){
        Plan p=initial();
        assertEquals(List.of(DRUMS,BASS,KEYS,WAVE,MIC,KEYS),p.tracks.stream().map(InstrumentIcon::kind).toList());
        Collections.reverse(p.tracks);
        assertEquals(List.of(KEYS,MIC,WAVE,KEYS,BASS,DRUMS),p.tracks.stream().map(InstrumentIcon::kind).toList());
        assertEquals(DRUMS,InstrumentIcon.kind(new Track("Kick",2560)));
        assertEquals(DRUMS,InstrumentIcon.kind(new Track("Pista 10",2561)));
        assertEquals(BASS,InstrumentIcon.kind(new Track("Bajo ácido",0)));
        Track pcm=new Track("Extra",0);pcm.file="a".repeat(64);assertEquals(NOTE,InstrumentIcon.kind(pcm));
    }
    @Test public void followToggleAndHelpDoNotMutateProject()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            f.a.project=initial();f.draw();
            String before=f.a.project.save();
            assertTrue(f.a.follow);f.tap(1175,24);assertFalse(f.a.follow);
            f.tap(1175,24);assertTrue(f.a.follow);f.r.manualNavigation=true;f.draw();
            f.tap(1175,24);assertTrue(f.a.follow);assertFalse(f.r.manualNavigation);
            f.d.onTouchEvent(MotionEvent.obtain(100,100,MotionEvent.ACTION_DOWN,1762.5f,40,0));
            f.d.onTouchEvent(MotionEvent.obtain(100,700,MotionEvent.ACTION_UP,1762.5f,40,0));
            assertTrue(f.a.follow);assertEquals(before,f.a.project.save());
        }
    }
    @Test public void rulerPreservesEveryStepAtOneBarAndRangesAtOverview(){
        for(int steps:new int[]{16,32}){
            assertEquals(1,Roll.drumRulerStride(steps,1134f/steps));
            for(int bars:new int[]{2,4,8,16,32}){
                int stride=Roll.drumRulerStride(steps,1134f/(steps*bars));
                assertTrue(stride>=1&&stride<=steps);assertEquals(0,steps%stride);
                int covered=0;
                for(int first=1;first<=steps;first+=stride){int last=Math.min(steps,first+stride-1);assertEquals(covered+1,first);covered=last;}
                assertEquals(steps,covered);
            }
        }
    }
    @Test public void timelineMarkersPixelColorAndDash()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            for(boolean light:new boolean[]{false,true}){
                f.a.light=light;f.draw();
                Bitmap b=Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888);
                Canvas c=new Canvas(b);c.drawColor(f.d.bg);f.d.timelineMarkers(c,100,1200,100,300,200,600,true);
                assertEquals(f.d.accent,b.getPixel(200,150));
                assertEquals(Desk.endingColor(light),b.getPixel(600,125));
                assertEquals(f.d.bg,b.getPixel(600,120));
                assertNotEquals(f.d.accent,Desk.endingColor(light));
                b.recycle();
            }
        }
    }
    @Test public void transportAndMeasurementStatesAreSeparate()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            assertEquals("REPOSO",ResourcePanel.headerStatus(null));
            assertTrue(ResourcePanel.describe(f.a).contains("TRANSPORTE: REPOSO"));
            Output o=new Output(f.a,initial());
            assertEquals("PREPARANDO",ResourcePanel.headerStatus(o));
            o.readyForKeys=true;assertEquals("PLAY · N/D",ResourcePanel.headerStatus(o));
            long now=SystemClock.elapsedRealtime();
            o.meterFrame=new MeterTelemetry.Recorder().capture(now,Output.absentLevels(),0,0,false);
            assertEquals(MeterTelemetry.State.SILENT,o.meterNow().channel(MeterTelemetry.LEFT).state());
            o.resourceFrame=new Output.ResourceFrame(now,0,0,0,0,0,0,0,0,12.5,.4,0,0);
            assertEquals("CPU 13%",ResourcePanel.headerStatus(o));
            o.pause=true;assertEquals("PAUSA",ResourcePanel.headerStatus(o));assertNull(o.meterNow());
            o.pause=false;o.stop=true;assertEquals("REPOSO",ResourcePanel.headerStatus(o));
        }
    }
    @Test public void capturesBothThemesWithoutAudio()throws Exception{
        try(var f=new TestStudioR4.Fixture()){
            f.a.project=initial();
            for(int i=0;i<6;i++)f.a.project.tracks.get(i).notes.add(new Note(960*i,960,90,List.of(i==0?36:60+i)));
            for(boolean light:new boolean[]{false,true}){
                String t=light?"light":"dark";f.a.light=light;f.r.lane(2);f.r.open(Roll.ARRANGE);f.r.cursor=1440;f.r.manualNavigation=false;
                shot(f,"display-pistas-"+t);f.r.open(Roll.PIANO);f.r.cursor=1440;shot(f,"display-piano-"+t);
                f.r.lane(0);f.r.open(Roll.DRUMS);f.r.steps=16;f.r.setPercent(800);f.r.cursor=1440;shot(f,"display-drum16-"+t);
                f.r.steps=32;shot(f,"display-drum32-"+t);f.r.setPercent(25);shot(f,"display-drum-overview-"+t);
                f.r.open(Roll.MIXER);shot(f,"display-mixer-"+t);
            }
        }
    }
}
