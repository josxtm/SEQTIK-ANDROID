package studio.l6;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.InputType;
import android.widget.*;
import java.util.*;

public final class MainActivity extends Activity implements MidiEngine.Events,EditorLink.Host {
    private MidiEngine engine;
    Studio model;
    EditorLink link;
    Surface desk;
    SharedPreferences prefs;
    boolean connected,writable,opening,paused,started;
    int session;
    String status="Sin USB",editor="Sin lectura";
    final Deque<String> lines=new ArrayDeque<>();
    final Handler timer=new Handler(Looper.getMainLooper());
    static long now(){return SystemClock.uptimeMillis();}
    private final Runnable tick=new Runnable(){
        public void run(){
            long t=now();
            if(writable){
                model.tick(t);
                link.tick(t);
            }
            if(started)timer.postDelayed(this,model.running()?13:25);
        }
    };
    public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("studio",MODE_PRIVATE);
        engine=new MidiEngine(this,this);
        model=new Studio(bytes->{engine.send(bytes);desk.invalidate();});
        link=new EditorLink(this);
        desk=new Surface(this);
        setContentView(desk);
        desk.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
    }
    public void onStart(){super.onStart();started=true;engine.start();timer.post(tick);}
    public void onStop(){
        started=false;timer.removeCallbacksAndMessages(null);engine.stop();super.onStop();
    }
    public void onPause(){
        model.stop();
        for(Runnable release:new ArrayList<>(held.values()))release.run();
        super.onPause();
    }
    public void log(String line){
        lines.addFirst(android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"  "+line);
        if(lines.size()>160)lines.removeLast();
    }
    void notice(String line){Toast.makeText(this,line,Toast.LENGTH_SHORT).show();log(line);}
    public void state(String label,boolean open,boolean write){
        session++;
        held.clear();
        connected=open;writable=write;opening=label.equals("Abriendo…");
        model.reset();link.cancel();Arrays.fill(link.files,null);
        editor="Sin lectura";
        status=open?(write?"USB  1  ⇄  1":"Solo RX 1"):label;
        log(label);desk.invalidate();
    }
    public void cc(int ch,int id,int v){
        model.receive(ch,id,v);
        log("RX CH"+ch+" CC"+id+" = "+v);desk.invalidate();
    }
    public void scene(int ch,int number){
        if(ch==model.channel&&number<=2)clearScene();
    }
    void clearScene(){
        model.forget();link.cancel();engine.closeEditor();
        Arrays.fill(link.files,null);
        editor="Escena · releer";desk.invalidate();
    }
    private void connect(MidiEngine.Endpoint rx,boolean tx){
        if(!started||connected||opening)return;
        for(MidiEngine.Endpoint p:engine.ports())
            if(p.device.getId()==rx.device.getId()&&p.tx&&p.index==1){
                paused=false;
                engine.open(rx,tx?p:null);
                return;
            }
        notice("USB cambió · actualizar");
    }
    public void refresh(){
        if(!started||opening||connected||paused)return;
        List<MidiEngine.Endpoint> options=MidiEngine.candidates(engine.ports());
        if(options.size()==1)connect(options.get(0),prefs.getBoolean("tx",true));
        else {status=options.isEmpty()?"Sin L6":"Elegir L6";desk.invalidate();}
    }
    void usb(){
        List<MidiEngine.Endpoint> ports=engine.ports();
        List<MidiEngine.Endpoint> options=MidiEngine.candidates(ports);
        ArrayList<String> labels=new ArrayList<>();
        for(MidiEngine.Endpoint p:ports)log(p.label+" · "+new String[]{"DIN","CONTROL","EDITOR","?"}[Math.min(3,p.index)]);
        for(MidiEngine.Endpoint p:options){
            labels.add(p.label+"  / TX IN 1");
            labels.add(p.label+"  / Solo RX");
        }
        labels.add("Explorar USB · automático");
        labels.add("Desconectar");
        new AlertDialog.Builder(this).setTitle("USB MIDI   ·   0 DIN   /   1 Mezcla   /   2 Editor")
            .setItems(labels.toArray(new String[0]),(d,n)->{
                for(Runnable release:new ArrayList<>(held.values()))release.run();
                paused=true;engine.close("Desconectado");
                if(n<options.size()*2){
                    prefs.edit().putBoolean("tx",n%2==0).apply();
                    connect(options.get(n/2),n%2==0);
                }else if(n==options.size()*2){paused=false;refresh();}
            }).show();
    }
    void console(){
        TextView t=new TextView(this);
        t.setTextIsSelectable(true);t.setTextSize(15);t.setPadding(24,16,24,16);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setText(android.text.TextUtils.join("\n",lines));
        ScrollView scroll=new ScrollView(this);scroll.addView(t);
        new AlertDialog.Builder(this).setTitle("MIDI   /   "+status).setView(scroll)
          .setPositiveButton("Cerrar",null).setNeutralButton("Limpiar",(d,n)->lines.clear())
          .setNegativeButton("Banco SIM",(d,n)->{
              Studio test=new Studio(b->log("SIM TX "+L6.hex(b,0,b.length)));
              new L6.Decoder().feed(new byte[]{-80,83,117,93,127},0,5,test::receive);
              log("SIM RX · LEVEL "+test.get(48)+" MUTE "+test.get(54));console();
          }).show();
    }
    boolean ready(){
        if(link.busy()){notice("Espera a que termine la sesión de editor");return false;}
        if(!writable)notice("Selecciona la L6 con TX en USB");
        return writable;
    }
    void confirm(String message,Runnable task){
        int key=session;
        new AlertDialog.Builder(this).setMessage(message).setNegativeButton("Cancelar",null)
           .setPositiveButton("Confirmar",(d,n)->{if(session==key&&started&&ready())task.run();}).show();
    }
    void recall(int n){
        if(ready())confirm("¿Cargar escena "+(char)('A'+n)+"? Se perderán ajustes de mezcla sin guardar.",()->{
            engine.send(new byte[]{(byte)(191+model.channel),(byte)n});
            clearScene();
        });
    }
    private final Map<Integer,Runnable> held=new HashMap<>();
    void pad(int n){
        if(!ready())return;
        Snapshot s=model.snapshot;
        if(s==null||s.at(91+n)!=0){notice("Lee el editor y verifica la nota asignada");return;}
        int key=session,ch=model.channel,note=s.at(87+n);
        if(held.containsKey(note))return;
        Runnable release=new Runnable(){
            public void run(){
                if(key==session&&held.get(note)==this){
                    held.remove(note);
                    engine.send(new byte[]{(byte)(127+ch),(byte)note,0});
                }
            }
        };
        held.put(note,release);
        engine.send(new byte[]{(byte)(143+ch),(byte)note,100});
        timer.postDelayed(release,180);
    }
    void read(){
        if(ready())confirm("Cierra otros editores. ¿Leer configuración por el puerto 2?",()->request(-1,0));
    }
    void request(int index,int value){
        if(link.busy()){notice("Editor ocupado");return;}
        if(!held.isEmpty()){notice("Espera al final del pad");return;}
        if(!engine.editor()){notice("Editor USB 2 no disponible");return;}
        editor="Consultando…";desk.invalidate();
        model.stop();
        link.start(now(),model.snapshot,index,value);
    }
    void edit(String name,int i){
        Snapshot s=model.snapshot;
        if(s==null){read();return;}
        int key=session,max=Snapshot.limit(i);
        EditText input=new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(""+s.at(i));input.selectAll();
        new AlertDialog.Builder(this).setTitle(name+"   ·   0–"+max).setView(input)
           .setNegativeButton("Cancelar",null).setPositiveButton("Revisar",(d,n)->{
               try{
                   int v=Integer.parseInt(input.getText().toString());
                   if(v>max||v<0)throw new NumberFormatException();
                   if(key!=session||model.snapshot!=s)return;
                   confirm(name+"   "+s.at(i)+" → "+v+"\n¿Escribir únicamente este ajuste en L6 1.20?",
                       ()->{if(s==model.snapshot)request(i,v);});
               }catch(NumberFormatException e){notice("Valor fuera de rango");}
           }).show();
    }
    public void frame(byte[] bytes){link.accept(bytes,now());}
    public void transmit(byte[] bytes){engine.sysex(bytes);}
    public void loaded(Snapshot s){model.load(s);desk.invalidate();}
    public void finish(String msg){engine.closeEditor();editor=msg;log(msg);desk.invalidate();}
}
