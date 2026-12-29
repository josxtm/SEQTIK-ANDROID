// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import org.mwave.seqtik.lab006.LabBridge;
import org.mwave.seqtik.lab006.TabletConsent;

public final class MainActivity extends Activity {
    private static final int BG=0xff0d1523, PANEL=0xff1a293e, INK=0xffe6eefb,
        MUTED=0xffa4b7ce, MINT=0xff57dec1, AMBER=0xffffc877, RED=0xffff777d;
    private static final int[] PROFILES={2,5,3,4,0};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ArrayList<Button> profiles=new ArrayList<>(), parts=new ArrayList<>();
    private final int[][] values=new int[6][];
    private final boolean[] muted=new boolean[6];
    private final int[] lastBase={0,0,48,48,48,36};
    private LinearLayout editor;
    private TextView status,counters,report,velocity,volume;
    private Button art,admit,manual,run,size,mute,release,stop,layers;
    private CheckBox permission;
    private SeekBar gain;
    private Piano piano;
    private Session active;
    private int profile=2,frames=128;
    private boolean testing,checked,armedTest,failed;
    private int dp(int v) { return Math.round(v*getResources().getDisplayMetrics().density); }
    private LinearLayout row(LinearLayout parent) {
        LinearLayout l=new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(l,new LinearLayout.LayoutParams(-1,-2));
        return l;
    }
    private LinearLayout column() {
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }
    private void add(LinearLayout l,View v,int weight,int h) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(weight==0?-1:0,h==0?-2:dp(h),weight);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));
        l.addView(v,p);
    }
    private TextView text(LinearLayout parent,String s,int color,int sp,int weight) {
        TextView t=new TextView(this);
        t.setText(s); t.setTextColor(color); t.setTextSize(sp);
        t.setGravity(Gravity.CENTER_VERTICAL);
        add(parent,t,weight,0);
        return t;
    }
    private void paint(Button b,int color) {
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(dp(9)); d.setColor(color);
        b.setBackground(d); b.setTextColor(color==PANEL?INK:BG);
    }
    private Button button(LinearLayout parent,String label,int w,Runnable action) {
        Button b=new Button(this);
        b.setAllCaps(false); b.setText(label); b.setTextSize(13);
        b.setPadding(dp(3),0,dp(3),0);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setFilterTouchesWhenObscured(!label.contains("PARAR"));
        b.setSoundEffectsEnabled(false);
        b.setOnClickListener(v->action.run());
        paint(b,PANEL);
        add(parent,b,w,46);
        return b;
    }
    private interface Adjust { void set(int value); }
    private SeekBar slider(LinearLayout l,int w,int max,int value,Adjust update) {
        SeekBar s=new SeekBar(this);
        s.setMax(max); s.setProgress(value);
        s.setFilterTouchesWhenObscured(true);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s,int i,boolean user) { update.set(i); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        add(l,s,w,44);
        return s;
    }
    private void enable(View v,boolean yes) {
        v.setEnabled(yes);
        v.setAlpha(yes?1f:0.43f);
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=column();
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        LinearLayout body=column();
        body.setPadding(dp(12),dp(6),dp(12),dp(8));
        root.addView(body,new LinearLayout.LayoutParams(-1,-1));
        LinearLayout top=row(body);
        text(top,"DSP  /  007",MINT,19,3).setTypeface(Typeface.DEFAULT_BOLD);
        status=text(top,"Sin cargar · solo tablet física",INK,14,7);
        stop=button(top,"■  PARAR",3,()->halt("Parada manual"));
        paint(stop,RED);
        stop.setOnTouchListener((v,e)->{
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) halt("Parada manual");
            return false;
        });
        counters=text(body,"44.100 Hz   /   ARM64   /   Sin sesión",MUTED,13,0);
        counters.setTypeface(Typeface.MONOSPACE);
        ScrollView scroll=new ScrollView(this);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout deck=column();
        scroll.addView(deck);
        LinearLayout list=row(deck);
        for (int k:PROFILES) profiles.add(button(list,Rack.NAME[k],1,()->{
            profile=k; piano.layers=false; armedTest=false; select(k==0?2:k); resetPermission(); refresh();
        }));
        LinearLayout controls=row(deck);
        size=button(controls,"128 f",2,()->{
            frames=384-frames; size.setText(frames+" f"); armedTest=false;
            resetPermission(); refresh();
        });
        art=button(controls,"1 · ART",3,this::test);
        admit=button(controls,"2 · Permiso",3,()->start(Session.CHECK));
        manual=button(controls,"3 · Tocar",3,()->start(Session.MANUAL));
        run=button(controls,"Serie 10′",3,()->start(Session.RUN));
        permission=new CheckBox(this);
        permission.setTextColor(AMBER);
        permission.setTextSize(14);
        permission.setSaveEnabled(false);
        permission.setFilterTouchesWhenObscured(true);
        permission.setOnCheckedChangeListener((v,on)->refresh());
        permission.setSoundEffectsEnabled(false);
        add(deck,permission,0,0);
        report=text(deck,"Verifica el dispositivo y la autorización antes de iniciar ART.",MUTED,13,0);
        LinearLayout strip=row(deck);
        for (int k:Rack.ORDER) parts.add(button(strip,Rack.NAME[k],2,()->{select(k);refresh();}));
        layers=button(strip,"Capas",2,()->{
            piano.clear();
            piano.layers=!piano.layers;
            refresh();
        });
        mute=button(strip,"Inhibir",2,()->{
            int k=piano.key;
            piano.clear();
            muted[k]=!muted[k];
            active.send(Rack.MUTE,k,muted[k]?1:0,0);
            refresh();
        });
        release=button(strip,"Soltar",2,()->{
            piano.clear();
            active.send(Rack.RELEASE,piano.key,0,0);
        });
        editor=column();
        deck.addView(editor);
        LinearLayout bar=row(body);
        button(bar,"−12",2,()->shift(-12));
        button(bar,"+12",2,()->shift(12));
        velocity=text(bar,"Vel 99",INK,13,2);
        slider(bar,4,126,98,i->{ piano.velocity=i+1; velocity.setText("Vel "+(i+1)); });
        volume=text(bar,"Nivel 0",AMBER,13,3);
        gain=slider(bar,5,100,0,i->{
            if (active!=null && active.ready && active.mode==Session.MANUAL) active.master=i;
            volume.setText("Nivel "+i);
        });
        piano=new Piano(this);
        add(body,piano,0,getResources().getConfiguration().screenHeightDp<680?105:145);
        setContentView(root);
        resetValues();
        select(2);
        resetPermission();
        refresh();
    }
    private void shift(int n) {
        piano.clear();
        piano.base=Math.max(0,Math.min(120,piano.base+n));
        lastBase[piano.key]=piano.base;
        piano.invalidate();
    }
    private void resetValues() {
        for (int k:Rack.ORDER) {
            muted[k]=false;
            values[k]=Rack.INIT[k].clone();
        }
    }
    private void select(int k) {
        piano.key=k;
        piano.base=lastBase[k];
        piano.invalidate();
        editor.removeAllViews();
        if (profile==0) text(editor,"Una / Todas dirige el teclado. Inhibir libera la parte y bloquea nuevos ataques.",MUTED,13,0);
        if (k==4) text(editor,"CZ-1   /   INIT fijo · Sin parámetros editables en 006",AMBER,14,0);
        for (int i=0;i<values[k].length;i+=2) {
            LinearLayout pair=row(editor);
            for (int j=i;j<Math.min(i+2,values[k].length);j++) {
                final int ix=j, lo=Rack.min(k,j);
                TextView name=text(pair,label(k,j),INK,13,3);
                slider(pair,5,Rack.max(k,j)-lo,values[k][j]-lo,x->{
                    if (active==null || !active.ready || active.mode!=Session.MANUAL) return;
                    values[k][ix]=x+lo;
                    name.setText(label(k,ix));
                    active.send(Rack.SET,k,ix,x+lo);
                });
            }
        }
    }
    private String label(int k,int i) {
        int v=values[k][i];
        String s=k==2 && i==5 ? (v==0?"Saw":"Sqr") :
            k==2 && i==9 ? new String[]{"Off","Soft","RAT"}[v] : String.valueOf(v);
        return "E"+i+"  "+Rack.LABEL[k][i]+"  "+s;
    }
    private void resetPermission() {
        permission.setChecked(false);
        permission.setText("Confirmo tablet física autorizada, altavoz y volumen mínimo"+
            (profile==0?" · Cuatro solos revisados":"")+" · Un intento");
    }
    private void refresh() {
        boolean idle=active==null && !testing && !failed;
        boolean play=active!=null && active.ready && active.mode==Session.MANUAL;
        for (int i=0;i<profiles.size();i++) {
            Button b=profiles.get(i);
            paint(b,PROFILES[i]==profile?MINT:PANEL);
            enable(b,idle);
        }
        for (int i=0;i<4;i++) {
            int k=Rack.ORDER[i];
            Button b=parts.get(i);
            paint(b,k==piano.key?MINT:PANEL);
            b.setText(Rack.NAME[k]+(muted[k]?" ×":""));
            enable(b,profile==0 || profile==k);
        }
        enable(size,idle);
        enable(permission,idle);
        boolean ok=idle && permission.isChecked();
        enable(art,ok);
        enable(admit,ok && checked);
        enable(manual,ok && armedTest);
        enable(run,ok && armedTest);
        paint(manual,MINT);
        enable(gain,play); enable(mute,play); enable(release,play);
        layers.setText(piano.layers?"Todas":"Una");
        paint(layers,piano.layers?AMBER:PANEL);
        enable(layers,profile==0 && play);
        mute.setText(muted[piano.key]?"Activar":"Inhibir");
        for (int i=0;i<editor.getChildCount();i++) {
            View v=editor.getChildAt(i);
            if (v instanceof LinearLayout) {
                LinearLayout pair=(LinearLayout)v;
                for (int j=0;j<pair.getChildCount();j++) enable(pair.getChildAt(j),play);
            }
        }
        piano.setAlpha(play?1f:0.48f);
    }
    private boolean authorized() {
        return !testing && !failed && active==null && permission.isChecked() &&
            hasWindowFocus() && !isFinishing() && android.os.Process.is64Bit() &&
            getResources().getConfiguration().smallestScreenWidthDp>=600;
    }
    private void test() {
        if (!authorized()) { status.setText("Revisar tablet y permiso"); return; }
        testing=true;
        checked=false;
        armedTest=false;
        resetPermission();
        refresh();
        status.setText("Comprobando ART");
        File file=new File(getApplicationInfo().nativeLibraryDir,"libsq_lab006.so");
        new Thread(()->{
            try {
                Admission.verify(file);
                System.load(file.getAbsolutePath());
                Admission.exercise();
                ui.post(()->endTest(null));
            } catch (Exception | LinkageError e) {
                ui.post(()->endTest(e));
            }
        },"lab007-control").start();
    }
    private void endTest(Throwable e) {
        if (isDestroyed()) return;
        testing=false;
        checked=e==null;
        failed=!checked;
        status.setText(checked?"ART · controles correctos":"Fallo ART · reiniciar proceso");
        report.setText(checked?"SHA-256 verificado · 13 / 25 / 100 pasos · Confirma de nuevo para comprobar el permiso.":e.toString());
        refresh();
    }
    private void start(int kind) {
        if (!authorized() || !checked || (kind!=Session.CHECK && !armedTest)) return;
        boolean consent=TabletConsent.confirm(this,true);
        resetPermission();
        if (!consent) { status.setText("Permiso rechazado"); return; }
        piano.layers=false;
        resetValues();
        select(piano.key);
        gain.setProgress(0);
        active=new Session(this,profile,frames,kind,this::ended);
        report.setText(kind==Session.RUN?"Serie silenciada · 30 s de calentamiento + 600 s de medida":
            "Nivel inicial cero · Solo altavoz interno · PARAR vacía la salida");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
        new Thread(active,"lab007-owner").start();
        ui.post(tick);
    }
    private String readings(Session s) {
        Metrics m=s.m;
        int[] p=m.meters;
        return String.format(Locale.ROOT,
            "%s · %d f · %d bloques · XRUN %d · Fallo %d\nppm   303 %d   SLP %d   P5 %d   CZ %d   Σ %d",
            Rack.NAME[s.profile],m.frames,m.blocks,m.underruns,p[1],p[2],p[5],p[3],p[4],p[0]);
    }
    private final Runnable tick=new Runnable() {
        @Override public void run() {
            if (active==null || isDestroyed()) return;
            Session s=active;
            if (s.ready && s.mode==Session.MANUAL && piano.live==null) {
                piano.live=s;
                refresh();
            }
            status.setText(s.reason);
            counters.setText(readings(s));
            if (s.mode!=Session.CHECK)
                report.setText("Medidos "+s.m.count+" · Último "+s.m.latestNs/1000+" µs · Fuera "+
                    s.m.misses+" · Eventos "+s.m.events+" · Ruta "+s.m.route+
                    (s.mode==Session.RUN?" · Salida silenciada":" · Teclado manual"));
            ui.postDelayed(this,250);
        }
    };
    private void ended() {
        ui.removeCallbacks(tick);
        Session s=active;
        active=null;
        if (isDestroyed() || s==null) return;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        piano.live=null;
        piano.clear();
        gain.setProgress(0);
        piano.layers=false;
        resetValues();
        select(piano.key);
        if (s.mode==Session.CHECK) armedTest=s.success;
        else if (!s.success && !"Parada manual".equals(s.reason)) armedTest=false;
        status.setText(s.reason);
        if (s.reason.startsWith("Fallo de cierre") || s.reason.equals("Fallo de parada")) failed=true;
        if (s.mode==Session.CHECK) {
            counters.setText("A2 · "+Rack.NAME[s.profile]+" · "+frames+" f · Sin render");
            report.setText(s.success?"Confirma cada sesión. La serie automática se mide con el nivel a cero.":"Revisar permiso.");
        } else {
            counters.setText(readings(s));
            Metrics m=s.m;
            report.setText(m.summary+"\nEventos "+m.events+" · Pérdidas "+m.dropped+
                " · Rechazos "+m.rejected+" · Señal inválida "+m.invalid+" · Off tardíos "+m.expiredOff);
        }
        resetPermission();
        refresh();
    }
    private void halt(String why) {
        if (active!=null) {
            active.stop(why);
            status.setText(active.reason);
            refresh();
        }
        if (piano!=null) { piano.live=null; piano.clear(); }
        if (permission!=null) permission.setChecked(false);
        if (gain!=null) gain.setProgress(0);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        if (!focused) halt("Sin foco");
        super.onWindowFocusChanged(focused);
    }
    @Override protected void onPause() { halt("Pausa"); super.onPause(); }
    @Override protected void onStop() { halt("Segundo plano"); super.onStop(); }
    @Override protected void onDestroy() {
        halt("Cierre"); ui.removeCallbacks(tick); super.onDestroy();
    }
}
