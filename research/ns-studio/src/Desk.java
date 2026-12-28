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
    record Zone(RectF r,Studio.Action a){}
    int fg,bg,card,line,accent,muted;
    Desk(Studio s){super(s);this.s=s;roll=new Roll(this);setContentDescription("SEQTIK Studio · pistas y transporte");}
    void zone(float x,float y,float w,float h,Studio.Action a){zones.add(new Zone(new RectF(x,y,x+w,y+h),a));}
    void box(Canvas c,float x,float y,float w,float h,int color){
        p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(x,y,x+w,y+h,7,7,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(line);c.drawRoundRect(x,y,x+w,y+h,7,7,p);
    }
    void text(Canvas c,String v,float x,float y,int size,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(size>=15);c.drawText(v,x,y+size*.34f,p);
    }
    void stroke(Canvas c,int color,float... xy){
        p.setStrokeWidth(2);p.setColor(color);p.setStyle(Paint.Style.STROKE);
        for(int i=2;i<xy.length;i+=2)c.drawLine(xy[i-2],xy[i-1],xy[i],xy[i+1],p);
    }
    void key(Canvas c,float x,float y,float w,String icon,boolean selected,Studio.Action a){
        box(c,x-w/2,y-17,w,34,selected?accent:card);
        if(icon.startsWith("icon:")){drawIcon(c,icon.substring(5),x,y,selected?(s.light?Color.WHITE:Color.BLACK):fg);}
        else if(icon.equals("▱"))stroke(c,fg,x-12,y+8,x-12,y-9,x-3,y-9,x,y-6,x+11,y-6,x+11,y-3,x-8,y-3,x-12,y+8,x+9,y+8,x+14,y-3,x+11,y-3);
        else if(icon.equals("▤"))stroke(c,fg,x-10,y+10,x-10,y-10,x+6,y-10,x+10,y-6,x+10,y+10,x-10,y+10,x-5,y+10,x-5,y+1,x+5,y+1,x+5,y+10);
        else text(c,icon,x,y,icon.length()>4?16:21,selected?(s.light?Color.WHITE:Color.BLACK):fg);zone(x-w/2,y-21,w,42,a);
    }
    void drawIcon(Canvas c,String name,float x,float y,int color){
        c.save();c.translate(x,y);
        switch(name){
            case "select" -> stroke(c,color,-10,-12,-10,11,-4,5,1,13,5,10,0,2,10,2,-10,-12);
            case "draw" -> {stroke(c,color,-10,9,-7,0,7,-12,12,-7,-2,7,-10,9);stroke(c,color,4,-9,9,-4);}
            case "trash", "delete" -> {stroke(c,color,-11,-7,11,-7);stroke(c,color,-5,-11,5,-11,5,-7);stroke(c,color,-9,-5,-7,11,7,11,9,-5);stroke(c,color,-3,-3,-3,8);stroke(c,color,3,-3,3,8);if(name.equals("delete"))stroke(c,color,11,9,15,13,19,9);}
            case "cut" -> {stroke(c,color,-6,5,11,-12);stroke(c,color,6,5,-11,-12);c.drawCircle(-7,8,4,p);c.drawCircle(7,8,4,p);}
            case "copy" -> {stroke(c,color,-12,-7,2,-7,2,12,-12,12,-12,-7);stroke(c,color,-6,-10,-6,-12,10,-12,10,7,5,7);}
            case "paste" -> {stroke(c,color,-9,-8,-9,12,9,12,9,-8,5,-8,5,-12,-5,-12,-5,-8,-9,-8);stroke(c,color,-5,0,5,0);stroke(c,color,-5,5,5,5);}
            case "loop" -> {stroke(c,color,-11,-2,-11,-8,9,-8,5,-12,9,-8,5,-4);stroke(c,color,11,2,11,8,-9,8,-5,12,-9,8,-5,4);}
            case "save" -> {stroke(c,color,-11,-11,8,-11,11,-8,11,11,-11,11,-11,-11);stroke(c,color,-5,-11,-5,-3,5,-3,5,-11);stroke(c,color,-6,11,-6,2,6,2,6,11);}
            case "home" -> {stroke(c,color,-10,-11,-10,11);stroke(c,color,9,-10,-6,0,9,10,9,-10);}
            default -> text(c,name,0,0,15,color);
        }
        c.restore();
    }
    void mark(Canvas c,int i,float x,float y,int color){
        c.save();c.translate(x,y);
        switch(i%6){
            case 0,1 -> {
                stroke(c,color,-10,-5,-10,5,10,5,10,-5);
                c.drawOval(-10,-8,10,-2,p);
                if(i==1)for(int j=-7;j<10;j+=5)stroke(c,color,j,-2,j-1,5);
            }
            case 2 -> {stroke(c,color,-4,4,8,-8,10,-6,0,4);c.drawCircle(-5,5,5,p);}
            case 3 -> {stroke(c,color,-12,-7,12,-7,12,7,-12,7,-12,-7);for(int j=-8;j<12;j+=4)stroke(c,color,j,-6,j,6);}
            case 4 -> {for(int j=-2;j<=2;j++){int h=10-4*Math.abs(j);stroke(c,color,j*5,-h,j*5,h);}}
            case 5 -> {stroke(c,color,-7,0,-6,4,0,6,6,4,7,0);stroke(c,color,0,6,0,10);c.drawRoundRect(-3,-10,3,3,3,3,p);}
        }
        c.restore();
    }
    void tools(Canvas c){
        key(c,36,73,47,"+",false,()->{s.idle();req(s.project.tracks.size()<16,"Máximo 16 pistas");s.remember();
            s.project.tracks.add(new Track("Pista "+(s.project.tracks.size()+1),0));roll.lane(s.project.tracks.size()-1);s.instrument();});
        key(c,123,73,46,"▦",s.grid,()->s.grid=!s.grid);
        int[] steps={3840,1920,960,480,240,120};
        for(int i=0;i<6;i++){int n=steps[i];int x=193+i*47;
            boolean selected=s.step==n;
            box(c,x-21,56,42,34,selected?accent:card);
            int color=selected?(s.light?Color.WHITE:Color.BLACK):fg;
            p.setColor(color);p.setStrokeWidth(2);p.setStyle(i<=1?Paint.Style.STROKE:Paint.Style.FILL);
            c.drawOval(x-8,75,x+4,82,p);
            if(i>0)stroke(c,color,x+4,78,x+4,63);
            for(int j=0;j<i-2;j++)stroke(c,color,x+4,63+j*4,x+10,67+j*4);
            zone(x-22,53,44,40,()->s.step=n);}
        key(c,495,73,44,"◎",s.snap,()->s.snap=!s.snap);
        key(c,535,73,32,"⛶",false,()->{if(roll.mode<=Roll.DRUMS)roll.fullView();});
        key(c,570,73,42,"−",false,()->roll.zoom(false));
        float pc=roll.percent();
        stroke(c,muted,608,73,735,73);p.setStyle(Paint.Style.FILL);p.setColor(accent);
        c.drawCircle(608+(float)(Math.log(pc/25)/Math.log(64))*127,73,7,p);
        zone(602,53,138,40,()->zoomAt(tap));
        text(c,Math.round(pc)+"%",773,73,15,fg);
        zone(744,53,56,40,()->{if(roll.mode<=Roll.DRUMS)roll.resetZoom();});
        key(c,830,73,42,"+",false,()->roll.zoom(true));
        String[] icons={"icon:select","icon:draw","icon:trash","icon:cut","icon:copy","icon:delete","↶","↷"};
        for(int i=0;i<8;i++){int k=i;key(c,900+i*48,73,43,icons[i],i<4&&s.tool==k,()->tool(k));}
    }
    void tool(int k)throws Exception{
        s.idle();
        s.record=false;
        if(k>=6){s.history(k==6);return;}
        if(roll.mode==0||roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)roll.open(k==3?Roll.PIANO:roll.drum()?Roll.DRUMS:Roll.PIANO);
        if(k<4){s.tool=k;if(k!=0)roll.multi=false;}
        else if(k==4){roll.e.copy();s.msg("Copiado · usa pegar");}
        else roll.e.remove();
    }
    void newProject(){
        s.idle();s.choose("Nuevo proyecto",new String[]{"Crear proyecto vacío"},i->s.safe(()->{s.remember();s.reset(initial());s.slot="Proyecto";}));
    }
    void settings(){
        s.choose("Ajustes",new String[]{"Escucha previa · "+(roll.listen?"Sí":"No"),"Tema claro / oscuro","Velocidad de entrada","Instrumento y parámetros","Añadir pista DRUMS"},i->{
            if(i==0){roll.listen=!roll.listen;if(!roll.listen)s.quiet();}
            if(i==1)s.light=!s.light;
            if(i==2)s.slider("Velocidad",1,127,roll.vel,v->roll.vel=v);
            if(i==3)s.instrument();
            if(i==4)s.safe(s::addDrumKit);
        });
    }
    void menu(){
        s.choose("SEQTIK STUDIO · "+s.slot,new String[]{"Instrumento","Pistas anteriores","Pistas siguientes","Tema claro / oscuro","Rendimiento","Ayuda"},i->s.safe(()->{
            switch(i){
                case 0->s.instrument();
                case 1->s.first=Math.max(0,s.first-6);
                case 2->s.first=Math.min(Math.max(0,s.project.tracks.size()-6),s.first+6);
                case 3->s.light=!s.light;
                case 4->s.metrics();
                case 5->s.dialogBuilder().setTitle("SEQTIK Studio · GUI R3").setMessage(
                    "Pulsa una fila para editar o su nombre para elegir sonido. Lápiz añade notas. Arrastra el cuerpo para mover y los bordes para ajustar. Multi agrupa notas y Q ajusta el inicio a la figura. Copia y toca el destino. Mantén tijeras para cortar al portapapeles. Desliza VEL para editar. En DRUM toca un paso o arrastra su velocidad.\n\nTeclado permite escuchar, insertar por figura o grabar con REC. Arma antes de Play. Baja el volumen antes de tocar. Pistas: arrastra los mandos hacia arriba/abajo y toca o desliza las barras FX. Se aplican durante Play en pistas nativas activas. Usa FX para plegar el panel. Cuatro partes y ocho voces nativas compartidas.").setPositiveButton("Cerrar",null).show();
            }
        }));
    }
    void header(Canvas c,int tick){
        box(c,0,0,1280,48,card);text(c,"☰",35,24,24,fg);zone(0,0,68,48,this::menu);
        stroke(c,accent,74,24,80,24,85,13,91,34,96,18,101,25,109,25);
        text(c,"SEQTIK",159,24,23,fg);text(c,"STUDIO",261,24,23,accent);
        key(c,336,24,40,"icon:paste",s.tool==4,()->{s.idle();req(!roll.e.clip.isEmpty(),"Copia primero");if(roll.mode==Roll.ARRANGE||roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);s.tool=4;});
        key(c,390,24,45,"⊞",false,this::newProject);
        key(c,444,24,45,"▱",false,()->s.files(false));key(c,498,24,45,"icon:save",false,()->s.files(true));
        key(c,604,24,84,"♪ "+s.project.bpm,false,()->{s.idle();s.slider("Tempo",30,300,s.project.bpm,v->{s.remember();s.project.bpm=v;});});
        key(c,684,24,42,"■",oStopped(),s::stop);
        boolean playing=s.output!=null&&!s.output.stop&&!s.output.pause;
        key(c,738,24,49,playing?"Ⅱ":"▶",playing,s::play);
        text(c,s.record?"REC":"●",788,24,s.record?16:26,0xffff4444);zone(766,0,44,48,s::arm);
        key(c,837,24,47,"icon:loop",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;});
        text(c,String.format(Locale.ROOT,"%03d.%d.%d",tick/3840+1,tick/960%4+1,tick/240%4+1),914,24,19,fg);zone(863,0,97,48,s::home);
        int used=s.project.usedBars();text(c,used+"c · "+String.format(Locale.ROOT,"%.1fs",used*240.0/s.project.bpm),993,24,13,fg);zone(968,0,61,48,()->s.msg(used+" compases · "+stringDuration(used)));
        Output o=s.output==null?s.last:s.output;
        text(c,"CPU "+(o==null?"—":Math.round(o.cpu)+"%"),1098,24,17,fg);
        key(c,1175,24,48,"Seg.",s.follow&&!roll.manualNavigation,s::followHead);zone(1040,0,100,48,s::metrics);
        text(c,"⚙",1245,24,26,fg);zone(1210,0,70,48,this::settings);
    }
    String stringDuration(int bars){return String.format(Locale.ROOT,"%.1f s",bars*240.0/s.project.bpm);}
    boolean oStopped(){return s.output==null||s.output.stop;}
    void zoomAt(float x){if(roll.mode>Roll.DRUMS)return;roll.setPercent((float)(25*Math.pow(64,Math.max(0,Math.min(1,(x-608)/127)))));}
    float tap;
    static final int[] TRACK_DARK={0xfff0a34a,0xffed779b,0xff66d3bb,0xffb3df5e,0xff85baff,0xffd5a5ff,0xffffd66b,0xff80dce5};
    static final int[] TRACK_LIGHT={0xffa65b07,0xffb22e60,0xff087964,0xff58760e,0xff275ea7,0xff7954aa,0xff926700,0xff087985};
    int trackColor(int lane){return (s.light?TRACK_LIGHT:TRACK_DARK)[lane%TRACK_DARK.length];}
    float laneTop(){return 137;}
    float laneBottom(){return s.panelExpanded?514:655;}
    float laneHeight(){return (laneBottom()-laneTop())/6;}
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
            if(s.grid){int spacing=span<=1920?240:span<=8*3840?960:3840;
                for(int at=((start+spacing-1)/spacing)*spacing;at<start+span;at+=spacing){
                    float xx=248+(at-start)*unit;
                    stroke(c,at%3840==0?(s.light?0xffa1a5ad:0xff67706b):(s.light?0xffd0c8bf:0xff45504a),xx,top+1,xx,top+h-1);
                }
            }
            mark(c,i,34,y,trackColor(i));
            text(c,t.name.substring(0,Math.min(11,t.name.length())),107,y-10,16,fg);
            String sound=t.pcm()?"PCM "+t.root:s.sounds.getOrDefault(t.id,"—");
            text(c,sound,107,y+10,13,muted);
            zone(10,top,150,h,()->{roll.lane(i);if(s.output==null)s.instrument();});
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
            for(int k=0;k<t.notes.size();k++){
                Note n=t.notes.get(k);float x=248+(n.start()-start)*unit;
                p.setStyle(Paint.Style.FILL);p.setColor(selected&&s.index==k?fg:trackColor(i));
                for(int pitch:n.pitches()){
                    float yy=y+Math.max(-h*.33f,Math.min(h*.33f,(60-pitch)*.8f));
                    float w=Math.max(2,n.length()*unit);float gap=Math.min(2,w*.16f);
                    c.drawRoundRect(x+gap/2,yy-5,x+w-gap/2,yy+5,2,2,p);
                    if(w>41&&h>30)text(c,Edit.name(pitch),x+w/2,yy,10,s.light?Color.WHITE:Color.BLACK);
                }
            }
            c.restore();
            zone(248,top,1020,h,()->{
                if(s.record){s.capture(i);return;}
                roll.lane(i);
                if(s.output!=null)return;
                int selectedTick=Edit.clamp(start+(int)((tap-248)/unit),0,Edit.END-1);
                roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);roll.setStart(selectedTick/3840*3840);roll.cursor=selectedTick;
            });
        }
        float limit=248+(s.project.usedBars()*3840-start)*unit;if(limit>=248&&limit<=1268)stroke(c,0xffff8c56,limit,laneTop(),limit,bottom);
        float x=248+(tick-start)*unit;
        if(x>=248&&x<1268)stroke(c,accent,x,laneTop(),x,bottom);
    }
    int fx(int i){
        if(s.track().pcm())return -1;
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
        int n=dragging.bar?Edit.clamp(Math.round((x-966)*127/160),0,127):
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
            if(v!=Track.DEFAULT){p.setColor(accent);float sweep=Math.max(0,Math.min(250,v*250f/127));c.drawArc(x-24,y0+17,x+24,y0+65,145,sweep,false,p);
                double a=Math.toRadians(145+sweep);p.setStyle(Paint.Style.FILL);c.drawCircle(x+24*(float)Math.cos(a),y0+41+24*(float)Math.sin(a),4,p);}
            text(c,new String[]{"Filtro","Reson.","Drive","Decay"}[i]+(param<0?" N/D":" "+v+pending(param)),x,y0+100,14,param<0?muted:fg);
            directZone(x-40,y0,80,134,param,false);
        }
        Output o=s.output;
        if(o!=null&&!o.pause&&!o.stop&&o.readyForKeys){
            float[] b=o.meter.bands;
            for(int k=1;k<64;k++)stroke(c,accent,400+(k-1)*7.3f,y0+72-b[k-1]*60,400+k*7.3f,y0+72-b[k]*60);
        }
        text(c,s.track().name+"  ·  "+(s.track().pcm()?"PCM":s.sounds.get(s.track().id)),635,y0+11,15,fg);
        if(o==null||o.pause||o.stop||!o.readyForKeys)text(c,"Espectro de salida · sin señal",635,y0+51,15,muted);
        else text(c,"Salida común L/R",635,y0+109,12,muted);
        for(int k=0;k<4;k++)text(c,new String[]{"20 Hz","200 Hz","2 kHz","20 kHz"}[k],420+140*k,y0+91,13,muted);
        for(int i=0;i<3;i++){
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
            int x=1202+i*25;double peak=o==null||o.pause||o.stop||!o.readyForKeys?0:i==0?o.left:o.right;
            box(c,x-6,y0+20,12,62,line);p.setStyle(Paint.Style.FILL);p.setColor(accent);
            c.drawRect(x-6,y0+82-62*(float)Math.min(1,peak),x+6,y0+82,p);text(c,i==0?"L":"R",x,y0+95,13,fg);
        }
        zone(380,y0+19,475,114,()->s.inspect(-1));
    }

    void dock(Canvas c){
        if(s.panelExpanded)panel(c);
        key(c,42,116,62,"Todo",false,roll::fullView);key(c,230,116,64,"icon:home",false,s::home);
        key(c,145,116,100,s.panelExpanded?"FX  ▾":"FX  ▴",s.panelExpanded,()->{s.panelExpanded=!s.panelExpanded;});
        roll.tabs(c,683);
    }
    record MixZone(RectF bounds,int lane,boolean pan){}
    final ArrayList<MixZone> mixZones=new ArrayList<>();
    MixZone mixDrag;boolean mixSaved;
    void mixAt(MixZone z,float x){
        float f=Math.max(0,Math.min(1,(x-z.bounds.left)/z.bounds.width()));
        int value=z.pan?Math.round(f*127)-64:Math.round(f*100);
        s.safe(()->{if(z.lane<0)s.master(value,!mixSaved);else{
            Track t=s.project.tracks.get(z.lane);
            s.mixTrack(z.lane,z.pan?t.volume:value,z.pan?value:t.pan,t.mute,t.solo,!mixSaved);
        }mixSaved=true;});
    }
    void mixSlider(Canvas c,float x,float y,float w,int lane,boolean pan,int v){
        int color=lane<0?accent:trackColor(lane);
        stroke(c,line,x,y,x+w,y);float f=pan?(v+64)/127f:v/100f;
        stroke(c,color,x,y,x+w*f,y);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawCircle(x+w*f,y,9,p);
        mixZones.add(new MixZone(new RectF(x,y-23,x+w,y+23),lane,pan));
    }
    void mixer(Canvas c){
        roll.tabs(c,683);
        text(c,"MEZCLADOR · salida común",285,124,22,accent);
        key(c,565,124,80,"‹",false,()->s.first=Math.max(0,s.first-6));
        key(c,657,124,80,"›",false,()->s.first=Math.min(Math.max(0,s.project.tracks.size()-6),s.first+6));
        key(c,745,124,80,"icon:home",false,s::home);
        int used=s.project.usedBars();
        text(c,used+" compases · "+String.format(Locale.ROOT,"%.1f s",used*240.0/s.project.bpm),915,124,16,fg);
        Output o=s.output;
        text(c,o==null?"Sin señal":o.clipped?"SATURACIÓN":o.mixPending()?"Aplicando…":"Salida L/R",1173,124,16,o!=null&&o.clipped?0xffff5454:muted);
        float[] levels=o==null?null:o.levels;
        for(int row=0;row<6&&row+s.first<s.project.tracks.size();row++){
            int i=row+s.first;Track t=s.project.tracks.get(i);float y=180+row*68;int color=trackColor(i);
            box(c,12,y-27,1256,60,card);p.setStyle(Paint.Style.FILL);p.setColor(color);c.drawRect(20,y-19,25,y+25,p);
            text(c,t.name,103,y-7,17,fg);text(c,t.pcm()?"PCM":s.sounds.getOrDefault(t.id,"—"),103,y+13,13,muted);
            zone(25,y-27,170,60,()->roll.lane(i));
            text(c,"VOL "+t.volume+"%",250,y,15,fg);mixSlider(c,318,y,230,i,false,t.volume);
            text(c,"PAN "+(t.pan==0?"C":t.pan<0?"L "+(-t.pan):"R "+t.pan),640,y,15,fg);mixSlider(c,704,y,210,i,true,t.pan);
            key(c,958,y,44,"M",t.mute,()->s.toggleMix(i,true));key(c,1011,y,44,"S",t.solo,()->s.toggleMix(i,false));
            float peak=levels==null||i>=levels.length||o.pause||o.stop||!o.mixAvailable(i)?-1:levels[i];
            box(c,1051,y-9,194,18,line);
            if(peak>=0){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(1051,y-9,1051+194*Math.min(1,peak),y+9,p);}
            else text(c,"N/D",1148,y,13,fg);
        }
        box(c,12,596,1256,60,card);
        text(c,"MAESTRO "+s.project.master+"%",143,626,18,fg);mixSlider(c,270,626,425,-1,false,s.project.master);
        text(c,o==null?"L —   R —":String.format(Locale.ROOT,"L %.0f%%  R %.0f%%",o.left*100,o.right*100),916,626,18,fg);
        text(c,"Nivel por pista · antes de bus",1138,647,11,muted);
    }
    @Override protected void onDraw(Canvas c){
        boolean light=s.light;
        bg=light?0xfff8f8fa:0xff06070a;card=light?Color.WHITE:0xff101116;line=light?0xffadb2bc:0xff4a4b55;
        fg=light?0xff191b20:0xfff4f4f7;accent=light?0xffb94900:0xffbcff00;muted=light?0xff4b505b:0xffb8bac5;
        c.drawColor(bg);c.scale(getWidth()/1280f,getHeight()/720f);zones.clear();adjusts.clear();mixZones.clear();
        Output o=s.output;int tick=o==null?roll.cursor:o.position();
        if(o!=null&&!o.pause&&!o.stop)o.meter.update();
        if(o!=null&&s.follow)roll.follow(tick);

        header(c,tick);tools(c);if(roll.mode==0){lanes(c,tick);dock(c);}else if(roll.mode==Roll.MIXER)mixer(c);else roll.draw(c,tick);
    }
    Zone pressedZone;boolean zoomDrag;
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        float x=e.getX()*1280/getWidth(),y=e.getY()*720/getHeight();
        if(action==MotionEvent.ACTION_DOWN){
            pressedZone=null;zoomDrag=false;mixDrag=null;
            if(y>=53&&y<=93&&x>=602&&x<=740){zoomDrag=true;zoomAt(x);invalidate();return true;}
            if(roll.mode==Roll.MIXER)for(MixZone z:mixZones)if(z.bounds.contains(x,y)){mixDrag=z;mixSaved=false;mixAt(z,x);return true;}
        }
        if(zoomDrag){if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)zoomAt(x);
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN)zoomDrag=false;
            invalidate();return true;}
        if(mixDrag!=null){if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)mixAt(mixDrag,x);
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN)mixDrag=null;
            return true;}
        if(roll.viewportTouch(e)){pressedZone=null;return true;}
        if(adjustTouch(e)){pressedZone=null;return true;}
        if(roll.input(e)){pressedZone=null;return true;}
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){pressedZone=null;return true;}
        if(action==MotionEvent.ACTION_DOWN){for(Zone z:zones)if(z.r.contains(x,y)){pressedZone=z;break;}return true;}
        if(action==MotionEvent.ACTION_UP&&pressedZone!=null){
            Zone initial=pressedZone;pressedZone=null;tap=x;
            if(!initial.r.contains(x,y))return true;
            if(e.getEventTime()-e.getDownTime()>=500&&Math.abs(tap-1044)<22&&Math.abs(y-73)<21){
                s.safe(()->{s.idle();roll.e.copy();roll.e.remove();
                    if(roll.mode==0||roll.mode==Roll.KEYS||roll.mode==Roll.MIXER)roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);
                    s.tool=4;s.msg("Cortado · toca para pegar");});return true;
            }
            s.safe(initial.a);
        }
        return true;
    }
}
