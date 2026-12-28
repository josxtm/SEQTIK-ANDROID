// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Locale;
import static org.mwave.seqtik.soundlab.Plan.Track;

/** Six vertical channel strips at 1280 logical px, with a continuous scroll
 * viewport and a stationary common master. UI calls Studio's existing queued
 * mix path, never JNI or the audio owner directly. */
final class MixerPanel {
    static final float LEFT=12,RIGHT=1032,TOP=98,BOTTOM=659,STRIDE=168,STRIP=164;
    static final float FADER_TOP=323,FADER_BOTTOM=515,STRIP_TOP=149,STRIP_BOTTOM=648;
    static final int GREEN=0xff4cbe81,YELLOW=0xffffbb37,RED=0xffef5558;
    final Desk d;final Studio s;
    private final ArrayList<Hit> hits=new ArrayList<>();
    float offset;
    enum Kind {SELECT,PAN,FADER,MUTE,SOLO,MASTER,PREVIOUS,NEXT,RESOURCES}
    record Hit(RectF bounds,int lane,Kind kind){}
    private Hit hit;
    private int pointer=-1,startPan;
    private float downX,downY,startOffset;
    private boolean captured,cancelled,scrolling,dragging,snapshotSaved,helpShown;
    private final Runnable heldHelp=()->{if(captured&&!cancelled&&!dragging&&!scrolling&&discrete(hit)){helpShown=true;help(hit);}};
    MixerPanel(Desk d){this.d=d;s=d.s;}
    float maxOffset(){return Math.max(0,s.project.tracks.size()*STRIDE-(RIGHT-LEFT));}
    void scrollTo(float x){offset=Math.max(0,Math.min(maxOffset(),x));}
    float channelX(int lane){return LEFT+lane*STRIDE-offset;}
    private String shortName(String name,int max){return name.length()<=max?name:name.substring(0,max-1)+"…";}
    private void fill(Canvas c,float x,float y,float w,float h,int color){
        d.p.setStyle(Paint.Style.FILL);d.p.setColor(color);c.drawRect(x,y,x+w,y+h,d.p);
    }
    private void target(float x,float y,float w,float h,int lane,Kind kind){
        hits.add(new Hit(new RectF(x,y,x+w,y+h),lane,kind));
    }
    private void button(Canvas c,float x,float y,float width,String label,boolean selected,boolean enabled,int lane,Kind kind){
        d.box(c,x,y,width,42,selected?d.accent:d.card);
        int color=selected?(s.light?Color.WHITE:Color.BLACK):enabled?d.fg:d.muted;
        d.text(c,label,x+width/2,y+21,15,color);
        target(x,y,width,42,lane,kind);
    }
    private boolean enabled(int lane){
        Output o=s.output;
        return o==null||o.readyForKeys&&o.accepting&&!o.pause&&!o.stop&&(lane<0||o.mixAvailable(lane));
    }
    private void volume(Canvas c,float x,int lane,int value,int color,boolean enabled){
        float pos=FADER_BOTTOM-value*(FADER_BOTTOM-FADER_TOP)/100f;
        d.stroke(c,d.line,x,FADER_TOP,x,FADER_BOTTOM);d.p.setStrokeWidth(6);c.drawLine(x,FADER_TOP,x,FADER_BOTTOM,d.p);
        d.stroke(c,color,x,pos,x,FADER_BOTTOM);d.p.setStrokeWidth(5);c.drawLine(x,pos,x,FADER_BOTTOM,d.p);
        for(int i=0;i<=4;i++){float y=FADER_TOP+i*(FADER_BOTTOM-FADER_TOP)/4;
            d.stroke(c,d.muted,x-19,y,x-13,y);}
        d.box(c,x-18,pos-9,36,18,enabled?color:d.muted);
        d.stroke(c,s.light?Color.WHITE:Color.BLACK,x-10,pos,x+10,pos);
        target(x-29,FADER_TOP-13,58,FADER_BOTTOM-FADER_TOP+26,lane,lane<0?Kind.MASTER:Kind.FADER);
    }
    private void pan(Canvas c,float x,int lane,int value,boolean enable,int color){
        float cy=251,r=24;
        d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(5);d.p.setColor(d.line);
        c.drawArc(x-r,cy-r,x+r,cy+r,145,250,false,d.p);
        float angle=145+(value+64)*250f/127;
        d.p.setColor(enable?color:d.muted);c.drawArc(x-r,cy-r,x+r,cy+r,Math.min(271,angle),Math.abs(angle-271),false,d.p);
        d.p.setStyle(Paint.Style.FILL);d.p.setColor(enable?color:d.muted);
        double a=Math.toRadians(angle);c.drawCircle(x+24*(float)Math.cos(a),cy+24*(float)Math.sin(a),5,d.p);
        d.text(c,"PAN",x,cy,12,d.muted);
        d.text(c,value==0?"C":value<0?"L "+(-value):"R "+value,x,287,15,d.fg);
        d.text(c,"L",x-40,271,11,d.muted);d.text(c,"R",x+40,271,11,d.muted);
        target(x-52,218,104,80,lane,Kind.PAN);
    }
    /** Colored logarithmic track, active portions only. Red near reference
     * is high level, not proof of clipping. The master has a separate real
     * clipping flag taken before the final existing limiter. */
    private void meter(Canvas c,float x,float w,MeterTelemetry.Reading reading){
        float h=FADER_BOTTOM-FADER_TOP;
        d.box(c,x,FADER_TOP,w,h,d.bg);
        if(reading.state()==MeterTelemetry.State.ACTIVE){
            float f=MeterTelemetry.fraction(reading.value());
            float[] edges={0,MeterTelemetry.dbFraction(-12),MeterTelemetry.dbFraction(-3),1};
            int[] colors={GREEN,YELLOW,RED};
            for(int i=0;i<3;i++){
                float low=edges[i],hi=Math.min(f,edges[i+1]);
                if(hi>low)fill(c,x+2,FADER_BOTTOM-hi*h,w-4,(hi-low)*h,colors[i]);
            }
        }
        // A held peak is a past observed value, not a synthetic meter reading.
        if(reading.state()!=MeterTelemetry.State.UNAVAILABLE&&reading.peak()>0){
            float y=FADER_BOTTOM-MeterTelemetry.fraction(reading.peak())*h;
            d.stroke(c,d.fg,x-2,y,x+w+2,y);
        }
        for(int db:new int[]{-60,-40,-20,-12,-3,0}){
            float y=FADER_BOTTOM-MeterTelemetry.dbFraction(db)*h;
            d.stroke(c,d.line,x+w+1,y,x+w+5,y);
        }
    }
    private String readingLabel(MeterTelemetry.Reading r){
        return switch(r.state()){
            case UNAVAILABLE->"N/D";
            case SILENT->"Silencio";
            case ACTIVE->MeterTelemetry.decibels(r.value())+" dB";
        };
    }
    private MeterTelemetry.Reading read(MeterTelemetry.Frame frame,int channel){
        return frame==null?MeterTelemetry.Reading.absent():frame.channel(channel);
    }
    void draw(Canvas c){
        hits.clear();scrollTo(offset);
        Output o=s.output;
        MeterTelemetry.Frame frame=o==null?null:o.meterNow();
        d.box(c,LEFT,TOP,1256,47,d.card);
        d.text(c,"MEZCLADOR",114,121,22,d.accent);
        d.text(c,"Canales · desliza ↔",311,121,15,d.muted);
        String status=o==null?"Detenido":o.pause?"Pausa":frame==null?"Medición N/D":o.mixPending()?"Aplicando…":"En reproducción";
        d.text(c,status,528,121,15,d.fg);
        button(c,676,100,122,"Recursos",false,true,-1,Kind.RESOURCES);
        String indices=(s.project.tracks.isEmpty()?"0":(Math.min(s.project.tracks.size(),(int)(offset/STRIDE)+1)))+"–"+
            Math.min(s.project.tracks.size(),(int)Math.ceil((offset+RIGHT-LEFT)/STRIDE))+" / "+s.project.tracks.size();
        d.text(c,indices,866,121,14,d.muted);
        button(c,929,100,42,"‹",false,offset>0,-1,Kind.PREVIOUS);
        button(c,980,100,42,"›",false,offset<maxOffset(),-1,Kind.NEXT);
        d.text(c,"Nivel medido",1154,121,15,d.muted);
        c.save();c.clipRect(LEFT,STRIP_TOP,RIGHT,STRIP_BOTTOM);
        for(int i=0;i<s.project.tracks.size();i++){
            float x=channelX(i);
            if(x+STRIP<=LEFT||x>=RIGHT)continue;
            Track t=s.project.tracks.get(i);boolean active=enabled(i);
            int color=d.trackColor(i);
            d.box(c,x,STRIP_TOP,STRIP,STRIP_BOTTOM-STRIP_TOP,d.card);
            if(i==s.lane){
                d.p.setColor(d.accent);d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(2);
                c.drawRoundRect(x+1,STRIP_TOP+1,x+STRIP-1,STRIP_BOTTOM-1,7,7,d.p);
            }
            fill(c,x+7,STRIP_TOP+8,STRIP-14,4,color);
            d.text(c,shortName(t.name,15),x+STRIP/2,179,17,d.fg);
            String sound=t.pcm()?"PCM · raíz "+t.root:s.sounds.getOrDefault(t.id,"N/D");
            d.text(c,shortName(sound,20),x+STRIP/2,201,13,d.muted);
            target(x+2,STRIP_TOP,STRIP-4,63,i,Kind.SELECT);
            pan(c,x+82,i,t.pan,active,color);
            d.text(c,t.volume+"%",x+48,309,14,d.fg);
            d.text(c,"Nivel",x+120,309,12,d.muted);
            volume(c,x+48,i,t.volume,color,active);
            MeterTelemetry.Reading r=read(frame,i);
            meter(c,x+106,23,r);
            d.text(c,readingLabel(r),x+111,540,12,d.fg);
            button(c,x+9,555,66,"M",t.mute,active,i,Kind.MUTE);
            button(c,x+86,555,66,"S",t.solo,active,i,Kind.SOLO);
            d.text(c,"Pico "+MeterTelemetry.decibels(r.peak())+(r.peak()>0?" dB":""),x+82,608,13,d.muted);
            d.text(c,t.pcm()?"PCM · pre maestro":"NAT · pre pan/bus",x+82,627,11,d.muted);
            d.text(c,!active?"No ajustable":o==null?"Ajustes guardables":o.mixAvailable(i)?"Ruta reservada":"Sin ruta",x+82,642,10,d.muted);
        }
        c.restore();
        // Master is drawn outside the scroll clip and never offset.
        master(c,frame,o);
        float barY=653;
        fill(c,LEFT,barY,RIGHT-LEFT,4,d.line);
        float total=Math.max(RIGHT-LEFT,s.project.tracks.size()*STRIDE);
        fill(c,LEFT+offset/total*(RIGHT-LEFT),barY,(RIGHT-LEFT)*(RIGHT-LEFT)/total,4,d.accent);
    }
    private void master(Canvas c,MeterTelemetry.Frame frame,Output o){
        float x=1044;
        d.box(c,x,STRIP_TOP,224,STRIP_BOTTOM-STRIP_TOP,d.card);
        fill(c,x+7,STRIP_TOP+8,210,4,d.accent);
        d.text(c,"MASTER",x+112,179,20,d.accent);
        d.text(c,"Salida estéreo común",x+112,201,13,d.fg);
        MeterTelemetry.Reading l=read(frame,MeterTelemetry.LEFT),r=read(frame,MeterTelemetry.RIGHT);
        boolean clip=frame!=null&&frame.clipped;
        boolean lu=l.state()==MeterTelemetry.State.UNAVAILABLE,ru=r.state()==MeterTelemetry.State.UNAVAILABLE;
        String status=clip?"CLIP REAL":frame==null||lu&&ru?"N/D":lu||ru?"Parcial · N/D":l.value()==0&&r.value()==0?"Silencio":"Señal real";
        d.text(c,status,x+112,241,16,clip?RED:d.fg);
        d.text(c,"Pico retenido 1 s",x+112,273,12,d.muted);
        d.text(c,s.project.master+"%",x+47,309,14,d.fg);
        d.text(c,"L",x+129,309,14,d.fg);d.text(c,"R",x+181,309,14,d.fg);
        volume(c,x+47,-1,s.project.master,d.accent,enabled(-1));
        meter(c,x+118,23,l);meter(c,x+170,23,r);
        d.text(c,readingLabel(l),x+122,539,12,d.fg);
        d.text(c,readingLabel(r),x+185,539,12,d.fg);
        d.text(c,"Pico L "+MeterTelemetry.decibels(l.peak()),x+112,575,13,d.muted);
        d.text(c,"Pico R "+MeterTelemetry.decibels(r.peak()),x+112,596,13,d.muted);
        d.text(c,"dBFS · salida final",x+112,627,11,d.muted);
        d.text(c,clip?"Limitado al rango PCM":"CLIP: antes del límite final",x+112,642,10,clip?RED:d.muted);
    }
    private Hit hitAt(float x,float y){
        for(Hit h:hits)if(h.bounds.contains(x,y)&&(h.lane<0||x>=LEFT&&x<RIGHT))return h;
        return null;
    }
    private void adjust(Hit h,float x,float y){
        if(!enabled(h.lane))return;
        if(h.kind==Kind.MASTER||h.kind==Kind.FADER){
            int value=Edit.clamp(Math.round((FADER_BOTTOM-y)*100/(FADER_BOTTOM-FADER_TOP)),0,100);
            if(h.lane<0){
                if(s.project.master==value)return;
                s.safe(()->{s.master(value,!snapshotSaved);snapshotSaved=true;});
            }else{
                Track t=s.project.tracks.get(h.lane);
                if(t.volume==value)return;
                s.safe(()->{s.mixTrack(h.lane,value,t.pan,t.mute,t.solo,!snapshotSaved);snapshotSaved=true;});
            }
        }else if(h.kind==Kind.PAN){
            Track t=s.project.tracks.get(h.lane);
            int pan=dragging?Edit.clamp(startPan+Math.round((x-downX+downY-y)*.9f),-64,63):0;
            if(t.pan==pan)return;
            s.safe(()->{s.mixTrack(h.lane,t.volume,pan,t.mute,t.solo,!snapshotSaved);snapshotSaved=true;});
        }
    }
    private boolean discrete(Hit h){return h!=null&&h.kind!=Kind.FADER&&h.kind!=Kind.MASTER&&h.kind!=Kind.PAN;}
    private void help(Hit h){
        String message=switch(h.kind){
            case SELECT -> "Seleccionar pista · abre sus controles sin modificar notas ni reproducción.";
            case MUTE -> "Mute · silencia esta pista. Conserva sus notas y reservas; las colas FX compartidas pueden continuar.";
            case SOLO -> "Solo · escucha las pistas en solo. Los conmutadores M/S son independientes.";
            case PREVIOUS -> "Desplazar canales a la izquierda; MASTER permanece fijo.";
            case NEXT -> "Desplazar canales a la derecha; MASTER permanece fijo.";
            case RESOURCES -> "Recursos · datos medidos de salida, voces, memoria y límites. Sin estimaciones por instrumento.";
            default -> "";
        };
        s.msg(message);
    }
    private void click(Hit h,float x,float y){
        switch(h.kind){
            case MASTER,FADER,PAN -> adjust(h,x,y);
            case SELECT -> s.safe(()->d.roll.lane(h.lane));
            case MUTE,SOLO -> {if(enabled(h.lane))s.safe(()->s.toggleMix(h.lane,h.kind==Kind.MUTE));}
            case PREVIOUS -> scrollTo(offset-STRIDE*5);
            case NEXT -> scrollTo(offset+STRIDE*5);
            case RESOURCES -> ResourcePanel.show(s);
        }
    }
    void cancel(){d.removeCallbacks(heldHelp);captured=false;cancelled=false;hit=null;pointer=-1;scrolling=false;dragging=false;helpShown=false;}
    boolean touch(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            cancel();
            float x=e.getX()*1280/d.getWidth(),y=e.getY()*720/d.getHeight();
            if(y<TOP||y>BOTTOM||x<LEFT||x>1268)return false;
            captured=true;pointer=e.getPointerId(0);downX=x;downY=y;startOffset=offset;
            hit=hitAt(x,y);snapshotSaved=false;
            if(hit!=null&&hit.kind==Kind.PAN)startPan=s.project.tracks.get(hit.lane).pan;
            if(discrete(hit))d.postDelayed(heldHelp,500);
            return true;
        }
        if(!captured)return false;
        if(action==MotionEvent.ACTION_CANCEL){cancel();d.invalidate();return true;}
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){d.removeCallbacks(heldHelp);cancelled=true;return true;}
        if(cancelled){if(action==MotionEvent.ACTION_UP)cancel();return true;}
        int at=e.findPointerIndex(pointer);
        if(at<0){cancel();return true;}
        float x=e.getX(at)*1280/d.getWidth(),y=e.getY(at)*720/d.getHeight();
        float dx=x-downX,dy=y-downY;
        if(helpShown){if(action==MotionEvent.ACTION_UP)cancel();return true;}
        if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            if(!scrolling&&!dragging&&Math.max(Math.abs(dx),Math.abs(dy))>=8){
                d.removeCallbacks(heldHelp);
                // Horizontal motion in the track viewport is scrolling unless
                // the dedicated PAN control owns the gesture. Master never scrolls.
                if(downX<RIGHT&&downY>=STRIP_TOP&&Math.abs(dx)>Math.abs(dy)*1.25f
                    &&(hit==null||hit.kind!=Kind.PAN))scrolling=true;
                else dragging=true;
            }
            if(scrolling)scrollTo(startOffset-dx);
            else if(dragging&&hit!=null&&(hit.kind==Kind.FADER||hit.kind==Kind.MASTER||hit.kind==Kind.PAN))adjust(hit,x,y);
            else if(action==MotionEvent.ACTION_UP&&hit!=null&&!dragging&&hit.bounds.contains(x,y)){
                if(discrete(hit)&&e.getEventTime()-e.getDownTime()>=500)help(hit);else click(hit,x,y);
            }
            if(action==MotionEvent.ACTION_UP)cancel();
            d.invalidate();
        }
        return true;
    }
}
