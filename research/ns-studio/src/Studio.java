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
    int lane,tool=1,step=960,zoom=32,bar,index=-1,first;
    boolean loop,grid=true,snap=true,light,record;
    Note copy;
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
        to.push(project.save());reset(open(from.pop(),sounds.keySet()));
    }
    void reset(Plan p){project=p;index=-1;first=lane=bar=0;last=null;record=false;}
    void choose(String title,String[] names,java.util.function.IntConsumer action){
        new AlertDialog.Builder(this).setTitle(title).setItems(names,(d,i)->safe(()->action.accept(i))).show();
    }
    interface Edit{void apply(String text)throws Exception;}
    void edit(String title,String initial,Edit action){
        EditText text=new EditText(this);text.setSingleLine();text.setText(initial);text.selectAll();
        new AlertDialog.Builder(this).setTitle(title).setView(text).setNegativeButton("Cancelar",null)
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
                    remember();track().id=ids.get(j);track().file="";Arrays.fill(track().params,Track.DEFAULT);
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
            edit("Nota raíz MIDI · 1–127","60",v->{
                int key=Integer.parseInt(v);req(key>0&&key<128,"Nota inválida");
                File f=new File(getFilesDir(),hash);
                if(!f.exists()){try(FileOutputStream s=new FileOutputStream(f)){s.write(b);}catch(Exception e){f.delete();throw e;}}
                remember();track().file=hash;track().root=key;
            });
        });
    }
    void play()throws Exception{
        if(output!=null){output.pause=!output.pause;return;}
        req(tablet(),"Solo tablet T60 Pro ARM64");
        Output o=new Output(this,open(project.save(),sounds.keySet()));
        o.loop=loop;output=o;Output.owner.execute(o::play);
    }
    void stop(){if(output!=null)output.stop=true;record=false;}
    @Override protected void onPause(){stop();super.onPause();}
    void done(Output o,String text){
        if(output!=o)return;
        output=null;last=o;record=false;screen.invalidate();if(text!=null)msg(text);
    }
    int requested;
    void inspect(int k){
        idle();req(!track().pcm(),"PCM · nota raíz "+track().root);
        req(tablet(),"Consulta en la T60 Pro");requested=k;
        Output o=new Output(this,project);output=o;Track t=track();Output.owner.execute(()->o.inspect(t));
    }
    void parameters(Output o,String[] labels){
        if(output!=o)return;
        output=null;screen.invalidate();if(o.stop||isFinishing())return;
        String[] items=new String[8];
        for(int i=0;i<8;i++){
            if(labels[i]==null){items[i]="—";continue;}
            String[] a=labels[i].split(",",4);items[i]=a[3]+"   "+a[2];
        }
        java.util.function.IntConsumer adjust=i->{
            if(labels[i]==null){msg("Parámetro reservado");return;}
            String[] a=labels[i].split(",",4);
            edit(a[3]+" · "+a[0]+" … "+a[1],a[2],v->{
                int n=Integer.parseInt(v);req(n>=Integer.parseInt(a[0])&&n<=Integer.parseInt(a[1]),"Fuera de rango");
                remember();track().params[i]=n;
            });
        };
        if(requested<0)choose(sounds.get(track().id),items,adjust);else adjust.accept(requested);
    }
    void metrics(){
        Output o=output==null?last:output;
        msg(o==null?"Sin medición":String.format(Locale.ROOT,"CPU %.1f %% · PSS %.1f MiB · p99 %.3f ms · %d cortes · %d voces nativas",o.cpu,Debug.getPss()/1024.,o.p99,o.cuts,o.active));
    }
    void arm()throws Exception{
        if(record){record=false;return;}
        idle();remember();record=true;
        msg("REC · toca filas para anotar al final o durante Play. Escucha en el siguiente pase.");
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
        int pitch=t.pcm()?t.root:(t.id>>8)==10?(i==1?38:36):60;
        t.notes.add(new Note(tick,step,96,List.of(pitch)));
        lane=i;index=t.notes.size()-1;
    }
    void note(int tick)throws Exception{
        List<Note> ns=track().notes;index=-1;
        for(int i=0;i<ns.size();i++)if(ns.get(i).start()<=tick&&ns.get(i).start()+ns.get(i).length()>tick){index=i;break;}
        if(tool==0)return;
        if(tool==2){remove();return;}
        if(tool==3){
            req(index>=0,"Selecciona una nota");Note n=ns.get(index);
            int cut=tick-n.start();req(cut>0,"Corta dentro de la nota");
            remember();ns.set(index,new Note(n.start(),cut,n.velocity(),n.pitches()));ns.add(new Note(tick,n.length()-cut,n.velocity(),n.pitches()));return;
        }
        if(tool==4&&copy!=null){remember();ns.add(new Note(tick,copy.length(),copy.velocity(),copy.pitches()));return;}
        Note old=index<0?null:ns.get(index);
        String keys=old==null?(track().id>>8==10?(lane==1?"38":"36"):"60"):old.pitches().toString().replaceAll("[^0-9,]","");
        edit("Notas MIDI separadas por coma / velocidad / ticks",keys+"/"+(old==null?"96/"+step:old.velocity()+"/"+old.length()),v->{
            String[] a=v.split("/");List<Integer> notes=new ArrayList<>();
            for(String token:a[0].split(",")){
                int k=Integer.parseInt(token.trim());req(k>=1&&k<=127&&!notes.contains(k),"Nota no válida");notes.add(k);
            }
            int vel=Integer.parseInt(a[1]),len=Integer.parseInt(a[2]),at=old==null?tick:old.start();
            req(vel>=1&&vel<=127&&len>=30&&len<=122880-at&&notes.size()<=16&&!notes.isEmpty(),"Valor fuera de rango");
            remember();Note n=new Note(at,len,vel,notes);if(old==null)ns.add(n);else ns.set(index,n);
        });
    }
    void remove()throws Exception{req(index>=0,"Selecciona una nota");remember();track().notes.remove(index);index=-1;}
}
