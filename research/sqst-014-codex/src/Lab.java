package org.mwave.seqtik.soundlab;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.nio.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

public final class Lab extends Activity implements ServiceConnection {
    private TextView status,space,firmware,folder,meter,wav;
    private int code;
    private String verifiedUri;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Runnable timeout=()->{
        if(this.busy&&this.service==null){release();status.setText("Sin respuesta del servicio local · vuelve a intentarlo");}
    };
    private CheckBox owner,confirm;
    private EditText name,note,vel,duration;
    private ImageView lcd;
    private Spinner list;
    private SharedPreferences prefs,settings;
    private Uri destination;
    private Bundle evidence,pending;
    private boolean bound,busy;
    private String recovering="";
    private Messenger service;
    private ArrayList<String> keys=new ArrayList<>();
    private String heard="",approved="";
    private int generation;
    int dp(int d){return (int)(getResources().getDisplayMetrics().density*d);}
    LinearLayout group(boolean horizontal){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        return l;
    }
    void add(LinearLayout l,View v,float weight){
        l.addView(v,new LinearLayout.LayoutParams(0,-2,weight));
    }
    TextView text(String label,int color,int size){
        TextView t=new TextView(this);t.setText(label);t.setTextSize(size);t.setTextColor(color);return t;
    }
    interface Task {void run()throws Exception;}
    void safe(Task task){
        try{task.run();}catch(Exception e){code=17;status.setText(reason(e));}
    }
    static String reason(Throwable e){
        if(e instanceof ActivityNotFoundException)return "No hay selector de documentos SAF · habilita Archivos del sistema";
        if(e instanceof NumberFormatException)return "Nota, velocidad y duración deben ser números enteros";
        if(e instanceof SecurityException)return "Permiso denegado o caducado · vuelve a seleccionar el documento o carpeta local";
        if(e instanceof java.io.FileNotFoundException)return "No se encuentra el archivo local · vuelve a seleccionarlo";
        if(e instanceof UnsatisfiedLinkError)return "JNI ARM64 no se pudo cargar · revisa la instalación";
        if(e instanceof IllegalArgumentException&&e.getMessage()!=null)return e.getMessage();
        return "Fallo local ("+e.getClass().getSimpleName()+") · revisa el origen y el espacio disponible";
    }
    Button button(String label,Task task){
        Button b=new Button(this);b.setText(label);b.setTextSize(15);b.setAllCaps(false);
        b.setMinHeight(dp(52));b.setOnClickListener(v->safe(task));return b;
    }
    EditText input(String label,String value){
        EditText e=new EditText(this);e.setSingleLine();e.setHint(label);e.setText(value);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        if(!value.isEmpty())e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }
    String val(EditText e){return e.getText().toString().trim();}
    int number(EditText e){return Integer.parseInt(val(e));}
    void clear(){
        selection.reset();evidence=null;confirm.setChecked(false);lcd.setImageDrawable(null);name.setText("");renderChoices();
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        settings=getSharedPreferences("destination",MODE_PRIVATE);
        String saved=settings.getString("tree",null);
        useFolder(saved==null?null:Uri.parse(saved));
        LinearLayout screen=group(false),head=group(true),cols=group(true);
        screen.setBackgroundColor(0xff101923);
        screen.setOnApplyWindowInsetsListener((v,i)->{
            Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(a.left+dp(14),a.top+dp(6),a.right+dp(14),a.bottom);return i;
        });
        screen.addView(head);
        space=text("",DIM,15);space.setGravity(Gravity.CENTER);
        status=text("Selecciona el firmware y una carpeta local",0xffffd78d,17);
        meter=text("DAC · sin medición",DIM,14);
        wav=text("WAV · pendiente de verificación",OK,14);
        owner=new CheckBox(this);owner.setSaveEnabled(false);
        owner.setText("Soy el propietario de esta T60 Pro · SELinux activo · sin copias ni sincronización · uso local autorizado");
        owner.setOnCheckedChangeListener((v,checked)->{if(!checked){if(busy&&!"import".equals(pending.getString("action")))cancel();clear();approved="";heard="";}
            syncHome();if(!busy)status.setText(checked?"Declaración confirmada · "+(verifiedUri==null?"selecciona FWSC":"selecciona el estado"):"Puedes seleccionar FWSC · confirma la declaración antes de analizar");});
        ScrollView scroll=new ScrollView(this);scroll.addView(cols);
        screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=group(false),mid=group(false),right=group(false);
        for(LinearLayout col:new LinearLayout[]{left,mid,right}){col.setPadding(dp(6),0,dp(6),0);add(cols,col,1);}
        firmware=text("Sin seleccionar · FWSC",DIM,17);folder=text("",DIM,17);
        left.addView(text("PRIVACIDAD Y DIAGNÓSTICO",RED,16));
        left.addView(button("Studio · Score v2 y sampler",()->{
            req(!busy&&destination!=null,"Selecciona una carpeta sin trabajos activos");
            askOwner(()->{Library.access(this,destination);startActivity(new Intent(this,Studio.class).putExtra("tree",destination.toString()));});
        }));
        left.addView(owner);left.addView(meter);left.addView(wav);
        left.addView(button("Diagnóstico visible",()->{
            req(!busy,"Espera al final del trabajo");
            startActivity(new Intent(this,Diagnostics.class).putExtra("code",code));
        }));
        left.addView(button("Reanalizar firmware",()->start("analyze")));
        left.addView(button("Recuperar trabajo",this::recover));
        left.addView(button("Cerrar diario parcial",()->{
            req(!busy,"Trabajo en curso");
            recovering="";prefs.edit().remove("job").apply();syncHome();
            status.setText("Diario cerrado · archivos locales conservados");
        }));
        left.addView(text("Carpeta local sin sincronización\nRecuperar vuelve a leer los marcadores. Las tomas parciales se reinician desde cero.",0xffc2cddd,14));
        mid.addView(text("02    PRESET SELECCIONADO",0xff70ead1,16));
        lcd=new ImageView(this);lcd.setBackgroundColor(Color.BLACK);
        mid.addView(text("USB · pista 1 / R7 · partes 1–4",DIM,16));
        name=input("Sin preset identificado","");name.setFocusable(false);mid.addView(name);
        confirm=new CheckBox(this);confirm.setText("Confirmo arranque limpio y ROUT CH1-4");
        mid.addView(text("EXTRACCIÓN MANUAL   ·   2×",RED,16));
        mid.addView(text("Nota       Velocity      Gate ms",Color.WHITE,14));
        LinearLayout params=group(true);mid.addView(params);
        note=input("Nota","60");vel=input("Vel","64");duration=input("ms","1000");
        for(EditText e:new EditText[]{note,vel,duration})add(params,e,1);
        mid.addView(text("Preparación 200 ms   ·   Cola 800 ms",0xffc2cddd,14));
        mid.addView(button("Extraer dos tomas",()->start("capture")));
        right.addView(text("BIBLIOTECA Y COLA",RED,16));
        right.addView(button("▶ Escuchar última toma válida",()->start("last")));
        right.addView(button("Biblioteca · verificar",()->start("scan")));
        list=new Spinner(this);right.addView(list,new LinearLayout.LayoutParams(-1,dp(48)));
        right.addView(button("▶ Escuchar selección",()->start("play")));
        right.addView(button("Validar piloto escuchado",this::approve));
        right.addView(button("Auto · configurar y calcular",this::configure));
        queue=text("",0xff70ead1,15);right.addView(queue);queueLabel();
        right.addView(button("Iniciar / reanudar cola",()->scanBatch(true)));
        right.addView(button("Pausar tras esta muestra",()->{
            req(busy&&pending.getBoolean("auto")&&batch!=null,"Sin extracción automática activa");
            batch.pause();queue.setText("Pausa solicitada · acabando muestra");
        }));
        right.addView(button("Cancelar cola",this::cancelBatch));
        dashboard(screen,head,scroll,cols);setContentView(screen);
        if(prefs.contains("job"))status.setText("Trabajo pendiente · selecciona el firmware para recuperar");
    }
    private static final int PAPER=0xfff5f6fa,DIM=0xffb3becd,RED=0xffff5560,OK=0xff4dd99c;
    private final Selection selection=new Selection();
    private final ArrayList<String> pageKeys=new ArrayList<>(),pageLabels=new ArrayList<>();
    private boolean accessible,indexed,conflict,stopping;
    private long started,elapsed,firstStart,secondEnd;
    private int completed;
    private LinearLayout pair,lower,controls,home,choices;
    private ScrollView advanced;
    private Button primary,gear,fwButton,folderButton;
    private TextView counter,current,stats,clock,percent;
    private ProgressBar bar;
    private String currentNote="";
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!busy)return;
            elapsed=SystemClock.elapsedRealtime()-started;
            showTime();timer.postDelayed(this,1000);
        }
    };
    void showTime(){
        long sec=elapsed/1000;
        clock.setText(String.format(Locale.ROOT,"%02d:%02d   ·   %s",sec/60,sec%60,
            !busy?"Tiempo transcurrido":secondEnd>elapsed?"≈ "+((secondEnd-elapsed+999)/1000)+" s de toma + guardado":"Restante sin estimación"));
    }
    android.graphics.drawable.GradientDrawable box(int color,int border){
        var g=new android.graphics.drawable.GradientDrawable();g.setColor(color);
        g.setCornerRadius(dp(14));if(border!=0)g.setStroke(dp(1),border);return g;
    }
    LinearLayout panel(String title){
        LinearLayout l=group(false);l.setBackground(box(0xff191e26,0xff303641));
        l.setPadding(dp(18),dp(13),dp(18),dp(13));
        TextView t=text(title,RED,15);t.setLetterSpacing(0.08f);t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t);return l;
    }
    Button action(String title,Task task){
        Button b=button(title,task);b.setTextSize(16);b.setTextColor(PAPER);
        b.setBackground(box(0xff2b323e,0xff434c5a));b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinimumHeight(dp(48));return b;
    }
    void compact(){
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        controls.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        for(LinearLayout row:new LinearLayout[]{pair,lower,controls}){
            row.setOrientation(wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            for(int i=0;i<row.getChildCount();i++){
                LinearLayout.LayoutParams lp=wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
                lp.setMargins(dp(5),dp(5),dp(5),dp(5));row.getChildAt(i).setLayoutParams(lp);
            }
        }
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);compact();
    }
    void advancedMode(boolean show){
        advanced.setVisibility(show?View.VISIBLE:View.GONE);
        home.setVisibility(show?View.GONE:View.VISIBLE);
        gear.setText(show?"‹ Volver":"⚙");gear.setTextSize(show?16:27);
    }
    void askOwner(Task next)throws Exception{
        if(owner.isChecked()){next.run();return;}
        new AlertDialog.Builder(this).setTitle("Uso privado en esta tablet")
            .setMessage(owner.getText()+"\n\nConfirma estos requisitos para la sesión. No uses carpetas sincronizadas.")
            .setPositiveButton("Confirmo",(d,w)->{owner.setChecked(true);safe(next);}).setNegativeButton("Cancelar",null).show();
    }
    void dashboard(LinearLayout screen,LinearLayout head,ScrollView technical,LinearLayout cols){
        advanced=technical;controls=cols;
        TextView logo=text("SEQTIK   /   SOUND LAB",PAPER,22);logo.setTypeface(Typeface.DEFAULT_BOLD);
        add(head,logo,3);add(head,space,1);
        gear=action("⚙",()->advancedMode(advanced.getVisibility()!=View.VISIBLE));
        gear.setContentDescription("Ajustes y biblioteca");head.addView(gear,new LinearLayout.LayoutParams(dp(100),dp(48)));
        home=group(false);screen.addView(home,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView scroll=new ScrollView(this);home.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout stack=group(false);scroll.addView(stack);
        pair=group(true);lower=group(true);stack.addView(pair);stack.addView(lower);
        LinearLayout fw=panel("01    FIRMWARE"),dest=panel("02    CARPETA DESTINO");
        pair.addView(fw);pair.addView(dest);
        fwButton=action("SELECCIONAR FIRMWARE",()->askOwner(()->pick(false)));
        folderButton=action("SELECCIONAR CARPETA",()->pick(true));
        for(TextView t:new TextView[]{firmware,folder}){
            t.setTextSize(17);t.setMinHeight(dp(55));t.setGravity(Gravity.CENTER_VERTICAL);t.setTextColor(DIM);
        }
        fw.addView(firmware);fw.addView(fwButton);dest.addView(folder);dest.addView(folderButton);
        LinearLayout presets=panel("03    PRESETS"),progress=panel("04    EXTRACCIÓN");
        lower.addView(presets);lower.addView(progress);
        LinearLayout picks=group(true);presets.addView(picks);
        counter=text("",PAPER,17);add(picks,counter,1);
        for(boolean all:new boolean[]{true,false}){
            TextView t=text(all?"Todos":"Ninguno",RED,16);
            t.setPadding(dp(10),dp(12),dp(10),dp(12));
            t.setOnClickListener(v->{if(!busy){selection.all(all);renderChoices();}});
            picks.addView(t);
        }
        choices=group(false);presets.addView(choices);
        presets.addView(lcd,new LinearLayout.LayoutParams(-1,dp(100)));
        presets.addView(confirm);
        percent=text("0 %",OK,30);percent.setTypeface(Typeface.DEFAULT_BOLD);progress.addView(percent);
        bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(OK));bar.setMax(100);
        progress.addView(bar,new LinearLayout.LayoutParams(-1,dp(16)));
        stats=text("",PAPER,17);current=text("",DIM,16);clock=text("",DIM,16);
        for(TextView t:new TextView[]{stats,current,clock}){t.setPadding(0,dp(5),0,0);progress.addView(t);}
        status.setTextSize(16);status.setPadding(dp(8),dp(6),dp(8),dp(6));screen.addView(status);
        primary=action("EMPEZAR",()->{if(busy)cancel();else begin();});
        primary.setTextSize(20);screen.addView(primary,new LinearLayout.LayoutParams(-1,dp(56)));
        confirm.setButtonTintList(android.content.res.ColorStateList.valueOf(OK));
        confirm.setOnCheckedChangeListener((v,c)->{
            syncHome();
            if(c&&indexed&&!conflict&&primary.isEnabled())status.setText("Piloto individual · listo para empezar");
        });
        compact();advancedMode(false);renderChoices();
    }
    private FirmwareDiscovery catalog;
    private final Map<FirmwareDiscovery.Preset,Recipe> pilots=new LinkedHashMap<>();
    private boolean legacy;
    void loadChoices(boolean old)throws Exception{
        req(evidence!=null,"Analiza primero el firmware");
        legacy=old;selection.reset();pilots.clear();confirm.setChecked(false);
        String flash=evidence.getString("flash"),w=evidence.getString("witness");
        if(old){
            for(var part:Profiles.FACTORY.parts())
                selection.add(Policy.recipe(flash,w,Profiles.identity(w,part),part.pilotNote(),64,1000));
        }else{
            catalog=Profiles.catalog();
            for(var p:catalog.rows){
                Recipe r=Policy.recipe(flash,w,Profiles.id(catalog,p),p.engine()==10?36:60,64,1000);
                pilots.put(p,r);selection.add(r);
            }
        }
        for(var r:selection.available.values())
            if(prefs.contains("job")&&r.soundId().equals(prefs.getString("state","")))
                selection.toggle(r.key(),true);
        renderChoices();
    }
    String state(Recipe r){
        if(!indexed||conflict)return "Sin verificar";
        if(prefs.contains("plan")&&r.key().equals(prefs.getString("pilot",""))){
            Batch x=new Batch(Batch.Plan.decode(prefs.getString("plan","")),r,new HashSet<>(keys));
            return Selection.state(x.plan.count()-x.todo.size(),x.plan.count());
        }
        if(Policy.exists(r,keys))return "Piloto extraído";
        if(r.soundId().equals(prefs.getString("state",""))&&prefs.contains("job"))return "Parcial · recuperar";
        return "Pendiente";
    }
    void presets()throws Exception{
        req(!busy&&verifiedUri!=null,"Importa primero el FWSC");
        if(catalog==null)catalog=Profiles.catalog();
        FirmwareDiscovery model=catalog;
        // Do not carry a completed pilot into the next selection as a second preset.
        for(var p:model.rows){
            Recipe r=pilots.get(p);
            model.toggle(p,selection.chosen.contains(r.key())&&!Policy.exists(r,keys));
        }
        LinearLayout list=group(false);
        ScrollView scroll=new ScrollView(this);scroll.addView(list);
        list.setPadding(dp(18),0,dp(18),0);
        list.setBackgroundColor(0xff171b24);
        list.addView(text("Usar para extraer un piloto · Comprobar solo consulta el editor",PAPER,16));
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroll)
            .setNeutralButton("Usar selección",(d,w)->{
                selection.all(false);
                for(var p:model.rows)if(model.has(p))selection.toggle(pilots.get(p).key(),true);
                renderChoices();
                String block=startBlock();
                status.setText(block.isEmpty()?"Pulsa EMPEZAR · ROUT se verificará en cada toma":block);
            }).setPositiveButton("Comprobar",null).setNegativeButton("Cerrar",null).create();
        Map<FirmwareDiscovery.Preset,CheckBox> boxes=new LinkedHashMap<>();
        Runnable refresh=()->{
            dialog.setTitle("Fábrica · "+model.count()+" / "+model.rows.size());
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(model.count()>0);
            boxes.forEach((p,b)->b.setChecked(model.has(p)));
        };
        LinearLayout buttons=group(true);list.addView(buttons);
        for(boolean all:new boolean[]{true,false})
            add(buttons,action(all?"Todos":"Ninguno",()->{model.group(null,all);refresh.run();}),1);
        model.engines.forEach((engine,label)->{
            list.addView(action(label+"  ·  marcar / quitar motor",()->{
                boolean missing=false;
                for(var row:model.rows)if(row.engine()==engine&&!model.has(row))missing=true;
                model.group(engine,missing);refresh.run();
            }));
            for(var p:model.rows)if(p.engine()==engine){
                CheckBox box=new CheckBox(this);
                box.setText(p.id()+"  "+p.name()+"  ·  "+p.category()+" · "+state(pilots.get(p)));
                box.setTextSize(17);box.setTextColor(PAPER);
                box.setButtonTintList(android.content.res.ColorStateList.valueOf(OK));
                box.setOnClickListener(v->{model.toggle(p,box.isChecked());refresh.run();});
                list.addView(box);boxes.put(p,box);
            }
        });
        dialog.show();refresh.run();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            dialog.dismiss();
            safe(()->{
                req(!busy&&model==catalog&&verifiedUri!=null,"Vuelve a elegir el firmware");
                Library.admit(this,owner.isChecked());
                Bundle j=new Bundle();
                j.putString("action","discover");j.putBoolean("owner",owner.isChecked());
                j.putString("fw",verifiedUri);j.putByteArray("ids",model.plan());
                submit(j);
            });
        });
    }
    void renderChoices(){
        choices.removeAllViews();
        if(evidence!=null){
            if(!legacy)choices.addView(action("13 motores · 71 presets",this::presets));
            TextView mode=text(legacy?"Volver al catálogo":"Partes de arranque R7",DIM,16);
            mode.setPadding(0,dp(9),0,dp(9));
            mode.setOnClickListener(v->safe(()->{if(!busy)loadChoices(!legacy);}));
            choices.addView(mode);
        }
        if(selection.available.isEmpty())choices.addView(text("Elige un firmware para consultar los estados disponibles.",DIM,17));
        for(Recipe r:selection.available.values()){
            if(!legacy&&(!selection.chosen.contains(r.key())||selection.chosen.size()>1))continue;
            CheckBox item=new CheckBox(this);
            item.setTextColor(PAPER);item.setTextSize(17);
            item.setText(Profiles.label(r)+" · "+state(r));
            item.setButtonTintList(android.content.res.ColorStateList.valueOf(OK));
            item.setChecked(selection.chosen.contains(r.key()));
            item.setEnabled(!busy);
            item.setOnCheckedChangeListener((v,c)->{selection.toggle(r.key(),c);syncHome();});
            choices.addView(item);
        }
        lcd.setVisibility(evidence==null?View.GONE:View.VISIBLE);
        confirm.setVisibility(evidence!=null&&legacy?View.VISIBLE:View.GONE);
        syncHome();
    }
    String startBlock(){
        if(verifiedUri==null)return "Selecciona un firmware compatible";
        if(!owner.isChecked())return "Confirma la declaración del propietario";
        if(evidence==null)return "Falta el análisis de arranque · ⚙ Reanalizar firmware";
        int n=selection.chosen.size();
        if(n==0)return "Elige un preset";
        if(n>1&&(legacy||!Batch.released()))return "Hay "+n+" seleccionados · elige uno · extracción masiva bloqueada por SQST-015";
        if(destination==null)return "Selecciona la carpeta de destino";
        if(!accessible)return "Sin acceso a la carpeta · revisa el permiso local";
        if(!indexed)return "Falta verificar la biblioteca · abre ⚙";
        if(conflict)return "Biblioteca con marcadores rechazados · revisa la integridad";
        if(n>1)return selection.jobs(new HashSet<>(keys)).isEmpty()?"Plan completo":"";
        Recipe r=selection.available.get(selection.chosen.iterator().next());
        if(Policy.exists(r,keys))return "Piloto ya extraído · escucha en ⚙ Biblioteca";
        if(prefs.contains("job")&&!r.key().equals(prefs.getString("job","")))
            return "Otro trabajo pendiente · ⚙ Recuperar trabajo o cerrar diario parcial";
        if(legacy&&!confirm.isChecked())return "Partes R7 · confirma arranque y ROUT CH1-4";
        return "";
    }
    void syncHome(){
        if(primary==null)return;
        int n=selection.chosen.size(),done=n-selection.jobs(new HashSet<>(keys)).size();
        if(n==1)name.setText(selection.available.get(selection.chosen.iterator().next()).soundId());
        else name.setText("");
        counter.setText(n+" de "+selection.available.size());
        boolean activeCapture=busy&&"capture".equals(pending.getString("action"));
        int pct=activeCapture?completed*25:Selection.percent(done,n);
        bar.setProgress(pct);percent.setText(pct+" %");
        stats.setText(done+" completados · "+(n-done)+" pendientes\n"+done+" / "+n+" muestras");
        String block=startBlock();
        String label=n==1?Profiles.label(selection.available.get(selection.chosen.iterator().next())):"";
        if(n==1)label+=" · "+(activeCapture?currentNote:"Nota MIDI "+selection.available.get(selection.chosen.iterator().next()).note());
        current.setText(label+(busy||block.isEmpty()?"":(label.isEmpty()?"":"\n")+block));
        showTime();
        boolean ready=block.isEmpty();
        primary.setEnabled(busy?!stopping:ready);
        primary.setText(busy?(stopping?"DETENIENDO…":"DETENER"):"EMPEZAR");
        primary.setBackground(box(primary.isEnabled()?0xffd12b3d:0xff343943,0));
        primary.setTextColor(primary.isEnabled()?Color.WHITE:DIM);
        fwButton.setEnabled(!busy);folderButton.setEnabled(!busy);confirm.setEnabled(!busy);
        for(int i=0;i<choices.getChildCount();i++)choices.getChildAt(i).setEnabled(!busy);
        firmware.setTextColor(verifiedUri==null?DIM:OK);folder.setTextColor(accessible?OK:DIM);
    }
    // Pilot sequence only. A fresh scan after interruption reconstructs the pending subset.
    private void nextPilot(){
        Batch.authorize();
        req(!busy&&!legacy&&indexed&&!conflict&&evidence!=null&&verifiedUri!=null
            &&owner.isChecked()&&accessible&&!prefs.contains("job"),"Verifica la selección y el diario");
        var jobs=selection.sequence(new HashSet<>(keys));
        if(jobs.isEmpty()){status.setText("Pilotos verificados · abre la biblioteca");return;}
        Recipe r=jobs.getFirst();
        Library.admit(this,true);Library.access(this,destination);
        req(Library.free()>33554432L+new Batch.Plan(r.note(),r.note(),1,"64",200,1000,800).reserve(jobs.size()),
            "Espacio insuficiente para la secuencia");
        Bundle j=new Bundle();
        j.putString("action","capture");j.putBoolean("sequence",true);j.putBoolean("owner",true);
        j.putString("tree",destination.toString());j.putString("fw",verifiedUri);
        j.putString("id",r.soundId());j.putString("flash",r.initialFlashSha());
        j.putString("witness",r.presetWitnessSha());
        j.putInt("note",r.note());j.putInt("velocity",r.velocity());j.putInt("gate",r.gateMs());
        req(prefs.edit().putString("job",r.key()).putString("state",r.soundId())
            .putString("n",""+r.note()).putString("v","64").putString("g","1000").commit(),"Sin diario");
        submit(j);
    }
    void begin(){
        req(!busy,"Trabajo en curso");
        String block=startBlock();
        req(block.isEmpty(),block);
        List<Recipe> jobs=selection.jobs(new HashSet<>(keys));
        req(!jobs.isEmpty(),"Elige un estado pendiente");
        if(selection.chosen.size()>1){
            nextPilot();
            return;
        }
        Recipe r=jobs.get(0);
        req(r.key().equals(preset().key()),"Estado no acreditado para el arranque actual");
        req(!prefs.contains("job")||r.key().equals(prefs.getString("job","")),"Recupera primero el diario en ajustes");
        note.setText(""+r.note());vel.setText("64");duration.setText("1000");
        req(Library.free()>33554432L+new Batch.Plan(r.note(),r.note(),1,"64",200,1000,800).reserve(1),"Espacio insuficiente");
        start("capture");
    }
    @Override protected void onResume(){
        super.onResume();refresh();
        safe(this::showFolder);
    }
    void useFolder(Uri tree){
        destination=tree;
        prefs=getSharedPreferences(tree==null?"pilot":"pilot-"+Policy.digest(tree.toString()),MODE_PRIVATE);
    }
    void showFolder(){
        accessible=false;
        if(destination==null){
            folder.setText("Sin carpeta · puedes importar y analizar");
            syncHome();return;
        }
        String path=Library.path(destination);
        try{
            Library.access(this,destination);
            accessible=true;folder.setText(path);
        }catch(RuntimeException e){
            folder.setText(path+" · "+reason(e));
        }
        syncHome();
    }
    void chooseFolder(Uri u,int flags){
        req(!busy,"Trabajo en curso · espera o cancela");
        Library.idOf(u);
        Library.storage(this);
        int rw=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        req((flags&rw)==rw,"Autoriza lectura y escritura de la carpeta");
        getContentResolver().takePersistableUriPermission(u,rw);
        Library.access(this,u);
        if(!u.equals(destination)){
            req(settings.edit().putString("tree",u.toString()).commit(),"No se pudo recordar la carpeta");
            indexed=false;useFolder(u);batch=null;queueLabel();
            keys.clear();list.setAdapter(null);recovering="";approved="";heard="";
            meter.setText("DAC · sin medición en esta carpeta");
            wav.setText("WAV · verifica la biblioteca de esta carpeta");
        }
        showFolder();
        status.setText(prefs.contains("job")?"Carpeta elegida · hay un diario pendiente de recuperación":
            "Carpeta local autorizada");
        renderChoices();if(evidence!=null&&owner.isChecked())start("scan");
    }
    void refresh(){
        try{space.setText((Library.free()/1048576)+" MiB libres");}
        catch(RuntimeException e){space.setText("Espacio no disponible");}
    }
    void pick(boolean tree){
        req(!busy,"Trabajo en curso · espera o cancela");
        Intent i=new Intent(tree?Intent.ACTION_OPEN_DOCUMENT_TREE:Intent.ACTION_OPEN_DOCUMENT);
        if(tree){
            i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri(LOCAL_AUTHORITY,
                destination==null?"primary:":Library.idOf(destination)));
            i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        }else i.addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        i.putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        status.setText(tree?"Elige o crea una carpeta en la memoria interna":"Elige Felucca 1.8.4 en Descargas o memoria interna");
        startActivityForResult(i,tree?1:2);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=1&&request!=2)return;
        if(result!=RESULT_OK){status.setText("Selección cancelada · se conserva el estado anterior");return;}
        safe(()->{
            req(!busy,"Trabajo en curso · espera o cancela");
            req(data!=null&&data.getData()!=null,"El selector no devolvió un documento · repite la selección");
            Uri u=data.getData();
            int mask=Intent.FLAG_GRANT_READ_URI_PERMISSION;
            if(request==1){
                chooseFolder(u,data.getFlags());
            }else{
                catalog=null;verifiedUri=null;clear();heard="";approved="";
                firmware.setText("FWSC pendiente de validación");
                req((data.getFlags()&mask)!=0||checkCallingOrSelfUriPermission(u,mask)==android.content.pm.PackageManager.PERMISSION_GRANTED,
                    "Falta permiso de lectura · elige el archivo en Archivos");
                req("content".equals(u.getScheme())&&DocumentsContract.isDocumentUri(this,u),"Elige un archivo local mediante Archivos");
                Policy.file(u.getAuthority(),DocumentsContract.getDocumentId(u));
                Bundle j=new Bundle();j.putString("action","import");j.putString("fw",u.toString());
                submit(j);
            }
        });
    }
    private Batch batch;
    private TextView queue;
    private Recipe preset(){
        req(evidence!=null&&(!legacy||confirm.isChecked()),"Analiza y confirma el preset y el canal");
        req(selection.chosen.size()==1,"Selecciona una sola parte de fábrica");
        return selection.available.get(selection.chosen.iterator().next());
    }
    void queueLabel(){
        queue.setText(prefs.contains("plan")?"Plan local guardado · recalcula para verificar":"Automática · pendiente SQST-015");
    }
    void configure(){
        req(!busy,"Trabajo en curso");
        Batch.Plan p=Batch.Plan.decode(prefs.getString("plan","48/72/12/64,100/200/1000/800"));
        LinearLayout form=group(false);
        form.setPadding(dp(20),0,dp(20),0);
        EditText first=input("Inicio",""+p.first()),last=input("Final",""+p.last()),step=input("Paso",""+p.step());
        EditText vs=input("64,100","");vs.setText(p.velocities());
        vs.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        EditText lead=input("Pre",""+p.lead()),gate=input("Nota",""+p.gate()),tail=input("Fin",""+p.tail());
        LinearLayout notes=group(true),times=group(true);
        form.addView(text("Inicio MIDI     ·     Final     ·     Paso en semitonos",Color.WHITE,15));
        form.addView(notes);
        for(EditText f:new EditText[]{first,last,step})add(notes,f,1);
        form.addView(text("Velocidades 1–127 separadas por comas",Color.WHITE,15));form.addView(vs);
        form.addView(text("Preparación     ·     Nota     ·     Liberación (ms)",Color.WHITE,15));form.addView(times);
        for(EditText f:new EditText[]{lead,gate,tail})add(times,f,1);
        TextView info=text("Estimación orientativa · dos tomas por muestra",0xff70ead1,15);form.addView(info);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Auto · un preset").setView(scroll)
            .setPositiveButton("Guardar y verificar",null).setNegativeButton("Cerrar",null).create();
        java.util.function.Supplier<Batch.Plan> read=()->new Batch.Plan(number(first),number(last),number(step),
            val(vs),number(lead),number(gate),number(tail));
        form.addView(button("Calcular antes de verificar",()->{
            try{Batch.Plan x=read.get();info.setText(x.estimate(x.count())+(x.count()>Batch.PLAN_LIMIT?" · supera capacidad":""));}
            catch(Exception e){info.setText(reason(e));}
        }));
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                savePlan(read.get());
                d.dismiss();
                scanBatch(false);
            }catch(Exception e){info.setText(reason(e));status.setText(reason(e));}
        });
    }
    void savePlan(Batch.Plan p){
        req(!busy&&destination!=null,"Selecciona carpeta sin trabajos activos");
        req(p.count()<=Batch.PLAN_LIMIT,"Reduce la cola a 256 muestras o menos");
        Recipe pilot=preset();
        req(!prefs.contains("plan")||p.encode().equals(prefs.getString("plan",""))&&pilot.key().equals(prefs.getString("pilot","")),
            "Cancela la cola guardada antes de sustituirla");
        req(prefs.edit().putString("plan",p.encode()).putString("pilot",pilot.key()).commit(),"No se pudo guardar la cola");
        queue.setText(p.estimate(p.count()));
    }
    void scanBatch(boolean run){
        req(!busy&&prefs.contains("plan"),"Configura primero la cola en esta carpeta");
        req(preset().key().equals(prefs.getString("pilot","")),"Confirma el mismo firmware y preset del plan");
        if(run){
            Batch.authorize();
            req(!prefs.contains("job"),"Resuelve primero el diario manual");
            req(approved.equals(preset().key()),"Valida el piloto local en esta sesión");
        }
        start("scan",run?"run":"estimate");
    }
    void afterScan(Bundle b,boolean run){
        Recipe pilot=preset();
        req(pilot.key().equals(prefs.getString("pilot","")),"Preset distinto del plan");
        Batch x=new Batch(Batch.Plan.decode(prefs.getString("plan","")),pilot,new HashSet<>(keys));
        queue.setText(x.progress()+" · "+x.plan.estimate(x.todo.size()));
        x.check(b.getInt("files"),b.getInt("rejected"),Library.free());
        if(run){
            Batch.authorize();
            req(keys.contains(pilot.key()),"Falta piloto verificado");
            batch=x;advance();
        }
    }
    void advance(){
        Batch.authorize();
        Recipe r=batch.next();
        if(batch.todo.isEmpty()){
            forgetPlan();queue.setText("Cola completa · verifica la biblioteca");return;
        }
        if(r==null){batch=null;queue.setText("Pausa · reanuda para verificar y continuar");return;}
        Recipe pilot=preset();
        req(verifiedUri!=null&&pilot.key().equals(approved)&&approved.equals(prefs.getString("pilot","")),
            "Vuelve a validar el piloto");
        Library.admit(this,owner.isChecked());Library.access(this,destination);
        req(Library.free()>33554432L+batch.plan.reserve(batch.todo.size()),"Espacio insuficiente");
        queue.setText(batch.progress()+" · N"+r.note()+" V"+r.velocity());
        Bundle j=new Bundle();
        j.putString("action","capture");j.putBoolean("auto",true);j.putBoolean("owner",true);
        j.putString("tree",destination.toString());j.putString("fw",verifiedUri);
        j.putString("id",r.soundId());j.putString("flash",r.initialFlashSha());
        j.putString("witness",r.presetWitnessSha());j.putString("approved",approved);
        j.putInt("note",r.note());j.putInt("velocity",r.velocity());j.putInt("gate",r.gateMs());
        j.putInt("lead",r.leadMs());j.putInt("tail",r.tailMs());
        submit(j);
    }
    void forgetPlan(){
        req(prefs.edit().remove("plan").remove("pilot").commit(),"No se pudo cerrar el diario automático");
        batch=null;queueLabel();
    }
    void cancelBatch(){
        req(prefs.contains("plan"),"Sin cola guardada");
        req(!busy||pending.getBoolean("auto")||pending.containsKey("batchScan"),"Trabajo manual en curso");
        forgetPlan();
        if(busy)cancel();
        queue.setText("Cola cancelada · archivos conservados");
    }
    Recipe selected(){
        req(evidence!=null&&(!legacy||confirm.isChecked()),"Confirma el arranque y ROUT CH1-4");
        req(selection.chosen.size()==1,"Selecciona una sola parte de fábrica");
        return Policy.recipe(evidence.getString("flash"),evidence.getString("witness"),preset().soundId(),
            number(note),number(vel),number(duration));
    }
    void approve(){
        Recipe r=selected();Policy.pilot(r,false);
        req(!busy&&heard.equals(r.key()),"Escucha primero el piloto seleccionado");
        new AlertDialog.Builder(this).setMessage("¿Ataque, sostenido y liberación correctos, sin cortes ni saturación?")
            .setPositiveButton("Confirmar",(d,w)->{approved=r.key();status.setText("Piloto revisado · habilitadas recetas individuales");})
            .setNegativeButton("No",null).show();
    }
    void recover(){
        req(!busy,"Trabajo en curso");
        if(prefs.contains("job")){
            recovering=prefs.getString("job","");
            note.setText(prefs.getString("n","60"));vel.setText(prefs.getString("v","64"));
            duration.setText(prefs.getString("g","1000"));
            if(verifiedUri!=null){start("analyze");return;}
            clear();
        }
        start("scan");
    }
    void start(String action){start(action,null);}
    void start(String action,String scan){
        req(!busy,"Trabajo en curso");
        boolean last=action.equals("last");
        if(last)action="play";
        if(action.equals("capture")||action.equals("analyze"))
            req(verifiedUri!=null,"Selecciona y valida primero el firmware FWSC");
        Library.admit(this,owner.isChecked());
        Bundle j=new Bundle();j.putString("action",action);j.putBoolean("owner",owner.isChecked());
        if(scan!=null)j.putString("batchScan",scan);
        if(action.equals("capture")&&prefs.contains("job"))
            req(selected().key().equals(prefs.getString("job","")),"Trabajo distinto pendiente · recupera o cierra el diario");
        if(Policy.needsTree(action)){
            req(destination!=null,"Elige una carpeta del almacenamiento interno");
            Library.access(this,destination);
            // The offline service runs in another process. Pin each operation to this exact URI.
            j.putString("tree",destination.toString());
        }
        if(action.equals("capture")||action.equals("analyze")){
            j.putString("fw",verifiedUri);
            if(action.equals("analyze"))clear();
            else{
                Recipe r=selected();
                req(recovering.isEmpty()||recovering.equals(r.key()),"Receta diferente · recuperación bloqueada");
                Policy.pilot(r,approved.equals(Policy.recipe(r.initialFlashSha(),r.presetWitnessSha(),r.soundId(),Profiles.part(r).pilotNote(),64,1000).key()));
                j.putString("id",r.soundId());j.putString("flash",r.initialFlashSha());
                j.putString("witness",r.presetWitnessSha());j.putString("approved",approved);
                j.putInt("note",r.note());j.putInt("velocity",r.velocity());j.putInt("gate",r.gateMs());
                req(prefs.edit().putString("job",r.key()).putString("state",r.soundId()).putString("n",val(note)).putString("v",val(vel))
                    .putString("g",val(duration)).commit(),"Sin diario");
            }
        }
        if(action.equals("play")){
            heard="";
            if(last){
                j.putBoolean("latest",true);
                j.putString("key",prefs.getString("last",""));
            }else{
                int pos=list.getSelectedItemPosition();
                req(pos>=0&&pos<keys.size(),"Verifica la biblioteca y elige una toma");
                j.putString("key",keys.get(pos));
            }
            wav.setText("WAV · comprobando integridad antes de reproducir");
        }
        submit(j);
    }
    void submit(Bundle j){
        pending=j;stopping=false;completed=0;secondEnd=0;firstStart=0;started=SystemClock.elapsedRealtime();elapsed=0;
        currentNote="capture".equals(j.getString("action"))?"Nota MIDI "+j.getInt("note")+" · V"+j.getInt("velocity"):"";
        if("scan".equals(j.getString("action"))){
            pageKeys.clear();pageLabels.clear();indexed=false;
        }
        if("capture".equals(j.getString("action"))){
            meter.setText("DAC · esperando frames");wav.setText("WAV · extracción silenciosa en curso");
        }
        bound=bindService(new Intent(this,Worker.class),this,BIND_AUTO_CREATE);
        req(bound,"Proceso privado no disponible");
        busy=true;syncHome();timer.post(tick);timer.postDelayed(timeout,12000);status.setText("Conectando al servicio local…");getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override public void onServiceConnected(ComponentName n,IBinder binder){
        if(!busy)return;
        if(binder==null){lost();return;}
        service=new Messenger(binder);
        Message m=Message.obtain(null,1);int token=++generation;
        m.replyTo=new Messenger(new Handler(Looper.getMainLooper(),msg->token!=generation||receive(msg)));m.setData(pending);
        try{service.send(m);}catch(RemoteException e){lost();}
    }
    @Override public void onServiceDisconnected(ComponentName n){lost();}
    @Override public void onBindingDied(ComponentName n){lost();}
    @Override public void onNullBinding(ComponentName n){lost();}
    void lost(){
        if(!busy)return;
        code=15;wav.setText("Proceso interrumpido · verifica la biblioteca");release();status.setText("Servicio detenido o cancelado · vuelve a intentar la operación; si extrajiste, verifica la biblioteca");
    }
    void release(){
        timer.removeCallbacks(timeout);timer.removeCallbacks(tick);
        if(bound)unbindService(this);
        generation++;bound=false;busy=false;service=null;syncHome();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);refresh();
    }
    void cancel(){
        if(busy){
            stopping=true;syncHome();batch=null;
            if(pending.containsKey("batchScan"))pending.remove("batchScan");
        }
        if(!busy){status.setText("No hay trabajo activo");return;}
        if(service!=null){
            try{service.send(Message.obtain(null,0));}catch(RemoteException e){lost();}
        }else if(busy)lost();
    }
    @Override protected void onStop(){if(busy)cancel();super.onStop();}
    @Override protected void onDestroy(){release();super.onDestroy();}
    boolean receive(Message msg){
        if(!busy)return true;
        Bundle b=msg.getData();
        if(b.containsKey("completed")&&"capture".equals(pending.getString("action"))){
            completed=b.getInt("completed");
            elapsed=SystemClock.elapsedRealtime()-started;
            if(completed==1)firstStart=elapsed;
            secondEnd=completed==2?elapsed+(elapsed-firstStart):0;
            syncHome();
        }
        if(b.containsKey("page")){
            pageKeys.addAll(b.getStringArrayList("page"));pageLabels.addAll(b.getStringArrayList("titles"));
        }
        if(b.containsKey("meter"))meter.setText(b.getString("meter"));
        if(b.containsKey("text"))status.setText(b.getString("text"));
        if(msg.what!=3)return true;
        release();
        code=b.getInt("code",15);
        String action=pending.getString("action");
        if("capture".equals(action)||"play".equals(action)||"scan".equals(action))
            wav.setText("WAV · "+Diagnostics.label(code));
        if("import".equals(pending.getString("action"))){
            if(b.getBoolean("verified")){
                verifiedUri=pending.getString("fw");
                firmware.setText("Felucca 1.8.4 · original verificado");
            }else firmware.setText("Firmware no validado · perfil no compatible o lectura fallida");
        }
        if(b.containsKey("lcd")){
            evidence=b;name.setText(Policy.observedId(b.getString("witness")));
            Bitmap image=Bitmap.createBitmap(240,240,Bitmap.Config.RGB_565);
            image.copyPixelsFromBuffer(ByteBuffer.wrap(b.getByteArray("lcd")));lcd.setImageBitmap(image);
        }
        if(b.containsKey("keys")){
            pageKeys.addAll(b.getStringArrayList("keys"));pageLabels.addAll(b.getStringArrayList("labels"));
            keys=new ArrayList<>(pageKeys);indexed=true;conflict=b.getInt("rejected")>0;
            if(conflict)status.setText("Conflicto de integridad · revisa la biblioteca en ajustes");
            else if(evidence!=null)status.setText(!selection.available.isEmpty()&&keys.containsAll(selection.available.keySet())?
                "Piloto ya disponible · abre la biblioteca en ajustes para escucharlo":
                "Elige un preset · solo piloto individual hasta SQST-015");
            list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new ArrayList<>(pageLabels)));
            if(keys.contains(prefs.getString("job",""))){
                recovering="";prefs.edit().putString("last",prefs.getString("job","")).remove("job").apply();
            }
            else if(prefs.contains("job"))status.append(" · Trabajo pendiente, recuperable en ajustes");
        }
        if(b.getBoolean("committed")){
            recovering="";prefs.edit().putString("last",b.getString("last")).remove("job").apply();
            if(!keys.contains(b.getString("last")))keys.add(b.getString("last"));
            list.setAdapter(null);status.setText("WAV verificado y guardado · escucha en ⚙ → Biblioteca");
        }
        if(pending.getBoolean("sequence")&&b.getBoolean("committed")&&!stopping){
            safe(this::nextPilot);
        }else if(pending.containsKey("batchScan")&&b.containsKey("keys")&&prefs.contains("plan"))
            safe(()->afterScan(b,"run".equals(pending.getString("batchScan"))));
        else if(pending.getBoolean("auto")&&batch!=null){
            if(b.getBoolean("committed"))safe(()->{batch.committed(b.getString("last"));advance();});
            else {batch=null;queue.setText("Cola interrumpida · vuelve a verificar");}
        }
        if(b.getBoolean("heard"))heard=b.getString("played","");
        if(b.containsKey("lcd")){
            safe(()->loadChoices(prefs.contains("job")&&prefs.getString("state","").startsWith("LCD1-")));
            status.setText("Elige un preset · la ruta USB se comprobará al extraer");
        }
        renderChoices();
        if(!stopping&&b.getBoolean("verified"))safe(()->start("analyze"));
        else if(!stopping&&b.containsKey("lcd")&&accessible)safe(()->start("scan"));
        return true;
    }
}
