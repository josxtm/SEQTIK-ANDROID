// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputType;
import android.widget.*;
import android.view.Gravity;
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
    enum Kind {SELECT,PARAMETERS,PAN,PAN_VALUE,FADER,VOLUME_VALUE,MUTE,SOLO,MASTER,MASTER_VALUE,PREVIOUS,NEXT,RESOURCES}
    record Hit(RectF bounds,int lane,Kind kind){}
    private Hit hit;
    private int pointer=-1,startPan;
    private float downX,downY,startOffset;
    private boolean captured,cancelled,scrolling,dragging,snapshotSaved,helpShown,doubleCandidate;
    private static final long DOUBLE_MS=ViewConfiguration.getDoubleTapTimeout();
    private static final float DOUBLE_SLOP=24;
    private record Pending(Hit hit,float x,float y,long when,Plan project,Output output,Track track){}
    private Pending pending;
    private final Runnable finishTap=()->finishPending(true);
    private final Runnable heldHelp=()->{if(captured&&!cancelled&&!dragging&&!scrolling&&discrete(hit)){helpShown=true;help(hit);}};
    MixerPanel(Desk d){this.d=d;s=d.s;}
    float stride(){return d.geometry().mixerStride();}
    float strip(){return stride()-4;}
    float anchor=-1;
    float maxOffset(){return Math.max(0,s.project.tracks.size()*stride()-(RIGHT-LEFT));}
    void scrollTo(float x){offset=Math.max(0,Math.min(maxOffset(),x));}
    float channelX(int lane){return LEFT+lane*stride()-offset;}
    record ScrollMark(float x,float width){}
    ScrollMark scrollMark(){
        float viewport=RIGHT-LEFT,total=s.project.tracks.size()*stride();
        return total<=viewport?null:new ScrollMark(LEFT+offset/total*viewport,viewport/total*viewport);
    }
    static float faderY(int value){return FADER_BOTTOM-Edit.clamp(value,0,100)*(FADER_BOTTOM-FADER_TOP)/100f;}
    static float meterY(int db){return FADER_BOTTOM-MeterTelemetry.dbFraction(db)*(FADER_BOTTOM-FADER_TOP);}
    static int panPercent(int pan){return Math.round(Math.abs(pan)*100f/(pan<0?64:63));}
    static String panLabel(int pan){return (pan==0?"C":pan<0?"L "+(-pan):"R "+pan)+" · "+panPercent(pan)+"%";}
    private String shortName(String name,int max){return name.length()<=max?name:name.substring(0,max-1)+"…";}
    private void fill(Canvas c,float x,float y,float w,float h,int color){
        d.p.setStyle(Paint.Style.FILL);d.p.setColor(color);c.drawRect(x,y,x+w,y+h,d.p);
    }
    private void target(float x,float y,float w,float h,int lane,Kind kind){
        hits.add(new Hit(new RectF(x,y,x+w,y+h),lane,kind));
    }
    private void button(Canvas c,float x,float y,float width,String label,boolean selected,boolean enabled,int lane,Kind kind){
        d.buttonFace(c,x,y,width,42,selected,s.appearance.style);
        int color=selected?(s.appearance.current.onAccent()):enabled?d.fg:d.muted;
        d.text(c,label,x+width/2,y+21,15,color);
        target(x,y,width,42,lane,kind);
    }
    private boolean enabled(int lane){
        Output o=s.output;
        return o==null||o.readyForKeys&&o.accepting&&!o.pause&&!o.stop&&(lane<0||o.mixAvailable(lane));
    }
    private void volume(Canvas c,float x,int lane,int value,int color,boolean enabled){
        float pos=faderY(value);
        d.stroke(c,d.line,x,FADER_TOP,x,FADER_BOTTOM);d.p.setStrokeWidth(6);c.drawLine(x,FADER_TOP,x,FADER_BOTTOM,d.p);
        d.stroke(c,color,x,pos,x,FADER_BOTTOM);d.p.setStrokeWidth(5);c.drawLine(x,pos,x,FADER_BOTTOM,d.p);
        for(int level:new int[]{100,75,50,25,0}){
            float y=faderY(level);
            d.stroke(c,d.muted,x-19,y,x-13,y);d.text(c,level+"%",x-34,y,10,d.muted);
        }
        int style=s.appearance.style;float fw=new float[]{36,42,27,42,40,47,30,30,44}[style],fh=new float[]{18,20,12,22,22,18,14,16,24}[style];d.buttonFace(c,x-fw/2,pos-fh/2,fw,fh,false,style);if(style==5||style==8){for(int k=-1;k<=1;k+=2)d.stroke(c,d.fg,x-fw/2+3,pos+6*k,x+fw/2-3,pos+6*k);}d.p.setStyle(Paint.Style.FILL);d.p.setColor(enabled?color:d.muted);c.drawRect(x-fw/2+3,pos-3,x+fw/2-3,pos+3,d.p);
        d.stroke(c,s.appearance.current.onAccent(),x-10,pos,x+10,pos);
        target(x-29,FADER_TOP-3,58,FADER_BOTTOM-FADER_TOP+16,lane,lane<0?Kind.MASTER:Kind.FADER);
    }
    private void pan(Canvas c,float x,int lane,int value,boolean enable,int color){
        float cy=251,r=24;
        d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(5);d.p.setColor(d.line);
        c.drawArc(x-r,cy-r,x+r,cy+r,145,250,false,d.p);
        float angle=145+(value+64)*250f/127;
        d.p.setColor(enable?color:d.muted);c.drawArc(x-r,cy-r,x+r,cy+r,Math.min(271,angle),Math.abs(angle-271),false,d.p);
        d.p.setStyle(Paint.Style.FILL);d.p.setColor(enable?color:d.muted);
        d.faces.dial(c,s.appearance.style,x,cy,r,d.muted);double a=Math.toRadians(angle);float mx=x+24*(float)Math.cos(a),my=cy+24*(float)Math.sin(a);if(s.appearance.style==1||s.appearance.style==5||s.appearance.style==8){d.p.setColor(d.card);c.drawCircle(x,cy,18,d.p);d.stroke(c,enable?color:d.muted,x+8*(float)Math.cos(a),cy+8*(float)Math.sin(a),x+17*(float)Math.cos(a),cy+17*(float)Math.sin(a));}else c.drawCircle(mx,my,5,d.p);
        d.text(c,"PAN",x,cy,12,d.muted);
        d.text(c,panLabel(value),x,287,14,d.fg);
        d.text(c,"L",x-40,271,11,d.muted);d.text(c,"R",x+40,271,11,d.muted);
        target(x-52,218,104,56,lane,Kind.PAN);
        target(x-53,276,106,23,lane,Kind.PAN_VALUE);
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
            int[] colors=s.appearance.style==6?new int[]{d.muted,d.fg,d.accent}:new int[]{GREEN,YELLOW,RED};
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
        for(int db:new int[]{0,-6,-12,-24,-48}){
            float y=meterY(db);
            d.stroke(c,d.line,x+w+1,y,x+w+6,y);
            d.text(c,Integer.toString(db),x+w+18,y,10,d.muted);
        }
    }
    private String readingLabel(MeterTelemetry.Reading r,Output o){
        return switch(r.state()){
            case UNAVAILABLE->ResourcePanel.idleMeasurement(o).equals("N/D")?"N/D":"—";
            case SILENT->"Silencio";
            case ACTIVE->MeterTelemetry.decibels(r.value())+" dB";
        };
    }
    private String peakLabel(MeterTelemetry.Reading reading,Output o){
        if(reading.state()==MeterTelemetry.State.UNAVAILABLE)
            return ResourcePanel.idleMeasurement(o).equals("N/D")?"N/D":"—";
        return MeterTelemetry.decibels(reading.peak())+(reading.peak()>0?" dB":"");
    }
    private MeterTelemetry.Reading read(MeterTelemetry.Frame frame,int channel){
        return frame==null?MeterTelemetry.Reading.absent():frame.channel(channel);
    }
    void draw(Canvas c){
        hits.clear();if(anchor>=0){offset=anchor*stride();anchor=-1;}scrollTo(offset);
        Output o=s.output;
        MeterTelemetry.Frame frame=o==null?null:o.meterNow();
        d.box(c,LEFT,TOP,1256,47,d.card);
        d.text(c,"MEZCLADOR",114,121,22,d.accent);
        d.text(c,"Canales · desliza ↔",311,121,15,d.muted);
        String status=ResourcePanel.transportState(o);
        if(status.equals("PLAY"))status=frame==null?"PLAY · N/D":o.mixPending()?"PLAY · Ajustando…":"PLAY";
        d.text(c,status,528,121,15,d.fg);
        button(c,676,100,122,"Recursos",false,true,-1,Kind.RESOURCES);
        String indices=(s.project.tracks.isEmpty()?"0":(Math.min(s.project.tracks.size(),(int)(offset/stride())+1)))+"–"+
            Math.min(s.project.tracks.size(),(int)Math.ceil((offset+RIGHT-LEFT)/stride()))+" / "+s.project.tracks.size();
        d.text(c,indices,866,121,14,d.muted);
        button(c,929,100,42,"‹",false,offset>0,-1,Kind.PREVIOUS);
        button(c,980,100,42,"›",false,offset<maxOffset(),-1,Kind.NEXT);
        d.text(c,"Nivel medido",1154,121,15,d.muted);
        c.save();c.clipRect(LEFT,STRIP_TOP,RIGHT,STRIP_BOTTOM);
        for(int i=0;i<s.project.tracks.size();i++){
            float x=channelX(i);
            if(x+strip()<=LEFT||x>=RIGHT)continue;
            Track t=s.project.tracks.get(i);boolean active=enabled(i);
            int color=d.trackColor(i);
            d.faces.face(c,s.appearance.style,x+1,STRIP_TOP+1,x+strip()-1,STRIP_BOTTOM-1,d.card,i==s.lane?d.accent:d.line,i==s.lane);
            if(i==s.lane){
                d.p.setColor(d.accent);d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(2);
                float radius=StyleGeometry.of(s.appearance.style).controlRadius();
                c.drawRoundRect(x+2,STRIP_TOP+2,x+strip()-2,STRIP_BOTTOM-2,radius,radius,d.p);
            }
            fill(c,x+7,STRIP_TOP+8,strip()-14,4,color);
            x+=(strip()-STRIP)/2;InstrumentIcon.draw(c,d.p,t,x+20,179,color);
            d.text(c,shortName(t.name,12),x+92,179,16,d.fg);
            String sound=t.pcm()?"PCM · raíz "+t.root:s.instrumentName(t.id);
            d.text(c,shortName(sound,20),x+STRIP/2,201,13,d.muted);
            target(x+2,STRIP_TOP,STRIP-4,63,i,Kind.SELECT);
            pan(c,x+82,i,t.pan,active,color);
            d.text(c,t.volume+"%",x+48,309,14,d.fg);
            target(x+19,299,58,20,i,Kind.VOLUME_VALUE);
            d.text(c,"dBFS",x+120,309,12,d.muted);
            volume(c,x+48,i,t.volume,color,active);
            MeterTelemetry.Reading r=read(frame,i);
            meter(c,x+106,23,r);
            d.text(c,readingLabel(r,o),x+111,540,12,d.fg);
            button(c,x+9,555,66,"M",t.mute,active,i,Kind.MUTE);
            button(c,x+86,555,66,"S",t.solo,active,i,Kind.SOLO);
            d.text(c,"Pico "+peakLabel(r,o),x+82,608,13,d.muted);
            if(!t.pcm()){d.text(c,"☷  Parámetros",x+82,633,12,active?d.accent:d.muted);target(x+8,616,148,32,i,Kind.PARAMETERS);}
            else if(!active)d.text(c,"No ajustable",x+82,632,12,d.muted);
        }
        c.restore();
        // Master is drawn outside the scroll clip and never offset.
        master(c,frame,o);
        ScrollMark marker=scrollMark();
        if(marker!=null){
            float barY=654;
            fill(c,LEFT,barY,RIGHT-LEFT,2,d.line);
            fill(c,marker.x(),barY,marker.width(),2,d.muted);
        }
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
        String status=clip?"CLIP":frame==null?ResourcePanel.idleMeasurement(o):lu&&ru?"N/D":lu||ru?"Parcial · N/D":l.value()==0&&r.value()==0?"Silencio":"Señal real";
        d.text(c,status,x+112,241,16,clip?RED:d.fg);

        d.text(c,"dBFS · salida estéreo",x+112,273,12,d.muted);
        d.text(c,s.project.master+"%",x+47,309,14,d.fg);
        target(x+18,299,58,20,-1,Kind.MASTER_VALUE);
        d.text(c,"L",x+129,309,14,d.fg);d.text(c,"R",x+181,309,14,d.fg);
        volume(c,x+47,-1,s.project.master,d.accent,enabled(-1));
        meter(c,x+118,23,l);meter(c,x+170,23,r);
        d.text(c,readingLabel(l,o),x+122,539,12,d.fg);
        d.text(c,readingLabel(r,o),x+185,539,12,d.fg);
        d.text(c,"Pico L "+peakLabel(l,o),x+112,575,13,d.muted);
        d.text(c,"Pico R "+peakLabel(r,o),x+112,596,13,d.muted);
        if(clip)d.text(c,"CLIP",x+112,632,13,RED);
    }
    private Hit hitAt(float x,float y){
        for(Hit h:hits)if(h.bounds.contains(x,y)&&(h.lane<0||x>=LEFT&&x<RIGHT))return h;
        return null;
    }
    private static boolean continuous(Hit h){return h!=null&&(h.kind==Kind.FADER||h.kind==Kind.MASTER||h.kind==Kind.PAN);}
    private static boolean panControl(Hit h){return h.kind==Kind.PAN||h.kind==Kind.PAN_VALUE;}
    private int faderValue(float y){
        return Edit.clamp(Math.round((FADER_BOTTOM-y)*100/(FADER_BOTTOM-FADER_TOP)),0,100);
    }
    private boolean applyValue(Hit h,int value,boolean snapshot)throws Exception{
        Plan.req(enabled(h.lane),"Ruta de mezcla no disponible");
        if(h.lane<0){
            if(s.project.master==value)return false;
            s.master(value,snapshot);
        }else{
            Track t=s.project.tracks.get(h.lane);
            if(panControl(h)){
                if(t.pan==value)return false;
                s.mixTrack(h.lane,t.volume,value,t.mute,t.solo,snapshot);
            }else{
                if(t.volume==value)return false;
                s.mixTrack(h.lane,value,t.pan,t.mute,t.solo,snapshot);
            }
        }
        return true;
    }
    private void adjust(Hit h,float x,float y){
        if(!enabled(h.lane))return;
        int value=panControl(h)?Edit.clamp(startPan+Math.round((x-downX+downY-y)*.9f),-64,63):faderValue(y);
        s.safe(()->{if(applyValue(h,value,!snapshotSaved))snapshotSaved=true;});
    }
    private boolean sameTarget(Pending p,Hit h){
        return p!=null&&h!=null&&p.hit.kind==h.kind&&p.hit.lane==h.lane
            &&p.project==s.project&&p.output==s.output
            &&(h.lane<0||h.lane<s.project.tracks.size()&&p.track==s.project.tracks.get(h.lane));
    }
    private boolean pendingValid(Pending p){
        return sameTarget(p,p.hit)&&d.roll.mode==Roll.MIXER&&enabled(p.hit.lane);
    }
    private void finishPending(boolean apply){
        d.removeCallbacks(finishTap);
        Pending p=pending;pending=null;
        if(apply&&p!=null&&pendingValid(p)&&!panControl(p.hit))
            s.safe(()->applyValue(p.hit,faderValue(p.y),true));
    }
    private void tapContinuous(Hit h,float x,float y,long when){
        if(!enabled(h.lane))return;
        if(doubleCandidate){
            // First tap was withheld. Reset once, with no intermediate level.
            s.safe(()->applyValue(h,panControl(h)?0:100,true));
            doubleCandidate=false;return;
        }
        pending=new Pending(h,x,y,when,s.project,s.output,h.lane<0?null:s.project.tracks.get(h.lane));
        d.postDelayed(finishTap,DOUBLE_MS);
    }
    private void precise(Hit h){
        if(!enabled(h.lane)){s.msg("Ruta de mezcla no disponible");return;}
        Plan project=s.project;Output original=s.output;
        Track track=h.lane<0?null:project.tracks.get(h.lane);
        boolean pan=panControl(h);int min=pan?-64:0,max=pan?63:100;
        int initial=h.lane<0?project.master:pan?track.pan:track.volume;
        String title=h.lane<0?"MASTER":track.name;
        java.util.function.IntFunction<String> show=n->title+" · "+(pan?"PAN "+panLabel(n):"Volumen "+n+"%");
        SeqDialog box=new SeqDialog(s,show.apply(initial));
        box.paragraph(pan?"Panorama exacto −64 a +63. C = centro.":"Nivel exacto de 0 a 100%.");
        SeekBar seek=box.seek(min,max,initial);box.add(seek);
        LinearLayout row=new LinearLayout(box.getContext());row.setGravity(Gravity.CENTER_VERTICAL);
        TextView minus=box.button("−1",false),plus=box.button("+1",false);
        EditText input=box.input(Integer.toString(initial));
        input.setContentDescription(pan?"Panorama exacto":"Volumen exacto");
        input.setGravity(Gravity.CENTER);input.setInputType(InputType.TYPE_CLASS_NUMBER|(pan?InputType.TYPE_NUMBER_FLAG_SIGNED:0));
        // Reapply content and palette after changing the Android input type.
        input.setTextColor(box.fg);input.setText(Integer.toString(initial));
        input.setSelection(input.length());input.setSelectAllOnFocus(true);
        row.addView(minus,new LinearLayout.LayoutParams(box.dp(66),-2));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(0,-2,1);ip.setMargins(box.dp(8),0,box.dp(8),0);
        row.addView(input,ip);row.addView(plus,new LinearLayout.LayoutParams(box.dp(66),-2));box.add(row);
        final boolean[] syncing={false};
        java.util.function.IntConsumer syncValue=n->{
            syncing[0]=true;
            seek.setProgress(n-min);input.setText(Integer.toString(n));input.setSelection(input.length());
            box.heading.setText(show.apply(n));box.accept.setEnabled(true);box.accept.setAlpha(1f);
            syncing[0]=false;
        };
        box.footer("Aplicar",()->{
            Plan.req(s.project==project&&(s.output==original||s.output==null)
                &&(track==null||h.lane<project.tracks.size()&&project.tracks.get(h.lane)==track),"Proyecto o pista cambiados");
            int value=Integer.parseInt(input.getText().toString());
            Plan.req(value>=min&&value<=max,"Valor fuera de rango");
            applyValue(h,value,true);
        });
        // Controls update only the dialog's local value. The real mixer is
        // changed once by Apply through Studio and its existing PLAY mailbox.
        minus.setOnClickListener(v->syncValue.accept(Math.max(min,min+seek.getProgress()-1)));
        plus.setOnClickListener(v->syncValue.accept(Math.min(max,min+seek.getProgress()+1)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean user){if(!syncing[0])syncValue.accept(min+progress);}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence value,int start,int count,int after){}
            public void onTextChanged(CharSequence value,int start,int before,int count){}
            public void afterTextChanged(Editable value){
                if(syncing[0])return;
                try{
                    int n=Integer.parseInt(value.toString());
                    if(n<min||n>max)throw new NumberFormatException();
                    syncing[0]=true;seek.setProgress(n-min);syncing[0]=false;
                    box.heading.setText(show.apply(n));box.accept.setEnabled(true);box.accept.setAlpha(1f);
                }catch(NumberFormatException invalid){
                    syncing[0]=false;box.accept.setEnabled(false);box.accept.setAlpha(.45f);
                }
            }
        });
        box.showWindow();
    }
    private boolean discrete(Hit h){return h!=null&&!continuous(h);}
    private void help(Hit h){
        String message=switch(h.kind){
            case PARAMETERS -> "Abrir parámetros originales de la pista seleccionada.";
            case SELECT -> "Seleccionar pista · abre sus controles sin modificar notas ni reproducción.";
            case MUTE -> "Mute · silencia esta pista. Conserva sus notas y reservas; las colas FX compartidas pueden continuar.";
            case SOLO -> "Solo · escucha las pistas en solo. Los conmutadores M/S son independientes.";
            case PREVIOUS -> "Desplazar canales a la izquierda; MASTER permanece fijo.";
            case NEXT -> "Desplazar canales a la derecha; MASTER permanece fijo.";
            case RESOURCES -> "Recursos · datos medidos de salida, voces, memoria y límites. Sin estimaciones por instrumento.";
            case PAN_VALUE -> "Toca el valor para ajustar panorama exacto. Doble toque en el mando: centro.";
            case VOLUME_VALUE,MASTER_VALUE -> "Toca el valor para ajuste exacto. Doble toque en el fader: 100%.";
            default -> "";
        };
        s.msg(message);
    }
    private void click(Hit h,float x,float y){
        switch(h.kind){
            case MASTER,FADER,PAN -> {} // arbitrated separately for double-tap
            case VOLUME_VALUE,MASTER_VALUE,PAN_VALUE -> precise(h);
            case SELECT -> s.safe(()->d.roll.lane(h.lane));
            case PARAMETERS -> s.safe(()->{if(s.lane!=h.lane)d.roll.lane(h.lane);s.inspect(-1);});
            case MUTE,SOLO -> {if(enabled(h.lane))s.safe(()->s.toggleMix(h.lane,h.kind==Kind.MUTE));}
            case PREVIOUS -> scrollTo(offset-stride()*5);
            case NEXT -> scrollTo(offset+stride()*5);
            case RESOURCES -> ResourcePanel.show(s);
        }
    }
    void cancelProfile(){anchor=offset/stride();finishPending(false);cancel();}
    void cancel(){d.removeCallbacks(heldHelp);captured=false;cancelled=false;hit=null;pointer=-1;scrolling=false;dragging=false;helpShown=false;doubleCandidate=false;}
    boolean touch(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            cancel();
            float x=d.logicalX(e.getX()),y=d.logicalY(e.getY());
            if(y<TOP||y>BOTTOM||x<LEFT||x>1268){finishPending(false);return false;}
            captured=true;pointer=e.getPointerId(0);downX=x;downY=y;startOffset=offset;
            hit=hitAt(x,y);snapshotSaved=false;
            if(pending!=null){
                long gap=e.getEventTime()-pending.when;
                boolean match=sameTarget(pending,hit)&&gap>=0&&gap<=DOUBLE_MS
                    &&Math.hypot(x-pending.x,y-pending.y)<=DOUBLE_SLOP;
                // The second tap owns the gesture only until a drag starts.
                // A second drag cancels the withheld first tap, rather than
                // applying an unwanted gain jump or center reset.
                boolean same=sameTarget(pending,hit);
                finishPending(!same||gap<0||gap>DOUBLE_MS);
                doubleCandidate=match;
            }
            if(hit!=null&&hit.kind==Kind.PAN)startPan=s.project.tracks.get(hit.lane).pan;
            if(discrete(hit))d.postDelayed(heldHelp,500);
            return true;
        }
        if(action==MotionEvent.ACTION_CANCEL){boolean was=captured;finishPending(false);cancel();d.invalidate();return was;}
        if(!captured)return false;
        if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){d.removeCallbacks(heldHelp);finishPending(false);cancelled=true;doubleCandidate=false;return true;}
        if(cancelled){if(action==MotionEvent.ACTION_UP)cancel();return true;}
        int at=e.findPointerIndex(pointer);
        if(at<0){cancel();return true;}
        float x=d.logicalX(e.getX(at)),y=d.logicalY(e.getY(at));
        float dx=x-downX,dy=y-downY;
        if(helpShown){if(action==MotionEvent.ACTION_UP)cancel();return true;}
        if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
            if(!scrolling&&!dragging&&Math.max(Math.abs(dx),Math.abs(dy))>=8){
                d.removeCallbacks(heldHelp);doubleCandidate=false;
                // Horizontal motion in the track viewport is scrolling unless
                // the dedicated PAN control owns the gesture. Master never scrolls.
                if(downX<RIGHT&&downY>=STRIP_TOP&&Math.abs(dx)>Math.abs(dy)*1.25f
                    &&(hit==null||hit.kind!=Kind.PAN))scrolling=true;
                else dragging=true;
            }
            if(scrolling)scrollTo(startOffset-dx);
            else if(dragging&&hit!=null&&(hit.kind==Kind.FADER||hit.kind==Kind.MASTER||hit.kind==Kind.PAN))adjust(hit,x,y);
            else if(action==MotionEvent.ACTION_UP&&hit!=null&&!dragging&&hit.bounds.contains(x,y)){
                if(discrete(hit)&&e.getEventTime()-e.getDownTime()>=500)help(hit);
                else if(continuous(hit)&&e.getEventTime()-e.getDownTime()<500)tapContinuous(hit,x,y,e.getEventTime());
                else click(hit,x,y);
            }
            if(action==MotionEvent.ACTION_UP)cancel();
            d.invalidate();
        }
        return true;
    }
}
