// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;

final class Desk extends View {
    final Studio s;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final ArrayList<Zone> zones=new ArrayList<>();
    record Zone(RectF r,Studio.Action a){}
    int fg,bg,card,line,accent,muted;
    Desk(Studio s){super(s);this.s=s;setContentDescription("SEQTIK Studio · pistas y transporte");}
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
        else text(c,icon,x,y,icon.length()>4?14:21,selected?bg:fg);zone(x-w/2,y-21,w,42,a);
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
            s.project.tracks.add(new Track("Pista "+(s.project.tracks.size()+1),0));s.lane=s.project.tracks.size()-1;s.first=Math.max(0,s.lane-5);s.index=-1;});
        key(c,123,73,46,"▦",s.grid,()->s.grid=!s.grid);
        int[] steps={3840,1920,960,480,240,120};
        for(int i=0;i<6;i++){int n=steps[i];int x=193+i*47;
            boolean selected=s.step==n;
            box(c,x-21,56,42,34,selected?accent:card);
            int color=selected?bg:fg;
            p.setColor(color);p.setStrokeWidth(2);p.setStyle(i<=1?Paint.Style.STROKE:Paint.Style.FILL);
            c.drawOval(x-8,75,x+4,82,p);
            if(i>0)stroke(c,color,x+4,78,x+4,63);
            for(int j=0;j<i-2;j++)stroke(c,color,x+4,63+j*4,x+10,67+j*4);
            zone(x-22,53,44,40,()->s.step=n);}
        key(c,495,73,44,"◎",s.snap,()->s.snap=!s.snap);
        key(c,570,73,42,"−",false,()->{s.zoom=Math.min(32,s.zoom*2);s.bar=Math.min(32-s.zoom,s.bar);});
        stroke(c,muted,608,73,802,73);p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawCircle(608+s.bar*194f/Math.max(1,32-s.zoom),73,7,p);
        zone(602,53,206,40,()->s.bar=Math.max(0,Math.min(32-s.zoom,Math.round((tap-608)*(32-s.zoom)/194))));
        key(c,830,73,42,"+",false,()->s.zoom=Math.max(1,s.zoom/2));
        String[] icons={"↖","✎","◇","✂","▣","×","↶","↷"};
        for(int i=0;i<8;i++){int k=i;key(c,900+i*48,73,43,icons[i],s.tool==k,()->tool(k));}
    }
    void tool(int k)throws Exception{
        s.idle();
        s.record=false;if(k<4)s.tool=k;
        else if(k==4){req(s.index>=0,"Selecciona una nota");s.copy=s.track().notes.get(s.index);s.tool=4;}
        else if(k==5)s.remove();else s.history(k==6);
    }
    void menu(){
        s.choose("SEQTIK STUDIO · "+s.slot,new String[]{"Instrumento","Pistas anteriores","Pistas siguientes","Tema claro / oscuro","Rendimiento","Ayuda"},i->s.safe(()->{
            switch(i){
                case 0->s.instrument();
                case 1->s.first=Math.max(0,s.first-6);
                case 2->s.first=Math.min(Math.max(0,s.project.tracks.size()-6),s.first+6);
                case 3->s.light=!s.light;
                case 4->s.metrics();
                case 5->new android.app.AlertDialog.Builder(s).setTitle("Studio · NS006").setMessage(
                    "Pulsa el nombre de pista para elegir motor o WAV local. Lápiz añade o edita una nota o acorde. La duración usa 960 ticks por negra. Selecciona antes de copiar o borrar. Tras copiar toca el destino. Amplía y desplaza la regla para editar.\n\nMáximo cuatro pistas nativas activas y ocho voces compartidas. Edición con transporte detenido. Baja el volumen antes de reproducir. Los parámetros dependen del motor. REC anota pulsaciones por fila. El gráfico muestra el espectro. Los FX siguen el preset. Los controles de edición son los E del motor.").setPositiveButton("Cerrar",null).show();
            }
        }));
    }
    void header(Canvas c,int tick){
        box(c,0,0,1280,48,card);text(c,"☰",35,24,24,fg);zone(0,0,68,48,this::menu);
        stroke(c,accent,74,24,80,24,85,13,91,34,96,18,101,25,109,25);
        text(c,"SEQTIK",159,24,23,fg);text(c,"STUDIO",261,24,23,accent);
        key(c,390,24,45,"⊞",false,()->{s.idle();s.choose("Nuevo proyecto",new String[]{"Crear proyecto vacío"},i->s.safe(()->{s.remember();s.reset(initial());s.slot="Proyecto";}));});
        key(c,444,24,45,"▱",false,()->s.files(false));key(c,498,24,45,"▤",false,()->s.files(true));
        key(c,604,24,84,"♪ "+s.project.bpm,false,()->{s.idle();s.edit("Tempo 30–300",""+s.project.bpm,v->{int bpm=Integer.parseInt(v);req(bpm>=30&&bpm<=300,"Tempo inválido");s.remember();s.project.bpm=bpm;});});
        text(c,"■",684,24,23,fg);zone(660,0,48,48,s::stop);
        p.setColor(accent);c.drawCircle(738,24,19,p);text(c,s.output==null||s.output.pause?"▶":"Ⅱ",738,24,20,bg);zone(710,0,56,48,s::play);
        text(c,s.record?"REC":"●",788,24,s.record?16:26,0xffff4444);zone(766,0,44,48,s::arm);
        key(c,837,24,47,"⇄",s.loop,()->{s.loop=!s.loop;if(s.output!=null)s.output.loop=s.loop;});
        text(c,String.format(Locale.ROOT,"%03d.%d.%d",tick/3840+1,tick/960%4+1,tick/240%4+1),914,24,19,fg);
        text(c,"4 / 4",1000,24,18,fg);
        Output o=s.output==null?s.last:s.output;
        text(c,"CPU "+(o==null?"—":Math.round(o.cpu)+"%"),1098,24,17,fg);
        text(c,"▥",1180,24,26,accent);zone(1040,0,163,48,s::metrics);
        text(c,"⚙",1245,24,26,fg);zone(1210,0,70,48,this::menu);
    }
    float tap;
    void lanes(Canvas c,int tick){
        int start=s.bar*3840;
        float unit=1020f/(s.zoom*3840);
        box(c,10,119,229,201,card);box(c,246,119,1024,201,card);
        for(int i=0;i<s.zoom;i++){
            float x=248+i*1020f/s.zoom;
            if(i%Math.max(1,s.zoom/8)==0)text(c,""+(s.bar+i+1),x+6,107,14,fg);
            if(s.grid)for(int k=0;k<(s.zoom<=8?4:1);k++){
                float xx=x+k*255f/s.zoom;stroke(c,line,xx,120,xx,318);
            }
        }
        for(int j=0;j<6&&j+s.first<s.project.tracks.size();j++){
            int i=j+s.first,y=136+33*j;Track t=s.project.tracks.get(i);
            boolean selected=i==s.lane;
            if(selected)box(c,11,y-16,1257,33,s.light?0xffffe8d0:0xff253900);
            mark(c,i,40,y,fg);
            text(c,t.name.substring(0,Math.min(11,t.name.length())),107,y-5,14,fg);
            String sound=t.pcm()?"PCM "+t.root:s.sounds.getOrDefault(t.id,"—");
            text(c,sound,107,y+8,10,selected?accent:muted);
            zone(10,y-16,150,32,()->{s.idle();s.lane=i;s.index=-1;s.instrument();});
            for(int k=0;k<2;k++){
                boolean mute=k==0;int x=181+36*k;
                box(c,x-14,y-13,28,26,line);
                if(mute)text(c,"M",x,y,16,t.mute?accent:fg);
                else{
                    stroke(c,t.solo?accent:fg,x-8,y,x-8,y+6,x-5,y+6,x-5,y);
                    c.drawArc(x-8,y-7,x+8,y+9,180,180,false,p);
                    stroke(c,t.solo?accent:fg,x+8,y,x+8,y+6,x+5,y+6,x+5,y);
                }
                zone(x-17,y-16,34,32,()->{s.remember();if(mute)t.mute=!t.mute;else t.solo=!t.solo;});
            }
            stroke(c,line,246,y+16,1269,y+16);
            c.save();c.clipRect(248,120,1268,319);
            for(int k=0;k<t.notes.size();k++){
                Note n=t.notes.get(k);float x=248+(n.start()-start)*unit;
                p.setStyle(Paint.Style.FILL);p.setColor(selected?(s.index==k?fg:accent):muted);
                for(int pitch:n.pitches()){
                    float yy=y+Math.max(-12,Math.min(12,(60-pitch)*.47f));
                    c.drawRect(x,yy-2,x+Math.max(3,n.length()*unit-1),yy+2,p);
                }
            }
            c.restore();
            zone(248,y-16,1020,33,()->{
                if(s.record){s.capture(i);return;}
                s.idle();s.lane=i;int pos=start+(int)((tap-248)/unit);
                s.note(s.snap?pos/s.step*s.step:pos);
            });
        }
        float x=248+(tick-start)*unit;
        if(x>=248&&x<1268)stroke(c,accent,x,111,x,320);
    }
    void panel(Canvas c){
        box(c,10,330,1260,96,card);
        for(int i=0;i<4;i++){
            int x=62+i*85;stroke(c,line,x,348,x,348);p.setStrokeWidth(5);c.drawArc(x-24,343,x+24,391,145,250,false,p);
            int param=s.track().id>>8==0?4+i:i;
            int v=s.track().params[param];
            if(v!=Track.DEFAULT){p.setColor(accent);c.drawArc(x-24,343,x+24,391,145,Math.max(0,Math.min(250,v*250f/127)),false,p);}
            text(c,(param==i?"E"+i:new String[]{"CUT","RES","DRV","KTR"}[i])+(v==Track.DEFAULT?"":"  "+v),x,406,14,fg);
            int k=param;zone(x-40,330,80,96,()->s.inspect(k));
        }
        Output o=s.output;
        if(o!=null){
            o.meter.update();
            float[] b=o.meter.bands;
            for(int k=1;k<64;k++)stroke(c,accent,400+(k-1)*7.3f,398-b[k-1]*60,400+k*7.3f,398-b[k]*60);
        }
        for(int k=0;k<4;k++)text(c,new String[]{"20 Hz","200 Hz","2 kHz","20 kHz"}[k],420+140*k,412,12,muted);
        for(int i=0;i<3;i++){
            int y=350+i*25;int k=(s.track().id>>8)==0?i:4+i;int v=s.track().params[k];text(c,"E"+k,927,y,14,fg);
            stroke(c,line,966,y,1126,y);
            if(v!=Track.DEFAULT)stroke(c,accent,966,y,966+Math.max(0,Math.min(160,v*160f/127)),y);
            zone(900,y-12,240,24,()->s.inspect(k));
        }
        for(int i=0;i<2;i++){
            int x=1202+i*25;double peak=o==null?0:i==0?o.left:o.right;
            box(c,x-6,347,12,54,line);p.setStyle(Paint.Style.FILL);p.setColor(accent);
            c.drawRect(x-6,401-54*(float)Math.min(1,peak),x+6,401,p);text(c,i==0?"L":"R",x,414,12,fg);
        }
        zone(380,330,510,96,()->s.inspect(-1));
    }

    void legend(Canvas c){
        box(c,1,438,1278,280,card);
        text(c,"CATÁLOGO DE ICONOS — SEQTIK STUDIO",261,461,20,fg);
        String[] titles={"TRANSPORTE","EDICIÓN","CUADRÍCULA Y CUANTIZACIÓN","VISTA / ZOOM","PISTAS / INSTRUMENTOS","SÍNTESIS / PROCESAMIENTO","SISTEMA","PALETA / TEMAS"};
        int[] xs={12,287,616,1010,12,425,787,1055},ws={267,321,386,257,405,354,260,212};
        String[] icons={"▶ Ⅱ ■ ● ⇄","↖ ✎ ◇ ✂ ▣ ×","▦ 1/1 1/2 1/4 1/8 1/16 1/32 ◎","− ━━━ +","K S B L P V M Ω +","∇ ∿ ϟ ◿ ↠ ≋","☰ ⊞ ▱ ▤ ▥ ⚙","● ○"};
        String[] names={"Play Pausa Stop Rec Bucle","Selec. Lápiz Borrar Cortar Copiar Eliminar","Grid 1/1 1/2 1/4 1/8 1/16 1/32 Snap","Menos Zoom Más","Kick Snare Bass Lead Pad Vox Mute Solo Pista","Filtro Reson. Drive Decay Delay Reverb","Menú Nuevo Abrir Guardar CPU Ajustes","Oscuro Claro"};
        for(int i=0;i<8;i++){
            int y=i<4?490:598,x=xs[i],w=ws[i];
            box(c,x,y,w,102,card);text(c,titles[i],x+w/2,y+15,14,accent);
            stroke(c,line,x,y+30,x+w,y+30);
            String[] a=icons[i].split(" "),b=names[i].split(" ");
            for(int j=0;j<a.length;j++){
                float xx=x+(j+.5f)*w/a.length;
                if(i==4&&j<6)mark(c,j,xx,y+55,fg);else text(c,a[j],xx,y+55,a[j].length()>2?14:21,i==0&&j==3?0xffff4545:fg);
                text(c,b[j],xx,y+83,11,fg);
            }
        }
        zone(1055,598,212,102,()->s.light=tap>1160);
    }
    @Override protected void onDraw(Canvas c){
        boolean light=s.light;
        bg=light?0xfff8f8fa:0xff06070a;card=light?Color.WHITE:0xff101116;line=light?0xffd5d8de:0xff30323a;
        fg=light?0xff191b20:0xfff4f4f7;accent=light?0xffd25700:0xffbcff00;muted=light?0xff585c64:0xffa6a7b3;
        c.drawColor(bg);c.scale(getWidth()/1280f,getHeight()/720f);zones.clear();
        Output o=s.output;int tick=o==null?0:o.tick;

        header(c,tick);tools(c);lanes(c,tick);panel(c);legend(c);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_UP){
            tap=e.getX()*1280/getWidth();float y=e.getY()*720/getHeight();
            for(Zone z:zones)if(z.r.contains(tap,y)){s.safe(z.a);break;}
        }
        return true;
    }
}
