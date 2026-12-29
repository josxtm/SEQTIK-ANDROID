package studio.l6;

import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.os.SystemClock;
import java.util.concurrent.*;
import java.io.*;

/** Runs against the installed target, on a dedicated emulator without USB devices. */
public final class GuiBench extends Instrumentation {
    private String result;
    public void onCreate(Bundle args){super.onCreate(args);start();}
    public void onStart(){
        try{
            MainActivity a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            windowTest(a);
            longPress(a);
            mixerHold(a);
            runOnMainSync(()->{
                try{check(a);result="PASS";}catch(Throwable t){result=t.toString();}
            });
        }catch(Throwable t){result=t.toString();}
        Bundle b=new Bundle();b.putString("result",result);
        finish("PASS".equals(result)?-1:0,b);
    }
    // Go through the Activity's Window and native ViewGroup dispatch. A manual
    // bitmap draw would hide missed invalidations, so wait for an Android frame.
    void windowTest(MainActivity a)throws Exception{
        Surface v=a.desk;
        runOnMainSync(()->{
            if(a.connected||a.opening){result="USB conectado";return;}
            v.select(8);
            v.page(0);
        });
        if(result!=null)throw new AssertionError(result);
        waitForIdleSync();
        for(int bank=0;bank<9;bank++){
            final int n=bank;
            CountDownLatch draw=new CountDownLatch(1);
            ViewTreeObserver.OnDrawListener onDraw=()->{
                if(v.bank==n&&v.keys[n].isChecked())draw.countDown();
            };
            runOnMainSync(()->{
                BankButton key=v.keys[n];
                int[] pos=new int[2];
                key.getLocationInWindow(pos);
                v.getViewTreeObserver().addOnDrawListener(onDraw);
                long t=SystemClock.uptimeMillis();
                float x=pos[0]+key.getWidth()*.5f,y=pos[1]+key.getHeight()*.5f;
                for(int action:new int[]{0,2,1}){
                    MotionEvent e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,x+(action==0?0:3),y,0);
                    e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                    if(!a.dispatchTouchEvent(e))result="evento rechazado "+n;
                    e.recycle();
                }
            });
            boolean painted=draw.await(20,TimeUnit.SECONDS);
            runOnMainSync(()->{
                v.getViewTreeObserver().removeOnDrawListener(onDraw);
                for(int k=0;k<9;k++)if(v.keys[k].isChecked()!=(n==k))result="radio "+n+" / "+k;
                for(int strip=0;strip<6;strip++)if(v.encoder(strip)!=6*n+strip)result="destino "+n;
                if(a.prefs.getInt("bank",-1)!=n)result="persistencia "+n;
            });
            if(!painted||result!=null)throw new AssertionError("ventana "+n+" / "+result+" draw="+painted);
            Bundle event=new Bundle();
            event.putString("bank",Studio.BANK[n]+" OK · "+v.getWidth()+"x"+v.getHeight());
            sendStatus(1,event);
        }
    }
    void longPress(MainActivity a){
        Surface v=a.desk;
        runOnMainSync(()->{
            a.writable=true;
            touch(v,MotionEvent.ACTION_DOWN,v.getPaddingLeft()+(v.getWidth()-v.getPaddingLeft()-v.getPaddingRight())*74/1200,
                v.getPaddingTop()+(v.getHeight()-v.getPaddingTop()-v.getPaddingBottom())*Hardware.KNOB_Y/720);
        });
        try{
            SystemClock.sleep(Surface.holdTime()+200);
            waitForIdleSync();
            runOnMainSync(()->{
                try{
                    if(v.pad==null||!v.pad.isShown()||v.pad.getWidth()==0)throw new AssertionError("teclado integrado");
                    ViewGroup row=(ViewGroup)v.pad.getChildAt(0);
                    android.widget.TextView title=(android.widget.TextView)row.getChildAt(0);
                    if(!title.isShown()||!title.getText().toString().contains("CC83"))
                        throw new AssertionError("valor exacto CC83");
                    press(v.pad,"1");press(v.pad,"2");press(v.pad,"7");
                    if(a.model.get(48)!=-1)throw new AssertionError("TX previo a Enviar");
                    Bitmap shot=Bitmap.createBitmap(v.pad.getWidth(),v.pad.getHeight(),Bitmap.Config.ARGB_8888);
                    v.pad.draw(new Canvas(shot));
                    try(FileOutputStream file=new FileOutputStream(new File(a.getExternalFilesDir(null),"valor.png"))){
                        shot.compress(Bitmap.CompressFormat.PNG,100,file);
                    }
                    press(v.pad,"ENVIAR");
                    if(v.pad!=null||a.model.get(48)!=127)throw new AssertionError("teclado 127");
                }catch(Throwable failure){result=failure.toString();}
                finally{a.model.abandon();}
            });
            if(result!=null)throw new AssertionError(result);
            waitForIdleSync();
            Bundle event=new Bundle();
            event.putString("hold","LEVEL CH1 · CC83 OK");
            sendStatus(1,event);
        }finally{
            runOnMainSync(()->{v.cancelGesture();a.writable=false;});
        }
    }
    void press(ValuePad pad,String name){
        for(int i=0;i<pad.getChildCount();i++){
            ViewGroup line=(ViewGroup)pad.getChildAt(i);
            for(int j=0;j<line.getChildCount();j++){
                android.widget.TextView key=(android.widget.TextView)line.getChildAt(j);
                if(name.contentEquals(key.getText())&&key.performClick())return;
            }
        }
        throw new AssertionError("tecla "+name);
    }
    // Exercise the held gesture on an attached View. No MIDI device is attached.
    void mixerHold(MainActivity a){
        Surface v=a.desk;
        runOnMainSync(()->{v.page(1);a.writable=true;});
        waitForIdleSync();
        int x=v.getPaddingLeft()+(v.getWidth()-v.getPaddingLeft()-v.getPaddingRight())*122/1200;
        int y=v.getPaddingTop()+(v.getHeight()-v.getPaddingTop()-v.getPaddingBottom())*180/720;
        int slop=ViewConfiguration.get(a).getScaledTouchSlop();
        runOnMainSync(()->{touch(v,0,x,y);touch(v,2,x+slop,y);});
        SystemClock.sleep(Surface.holdTime()+150);
        runOnMainSync(()->{
            if(v.pad!=null)result="drift opened keypad";
            touch(v,1,x+slop,y-30);
            if(a.model.get(6)<=64)result="diagonal";
            a.model.abandon();
            touch(v,0,x,y);
        });
        SystemClock.sleep(Surface.holdTime()+150);
        runOnMainSync(()->{
            if(v.pad==null)result="no mixer keypad";
            a.writable=false;
            a.scene(1,2);
            if(v.pad!=null||v.bank!=8||a.model.get(6)!=-1)result="scene keypad";
            a.state("Sin L6",false,false);
        });
        if(result!=null)throw new AssertionError(result);
        Bundle event=new Bundle();event.putString("mixer","diagonal, hold CC11, cierre por escena OK");sendStatus(1,event);
    }
    void sceneCheck(MainActivity a,Bitmap b)throws Exception{
        Surface v=a.desk;
        Studio m=a.model;
        a.state("Dúplex",true,true);
        byte[] frame=new byte[139];
        frame[0]=-16;frame[1]=82;frame[4]=42;frame[5]=3;frame[138]=-9;
        for(int i=0;i<66;i++)frame[26+i]=(byte)m.cc(i);
        a.link.firmware="1.20";
        a.loaded(new Snapshot(frame));
        a.cc(1,83,117);
        v.page(0);v.select(8);render(v,b,null);
        touch(v,0,74,Hardware.KNOB_Y);
        a.scene(2,2);
        if(m.get(48)!=117)throw new AssertionError("canal ajeno");
        a.scene(1,0);
        a.cc(1,83,60);
        a.scene(1,1);
        a.cc(1,11,62);
        a.scene(1,2);
        if(m.get(6)!=-1||m.rxCount()!=0)throw new AssertionError("valores anteriores A/B");
        touch(v,1,74,Hardware.KNOB_Y-1);
        if(!a.awaiting()||m.get(48)!=-1||a.ccEvents!=0||m.snapshot!=null||!a.sceneRx)
            throw new AssertionError("escena C");
        a.cc(1,1,33);a.cc(1,73,65);
        if(v.bank!=8)throw new AssertionError("pendiente de mapa");
        a.loaded(new Snapshot(frame));
        if(v.bank!=7||m.get(42)!=65||m.get(48)!=-1||!a.discrepancy())throw new AssertionError("CC iniciales");
        for(int bank=0;bank<9;bank++){
            v.page(bank%3);render(v,b,null);
            a.cc(1,m.cc(bank*6+5),70+bank);
            if(v.bank!=bank||m.get(v.encoder(5))!=70+bank)throw new AssertionError("banco multivista "+bank);
        }
        v.show(5);render(v,b,"sistema");
        frame[9]=1;a.loaded(new Snapshot(frame));
        if(a.discrepancy()||v.bank!=8)throw new AssertionError("relectura On");
        a.clearScene(0,false);a.cc(1,83,55);a.scene(1,0);
        if(!a.sceneRx||m.get(48)!=55)throw new AssertionError("eco de escena");
        a.loaded(new Snapshot(frame));
        v.page(0);render(v,b,"escena");
        a.state("Sin L6",false,false);
        Bundle event=new Bundle();
        event.putString("scene","A/B/C, RX temprano, 9 bancos en 3 vistas, Off + CC, relectura On y eco OK");
        sendStatus(1,event);
    }
    void unknown(MainActivity a,Bitmap b)throws Exception{
        Surface v=a.desk;
        a.writable=true;
        try{
            v.page(0);
            for(int k=0;k<9;k++){
                v.select(k);render(v,b,null);
                for(int ch=0;ch<6;ch++){
                    int x=74+108*ch,id=k*6+ch;
                    tap(v,x,Hardware.KNOB_Y);
                    if(a.model.get(id)!=-1||v.pad!=null)throw new AssertionError("toque "+id);
                    touch(v,0,x,Hardware.KNOB_Y);touch(v,2,x,Hardware.KNOB_Y-40);
                    int start=k<4||k==7?64:0;
                    if(a.model.get(id)!=start+26||!a.model.requested(id))throw new AssertionError("arrastre "+id);
                    touch(v,1,x,Hardware.KNOB_Y-20);
                    if(a.model.get(id)!=start+13)throw new AssertionError("retorno "+id);
                }
            }
            a.model.abandon();
            v.page(1);render(v,b,null);
            for(int k=0;k<8;k++){
                int y=134+k*46;
                for(int ch=0;ch<6;ch++){
                    int x=9+158*ch,id=6*k+ch;
                    tap(v,x,y);
                    if(v.pad!=null||a.model.get(id)!=-1)throw new AssertionError("tap MIXER "+id);
                    touch(v,0,x,y);touch(v,2,x+23,y);touch(v,1,x+23,y-40);
                    if(a.model.get(id)!=Studio.dragStart(id)+26)throw new AssertionError("MIXER "+id);
                }
            }
            a.model.abandon();
            v.page(0);v.select(8);render(v,b,null);
            touch(v,0,74,Hardware.KNOB_Y);
            a.cc(1,1,32);a.cc(1,73,71);
            if(v.bank!=8)throw new AssertionError("destino en curso");
            touch(v,1,74,Hardware.KNOB_Y-40);
            if(v.bank!=7||a.model.get(48)!=26||a.model.get(42)!=71)throw new AssertionError("RX diferido");
            Bundle event=new Bundle();
            event.putString("R06","54 mandos sin RX, 48 knobs MIXER, destino estable y último banco RX OK");
            sendStatus(1,event);
        }finally{a.writable=false;a.model.reset();v.resetFollow();}
    }
    void touch(Surface v,int action,int x,int y){
        long t=SystemClock.uptimeMillis();
        MotionEvent e=MotionEvent.obtain(t,t,action,x,y,0);
        v.dispatchTouchEvent(e);
        e.recycle();
    }
    void tap(Surface v,int x,int y){
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(0,0,action,x,y,0);
            v.dispatchTouchEvent(e);e.recycle();
        }
    }
    void render(Surface v,Bitmap b,String name)throws Exception{
        v.draw(new Canvas(b));
        if(name!=null){
            File dir=v.getContext().getExternalFilesDir(null);
            if(dir==null)dir=v.getContext().getFilesDir();
            try(FileOutputStream file=new FileOutputStream(new File(dir,name+".png"))){
                b.compress(Bitmap.CompressFormat.PNG,100,file);
            }
        }
    }
    void pads07(MainActivity a,Bitmap b)throws Exception{
        Surface v=a.desk;
        PadGate real=a.pads;
        java.util.List<byte[]> out=new java.util.ArrayList<>();
        a.state("Dúplex",true,true);
        a.pads=new PadGate(out::add);
        try{
            byte[] frame=new byte[139];
            frame[0]=-16;frame[1]=82;frame[4]=42;frame[5]=3;frame[138]=-9;
            frame[25]=2;
            frame[112]=61;frame[113]=2;frame[116]=115;frame[117]=5;
            for(int i=0;i<66;i++)frame[26+i]=(byte)a.model.cc(i);
            for(int i=0;i<4;i++){
                frame[11+i]=(byte)(i%3);
                frame[15+i]=49;
                frame[92+i]=(byte)(60+i);
                a.link.files[i]="TEST"+i+".WAV";
            }
            a.link.firmware="1.20";
            a.loaded(new Snapshot(frame));
            for(int page=0;page<3;page++){
                if(page==2)v.show(1);else v.page(page);
                render(v,b,null);
                for(int i=0;i<4;i++){
                    int x=page==0?Hardware.PAD_X+Hardware.PAD_W/2:page==1?993+53*i:154+289*i;
                    int y=page==0?Hardware.PAD_Y+Hardware.PAD_H/2+Hardware.PAD_STEP*i:page==1?592:186;
                    touch(v,0,x,y);
                    if(!a.pads.down(i)||out.size()!=1||!java.util.Arrays.equals(out.get(0),
                        new byte[]{(byte)0x92,(byte)(60+i),100}))throw new AssertionError("on "+page+"/"+i);
                    touch(v,2,100,551);
                    if(out.size()!=1||!a.pads.down(i))throw new AssertionError("move");
                    touch(v,i==3?3:1,100,551);
                    if(a.pads.busy()||out.size()!=2||!java.util.Arrays.equals(out.get(1),
                        new byte[]{(byte)0x82,(byte)(60+i),0}))throw new AssertionError("off "+page+"/"+i);
                    out.clear();
                }
            }
            a.note(3,60,90);
            a.note(3,61,0);
            touch(v,0,735,191);render(v,b,"pads07");
            if(!a.pads.last(0).equals("RX ON")||!a.pads.last(1).equals("RX OFF")||!a.pads.down(2))
                throw new AssertionError("feedback");
            a.scene(3,1);touch(v,1,735,191);
            if(a.pads.busy()||out.size()!=2||out.get(1)[0]!=(byte)0x82)throw new AssertionError("scene off");
            out.clear();
            a.loaded(new Snapshot(frame));
            v.page(0);render(v,b,"panel07");
            tap(v,935,340);tap(v,1134,497);tap(v,1134,525);
            for(int i=0;i<4;i++)tap(v,837+i*99,Hardware.KNOB_Y);
            if(!out.isEmpty()||a.link.busy()||a.model.rxCount()!=0)throw new AssertionError("TX físico");
            a.tapTime.tap(1000);a.tapTime.tap(1500);
            v.show(0);render(v,b,"tap07");
            Bundle result=new Bundle();
            result.putString("R07","P1–P4 · 3 vistas · ON al tocar, OFF al soltar/cancelar, RX sin eco, escena, TAP y físicos OK");
            sendStatus(1,result);
        }finally{
            a.pads=real;
            a.state("Sin L6",false,false);
        }
    }
    void check(MainActivity a)throws Exception{
        if(a.connected||a.opening)throw new AssertionError("USB conectado");
        Surface v=a.desk;
        v.setPadding(0,0,0,0);
        v.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY));
        v.layout(0,0,1200,720);
        if(!v.following)v.switchFollow();
        Bitmap b=Bitmap.createBitmap(1200,720,Bitmap.Config.ARGB_8888);
        pads07(a,b);
        sceneCheck(a,b);
        unknown(a,b);
        v.select(8);v.section=0;v.page(1);render(v,b,null);
        if(a.model.get(48)!=-1||b.getPixel(54,489)==Surface.TEXT)throw new AssertionError("estado inicial");
        new L6.Decoder().feed(new byte[]{-80,83,117,93,127},0,5,a::cc);
        // Deterministic simulated CC for inspecting the rings, never bundled in the app.
        for(int i=0;i<66;i++)if(i!=48&&i!=54)
            a.cc(1,a.model.cc(i),i<54?(i*31+29)%128:i==64?80:i==65?127:0);
        if(Studio.effect(a.model.get(64))!=3||a.model.get(65)!=127)throw new AssertionError("FX/COMP");
        render(v,b,"mixer117");
        if(b.getPixel(54,489)!=Surface.TEXT||b.getPixel(34,640)!=Surface.RED)throw new AssertionError("fader "+Integer.toHexString(b.getPixel(54,489))+" mute "+Integer.toHexString(b.getPixel(34,640))+" value "+a.model.get(48));
        tap(v,225,30);render(v,b,"hardware");
        if(v.page!=0||a.model.get(48)!=117)throw new AssertionError("hardware");

        for(int k=0;k<9;k++){
            a.cc(1,a.model.cc(6*k+5),32+k);
            render(v,b,k==4?"aux1":null);
            if(b.getPixel(Hardware.BANK_X+8,Hardware.BANK_Y+Hardware.BANK_STEP*k+8)!=Hardware.ACTIVE)throw new AssertionError("led "+k);
            for(int j=0;j<9;j++)if(v.keys[j].isChecked()!=(j==k))throw new AssertionError("rx key "+k);
            if(v.bank!=k||a.model.get(48)!=117)throw new AssertionError("selector "+k);
        }
        tap(v,Hardware.FOLLOW_X+50,Hardware.FOLLOW_Y+15);render(v,b,null);
        a.cc(1,1,80);
        if(v.following||v.bank!=8||a.model.get(0)!=80)throw new AssertionError("follow off");
        tap(v,Hardware.FOLLOW_X+50,Hardware.FOLLOW_Y+15);render(v,b,null);
        a.cc(2,1,55);a.cc(1,119,127);
        if(v.bank!=8)throw new AssertionError("false selector");
        tap(v,80,454);render(v,b,null);
        if(v.bank!=7)throw new AssertionError("pan");
        tap(v,80,424);render(v,b,null);
        if(v.bank!=8)throw new AssertionError("level");
        tap(v,550,30);render(v,b,"editor");
        if(v.page!=2)throw new AssertionError("editor");
        for(int i=0;i<6;i++){
            tap(v,70+i*151,96);render(v,b,i==3?"mapa":null);
            if(v.section!=i)throw new AssertionError("tab "+i);
        }
        tap(v,400,30);render(v,b,null);
        if(v.page!=1||a.model.get(48)!=117||a.model.running())throw new AssertionError("mixer");
        // Main thread only, release all requests before the MIDI timer can run.
        a.writable=true;
        try{
            tap(v,42,644);
            if(a.model.get(54)!=0||!a.model.requested(54))throw new AssertionError("mute");
            tap(v,42,644);
            if(a.model.get(54)!=127)throw new AssertionError("mute doble");
            tap(v,435,580);tap(v,754,580);
            if(a.model.get(60)!=127||a.model.get(62)!=127)throw new AssertionError("mono/usb");
            tap(v,22,134);tap(v,22,134);
            if(a.model.get(0)!=64)throw new AssertionError("nominal");
            touch(v,0,22,134);touch(v,2,22,94);
            if(a.model.get(0)!=90)throw new AssertionError("arrastre");
            touch(v,1,22,54);
            if(a.model.get(0)!=116)throw new AssertionError("soltar");
            touch(v,0,48,550);touch(v,1,48,483);
            if(a.model.get(48)!=127)throw new AssertionError("fader");
            render(v,b,"solicitud");
            v.page(0);v.select(4);render(v,b,null);
            tap(v,74,Hardware.KNOB_Y);tap(v,74,Hardware.KNOB_Y);
            if(a.model.get(24)!=0)throw new AssertionError("aux nominal");
            touch(v,0,74,Hardware.KNOB_Y);touch(v,3,74,Hardware.KNOB_Y);touch(v,1,74,Hardware.KNOB_Y-60);
            if(a.model.get(24)!=0)throw new AssertionError("cancelar");
            v.show(3);render(v,b,null);
            tap(v,206,570);tap(v,115,633);
            if(a.model.get(54)!=0||a.model.get(60)!=0)throw new AssertionError("editor");
        }finally{a.writable=false;a.model.abandon();}
        v.page(1);
        a.state("Sin L6",false,false);
        if(a.model.get(48)!=-1||a.awaiting())throw new AssertionError("disconnect");
        a.state("RX",true,false);
        if(a.awaiting())throw new AssertionError("RX only");
        a.state("Dúplex",true,true);
        if(!a.awaiting())throw new AssertionError("auto read");
        a.state("Sin L6",false,false);
        v.section=0;
        a.prefs.edit().putInt("section",0).apply();
    }
}
