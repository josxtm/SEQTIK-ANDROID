// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static org.mwave.seqtik.soundlab.CompositionPort.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Compact, themed composition panel. Generation is bounded and cancellable;
 * only a reviewed Proposal can enter the editor. Preview owns a temporary
 * score on the existing Output owner, never the project or a second DSP. */
final class CompositionUi {
    final Studio s;
    private static final String[] DEG={"I","II","III","IV","V","VI","VII"};
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"SeqtikHarmony");t.setDaemon(true);return t;});
    private Future<?> pending;private SeqDialog progress;private long generation;private boolean closed;
    private int root=0,scale=0,first=0,last=4,size=3,invFirst=0,invLast=0,between=2,chordTicks=1920;
    private CompositionEngine.Profile profile=CompositionEngine.Profile.BALANCED;
    private List<Integer> customFirst,customLast,arpNotes=List.of(60,64,67);
    private ArpMode mode=ArpMode.UP;private int octaves=1,rate=240,gate=75,bars=1,seed=1;
    private Output ownPreview;
    CompositionUi(Studio s){this.s=s;}
    void loadSettings(){
        var p=s.getSharedPreferences("smart-composition",0);
        root=Edit.clamp(p.getInt("root",0),0,11);scale=Edit.clamp(p.getInt("scale",0),0,CompositionEngine.SCALE_NAMES.length-1);
        first=Edit.clamp(p.getInt("first",0),0,6);last=Edit.clamp(p.getInt("last",4),0,6);size=Edit.clamp(p.getInt("size",3),3,5);
        invFirst=Edit.clamp(p.getInt("invFirst",0),0,size-1);invLast=Edit.clamp(p.getInt("invLast",0),0,size-1);between=Edit.clamp(p.getInt("between",2),-1,8);
        chordTicks=p.getInt("chordTicks",1920);if(!Set.of(480,960,1920,3840).contains(chordTicks))chordTicks=1920;
        profile=CompositionEngine.Profile.values()[Edit.clamp(p.getInt("profile",1),0,CompositionEngine.Profile.values().length-1)];
        mode=ArpMode.values()[Edit.clamp(p.getInt("mode",0),0,ArpMode.values().length-1)];octaves=Edit.clamp(p.getInt("octaves",1),1,4);
        rate=p.getInt("rate",240);if(!Set.of(120,160,240,320,480,960).contains(rate))rate=240;
        gate=p.getInt("gate",75);if(!Set.of(25,50,75,100).contains(gate))gate=75;bars=Edit.clamp(p.getInt("bars",1),1,8);seed=p.getInt("seed",1);
        try{String a=p.getString("customFirst",""),b=p.getString("customLast","");customFirst=a.isEmpty()?null:parse(a,true);customLast=b.isEmpty()?null:parse(b,true);arpNotes=parse(p.getString("arpNotes","60,64,67"),false);}catch(IllegalArgumentException ex){customFirst=null;customLast=null;arpNotes=List.of(60,64,67);}
    }
    void saveSettings(){
        s.getSharedPreferences("smart-composition",0).edit().putInt("root",root).putInt("scale",scale).putInt("first",first).putInt("last",last).putInt("size",size).putInt("invFirst",invFirst).putInt("invLast",invLast).putInt("between",between).putInt("chordTicks",chordTicks).putInt("profile",profile.ordinal()).putInt("mode",mode.ordinal()).putInt("octaves",octaves).putInt("rate",rate).putInt("gate",gate).putInt("bars",bars).putInt("seed",seed).putString("customFirst",customFirst==null?"":midi(customFirst)).putString("customLast",customLast==null?"":midi(customLast)).putString("arpNotes",midi(arpNotes)).apply();
    }
    void cancelSearch(){generation++;if(pending!=null){pending.cancel(true);pending=null;}if(progress!=null){SeqDialog d=progress;progress=null;if(d.isShowing())d.dismiss();}}
    void cancelPreview(){if(ownPreview!=null&&s.audition==ownPreview)s.quiet();else if(ownPreview!=null&&s.output==ownPreview)ownPreview.stopPreview();ownPreview=null;}
    void close(){closed=true;cancelSearch();cancelPreview();worker.shutdownNow();}
    private void admit(){s.editReady();req(!s.screen.roll.drum(),"Selecciona una pista melódica");}
    void menu(){
        admit();SeqDialog d=new SeqDialog(s,"COMPOSICIÓN · "+s.track().name,true);d.floating("composition");
        d.paragraph("Propuestas editables en Piano Roll · TIK 960. Elige la pista y el cursor antes de generar.");
        d.grid(List.of(SeqDialog.caption("XCHORD","Escalas y progresiones","tracks",false,this::chords),
            SeqDialog.caption("PLAY","Arpegiador por pasos","edit",false,this::arp)),2);
        d.showWindow();
    }
    private static String keys(List<Integer> n){return String.join(" · ",n.stream().map(Edit::name).toList());}
    private static String midi(List<Integer> n){return String.join(",",n.stream().map(String::valueOf).toList());}
    private static List<Integer> parse(String value,boolean chord){
        List<Integer> ns=new ArrayList<>();for(String p:value.trim().split("[,;\\s]+"))ns.add(Integer.parseInt(p));
        req(ns.size()>0&&ns.size()<=16&&ns.stream().allMatch(n->n>=1&&n<=127),"Notas MIDI 1–127; máximo 16");
        if(chord){var sorted=ns.stream().distinct().sorted().toList();req(sorted.size()>=3&&sorted.size()<=5&&Integer.bitCount(CompositionEngine.pitchMask(sorted))==sorted.size()&&sorted.size()==ns.size(),"Acorde: 3–5 alturas distintas");return sorted;}
        return List.copyOf(new LinkedHashSet<>(ns));
    }
    private List<Integer> selected(boolean chord){
        List<Plan.Note> notes=s.screen.roll.e.selected.stream().map(i->s.track().notes.get(i)).sorted(Comparator.comparingInt(Plan.Note::start)).toList();
        req(!notes.isEmpty(),"Selecciona notas en Piano Roll primero");
        return parse(midi(notes.stream().flatMap(n->n.pitches().stream()).distinct().toList()),chord);
    }
    private int start(){int at=s.screen.roll.pasteTick(Math.max(0,Math.min(Edit.END-1,s.screen.roll.cursor)));req(at<Edit.END,"Cursor fuera de proyecto");return at;}
    private String position(){int t=start();return "Compás "+(t/3840+1)+" · pulso "+(t/960%4+1)+" · tick "+t;}
    private List<Integer> voicing(boolean end){
        List<Integer> custom=end?customLast:customFirst;if(custom!=null)return custom;
        return CompositionEngine.degreeVoicing(root,scale,end?last:first,size,48,end?invLast:invFirst);
    }
    private void selectEnd(boolean end){
        SeqDialog d=new SeqDialog(s,end?"ACORDE FINAL":"ACORDE INICIAL",true);d.floating("chord-choice");
        ArrayList<SeqDialog.Card> cards=new ArrayList<>();
        for(int i=0;i<7;i++){final int ix=i;var n=CompositionEngine.degreeVoicing(root,scale,i,size,48,0);
            cards.add(SeqDialog.caption(DEG[i],keys(n),"",ix==(end?last:first)&&(end?customLast:customFirst)==null,()->{
                if(end){last=ix;customLast=null;invLast=0;}else{first=ix;customFirst=null;invFirst=0;}chords();
            }));}
        cards.add(SeqDialog.card("Usar selección","copy",()->{List<Integer> n=selected(true);if(end)customLast=n;else customFirst=n;chords();}));
        cards.add(SeqDialog.card("Notas MIDI","edit",()->s.edit("Notas MIDI del acorde",midi(voicing(end)),v->{List<Integer> n=parse(v,true);if(end)customLast=n;else customFirst=n;chords();})));
        d.grid(cards,3);d.showWindow();
    }
    private void inversion(boolean end){
        req((end?customLast:customFirst)==null,"Voicing personalizado: edita las notas MIDI");
        String[] n=new String[size];for(int i=0;i<n.length;i++)n[i]=i==0?"Fundamental":"Inversión "+i;
        s.choose("Inversión",n,i->{if(end)invLast=i;else invFirst=i;chords();});
    }
    private static String duration(int ticks){return "1/"+(3840/ticks)+(ticks==3840?" · compás":"");}
    void chords(){
        admit();saveSettings();SeqDialog d=new SeqDialog(s,"XCHORD · Progresiones",true);d.floating("chords");d.help("chords");
        d.paragraph(s.track().name+" · "+position()+" · "+CompositionEngine.SCALE_NAMES[scale]+" · "+keys(scaleNotes())+" · voicings conservados");
        String[] notes=Edit.NAMES;String[] sizes={"Tríada","Séptima","Novena"};String[] counts={"AUTO","0","1","2","3","4","5","6","7","8"};int[] ticks={480,960,1920,3840};
        String[] profiles={"Suave","Equilibrado","Tensión"};
        d.grid(List.of(
            SeqDialog.caption("Tonalidad",notes[root],"",false,()->s.choose("Fundamental",notes,i->{root=i;chords();})),
            SeqDialog.caption("Escala",CompositionEngine.SCALE_NAMES[scale],"",false,()->s.choose("Escala",CompositionEngine.SCALE_NAMES,i->{scale=i;chords();})),
            SeqDialog.caption("Inicio",keys(voicing(false)),"",false,()->selectEnd(false)),
            SeqDialog.caption("Final",keys(voicing(true)),"",false,()->selectEnd(true)),
            SeqDialog.caption("Inversión inicio",customFirst==null?""+invFirst:"Personalizado","",false,()->inversion(false)),
            SeqDialog.caption("Inversión final",customLast==null?""+invLast:"Personalizado","",false,()->inversion(true)),
            SeqDialog.caption("Intermedios",between<0?"AUTO":""+between,"",false,()->s.choose("Acordes intermedios",counts,i->{between=i-1;chords();})),
            SeqDialog.caption("Extensión",sizes[size-3],"",false,()->s.choose("Extensión diatónica",sizes,i->{size=i+3;invFirst=Math.min(invFirst,size-1);invLast=Math.min(invLast,size-1);chords();})),
            SeqDialog.caption("Perfil",profiles[profile.ordinal()],"",false,()->s.choose("Perfil armónico",profiles,i->{profile=CompositionEngine.Profile.values()[i];chords();})),
            SeqDialog.caption("Duración",duration(chordTicks),"",false,()->s.choose("Duración por acorde",Arrays.stream(ticks).mapToObj(CompositionUi::duration).toArray(String[]::new),i->{chordTicks=ticks[i];chords();}))
        ),4);
        d.grid(List.of(SeqDialog.card("Ejemplo · menor","chord",()->{root=9;scale=1;first=0;last=4;size=3;between=2;invFirst=invLast=0;customFirst=customLast=null;chordTicks=3840;chords();})),1);d.footer("Generar",this::generateChords);d.showWindow();
    }
    private List<Integer> scaleNotes(){return java.util.Arrays.stream(CompositionEngine.scale(scale)).map(x->48+root+x).boxed().toList();}
    private void generateChords()throws Exception{
        admit();List<Integer>a=voicing(false),b=voicing(true);
        int min=Math.min(a.get(0),b.get(0)),max=Math.max(a.get(a.size()-1),b.get(b.size()-1));
        req(max-min<=36,"Los extremos abarcan más de 3 octavas; conserva una disposición más compacta");
        int lo=Math.max(1,Math.min(48,min));lo=Math.max(lo,max-36);lo=Math.min(lo,min);int hi=Math.min(127,lo+36);
        Context c=s.compositionContext(start(),Edit.END,seed);
        var q=new CompositionEngine.HarmonyRequest(c,root,scale,a,b,between,size,lo,hi,profile,32,chordTicks,s.screen.roll.vel);
        generate("XCHORD",()->CompositionEngine.harmony(q).proposal());
    }
    void arp(){
        admit();saveSettings();SeqDialog d=new SeqDialog(s,"PLAY · Arpegiador",true);d.floating("arp");d.help("arp");
        d.paragraph(s.track().name+" · "+position()+" · notas de origen: "+keys(arpNotes));
        int[] rates={120,160,240,320,480,960};String[] rateNames={"1/32","1/16T","1/16","1/8T","1/8","1/4"};
        String[] modes={"UP","DOWN","UP/DOWN","ORDER","RANDOM"};
        String rateName=rateNames[java.util.Arrays.binarySearch(rates,rate)];
        String[] oct={"1","2","3","4"},gates={"25%","50%","75%","100%"},length={"1","2","3","4","5","6","7","8"};
        d.grid(List.of(
            SeqDialog.caption("Modo",modes[mode.ordinal()],"",false,()->s.choose("Modo PLAY",modes,i->{mode=ArpMode.values()[i];arp();})),
            SeqDialog.caption("Octavas",""+octaves,"",false,()->s.choose("Octavas",oct,i->{octaves=i+1;arp();})),
            SeqDialog.caption("Rate",rateName,"",false,()->s.choose("Rate",rateNames,i->{rate=rates[i];arp();})),
            SeqDialog.caption("Gate",gate+"%","",false,()->s.choose("Gate",gates,i->{gate=(i+1)*25;arp();})),
            SeqDialog.caption("Compases",""+bars,"",false,()->s.choose("Longitud",length,i->{bars=i+1;arp();})),
            SeqDialog.caption("Semilla",""+seed,"",false,()->s.edit("Semilla RANDOM",Integer.toString(seed),v->{seed=Integer.parseInt(v);arp();})),
            SeqDialog.card("Usar selección","copy",()->{arpNotes=selected(false);arp();}),
            SeqDialog.card("Notas MIDI en orden","edit",()->s.edit("Notas MIDI separadas por coma",midi(arpNotes),v->{arpNotes=parse(v,false);arp();})),
            SeqDialog.caption("Usar escala",Edit.NAMES[root]+" "+CompositionEngine.SCALE_NAMES[scale],"",false,()->{arpNotes=scaleNotes();arp();})
        ),4);d.grid(List.of(SeqDialog.card("Ejemplo · arpegio","play",()->{arpNotes=List.of(57,60,64);mode=ArpMode.UP;octaves=1;rate=240;gate=75;bars=1;arp();})),1);d.footer("Generar",this::generateArp);d.showWindow();
    }
    private void generateArp()throws Exception{
        admit();int start=start(),end=start+bars*3840;req(end<=Edit.END,"El patrón no cabe en el proyecto");
        var q=new ArpRequest(s.compositionContext(start,end,seed),arpNotes,mode,octaves,rate,gate);int vel=s.screen.roll.vel;
        generate("PLAY",()->CompositionEngine.arp(q,vel));
    }
    interface Generator{Proposal propose()throws Exception;}
    void generate(String title,Generator work){
        cancelSearch();long token=generation;SeqDialog waiting=new SeqDialog(s,"Generando "+title,true);
        waiting.paragraph("Propuesta musical local. Cierra para cancelar.");waiting.setOnDismissListener(d->{if(token==generation)cancelSearch();});progress=waiting;waiting.showWindow();
        pending=worker.submit(()->{try{
            Proposal p=work.propose();s.runOnUiThread(()->{
                if(closed||token!=generation||s.isFinishing()||s.isDestroyed())return;
                generation++;pending=null;progress=null;waiting.dismiss();s.safe(()->{s.checkComposition(p.context());showResult(title,p);});
            });
        }catch(Exception e){s.runOnUiThread(()->{if(closed||token!=generation||s.isFinishing()||s.isDestroyed())return;generation++;pending=null;progress=null;waiting.dismiss();s.msg(e.getMessage()==null?"Generación cancelada":e.getMessage());});}});
    }
    void showResult(String title,Proposal p){
        SeqDialog d=new SeqDialog(s,title+" · Propuesta",true);d.floating("proposal");if(s.dock.navigationParent==null){String parent=title.startsWith("XCHORD")?"chords":title.startsWith("PLAY")?"arp":"generative";if(s.dock.entries.containsKey(parent))s.dock.navigationParent=parent;}
        d.paragraph(p.notes().size()+" eventos · "+p.notes().stream().mapToInt(n->n.pitches().size()).sum()+" notas · no modifica el proyecto hasta insertar.");
        StringJoiner table=new StringJoiner("\n");for(int i=0;i<Math.min(p.notes().size(),16);i++){var n=p.notes().get(i);table.add((i+1)+". "+keys(n.pitches())+"   ·   "+n.length()+" ticks");}
        if(p.notes().size()>16)table.add("… "+(p.notes().size()-16)+" eventos más");
        d.paragraph(table.toString());
        LinearLayout row=new LinearLayout(d.getContext());
        TextView listen=d.button("Escuchar",true),stop=d.button("Detener escucha",false);
        listen.setEnabled(s.tablet()&&s.screen.roll.listen);listen.setAlpha(listen.isEnabled()?1f:.55f);
        listen.setOnClickListener(v->s.safe(()->{cancelPreview();ownPreview=s.previewComposition(p);}));
        stop.setOnClickListener(v->cancelPreview());
        row.addView(listen,new LinearLayout.LayoutParams(0,-2,1));row.addView(stop,new LinearLayout.LayoutParams(0,-2,1));d.add(row);
        if(!listen.isEnabled())d.paragraph("Escucha disponible en la tablet autorizada si está activada en Ajustes.");
        d.footer("Insertar",()->s.insertComposition(p));
        d.setOnDismissListener(v->{cancelPreview();if(s.screen!=null){s.screen.invalidate();s.screen.post(()->s.screen.requestFocus());}});
        d.showWindow();
    }
}
