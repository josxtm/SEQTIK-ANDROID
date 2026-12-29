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
    PadGate pads;
    final TapTime tapTime=new TapTime();
    EditorLink link;
    Surface desk;
    SharedPreferences prefs;
    boolean connected,writable,opening,paused,started;
    int session,sceneNumber=-1;
    boolean sceneRx,stale;
    private long localSceneAt;
    int ccEvents;
    boolean discrepancy(){
        return !stale&&model.snapshot!=null&&model.snapshot.midiControl()==0&&ccEvents>0;
    }
    private String serial="",candidateSerial="";
    private final AutoRead auto=new AutoRead();
    boolean awaiting(){return auto.pending()||link.busy()&&!link.readingFiles();}
    private void saveHistory(){
        if(!connected||serial.isEmpty()||model.snapshot==null)return;
        SharedPreferences.Editor e=prefs.edit();
        e.putString("unit",serial).putString("profile",model.profile());
        for(int i=0;i<66;i++)e.putInt("rx"+i,model.confirmed(i));
        e.apply();
    }
    private void restoreHistory(){
        if(serial.isEmpty()||!serial.equals(prefs.getString("unit",""))||
           !model.profile().equals(prefs.getString("profile","")))return;
        for(int i=0;i<66;i++)model.remember(i,prefs.getInt("rx"+i,-1));
    }
    String status="Sin USB",editor="Sin lectura";
    final Deque<String> lines=new ArrayDeque<>();
    final Handler timer=new Handler(Looper.getMainLooper());
    static long now(){return SystemClock.uptimeMillis();}
    private final Runnable tick=new Runnable(){
        public void run(){
            long t=now();
            if(writable){
                if(auto.take(t,link.busy()))request(-1,0);
                if(!awaiting())model.tick(t);
                link.tick(t);
            }
            if(started)timer.postDelayed(this,model.running()?13:25);
        }
    };
    public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("studio",MODE_PRIVATE);
        engine=new MidiEngine(this,this);
        model=new Studio(bytes->{desk.follow.outgoing(bytes,now());engine.send(bytes);desk.invalidate();});
        pads=new PadGate(engine::send);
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
    public void onBackPressed(){
        if(desk.pad!=null)desk.closePad();
        else super.onBackPressed();
    }
    public void onPause(){
        desk.cancelGesture();
        desk.closePad();
        desk.flushFollow();
        model.abandon();
        pads.releaseAll(now());
        super.onPause();
    }
    public void log(String line){
        lines.addFirst(android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"  "+line);
        if(lines.size()>160)lines.removeLast();
    }
    void notice(String line){Toast.makeText(this,line,Toast.LENGTH_SHORT).show();log(line);}
    public void state(String label,boolean open,boolean write){
        saveHistory();
        serial=open?candidateSerial:"";
        auto.arm(now(),open&&write);
        sceneNumber=-1;sceneRx=false;ccEvents=0;stale=false;
        session++;
        pads.reset();
        connected=open;writable=write;opening=label.equals("Abriendo…");
        model.reset();desk.resetFollow();link.cancel();Arrays.fill(link.files,null);
        editor=auto.pending()?"USB 2 · iniciando":open?"RX · sin consulta":"Sin lectura";
        status=open?(write?"USB  1  ⇄  1":"Solo RX 1"):label;
        log(label);desk.invalidate();
    }
    public void cc(int ch,int id,int v){
        ccEvents++;
        model.receive(ch,id,v);
        if(desk.following)desk.followSlot(desk.follow.receive(ch,id,v,now(),awaiting()&&!link.writing()));
        log("RX CH"+ch+" CC"+id+" = "+v);desk.invalidate();
    }
    public void scene(int ch,int number){
        if(ch!=model.channel||number<0||number>2)return;
        // A prompt matching PC after local recall must not discard the first new CC twice.
        if(number==sceneNumber&&!sceneRx&&now()-localSceneAt<=600){
            sceneRx=true;log("Eco de escena RX "+(char)(65+number));desk.invalidate();return;
        }
        clearScene(number,true);
    }
    void clearScene(int number,boolean received){
        pads.releaseAll(now());
        sceneNumber=number;sceneRx=received;ccEvents=0;stale=false;
        if(!received)localSceneAt=now();
        log("Escena "+(char)('A'+number)+(received?" RX":" TX"));
        session++;
        prefs.edit().remove("profile").apply();
        pads.reset();model.scene();desk.resetFollow();link.cancel();engine.closeEditor();
        Arrays.fill(link.files,null);
        auto.arm(now(),writable);
        editor=writable?"Escena · leyendo":"Escena · solo RX";desk.invalidate();
    }
    private void connect(MidiEngine.Endpoint rx,boolean tx){
        if(!started||connected||opening)return;
        for(MidiEngine.Endpoint p:engine.ports())
            if(p.device.getId()==rx.device.getId()&&p.tx&&p.index==1){
                candidateSerial=p.device.getProperties().getString(android.media.midi.MidiDeviceInfo.PROPERTY_SERIAL_NUMBER,"").trim();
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
                pads.releaseAll(now());
                paused=true;engine.close("Desconectado");
                if(n<options.size()*2){
                    prefs.edit().putBoolean("tx",n%2==0).apply();
                    connect(options.get(n/2),n%2==0);
                }else if(n==options.size()*2){paused=false;refresh();}
            }).show();
    }
    void monitorBanks(){
        if(!connected||link.busy()||awaiting()||model.running()){
            notice("Conecta la L6, espera al editor y detén los LFO");
            return;
        }
        final int key=session;
        TextView trace=new TextView(this);
        trace.setTextIsSelectable(true);
        trace.setTypeface(android.graphics.Typeface.MONOSPACE);
        trace.setPadding(24,16,24,16);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(trace);
        AlertDialog window=new AlertDialog.Builder(this).setTitle("Selectores · escucha USB")
            .setView(scroll).setPositiveButton("Cerrar",null).create();
        Deque<String> packets=new ArrayDeque<>();
        int[] counts=new int[3];
        long start=now();
        L6.Decoder decoded=new L6.Decoder();
        int[] seen=new int[9];
        boolean both=engine.monitor((port,data)->{
            if(key!=session)return;
            counts[port]++;
            String line=(now()-start)+" ms  USB "+port+"  "+L6.hex(data,0,data.length);
            packets.addFirst(line);
            if(packets.size()>64)packets.removeLast();
            if(port==2)log(line);
            if(port==1)decoded.feed(data,0,data.length,(ch,cc,v)->{
                if(ch!=model.channel)return;
                for(int i=0;i<54;i++)if(model.cc(i)==cc){
                    seen[i/6]++;
                    packets.addFirst("CC"+cc+" · "+Studio.name(i)+" = "+v);
                    if(packets.size()>64)packets.removeLast();
                }
            });
        });
        Runnable refresh=new Runnable(){
            public void run(){
                if(!window.isShowing())return;
                if(key!=session){window.dismiss();return;}
                StringBuilder banks=new StringBuilder();
                for(int i=0;i<9;i++)banks.append(Studio.BANK[i]).append(" ").append(seen[i]).append(i==3?"\n":"  ");
                trace.setText(banks+"\nPulsa un banco sin girar. Espera 2 s y gira un paso.\n"+
                    "USB 1: "+counts[1]+"   USB 2: "+(both?""+counts[2]:"no disponible")+
                    "   ·   Últimos paquetes RX\n"+android.text.TextUtils.join("\n",packets));
                timer.postDelayed(this,200);
            }
        };
        window.setOnDismissListener(d->{timer.removeCallbacks(refresh);engine.stopMonitor();});
        window.show();
        refresh.run();
    }
    void console(){
        TextView t=new TextView(this);
        t.setTextIsSelectable(true);t.setTextSize(15);t.setPadding(24,16,24,16);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setText(android.text.TextUtils.join("\n",lines));
        ScrollView scroll=new ScrollView(this);scroll.addView(t);
        LinearLayout body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        Button capture=new Button(this);
        capture.setText("Selectores · escuchar USB 1 y 2");
        body.addView(capture);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        AlertDialog console=new AlertDialog.Builder(this).setTitle("MIDI   /   "+status).setView(body)
          .setPositiveButton("Cerrar",null).setNeutralButton("Limpiar",(d,n)->lines.clear())
          .setNegativeButton("Banco SIM",(d,n)->{
              Studio test=new Studio(b->log("SIM TX "+L6.hex(b,0,b.length)));
              new L6.Decoder().feed(new byte[]{-80,83,117,93,127},0,5,test::receive);
              log("SIM RX · LEVEL "+test.get(48)+" MUTE "+test.get(54));console();
          }).show();
        capture.setOnClickListener(v->{console.dismiss();monitorBanks();});
    }
    boolean ready(){
        if(awaiting()){notice("Sincronizando USB 2");return false;}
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
            if(connected)clearScene(n,false);
        });
    }
    String padBlock(int i){
        if(stale||awaiting())return "Leer USB 2";
        String block=PadGate.blocked(model.snapshot,i,link.files[i]);
        return block.isEmpty()&&!writable?"Sin TX":block;
    }
    void pressPad(int i,int pointer){
        String reason=padBlock(i);
        if(!reason.isEmpty()){notice("P"+(i+1)+" · "+reason);return;}
        if(pads.press(model.snapshot,i,pointer,link.files[i],now()))desk.invalidate();
    }
    public void note(int ch,int n,int velocity){
        int i=pads.receive(model.snapshot,ch,n,velocity,now());
        log("RX NOTE CH"+ch+" N"+n+" V"+velocity+(i<0?"":" P"+(i+1)));
        if(i>=0)desk.invalidate();
    }
    void applyTap(int index){
        Snapshot s=model.snapshot;
        int ms=tapTime.ms();
        if(ms<10||s==null||stale||!ready())return;
        if(ms==s.at(index)){notice("Tiempo sin cambios");return;}
        confirm((index==107?"Delay":"Echo")+" · "+s.at(index)+" → "+ms+" ms. ¿Aplicar a la L6?",()->{
            if(s==model.snapshot&&!stale)request(index,ms);
        });
    }
    void read(){
        if(ready()){auto.cancel();request(-1,0);}
    }
    void request(int index,int value){
        if(link.busy()){notice("Editor ocupado");return;}
        if(pads.busy()){notice("Espera al final del pad");return;}
        stale=model.snapshot!=null;
        if(!engine.editor()){finish("USB 2 ocupado");return;}
        desk.cancelGesture();
        desk.closePad();
        desk.flushFollow();
        editor="Consultando…";desk.invalidate();
        model.abandon();
        link.start(now(),model.snapshot,index,value);
    }
    void choose(int id){
        if(!ready())return;
        if(model.cc(id)<1){notice("CC sin asignación única");return;}
        if(model.flip(id)){desk.invalidate();return;}
        int key=session;
        String[] options=id==64?Studio.FX:new String[]{"OFF  ·  0","ON  ·  127"};
        new AlertDialog.Builder(this).setTitle(Studio.name(id)+"   /   CC "+model.cc(id))
            .setItems(options,(d,n)->{
                if(key==session&&ready())model.set(id,id==64?Studio.TYPES[n]:n*127);
            }).setNegativeButton("Cancelar",null).show();
    }
    void edit(String name,int i,String... choices){
        if(!ready())return;
        Snapshot s=model.snapshot;
        if(s==null||stale){read();return;}
        int key=session,max=Snapshot.limit(i);
        if(choices.length>0){
            new AlertDialog.Builder(this).setTitle(name)
                .setSingleChoiceItems(choices,s.at(i),(d,n)->{
                    d.dismiss();
                    if(session==key&&model.snapshot==s&&n!=s.at(i))
                        confirm(name+" → "+choices[n]+" · ¿Aplicar a L6?",()->{
                            if(model.snapshot==s)request(i,n);
                        });
                }).setNegativeButton("Cancelar",null).show();
            return;
        }
        EditText input=new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        boolean note=i>=87&&i<=90,unmapped=note&&s.at(i+4)!=0;
        int min=i==107||i==111?10:0;
        if(!unmapped){input.setText(""+s.at(i));input.selectAll();}
        else input.setHint("Sin nota");
        new AlertDialog.Builder(this).setTitle(name+"   ·   "+min+"–"+max).setView(input)
           .setNegativeButton("Cancelar",null).setPositiveButton("Revisar",(d,n)->{
               try{
                   int v=Integer.parseInt(input.getText().toString());
                   if(v>max||v<min)throw new NumberFormatException();
                   if(note&&s.conflict(i-87,v)){notice("Nota ocupada por otro pad");return;}
                   if(key!=session||model.snapshot!=s)return;
                   confirm(name+"   "+(unmapped?"Sin nota":s.at(i))+" → "+v+"\n¿Escribir únicamente este ajuste en L6 1.20?",
                       ()->{if(s==model.snapshot)request(i,v);});
               }catch(NumberFormatException e){notice("Valor fuera de rango");}
           }).show();
    }
    public void frame(byte[] bytes){link.accept(bytes,now());}
    public void transmit(byte[] bytes){
        // Preflight data becomes historical on a write until a valid 2A readback.
        if(link.writing()&&bytes.length>6&&bytes[4]==49&&bytes[5]!=11)stale=true;
        engine.sysex(bytes);
    }
    public void loaded(Snapshot s){
        auto.cancel();
        boolean first=model.snapshot==null;
        pads.reset();
        model.load(s);
        stale=false;
        log("SysEx 2A · Control MIDI "+s.midiLabel()+" · offset 4 = "+s.at(4)+" · RX CC "+ccEvents);
        desk.followSlot(desk.follow.resolve());
        if(first)restoreHistory();
        editor="Mapa OK · FW "+link.firmware;
        log(editor+" · CH "+model.channel);
        desk.invalidate();
    }
    public void finish(String msg){
        engine.closeEditor();
        if(!auto.pending())desk.followSlot(desk.follow.resolve());
        editor=auto.pending()?"USB 2 · reintento":msg;
        log(msg);desk.invalidate();
    }
}
