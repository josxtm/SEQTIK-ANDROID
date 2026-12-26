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
    private final Messenger client=new Messenger(new Handler(Looper.getMainLooper(),this::receive));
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
        evidence=null;confirm.setChecked(false);lcd.setImageDrawable(null);name.setText("");
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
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
        add(head,text("SEQTIK   /   SOUND LAB   R4",0xff70ead1,21),2);
        add(head,button("Diagnóstico visible",()->{
            req(!busy,"Espera al final del trabajo para ver el diagnóstico");
            startActivity(new Intent(this,Diagnostics.class).putExtra("code",code));
        }),1);
        space=text("",Color.WHITE,16);space.setGravity(Gravity.END);add(head,space,1);
        status=text("Selecciona FWSC · la carpeta solo se necesita para guardar o abrir sonidos",0xffffd78d,17);
        status.setMinHeight(dp(32));screen.addView(status);
        meter=text("DAC · sin medición en esta sesión",0xffc2cddd,14);screen.addView(meter);
        wav=text("WAV · pendiente de verificación · reproducción detenida",0xff70ead1,14);screen.addView(wav);
        owner=new CheckBox(this);owner.setSaveEnabled(false);
        owner.setText("Soy el propietario de esta T60 Pro · SELinux activo · sin copias ni sincronización · uso local autorizado");
        owner.setOnCheckedChangeListener((v,checked)->{if(!checked){if(busy&&!"import".equals(pending.getString("action")))cancel();clear();approved="";heard="";}
            if(!busy)status.setText(checked?"Declaración confirmada · "+(verifiedUri==null?"selecciona FWSC":"pulsa Analizar"):"Puedes seleccionar FWSC · confirma la declaración antes de analizar");});
        screen.addView(owner);
        ScrollView scroll=new ScrollView(this);scroll.addView(cols);
        screen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=group(false),mid=group(false),right=group(false);
        for(LinearLayout col:new LinearLayout[]{left,mid,right}){col.setPadding(dp(6),0,dp(6),0);add(cols,col,1);}
        left.addView(text("01    ORIGEN LOCAL",0xff70ead1,16));
        left.addView(button("Seleccionar FWSC",()->pick(false)));
        firmware=text("Sin validar · Felucca 1.8.4 · 610286 bytes",0xffc2cddd,14);left.addView(firmware);
        left.addView(button("Analizar Felucca 1.8.4",()->start("analyze")));
        left.addView(button("Elegir / cambiar carpeta",()->pick(true)));
        folder=text("",0xffc2cddd,14);left.addView(folder);
        left.addView(button("Recuperar trabajo",this::recover));
        left.addView(button("Cerrar diario parcial",()->{
            req(!busy,"Trabajo en curso");
            recovering="";prefs.edit().remove("job").apply();
            status.setText("Diario cerrado · archivos locales conservados");
        }));
        left.addView(text("Carpeta local sin sincronización\nRecuperar vuelve a leer los marcadores. Las tomas parciales se reinician desde cero.",0xffc2cddd,14));
        mid.addView(text("02    PRESET DE ARRANQUE",0xff70ead1,16));
        lcd=new ImageView(this);lcd.setBackgroundColor(Color.BLACK);
        mid.addView(lcd,new LinearLayout.LayoutParams(-1,dp(190)));
        name=input("Sin preset identificado","");name.setFocusable(false);mid.addView(name);
        confirm=new CheckBox(this);confirm.setText("Seleccionar este preset · parte 1 / canal 1 confirmado");mid.addView(confirm);
        right.addView(text("03    EXTRACCIÓN   ·   2×",0xff70ead1,16));
        right.addView(text("Nota       Velocity      Gate ms",Color.WHITE,14));
        LinearLayout params=group(true);right.addView(params);
        note=input("Nota","60");vel=input("Vel","64");duration=input("ms","1000");
        for(EditText e:new EditText[]{note,vel,duration})add(params,e,1);
        right.addView(text("Preparación 200 ms   ·   Cola 800 ms",0xffc2cddd,14));
        right.addView(button("Extraer dos tomas",()->start("capture")));
        right.addView(button("▶ Escuchar última toma válida",()->start("last")));
        right.addView(button("Biblioteca · verificar",()->start("scan")));
        list=new Spinner(this);right.addView(list,new LinearLayout.LayoutParams(-1,dp(48)));
        right.addView(button("▶ Escuchar selección",()->start("play")));
        right.addView(button("Validar piloto escuchado",this::approve));
        Button stop=button("■     Cancelar trabajo / escucha",this::cancel);
        stop.setTextColor(0xffffb19f);screen.addView(stop);setContentView(screen);
        if(prefs.contains("job"))status.setText("Diario pendiente · confirma la declaración y recupera, o selecciona FWSC");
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
        if(destination==null){
            folder.setText("Sin carpeta · puedes importar y analizar");
            return;
        }
        String path=Library.path(destination);
        try{
            Library.access(this,destination);
            folder.setText(path+" · lectura y escritura");
        }catch(RuntimeException e){
            folder.setText(path+" · "+reason(e));
        }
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
            useFolder(u);
            keys.clear();list.setAdapter(null);recovering="";approved="";heard="";
            meter.setText("DAC · sin medición en esta carpeta");
            wav.setText("WAV · verifica la biblioteca de esta carpeta");
        }
        showFolder();
        status.setText(prefs.contains("job")?"Carpeta elegida · hay un diario pendiente de recuperación":
            "Carpeta local autorizada · no cambia el firmware");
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
                verifiedUri=null;clear();heard="";approved="";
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
    Recipe selected(){
        req(evidence!=null&&confirm.isChecked(),"Identifica el preset en la LCD y confirma el canal");
        return Policy.recipe(evidence.getString("flash"),evidence.getString("witness"),val(name),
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
            clear();
        }
        start("scan");
    }
    void start(String action){
        req(!busy,"Trabajo en curso");
        boolean last=action.equals("last");
        if(last)action="play";
        if(action.equals("capture")||action.equals("analyze"))
            req(verifiedUri!=null,"Selecciona y valida primero el firmware FWSC");
        Library.admit(this,owner.isChecked());
        Bundle j=new Bundle();j.putString("action",action);j.putBoolean("owner",owner.isChecked());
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
                Policy.pilot(r,approved.equals(Policy.recipe(r.initialFlashSha(),r.presetWitnessSha(),r.soundId(),60,64,1000).key()));
                j.putString("id",r.soundId());j.putString("flash",r.initialFlashSha());
                j.putString("witness",r.presetWitnessSha());j.putString("approved",approved);
                j.putInt("note",r.note());j.putInt("velocity",r.velocity());j.putInt("gate",r.gateMs());
                req(prefs.edit().putString("job",r.key()).putString("n",val(note)).putString("v",val(vel))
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
        pending=j;
        if("capture".equals(j.getString("action"))){
            meter.setText("DAC · esperando frames");wav.setText("WAV · extracción silenciosa en curso");
        }
        bound=bindService(new Intent(this,Worker.class),this,BIND_AUTO_CREATE);
        req(bound,"Proceso privado no disponible");
        busy=true;timer.postDelayed(timeout,12000);status.setText("Conectando al servicio local…");getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    @Override public void onServiceConnected(ComponentName n,IBinder binder){
        if(!busy)return;
        if(binder==null){lost();return;}
        service=new Messenger(binder);
        Message m=Message.obtain(null,1);m.replyTo=client;m.setData(pending);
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
        timer.removeCallbacks(timeout);
        if(bound)unbindService(this);
        bound=false;busy=false;service=null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);refresh();
    }
    void cancel(){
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
                firmware.setText("Felucca 1.8.4 · "+Policy.SIZE+" bytes · SHA-256 correcto");
            }else firmware.setText("Firmware no validado · vuelve a seleccionar");
        }
        if(b.containsKey("lcd")){
            evidence=b;name.setText(Policy.observedId(b.getString("witness")));
            Bitmap image=Bitmap.createBitmap(240,240,Bitmap.Config.RGB_565);
            image.copyPixelsFromBuffer(ByteBuffer.wrap(b.getByteArray("lcd")));lcd.setImageBitmap(image);
        }
        if(b.containsKey("keys")){
            keys=b.getStringArrayList("keys");
            list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,b.getStringArrayList("labels")));
            if(keys.contains(prefs.getString("job",""))){
                recovering="";prefs.edit().putString("last",prefs.getString("job","")).remove("job").apply();
            }
            else if(prefs.contains("job"))status.append(" · Reanaliza y confirma el preset para reiniciar");
        }
        if(b.getBoolean("committed")){
            recovering="";prefs.edit().putString("last",b.getString("last")).remove("job").apply();
            keys.clear();list.setAdapter(null);
        }
        if(b.getBoolean("heard"))heard=b.getString("played","");
        return true;
    }
}
