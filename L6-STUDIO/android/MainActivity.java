package studio.l6;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;
import static studio.l6.L6.Control.*;

public final class MainActivity extends Activity implements MidiEngine.Events {
    private MidiEngine engine;
    private LinearLayout root;
    private Spinner rx,tx,strip;
    private Button connect;
    private TextView status,monitor,feedback;
    private final ArrayList<View> controls=new ArrayList<>();
    private final ArrayDeque<String> history=new ArrayDeque<>();
    private final Map<Integer,Integer> observed=new HashMap<>();
    private boolean connected;
    private int pad;
    private static final int MINT=0xff62e3bd;

    private TextView label(String name,int size,int color){
        TextView t=new TextView(this);
        t.setText(name);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0,pad/2,0,pad/2);
        root.addView(t);
        return t;
    }
    private LinearLayout row(){
        LinearLayout l=new LinearLayout(this);
        root.addView(l);
        return l;
    }
    private Button button(LinearLayout row,String name,Runnable action){
        Button b=new Button(this);
        b.setText(name);
        b.setOnClickListener(v->action.run());
        row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
        return b;
    }
    private Spinner selector(){
        Spinner s=new Spinner(this);
        s.setMinimumHeight(3*pad);
        root.addView(s);
        return s;
    }
    private void choices(Spinner s,List<Object> list){
        ArrayAdapter<Object> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,list);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(0);
    }
    private MidiEngine.Endpoint selected(Spinner s){
        Object item=s.getSelectedItem();
        return item instanceof MidiEngine.Endpoint?(MidiEngine.Endpoint)item:null;
    }

    public void onCreate(Bundle b){
        super.onCreate(b);
        pad=Math.round(16*getResources().getDisplayMetrics().density);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xff10171f);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad,pad,pad,pad);
        scroll.addView(root);
        label("L6   STUDIO",27,0xffffffff).setTypeface(Typeface.DEFAULT_BOLD);
        label("USB MIDI    /    CANAL 1    /    0.1",13,MINT);
        status=label("Desconectado",16,0xffffffff);
        rx=selector(); tx=selector();
        LinearLayout actions=row();
        connect=button(actions,"Conectar",()->{
            if(connected){ engine.close("Desconectado"); refresh(); }
            else engine.open(selected(rx),selected(tx));
        });
        button(actions,"Explorar",()->{ engine.close("Desconectado"); refresh(); });
        label("MEZCLA    /    L6",14,MINT);
        strip=selector();
        choices(strip,Arrays.<Object>asList("Tira 1","Tira 2","Tira 3","Tira 4","Tira 5","Tira 6"));
        strip.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> v,View item,int pos,long id){ display(); }
            public void onNothingSelected(AdapterView<?> v){}
        });
        feedback=label("",15,0xffffffff);
        LinearLayout buttons=row();
        controls.add(button(buttons,"Mute · 127",()->send(MUTE,127)));
        controls.add(button(buttons,"Unmute · 0",()->send(MUTE,0)));
        slider(LEVEL,0);
        slider(PAN,64);
        label("Los deslizadores envían al soltar. RX muestra el último valor recibido.",13,0xffafbfce);
        label("REGISTRO MIDI    /    ÚLTIMAS 100 LÍNEAS",14,MINT);
        LinearLayout tools=row();
        button(tools,"Simular",this::simulate);
        button(tools,"Limpiar",()->{history.clear(); monitor.setText("");});
        monitor=label("",13,0xffc7d7e6);
        monitor.setTypeface(Typeface.MONOSPACE);
        monitor.setTextIsSelectable(true);
        engine=new MidiEngine(this,this);
        state("Desconectado",false,false);
        setContentView(scroll);
    }
    private void slider(L6.Control control,int value){
        TextView title=label(control+"   ·   "+value,15,0xffffffff);
        SeekBar bar=new SeekBar(this);
        bar.setMax(127);
        bar.setProgress(value);
        bar.setMinimumHeight(3*pad);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){ title.setText(control+"   ·   "+v); }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){ if(s.isEnabled()) send(control,s.getProgress()); }
        });
        controls.add(bar);
        root.addView(bar);
    }
    private void send(L6.Control control,int value){
        engine.send(control.message(strip.getSelectedItemPosition()+1,value));
    }
    private void simulate(){
        L6.Decoder decoder=new L6.Decoder();
        for(L6.Control c:values()){
            byte[] data=c.message(strip.getSelectedItemPosition()+1,c==MUTE?127:64);
            decoder.feed(data,0,3,(ch,id,val)->log("SIM "+L6.hex(data,0,3)+c+" CC"+id+" = "+val));
        }
    }
    public void onStart(){ super.onStart(); engine.start(); }
    public void onStop(){ engine.stop(); super.onStop(); }
    public void refresh(){
        List<Object> r=new ArrayList<>(), t=new ArrayList<>();
        r.add("RX · desactivado"); t.add("TX · desactivado");
        for(MidiEngine.Endpoint p:engine.ports()){
            (p.tx?t:r).add(p);
            log(p.label);
        }
        if(!connected){ choices(rx,r); choices(tx,t); }
        log("USB · RX "+(r.size()-1)+" / TX "+(t.size()-1));
    }
    public void state(String label,boolean open,boolean writable){
        connected=open;
        status.setText(label);
        connect.setText(open?"Cerrar":"Conectar");
        boolean idle=!open && !label.equals("Abriendo…");
        connect.setEnabled(open||idle);
        rx.setEnabled(idle); tx.setEnabled(idle);
        for(View v:controls) v.setEnabled(writable);
        observed.clear();
        display();
        log(label);
    }
    private void display(){
        int n=strip.getSelectedItemPosition()+1;
        if(n<1) return;
        String s="RX";
        for(L6.Control c:values()){
            Integer v=observed.get(c.cc(n));
            s+="   "+c+" "+(v==null?"—":v.toString());
        }
        feedback.setText(s);
    }
    public void cc(int ch,int id,int value){
        log("RX ch"+ch+" CC"+id+" = "+value);
        if(ch==1){ observed.put(id,value); display(); }
    }
    public void log(String line){
        history.addFirst(android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"  "+line);
        if(history.size()>100) history.removeLast();
        if(pending) return; pending=true;
        monitor.postDelayed(render,60);
    }
    private boolean pending;
    private final Runnable render=()->{pending=false; monitor.setText(android.text.TextUtils.join("\n",history));};
}
