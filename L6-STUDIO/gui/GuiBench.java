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
    // Synchronous dispatch on the UI thread with an isolated, memory-only MIDI sink.
    void interactions(MainActivity a,Bitmap b)throws Exception{
        Studio original=a.model;
        java.util.List<byte[]> out=new java.util.ArrayList<>();
        Studio m=new Studio(out::add);
        a.model=m;
        a.writable=true;
        try{
            Surface v=new Surface(a);
            v.measure(View.MeasureSpec.makeMeasureSpec(1200,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY));
            v.layout(0,0,1200,720);
            long time=0;
            for(int page=0;page<2;page++){
                v.page(page);
                for(int id=54;id<=65;id++){
                    if(id==64)continue;
                    int strip=id<60?id-54:id-58;
                    int x=page==0?74+108*strip:10+158*strip+(id<60?75:108);
                    int y=page==0?(id<60?441:374):(id<60?649:580);
                    if(id==65){x=page==0?1036:1074;y=page==0?484:386;}
                    m.receive(1,m.cc(id),0);
                    render(v,b,null);
                    for(int expected:new int[]{127,0}){
                        tap(v,x,y);
                        m.tick(time+=30);
                        if(out.size()!=1||out.remove(0)[1]!=m.cc(id)||m.get(id)!=expected||m.received(id))
                            throw new AssertionError("switch "+page+"/"+id);
                        render(v,b,null);
                        if(expected==127&&b.getPixel(x-31,y)!=(id<60?Surface.RED:Surface.GREEN))
                            throw new AssertionError("LED "+page+"/"+id);
                    }
                    m.receive(1,m.cc(id),127);
                }
                m.set(54,0);m.tick(time+=30);out.clear();
                render(v,b,page==0?"hardware04":"mixer04");
                for(int bank=0;bank<9;bank++){
                    if(page==0)v.select(bank);
                    for(int i=0;i<6;i++)m.receive(1,m.cc(bank*6+i),64);
                    render(v,b,null);
                    for(int i=0;i<6;i++){
                        int x=page==0?74+108*i:10+158*i+(bank==8?42:112);
                        int y=page==0?551:bank==8?550:134+46*bank;
                        for(int action:new int[]{0,2,1}){
                            MotionEvent e=MotionEvent.obtain(0,0,action,x,action==0?y:y-14,0);
                            v.dispatchTouchEvent(e);e.recycle();
                        }
                        m.tick(time+=30);
                        if(out.size()!=1||out.remove(0)[1]!=m.cc(bank*6+i)||m.get(bank*6+i)<=64)
                            throw new AssertionError("drag "+page+"/"+bank+"/"+i);
                    }
                }
                for(int fx=0;fx<5;fx++){
                    tap(v,page==0?935:1074,(page==0?323:146)+46*fx);
                    m.tick(time+=30);
                    if(out.size()!=1||out.remove(0)[1]!=117||m.get(64)!=Studio.TYPES[fx])
                        throw new AssertionError("FX "+page+"/"+fx);
                }
                Bundle status=new Bundle();
                status.putString("interaction",(page==0?"HARDWARE":"MIXER")+" 11 ON/OFF + LEDs, 54 drags, 5 FX OK");
                sendStatus(1,status);
            }
        }finally{a.writable=false;a.model=original;}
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
            if(b.getPixel(687,96+65*k)!=Surface.GREEN)throw new AssertionError("led "+k+" bank "+v.bank+" color "+Integer.toHexString(b.getPixel(687,96+65*k)));
            for(int j=0;j<9;j++)if(v.keys[j].isChecked()!=(j==k))throw new AssertionError("rx key "+k);
            if(v.bank!=k||a.model.get(48)!=117)throw new AssertionError("selector "+k);
        }
        tap(v,90,385);render(v,b,null);
        a.cc(1,1,80);
        if(v.following||v.bank!=8||a.model.get(0)!=80)throw new AssertionError("follow off");
        tap(v,90,385);render(v,b,null);
        a.cc(2,1,55);a.cc(1,119,127);
        if(v.bank!=8)throw new AssertionError("false selector");
        tap(v,80,300);render(v,b,null);
        if(v.bank!=7)throw new AssertionError("pan");
        tap(v,80,224);render(v,b,null);
        if(v.bank!=8)throw new AssertionError("level");
        tap(v,550,30);render(v,b,"editor");
        if(v.page!=2)throw new AssertionError("editor");
        for(int i=0;i<6;i++){
            tap(v,70+i*151,96);render(v,b,i==3?"mapa":null);
            if(v.section!=i)throw new AssertionError("tab "+i);
        }
        tap(v,400,30);render(v,b,null);
        if(v.page!=1||a.model.get(48)!=117||a.model.running())throw new AssertionError("mixer");
        a.state("Sin L6",false,false);
        if(a.model.get(48)!=-1||a.awaiting())throw new AssertionError("disconnect");
        a.state("RX",true,false);
        if(a.awaiting())throw new AssertionError("RX only");
        a.state("Dúplex",true,true);
        if(!a.awaiting())throw new AssertionError("auto read");
        a.state("Sin L6",false,false);
        interactions(a,b);
        v.section=0;
        a.prefs.edit().putInt("section",0).apply();
    }
}
