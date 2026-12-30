// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;

final class Desk extends View {
    final Studio s;final Roll roll;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final ArrayList<Zone> zones=new ArrayList<>();
    record Zone(RectF r,Studio.Action a,String help,Studio.Action hold){}
    int fg,bg,card,line,accent,muted;
    Desk(Studio s){super(s);this.s=s;roll=new Roll(this);mixerPanel=new MixerPanel(this);setContentDescription("SEQTIK Studio · pistas y transporte");}
    void zone(float x,float y,float w,float h,Studio.Action a){zone(x,y,w,h,a,null);}
    void zone(float x,float y,float w,float h,Studio.Action a,String help){zone(x,y,w,h,a,help,null);}
    void zone(float x,float y,float w,float h,Studio.Action a,String help,Studio.Action hold){zones.add(new Zone(new RectF(x,y,x+w,y+h),a,help,hold));}
    String helpFor(String icon){
        return switch(icon){
            case "icon:select" -> "Selección · selecciona notas para editar.";
            case "icon:draw" -> "Lápiz · añade notas en la cuadrícula.";
            case "icon:trash" -> "Borrar nota · herramienta persistente: toca una nota para borrarla.";
            case "icon:delete" -> "Eliminar selección · suprime las notas seleccionadas una sola vez.";
            case "icon:cut" -> "Dividir nota · tijeras: divide al tocar. Cortar al portapapeles: menú Grupo o principal.";
            case "icon:copy" -> "Copiar · copia notas seleccionadas al portapapeles.";
            case "icon:paste" -> "Pegar · toca el destino en la cuadrícula; vuelve a pulsar para cancelar.";
            case "icon:duplicate" -> "Duplicar · repite la selección a continuación, sin alterar los originales.";
            case "icon:loop" -> "Bucle · repite los compases utilizados.";
            case "icon:save" -> "Guardar · elige o reutiliza un destino local.";
            case "icon:home" -> "Inicio · vuelve al inicio del proyecto.";
            case "↶","icon:undo" -> "Deshacer · recupera la edición anterior.";
            case "↷","icon:redo" -> "Rehacer · recupera la edición deshecha.";
            case "⊞" -> "Nuevo · crea un proyecto vacío tras confirmar.";
            case "▱" -> "Abrir · abre un proyecto guardado en el dispositivo.";
            case "▦" -> "Cuadrícula · muestra u oculta las subdivisiones.";
            case "◎" -> "Snap · ajusta la edición a la figura musical.";
            case "⛶","Todo" -> "Vista completa · muestra 32 compases.";
            case "−" -> "Reducir ampliación.";
            case "+" -> "Añadir pista o ampliar, según la posición.";
            case "■" -> "Stop · detiene el transporte.";
            case "▶" -> "Play · inicia o reanuda.";
            case "Ⅱ" -> "Pause · pausa la reproducción.";
            case "icon:follow" -> "Seguimiento · sigue el cabezal durante PLAY. Si desplazas el editor, toca este botón para reanudarlo.";
            case "M" -> "Mute · silencia esta pista.";
            case "S" -> "Solo · escucha las pistas en solo.";
            case "Q" -> "Cuantizar · ajusta los inicios seleccionados.";
            case "Multi" -> "Selección acumulativa · toca notas o arrastra un rectángulo desde una zona vacía.";
            case "16","32" -> "Resolución Drum Grid · pasos por compás.";
            case "Escucha" -> "Preescucha · activa o desactiva la audición al editar.";
            case "Insertar" -> "Insertar · introduce notas desde el teclado.";
            default -> icon.startsWith("Grupo")?"Grupo · selecciona todas, copia, duplica, corta, elimina y modifica duración o velocidad.":icon.replace("icon:","")+" · control contextual.";
        };
    }
    void box(Canvas c,float x,float y,float w,float h,int color){
        p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x,y,x+w,y+h,s.appearance.current.radius(),s.appearance.current.radius(),p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(line);c.drawRoundRect(x,y,x+w,y+h,s.appearance.current.radius(),s.appearance.current.radius(),p);
    }
    void text(Canvas c,String v,float x,float y,int size,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size*s.appearance.current.textScale()/100f);p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(size>=15);c.drawText(v,x,y+size*.34f,p);
    }
    void stroke(Canvas c,int color,float... xy){
        p.setStrokeWidth(2);p.setColor(color);p.setStyle(Paint.Style.STROKE);
        for(int i=2;i<xy.length;i+=2)c.drawLine(xy[i-2],xy[i-1],xy[i],xy[i+1],p);
    }
    void key(Canvas c,float x,float y,float w,String icon,boolean selected,Studio.Action a){
        boolean topBar=y<=93; if(!topBar)box(c,x-w/2,y-17,w,34,selected?accent:card);
        int ink=selected?(topBar?accent:s.appearance.current.onAccent()):topBar?s.appearance.current.color("icons"):fg;
        if(icon.startsWith("icon:")){drawIcon(c,icon.substring(5),x,y,ink);}
        else if(icon.equals("▱"))stroke(c,fg,x-12,y+8,x-12,y-9,x-3,y-9,x,y-6,x+11,y-6,x+11,y-3,x-8,y-3,x-12,y+8,x+9,y+8,x+14,y-3,x+11,y-3);
        else if(icon.equals("▤"))stroke(c,fg,x-10,y+10,x-10,y-10,x+6,y-10,x+10,y-6,x+10,y+10,x-10,y+10,x-5,y+10,x-5,y+1,x+5,y+1,x+5,y+10);
        else text(c,icon,x,y,icon.length()>4?16:21,ink);zone(x-w/2,y-21,w,42,a,icon.equals("+")?(x<80?"Añadir pista · hasta 16 pistas.":"Ampliar · duplica el zoom visual."):helpFor(icon));
    }
    void drawIcon(Canvas c,String name,float x,float y,int color){
        c.save();c.translate(x,y);
        switch(name){
            case "select" -> stroke(c,color,-10,-12,-10,11,-4,5,1,13,5,10,0,2,10,2,-10,-12);
            case "draw" -> {stroke(c,color,-10,9,-7,0,7,-12,12,-7,-2,7,-10,9);stroke(c,color,4,-9,9,-4);}
            case "trash" -> {stroke(c,color,-11,-7,11,-7);stroke(c,color,-5,-11,5,-11,5,-7);stroke(c,color,-9,-5,-7,11,7,11,9,-5);stroke(c,color,-3,-3,-3,8);stroke(c,color,3,-3,3,8);}
            case "delete" -> {stroke(c,color,-12,-12,12,-12,12,12,-12,12,-12,-12);stroke(c,color,-6,-6,6,6);stroke(c,color,6,-6,-6,6);}
            case "cut" -> {stroke(c,color,-6,5,11,-12);stroke(c,color,6,5,-11,-12);c.drawCircle(-7,8,4,p);c.drawCircle(7,8,4,p);}
            case "copy" -> {stroke(c,color,-12,-7,2,-7,2,12,-12,12,-12,-7);stroke(c,color,-6,-10,-6,-12,10,-12,10,7,5,7);}
            case "paste" -> {stroke(c,color,-9,-8,-9,12,9,12,9,-8,5,-8,5,-12,-5,-12,-5,-8,-9,-8);stroke(c,color,-5,0,5,0);stroke(c,color,-5,5,5,5);}
            case "duplicate" -> {stroke(c,color,-12,-7,2,-7,2,12,-12,12,-12,-7);stroke(c,color,-6,-10,-6,-12,10,-12,10,-2);stroke(c,color,8,2,8,12);stroke(c,color,3,7,13,7);}
            case "undo" -> {stroke(c,color,-4,-11,-12,-3,-4,5);stroke(c,color,-12,-3,3,-3);p.setStyle(Paint.Style.STROKE);c.drawArc(-6,-3,12,11,-90,180,false,p);}
            case "redo" -> {stroke(c,color,4,-11,12,-3,4,5);stroke(c,color,12,-3,-3,-3);p.setStyle(Paint.Style.STROKE);c.drawArc(-12,-3,6,11,90,180,false,p);}
            case "loop" -> {stroke(c,color,-11,-2,-11,-8,9,-8,5,-12,9,-8,5,-4);stroke(c,color,11,2,11,8,-9,8,-5,12,-9,8,-5,4);}
            case "save" -> {stroke(c,color,-11,-11,8,-11,11,-8,11,11,-11,11,-11,-11);stroke(c,color,-5,-11,-5,-3,5,-3,5,-11);stroke(c,color,-6,11,-6,2,6,2,6,11);}
            case "home" -> {stroke(c,color,-10,-11,-10,11);stroke(c,color,9,-10,-6,0,9,10,9,-10);}
            case "follow" -> {stroke(c,color,-11,-5,-11,-11,-5,-11);stroke(c,color,5,-11,11,-11,11,-5);stroke(c,color,11,5,11,11,5,11);stroke(c,color,-5,11,-11,11,-11,5);stroke(c,color,-12,0,12,0);}
            default -> text(c,name,0,0,15,color);
        }
        c.restore();
    }
    void mark(Canvas c,int i,float x,float y,int color){
        InstrumentIcon.draw(c,p,s.project.tracks.get(i),x,y,color);
    }
    /** Both musical timelines use the same markers, colors and bounds. Cursor
        is the actual transport position when active, editing cursor at rest. */
    static int endingColor(boolean light){return light?0xff285fae:0xff78bfff;}
    void timelineMarkers(Canvas c,float left,float right,float top,float bottom,float head,float limit,boolean hasEnd){
        c.save();c.clipRect(left,top,right,bottom);
        if(hasEnd&&limit>=left&&limit<=right){
            float end=Math.max(left+1,Math.min(right-1,limit));int color=endingColor(s.light);
            for(float y=top+11;y<bottom;y+=11)stroke(c,color,end,y,end,Math.min(bottom,y+6));
            p.setStyle(Paint.Style.FILL);p.setColor(color);Path marker=new Path();
            float y=hasEnd&&head>=left&&head<=right&&Math.abs(head-limit)<2?top+11:top;
            marker.moveTo(end,y);marker.lineTo(Math.max(left,end-6),y+5);marker.lineTo(end,y+10);marker.lineTo(Math.min(right,end+6),y+5);marker.close();c.drawPath(marker,p);
        }
        if(head>=left&&head<=right){
            float x=Math.max(left+1,Math.min(right-1,head));stroke(c,accent,x,top+10,x,bottom);
            p.setStyle(Paint.Style.FILL);p.setColor(accent);Path marker=new Path();
            marker.moveTo(Math.max(left,x-7),top);marker.lineTo(Math.min(right,x+7),top);marker.lineTo(x,top+10);marker.close();c.drawPath(marker,p);
        }
        c.restore();
    }
    void tools(Canvas c){
        if(roll.mode==Roll.MIXER){
            
            text(c,"MIXER · volumen, panorama, Mute y Solo",231,72,16,fg);
            text(c,"Medidores de nivel y pico · MASTER L/R",836,72,14,muted);
            return;
        }
        key(c,36,73,47,"+",false,()->{s.idle();req(s.project.arrangement==null,"Elimina o materializa clips antes de añadir pista");req(s.project.tracks.size()<16,"Máximo 16 pistas");s.remember();
            s.project.tracks.add(new Track("Pista "+(s.project.tracks.size()+1),0));roll.lane(s.project.tracks.size()-1);s.instrument();});
        key(c,123,73,46,"▦",s.grid,()->s.grid=!s.grid);
        int[] steps={3840,1920,960,480,240,120};
        for(int i=0;i<6;i++){int n=steps[i];int x=193+i*47;
            boolean selected=s.step==n;
            int color=selected?accent:fg;
            p.setColor(color);p.setStrokeWidth(2);p.setStyle(i<=1?Paint.Style.STROKE:Paint.Style.FILL);
            c.drawOval(x-8,75,x+4,82,p);
            if(i>0)stroke(c,color,x+4,78,x+4,63);
            for(int j=0;j<i-2;j++)stroke(c,color,x+4,63+j*4,x+10,67+j*4);
            zone(x-22,53,44,40,()->s.step=n,"Duración musical · 1/"+(3840/n));}
        key(c,495,73,44,"◎",s.snap,()->s.snap=!s.snap);
        key(c,535,73,32,"⛶",false,()->{if(roll.mode<=Roll.DRUMS)roll.fullView();});
        key(c,570,73,42,"−",false,()->roll.zoom(false));
        float pc=roll.percent();
        stroke(c,muted,608,73,735,73);p.setStyle(Paint.Style.FILL);p.setColor(accent);
        c.drawCircle(608+(float)(Math.log(pc/25)/Math.log(64))*127,73,7,p);
        zone(602,53,138,40,()->zoomAt(tap),"Zoom horizontal · escala visual independiente de la música.");
        text(c,Math.round(pc)+"%",773,73,15,fg);
        zone(744,53,56,40,()->{if(roll.mode<=Roll.DRUMS)roll.resetZoom();},"Zoom · restablece al 100 %.");
        key(c,830,73,42,"+",false,()->roll.zoom(true));
        editTools(c);
    }
    // Editing toolbar (G43). The ten actions share one ordered definition;
    // clipboard actions are visually grouped, rather than a second header key.
    static final String[] EDIT_ICONS={"icon:select","icon:draw","icon:trash","icon:cut","icon:copy","icon:paste","icon:duplicate","icon:delete","icon:undo","icon:redo"};
    static float editX(int i){return 876+i*42;}
    boolean editEnabled(int i){
        if(!s.canEdit())return false;
        return switch(i){
            case 4,6,7 -> !roll.e.selected.isEmpty();
            case 5 -> !roll.e.clip.isEmpty();
            case 8 -> !s.undo.isEmpty();
            case 9 -> !s.redo.isEmpty();
            default -> i>=0&&i<4;
        };
    }
    boolean editActive(int i){
        return editEnabled(i)&&(i<4&&s.tool==i||i==5&&s.tool==4);
    }
    void editTools(Canvas c){
        // Three independent enclosures: editing modes (1–4), clipboard and
        // selection actions (5–8), history (9–10). Centers, 40×40 hit zones,
        // enabled states and long-press help remain exactly where they were.
        for(int i=0;i<EDIT_ICONS.length;i++){
            int k=i;float x=editX(i);
            boolean enabled=editEnabled(i),selected=editActive(i);
            int color=selected?accent:enabled?s.appearance.current.color("icons"):muted;
            drawIcon(c,EDIT_ICONS[i].substring(5),x,73,color);
            String help=helpFor(EDIT_ICONS[i]);
            if(!enabled)help+=s.output!=null?" · Detén la reproducción.":i==5?" · Portapapeles vacío.":i==8||i==9?" · Sin historial.":" · Selecciona notas primero.";
            zone(x-20,53,40,40,()->tool(k),help);
        }
        // One visual pixel in each existing 2-px physical gap, not a zone.
        for(int boundary:new int[]{3,7}){
            float x=(editX(boundary)+editX(boundary+1))/2;
            p.setStyle(Paint.Style.STROKE);p.setColor(muted);p.setStrokeWidth(1);
            c.drawLine(x,49,x,97,p);
        }
    }
    void tool(int k)throws Exception{
        if(!editEnabled(k))return; // reject even a stale/disabled touch zone
        s.editReady();s.record=false;
        if(k>=8){
            if(s.tool==4)s.tool=0;
            s.history(k==8);return;
        }
        if(k==5){
            if(s.tool==4){s.tool=0;s.msg("Pegado cancelado");return;}
            // Pistas accepts an explicit row/time destination; only the
            // keyboard lacks a timeline to select the destination.
            if(roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);
            s.tool=4;s.msg("Pegar · toca el destino");return;
        }
        if(k<4){
            if(roll.mode==Roll.ARRANGE||roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)
                roll.open(k==3?Roll.PIANO:roll.drum()?Roll.DRUMS:Roll.PIANO);
            s.tool=k;if(k!=0)roll.multi=false;return;
        }
        // Momentary commands operate on the selected cohort, including in
        // Pistas where a group selected in its editor remains selected.
        if(s.tool==4)s.tool=0;
        if(k==4){roll.e.copy();s.msg("Copiado · usa pegar");}
        else if(k==6)roll.e.duplicate(s.snap?roll.pasteUnit():0);
        else if(k==7)roll.e.remove();
    }
    void cutSelection()throws Exception{
        s.editReady();roll.e.cut();
        if(roll.mode==0||roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);
        s.tool=4;s.msg("Cortado · toca para pegar");
    }
    void newProject(){
        s.idle();s.choose("Nuevo proyecto",new String[]{"Crear proyecto vacío"},i->s.safe(()->{s.newProject();}));
    }
    void settings(){
        SeqDialog d=new SeqDialog(s,"Ajustes",true);
        d.label("INTERFAZ Y ENTRADA");
        // Both actual switches are in the first visible row. They do not
        // close the settings window and retain independent state.
        d.paired(d.toggleControl("Escucha previa",roll.listen,s::setPreview),
            d.toggleControl("Pantalla completa",s.isFullscreen(),on->{if(s.isFullscreen()!=on)s.toggleFullscreen();}));
        d.label("Apariencia");d.grid(List.of(SeqDialog.card("Temas y apariencia","theme",s.appearance::menu),SeqDialog.card("Dock y paneles","settings",()->s.dock.settings())),2);
        android.widget.TextView velocity=d.text("Velocidad de entrada · "+roll.vel,16,d.fg,true);
        d.add(velocity);android.widget.SeekBar seek=d.seek(1,127,roll.vel);d.add(seek);
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(android.widget.SeekBar bar,int v,boolean user){if(user){s.setEntryVelocity(v+1);velocity.setText("Velocidad de entrada · "+roll.vel);}}
            public void onStartTrackingTouch(android.widget.SeekBar bar){}
            public void onStopTrackingTouch(android.widget.SeekBar bar){}
        });
        d.label("Notas de la misma altura");
        d.grid(java.util.stream.IntStream.range(0,4).mapToObj(i->SeqDialog.caption(Overlap.LABELS[i],"","edit",s.overlap.ordinal()==i,()->{s.overlapMode(Overlap.Mode.values()[i]);d.dismiss();settings();})).toList(),4);
        d.help("overlap");
        d.label("INSTRUMENTOS");
        d.grid(List.of(SeqDialog.card("Instrumento y parámetros","params",s::instrument),
            SeqDialog.card("Añadir pista DRUMS","DRUM",s::addDrumKit),
            SeqDialog.card("Copias locales","save",s::projectBackups)),3);
        // X and Android Back are sufficient; no second close button.
        d.showWindow();
    }
    void trackMenu(){
        SeqDialog d=new SeqDialog(s,"Gestión y selección de pistas",true);
        d.grid(List.of(SeqDialog.card("Seleccionar pista","tracks",()->s.pickTrack(roll::lane)),
            SeqDialog.card("Pistas anteriores","prev",()->s.first=Math.max(0,s.first-6)),
            SeqDialog.card("Pistas siguientes","next",()->s.first=Math.min(Math.max(0,s.project.tracks.size()-6),s.first+6)),
            SeqDialog.optional("Renombrar pista activa","edit",s.output==null,s.output!=null?"Detén PLAY":s.track().name,()->s.renameTrack(s.lane))),3);
        d.showWindow();
    }
    void menu(){
        SeqDialog d=new SeqDialog(s,"SEQTIK STUDIO · "+s.slot,true);d.floating("menu");
        d.paragraph(s.projectLocation+" · "+s.projects.statusNow());d.label("PROYECTO");
        d.grid(List.of(SeqDialog.card("Nuevo","new",this::newProject),
            SeqDialog.card("Abrir","open",()->s.files(false)),
            SeqDialog.card("Guardar","save",()->s.files(true)),
            SeqDialog.card("Guardar como","save",s::saveAs),
            SeqDialog.card("Copias locales","open",s::projectBackups),
            SeqDialog.card("Panic","stop",s::panic),
            SeqDialog.card("Proyectos","open",s::projectsMenu),
            SeqDialog.caption("Pistas","Gestión y selección","tracks",false,this::trackMenu)),4);
        d.label("EDICIÓN");
        d.grid(List.of(SeqDialog.card("Instrumento","params",s::instrument),
            SeqDialog.optional("Cortar selección","cut",editEnabled(6),!s.canEdit()?"Edición no disponible":"Selecciona notas",()->{if(editEnabled(6))cutSelection();}),
            SeqDialog.optional("Pegar","paste",editEnabled(5),!s.canEdit()?"Edición no disponible":"Portapapeles vacío",()->tool(5)),
            SeqDialog.optional("Duplicar","duplicate",editEnabled(6),!s.canEdit()?"Edición no disponible":"Selecciona notas",()->tool(6))),4);
        d.label("COMPOSICIÓN");
        d.grid(List.of(SeqDialog.optional("XCHORD","tracks",s.canEdit()&&!roll.drum(),"Pista melódica editable",s.composition::chords),
            SeqDialog.optional("PLAY · Arpegiador","edit",s.canEdit()&&!roll.drum(),"Pista melódica editable",s.composition::arp),
            SeqDialog.optional("Ritmo / Generative","edit",s.output==null,"Detén PLAY",s.rhythm::menu),
            SeqDialog.optional("Song Arranger","tracks",s.output==null,"Detén PLAY",s.arranger::menu),
            SeqDialog.optional("Automatización","params",s.output==null,"Detén PLAY",s.automationUi::menu),
            SeqDialog.optional("Producción local","save",s.output==null,"Detén PLAY",s.production::menu),
            SeqDialog.card("FM1 Connect","tracks",s.connect::menu),
            SeqDialog.card("Universe Connect","tracks",s.universe::menu),
            SeqDialog.card("Live Performance","play",s.universe::live),SeqDialog.card("Performance Pad","DRUM",s.pads::menu)),4);
        d.label("SISTEMA");
        d.grid(List.of(SeqDialog.card("Apariencia y temas","theme",s.appearance::menu),
            SeqDialog.caption("Recursos","Rendimiento","resources",false,s::metrics),
            SeqDialog.card("Ayuda","help",this::help),
            SeqDialog.card("Ajustes","settings",this::settings)),4);
        d.showWindow();
    }
    void help(){
        s.notice("SEQTIK Studio · GUI R13",
            "Pulsa una fila para editar, toca su nombre para elegir sonido o mantén pulsado el nombre para renombrarla sin cambiar el instrumento. Lápiz añade notas. Una nota: arrastra el cuerpo para mover y los tiradores visibles para cambiar duración. Un grupo: arrastra cualquiera de sus notas para moverlas juntas; duración colectiva solo desde Grupo. Multi agrupa notas y Q ajusta el inicio a la figura. Copia y toca el destino. Piano: dos dedos para desplazar vista o pellizcar; barra lateral recorre las notas MIDI. Los botones Oct siguen disponibles. Mantén un icono para ver su ayuda. Menú → Panic libera las notas y detiene el transporte. Menú → Cortar selección, Pegar o Duplicar. Arrastra el potenciómetro VEL hacia arriba/abajo; doble toque restaura 96. ⋯ abre edición por nota. En DRUM toca un paso o ajusta su velocidad.\n\nTeclado permite escuchar, insertar por figura o grabar con REC. Arma antes de Play. Baja el volumen antes de tocar. Pistas: arrastra los mandos hacia arriba/abajo y toca o desliza las barras FX. Se aplican durante Play en pistas nativas activas. Usa FX para plegar el panel. Cuatro partes y ocho voces nativas compartidas.");
    }
    void header(Canvas c,int tick){
        p.setStyle(Paint.Style.FILL);p.setColor(card);c.drawRect(0,0,1280,48,p);text(c,"☰",35,24,24,fg);zone(0,0,68,48,this::menu,"Menú · funciones generales y ayuda.");
        stroke(c,accent,74,24,80,24,85,13,91,34,96,18,101,25,109,25);
        text(c,"SEQTIK",159,24,23,fg);text(c,"STUDIO",261,24,23,accent);
        text(c,s.projects.dirty()?"●":"○",337,24,17,s.projects.dirty()?0xffffb45c:accent);zone(313,0,49,48,s::projectsMenu,"Proyecto · "+s.projects.state());
        key(c,390,24,45,"⊞",false,this::newProject);
        key(c,444,24,45,"▱",false,()->s.files(false));key(c,498,24,45,"icon:save",false,()->s.files(true));
        key(c,604,24,84,"♪ "+s.project.bpm,false,()->{s.idle();s.slider("Tempo",30,300,s.project.bpm,v->{s.remember();s.project.bpm=v;});});
        key(c,684,24,42,"■",oStopped(),s::stop);
        boolean playing=s.output!=null&&!s.output.stop&&!s.output.pause;
        key(c,738,24,49,playing?"Ⅱ":"▶",playing,s::play);
        text(c,s.record?"REC":"●",788,24,s.record?16:26,0xffff4444);zone(766,0,44,48,s::arm,"REC · arma o desarma captura.");
        key(c,837,24,47,"icon:loop",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;});
        text(c,String.format(Locale.ROOT,"%03d.%d.%d",tick/3840+1,tick/960%4+1,tick/240%4+1),914,24,19,fg);zone(863,0,97,48,s::home,"Posición · vuelve al inicio.");
        int used=s.project.usedBars();text(c,(s.project.arrangement!=null&&s.project.arrangement.enabled?"CLIPS ":"")+used+"c · "+String.format(Locale.ROOT,"%.1fs",used*240.0/s.project.bpm),993,24,13,fg);zone(968,0,61,48,()->s.msg(used+" compases · "+stringDuration(used)));
        Output o=s.output;
        text(c,ResourcePanel.headerStatus(o),1098,24,15,fg);
        drawIcon(c,"follow",1175,24,s.follow&&!roll.manualNavigation?accent:muted);
        zone(1151,3,48,42,s::followHead,helpFor("icon:follow"));zone(1040,0,100,48,s::metrics,"Recursos · diagnóstico de CPU, voces, memoria y audio.");
        text(c,"⚙",1245,24,26,fg);zone(1210,0,70,48,this::settings,"Ajustes · tema, preescucha e instrumentos.");
    }
    String stringDuration(int bars){return String.format(Locale.ROOT,"%.1f s",bars*240.0/s.project.bpm);}
    boolean oStopped(){return s.output==null||s.output.stop;}
    void zoomAt(float x){if(roll.mode>Roll.DRUMS)return;roll.setPercent((float)(25*Math.pow(64,Math.max(0,Math.min(1,(x-608)/127)))));}
    float tap;
    static final int[] TRACK_DARK={0xfff0a34a,0xffed779b,0xff66d3bb,0xffb3df5e,0xff85baff,0xffd5a5ff,0xffffd66b,0xff80dce5};
    static final int[] TRACK_LIGHT={0xffa65b07,0xffb22e60,0xff087964,0xff58760e,0xff275ea7,0xff7954aa,0xff926700,0xff087985};
    int trackColor(int lane){return s.appearance.current.color("track"+(lane%8));}
    float laneTop(){return 137;}
    float laneBottom(){return s.panelExpanded?514:655;}
    float laneHeight(){return (laneBottom()-laneTop())/6;}
    RectF arrangeNoteBox(Note n,int pitch,float center,float height){
        float unit=1020f/roll.span(),left=248+(n.start()-roll.viewStart())*unit;
        float yy=center+Math.max(-height*.33f,Math.min(height*.33f,(60-pitch)*.8f));
        return new RectF(left,yy-5,left+Math.max(2,n.length()*unit),yy+5);
    }
    void lanes(Canvas c,int tick){
        int start=roll.viewStart(),span=roll.span();
        float unit=1020f/span,bottom=laneBottom(),h=laneHeight();
        box(c,10,laneTop(),229,bottom-laneTop(),card);box(c,246,laneTop(),1024,bottom-laneTop(),card);
        for(int at=((start+3839)/3840)*3840;at<start+span;at+=3840){
            float x=248+(at-start)*unit;
            if(span<=8*3840||at/3840%Math.max(1,span/(8*3840))==0)text(c,""+(at/3840+1),x+12,124,14,fg);
        }
        for(int j=0;j<6&&j+s.first<s.project.tracks.size();j++){
            int i=j+s.first;float y=laneTop()+(j+.5f)*h,top=y-h/2;Track t=s.project.tracks.get(i);
            boolean selected=i==s.lane;
            if(selected)box(c,11,top,1257,h,s.light?0xffffe8d0:0xff253900);
            // Grid over row background, including the selected track.
            if(s.grid){int spacing=Roll.gridStep(span,Math.min(240,s.step),1020);
                for(int at=((start+spacing-1)/spacing)*spacing;at<start+span;at+=spacing){
                    float xx=248+(at-start)*unit;
                    p.setStyle(Paint.Style.STROKE);p.setColor(Roll.gridColor(at,s.appearance.current));p.setStrokeWidth(Roll.gridWidth(at));c.drawLine(xx,top+1,xx,top+h-1,p);
                }
            }
            mark(c,i,34,y,trackColor(i));
            text(c,t.name.substring(0,Math.min(11,t.name.length())),107,y-10,16,fg);
            String sound=t.pcm()?"PCM "+t.root:s.instrumentName(t.id);
            text(c,sound,107,y+10,13,muted);
            zone(10,top,150,h,()->{roll.lane(i);s.instrument();},
                s.output==null?"Pista · toca para elegir instrumento, mantén pulsado para renombrar.":"Pista · cambiar motor requiere STOP; parámetros activos en PLAY.",
                s.output==null?()->s.renameTrack(i):null);
            for(int k=0;k<2;k++){
                boolean mute=k==0;int x=181+36*k;
                box(c,x-15,y-17,30,34,line);
                if(mute)text(c,"M",x,y,16,t.mute?accent:fg);
                else{
                    stroke(c,t.solo?accent:fg,x-8,y,x-8,y+6,x-5,y+6,x-5,y);
                    c.drawArc(x-8,y-7,x+8,y+9,180,180,false,p);
                    stroke(c,t.solo?accent:fg,x+8,y,x+8,y+6,x+5,y+6,x+5,y);
                }
                zone(x-17,top,34,h,()->s.toggleMix(i,mute));
            }
            stroke(c,line,246,y+h/2-1,1269,y+h/2-1);
            c.save();c.clipRect(248,top,1268,top+h);
            RectF cohort=null;
            for(int k=0;k<t.notes.size();k++){
                Note n=selected&&roll.drag==6&&roll.groupPreview!=null?roll.groupPreview.get(k):t.notes.get(k);
                boolean marked=selected&&roll.e.selected.contains(k);
                int fill=marked?s.appearance.current.color("note"):trackColor(i);
                for(int pitch:n.pitches()){
                    RectF b=arrangeNoteBox(n,pitch,y,h);
                    float w=b.width(),gap=Math.min(2,w*.16f);
                    p.setStyle(Paint.Style.FILL);p.setColor(fill);
                    c.drawRoundRect(b.left+gap/2,b.top,b.right-gap/2,b.bottom,2,2,p);
                    if(w>41&&h>30)text(c,Edit.name(pitch),b.centerX(),b.centerY(),10,Color.luminance(fill)>.179f?Color.BLACK:Color.WHITE);
                    if(marked){
                        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(roll.groupError==null?accent:0xffe05555);
                        c.drawRoundRect(b.left+gap/2,b.top,b.right-gap/2,b.bottom,2,2,p);
                        if(b.intersect(248,top,1268,top+h)){
                            if(cohort==null)cohort=b;else cohort.union(b);
                        }
                    }
                }
            }
            if(cohort!=null&&roll.e.selected.size()>1){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(roll.groupError==null?accent:0xffe05555);
                p.setPathEffect(new DashPathEffect(new float[]{6,4},0));c.drawRect(cohort,p);p.setPathEffect(null);
            }
            c.restore();
            zone(248,top,1020,h,()->{
                if(s.record){s.capture(i);return;}
                int selectedTick=Edit.clamp(start+(int)((tap-248)/unit),0,Edit.END-1);
                if(s.tool==4&&s.canEdit()){
                    if(i!=s.lane)roll.lane(i);
                    roll.pasteAt(roll.pasteTick(selectedTick));return;
                }
                roll.lane(i);
                if(!s.canEdit())return;
                roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);roll.setStart(selectedTick/3840*3840);roll.cursor=selectedTick;
            });
        }
        float limit=248+(s.project.usedBars()*3840-start)*unit;
        float x=248+(tick-start)*unit;
        timelineMarkers(c,248,1268,laneTop(),bottom,x,limit,s.project.usedBars()>0);
    }
    int fx(int i){
        if(s.track().pcm())return -1;
        if(Dsp008Catalog.candidate(s.track().id))return i<4&&Dsp008Catalog.param(s.track().id,i)!=null?i:-1;
        return switch(i){
            case 0,1 -> switch(s.track().id>>8){case 0->4+i;case 6->5+i;case 11->2+i;default->-1;};
            case 2 -> 12;
            case 3 -> roll.drum()?3:9;
            case 4 -> 14;
            case 5 -> 15;
            default -> 13;
        };
    }
    void adjust(int i){int k=fx(i);if(k<0)s.msg("No disponible para este instrumento");else s.inspect(k);}
    int value(int param){return param<0?Track.DEFAULT:s.directValue(s.lane,param);}
    record Adjust(RectF bounds,int index,boolean bar){}
    final ArrayList<Adjust> adjusts=new ArrayList<>();
    Adjust dragging;int dragPointer=-1,dragLane,dragStart;float dragY;boolean snapSaved,gestureCaptured;
    void directZone(float x,float y,float w,float h,int index,boolean bar){
        if(index>=0)adjusts.add(new Adjust(new RectF(x,y,x+w,y+h),index,bar));
    }
    void change(float x,float y){
        if(dragging==null)return;
        var cp=Dsp008Catalog.param(s.project.tracks.get(dragLane).id,dragging.index);
        int n=cp!=null?Edit.clamp(dragStart+Math.round((dragY-y)*(cp.max()-cp.min())/180f),cp.min(),cp.max()):dragging.bar?Edit.clamp(Math.round((x-966)*127/160),0,127):
            Edit.clamp(dragStart+Math.round((dragY-y)*.7f),0,127);
        if(n==s.directValue(dragLane,dragging.index))return;
        if(!s.canDirect(dragLane)){dragging=null;return;}
        s.safe(()->{s.direct(dragLane,dragging.index,n,!snapSaved);snapSaved=true;});
    }
    boolean adjustTouch(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            gestureCaptured=false;
            float x=e.getX()*1280/getWidth(),y=e.getY()*720/getHeight();
            for(Adjust z:adjusts)if(z.bounds.contains(x,y)){
                gestureCaptured=true;
                if(!s.canDirect(s.lane)){s.msg("Pista no activa o transporte en preparación/pausa");return true;}
                dragging=z;dragLane=s.lane;dragPointer=e.getPointerId(0);dragY=y;
                dragStart=value(z.index);snapSaved=false;
                if(z.bar)change(x,y);
                invalidate();return true;
            }
        }
        if(dragging==null){boolean was=gestureCaptured;if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)gestureCaptured=false;return was;}
        if(a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){dragging=null;dragPointer=-1;invalidate();return true;}
        int i=e.findPointerIndex(dragPointer);
        if(i>=0&&(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP))
            change(e.getX(i)*1280/getWidth(),e.getY(i)*720/getHeight());
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){dragging=null;dragPointer=-1;if(a==MotionEvent.ACTION_UP)gestureCaptured=false;invalidate();}
        return true;
    }
    String pending(int param){return s.pendingParams.containsKey(s.lane*16+param)?" · …":"";}
    void panel(Canvas c){
        final int y0=522;
        box(c,10,y0,1260,134,card);
        for(int i=0;i<4;i++){
            int x=62+i*85;stroke(c,line,x,y0+16,x,y0+16);p.setStrokeWidth(5);c.drawArc(x-24,y0+17,x+24,y0+65,145,250,false,p);
            int param=fx(i),v=value(param);
            if(v!=Track.DEFAULT){p.setColor(accent);var cp=Dsp008Catalog.param(s.track().id,param);float fraction=cp==null?v/127f:(v-cp.min())/(float)(cp.max()-cp.min());float sweep=Math.max(0,Math.min(250,fraction*250));c.drawArc(x-24,y0+17,x+24,y0+65,145,sweep,false,p);
                double a=Math.toRadians(145+sweep);p.setStyle(Paint.Style.FILL);c.drawCircle(x+24*(float)Math.cos(a),y0+41+24*(float)Math.sin(a),4,p);}
            var cp=Dsp008Catalog.param(s.track().id,param);if(!Dsp008Catalog.candidate(s.track().id)||cp!=null)text(c,(cp!=null?cp.name():new String[]{"Filtro","Reson.","Drive","Decay"}[i])+(param<0?" N/D":" "+v+pending(param)),x,y0+100,14,param<0?muted:fg);
            directZone(x-40,y0,80,134,param,false);
        }
        Output o=s.output;
        MeterTelemetry.Frame measured=o==null?null:o.meterNow();
        if(measured!=null){
            float[] b=o.meter.bands;
            for(int k=1;k<64;k++)stroke(c,accent,400+(k-1)*7.3f,y0+72-b[k-1]*60,400+k*7.3f,y0+72-b[k]*60);
        }
        text(c,s.track().name+"  ·  "+(s.track().pcm()?"PCM":s.instrumentName(s.track().id)),635,y0+11,15,fg);
        if(measured==null)text(c,"Espectro · "+ResourcePanel.idleMeasurement(o),635,y0+51,15,muted);
        else if(measured.channel(MeterTelemetry.LEFT).state()==MeterTelemetry.State.SILENT&&measured.channel(MeterTelemetry.RIGHT).state()==MeterTelemetry.State.SILENT)text(c,"Silencio medido",635,y0+51,15,muted);
        else text(c,"Salida común L/R",635,y0+109,12,muted);
        for(int k=0;k<4;k++)text(c,new String[]{"20 Hz","200 Hz","2 kHz","20 kHz"}[k],420+140*k,y0+91,13,muted);
        if(Dsp008Catalog.candidate(s.track().id)){text(c,"Parámetros originales",1045,y0+45,15,fg);text(c,"Toca para ver todos",1045,y0+74,13,muted);zone(900,y0+12,270,115,()->s.inspect(-1));}
        else for(int i=0;i<3;i++){
            int y=y0+22+i*44,k=i+4,param=fx(k),v=value(param);
            text(c,new String[]{"Delay","Reverb","Chorus"}[i]+(param<0?" N/D":" "+v+pending(param)),910,y,14,fg);
            stroke(c,line,966,y,1126,y);
            if(v!=Track.DEFAULT){
                float x=966+v*160f/127;stroke(c,accent,966,y,x,y);p.setStrokeWidth(5);c.drawLine(966,y,x,y,p);
                p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,7,p);
            }
            directZone(956,y-22,180,44,param,true);
        }
        for(int i=0;i<2;i++){
            int x=1202+i*25;MeterTelemetry.Reading reading=measured==null?MeterTelemetry.Reading.absent():measured.channel(i==0?MeterTelemetry.LEFT:MeterTelemetry.RIGHT);double peak=Math.max(0,reading.value());
            box(c,x-6,y0+20,12,62,line);p.setStyle(Paint.Style.FILL);p.setColor(accent);
            c.drawRect(x-6,y0+82-62*(float)Math.min(1,peak),x+6,y0+82,p);text(c,(i==0?"L":"R")+(reading.state()==MeterTelemetry.State.UNAVAILABLE&&measured!=null?" N/D":""),x,y0+95,10,fg);
        }
        zone(380,y0+19,475,114,()->s.inspect(-1));
    }

    void dock(Canvas c){
        if(s.panelExpanded)panel(c);
        key(c,42,116,62,"Todo",false,roll::fullView);key(c,230,116,64,"icon:home",false,s::home);
        key(c,145,116,100,s.panelExpanded?"FX  ▾":"FX  ▴",s.panelExpanded,()->{s.panelExpanded=!s.panelExpanded;});
        roll.tabs(c,683);
    }
    final MixerPanel mixerPanel;
    void mixer(Canvas c){mixerPanel.draw(c);roll.tabs(c,683);}
    @Override protected void onDraw(Canvas c){
        boolean light=s.light;
        SmartTheme t=s.appearance.current;bg=t.color("background");card=t.color("surface");line=t.color("border");fg=t.color("text");accent=t.color("accent");muted=t.color("muted");
        c.drawColor(bg);c.scale(getWidth()/1280f,getHeight()/720f);zones.clear();adjusts.clear();
        Output o=s.output;int tick=o==null?roll.cursor:o.position();
        if(o!=null&&!o.pause&&!o.stop){o.meter.update();postInvalidateDelayed(250);}
        if(o!=null&&s.follow)roll.follow(tick);

        header(c,tick);tools(c);if(roll.mode==0){lanes(c,tick);dock(c);}else if(roll.mode==Roll.MIXER)mixer(c);else roll.draw(c,tick);
    }
    Zone pressedZone;boolean zoomDrag,helpShown;
    float zoneDownX,zoneDownY;
    final Runnable showHelp=this::showZoneHelp;
    void zoneHelp(Zone z){if(z.hold()!=null)s.safe(z.hold());else if(z.help()!=null)s.msg(z.help());}
    void showZoneHelp(){if(pressedZone!=null&&pressedZone.help()!=null&&!helpShown){helpShown=true;zoneHelp(pressedZone);}}
    void clearPress(){removeCallbacks(showHelp);pressedZone=null;}
    void cancelZone(){clearPress();helpShown=false;}
    void beginZone(Zone z,float x,float y){
        pressedZone=z;helpShown=false;zoneDownX=x;zoneDownY=y;
        if(z.help()!=null)postDelayed(showHelp,500);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float x=e.getX()*1280/getWidth(),y=e.getY()*720/getHeight();
        if(action==MotionEvent.ACTION_DOWN){
            cancelZone();zoomDrag=false;
            if(roll.mode!=Roll.MIXER&&y>=53&&y<=93&&x>=602&&x<=740){zoomDrag=true;zoomAt(x);invalidate();return true;}

        }
        if(zoomDrag){if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)zoomAt(x);
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN)zoomDrag=false;
            invalidate();return true;}
        if(roll.mode==Roll.MIXER&&mixerPanel.touch(e)){cancelZone();return true;}
        if(roll.velocityTouch(e)){cancelZone();return true;}
        if(roll.viewportTouch(e)){cancelZone();return true;}
        if(adjustTouch(e)){cancelZone();return true;}
        if(roll.input(e)){cancelZone();return true;}
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){cancelZone();return true;}
        if(action==MotionEvent.ACTION_DOWN){for(Zone z:zones)if(z.r.contains(x,y)){beginZone(z,x,y);break;}return true;}
        if(action==MotionEvent.ACTION_MOVE&&pressedZone!=null&&
            (Math.abs(x-zoneDownX)>10||Math.abs(y-zoneDownY)>10||!pressedZone.r.contains(x,y))){cancelZone();return true;}
        if(action==MotionEvent.ACTION_UP&&pressedZone!=null){
            Zone initial=pressedZone;clearPress();tap=x;
            if(!initial.r.contains(x,y))return true;
            if(helpShown||initial.help()!=null&&e.getEventTime()-e.getDownTime()>=500){
                if(!helpShown)zoneHelp(initial);helpShown=false;return true;
            }
            s.safe(initial.a);
        }
        return true;
    }
}
