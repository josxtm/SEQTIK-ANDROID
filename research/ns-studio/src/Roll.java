// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
import static org.mwave.seqtik.soundlab.Edit.*;

final class Roll {
    static final int ARRANGE=0,PIANO=1,DRUMS=2,KEYS=3;
    final Desk d;final Studio s;final Edit e;
    final Map<Integer,Integer> held=new HashMap<>();
    final Map<Integer,Integer> tokens=new HashMap<>();
    int mode,rows=12,low=60,bars=1,steps=16,base=48,shape,vel=96,cursor;
    boolean multi,listen=true,insert;
    int drag=-1,edge,hit=-1,delta,pitchDelta,dragVel,startPitch,startTick;
    float x0,y0;
    boolean moved;
    Roll(Desk desk){d=desk;s=d.s;e=new Edit(s);}
    boolean drum(){return (s.track().id>>8)==10&&!s.track().pcm();}
    void open(int m){
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de vista");
        req(m!=DRUMS||drum(),"Selecciona DRUM en la pista");
        cancel();s.quiet();mode=m;s.tool=1;multi=false;s.record=false;
        if(m==DRUMS)shape=0;
        if(m!=ARRANGE){s.bar=clamp(s.bar,0,32-width());if(cursor<s.bar*3840||cursor>=(s.bar+width())*3840)cursor=s.bar*3840;}
        else s.bar=Math.min(s.bar,32-s.zoom);
    }
    void lane(int i){
        req(i>=0&&i<s.project.tracks.size(),"Pista inválida");
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de pista");
        cancel();s.quiet();s.lane=i;e.clear();s.first=i/6*6;
        if(mode==DRUMS&&!drum())mode=PIANO;
    }
    int width(){return mode==DRUMS?1:bars;}
    int span(){return width()*3840;}
    int unit(){return mode==DRUMS?3840/steps:s.step;}
    int snap(int at){return s.snap?Math.round(at/(float)s.step)*s.step:at;}
    int raw(float x){return s.bar*3840+(int)((x-134)*span()/1134);}
    float x(int tick){return 134+(tick-s.bar*3840)*1134f/span();}
    int rowCount(){return mode==DRUMS?8:rows;}
    float h(){return 390f/rowCount();}
    int noteAt(float y){
        int r=clamp((int)((y-178)/h()),0,rowCount()-1);
        return mode==DRUMS?DRUM[r]:low+rows-1-r;
    }
    int row(int pitch){
        if(mode!=DRUMS)return low+rows-1-pitch;
        for(int i=0;i<8;i++)if(DRUM[i]==pitch)return i;
        return -1;
    }
    void zoom(boolean in){
        if(mode==ARRANGE)s.zoom=clamp(in?s.zoom/2:s.zoom*2,1,32);
        else if(mode==DRUMS)steps=in?16:32;
        else bars=clamp(in?bars/2:bars*2,1,8);
        s.bar=Math.min(s.bar,32-(mode==ARRANGE?s.zoom:width()));
    }
    void nav(int by){s.bar=clamp(s.bar+by,0,32-width());cursor=s.bar*3840;}
    void tabs(Canvas c,int y){
        String[] names={"▤   Pistas","▥   Piano Roll","▦   Drum Grid","♬   Teclado"};
        for(int i=0;i<4;i++){int k=i;d.key(c,108+i*190,y,180,names[i],mode==i,()->open(k));}
        d.key(c,875,y,211,s.track().name+"  ▾",false,()->{
            s.choose("Pista",s.project.tracks.stream().map(t->t.name).toArray(String[]::new),this::lane);
        });
        d.key(c,1127,y,276,(s.track().pcm()?"PCM":s.sounds.get(s.track().id))+"  ▾",false,s::instrument);
    }
    void draw(Canvas c,int tick){
        tabs(c,683);
        d.key(c,41,122,55,"‹",false,()->nav(-width()));
        d.text(c,"C. "+(s.bar+1),108,122,17,d.fg);
        d.key(c,176,122,55,"›",false,()->nav(width()));
        if(mode==DRUMS){
            d.key(c,265,122,85,"16",steps==16,()->steps=16);
            d.key(c,360,122,85,"32",steps==32,()->steps=32);
            d.text(c,"FELUCCA  /  DRUM",557,122,18,d.accent);
        }else{
            for(int i=0;i<2;i++){
                int by=i==0?-12:12;
                d.key(c,265+101*i,122,94,i==0?"− Oct":"+ Oct",false,()->{
                    if(mode==KEYS)base=clamp(base+by,12,96);else low=clamp(low+by,1,128-rows);
                });
            }
            if(mode==PIANO){
                d.key(c,464,122,86,"↕ −",false,()->{rows=Math.min(24,rows+4);low=Math.min(low,128-rows);});
                d.key(c,557,122,86,"↕ +",false,()->rows=Math.max(8,rows-4));
                d.key(c,642,122,75,"Multi",multi,()->{multi=!multi;s.tool=0;});
                d.key(c,717,122,62,"Q",false,e::quantize);
            }else{
                d.key(c,520,122,185,"Insertar",insert,()->insert=!insert);
                d.key(c,682,122,115,"⌖ Inicio",false,()->cursor=s.bar*3840);
            }
            d.key(c,830,122,151,CHORD[shape]+"  ▾",shape!=0,()->s.choose("Acorde",CHORD,i->shape=i));
        }
        d.key(c,986,122,129,"Escucha",listen,()->{listen=!listen;if(!listen)s.quiet();});
        d.key(c,1165,122,208,"♪   1/"+(3840/unit())+"    ·    "+vel,false,()->s.slider("Velocidad",1,127,vel,v->{vel=v;if(mode!=KEYS&&!e.selected.isEmpty())e.velocity(v);}));
        if(mode==KEYS){keyboard(c);return;}
        int cols=mode==DRUMS?steps:Math.max(4*bars,span()/s.step);
        for(int j=0;j<cols;j++){
            float xx=134+1134f*j/cols;
            if(cols<=32||j%(cols/16)==0)d.text(c,""+(j+1),xx+12,161,13,d.muted);
        }
        for(int i=0;i<rowCount();i++){
            float y=178+i*h();int k=noteAt(y+1);
            boolean black=NAMES[k%12].contains("♯");
            d.box(c,10,y,119,h()-1,mode==DRUMS?d.card:black?0xff252833:0xffe6e9ed);
            d.text(c,mode==DRUMS?drumName(s.track(),i):name(k),69,y+h()/2,rows>16?12:15,mode==DRUMS?d.fg:black?Color.WHITE:Color.BLACK);
            if(mode==DRUMS){
                for(int j=0;j<cols;j++){
                    float w=1134f/cols;
                    d.box(c,135+j*w,y+2,w-3,h()-4,j%8<4?d.card:d.line);
                }
            }else{
                d.p.setStyle(Paint.Style.FILL);d.p.setColor(black?d.bg:d.card);c.drawRect(134,y,1268,y+h()-1,d.p);
            }
        }
        if(s.grid&&mode==PIANO)for(int j=0;j<=cols;j++){
            float pos=134+1134f*j/cols;
            d.stroke(c,j%Math.max(1,cols/(4*bars))==0?d.line:(s.light?0xffd6d9df:0xff333740),pos,178,pos,568);
        }
        d.text(c,"VEL  "+(dragVel>0?dragVel:vel),68,610,16,d.accent);
        d.box(c,134,577,1134,72,d.card);
        c.save();c.clipRect(134,177,1268,650);
        for(int i=0;i<e.notes().size();i++){
            Note n=e.notes().get(i);boolean sel=e.selected.contains(i);
            if(sel&&moved&&drag==1)try{n=shift(n,delta,pitchDelta,edge);}catch(IllegalArgumentException ex){}
            int value=sel&&dragVel>0?dragVel:n.velocity();
            float left=x(n.start()),w=Math.max(5,x(n.start()+n.length())-left);
            if(mode==DRUMS)w=1134f/steps*(1-n.start()%unit()/(float)unit())-3;
            for(int k:n.pitches()){
                int rr=row(k);if(rr<0||rr>=rowCount())continue;
                float top=178+rr*h();
                d.p.setStyle(Paint.Style.FILL);
                d.p.setColor(sel?d.fg:d.trackColor(s.lane));
                if(mode==DRUMS)d.p.setAlpha(70+value*185/127);
                c.drawRoundRect(left+1,top+2,left+w-1,top+h()-2,5,5,d.p);
                if(w>41&&h()>20)d.text(c,mode==DRUMS?""+value:name(k),left+w/2,top+h()/2,13,sel?d.bg:s.light?Color.WHITE:Color.BLACK);
                if(sel&&w>30&&mode==PIANO)for(float px:new float[]{left+6,left+w-6})d.stroke(c,0xff235447,px,top+6,px,top+h()-6);
            }
            d.p.setStyle(Paint.Style.FILL);d.p.setColor(sel?d.fg:d.trackColor(s.lane));
            c.drawRect(left+1,645-value*.5f,left+Math.min(17,w),645,d.p);
        }
        float head=x(s.output==null?cursor:tick);d.stroke(c,0xffff5757,head,178,head,648);c.restore();
    }
    final int[] white={0,2,4,5,7,9,11,12,14,16,17,19,21,23};
    boolean sharp(int i){return i>0&&i<14&&white[i]-white[i-1]==2;}
    int key(float x,float y){
        if(x<10||x>=1270||y<256||y>643)return -1;
        float u=(x-10)/90;int b=Math.round(u);
        return base+(y<484&&sharp(b)&&Math.abs(b-u)<.31?white[b]-1:white[(int)u]);
    }
    void keyboard(Canvas c){
        for(int i=0;i<CHORD.length;i++){
            int k=i;d.key(c,75+i*125,185,115,CHORD[i],shape==i,()->shape=k);
        }
        d.text(c,(s.record?"REC":insert?"INSERTAR":"ESCUCHA")+"    ·    "+name(base)+" – "+name(base+23)+"    ·    "+(cursor/3840+1)+"."+(cursor%3840/960+1)+"    ·    "+s.track().name,640,231,20,d.accent);
        for(int i=0;i<14;i++){
            int k=base+white[i];
            d.box(c,10+i*90,256,88,387,held.containsValue(k)?d.accent:0xfff2f4f8);
            d.text(c,name(k),54+i*90,609,20,Color.BLACK);
        }
        for(int i=1;i<14;i++)if(sharp(i)){
            int k=base+white[i]-1;
            d.box(c,i*90-18,256,56,228,held.containsValue(k)?d.accent:0xff171922);
            d.text(c,name(k),i*90+10,456,15,held.containsValue(k)?Color.BLACK:Color.WHITE);
        }
    }
    void release(int pointer){
        Integer id=tokens.remove(pointer);if(id!=null)s.up(id);
        held.remove(pointer);
    }
    void cancel(){
        for(int p:new ArrayList<>(held.keySet()))release(p);
        drag=-1;dragVel=0;moved=false;
    }
    void touchKey(int pointer,int pitch)throws Exception{
        if(held.getOrDefault(pointer,-1)==pitch)return;
        release(pointer);if(pitch<0)return;
        List<Integer> keys=chord(pitch,shape);
        boolean first=held.isEmpty();
        if(s.record||insert&&s.output==null){
            int at=s.output==null?cursor:s.output.position();
            if(s.output!=null){req(s.record&&!s.output.pause&&s.output.head>0,"Arma REC antes de reproducir");at=s.snap?at/s.step*s.step:at;}
            else if(!first)at=Math.max(0,cursor-s.step);
            Note n=new Note(at,s.step,vel,keys);
            if(s.output!=null){
                ArrayList<Note> list=new ArrayList<>(e.notes());list.add(n);validate(list);s.track().notes=list;
            }else{
                e.add(n);
                if(first){cursor=at+s.step;s.bar=Math.min(32-width(),cursor/3840);}
            }
        }
        held.put(pointer,pitch);
        if(listen)tokens.put(pointer,s.preview(keys,vel,true));
    }
    int find(int pitch,int tick){
        for(int i=e.notes().size()-1;i>=0;i--){
            Note n=e.notes().get(i);
            if(n.pitches().contains(pitch)&&tick>=n.start()&&tick<n.start()+(mode==DRUMS?unit()-n.start()%unit():n.length()))return i;
        }
        return -1;
    }
    void down(float x,float y)throws Exception{
        s.idle();drag=0;x0=x;y0=y;delta=pitchDelta=dragVel=edge=0;moved=false;
        if(y>=570){
            if(x<134){drag=4;return;}
            int near=-1;float dist=30;
            for(int i=0;i<e.notes().size();i++){
                float gap=Math.abs(x(e.notes().get(i).start())+6-x);
                if(gap<dist||(gap==dist&&e.selected.contains(i))){dist=gap;near=i;}
            }
            if(near>=0&&!e.selected.contains(near))e.select(near,false);
            if(!e.selected.isEmpty()){drag=2;move(x,y);}
            return;
        }
        startPitch=noteAt(y);
        if(x<134){
            drag=3;
            if(listen)tokens.put(-1,s.preview(List.of(startPitch),vel,true));
            held.put(-1,startPitch);return;
        }
        startTick=raw(x);
        hit=find(startPitch,startTick);
        drag=1;
        if(hit>=0&&mode==PIANO){
            Note n=e.notes().get(hit);
            float a=x(n.start()),b=x(n.start()+n.length()),limit=Math.min(17,(b-a)*.22f);
            edge=x-a<limit?-1:b-x<limit?1:0;
        }
    }
    void move(float x,float y){
        if(Math.abs(x-x0)>5||Math.abs(y-y0)>5)moved=true;
        if(drag==2)dragVel=clamp(Math.round((645-y)*2),1,127);
        if(drag!=1||!moved||hit<0)return;
        if(!e.selected.contains(hit))e.select(hit,false);
        Note n=e.notes().get(hit);
        if(mode==DRUMS){if(e.selected.size()>1)e.select(hit,false);dragVel=clamp(n.velocity()+Math.round(y0-y),1,127);return;}
        int anchor=n.start()+(edge>0?n.length():0);
        delta=Math.abs(x-x0)<6?0:snap(anchor+raw(x)-startTick)-anchor;
        pitchDelta=edge==0?noteAt(y)-startPitch:0;
    }
    void up(float x,float y)throws Exception{
        try{
            if(drag==3){release(-1);return;}
            if(drag==4){s.slider("Velocidad",1,127,vel,v->{vel=v;e.velocity(v);});return;}
            if(drag==2){move(x,y);vel=dragVel;e.velocity(vel);return;}
            if(drag!=1)return;
            move(x,y);
            int tick=mode==DRUMS||s.snap?startTick/unit()*unit():startTick;
            cursor=tick;
            if(moved&&hit>=0){
                if(mode==DRUMS){e.velocity(dragVel);return;}
                List<Note> next=new ArrayList<>(e.notes());
                for(int i:e.selected)next.set(i,shift(next.get(i),delta,pitchDelta,edge));
                e.commit(next);preview(next.get(hit));return;
            }
            if(s.tool==4){e.paste(tick);return;}
            if(hit>=0){
                if(s.tool==2||mode==DRUMS&&s.tool==1){e.select(hit,false);e.remove();return;}
                if(s.tool==3){if(!e.selected.contains(hit))e.select(hit,false);e.split(mode==DRUMS?startTick:snap(startTick));return;}
                e.select(hit,multi);preview(e.notes().get(hit));return;
            }
            if(s.tool!=1){e.clear();return;}
            Note n=new Note(tick,mode==DRUMS?unit()/2:s.step,vel,chord(startPitch,mode==DRUMS?0:shape));
            e.add(n);preview(n);
        }finally{drag=-1;dragVel=0;moved=false;}
    }
    void preview(Note n)throws Exception{if(listen)s.preview(n.pitches(),n.velocity(),false);}
    boolean input(MotionEvent ev){
        int action=ev.getActionMasked(),a=ev.getActionIndex();
        float x=ev.getX(a)*1280/d.getWidth(),y=ev.getY(a)*720/d.getHeight();
        if(action==MotionEvent.ACTION_CANCEL){cancel();d.invalidate();return true;}
        if(mode==KEYS&&(!held.isEmpty()||y>=256&&y<=643)){
            s.safe(()->{
                int id=ev.getPointerId(a);
                if(action==1)cancel();else if(action==6)release(id);
                else if(action==0||action==5)touchKey(id,key(x,y));
                else if(action==2&&!insert&&!s.record)for(int i=0;i<ev.getPointerCount();i++)
                    touchKey(ev.getPointerId(i),key(ev.getX(i)*1280/d.getWidth(),ev.getY(i)*720/d.getHeight()));
            });return true;
        }
        if(mode==PIANO||mode==DRUMS){
            if(action==0&&x<1268&&y>=178&&y<=650){s.safe(()->down(x,y));return true;}
            if(action==0&&x>=134&&x<1268&&y>=146&&y<178){cursor=clamp(snap(raw(x)),0,END-1);d.invalidate();return true;}
            if(drag>=0){
                if(action==1)s.safe(()->up(x,y));else if(action==2)s.safe(()->move(x,y));
                else if(action==5)cancel();
                return true;
            }
        }
        return false;
    }
}
