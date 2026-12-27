// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.nativeprobe;
import android.app.*;
import android.content.res.*;
import android.graphics.*;

import android.os.*;
import android.view.*;
import android.util.SparseIntArray;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;

public final class Pilot extends Activity {
    static final int PAPER=0xfff0f3f5, RED=0xffff5156, DIM=0xffb3bec9, GREEN=0xff64e6ac;
    Bus bus;
    TextView status,velocity;
    final TextView[] metrics=new TextView[8];
    Button power;
    LinearLayout controls;
    Keys keys;
    int engine,preset,base=60;
    volatile int vel=90;
    final List<JSONObject> engines=new ArrayList<>();
    final List<JSONObject> presets=new ArrayList<>();
    int dp(int d){return (int)(d*getResources().getDisplayMetrics().density+.5);}
    TextView label(String name,int size,int color){
        TextView t=new TextView(this);t.setText(name);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(6),dp(4),dp(6),dp(4));return t;
    }
    Button button(String text,Runnable run){
        Button b=new Button(this);b.setText(text);b.setTextColor(PAPER);b.setTextSize(15);
        b.setBackgroundTintList(ColorStateList.valueOf(0xff303949));b.setOnClickListener(v->run.run());return b;
    }
    LinearLayout row(LinearLayout root){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);root.addView(l);return l;
    }
    void add(LinearLayout l,View v,float w){l.addView(v,new LinearLayout.LayoutParams(0,-2,w));}
    void load()throws Exception{
        try(InputStream in=getAssets().open("catalog.json")){
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1)data.write(buf,0,n);
            JSONArray a=new JSONObject(data.toString("UTF-8")).getJSONArray("engines");
            for(int i=0;i<a.length();i++){
                JSONObject e=a.getJSONObject(i);
                int id=e.getInt("engineId");
                if(id!=4&&id!=8&&id!=13)engines.add(e);
            }
        }
        if(engines.size()!=10)throw new IOException("Catálogo incompleto");
    }
    void populate(int i){
        var e=engines.get(i);engine=e.optInt("engineId");presets.clear();
        JSONArray a=e.optJSONArray("presets");
        for(int k=0;k<a.length();k++)if(a.optJSONObject(k).isNull("aliasOf"))presets.add(a.optJSONObject(k));
        preset=0;base=engine==10?36:60;
    }
    int id(){return engine*256+presets.get(preset).optInt("presetId");}
    Button family,sound;
    void change(){
        keys.reset();controls.removeAllViews();
        for(var e:engines)if(e.optInt("engineId")==engine)family.setText(e.optString("name")+" ▾");
        sound.setText(presets.get(preset).optString("name")+" ▾");
        if(bus!=null){status.setText("Preparando preset…");bus.select(id());}
    }
    void choose(boolean group){
        keys.reset();
        var list=group?engines:presets;
        String[] names=new String[list.size()];
        for(int i=0;i<names.length;i++)names[i]=list.get(i).optString("name");
        new AlertDialog.Builder(this).setTitle(group?"Motor · 10 disponibles":"Preset de fábrica")
            .setItems(names,(d,i)->{if(group)populate(i);else preset=i;change();}).show();
    }
    void setParams(String[] params){
        controls.removeAllViews();
        for(int k=0;k<8;k++){
            if(params[k]==null)continue;
            String[] fields=params[k].split(",",4);
            int min=Integer.parseInt(fields[0]),max=Integer.parseInt(fields[1]),value=Integer.parseInt(fields[2]),index=k;
            var col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
            TextView t=label(fields[3]+" "+value,14,PAPER);col.addView(t);
            SeekBar f=new SeekBar(this);f.setMax(max-min);f.setProgress(value-min);
            f.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar s){}
                public void onProgressChanged(SeekBar s,int v,boolean user){t.setText(fields[3]+" "+(min+v));}
                public void onStopTrackingTouch(SeekBar s){if(bus!=null)bus.send(-1-index,min+s.getProgress());}
            });
            col.addView(f,new LinearLayout.LayoutParams(-1,dp(43)));
            controls.addView(col,new LinearLayout.LayoutParams(dp(140),-2));
        }
    }
    void toggle(){
        if(bus!=null){halt();return;}
        if(!"T60_Pro_EEA".equalsIgnoreCase(Build.PRODUCT)||!android.os.Process.is64Bit()
            ||!"arm64-v8a".equals(Build.SUPPORTED_ABIS[0])){
            status.setText("Solo tablet T60 Pro de referencia · ARM64");return;
        }
        new AlertDialog.Builder(this).setTitle("Prueba local · Felucca 1.8.4")
            .setMessage("Baja el volumen antes de tocar. Usa la tablet autorizada sin sincronización. Puedes grabar la pantalla. Desactiva el micrófono para evitar que recoja el sonido del altavoz.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Activar",(d,w)->{
                if(bus!=null||isFinishing())return;
                resetMetrics();status.setText("Iniciando motor nativo…");power.setText("Detener");
                bus=new Bus(this,id());Bus.owner.execute(bus);
            }).show();
    }
    void halt(){
        if(bus!=null){bus.stop=true;power.setEnabled(false);status.setText("Deteniendo…");keys.reset();}
    }
    void stopped(){
        bus=null;power.setEnabled(true);power.setText("Activar");controls.removeAllViews();
        if(!Bus.terminal)status.setText("Salida detenida · última lectura");
    }
    @Override protected void onPause(){halt();super.onPause();}
    void octave(int d){keys.reset();base=Math.max(24,Math.min(96,base+d));keys.invalidate();}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        try{load();}catch(Exception e){setContentView(label("Fallo de catálogo",18,RED));return;}
        var root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff10151e);
        root.setOnApplyWindowInsetsListener((v,i)->{
            var a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left+dp(16),a.top+dp(10),a.right+dp(16),a.bottom+dp(12));return i;});
        LinearLayout h=row(root);
        add(h,label("SEQTIK  /  NATIVE SYNTH     R2",21,RED),3);
        add(h,button("ⓘ",this::details),.6f);power=button("Activar",this::toggle);
        power.setBackgroundTintList(ColorStateList.valueOf(0xffc42c39));add(h,power,1.3f);
        LinearLayout pick=row(root);
        family=button("",()->choose(true));sound=button("",()->choose(false));
        add(pick,family,1);add(pick,sound,1.6f);add(pick,button("Liberar",()->keys.reset()),1);
        status=label("Felucca 1.8.4 · 10 motores / 62 presets · activa la salida para tocar",16,GREEN);root.addView(status);
        HorizontalScrollView strip=new HorizontalScrollView(this);
        controls=new LinearLayout(this);strip.addView(controls);root.addView(strip,new LinearLayout.LayoutParams(-1,dp(80)));
        LinearLayout bar=row(root);
        add(bar,button("− Oct",()->octave(-12)),1);add(bar,button("+ Oct",()->octave(12)),1);
        velocity=label("Vel. 90",16,PAPER);add(bar,velocity,1);
        SeekBar speed=new SeekBar(this);speed.setMax(126);speed.setProgress(89);
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean u){vel=v+1;velocity.setText("Vel. "+vel);}
        });add(bar,speed,2);
        add(bar,button("Validar",()->{if(bus!=null&&bus.ready){keys.reset();bus.validate=true;}
            else status.setText("Activa la salida y espera a que el preset esté listo");}),1.5f);
        addMetrics(root);
        keys=new Keys();root.addView(keys,new LinearLayout.LayoutParams(-1,0,1));
        populate(0);change();setContentView(root);
    }
    void addMetrics(LinearLayout root){
        String[] names={"CPU del hilo","Memoria PSS","DSP p99","Underruns",
                        "Voces","Cola estimada","Pico","Rechazos"};
        for(int r=0;r<2;r++){
            LinearLayout band=row(root);
            band.setBackgroundColor(0xff192331);
            for(int i=4*r;i<4*r+4;i++){
                LinearLayout cell=new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                TextView title=label(names[i],14,DIM);
                metrics[i]=label("—",19,PAPER);
                metrics[i].setTypeface(Typeface.DEFAULT_BOLD);
                for(TextView t:new TextView[]{title,metrics[i]}){
                    t.setPadding(dp(3),dp(1),dp(3),dp(1));
                    t.setGravity(Gravity.CENTER);
                    t.setMaxLines(1);
                    t.setIncludeFontPadding(false);
                    t.setAutoSizeTextTypeUniformWithConfiguration(11,t==title?14:19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                    cell.addView(t,new LinearLayout.LayoutParams(-1,dp(t==title?20:26)));
                }
                add(band,cell,1);
            }
        }
        resetMetrics();
    }
    void resetMetrics(){
        for(TextView t:metrics){t.setText("—");t.setTextColor(PAPER);}
    }
    void showMetrics(double cpu,long pss,long p99,int underruns,int voices,double delay,float peak,int rejects){
        metrics[0].setText(String.format(Locale.ROOT,"%.1f %%",cpu));
        metrics[1].setText(pss<=0?"—":String.format(Locale.ROOT,"%.1f MiB",pss/1024.0));
        metrics[2].setText(String.format(Locale.ROOT,"%.3f ms",p99/1e6));
        metrics[2].setTextColor(p99*Bus.RATE>=Bus.N*1000000000L?RED:GREEN);
        metrics[3].setText(Integer.toString(underruns));
        metrics[3].setTextColor(underruns>0?RED:GREEN);
        metrics[4].setText(voices+" / 8");
        metrics[5].setText(delay<0?"—":String.format(Locale.ROOT,"%.1f ms",delay));
        metrics[6].setText(String.format(Locale.ROOT,"%.3f",peak));
        metrics[7].setText(Integer.toString(rejects));
        metrics[7].setTextColor(rejects>0?RED:PAPER);
    }
    void details(){
        new AlertDialog.Builder(this).setTitle("Piloto local · GPL-3.0-only").setMessage(
            "Felucca © 2026 Leo Kuroshita, Hügelton Instruments. Port experimental independiente. Licencias y avisos en assets/licenses.\n\n"+
            "Validar toca una nota con la velocidad actual, comprueba señal y liberación. Espera al final de las voces antes de editar. "+
            "Hasta 8 voces compartidas según preset. Desliza la fila de parámetros. La latencia de cola es una estimación, no mide el altavoz.\n\n"+
            "CPU media del hilo desde Activar. PSS del proceso. DSP p99 de los últimos 256 bloques, en rojo al alcanzar el tiempo de bloque (128 frames a 44 100 Hz, ≈ 2,902 ms). Underruns y rechazos acumulados desde Activar. Pico del último intervalo. Al detener se conserva la última lectura.").setPositiveButton("Cerrar",null).show();
    }
    final class Keys extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final SparseIntArray held=new SparseIntArray();
        final int[] white={0,2,4,5,7,9,11,12,14,16,17,19,21,23};
        Keys(){super(Pilot.this);setContentDescription("Teclado MIDI multitáctil");}
        void reset(){held.clear();if(bus!=null)bus.silence();invalidate();}
        int hit(float x,float y){
            float w=getWidth()/14f;
            if(x<0||y<0||x>=getWidth()||y>=getHeight())return -1;
            int k=Math.round(x/w);
            if(y<getHeight()*.6f&&k>0&&k<14&&white[k]-white[k-1]==2&&Math.abs(x/w-k)<.31f)return base+white[k]-1;
            return base+white[Math.min(13,(int)(x/w))];
        }
        void touch(int pointer,int pitch){
            int old=held.get(pointer,-1);if(old==pitch)return;
            held.delete(pointer);
            if(old>=0&&held.indexOfValue(old)<0&&bus!=null)bus.send(old,0);
            if(pitch>=0){
                if(held.indexOfValue(pitch)<0&&bus!=null)bus.send(pitch,vel);
                held.put(pointer,pitch);
            }
            invalidate();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_CANCEL){reset();return true;}
            if(bus==null||!bus.ready)return true;
            for(int i=0;i<e.getPointerCount();i++){
                boolean up=i==e.getActionIndex()&&(action==1||action==6);
                touch(e.getPointerId(i),up?-1:hit(e.getX(i),e.getY(i)));
            }
            return true;
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth()/14f,h=getHeight();
            for(int i=0;i<14;i++){
                int n=base+white[i];
                paint.setColor(held.indexOfValue(n)>=0?RED:PAPER);
                c.drawRoundRect(i*w+1,0,(i+1)*w-1,h,7,7,paint);
                if(i%7==0){paint.setColor(0xff273143);paint.setTextSize(Math.min(w*.45f,dp(17)));c.drawText("C"+(n/12-1),i*w+5,h-12,paint);}
            }
            for(int i=1;i<14;i++)if(white[i]-white[i-1]==2){
                paint.setColor(held.indexOfValue(base+white[i]-1)>=0?RED:0xff1e2631);
                c.drawRoundRect((i-.31f)*w,0,(i+.31f)*w,h*.6f,6,6,paint);
            }
        }
    }
}
