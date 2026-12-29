package studio.l6;

import android.graphics.*;
import android.view.*;
import android.os.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,manifest=Config.NONE,qualifiers="w1200dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class R08Test {
    MainActivity a; Surface v;
    @Before public void init(){
        a=Robolectric.buildActivity(MainActivity.class).create().start().resume().visible().get();
        v=a.desk;
        v.setPadding(0,0,0,0);
        v.page(0);v.select(8);
        layout(1200,720);
    }
    void layout(int w,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    Bitmap draw(){
        Bitmap b=Bitmap.createBitmap(v.getWidth(),v.getHeight(),Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));return b;
    }
    void save(String name,Bitmap b)throws Exception{
        File d=new File(System.getProperty("r08.shots"));d.mkdirs();
        try(FileOutputStream out=new FileOutputStream(new File(d,name+".png"))){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,out));}
    }
    void event(int action,int x,int y){
        long t=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(t,t,action,x*v.getWidth()/1200f,y*v.getHeight()/720f,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        assertTrue(v.dispatchTouchEvent(e));e.recycle();
    }
    org.robolectric.shadows.ShadowLooper looper(){return org.robolectric.shadow.api.Shadow.extract(Looper.getMainLooper());}
    void tap(int x,int y){event(0,x,y);event(1,x,y);looper().idle();}
    int colorCount(Bitmap b,int x,int y,int w,int h,int color){
        int count=0;for(int py=y;py<y+h;py++)for(int px=x;px<x+w;px++)if(b.getPixel(px,py)==color)count++;
        return count;
    }
    @Test public void realisticPanelAndUnknownIndicators()throws Exception{
        for(int[] size:new int[][]{{1200,720},{1920,1200},{960,540}}){
            layout(size[0],size[1]);Bitmap b=draw();
            assertEquals(0,colorCount(b,0,0,b.getWidth(),b.getHeight(),Hardware.ORANGE));
            assertTrue(colorCount(b,0,0,b.getWidth(),b.getHeight(),Hardware.ACTIVE)>0);
            for(int i=0;i<9;i++){
                BankButton k=v.keys[i];
                assertTrue(k.getWidth()>0&&k.getHeight()>0&&k.getBottom()<v.getHeight());
                assertEquals(i==8,k.isChecked());
                // Inspect pixels of the actual rendered text, not the TextView layout.
                int l=k.getLeft(),t=k.getTop(),w=k.getWidth(),h=k.getHeight();
                int left=w,right=-1;
                for(int yy=4;yy<h-4;yy++)for(int xx=4;xx<w-4;xx++)
                    if(b.getPixel(l+xx,t+yy)==Hardware.DARK){left=Math.min(left,xx);right=Math.max(right,xx);}
                assertTrue("label fit "+i,left>=5&&right<=w-5&&right>left);
                assertTrue("center "+i+" at "+size[0]+" "+left+" "+right,Math.abs((left+right)/2f-w/2f)<5);
            }
            save("hardware-desconectado-"+size[0],b);
        }
        layout(1200,720);draw();a.writable=true;
        // Only known RX values light the orange ring and soft-red active controls.
        a.cc(1,83,117);a.cc(1,93,127);a.cc(1,119,127);
        Bitmap b=draw();
        assertTrue(colorCount(b,25,545,98,80,Hardware.ORANGE)>0);
        assertEquals(0,colorCount(b,135,545,97,80,Hardware.ORANGE)); // CH2 unknown
        // Meter is unchanged between unknown and known CC values.
        assertEquals(0xff4b5053,b.getPixel(1026,336));
        assertEquals(Hardware.ACTIVE,b.getPixel(31,525));
        save("hardware-rx-sintetico",b);
        System.out.println("PASS: tres resoluciones, LED selección local, aros RX, MUTE activo, vúmetro N/D.");
    }
    @Test public void virtualGesturesAndRegression()throws Exception{
        GuiBench bench=new GuiBench();
        Bitmap b=draw();
        // Existing R07 differential test methods; preserve logical assertions and new coordinates.
        bench.unknown(a,b);
        bench.sceneCheck(a,b);
        bench.pads07(a,b);
        System.out.println("PASS: matriz R07 de 54 encoders HARDWARE, 48 MIXER, escenas y pads en tres vistas.");
    }
    @Test public void bankHitboxesAndNoPhysicalAction()throws Exception{
        a.writable=true;draw();
        for(int bank=0;bank<9;bank++){
            tap(Hardware.BANK_X+Hardware.BANK_W/2,Hardware.BANK_Y+Hardware.BANK_STEP*bank+Hardware.BANK_H/2);
            assertEquals(bank,v.bank);
            for(int i=0;i<9;i++)assertEquals(i==bank,v.keys[i].isChecked());
            for(int ch=0;ch<6;ch++)assertEquals(bank*6+ch,v.encoder(ch));
            assertEquals(0,a.model.rxCount());
            draw();
        }
        a.model.abandon();
        for(int[] xy:new int[][]{{41,104},{83,253},{128,489},{837,582},{936,582},{1035,582},{1134,582},{1134,511},{1026,336},{1035,150}})tap(xy[0],xy[1]);
        assertFalse(a.link.busy());assertEquals(0,a.model.rxCount());
        for(int i=0;i<66;i++)assertEquals(-1,a.model.get(i));
        tap(Hardware.FOLLOW_X+50,Hardware.FOLLOW_Y+15);draw();
        assertFalse(v.following);
        tap(Hardware.FOLLOW_X+50,Hardware.FOLLOW_Y+15);draw();
        assertTrue(v.following);
        // Long press on actual encoder, no data until explicit commit.
        event(0,74,Hardware.KNOB_Y);
        looper().idleFor(Surface.holdTime()+30,TimeUnit.MILLISECONDS);
        assertNotNull(v.pad);assertEquals(-1,a.model.get(48));v.closePad();
        event(1,74,Hardware.KNOB_Y);
        System.out.println("PASS: 9 selectores, 54 asignaciones, componentes físicos inertes, seguimiento y edición exacta.");
    }
    @Test public void actualHardwareControls()throws Exception{
        a.writable=true;
        draw();
        for(int i=0;i<6;i++)a.cc(1,a.model.cc(54+i),0);
        for(int i=60;i<=63;i++)a.cc(1,a.model.cc(i),0);
        a.cc(1,a.model.cc(65),0);
        draw();
        for(int ch=0;ch<6;ch++){
            tap(74+108*ch,528);assertEquals(127,a.model.get(54+ch));draw();
        }
        for(int i=0;i<4;i++){
            tap(74+108*(i+2),490);assertEquals(127,a.model.get(60+i));draw();
        }
        for(int i=0;i<5;i++){
            tap(935,380+32*i);assertEquals(Studio.TYPES[i],a.model.get(64));draw();
        }
        tap(1035,520);assertEquals(127,a.model.get(65));draw();
        // Scene button preserves confirmation; cancel is non-destructive.
        tap(1134,360);
        android.app.Dialog d=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        assertTrue(d instanceof android.app.AlertDialog);
        ((android.app.AlertDialog)d).getButton(-2).performClick();
        assertEquals(-1,a.sceneNumber);
        save("hardware-controles-sinteticos",draw());
        System.out.println("PASS: hit-test de 6 MUTE, 4 MONO/USB, 5 FX, COMP y confirmación de escena.");
    }

}
