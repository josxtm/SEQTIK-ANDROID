package studio.l6;

import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.MotionEvent;
import java.io.*;

/** Runs against the installed target, on a dedicated emulator without USB devices. */
public final class GuiBench extends Instrumentation {
    private String result;
    public void onCreate(Bundle args){super.onCreate(args);start();}
    public void onStart(){
        try{
            MainActivity a=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            runOnMainSync(()->{
                try{check(a);result="PASS";}catch(Throwable t){result=t.toString();}
            });
        }catch(Throwable t){result=t.toString();}
        Bundle b=new Bundle();b.putString("result",result);
        finish("PASS".equals(result)?-1:0,b);
    }
    void tap(Surface v,int x,int y){
        for(int action:new int[]{0,1}){
            MotionEvent e=MotionEvent.obtain(0,0,action,x,y,0);
            v.onTouchEvent(e);e.recycle();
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
    void check(MainActivity a)throws Exception{
        if(a.connected||a.opening)throw new AssertionError("USB conectado");
        Surface v=a.desk;
        v.setPadding(0,0,0,0);v.layout(0,0,1200,720);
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
        tap(v,710,115);render(v,b,null);
        if(v.bank!=0)throw new AssertionError("high");
        for(int k=0;k<9;k++){
            tap(v,720,110+65*k);render(v,b,null);
            if(v.bank!=k||a.model.get(48)!=117)throw new AssertionError("selector "+k);
        }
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
        v.section=0;
        a.prefs.edit().putInt("section",0).apply();
    }
}
