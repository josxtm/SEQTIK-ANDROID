package org.mwave.seqtik.soundlab;

import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static android.provider.DocumentsContract.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

/** Private playback process. Score is read-only. Track bindings live outside the composition. */
public final class Studio extends Activity {
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private volatile boolean stopped;
    private boolean running;
    private Button open,play;
    private TextView status,title;
    private LinearLayout lanes;
    private SeekBar gain;
    private Uri tree;
    private Score score;
    private String project;
    private final List<Spinner> selectors=new ArrayList<>();
    private Map<String,List<SoundIndex.Row>> banks;
    private final List<String> ids=new ArrayList<>();
    private SharedPreferences bindings;
    private TextView label(String s,int size){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(12,10,12,10);return t;
    }
    private Button action(String s,Runnable task){
        Button b=new Button(this);b.setText(s);b.setOnClickListener(v->{
            try{task.run();}catch(Exception e){status.setText(Lab.reason(e));}
        });return b;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        tree=Uri.parse(getIntent().getStringExtra("tree"));
        bindings=getSharedPreferences("routing-"+Policy.digest(tree.toString()),MODE_PRIVATE);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff101923);
        root.setOnApplyWindowInsetsListener((v,i)->{
            var a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left+30,a.top+16,a.right+30,a.bottom+16);return i;
        });
        LinearLayout header=new LinearLayout(this);root.addView(header);
        header.addView(action("‹ Sound Lab",this::finish));
        header.addView(label("STUDIO   /   SAMPLER",21));
        title=label("Score v2 · 960 PPQN · hasta 16 pistas",17);root.addView(title);
        open=action("Abrir Score v2 local",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i,1);
        });root.addView(open);
        ScrollView scroll=new ScrollView(this);
        lanes=new LinearLayout(this);lanes.setOrientation(LinearLayout.VERTICAL);scroll.addView(lanes);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView level=label("Ganancia global · 70 %",16);root.addView(level);
        gain=new SeekBar(this);gain.setMax(100);gain.setProgress(70);
        gain.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int n,boolean user){level.setText("Ganancia global · "+n+" %");}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });root.addView(gain);
        status=label("Elige un proyecto JSON de la memoria interna. No hace falta cargar firmware.",16);root.addView(status);
        play=action("▶ Reproducir pistas",()->{if(running)stop();else playScore();});
        play.setEnabled(false);root.addView(play);setContentView(root);
    }
    interface Job {String run()throws Exception;}
    void work(String msg,Job job){
        if(running)return;
        running=true;stopped=false;open.setEnabled(false);gain.setEnabled(false);
        for(Spinner s:selectors)s.setEnabled(false);
        play.setEnabled(true);play.setText("■ Detener");status.setText(msg);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        executor.execute(()->{
            String text;
            try{text=job.run();}catch(Exception e){
                text=e instanceof IllegalArgumentException?Lab.reason(e):"Error local · verifica Score v2 y biblioteca en Sound Lab";
            }
            String result=text;
            runOnUiThread(()->{
                if(isDestroyed())return;
                running=false;open.setEnabled(true);gain.setEnabled(true);
                for(Spinner s:selectors)s.setEnabled(true);
                play.setText("▶ Reproducir pistas");play.setEnabled(score!=null);
                status.setText(stopped?"Detenido":result);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        });
    }
    void stop(){stopped=true;play.setEnabled(false);status.setText("Deteniendo…");}
    @Override protected void onStop(){if(running)stop();super.onStop();}
    @Override protected void onDestroy(){stopped=true;executor.shutdownNow();super.onDestroy();}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1||result!=RESULT_OK||data==null)return;
        work("Abriendo proyecto y biblioteca…",()->{
            Uri u=data.getData();
            Library lib=new Library(this,true,tree);
            req(u!=null&&"content".equals(u.getScheme())&&LOCAL_AUTHORITY.equals(u.getAuthority())
                &&isDocumentUri(this,u)&&internalTree(getDocumentId(u))
                &&u.equals(buildDocumentUri(LOCAL_AUTHORITY,getDocumentId(u))),"Abre el JSON desde la memoria interna");
            byte[] raw=Library.read(getContentResolver(),u,524288);
            Score parsed;
            try{parsed=ScoreInput.decode(raw);}catch(Exception e){throw new IllegalArgumentException("Score v2 no válido o fuera de límites");}
            try{lib.catalog.load();}catch(Exception e){lib.catalog.rows.clear();lib.scan();}
            req(!lib.catalog.rows.isEmpty(),"Sin muestras · verifica la biblioteca en Sound Lab");
            Map<String,List<SoundIndex.Row>> grouped=new TreeMap<>();
            for(var row:lib.catalog.rows.values())grouped.computeIfAbsent(row.bank(),k->new ArrayList<>()).add(row);
            String key=hash(raw);
            runOnUiThread(()->{if(!stopped&&!isDestroyed())bind(parsed,key,grouped);});
            return "Asigna bancos a las pistas. Las pistas sin asignación quedan silenciadas.";
        });
    }
    void bind(Score parsed,String key,Map<String,List<SoundIndex.Row>> grouped){
        score=parsed;project=key;banks=grouped;
        title.setText(score.getId()+" · "+score.getTracks().size()+" pistas · 960 PPQN");
        selectors.clear();ids.clear();lanes.removeAllViews();
        List<String> labels=new ArrayList<>();labels.add("Sin asignar");ids.add("");
        for(var e:banks.entrySet()){
            ids.add(e.getKey());labels.add(e.getValue().get(0).label()+" · "+e.getValue().size()+" muestras");
        }
        for(Lane lane:score.getTracks()){
            lanes.addView(label(lane.getName()+" · canal "+lane.getChannel(),17));
            Spinner s=new Spinner(this);selectors.add(s);
            s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,labels));
            s.setSelection(Math.max(0,ids.indexOf(bindings.getString(project+lane.getId(),""))));
            lanes.addView(s,new LinearLayout.LayoutParams(-1,(int)(56*getResources().getDisplayMetrics().density)));
        }
    }
    void playScore(){
        List<List<SoundIndex.Row>> routes=new ArrayList<>();
        SharedPreferences.Editor edit=bindings.edit();
        for(int i=0;i<selectors.size();i++){
            String bank=ids.get(selectors.get(i).getSelectedItemPosition());
            edit.putString(project+score.getTracks().get(i).getId(),bank);routes.add(banks.get(bank));
        }
        edit.apply();
        float master=gain.getProgress()/100f;
        req(master>0,"Sube la ganancia");
        work("Verificando muestras y preparando TIK…",()->{
            Library lib=new Library(this,true,tree);
            int rate=AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
            Sampler mixer=new Sampler(rate,master);
            try{
                var timeline=ScoreInput.timeline(score,rate,CodePin.SHA,FIRMWARE_SHA);
                List<StudioOutput.Trigger> events=new ArrayList<>();
                boolean audible=false;
                for(Edge7 edge:timeline){
                    if(stopped)return "Detenido";
                    var bank=routes.get(edge.getLane());if(bank==null)continue;
                    var e=new Sampler.Event(edge.getFrame(),edge.getOwner(),edge.getLane(),edge.getChannel(),
                        edge.getNote(),edge.getVelocity(),edge.getGain());
                    Sampler.Sample sample=null;
                    if(e.velocity()>0){
                        sample=mixer.load(lib.catalog,Sampler.nearest(bank,e.pitch(),e.velocity()));audible=true;
                    }
                    events.add(new StudioOutput.Trigger(e,sample));
                }
                req(audible,"Asigna al menos una pista con notas");
                return StudioOutput.play(this,mixer,events.toArray(new StudioOutput.Trigger[0]),()->stopped,
                    s->runOnUiThread(()->{if(!stopped)status.setText(s);}));
            }finally{mixer.panic();}
        });
    }
}
