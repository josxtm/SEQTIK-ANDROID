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
    StyleGeometry geometry(){return StyleGeometry.of(s.appearance.style);}
    int touchRegion=-1;
    float screenX(float px){return px*1280/Math.max(1,getWidth());}
    float screenY(float py){return py*720/Math.max(1,getHeight());}
    float logicalX(float px){return geometry().invX(screenX(px));}
    float logicalY(float py){int r=touchRegion>=0?touchRegion:geometry().region(geometry().contentX+geometry().contentW/2,screenY(py));return geometry().invY(r,screenY(py));}
    float logicalWidth(float px){return screenX(px)*1280/geometry().contentW;}
    float laneLeft(){return geometry().laneLeft();}
    boolean sideInspector(){int st=geometry().style;return roll.mode==Roll.ARRANGE&&s.panelExpanded&&(st==1||st==3||st==8);}
    float laneRight(){return sideInspector()?1002:1268;}
    float laneWidth(){return laneRight()-laneLeft();}
    void section(Canvas c,StyleGeometry g,int part){c.save();StyleGeometry.Band b=g.bands[part];c.translate(g.contentX,b.y());c.scale(g.contentW/1280,b.height()/(StyleGeometry.LAST[part]-StyleGeometry.FIRST[part]));c.translate(0,-StyleGeometry.FIRST[part]);c.clipRect(0,StyleGeometry.FIRST[part],1280,StyleGeometry.LAST[part]);}
    final ArrayList<Zone> railZones=new ArrayList<>();
    void profileChanged(){cancelZone();zoomDrag=false;roll.cancel();roll.velocityDragging=false;roll.velocityBlocked=false;dragging=null;gestureCaptured=false;mixerPanel.cancelProfile();touchRegion=-1;invalidate();}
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
            case "⛶","Todo" -> "Vista completa · muestra 2048 compases.";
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
        p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x,y,x+w,y+h,geometry().controlRadius(),geometry().controlRadius(),p);
        
    }
    void capsule(Canvas c,float x,float y,float w,float h,float radius){
        SmartTheme t=s.appearance.current;
        int top=HybridTheme.bevel(t,card,fg,HybridTheme.relief(t)),bottom=HybridTheme.bevel(t,card,bg,.22f);
        p.setStyle(Paint.Style.FILL);p.setColor((fg&0x00ffffff)|0x18000000);c.drawRoundRect(x,y+2,x+w,y+h+2,radius,radius,p);
        p.setShader(new LinearGradient(x,y,x,y+h,top,bottom,Shader.TileMode.CLAMP));c.drawRoundRect(x,y,x+w,y+h,radius,radius,p);p.setShader(null);
    }
    private static final int[] SEGMENTS={0x3f,0x06,0x5b,0x4f,0x66,0x6d,0x7d,0x07,0x7f,0x6f};
    void digital(Canvas c,String v,float x,float y,int size,int color){
        int style=geometry().style;
        // Segmented LCD in Machine/Amber, mechanical individual counter
        // cells in Studio. Values are the same real BPM/tick or parameter.
        if((style==1||style==3||style==8)&&v.matches("[0-9:.]+")&&v.length()<=10){
            float h=size*.76f,w=h*.52f,gap=h*.18f,xx=x-(v.length()*(w+gap)-gap)/2;float yy=y-h/2,sw=Math.max(1.3f,h*.115f);
            for(int i=0;i<v.length();i++,xx+=w+gap){char ch=v.charAt(i);
                if(style==8){p.setStyle(Paint.Style.FILL);p.setColor(bg);c.drawRoundRect(xx-2,yy-3,xx+w+2,yy+h+3,2,2,p);}
                if(ch=='.'||ch==':'){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawCircle(xx+w/2,yy+h-sw,sw*.7f,p);if(ch==':')c.drawCircle(xx+w/2,yy+sw,sw*.7f,p);continue;}
                int bits=SEGMENTS[ch-'0'];p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(sw);p.setStrokeCap(Paint.Cap.ROUND);
                for(int bit=0;bit<7;bit++){p.setColor((bits&(1<<bit))!=0?color:HybridTheme.blend(bg,color,.10f));switch(bit){
                    case 0->c.drawLine(xx+sw,yy,xx+w-sw,yy,p);case 1->c.drawLine(xx+w,yy+sw,xx+w,yy+h/2-sw,p);case 2->c.drawLine(xx+w,yy+h/2+sw,xx+w,yy+h-sw,p);
                    case 3->c.drawLine(xx+sw,yy+h,xx+w-sw,yy+h,p);case 4->c.drawLine(xx,yy+h/2+sw,xx,yy+h-sw,p);case 5->c.drawLine(xx,yy+sw,xx,yy+h/2-sw,p);case 6->c.drawLine(xx+sw,yy+h/2,xx+w-sw,yy+h/2,p);
                }}p.setStrokeCap(Paint.Cap.BUTT);
            }return;
        }
        Typeface before=p.getTypeface();p.setTypeface(Typeface.create(switch(style){case 1,3,5,7,8->"monospace";case 4->"sans-serif-medium";default->"sans-serif-condensed";},Typeface.BOLD));text(c,v,x,y,size,color);p.setTypeface(before);
    }
    void fitted(Canvas c,String v,float x,float y,int size,int color,float width){
        p.setTextSize(size*s.appearance.current.textScale()/100f);p.setFakeBoldText(size>=15);
        String out=v;while(out.length()>1&&p.measureText(out+(out.length()<v.length()?"…":""))>width)out=out.substring(0,out.length()-1);
        text(c,out+(out.length()<v.length()?"…":""),x,y,size,color);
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
        boolean topBar=x<0||y<=93||y>=HybridLayout.TRANSPORT_TOP; int style=geometry().style; boolean hardware=style==1||style==3||style==5||style==8; if(!topBar||hardware||topBar&&(style==6||style==7)&&selected){buttonFace(c,x-w/2+2,y-19,w-4,38,selected,style);}
        int ink=selected?(topBar&&!hardware?accent:s.appearance.current.onAccent()):topBar?s.appearance.current.color("icons"):fg;
        if(selected&&topBar&&!hardware){p.setColor(accent);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x-9,y+19,x+9,y+21,1,1,p);}
        if(icon.startsWith("icon:")){drawIcon(c,icon.substring(5),x,y,ink);}
        else if(icon.equals("▱"))stroke(c,fg,x-12,y+8,x-12,y-9,x-3,y-9,x,y-6,x+11,y-6,x+11,y-3,x-8,y-3,x-12,y+8,x+9,y+8,x+14,y-3,x+11,y-3);
        else if(icon.equals("▤"))stroke(c,fg,x-10,y+10,x-10,y-10,x+6,y-10,x+10,y-6,x+10,y+10,x-10,y+10,x-5,y+10,x-5,y+1,x+5,y+1,x+5,y+10);
        else text(c,icon,x,y,icon.length()>4?16:21,ink);zone(x-w/2,y-24,w,48,a,icon.equals("+")?(x<80?"Añadir pista · hasta 128 pistas.":"Ampliar · duplica el zoom visual."):helpFor(icon));
    }
    void buttonFace(Canvas c,float x,float y,float w,float h,boolean selected,int style){
        int fill=selected?accent:card;float r=geometry().controlRadius();
        p.setStyle(Paint.Style.FILL);p.setColor(fill);
        if(style==1||style==3||style==5||style==8){
            p.setColor(HybridTheme.blend(bg,fg,.16f));c.drawRoundRect(x,y+3,x+w,y+h+3,r,r,p);
            p.setColor(fill);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(selected?fg:line);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
        }else if(style==7){Path path=new Path();path.moveTo(x+8,y);path.lineTo(x+w,y);path.lineTo(x+w,y+h-8);path.lineTo(x+w-8,y+h);path.lineTo(x,y+h);path.lineTo(x,y+8);path.close();c.drawPath(path,p);}
        else if(style==6){c.drawRect(x,y,x+w,y+h,p);p.setStyle(Paint.Style.STROKE);p.setColor(fg);p.setStrokeWidth(selected?2:1);c.drawRect(x,y,x+w,y+h,p);}
        else c.drawRoundRect(x,y,x+w,y+h,r,r,p);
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
        key(c,36,73,47,"+",false,()->{s.idle();req(s.project.arrangement==null,"Elimina o materializa clips antes de añadir pista");req(s.project.tracks.size()<CoreLimits.TRACKS,"Máximo 128 pistas");s.remember();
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
        c.drawCircle(608+(float)(Math.log(pc/Viewport.MIN_PERCENT)/Math.log(1600/Viewport.MIN_PERCENT))*127,73,7,p);
        zone(602,53,138,40,()->zoomAt(tap),"Zoom horizontal · escala visual independiente de la música.");
        text(c,(pc<10?String.format(Locale.ROOT,"%.1f",pc):""+Math.round(pc))+"%",773,73,15,fg);
        zone(744,53,56,40,()->{if(roll.mode<=Roll.DRUMS)roll.resetZoom();},"Zoom · restablece al 100 %.");
        key(c,830,73,42,"+",false,()->roll.zoom(true));
        key(c,902,73,102,"icon:home",false,s::home);
        key(c,1030,73,145,"Pista ▾",false,()->s.pickTrack(roll::lane));
        key(c,1190,73,154,"Sonido ▾",false,s::instrument);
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
        StyleGeometry g=geometry();boolean mix=roll.mode==Roll.MIXER;int count=mix?4:11;
        StyleGeometry.Rect frame=g.railBounds(count);capsule(c,frame.x()+3,frame.y()+2,frame.w()-6,frame.h()-4,g.dialogRadius());
        for(int i=0;i<count;i++){
            int k=i;StyleGeometry.Rect r=g.railButton(i,count);float x=r.x()+r.w()/2,y=r.y()+r.h()/2;
            boolean enabled=mix||i==10||editEnabled(i),selected=!mix&&i<10&&editActive(i);
            String icon=mix?new String[]{"☷","PAD","⚙","?"}[i]:i==10?"⋯":EDIT_ICONS[i];
            if(g.style==1||g.style==3||g.style==5||g.style==8||selected)buttonFace(c,r.x()+5,r.y()+4,r.w()-10,r.h()-8,selected,g.style);
            int color=selected?s.appearance.current.onAccent():enabled?fg:muted;
            if(icon.startsWith("icon:"))drawIcon(c,icon.substring(5),x,y,color);else text(c,icon,x,y,17,color);
            Studio.Action action=mix?switch(i){case 0->s::instrument;case 1->s.pads::menu;case 2->this::settings;default->this::help;}:i==10?this::menu:()->tool(k);
            railZones.add(new Zone(new RectF(r.x(),r.y(),r.x()+r.w(),r.y()+r.h()),action,helpFor(icon),null));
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
        SeqDialog d=new SeqDialog(s,"Ajustes",true);d.floating("settings");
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
        SeqDialog d=new SeqDialog(s,"Gestión y selección de pistas",true);d.floating("track-menu");
        d.grid(List.of(SeqDialog.card("Seleccionar pista","tracks",()->s.pickTrack(roll::lane)),
            SeqDialog.card("Pistas anteriores","prev",()->s.first=Math.max(0,s.first-6)),
            SeqDialog.card("Pistas siguientes","next",()->s.first=Math.min(Math.max(0,s.project.tracks.size()-6),s.first+6)),
            SeqDialog.card("Color de pista","theme",()->s.appearance.trackColor(s.lane)),
            SeqDialog.card("Parámetros","params",()->s.inspect(-1)),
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
        s.notice("SEQTIK Studio · HYBRID",
            "Pulsa una fila para editar, toca su nombre para elegir sonido o mantén pulsado el nombre para renombrarla sin cambiar el instrumento. Lápiz añade notas. Una nota: arrastra el cuerpo para mover y los tiradores visibles para cambiar duración. Un grupo: arrastra cualquiera de sus notas para moverlas juntas; duración colectiva solo desde Grupo. Multi agrupa notas y Q ajusta el inicio a la figura. Copia y toca el destino. Piano: dos dedos para desplazar vista o pellizcar; barra lateral recorre las notas MIDI. Los botones Oct siguen disponibles. Mantén un icono para ver su ayuda. Menú → Panic libera las notas y detiene el transporte. Menú → Cortar selección, Pegar o Duplicar. Arrastra el potenciómetro VEL hacia arriba/abajo; doble toque restaura 96. ⋯ abre edición por nota. En DRUM toca un paso o ajusta su velocidad.\n\nTeclado permite escuchar, insertar por figura o grabar con REC. Arma antes de Play. Baja el volumen antes de tocar. Pistas: arrastra los mandos hacia arriba/abajo y arrastra los mandos FX. Se aplican durante Play en pistas nativas activas. Usa FX para plegar el panel. Cuatro partes y ocho voces nativas compartidas.");
    }
    void header(Canvas c,int tick){
        p.setStyle(Paint.Style.FILL);p.setColor(card);c.drawRect(0,0,1280,48,p);
        key(c,30,24,52,"☰",false,this::menu);
        String[] names={"Pistas","Piano Roll","Drum Grid","Teclado","Mixer"};
        for(int i=0;i<names.length;i++){int k=i;key(c,119+i*133,24,130,names[i],roll.mode==i,()->roll.open(k));}
        stroke(c,accent,748,24,756,24,762,13,768,34,774,18,780,25,789,25);text(c,"SEQTIK",843,24,20,fg);text(c,"STUDIO",931,24,19,accent);
        key(c,1015,24,55,"⊞",false,this::newProject);
        key(c,1072,24,55,"▱",false,()->s.files(false));key(c,1129,24,55,"icon:save",false,()->s.files(true));
        key(c,1191,24,62,"⚙",false,this::settings);
        text(c,s.projects.dirty()?"●":"○",1250,24,17,s.projects.dirty()?0xffffb45c:accent);zone(1223,0,57,48,s::projectsMenu,"Proyecto · "+s.projects.state());
    }
    void transport(Canvas c,int tick){
        float y=690,left=HybridLayout.TRANSPORT_LEFT;
        int style=geometry().style;
        if(style==0||style==4) capsule(c,left+4,HybridLayout.TRANSPORT_TOP+2,666,52,style==0?25:30);
        else if(style==1||style==3||style==8){buttonFace(c,left,666,HybridLayout.TRANSPORT_WIDTH,49,false,style);box(c,left+4,668,89,44,bg);box(c,left+382,668,112,44,bg);}
        else if(style==5){box(c,3,666,1274,51,card);stroke(c,line,208,667,208,716);stroke(c,line,993,667,993,716);}
        else if(style==7){buttonFace(c,left,668,HybridLayout.TRANSPORT_WIDTH,47,false,style);stroke(c,accent,left+6,670,left+110,670);}
        else if(style==6){stroke(c,fg,0,666,1280,666);stroke(c,fg,0,715,1280,715);}
        else box(c,left,667,HybridLayout.TRANSPORT_WIDTH,48,card);
        // Secondary functions have small independent clusters, not extra
        // empty space inside the central musical transport.
        key(c,38,y,68,"FX",s.panelExpanded&&roll.mode==Roll.ARRANGE,()->{if(roll.mode!=Roll.ARRANGE)roll.open(Roll.ARRANGE);else s.panelExpanded=!s.panelExpanded;});
        key(c,110,y,68,"▥",false,this::spectrum);
        key(c,183,y,70,"PAD",false,s.pads::menu);
        text(c,"BPM",left+46,y-10,10,muted);digital(c,""+s.project.bpm,left+46,y+8,20,fg);
        zone(left+6,y-24,80,48,()->TempoPanel.show(s),"Tempo · ajustar BPM (STOP)");
        key(c,left+113,y,54,"icon:home",false,s::home);
        key(c,left+169,y,54,"■",oStopped(),s::stop);
        boolean playing=s.output!=null&&!s.output.stop&&!s.output.pause;
        key(c,left+225,y,54,playing?"Ⅱ":"▶",playing,s::play);
        text(c,s.record?"● REC":"○ REC",left+292,y,14,0xffff626c);zone(left+254,y-24,76,48,s::arm,"REC · arma o desarma captura.");
        key(c,left+358,y,54,"icon:loop",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;});
        digital(c,String.format(Locale.ROOT,"%03d.%d.%d",tick/3840+1,tick/960%4+1,tick/240%4+1),left+438,y-9,17,fg);
        digital(c,HybridLayout.time(tick,s.project.bpm),left+438,y+10,13,muted);zone(left+386,y-24,104,48,s::home,"Posición · inicio");
        key(c,left+518,y,54,"icon:follow",s.follow&&!roll.manualNavigation,s::followHead);
        key(c,left+608,y,105,"PANIC",false,s::panic);
        int used=s.project.usedBars();text(c,used+"c · "+stringDuration(used),1043,y-10,12,fg);
        fitted(c,ResourcePanel.headerStatus(s.output),1139,y+10,12,fg,240);zone(1000,y-24,270,48,s::metrics,"Recursos reales");
    }
    void spectrum(){
        SeqDialog d=new SeqDialog(s,"ESPECTRO · salida L/R",true);d.floating("spectrum");
        d.body.addView(new HybridSpectrumView(s),new android.widget.LinearLayout.LayoutParams(-1,d.dp(146)));
        d.showWindow();
    }
    String stringDuration(int bars){return String.format(Locale.ROOT,"%.1f s",bars*240.0/s.project.bpm);}
    boolean oStopped(){return s.output==null||s.output.stop;}
    void zoomAt(float x){if(roll.mode>Roll.DRUMS)return;roll.setPercent((float)(Viewport.MIN_PERCENT*Math.pow(1600/Viewport.MIN_PERCENT,Math.max(0,Math.min(1,(x-608)/127)))));}
    float tap;
    static final int[] TRACK_DARK={0xfff0a34a,0xffed779b,0xff66d3bb,0xffb3df5e,0xff85baff,0xffd5a5ff,0xffffd66b,0xff80dce5};
    static final int[] TRACK_LIGHT={0xffa65b07,0xffb22e60,0xff087964,0xff58760e,0xff275ea7,0xff7954aa,0xff926700,0xff087985};
    int trackColor(int lane){return s.appearance.trackColorValue(lane);}
    float laneTop(){return 137;}
    float laneBottom(){return s.panelExpanded&&!sideInspector()?594:655;}
    float laneHeight(){return (laneBottom()-laneTop())/6;}
    RectF arrangeNoteBox(Note n,int pitch,float center,float height){
        float unit=laneWidth()/roll.span(),left=laneLeft()+(n.start()-roll.viewStart())*unit;
        int style=geometry().style;
        float range=height*(style==1?.12f:style==4?.29f:style==6?.24f:.33f);
        float yy=center+Math.max(-range,Math.min(range,(60-pitch)*(style==7?1.1f:.8f)));
        float half=Math.min(height*.28f,new float[]{6,17,5,12,10,7,9,5,11}[style]);
        return new RectF(left,yy-half,left+Math.max(2,n.length()*unit),yy+half);
    }
    int noteInk(int fill,boolean marked){int st=geometry().style;int face=st==6?(marked?accent:fg):st==0||st==7?HybridTheme.blend(fill,bg,.32f):fill;return SmartTheme.contrast(face,Color.WHITE)>SmartTheme.contrast(face,Color.BLACK)?Color.WHITE:Color.BLACK;}
    void noteFace(Canvas c,float l,float t,float r,float b,int fill,boolean marked){
        int st=geometry().style;float rad=Math.min(geometry().noteRadius(),Math.min((r-l)/2,(b-t)/2));p.setStyle(Paint.Style.FILL);p.setColor(fill);
        if(st==6){p.setColor(marked?accent:fg);c.drawRoundRect(l,t,r,b,rad,rad,p);if(!marked&&r-l>12){c.save();c.clipRect(l+1,t+1,r-1,b-1);p.setColor(bg);p.setStrokeWidth(1);for(float x=l;x<r;x+=6)c.drawLine(x,t,x+8,b,p);c.restore();}}
        else if(st==0||st==7){p.setColor(HybridTheme.blend(fill,bg,.32f));c.drawRoundRect(l,t,r,b,rad,rad,p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(st==7?1.8f:1);p.setColor(fill);c.drawRoundRect(l,t,r,b,rad,rad,p);p.setStyle(Paint.Style.FILL);}
        else{c.drawRoundRect(l,t,r,b,rad,rad,p);if(st==1||st==5||st==8){p.setColor(HybridTheme.blend(fill,fg,.2f));c.drawRect(l,t,r,Math.min(b,t+2),p);}}
    }
    void lanes(Canvas c,int tick){
        int start=roll.viewStart(),span=roll.span();
        float unit=laneWidth()/span,bottom=laneBottom(),h=laneHeight();
        box(c,10,laneTop(),laneLeft()-16,bottom-laneTop(),card);box(c,laneLeft(),laneTop(),laneWidth(),bottom-laneTop(),card);
        int barStride=Math.max(3840,3840*(int)Math.ceil(span/(32.0*3840)));for(int at=((start+barStride-1)/barStride)*barStride;at<start+span;at+=barStride){
            float x=laneLeft()+(at-start)*unit;
            if(span<=8*3840||at/3840%Math.max(1,span/(8*3840))==0)text(c,""+(at/3840+1),x+12,124,14,fg);
        }
        for(int j=0;j<6&&j+s.first<s.project.tracks.size();j++){
            int i=j+s.first;float y=laneTop()+(j+.5f)*h,top=y-h/2;Track t=s.project.tracks.get(i);
            boolean selected=i==s.lane;
            if(selected)box(c,11,top,laneRight()-11,h,s.appearance.current.tint(card,accent,.13f));
            // Grid over row background, including the selected track.
            if(s.grid){int spacing=Roll.gridStep(span,Math.min(240,s.step),laneWidth());
                for(int at=((start+spacing-1)/spacing)*spacing;at<start+span;at+=spacing){
                    float xx=laneLeft()+(at-start)*unit;
                    p.setStyle(Paint.Style.STROKE);p.setColor(Roll.gridColor(at,s.appearance.current));p.setStrokeWidth(Roll.gridWidth(at));c.drawLine(xx,top+1,xx,top+h-1,p);
                }
            }
            mark(c,i,26,y,trackColor(i));text(c,String.format(Locale.ROOT,"%02d",i+1),15,y-15,10,muted);
            MeterTelemetry.Frame f=s.output==null?null:s.output.meterNow();
            if(f!=null){var level=f.channel(i);if(level.state()!=MeterTelemetry.State.UNAVAILABLE){stroke(c,line,44,top+h-5,111,top+h-5);stroke(c,trackColor(i),44,top+h-5,44+67*MeterTelemetry.fraction(level.value()),top+h-5);}
                Output active=s.output;if(active!=null&&i<active.plan.tracks.size()&&active.mixAvailable(i)){int part=active.plan.parts[i];String badge=part>=0?"P"+(part+1):active.plan.dspReserved(i)?"DSP":active.plan.tracks.get(i).pcm()?"PCM":"";
                   if(!badge.isEmpty())text(c,badge,26,y+18,10,muted);}}
            fitted(c,t.name,Math.max(48,(laneLeft()-50)/2),y-11,13,fg,Math.max(42,laneLeft()-112));
            String sound=t.pcm()?"PCM "+t.root:s.instrumentName(t.id);
            fitted(c,sound,Math.max(48,(laneLeft()-50)/2),y+10,11,muted,Math.max(42,laneLeft()-112));
            zone(10,top,laneLeft()-84,h,()->{roll.lane(i);s.instrument();},
                s.output==null?"Pista · toca para elegir instrumento, mantén pulsado para renombrar.":"Pista · cambiar motor requiere STOP; parámetros activos en PLAY.",
                s.output==null?()->s.renameTrack(i):null);
            for(int k=0;k<2;k++){
                boolean mute=k==0;float x=laneLeft()-65+38*k;
                if(mute?t.mute:t.solo){p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawCircle(x,y+17,2.5f,p);}
                if(mute)text(c,"M",x,y,16,t.mute?accent:fg);
                else{
                    stroke(c,t.solo?accent:fg,x-8,y,x-8,y+6,x-5,y+6,x-5,y);
                    c.drawArc(x-8,y-7,x+8,y+9,180,180,false,p);
                    stroke(c,t.solo?accent:fg,x+8,y,x+8,y+6,x+5,y+6,x+5,y);
                }
                zone(x-19f,top,38,h,()->s.toggleMix(i,mute));
            }
            stroke(c,line,laneLeft(),y+h/2-1,laneRight(),y+h/2-1);
            c.save();c.clipRect(laneLeft(),top,laneRight(),top+h);
            RectF cohort=null;
            List<Note> drawn=selected&&roll.drag==6&&roll.groupPreview!=null?roll.groupPreview:t.notes;
            List<Integer> visible=t.window.draw(drawn,start,start+span);
            if((geometry().style==0||geometry().style==4||geometry().style==8)&&span<=32*3840){
                BitSet occupied=new BitSet(33);int first=start/3840;
                for(int k:visible){Note n=drawn.get(k);int fromBar=Math.max(0,n.start()/3840-first),last=Math.min(32,(n.start()+n.length()-1)/3840-first);if(last>=fromBar)occupied.set(fromBar,last+1);}
                for(int bar=occupied.nextSetBit(0);bar>=0;bar=occupied.nextSetBit(bar+1)){float bx=laneLeft()+((first+bar)*3840-start)*unit;float bw=3840*unit;
                    p.setColor(HybridTheme.blend(trackColor(i),card,.80f));p.setStyle(Paint.Style.FILL);c.drawRoundRect(bx+1,top+3,bx+bw-1,top+h-3,geometry().noteRadius(),geometry().noteRadius(),p);}
            }
            for(int k:visible){
                Note n=drawn.get(k);
                boolean marked=selected&&roll.e.selected.contains(k);
                int fill=marked?s.appearance.current.color("note"):trackColor(i);
                for(int pitch:n.pitches()){
                    RectF b=arrangeNoteBox(n,pitch,y,h);
                    float w=b.width(),gap=Math.min(2,w*.16f);
                    p.setStyle(Paint.Style.FILL);p.setColor(fill);
                    noteFace(c,b.left+gap/2,b.top,b.right-gap/2,b.bottom,fill,marked);
                    if(w>41&&h>30)text(c,Edit.name(pitch),b.centerX(),b.centerY(),10,noteInk(fill,marked));
                    if(marked){
                        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(roll.groupError==null?accent:0xffe05555);
                        c.drawRoundRect(b.left+gap/2,b.top,b.right-gap/2,b.bottom,4,4,p);
                        if(b.intersect(laneLeft(),top,laneRight(),top+h)){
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
            zone(laneLeft(),top,laneWidth(),h,()->{
                if(s.record){s.capture(i);return;}
                int selectedTick=Edit.clamp(start+(int)((tap-laneLeft())/unit),0,Edit.END-1);
                if(s.tool==4&&s.canEdit()){
                    if(i!=s.lane)roll.lane(i);
                    roll.pasteAt(roll.pasteTick(selectedTick));return;
                }
                roll.lane(i);
                if(!s.canEdit())return;
                roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);roll.setStart(selectedTick/3840*3840);roll.cursor=selectedTick;
            });
        }
        if(span>CoreLimits.LEGACY_END)text(c,"VISTA RESUMEN · amplía para editar",632,124,11,muted);
        float limit=laneLeft()+(s.project.usedBars()*3840-start)*unit;
        float x=laneLeft()+(tick-start)*unit;
        timelineMarkers(c,laneLeft(),laneRight(),laneTop(),bottom,x,limit,s.project.usedBars()>0);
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
            float x=logicalX(e.getX()),y=logicalY(e.getY());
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
            change(logicalX(e.getX(i)),logicalY(e.getY(i)));
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){dragging=null;dragPointer=-1;if(a==MotionEvent.ACTION_UP)gestureCaptured=false;invalidate();}
        return true;
    }
    String pending(int param){return s.pendingParams.containsKey(s.lane*16+param)?" · …":"";}
    void panel(Canvas c){
        final float y0=HybridLayout.FX_TOP;
        box(c,10,y0,1260,HybridLayout.FX_HEIGHT,card);
        for(int i=0;i<7;i++){
            int param=fx(i);if(param<0)continue;
            int x=50+i*147,v=value(param);
            var cp=Dsp008Catalog.param(s.track().id,param);
            String name=cp!=null?cp.name():new String[]{"Filtro","Reson.","Drive","Decay","Delay","Reverb","Chorus"}[i];
            float cy=y0+27,r=18;
            p.setStyle(Paint.Style.FILL);p.setColor(HybridTheme.hardwarePad(s.appearance.current));c.drawCircle(x,cy,r-3,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(line);c.drawArc(x-r,cy-r,x+r,cy+r,135,270,false,p);
            if(v!=Track.DEFAULT){float fraction=cp==null?v/127f:(v-cp.min())/(float)Math.max(1,cp.max()-cp.min());p.setColor(accent);float sweep=Math.max(0,Math.min(270,270*fraction));c.drawArc(x-r,cy-r,x+r,cy+r,135,sweep,false,p);double angle=Math.toRadians(135+sweep);stroke(c,accent,x+(r-9)*(float)Math.cos(angle),cy+(r-9)*(float)Math.sin(angle),x+(r-4)*(float)Math.cos(angle),cy+(r-4)*(float)Math.sin(angle));}
            fitted(c,name,x+66,cy-9,12,fg,86);digital(c,v==Track.DEFAULT?"—":v+pending(param),x+66,cy+9,13,muted);
            directZone(x-35,y0,139,HybridLayout.FX_HEIGHT,param,false);
        }
        Output o=s.output;MeterTelemetry.Frame measured=o==null?null:o.meterNow();
        for(int i=0;i<2;i++){
            float x=1100+i*40;var reading=measured==null?MeterTelemetry.Reading.absent():measured.channel(i==0?MeterTelemetry.LEFT:MeterTelemetry.RIGHT);
            box(c,x-4,y0+7,8,33,line);float fraction=MeterTelemetry.fraction(reading.value());p.setColor(accent);p.setStyle(Paint.Style.FILL);c.drawRect(x-4,y0+40-33*fraction,x+4,y0+40,p);
            text(c,(i==0?"L":"R")+(reading.state()==MeterTelemetry.State.UNAVAILABLE?" N/D":""),x,y0+47,10,fg);
        }
        key(c,1220,y0+27,96,"☷",false,()->s.inspect(-1));
    }
    void sidePanel(Canvas c){
        float left=laneRight()+8,w=1268-left;box(c,left,137,w,518,card);
        fitted(c,s.track().name,left+w/2,158,17,fg,w-18);fitted(c,s.track().pcm()?"PCM":s.instrumentName(s.track().id),left+w/2,180,13,muted,w-18);
        for(int i=0;i<7;i++){
            int param=fx(i);if(param<0)continue;int v=value(param);var cp=Dsp008Catalog.param(s.track().id,param);
            String name=cp==null?new String[]{"Filtro","Reson.","Drive","Decay","Delay","Reverb","Chorus"}[i]:cp.name();
            float x=left+w*(.25f+.5f*(i%2)),y=220+95*(i/2),r=19;
            p.setStyle(Paint.Style.FILL);p.setColor(bg);c.drawCircle(x,y,r-2,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(line);c.drawArc(x-r,y-r,x+r,y+r,135,270,false,p);
            if(v!=Track.DEFAULT){float fraction=cp==null?v/127f:(v-cp.min())/(float)Math.max(1,cp.max()-cp.min());p.setColor(accent);c.drawArc(x-r,y-r,x+r,y+r,135,270*Math.max(0,Math.min(1,fraction)),false,p);}
            fitted(c,name,x,y+29,12,fg,w/2-8);digital(c,v==Track.DEFAULT?"—":v+pending(param),x,y,13,fg);
            directZone(x-w/4+2,y-30,w/2-4,83,param,false);
        }
        key(c,left+w/2,618,w-18,"Parámetros",false,()->s.inspect(-1));
    }
    void dock(Canvas c){
        if(s.panelExpanded){if(sideInspector())sidePanel(c);else panel(c);}
        float k=laneLeft()/3;key(c,k*.5f,116,k-4,"Todo",false,roll::fullView);key(c,k*1.5f,116,k-4,"☷",false,()->s.inspect(-1));key(c,k*2.5f,116,k-4,"icon:home",false,s::home);
    }
    final MixerPanel mixerPanel;
    void mixer(Canvas c){mixerPanel.draw(c);}
    @Override protected void onDraw(Canvas c){
        boolean light=s.light;
        SmartTheme t=s.appearance.current;bg=t.color("background");card=t.color("surface");line=t.color("border");fg=t.color("text");accent=t.color("accent");muted=t.color("muted");
        c.drawColor(bg);c.scale(getWidth()/1280f,getHeight()/720f);StyleGeometry g=geometry();zones.clear();railZones.clear();adjusts.clear();
        Output o=s.output;int tick=o==null?roll.cursor:o.position();
        if(o!=null&&!o.pause&&!o.stop){postInvalidateDelayed(250);}
        if(o!=null&&s.follow)roll.follow(tick);

        section(c,g,StyleGeometry.NAV);header(c,tick);c.restore();section(c,g,StyleGeometry.TOOLS);tools(c);c.restore();section(c,g,StyleGeometry.BODY);if(roll.mode==0){lanes(c,tick);dock(c);}else if(roll.mode==Roll.MIXER)mixer(c);else roll.draw(c,tick);c.restore();section(c,g,StyleGeometry.PLAY);transport(c,tick);c.restore();editTools(c);
    }
    Zone pressedZone;boolean zoomDrag,helpShown,railGesture;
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
        if(action==MotionEvent.ACTION_DOWN)touchRegion=geometry().region(screenX(e.getX()),screenY(e.getY()));
        boolean actualRail=touchRegion==StyleGeometry.RAIL;
        float x=actualRail?screenX(e.getX()):logicalX(e.getX()),y=actualRail?screenY(e.getY()):logicalY(e.getY());
        if(action==MotionEvent.ACTION_DOWN){
            cancelZone();zoomDrag=false;railGesture=touchRegion!=StyleGeometry.BODY;
            if(touchRegion==StyleGeometry.TOOLS&&roll.mode!=Roll.MIXER&&y>=53&&y<=93&&x>=602&&x<=740){zoomDrag=true;zoomAt(x);invalidate();return true;}

        }
        if(zoomDrag){if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)zoomAt(x);
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN)zoomDrag=false;
            invalidate();return true;}
        if(!railGesture&&roll.mode==Roll.MIXER&&mixerPanel.touch(e)){cancelZone();return true;}
        if(!railGesture&&roll.velocityTouch(e)){cancelZone();return true;}
        if(!railGesture&&roll.viewportTouch(e)){cancelZone();return true;}
        if(!railGesture&&adjustTouch(e)){cancelZone();return true;}
        if(!railGesture&&roll.input(e)){cancelZone();return true;}
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){cancelZone();return true;}
        if(action==MotionEvent.ACTION_DOWN){for(Zone z:actualRail?railZones:zones)if(z.r.contains(x,y)){beginZone(z,x,y);break;}return true;}
        if(action==MotionEvent.ACTION_MOVE&&pressedZone!=null&&
            (Math.abs(x-zoneDownX)>10||Math.abs(y-zoneDownY)>10||!pressedZone.r.contains(x,y))){cancelZone();return true;}
        if(action==MotionEvent.ACTION_UP&&pressedZone!=null){
            Zone initial=pressedZone;clearPress();tap=x;
            if(!initial.r.contains(x,y)||geometry().region(screenX(e.getX()),screenY(e.getY()))!=touchRegion)return true;
            if(helpShown||initial.help()!=null&&e.getEventTime()-e.getDownTime()>=500){
                if(!helpShown)zoneHelp(initial);helpShown=false;return true;
            }
            s.safe(initial.a);
        }
        return true;
    }
}
