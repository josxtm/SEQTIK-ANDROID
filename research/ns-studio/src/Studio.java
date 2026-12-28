// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.DocumentsContract;
import android.widget.*;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.*;
import static org.mwave.seqtik.soundlab.Plan.*;

public class Studio extends Activity {
    Plan project=initial();
    final LinkedHashMap<Integer,String> engines=new LinkedHashMap<>(),sounds=new LinkedHashMap<>();
    final Deque<String> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    Desk screen;
    Output output,last;
    int lane,tool=1,step=960,zoom=8,bar,index=-1,first;
    boolean loop,grid=true,snap=true,light,record,follow=true;
    boolean panelExpanded=true;
    final Map<Integer,LiveParams.Change> pendingParams=new HashMap<>();
    Output audition;
    String slot="Proyecto";
    Track track(){return project.tracks.get(lane);}
    interface Action{void run()throws Exception;}
    void safe(Action a){try{a.run();}catch(Exception e){msg(e.getMessage()==null?e.toString():e.getMessage());}screen.invalidate();}
    void msg(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        screen=new Desk(this);
        setContentView(screen);
        screen.post(()->{if(screen.getWindowInsetsController()!=null)screen.getWindowInsetsController().hide(android.view.WindowInsets.Type.systemBars());});
        safe(()->{
            JSONArray a=new JSONObject(new String(read(getAssets().open("catalog.json"),64000),"UTF-8")).getJSONArray("engines");
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);int id=o.getInt("engineId");
                engines.put(id,o.getString("name"));JSONArray p=o.getJSONArray("presets");
                for(int j=0;j<p.length();j++)sounds.put(id*256+p.getJSONObject(j).getInt("presetId"),p.getJSONObject(j).getString("name"));
            }
            req(engines.size()==10&&sounds.size()==62,"Catálogo incorrecto");
        });
    }
    boolean tablet(){return Build.PRODUCT.equalsIgnoreCase("T60_Pro_EEA")&&android.os.Process.is64Bit()&&Build.SUPPORTED_ABIS[0].equals("arm64-v8a");}
    void idle(){req(output==null,"Detén la reproducción antes de editar");}
    void remember()throws Exception{
        idle();undo.push(project.save());while(undo.size()>32)undo.removeLast();redo.clear();
    }
    void history(boolean back)throws Exception{
        idle();Deque<String> from=back?undo:redo,to=back?redo:undo;
        if(from.isEmpty())return;
        to.push(project.save());project=open(from.pop(),sounds.keySet());
        quiet();screen.roll.cancel();screen.roll.e.clear();
        lane=Math.min(lane,project.tracks.size()-1);first=lane/6*6;
        if(screen.roll.mode==Roll.DRUMS&&!screen.roll.drum())screen.roll.mode=Roll.PIANO;
    }
    void reset(Plan p){screen.roll.open(0);screen.roll.resetViews();screen.roll.e.clear();screen.roll.cursor=0;project=p;index=-1;first=lane=bar=0;last=null;record=false;}
    android.content.Context dialogContext(){
        int id=getResources().getIdentifier(light?"SeqtikDialogLight":"SeqtikDialogDark","style",getPackageName());
        return new android.view.ContextThemeWrapper(this,id!=0?id:(light?android.R.style.Theme_Material_Light_Dialog_Alert:android.R.style.Theme_Material_Dialog_Alert));
    }
    AlertDialog.Builder dialogBuilder(){return new AlertDialog.Builder(dialogContext());}
    void choose(String title,String[] names,java.util.function.IntConsumer action){
        dialogBuilder().setTitle(title).setItems(names,(d,i)->safe(()->action.accept(i))).show();
    }
    interface TextEdit{void apply(String text)throws Exception;}
    void edit(String title,String initial,TextEdit action){
        EditText text=new EditText(dialogContext());text.setSingleLine();text.setText(initial);text.selectAll();
        dialogBuilder().setTitle(title).setView(text).setNegativeButton("Cancelar",null)
            .setPositiveButton("Aceptar",(d,i)->safe(()->action.apply(text.getText().toString().trim()))).show();
    }
    void files(boolean save){
        idle();
        if(save)edit("Guardar proyecto local",slot,name->{
            req(name.matches("[\\p{L}0-9 _-]{1,48}"),"Nombre no válido");
            byte[] data=project.save().getBytes("UTF-8");req(data.length<=1048576,"Proyecto demasiado grande");
            AtomicFile f=new AtomicFile(new File(getFilesDir(),name+".seq"));
            FileOutputStream stream=f.startWrite();
            try{stream.write(data);f.finishWrite(stream);}catch(Exception e){f.failWrite(stream);throw e;}
            slot=name;msg("Guardado · "+slot);
        });
        else {
            String[] files=getFilesDir().list((dir,s)->s.endsWith(".seq"));
            req(files!=null&&files.length>0,"Sin proyectos guardados");
            choose("Abrir proyecto",files,i->safe(()->{
                Plan p=open(new String(new AtomicFile(new File(getFilesDir(),files[i])).readFully(),"UTF-8"),sounds.keySet());
                remember();reset(p);slot=files[i].substring(0,files[i].length()-4);
            }));
        }
    }
    void instrument(){
        idle();
        ArrayList<String> names=new ArrayList<>(engines.values());
        names.add("PCM · importar WAV local");names.add("Nombre de pista");names.add("Parámetros");
        choose(track().name+" · "+(track().pcm()?"PCM":sounds.get(track().id)),names.toArray(new String[0]),i->{
            if(i==10){
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY,true),7);
            }else if(i==11)edit("Nombre",track().name,n->{req(!n.isEmpty()&&n.length()<=18,"1–18 caracteres");remember();track().name=n;});
            else if(i==12)inspect(-1);
            else{
                int id=new ArrayList<>(engines.keySet()).get(i);
                List<Integer> ids=new ArrayList<>();
                for(int k:sounds.keySet())if(k>>8==id)ids.add(k);
                choose(names.get(i),ids.stream().map(sounds::get).toArray(String[]::new),j->safe(()->{
                    remember();quiet();track().id=ids.get(j);track().file="";screen.roll.e.clear();Arrays.fill(track().params,Track.DEFAULT);screen.roll.open(screen.roll.drum()?Roll.DRUMS:Roll.PIANO);
                }));
            }
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==7&&result==RESULT_OK&&data!=null)safe(()->{
            var uri=data.getData();
            req("content".equals(uri.getScheme())&&"com.android.externalstorage.documents".equals(uri.getAuthority())
                &&DocumentsContract.getDocumentId(uri).startsWith("primary:"),"Usa almacenamiento interno");
            byte[] b=read(getContentResolver().openInputStream(uri),8<<20);wav(b);String hash=sha(b);
            slider("Nota raíz",1,127,60,key->{
                req(key>0&&key<128,"Nota inválida");
                File f=new File(getFilesDir(),hash);
                if(!f.exists()){try(FileOutputStream s=new FileOutputStream(f)){s.write(b);}catch(Exception e){f.delete();throw e;}}
                remember();track().file=hash;track().root=key;screen.roll.open(Roll.PIANO);
            });
        });
    }
    int directValue(int lane,int param){
        LiveParams.Change c=pendingParams.get(lane*16+param);
        if(c!=null)return c.value();
        Track t=project.tracks.get(lane);
        return t.params[param]==Track.DEFAULT?Factory.values[t.id][param]:t.params[param];
    }
    boolean canDirect(int lane){
        Output o=output;
        return o==null||o.readyForKeys&&!o.pause&&!o.stop&&o.plan.parts[lane]>=0
            &&o.plan.tracks.get(lane).id==project.tracks.get(lane).id;
    }
    void direct(int lane,int param,int value,boolean snapshot)throws Exception{
        Track t=project.tracks.get(lane);
        req(!t.pcm()&&LiveParams.supports(t.id>>8,param)&&value>=0&&value<=127,"Parámetro no disponible");
        if(directValue(lane,param)==value)return;
        if(output==null){
            quiet();if(snapshot)remember();t.params[param]=value;return;
        }
        Output o=output;
        req(canDirect(lane),
            "Pista no activa o transporte en preparación/pausa");
        LiveParams.Change c=o.changes.offer(lane,param,value);
        req(c!=null,"Transporte finalizado");
        pendingParams.put(lane*16+param,c);
    }
    void parameterReceipt(Output o,LiveParams.Change c,boolean ok){
        if(output!=o)return;
        int key=c.lane()*16+c.param();
        LiveParams.Change current=pendingParams.get(key);
        if(ok)project.tracks.get(c.lane()).params[c.param()]=c.value();
        if(current!=null&&current.serial()==c.serial()){
            pendingParams.remove(key);if(!ok)msg("Parámetro rechazado por el motor");
        }
        screen.invalidate();
    }
    void followHead(){follow=screen.roll.manualNavigation||!follow;screen.roll.manualNavigation=false;if(follow&&output!=null)screen.roll.follow(output.position());}
    void home(){
        screen.roll.setStart(0);screen.roll.manualNavigation=false;screen.roll.cursor=0;
        if(output!=null&&!output.stop&&!output.rewind())msg("El transporte se está preparando");
    }
    void mixTrack(int i,int volume,int pan,boolean mute,boolean solo,boolean snapshot)throws Exception{
        Track t=project.tracks.get(i);
        req(volume>=0&&volume<=100&&pan>=-64&&pan<=63,"Mezcla fuera de rango");
        if(output==null){if(snapshot)remember();}
        else req(output.mix(i,volume,pan,mute,solo),"Mezcla no disponible en esta reproducción");
        t.volume=volume;t.pan=pan;t.mute=mute;t.solo=solo;
    }
    void master(int value,boolean snapshot)throws Exception{
        req(value>=0&&value<=100,"Nivel maestro fuera de rango");
        if(output==null){if(snapshot)remember();}
        else req(output.master(value),"Transporte no disponible");
        project.master=value;
    }
    void toggleMix(int i,boolean mute)throws Exception{
        Track t=project.tracks.get(i);
        mixTrack(i,t.volume,t.pan,mute?!t.mute:t.mute,mute?t.solo:!t.solo,true);
    }
    void addDrumKit()throws Exception{
        idle();req(project.tracks.size()<16,"Máximo 16 pistas");remember();
        project.tracks.add(new Track("DRUMS",2560));screen.roll.lane(project.tracks.size()-1);
        screen.roll.open(Roll.DRUMS);
    }
    void quiet(){if(audition!=null){audition.stop=true;audition=null;}}
    int preview(List<Integer> keys,int v,boolean held)throws Exception{
        if(!tablet())return 0;
        if(output!=null){
            req(output.readyForKeys&&!output.pause&&
                (output.plan.parts[lane]>=0||output.samples[lane]!=null),"Pista sin parte activa");
            return output.live.press(lane,keys,v,held?5200:90);
        }
        if(audition!=null&&audition.audition==lane){
            synchronized(audition){
                if(audition.accepting&&!audition.stop)return audition.live.press(lane,keys,v,held?5200:90);
            }
        }
        quiet();
        Output o=new Output(this,open(project.save(),sounds.keySet()));
        o.audition=lane;audition=o;
        int token=o.live.press(lane,keys,v,held?5200:90);
        Output.owner.execute(o::play);return token;
    }
    void up(int token){
        Output o=output==null?audition:output;
        if(o!=null&&token>0)o.live.up(token);
    }
    void play()throws Exception{
        screen.roll.cancel();quiet();
        if(output!=null){output.pause=!output.pause;return;}
        req(tablet(),"Solo tablet T60 Pro ARM64");
        Output o=new Output(this,open(project.save(),sounds.keySet()));
        if(record&&screen.roll.mode==Roll.KEYS)o.armed=lane;
        o.loop=loop;screen.roll.manualNavigation=false;output=o;Output.owner.execute(o::play);
    }
    void stop(){screen.roll.cancel();quiet();if(output!=null)output.stop=true;record=false;}
    @Override protected void onPause(){stop();super.onPause();}
    void done(Output o,String text){
        if(o==audition){audition=null;if(!o.stop&&!"Fin".equals(text))msg(text);return;}
        if(output!=o)return;
        screen.roll.cancel();pendingParams.clear();output=null;last=o;record=false;screen.invalidate();if(text!=null)msg(text);
    }
    int requested;
    void inspect(int k){
        idle();req(!track().pcm(),"PCM · nota raíz "+track().root);
        req(tablet(),"Consulta en la T60 Pro");quiet();requested=k;
        Output o=new Output(this,project);output=o;Track t=track();Output.owner.execute(()->o.inspect(t));
    }
    void parameters(Output o,String[] labels){
        if(output!=o)return;
        output=null;screen.invalidate();if(o.stop||isFinishing())return;
        String[] items=new String[labels.length];
        for(int i=0;i<labels.length;i++){
            if(labels[i]==null){items[i]="No disponible";continue;}
            String[] a=labels[i].split(",",4);items[i]=a[3]+"   "+a[2];
        }
        java.util.function.IntConsumer adjust=i->{
            if(labels[i]==null){msg("Parámetro reservado");return;}
            String[] a=labels[i].split(",",4);
            slider(a[3],Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),n->{
                if(i==0&&screen.roll.drum()&&n>=1&&n<=3)throw new IllegalArgumentException("Kit retirado · elige 0 o 4–11");
                quiet();remember();track().params[i]=n;
            });
        };
        if(requested<0)choose(sounds.get(track().id),items,adjust);else adjust.accept(requested);
    }
    interface SetValue{void set(int value)throws Exception;}
    void slider(String label,int min,int max,int value,SetValue action){
        SeekBar seek=new SeekBar(dialogContext());seek.setMax(max-min);seek.setProgress(value-min);
        int pad=(int)(24*getResources().getDisplayMetrics().density);seek.setPadding(pad,pad,pad,pad);
        java.util.function.IntFunction<String> show=n->label+"   ·   "+(label.equals("Nota raíz")?Edit.name(n):n);
        AlertDialog dialog=dialogBuilder().setTitle(show.apply(value)).setView(seek)
            .setPositiveButton("Aplicar",(d,i)->safe(()->action.set(min+seek.getProgress())))
            .setNegativeButton("Cancelar",null).create();
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){dialog.setTitle(show.apply(min+v));}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        dialog.show();
    }
    void metrics(){
        Output o=output==null?last:output;
        msg(o==null?"Sin medición":String.format(Locale.ROOT,"CPU %.1f %% · PSS %.1f MiB · p99 %.3f ms · %d cortes · %d voces nativas",o.cpu,Debug.getPss()/1024.,o.p99,o.cuts,o.active));
    }
    void arm()throws Exception{
        if(record){record=false;return;}
        idle();remember();record=true;
        msg(screen.roll.mode==Roll.KEYS?"REC · toca el teclado por pasos o pulsa Play sobre una base":"REC · toca filas en Pistas o usa el teclado.");
    }
    void capture(int i){
        Track t=project.tracks.get(i);
        int tick=0;
        if(output==null){
            for(Note n:t.notes)tick=Math.max(tick,n.start()+n.length());
        }else{
            req(!output.pause&&output.head>0,"Espera al transporte");
            tick=output.position();
            if(snap)tick=tick/step*step;
        }
        req(tick+step<=122880,"Fin del proyecto");
        for(Note n:t.notes)req(n.start()+n.length()<=tick||n.start()>=tick+step,"Paso ocupado");
        int pitch=t.pcm()?t.root:(t.id>>8)==10?(t.name.equalsIgnoreCase("Snare")?38:36):60;
        t.notes.add(new Note(tick,step,96,List.of(pitch)));
        lane=i;screen.roll.e.select(t.notes.size()-1,false);
    }
}
