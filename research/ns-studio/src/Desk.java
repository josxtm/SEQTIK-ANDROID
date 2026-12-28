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
        if(icon.equals("▱"))stroke(c,fg,x-12,y+8,x-12,y-9,x-3,y-9,x,y-6,x+11,y-6,x+11,y-3,x-8,y-3,x-12,y+8,x+9,y+8,x+14,y-3,x+11,y-3);
        else if(icon.equals("▤"))stroke(c,fg,x-10,y+10,x-10,y-10,x+6,y-10,x+10,y-6,x+10,y+10,x-10,y+10,x-5,y+10,x-5,y+1,x+5,y+1,x+5,y+10);
        else text(c,icon,x,y,icon.length()>4?16:21,selected?(s.light?Color.WHITE:Color.BLACK):fg);zone(x-w/2,y-21,w,42,a);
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
        key(c,570,73,42,"−",false,()->roll.zoom(false));
        int width=roll.mode==0?s.zoom:roll.width();
        stroke(c,muted,608,73,802,73);p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawCircle(608+s.bar*194f/Math.max(1,32-width),73,7,p);
        zone(602,53,206,40,()->{s.bar=Edit.clamp(Math.round((tap-608)*(32-width)/194),0,32-width);roll.cursor=s.bar*3840;});
        key(c,830,73,42,"+",false,()->roll.zoom(true));
        String[] icons={"↖","✎","◇","✂","▣","×","↶","↷"};
        for(int i=0;i<8;i++){int k=i;key(c,900+i*48,73,43,i==4&&s.tool==4?"▤":icons[i],s.tool==k,()->tool(k));}
    }
    void tool(int k)throws Exception{
        s.idle();
        s.record=false;
        if(k>=6){s.history(k==6);return;}
        if(roll.mode==0||roll.mode==Roll.KEYS)roll.open(k==3?Roll.PIANO:roll.drum()?Roll.DRUMS:Roll.PIANO);
        if(k<4){s.tool=k;if(k!=0)roll.multi=false;}
        else if(k==4){roll.e.copy();s.tool=4;s.msg("Toca el destino para pegar");}
        else roll.e.remove();
    }
    void newProject(){
        s.idle();s.choose("Nuevo proyecto",new String[]{"Crear proyecto vacío"},i->s.safe(()->{s.remember();s.reset(initial());s.slot="Proyecto";}));
    }
    void settings(){
        s.choose("Ajustes",new String[]{"Escucha previa · "+(roll.listen?"Sí":"No"),"Tema claro / oscuro","Velocidad de entrada","Instrumento y parámetros"},i->{
            if(i==0){roll.listen=!roll.listen;if(!roll.listen)s.quiet();}
            if(i==1)s.light=!s.light;
            if(i==2)s.slider("Velocidad",1,127,roll.vel,v->roll.vel=v);
            if(i==3)s.instrument();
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
                case 5->s.dialogBuilder().setTitle("SEQTIK Studio · GUI R2").setMessage(
                    "Pulsa una fila para editar o su nombre para elegir sonido. Lápiz añade notas. Arrastra el cuerpo para mover y los bordes para ajustar. Multi agrupa notas y Q ajusta el inicio a la figura. Copia y toca el destino. Mantén tijeras para cortar al portapapeles. Desliza VEL para editar. En DRUM toca un paso o arrastra su velocidad.\n\nTeclado permite escuchar, insertar por figura o grabar con REC. Arma antes de Play. Baja el volumen antes de tocar. Pistas: arrastra los mandos hacia arriba/abajo y toca o desliza las barras FX. Se aplican durante Play en pistas nativas activas. Usa FX para plegar el panel. Cuatro partes y ocho voces nativas compartidas.").setPositiveButton("Cerrar",null).show();
            }
        }));
    }
    void header(Canvas c,int tick){
        box(c,0,0,1280,48,card);text(c,"☰",35,24,24,fg);zone(0,0,68,48,this::menu);
        stroke(c,accent,74,24,80,24,85,13,91,34,96,18,101,25,109,25);
        text(c,"SEQTIK",159,24,23,fg);text(c,"STUDIO",261,24,23,accent);
        key(c,390,24,45,"⊞",false,this::newProject);
        key(c,444,24,45,"▱",false,()->s.files(false));key(c,498,24,45,"▤",false,()->s.files(true));
        key(c,604,24,84,"♪ "+s.project.bpm,false,()->{s.idle();s.slider("Tempo",30,300,s.project.bpm,v->{s.remember();s.project.bpm=v;});});
        text(c,"■",684,24,23,fg);zone(660,0,48,48,s::stop);
        p.setColor(accent);c.drawCircle(738,24,19,p);text(c,s.output==null||s.output.pause?"▶":"Ⅱ",738,24,20,s.light?Color.WHITE:Color.BLACK);zone(710,0,56,48,s::play);
        text(c,s.record?"REC":"●",788,24,s.record?16:26,0xffff4444);zone(766,0,44,48,s::arm);
        key(c,837,24,47,"⇄",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;});
        text(c,String.format(Locale.ROOT,"%03d.%d.%d",tick/3840+1,tick/960%4+1,tick/240%4+1),914,24,19,fg);
        text(c,"4 / 4",1000,24,18,fg);
        Output o=s.output==null?s.last:s.output;
        text(c,"CPU "+(o==null?"—":Math.round(o.cpu)+"%"),1098,24,17,fg);
        text(c,"▥",1180,24,26,accent);zone(1040,0,163,48,s::metrics);
        text(c,"⚙",1245,24,26,fg);zone(1210,0,70,48,this::settings);
    }
    float tap;
    static final int[] TRACK_DARK={0xfff0a34a,0xffed779b,0xff66d3bb,0xffb3df5e,0xff85baff,0xffd5a5ff,0xffffd66b,0xff80dce5};
    static final int[] TRACK_LIGHT={0xffa65b07,0xffb22e60,0xff087964,0xff58760e,0xff275ea7,0xff7954aa,0xff926700,0xff087985};
    int trackColor(int lane){return (s.light?TRACK_LIGHT:TRACK_DARK)[lane%TRACK_DARK.length];}
    float laneTop(){return 137;}
    float laneBottom(){return s.panelExpanded?514:655;}
    float laneHeight(){return (laneBottom()-laneTop())/6;}
    void lanes(Canvas c,int tick){
        int start=s.bar*3840;
        float unit=1020f/(s.zoom*3840),bottom=laneBottom(),h=laneHeight();
        box(c,10,laneTop(),229,bottom-laneTop(),card);box(c,246,laneTop(),1024,bottom-laneTop(),card);
        for(int i=0;i<s.zoom;i++){
            float x=248+i*1020f/s.zoom;
            if(i%Math.max(1,s.zoom/8)==0)text(c,""+(s.bar+i+1),x+9,124,14,fg);
        }
        for(int j=0;j<6&&j+s.first<s.project.tracks.size();j++){
            int i=j+s.first;float y=laneTop()+(j+.5f)*h,top=y-h/2;Track t=s.project.tracks.get(i);
            boolean selected=i==s.lane;
            if(selected)box(c,11,top,1257,h,s.light?0xffffe8d0:0xff253900);
            // Grid over row background, including the selected track.
            if(s.grid)for(int col=0;col<s.zoom;col++){
                for(int k=0;k<(s.zoom<=8?4:1);k++){
                    float xx=248+(col+k/4f)*1020/s.zoom;
                    stroke(c,k==0?(s.light?0xffa1a5ad:0xff67706b):(s.light?0xffd0c8bf:0xff45504a),xx,top+1,xx,top+h-1);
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
                zone(x-17,top,34,h,()->{s.remember();if(mute)t.mute=!t.mute;else t.solo=!t.solo;});
            }
            stroke(c,line,246,y+h/2-1,1269,y+h/2-1);
            c.save();c.clipRect(248,top,1268,top+h);
            for(int k=0;k<t.notes.size();k++){
                Note n=t.notes.get(k);float x=248+(n.start()-start)*unit;
                p.setStyle(Paint.Style.FILL);p.setColor(selected&&s.index==k?fg:trackColor(i));
                for(int pitch:n.pitches()){
                    float yy=y+Math.max(-h*.33f,Math.min(h*.33f,(60-pitch)*.8f));
                    c.drawRoundRect(x,yy-3,x+Math.max(4,n.length()*unit-1),yy+3,2,2,p);
                }
            }
            c.restore();
            zone(248,top,1020,h,()->{
                if(s.record){s.capture(i);return;}
                roll.lane(i);
                if(s.output!=null)return;
                s.bar=Edit.clamp((start+(int)((tap-248)/unit))/3840,0,31);
                roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);
            });
        }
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
        if(o!=null){
            o.meter.update();float[] b=o.meter.bands;
            for(int k=1;k<64;k++)stroke(c,accent,400+(k-1)*7.3f,y0+72-b[k-1]*60,400+k*7.3f,y0+72-b[k]*60);
        }
        text(c,s.track().name+"  ·  "+(s.track().pcm()?"PCM":s.sounds.get(s.track().id)),635,y0+11,15,fg);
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
            int x=1202+i*25;double peak=o==null?0:i==0?o.left:o.right;
            box(c,x-6,y0+20,12,62,line);p.setStyle(Paint.Style.FILL);p.setColor(accent);
            c.drawRect(x-6,y0+82-62*(float)Math.min(1,peak),x+6,y0+82,p);text(c,i==0?"L":"R",x,y0+95,13,fg);
        }
        zone(380,y0+19,475,114,()->s.inspect(-1));
    }

    void dock(Canvas c){
        if(s.panelExpanded)panel(c);
        key(c,52,116,76,"32",s.zoom==32,()->{s.zoom=32;s.bar=0;});
        key(c,163,116,124,s.panelExpanded?"FX  ▾":"FX  ▴",s.panelExpanded,()->{s.panelExpanded=!s.panelExpanded;});
        roll.tabs(c,683);
    }
    @Override protected void onDraw(Canvas c){
        boolean light=s.light;
        bg=light?0xfff8f8fa:0xff06070a;card=light?Color.WHITE:0xff101116;line=light?0xffadb2bc:0xff4a4b55;
        fg=light?0xff191b20:0xfff4f4f7;accent=light?0xffb94900:0xffbcff00;muted=light?0xff4b505b:0xffb8bac5;
        c.drawColor(bg);c.scale(getWidth()/1280f,getHeight()/720f);zones.clear();adjusts.clear();
        Output o=s.output;int tick=o==null?0:o.tick;

        header(c,tick);tools(c);if(roll.mode==0){lanes(c,tick);dock(c);}else roll.draw(c,tick);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(adjustTouch(e))return true;
        if(roll.input(e))return true;
        if(e.getActionMasked()==MotionEvent.ACTION_UP){
            tap=e.getX()*1280/getWidth();float y=e.getY()*720/getHeight();
            if(e.getEventTime()-e.getDownTime()>=500&&Math.abs(tap-1044)<22&&Math.abs(y-73)<21){
                s.safe(()->{
                    s.idle();roll.e.copy();roll.e.remove();
                    if(roll.mode==0||roll.mode==Roll.KEYS)roll.open(roll.drum()?Roll.DRUMS:Roll.PIANO);
                    s.tool=4;s.msg("Cortado · toca para pegar");
                });
                return true;
            }
            for(Zone z:zones)if(z.r.contains(tap,y)){s.safe(z.a);break;}
        }
        return true;
    }
}
