// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.*;
import static org.mwave.seqtik.soundlab.Edit.*;

final class Roll {
    static final int ARRANGE=0,PIANO=1,DRUMS=2,KEYS=3,MIXER=4;
    final Desk d;final Studio s;final Edit e;
    final Map<Integer,Integer> held=new HashMap<>();
    final Map<Integer,Integer> tokens=new HashMap<>();
    int mode,rows=12,low=60,bars=1,steps=16,base=48,shape,vel=96,cursor;
    boolean multi,listen=true,insert;
    int drag=-1,edge,hit=-1,delta,pitchDelta,dragVel,startPitch,startTick;
    float x0,y0;
    boolean moved;
    // Presentation only; velocity edits are previews until a valid pointer-up.
    static final int GRID_TOP=178, ROLL_BOTTOM=649, VEL_MIN=48, VEL_MAX=176;
    int velHeight=72,resizeOrigin;
    boolean velExpanded=true;
    TreeSet<Integer> velocitySelectionBefore;
    // Each musical view owns its visual scale and scroll position. Keyboard keeps
    // using the piano viewport for its insertion cursor, never for key gestures.
    final Viewport[] views={new Viewport(100),new Viewport(800),new Viewport(800)};
    boolean manualNavigation,pinch,viewportCandidate,viewportBlockedUntilUp;
    double initialSpan,anchorTick,initialDistance;
    int pinchA=-1,pinchB=-1;
    Viewport view(){return views[mode==DRUMS?2:mode==PIANO||mode==KEYS?1:0];}
    void syncViewport(){
        s.bar=viewStart()/3840;s.zoom=(int)Math.ceil(views[0].span()/3840.0);
        bars=(int)Math.ceil(views[1].span()/3840.0);
    }
    float percent(){return view().percent();}
    int viewStart(){return view().start();}
    void setPercent(float p){manualNavigation=true;view().percent(p);syncViewport();}
    void setStart(int tick){manualNavigation=true;view().start(tick);syncViewport();}
    void resetZoom(){setPercent(100);}
    void fullView(){setPercent(25);setStart(0);}
    void follow(int tick){
        if(manualNavigation||drag>=0||viewportCandidate||pinch||viewportBlockedUntilUp||mode==KEYS||mode>KEYS)return;
        view().follow(tick);syncViewport();
    }
    void resetViews(){
        for(int i=0;i<views.length;i++){views[i].percent(i==0?100:800);views[i].start(0);}
        manualNavigation=false;syncViewport();
    }
    float paneLeft(){return mode==ARRANGE?248:134;}
    float paneRight(){return 1268;}
    boolean insideViewport(float x,float y){
        if(x<paneLeft()||x>=paneRight())return false;
        return mode==ARRANGE?y>=d.laneTop()&&y<d.laneBottom():(mode==PIANO||mode==DRUMS)&&y>=146&&
            (y<gridBottom()||velExpanded&&y>=velTop()&&y<=ROLL_BOTTOM);
    }
    float logicalX(MotionEvent e,int i){return e.getX(i)*1280/d.getWidth();}
    float logicalY(MotionEvent e,int i){return e.getY(i)*720/d.getHeight();}
    double fraction(float x){return Math.max(0,Math.min(1,(x-paneLeft())/(paneRight()-paneLeft())));}
    double separation(MotionEvent e,int i,int j){return Math.hypot(logicalX(e,j)-logicalX(e,i),logicalY(e,j)-logicalY(e,i));}
    /** Called before other hit testing; once a pinch begins no remaining pointer
        may commit a note, velocity, selection or toolbar action. */
    boolean viewportTouch(MotionEvent ev){
        int a=ev.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            viewportBlockedUntilUp=pinch=false;pinchA=pinchB=-1;
            viewportCandidate=insideViewport(logicalX(ev,0),logicalY(ev,0));
            return false; // allow ordinary single-pointer editor interaction
        }
        if(a==MotionEvent.ACTION_CANCEL){
            boolean consumed=pinch||viewportBlockedUntilUp;
            viewportCandidate=viewportBlockedUntilUp=pinch=false;pinchA=pinchB=-1;
            if(consumed){cancel();d.invalidate();}
            return consumed;
        }
        if(a==MotionEvent.ACTION_POINTER_DOWN&&viewportCandidate&&!pinch&&!viewportBlockedUntilUp){
            // Begin regardless of second contact's position so a stray pointer
            // cannot fall through as a tap or commit a partial note edit.
            cancel();
            pinch=true;viewportBlockedUntilUp=true;manualNavigation=true;
            pinchA=ev.getPointerId(0);pinchB=ev.getPointerId(ev.getActionIndex());
            int i=ev.findPointerIndex(pinchA),j=ev.findPointerIndex(pinchB);
            initialSpan=span();initialDistance=Math.max(2,separation(ev,i,j));
            anchorTick=view().tick(fraction((logicalX(ev,i)+logicalX(ev,j))/2));
            d.invalidate();return true;
        }
        if(viewportBlockedUntilUp){
            if(a==MotionEvent.ACTION_MOVE&&pinch){
                int i=ev.findPointerIndex(pinchA),j=ev.findPointerIndex(pinchB);
                if(i>=0&&j>=0){
                    double dist=Math.max(2,separation(ev,i,j));
                    view().transform(initialSpan,anchorTick,initialDistance,dist,fraction((logicalX(ev,i)+logicalX(ev,j))/2));
                    syncViewport();d.invalidate();
                }
            }else if(a==MotionEvent.ACTION_POINTER_UP){
                int id=ev.getPointerId(ev.getActionIndex());
                if(id==pinchA||id==pinchB)pinch=false; // suppress until final UP
            }else if(a==MotionEvent.ACTION_UP){
                viewportBlockedUntilUp=viewportCandidate=pinch=false;pinchA=pinchB=-1;d.invalidate();
            }
            return true;
        }
        if(a==MotionEvent.ACTION_UP)viewportCandidate=false;
        return false;
    }
    Roll(Desk desk){d=desk;s=d.s;e=new Edit(s);}
    boolean drum(){return (s.track().id>>8)==10&&!s.track().pcm();}
    void open(int m){
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de vista");
        req(m!=DRUMS||drum(),"Selecciona DRUM en la pista");
        cancel();s.quiet();mode=m;s.record=false;
        if(m==DRUMS)shape=0;
        syncViewport();
        if(m!=ARRANGE&&m<=KEYS&&(cursor<viewStart()||cursor>=viewStart()+span()))cursor=viewStart();
    }
    void lane(int i){
        req(i>=0&&i<s.project.tracks.size(),"Pista inválida");
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de pista");
        cancel();s.quiet();s.lane=i;e.clear();s.first=i/6*6;
        if(mode==DRUMS&&!drum())mode=PIANO;
        syncViewport();
    }
    int width(){return (int)Math.ceil(span()/3840.0);}
    int span(){return view().span();}
    int unit(){return mode==DRUMS?3840/steps:s.step;}
    int snap(int at){return s.snap?Math.round(at/(float)s.step)*s.step:at;}
    int raw(float x){return clamp(viewStart()+(int)((x-134)*span()/1134),0,END-1);}
    float x(int tick){return 134+(tick-viewStart())*1134f/span();}
    int rowCount(){return mode==DRUMS?8:rows;}
    float velTop(){return ROLL_BOTTOM-(velExpanded?velHeight:28);}
    float gridBottom(){return velTop()-9;}
    float velFloor(){return ROLL_BOTTOM-4;}
    float velRange(){return Math.max(1,velHeight-8.5f);}
    float velocityY(int value){return velFloor()-value*velRange()/127f;}
    int velocityAt(float y){return clamp(Math.round((velFloor()-y)*127/velRange()),1,127);}
    float h(){return (gridBottom()-GRID_TOP)/rowCount();}
    int noteAt(float y){
        int r=clamp((int)((y-GRID_TOP)/h()),0,rowCount()-1);
        return mode==DRUMS?DRUM[r]:low+rows-1-r;
    }
    int row(int pitch){
        if(mode!=DRUMS)return low+rows-1-pitch;
        for(int i=0;i<8;i++)if(DRUM[i]==pitch)return i;
        return -1;
    }
    void zoom(boolean in){
        if(mode<=DRUMS)setPercent(percent()*(in?2:.5f));
    }
    void nav(int by){setStart(viewStart()+by*3840);cursor=viewStart();}
    void tabs(Canvas c,int y){
        String[] names={"▤ Pistas","▥ Piano Roll","▦ Drum Grid","♬ Teclado","≡ Mixer"};
        for(int i=0;i<names.length;i++){int k=i;d.key(c,80+i*151,y,146,names[i],mode==i,()->open(k));}
        d.key(c,875,y,211,s.track().name+"  ▾",false,()->{
            s.choose("Pista",s.project.tracks.stream().map(t->t.name).toArray(String[]::new),this::lane);
        });
        d.key(c,1127,y,276,(s.track().pcm()?"PCM":s.sounds.get(s.track().id))+"  ▾",false,s::instrument);
    }
    /** Adaptive visual hierarchy, independent of actual musical snap/steps. */
    static int gridStep(int span,int subdivision,float pixelWidth){
        int sub=clamp(subdivision,1,960);
        if(pixelWidth*sub/span>=9)return sub;
        if(pixelWidth*960/span>=9)return 960;
        return 3840;
    }
    static int gridColor(int tick,boolean light){
        return tick%3840==0?(light?0xff7d8795:0xff7b8792):
            tick%960==0?(light?0xffb3bac4:0xff48515c):
            (light?0xffd8dce2:0xff303740);
    }
    static float gridWidth(int tick){return tick%3840==0?2.5f:tick%960==0?1.5f:1f;}
    void gridLine(Canvas c,int tick,float top,float bottom){
        d.p.setColor(gridColor(tick,s.light));d.p.setStyle(Paint.Style.STROKE);
        d.p.setStrokeWidth(gridWidth(tick));float xx=x(tick);c.drawLine(xx,top,xx,bottom,d.p);
    }
    boolean isBlack(int pitch){return NAMES[pitch%12].contains("♯");}
    float keyWidth(int pitch){return isBlack(pitch)?80:119;}
    void sideKeys(Canvas c){
        for(int i=0;i<rowCount();i++){
            int pitch=low+rows-1-i;
            float y=GRID_TOP+i*h();
            boolean down=held.containsValue(pitch),black=isBlack(pitch);
            d.box(c,10,y,119,h()-1,d.card);
            int color=down?d.accent:black?0xff252833:0xffeef0f4;
            d.box(c,10,y,keyWidth(pitch),h()-1,color);
            int text=Color.luminance(color)>.179f?Color.BLACK:Color.WHITE;
            d.text(c,name(pitch),10+keyWidth(pitch)/2,y+h()/2,clamp(Math.round(h()*.68f),9,15),text);
        }
    }
    record VelBar(int index,float left,float right){}
    List<VelBar> velocityBars(){
        TreeMap<Integer,List<Integer>> groups=new TreeMap<>();
        for(int i=0;i<e.notes().size();i++){
            Note n=e.notes().get(i);
            if(n.start()<viewStart()||n.start()>=viewStart()+span())continue;
            if(mode==DRUMS&&n.pitches().stream().noneMatch(k->row(k)>=0))continue;
            groups.computeIfAbsent(n.start(),v->new ArrayList<>()).add(i);
        }
        ArrayList<VelBar> bars=new ArrayList<>();
        for(var group:groups.entrySet()){
            float left=x(group.getKey());
            Integer next=groups.higherKey(group.getKey());
            float available=Math.max(1,(next==null?1268:x(next))-left-1);
            int count=group.getValue().size();
            float w=Math.min(17,available/count);
            for(int i=0;i<count;i++){
                float a=left+i*w,b=a+w;
                bars.add(new VelBar(group.getValue().get(i),a,b));
            }
        }
        return bars;
    }
    int velocityHit(float xx){
        // A visible, uniquely intersected bar is direct selection; otherwise
        // existing selected notes are the explicit editing cohort.
        for(VelBar bar:velocityBars())if(xx>=bar.left&&xx<bar.right&&bar.right-bar.left>=1.5f)return bar.index;
        return -1;
    }
    int velocityColor(Note n,boolean selected){
        if(selected)return d.fg;
        int r=mode==DRUMS?n.pitches().stream().mapToInt(this::row).filter(i->i>=0).findFirst().orElse(0):0;
        return mode==DRUMS?drumColor(r):d.trackColor(s.lane);
    }
    String velocityLabel(){
        if(dragVel>0)return ""+dragVel;
        int value=-1;
        for(int i:e.selected){
            if(i<0||i>=e.notes().size())continue;
            int next=e.notes().get(i).velocity();
            if(value>=0&&value!=next)return "Mixto";
            value=next;
        }
        return ""+(value>=0?value:vel);
    }
    void velocityPanel(Canvas c,int gridUnit,int gridFirst,int last){
        float top=velTop(),bottom=ROLL_BOTTOM;
        d.box(c,10,top,119,bottom-top,d.card);d.box(c,134,top,1134,bottom-top,d.card);
        if(!velExpanded){
            d.text(c,"VEL  ▴",69,(top+bottom)/2,15,d.accent);
            d.text(c,"Mostrar velocidades",700,(top+bottom)/2,14,d.muted);return;
        }
        // Separate resize grip from note grid and editable velocity bars.
        d.stroke(c,d.muted,550,gridBottom()+4,730,gridBottom()+4);
        d.text(c,"↕",69,top+5,12,d.muted);
        d.text(c,"VEL  ▾",69,top+(bottom-top)*.34f,15,d.accent);
        d.text(c,velocityLabel(),69,top+(bottom-top)*.73f,17,d.fg);
        c.save();c.clipRect(134,top,1268,bottom);
        if(s.grid||mode==DRUMS)for(int t=gridFirst;t<=last;t+=gridUnit)gridLine(c,t,top,bottom);
        for(VelBar bar:velocityBars()){
            Note n=e.notes().get(bar.index);
            boolean selected=e.selected.contains(bar.index);
            int v=selected&&dragVel>0?dragVel:n.velocity();
            float gap=Math.min(1,(bar.right-bar.left)*.13f);
            d.p.setStyle(Paint.Style.FILL);d.p.setColor(velocityColor(n,selected));
            c.drawRect(bar.left+gap,velocityY(v),bar.right-gap,velFloor(),d.p);
            if(selected&&bar.right-bar.left>=12){
                d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(1.5f);d.p.setColor(d.accent);
                c.drawRect(bar.left+gap,velocityY(v),bar.right-gap,velFloor(),d.p);
            }
            if(selected&&bar.right-bar.left>=10)d.text(c,""+v,(bar.left+bar.right)/2,Math.max(top+9,velocityY(v)-8),11,d.fg);
        }
        c.restore();
    }
    void draw(Canvas c,int tick){
        tabs(c,683);
        d.key(c,41,122,55,"‹",false,()->{setStart(viewStart()-span());cursor=viewStart();});
        d.text(c,"C. "+(viewStart()/3840+1),108,122,17,d.fg);
        d.key(c,176,122,55,"›",false,()->{setStart(viewStart()+span());cursor=viewStart();});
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
                d.key(c,682,122,115,"⌖ Inicio",false,()->cursor=viewStart());
            }
            d.key(c,830,122,151,CHORD[shape]+"  ▾",shape!=0,()->s.choose("Acorde",CHORD,i->shape=i));
        }
        d.key(c,986,122,129,"Escucha",listen,()->{listen=!listen;if(!listen)s.quiet();});
        d.key(c,1165,122,208,"♪   1/"+(3840/unit())+"    ·    "+vel,false,()->s.slider("Velocidad",1,127,vel,v->{vel=v;if(mode!=KEYS&&!e.selected.isEmpty())e.velocity(v);}));
        if(mode==KEYS){keyboard(c);return;}
        // A step has an absolute TIK position, independent of the visible width.
        int subdivision=mode==DRUMS?unit():Math.min(240,s.step);
        int start=viewStart(),last=start+span();
        int gridUnit=gridStep(span(),subdivision,1134f),gridFirst=start/gridUnit*gridUnit;
        float gridW=1134f*gridUnit/span();
        c.save();c.clipRect(134,145,1268,175);
        for(int t=gridFirst;t<=last;t+=gridUnit){
            float xx=x(t);
            if(t%3840==0){
                int every=1134f*3840/span()<38?2:1;
                if(t/3840%every==0)d.text(c,"C."+(t/3840+1),xx+16,161,13,d.fg);
            }else if(t%960==0&&1134f*960/span()>=27)d.text(c,mode==DRUMS?"P"+(t%3840/960+1):""+(t%3840/960+1),xx+(mode==DRUMS?16:9),161,13,d.fg);
            else if(mode==DRUMS&&gridW>=40)d.text(c,""+(t%3840/unit()+1),xx+12,161,12,d.muted);
        }
        c.restore();
        if(mode==PIANO)sideKeys(c);
        for(int i=0;i<rowCount();i++){
            float y=GRID_TOP+i*h();int k=noteAt(y+Math.min(1,h()/2));
            boolean black=isBlack(k);
            if(mode==DRUMS){
                boolean pressed=held.containsValue(k);
                d.box(c,10,y,119,h()-1,pressed?d.accent:d.card);
                d.p.setColor(drumColor(i));d.p.setStyle(Paint.Style.FILL);c.drawRoundRect(13,y+4,19,y+h()-4,3,3,d.p);
                d.text(c,drumName(s.track(),i),69,y+h()/2,15,pressed?(s.light?Color.WHITE:Color.BLACK):d.fg);
            }
            c.save();c.clipRect(134,y,1268,y+h());
            d.p.setStyle(Paint.Style.FILL);
            if(mode==DRUMS){
                // At overview scales sub-pixel cells consume CPU while adding
                // no useful visual distinction. Paint visible beats instead.
                int cell=gridUnit<=960?gridUnit:960;
                float w=1134f*cell/span();
                for(int t=start/cell*cell;t<last;t+=cell){
                    int beat=t/960%4;
                    d.p.setColor(s.light?(beat%2==0?0xfff1f3f5:0xffe7eaee):(beat%2==0?0xff17191f:0xff1d2027));
                    float left=x(t);c.drawRect(left+Math.min(1,w*.12f),y+2,left+Math.max(.5f,w-Math.min(1,w*.12f)),y+h()-2,d.p);
                }
            }else{
                d.p.setColor(black?d.bg:d.card);c.drawRect(134,y,1268,y+h()-1,d.p);
            }
            c.restore();
        }
        if(s.grid||mode==DRUMS){
            c.save();c.clipRect(134,GRID_TOP,1268,gridBottom());
            for(int t=gridFirst;t<=last;t+=gridUnit)gridLine(c,t,GRID_TOP,gridBottom());
            c.restore();
        }
        c.save();c.clipRect(134,GRID_TOP-1,1268,gridBottom());
        for(int i=0;i<e.notes().size();i++){
            Note n=e.notes().get(i);boolean sel=e.selected.contains(i);
            if(sel&&moved&&drag==1)try{n=shift(n,delta,pitchDelta,edge);}catch(IllegalArgumentException ex){}
            int value=sel&&dragVel>0?dragVel:n.velocity();
            float left=x(n.start()),w=Math.max(2,x(n.start()+n.length())-left);
            if(mode==DRUMS)w=Math.max(2,x(n.start()+unit()-n.start()%unit())-left-1);
            for(int k:n.pitches()){
                int rr=row(k);if(rr<0||rr>=rowCount())continue;
                float top=GRID_TOP+rr*h();
                d.p.setStyle(Paint.Style.FILL);
                int fill=sel?d.fg:mode==DRUMS?drumColor(rr):d.trackColor(s.lane);
                d.p.setColor(fill);
                if(mode==DRUMS&&!sel){
                    int alpha=176+value*79/127;
                    int bg=(s.light?(n.start()/960%2==0?0xfff1f3f5:0xffe7eaee):(n.start()/960%2==0?0xff17191f:0xff1d2027));
                    fill=Color.rgb((Color.red(fill)*alpha+Color.red(bg)*(255-alpha))/255,
                        (Color.green(fill)*alpha+Color.green(bg)*(255-alpha))/255,
                        (Color.blue(fill)*alpha+Color.blue(bg)*(255-alpha))/255);
                    d.p.setColor(fill);
                }
                float gap=Math.min(1.7f,w*.16f);
                c.drawRoundRect(left+gap,top+2,left+w-gap,top+h()-2,5,5,d.p);
                if(w>41&&h()>20)d.text(c,mode==DRUMS?""+value:name(k),left+w/2,top+h()/2,13,Color.luminance(fill)>.179f?Color.BLACK:Color.WHITE);
                if(sel&&w>30&&mode==PIANO)for(float px:new float[]{left+6,left+w-6})d.stroke(c,0xff235447,px,top+6,px,top+h()-6);
            }
        }
        c.restore();
        velocityPanel(c,gridUnit,gridFirst,last);
        c.save();c.clipRect(134,GRID_TOP,1268,velExpanded?ROLL_BOTTOM:gridBottom());
        int used=s.project.usedBars();
        if(used>0){
            float limit=x(used*3840);
            if(limit>=134&&limit<=1268)d.stroke(c,0xffff8c56,Math.min(1267,limit),GRID_TOP,Math.min(1267,limit),velExpanded?ROLL_BOTTOM:gridBottom());
        }
        float head=x(s.output==null?cursor:tick);
        if(head>=134&&head<=1268)d.stroke(c,s.light?0xffc12435:0xffff5757,Math.min(1267,head),GRID_TOP,Math.min(1267,head),velExpanded?ROLL_BOTTOM:gridBottom());
        c.restore();
    }
    int drumColor(int i){return (s.light?Desk.TRACK_LIGHT:Desk.TRACK_DARK)[i%8];}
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
        if(drag==5)velHeight=resizeOrigin;
        if(velocitySelectionBefore!=null){
            e.selected.clear();e.selected.addAll(velocitySelectionBefore);
            s.index=e.selected.isEmpty()?-1:e.selected.first();velocitySelectionBefore=null;
        }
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
                if(first){cursor=at+s.step;if(cursor>=viewStart()+span())setStart(cursor/3840*3840);}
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
    void sidePress(float x,float y)throws Exception{
        int pitch=x>=10&&x<129&&y>=GRID_TOP&&y<gridBottom()?noteAt(y):-1;
        if(pitch>=0&&mode==PIANO&&x>=10+keyWidth(pitch))pitch=-1;
        if(held.getOrDefault(-1,-1)==pitch)return;
        release(-1);if(pitch<0)return;
        held.put(-1,pitch);
        // A lateral note key only auditions; never adds/records notes.
        if(listen)tokens.put(-1,s.preview(List.of(pitch),vel,true));
    }
    void down(float x,float y)throws Exception{
        x0=x;y0=y;delta=pitchDelta=dragVel=edge=0;moved=false;
        if(y>=gridBottom()){
            if(!velExpanded||x<134&&y>=velTop()+12){drag=4;return;}
            if(y<velTop()||x<134){
                drag=5;resizeOrigin=velHeight;return;
            }
            s.idle();drag=0;
            int near=velocityHit(x);
            velocitySelectionBefore=new TreeSet<>(e.selected);
            if(near>=0&&(!multi||!e.selected.contains(near)))e.select(near,false);
            if(!e.selected.isEmpty()){drag=2;move(x,y);}
            return;
        }
        if(x<134){drag=3;sidePress(x,y);return;}
        s.idle();drag=0;
        startPitch=noteAt(y);
        startTick=raw(x);
        hit=find(startPitch,startTick);
        drag=1;
        if(hit>=0&&mode==PIANO){
            Note n=e.notes().get(hit);
            float a=x(n.start()),b=x(n.start()+n.length()),limit=Math.min(17,(b-a)*.22f);
            edge=x-a<limit?-1:b-x<limit?1:0;
        }
    }
    void move(float x,float y)throws Exception{
        if(Math.abs(x-x0)>5||Math.abs(y-y0)>5)moved=true;
        if(drag==3){sidePress(x,y);return;}
        if(drag==5){velHeight=clamp(resizeOrigin+Math.round(y0-y),VEL_MIN,VEL_MAX);return;}
        if(drag==2)dragVel=velocityAt(y);
        if(drag!=1||!moved||hit<0||(s.tool!=0&&s.tool!=1))return;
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
            if(drag==4){move(x,y);if(!moved)velExpanded=!velExpanded;return;}
            if(drag==5){move(x,y);return;}
            if(drag==2){move(x,y);e.velocity(dragVel);vel=dragVel;return;}
            if(drag!=1)return;
            move(x,y);
            int tick=mode==DRUMS||s.snap?startTick/unit()*unit():startTick;
            cursor=tick;
            if(s.tool==4){
                if(!moved){e.paste(tick);s.tool=0;}
                return;
            }
            if(moved&&(s.tool==2||s.tool==3))return;
            if(moved&&hit>=0){
                if(mode==DRUMS){e.velocity(dragVel);return;}
                List<Note> next=new ArrayList<>(e.notes());
                for(int i:e.selected)next.set(i,shift(next.get(i),delta,pitchDelta,edge));
                e.commit(next);preview(next.get(hit));return;
            }
            if(hit>=0){
                if(s.tool==2||mode==DRUMS&&s.tool==1){e.select(hit,false);e.remove();return;}
                if(s.tool==3){if(!e.selected.contains(hit))e.select(hit,false);e.split(mode==DRUMS?startTick:snap(startTick));return;}
                e.select(hit,multi);preview(e.notes().get(hit));return;
            }
            if(s.tool!=1){e.clear();return;}
            Note n=new Note(tick,mode==DRUMS?unit()/2:s.step,vel,chord(startPitch,mode==DRUMS?0:shape));
            e.add(n);preview(n);
        }finally{drag=-1;dragVel=0;moved=false;velocitySelectionBefore=null;}
    }
    void preview(Note n)throws Exception{if(listen)s.preview(n.pitches(),n.velocity(),false);}
    boolean input(MotionEvent ev){
        int action=ev.getActionMasked(),a=ev.getActionIndex();
        float x=ev.getX(a)*1280/d.getWidth(),y=ev.getY(a)*720/d.getHeight();
        if(mode==MIXER)return false;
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
