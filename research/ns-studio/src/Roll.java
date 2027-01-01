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
    static final int GRID_TOP=178, ROLL_BOTTOM=611;
    TreeSet<Integer> gestureSelectionBefore;
    boolean rectSelecting,drumVelocityDrag;
    float rectX,rectY;
    List<Note> groupPreview;
    String groupError;
    void restoreGestureSelection(){
        if(gestureSelectionBefore!=null){e.restore(gestureSelectionBefore);gestureSelectionBefore=null;}
    }
    void resetGroupGesture(){
        rectSelecting=drumVelocityDrag=false;groupPreview=null;groupError=null;
    }
    // Each musical view owns its visual scale and scroll position. Keyboard keeps
    // using the piano viewport for its insertion cursor, never for key gestures.
    final Viewport[] views={new Viewport(100),new Viewport(800),new Viewport(800)};
    boolean manualNavigation,pinch,viewportCandidate,viewportBlockedUntilUp;
    double initialSpan,anchorTick,initialDistance;
    int pinchA=-1,pinchB=-1;
    static final int GESTURE_PENDING=0,GESTURE_HORIZONTAL=1,GESTURE_PINCH=2,GESTURE_VERTICAL=3;
    int viewportGesture=GESTURE_PENDING,initialLow;
    float initialMidX,initialMidY,initialRowHeight;
    boolean initialVerticalAllowed;
    static final float SCROLL_LEFT=92f,SCROLL_RIGHT=134f;
    int verticalSensitivity=60; float verticalDragStart; int verticalDragValue;
    static final float HORIZONTAL_Y=636f;
    int drumOffset;final int[] drumVariant=new int[16];int drumVariantId=-1;
    boolean horizontalScroll,scrollOriginManual;
    float cursorXRadius(){return Math.min(26,d.logicalWidth(17*s.getResources().getDisplayMetrics().density));}
    float cursorYRadius(){return Math.min(24,17*s.getResources().getDisplayMetrics().density*720/Math.max(1,d.getHeight()));}
    int drumMax(){return Math.max(0,Edit.drumCount(s.track())-8);}
    boolean verticalAvailable(){return mode==PIANO||mode==DRUMS&&drumMax()>0;}
    int verticalValue(){return mode==DRUMS?drumOffset:maxLow()-low;}
    int verticalMax(){return mode==DRUMS?drumMax():maxLow()-(s.track().pcm()?0:1);}
    int horizontalMax(){return Math.max(0,END-span());}
    float verticalCenter(){return ScrollCursor.position(verticalValue(),0,verticalMax(),GRID_TOP+cursorYRadius(),gridBottom()-cursorYRadius());}
    float horizontalCenter(){return ScrollCursor.position(viewStart(),0,horizontalMax(),134+cursorXRadius(),1268-cursorXRadius());}
    void cursorAt(float x,float y){if(horizontalScroll)setStart(ScrollCursor.value(x-pitchThumbOffset,0,horizontalMax(),134+cursorXRadius(),1268-cursorXRadius()));
       else{int v=clamp(verticalDragValue+ScrollCursor.shift(y-verticalDragStart,(gridBottom()-GRID_TOP-2*cursorYRadius())/Math.max(1,verticalMax()),verticalSensitivity),0,verticalMax());if(mode==DRUMS)drumOffset=v;else setLow(maxLow()-v);}d.invalidate();}
    void scrollCursor(Canvas c,boolean horizontal){
      float x=horizontal?horizontalCenter():113,y=horizontal?HORIZONTAL_Y:verticalCenter(),rx=cursorXRadius(),ry=cursorYRadius();
      d.stroke(c,d.line,horizontal?134:113,horizontal?HORIZONTAL_Y:GRID_TOP,horizontal?1268:113,horizontal?HORIZONTAL_Y:gridBottom());
      d.p.setStyle(Paint.Style.FILL);d.p.setColor(pitchScroll&&horizontalScroll==horizontal?d.accent:d.card);c.drawOval(x-rx,y-ry,x+rx,y+ry,d.p);
      d.p.setStyle(Paint.Style.STROKE);d.p.setColor(d.accent);d.p.setStrokeWidth(1.7f);c.drawOval(x-rx,y-ry,x+rx,y+ry,d.p);
      d.text(c,horizontal?"↔":"↕",x,y,21,pitchScroll&&horizontalScroll==horizontal?s.appearance.current.onAccent():d.accent);
      if(pitchScroll&&horizontalScroll==horizontal)d.text(c,horizontal?"C. "+(viewStart()/3840+1):mode==DRUMS?(drumOffset+1)+"–"+Math.min(drumOffset+8,Edit.drumCount(s.track())):name(low)+"–"+name(low+rows-1),horizontal?x:200,horizontal?y-24:y,13,d.accent);
    }
    boolean pitchScroll;
    int pitchPointer=-1,pitchScrollOrigin;
    float pitchThumbOffset;
    int gestureViewStart;
    float edgeLastX,edgeLastY;
    boolean edgePosted,edgeRunning;
    final Runnable edgeScrollTask=this::edgeScrollTick;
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
    void fullView(){setPercent(800f/Math.max(32,s.project.usedBars()));setStart(0);}
    void follow(int tick){
        if(manualNavigation||drag>=0||viewportCandidate||pinch||viewportBlockedUntilUp||mode==KEYS||mode>KEYS)return;
        view().follow(tick);syncViewport();
    }
    void resetViews(){
        drumOffset=0;drumVariantId=-1;
        for(int i=0;i<views.length;i++){views[i].percent(i==0?100:800);views[i].start(0);}
        manualNavigation=false;syncViewport();
    }
    float paneLeft(){return mode==ARRANGE?d.laneLeft():134;}
    float paneRight(){return mode==ARRANGE?d.laneRight():1268;}
    boolean insideViewport(float x,float y){
        if(x<paneLeft()||x>=paneRight())return false;
        return mode==ARRANGE?y>=d.laneTop()&&y<d.laneBottom():(mode==PIANO||mode==DRUMS)&&y>=146&&
            y<gridBottom();
    }
    float logicalX(MotionEvent e,int i){return d.logicalX(e.getX(i));}
    float logicalY(MotionEvent e,int i){return d.logicalY(e.getY(i));}
    double fraction(float x){return Math.max(0,Math.min(1,(x-paneLeft())/(paneRight()-paneLeft())));}
    double separation(MotionEvent e,int i,int j){return Math.hypot(logicalX(e,j)-logicalX(e,i),logicalY(e,j)-logicalY(e,i));}
    int maxLow(){return 128-rows;}
    void setLow(int value){low=clamp(value,s.track().pcm()?0:1,maxLow());}
    boolean pitchScrollHit(float x,float y){return verticalAvailable()&&x>=SCROLL_LEFT&&x<SCROLL_RIGHT&&y>=GRID_TOP&&y<=gridBottom();}
    boolean horizontalHit(float x,float y){return (mode==PIANO||mode==DRUMS)&&x>=134&&x<=1268&&y>=ROLL_BOTTOM+1&&y<662;}
    void endPitchScroll(boolean restore){
        if(pitchScroll&&restore){if(horizontalScroll){view().start(pitchScrollOrigin);manualNavigation=scrollOriginManual;syncViewport();}else if(mode==DRUMS)drumOffset=pitchScrollOrigin;else setLow(pitchScrollOrigin);}
        pitchScroll=false;horizontalScroll=false;pitchPointer=-1;
    }
    /** A gesture axis is locked once classified. Scale requires a relative
     * spread change, translation never modifies scale. Vertical is piano only. */
    int classifyViewport(float dx,float dy,double distance){
        double spread=Math.abs(distance-initialDistance),movement=Math.max(Math.abs(dx),Math.abs(dy));
        if(spread>=Math.max(10,initialDistance*.075)&&spread>movement*.60)return GESTURE_PINCH;
        if(movement<9)return GESTURE_PENDING;
        if(initialVerticalAllowed&&(Math.abs(dy)>Math.abs(dx)*1.25f||movement>=18&&Math.abs(dy)>Math.abs(dx)))return GESTURE_VERTICAL;
        if(Math.abs(dx)>Math.abs(dy)*1.25f||movement>=18&&Math.abs(dx)>=Math.abs(dy))return GESTURE_HORIZONTAL;
        return GESTURE_PENDING;
    }
    /** Called before other hit testing; once navigation begins no remaining pointer
        may commit a note, velocity, selection or toolbar action. */
    boolean viewportTouch(MotionEvent ev){
        int a=ev.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN){
            viewportBlockedUntilUp=pinch=false;pinchA=pinchB=-1;
            viewportGesture=GESTURE_PENDING;endPitchScroll(false);
            float x=logicalX(ev,0),y=logicalY(ev,0);
            viewportCandidate=insideViewport(x,y);
            if(pitchScrollHit(x,y)||horizontalHit(x,y)){
                cancel();pitchScroll=true;viewportBlockedUntilUp=true;viewportCandidate=false;
                pitchPointer=ev.getPointerId(0);horizontalScroll=horizontalHit(x,y);pitchScrollOrigin=horizontalScroll?viewStart():mode==DRUMS?drumOffset:low;scrollOriginManual=manualNavigation;
                float pos=horizontalScroll?x:y,center=horizontalScroll?horizontalCenter():verticalCenter(),radius=horizontalScroll?cursorXRadius():cursorYRadius();pitchThumbOffset=Math.abs(pos-center)<=radius?pos-center:0;
                if(!horizontalScroll){verticalDragStart=y;verticalDragValue=Math.abs(pos-center)<=radius?verticalValue():ScrollCursor.value(y,0,verticalMax(),GRID_TOP+cursorYRadius(),gridBottom()-cursorYRadius());}
                cursorAt(x,y);return true;
            }
            return false; // allow ordinary single-pointer editor interaction
        }
        if(pitchScroll){
            if(a==MotionEvent.ACTION_MOVE){
                int i=ev.findPointerIndex(pitchPointer);if(i>=0)cursorAt(logicalX(ev,i),logicalY(ev,i));
            }else if(a==MotionEvent.ACTION_UP){
                int i=ev.findPointerIndex(pitchPointer);if(i>=0)cursorAt(logicalX(ev,i),logicalY(ev,i));
                endPitchScroll(false);viewportBlockedUntilUp=false;
            }else if(a==MotionEvent.ACTION_CANCEL){
                endPitchScroll(true);viewportBlockedUntilUp=false;
            }else if(a==MotionEvent.ACTION_POINTER_DOWN||a==MotionEvent.ACTION_POINTER_UP){
                endPitchScroll(true); // consume residual pointers until final UP
            }
            d.invalidate();return true;
        }
        if(a==MotionEvent.ACTION_CANCEL){
            boolean consumed=pinch||viewportBlockedUntilUp;
            viewportCandidate=viewportBlockedUntilUp=pinch=false;pinchA=pinchB=-1;viewportGesture=GESTURE_PENDING;
            if(consumed){cancel();d.invalidate();}
            return consumed;
        }
        if(a==MotionEvent.ACTION_POINTER_DOWN&&viewportCandidate&&!pinch&&!viewportBlockedUntilUp){
            // Begin regardless of second contact's position so a stray pointer
            // cannot fall through as a tap or commit a partial note edit.
            cancel();
            pinch=true;viewportBlockedUntilUp=true;
            pinchA=ev.getPointerId(0);pinchB=ev.getPointerId(ev.getActionIndex());
            int i=ev.findPointerIndex(pinchA),j=ev.findPointerIndex(pinchB);
            initialSpan=span();initialDistance=Math.max(2,separation(ev,i,j));
            initialMidX=(logicalX(ev,i)+logicalX(ev,j))/2;initialMidY=(logicalY(ev,i)+logicalY(ev,j))/2;
            initialLow=mode==DRUMS?drumOffset:low;initialRowHeight=h();viewportGesture=GESTURE_PENDING;
            initialVerticalAllowed=verticalAvailable()&&logicalY(ev,i)>=GRID_TOP&&logicalY(ev,i)<gridBottom()
                &&logicalY(ev,j)>=GRID_TOP&&logicalY(ev,j)<gridBottom();
            anchorTick=view().tick(fraction(initialMidX));
            d.invalidate();return true;
        }
        if(viewportBlockedUntilUp){
            if(a==MotionEvent.ACTION_MOVE&&pinch){
                int i=ev.findPointerIndex(pinchA),j=ev.findPointerIndex(pinchB);
                if(i>=0&&j>=0){
                    double dist=Math.max(2,separation(ev,i,j));
                    float mx=(logicalX(ev,i)+logicalX(ev,j))/2,my=(logicalY(ev,i)+logicalY(ev,j))/2;
                    if(viewportGesture==GESTURE_PENDING)viewportGesture=classifyViewport(mx-initialMidX,my-initialMidY,dist);
                    if(viewportGesture==GESTURE_PINCH){manualNavigation=true;view().transform(initialSpan,anchorTick,initialDistance,dist,fraction(mx));}
                    else if(viewportGesture==GESTURE_HORIZONTAL){manualNavigation=true;view().pan(anchorTick,fraction(mx));}
                    else if(viewportGesture==GESTURE_VERTICAL){int shift=ScrollCursor.shift(my-initialMidY,initialRowHeight,verticalSensitivity);if(mode==DRUMS)drumOffset=clamp(initialLow-shift,0,drumMax());else setLow(initialLow+shift);}
                    syncViewport();d.invalidate();
                }
            }else if(a==MotionEvent.ACTION_POINTER_UP){
                int id=ev.getPointerId(ev.getActionIndex());
                if(id==pinchA||id==pinchB)pinch=false; // suppress until final UP
            }else if(a==MotionEvent.ACTION_UP){
                viewportBlockedUntilUp=viewportCandidate=pinch=false;pinchA=pinchB=-1;viewportGesture=GESTURE_PENDING;d.invalidate();
            }
            return true;
        }
        if(a==MotionEvent.ACTION_UP)viewportCandidate=false;
        return false;
    }
    int edgeDx(){
        if(edgeLastY<GRID_TOP-18||edgeLastY>gridBottom()+18)return 0;
        return edgeLastX>=110&&edgeLastX<134+24?-1:edgeLastX>1268-24&&edgeLastX<=1280?1:0;
    }
    int edgeDy(){
        if(edgeLastX<110||edgeLastX>1280)return 0;
        return edgeLastY>=GRID_TOP-18&&edgeLastY<GRID_TOP+22?1:
            edgeLastY>gridBottom()-22&&edgeLastY<=gridBottom()+18?-1:0;
    }
    boolean edgeEligible(){
        return mode==PIANO&&drag==1&&hit>=0&&edge==0&&!rectSelecting&&moved&&
            e.selected.size()>1&&s.tool!=4&&!viewportBlockedUntilUp;
    }
    /** Called by the group body-drag only. Changes viewport, never notes. */
    void updateEdgeAutoScroll(float x,float y){
        edgeLastX=x;edgeLastY=y;
        if(!edgeEligible()||(edgeDx()==0&&edgeDy()==0)){stopEdgeAutoScroll();return;}
        if(!edgePosted&&!edgeRunning){edgePosted=true;d.postDelayed(edgeScrollTask,120);}
    }
    void stopEdgeAutoScroll(){d.removeCallbacks(edgeScrollTask);edgePosted=false;}
    void edgeScrollTick(){
        edgePosted=false;
        if(!edgeEligible())return;
        int oldStart=viewStart(),oldLow=low,dx=edgeDx(),dy=edgeDy();
        if(dx!=0)setStart(viewStart()+dx*Math.max(120,span()/16));
        if(dy!=0)setLow(low+dy);
        if(viewStart()==oldStart&&low==oldLow)return; // at the actual bounds
        edgeRunning=true;
        try{s.safe(()->move(edgeLastX,edgeLastY));}
        finally{edgeRunning=false;}
        if(edgeEligible()&&(edgeDx()!=0||edgeDy()!=0)&&!edgePosted){edgePosted=true;d.postDelayed(edgeScrollTask,120);}
        d.invalidate();
    }
    Roll(Desk desk){d=desk;s=d.s;e=new Edit(s);}
    boolean drum(){return Dsp008Catalog.drum(s.track().id)&&!s.track().pcm();}
    void open(int m){
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de vista");
        req(m!=DRUMS||drum(),"Selecciona DRUM en la pista");
        cancel();s.quiet();mode=m;s.record=false;
        if(m==DRUMS){shape=0;drumOffset=clamp(drumOffset,0,drumMax());}
        syncViewport();
        if(m!=ARRANGE&&m<=KEYS&&(cursor<viewStart()||cursor>=viewStart()+span()))cursor=viewStart();
    }
    void lane(int i){
        req(i>=0&&i<s.project.tracks.size(),"Pista inválida");
        if(s.output!=null)req(!s.record,"Detén REC para cambiar de pista");
        cancel();boolean changed=s.lane!=i;s.quiet();s.lane=i;e.clear();s.first=i/6*6;
        if(mode==DRUMS&&!drum())mode=PIANO;
        drumOffset=0;drumVariantId=-1;syncViewport();if(changed)s.selectedTrackChanged();
    }
    int width(){return (int)Math.ceil(span()/3840.0);}
    int span(){return view().span();}
    int unit(){return mode==DRUMS?3840/steps:s.step;}
    int pasteUnit(){return mode==DRUMS||mode==ARRANGE&&drum()?3840/steps:s.step;}
    int pasteTick(int at){return mode==DRUMS||mode==ARRANGE&&drum()||s.snap?at/pasteUnit()*pasteUnit():at;}
    int snap(int at){return s.snap?Math.round(at/(float)s.step)*s.step:at;}
    int raw(float x){return clamp(viewStart()+(int)((x-134)*span()/1134),0,END-1);}
    float x(int tick){return 134+(tick-viewStart())*1134f/span();}
    int rowCount(){return mode==DRUMS?8:rows;}
    float gridBottom(){return ROLL_BOTTOM;}
    float h(){return (gridBottom()-GRID_TOP)/rowCount();}
    int noteAt(float y){
        int r=clamp((int)((y-GRID_TOP)/h()),0,rowCount()-1);
        return mode==DRUMS?drumPitch(r+drumOffset):low+rows-1-r;
    }
    int drumPitch(int row){
        if(drumVariantId!=s.track().id){Arrays.fill(drumVariant,-1);drumVariantId=s.track().id;}
        return drumVariant[row]>=0?drumVariant[row]:Edit.drumPitch(s.track(),row);
    }
    void drumVariants(){
        Plan project=s.project;Track target=s.track();int index=s.lane,id=target.id;
        SeqDialog d=new SeqDialog(s,"DRUM · voces originales",true);d.floating("drum-variant");
        ArrayList<SeqDialog.Card> lanes=new ArrayList<>();for(int i=0;i<Edit.drumCount(target);i++){
            int row=i;lanes.add(SeqDialog.caption(Edit.drumName(target,i),Edit.pitchLabel(target,drumPitch(i)),"DRUM",false,()->{
                req(s.targetCurrent(project,target,index,id),"La pista ha cambiado");
                SeqDialog notes=new SeqDialog(s,Edit.drumName(target,row)+" · variantes MIDI",true);notes.floating("drum-note");
                ArrayList<SeqDialog.Card> choices=new ArrayList<>();
                for(int k=35;k<=(id>>8==10?81:82);k++)if(Edit.drumRow(target,k)==row){int pitch=k;choices.add(SeqDialog.caption(Edit.pitchLabel(target,k),"Usar en esta fila","DRUM",drumPitch(row)==k,()->{
                    req(s.targetCurrent(project,target,index,id),"La pista ha cambiado");drumVariant[row]=pitch;drumOffset=clamp(row-3,0,drumMax());notes.dismiss();s.screen.invalidate();
                }));}
                notes.grid(choices,2);notes.paragraph("Los eventos existentes conservan sus notas MIDI. Usa la tecla lateral para preescuchar.");notes.showWindow();
            }));
        }d.grid(lanes,3);d.showWindow();
    }
    int row(int pitch){
        if(mode!=DRUMS)return low+rows-1-pitch;
        return Edit.drumRow(s.track(),pitch)-drumOffset;
    }
    void zoom(boolean in){
        if(mode<=DRUMS)setPercent(percent()*(in?2:.5f));
    }
    void nav(int by){setStart(viewStart()+by*3840);cursor=viewStart();}
    void tabs(Canvas c,int y){
        String[] names={"▤ Pistas","▥ Piano Roll","▦ Drum Grid","♬ Teclado","≡ Mixer"};
        for(int i=0;i<names.length;i++){int k=i;d.key(c,80+i*151,y,146,names[i],mode==i,()->open(k));}
        d.key(c,875,y,211,s.track().name+"  ▾",false,()->{
            s.pickTrack(this::lane);
        });
        d.key(c,1127,y,276,(s.track().pcm()?"PCM":s.instrumentName(s.track().id))+"  ▾",false,s::instrument);
    }
    /** Adaptive visual hierarchy, independent of actual musical snap/steps. */
    static int gridStep(int span,int subdivision,float pixelWidth){
        int sub=clamp(subdivision,1,960);
        if(pixelWidth*sub/span>=9)return sub;
        if(pixelWidth*960/span>=9)return 960;
        return Math.max(3840,3840*(int)Math.ceil(9.0*span/(pixelWidth*3840)));
    }
    static int gridColor(int tick,SmartTheme t){
        int g=t.color("grid"),b=t.color("background");return tick%3840==0?g:tick%960==0?t.tint(g,b,.42f):t.tint(g,b,.68f);
    }
    static float gridWidth(int tick){return tick%3840==0?2.5f:tick%960==0?1.5f:1f;}
    void gridLine(Canvas c,int tick,float top,float bottom){
        d.faces.grid(c,d.geometry().style,x(tick),top,bottom,tick,gridColor(tick,s.appearance.current),gridWidth(tick));
    }
    boolean isBlack(int pitch){return NAMES[pitch%12].contains("♯");}
    float keyWidth(int pitch){return isBlack(pitch)?61:80;}
    void sideKeys(Canvas c){
        for(int i=0;i<rowCount();i++){
            int pitch=low+rows-1-i;
            float y=GRID_TOP+i*h();
            boolean down=held.containsValue(pitch),black=isBlack(pitch);
            d.box(c,10,y,80,h()-1,d.card);
            int color=down?d.accent:d.geometry().style==6?(black?Color.BLACK:Color.WHITE):black?0xff252833:0xffeef0f4;
            d.box(c,10,y,keyWidth(pitch),h()-1,color);
            int text=Color.luminance(color)>.179f?Color.BLACK:Color.WHITE;
            d.text(c,name(pitch),10+keyWidth(pitch)/2,y+h()/2,clamp(Math.round(h()*.68f),9,15),text);
        }
        scrollCursor(c,false);
    }
    // Existing editor row; a gesture only publishes once at UP, never on a
    // partial drag or a cancelled/multitouch gesture.
    boolean velocityDragging,velocityBlocked,velocityMoved;
    float velocityDownY;int velocityInitial,velocityCandidate,velocityLane,velocityMode;
    Plan velocityProject;Plan.Track velocityTrack;List<Note> velocityBefore;TreeSet<Integer> velocitySelection;
    long velocityTap;
    float dpX(float dp){return d.logicalWidth(dp*s.getResources().getDisplayMetrics().density);}
    float dpY(float dp){return dp*s.getResources().getDisplayMetrics().density*720/Math.max(1,d.getHeight())*566/d.geometry().bands[StyleGeometry.BODY].height();}
    int currentVelocity(){return e.selected.isEmpty()||e.selected.first()>=e.notes().size()?vel:e.notes().get(e.selected.first()).velocity();}
    void drawVelocityKnob(Canvas c){
        float cx=1190,cy=122,rx=Math.min(23,dpX(17)),ry=Math.min(17,dpY(17));int v=velocityDragging?velocityCandidate:currentVelocity();
        d.p.setStyle(Paint.Style.FILL);d.p.setColor(d.card);c.drawOval(cx-rx,cy-ry,cx+rx,cy+ry,d.p);
        d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(2.5f);d.p.setColor(d.line);c.drawArc(cx-rx,cy-ry,cx+rx,cy+ry,135,270,false,d.p);
        d.p.setColor(d.accent);c.drawArc(cx-rx,cy-ry,cx+rx,cy+ry,135,270*(v-1)/126f,false,d.p);
        d.text(c,"VEL",cx-55,cy,14,d.muted);d.text(c,""+v,cx,cy,13,d.fg);d.text(c,"⋯",1247,cy,18,d.accent);
        d.zone(1230,99,48,46,this::velocityPanelMenu,"Velocity por nota, valor exacto y sensibilidad vertical");
    }
    void captureVelocity(){
        velocityProject=s.project;velocityTrack=s.track();velocityLane=s.lane;velocityMode=mode;velocityBefore=List.copyOf(e.notes());velocitySelection=new TreeSet<>(e.selected);velocityInitial=currentVelocity();velocityCandidate=velocityInitial;
    }
    void checkVelocity() {
        req(s.project==velocityProject&&s.lane==velocityLane&&s.track()==velocityTrack&&mode==velocityMode&&e.notes().equals(velocityBefore)&&e.selected.equals(velocitySelection),"Selección o proyecto cambiado");
    }
    void applyVelocity(int value,boolean relative)throws Exception{
        checkVelocity(); if(velocitySelection.isEmpty()){s.setEntryVelocity(value);return;}
        s.editReady();List<Note> out;
        if(relative)out=VelocityGesture.relative(velocityBefore,velocitySelection,value-velocityInitial);
        else{ArrayList<Note> next=new ArrayList<>(velocityBefore);for(int i:velocitySelection){Note n=next.get(i);next.set(i,new Note(n.start(),n.length(),value,n.pitches()));}out=next;}
        s.editNotes(Map.of(velocityLane,out));d.invalidate();
    }
    boolean velocityTouch(MotionEvent ev){
        int a=ev.getActionMasked();float x=logicalX(ev,0),y=logicalY(ev,0);
        if(a==MotionEvent.ACTION_DOWN){
            velocityBlocked=false;
            if((mode!=PIANO&&mode!=DRUMS)||x<1120||x>=1230||y<99||y>=145)return false;
            if(velocityProject!=s.project||velocityTrack!=s.track()||velocitySelection==null||!velocitySelection.equals(e.selected)||velocityBefore==null||!velocityBefore.equals(e.notes()))velocityTap=0;captureVelocity();velocityDragging=true;velocityMoved=false;velocityDownY=ev.getY();d.invalidate();return true;
        }
        if(!velocityDragging&&!velocityBlocked)return false;
        if(a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){velocityDragging=false;velocityBlocked=a!=MotionEvent.ACTION_CANCEL;velocityTap=0;d.invalidate();return true;}
        if(velocityBlocked){if(a==MotionEvent.ACTION_UP)velocityBlocked=false;return true;}
        if(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP){
            float dp=(velocityDownY-ev.getY())/s.getResources().getDisplayMetrics().density;
            if(Math.abs(dp)>3)velocityMoved=true;
            if(velocityMoved){velocityCandidate=VelocityGesture.value(velocityInitial,dp);if(!velocitySelection.isEmpty())velocityCandidate=velocityInitial+VelocityGesture.boundedDelta(velocityBefore,velocitySelection,velocityCandidate-velocityInitial);}
            if(a==MotionEvent.ACTION_UP){
                velocityDragging=false;long now=ev.getEventTime();
                if(velocityMoved){velocityTap=0;int v=velocityCandidate;s.safe(()->applyVelocity(v,true));}
                else if(now-velocityTap<330&&velocityTap!=0){velocityTap=0;s.safe(()->applyVelocity(96,false));}
                else if(now-ev.getDownTime()>500){velocityTap=0;velocityPanelMenu();}
                else velocityTap=now;
            }
            d.invalidate();
        }
        return true;
    }
    void velocityPanelMenu(){
        SeqDialog menu=new SeqDialog(s,"VEL · velocidad MIDI",true);menu.floating("velocity");
        int lane=s.lane;Plan project=s.project;Plan.Track track=s.track();List<Note> before=List.copyOf(e.notes());TreeSet<Integer> selected=new TreeSet<>(e.selected);
        menu.paragraph(selected.isEmpty()?"Sin selección: velocidad de entrada.":"Selección: arrastre relativo conserva diferencias; valor exacto iguala el grupo.");
        NumericField field=new NumericField(menu,1,127,currentVelocity(),v->"Velocity "+v,true);
        menu.grid(List.of(SeqDialog.card("Aplicar valor exacto","edit",()->{req(project==s.project&&track==s.track()&&lane==s.lane&&before.equals(e.notes())&&selected.equals(e.selected),"Selección cambiada");captureVelocity();applyVelocity(field.value(),false);menu.dismiss();}),SeqDialog.card("Por nota · panel avanzado","tracks",()->velocityAdvanced(0)),SeqDialog.card("Sensibilidad vertical · "+verticalSensitivity+"%","params",()->s.slider("Sensibilidad vertical",20,150,verticalSensitivity,v->{verticalSensitivity=v;s.saveGuiPreferences();}))),1);
        menu.showWindow();
    }
    void velocityAdvanced(int page){
        int lane=s.lane;Plan project=s.project;Plan.Track track=s.track();List<Note> before=List.copyOf(e.notes());TreeSet<Integer> selected=new TreeSet<>(e.selected);
        List<Integer> indices=selected.isEmpty()?java.util.stream.IntStream.range(0,before.size()).filter(i->before.get(i).start()<viewStart()+span()&&before.get(i).start()+before.get(i).length()>viewStart()).boxed().toList():new ArrayList<>(selected);
        SeqDialog panel=new SeqDialog(s,"VEL · "+track.name,true);panel.floating("velocity-notes");panel.paragraph("Eventos de la selección o tramo visible. Posiciones TIK960; aplica una sola edición.");
        if(indices.isEmpty()){panel.paragraph("No hay notas en el tramo visible.");panel.showWindow();return;}
        int first=Math.min(page*16,(indices.size()-1)/16*16),end=Math.min(indices.size(),first+16);Map<Integer,NumericField> fields=new LinkedHashMap<>();
        for(int p=first;p<end;p++){int i=indices.get(p);Note n=before.get(i);fields.put(i,new NumericField(panel,1,127,n.velocity(),v->"TIK "+n.start()+" · "+name(n.pitches().get(0))+" · "+v,true));}
        panel.grid(List.of(SeqDialog.optional("Anterior","prev",first>0,"Primera página",()->velocityAdvanced(first/16-1)),SeqDialog.optional("Siguiente","next",end<indices.size(),"Última página",()->velocityAdvanced(first/16+1))),2);
        panel.footer("Aplicar",()->{req(s.project==project&&s.lane==lane&&s.track()==track&&before.equals(e.notes())&&selected.equals(e.selected),"Proyecto o selección cambiados");ArrayList<Note> next=new ArrayList<>(before);for(var f:fields.entrySet()){Note n=next.get(f.getKey());next.set(f.getKey(),new Note(n.start(),n.length(),f.getValue().value(),n.pitches()));}s.editNotes(Map.of(lane,next));panel.dismiss();});
        panel.showWindow();
    }
    void draw(Canvas c,int tick){

        d.key(c,41,122,55,"‹",false,()->{setStart(viewStart()-span());cursor=viewStart();});
        d.text(c,"C. "+(viewStart()/3840+1),108,122,17,d.fg);
        d.key(c,176,122,55,"›",false,()->{setStart(viewStart()+span());cursor=viewStart();});
        if(mode==DRUMS){
            d.key(c,265,122,85,"16",steps==16,()->steps=16);
            d.key(c,360,122,85,"32",steps==32,()->steps=32);
            d.key(c,520,122,136,"KIT "+(drumOffset+1)+"–"+Math.min(drumOffset+8,Edit.drumCount(s.track()))+"/"+Edit.drumCount(s.track()),false,this::drumVariants);
            d.key(c,642,122,75,"Multi",multi,()->{multi=!multi;s.tool=0;});
            d.key(c,717,122,62,"Q",false,e::quantize);
            d.key(c,821,122,128,"Grupo "+e.selected.size(),false,this::groupMenu);
        }else{
            for(int i=0;i<2;i++){
                int by=i==0?-12:12;
                d.key(c,265+101*i,122,94,i==0?"− Oct":"+ Oct",false,()->{
                    if(mode==KEYS)base=clamp(base+by,12,96);else setLow(low+by);
                });
            }
            if(mode==PIANO){
                d.key(c,464,122,86,"↕ −",false,()->{rows=Math.min(24,rows+4);setLow(low);});
                d.key(c,557,122,86,"↕ +",false,()->rows=Math.max(8,rows-4));
                d.key(c,642,122,75,"Multi",multi,()->{multi=!multi;s.tool=0;});
                d.key(c,717,122,62,"Q",false,e::quantize);
            }else{
                d.key(c,520,122,185,"Insertar",insert,()->insert=!insert);
                d.key(c,682,122,115,"⌖ Inicio",false,()->cursor=viewStart());
            }
            if(mode==PIANO){
                d.key(c,790,122,80,"Grupo"+(e.selected.isEmpty()?"":" "+Math.min(99,e.selected.size())+(e.selected.size()>99?"+":"")),false,this::groupMenu);
                d.key(c,875,122,86,CHORD[shape]+" ▾",shape!=0,()->s.choose("Acorde",CHORD,i->shape=i));
            }else d.key(c,830,122,151,CHORD[shape]+"  ▾",shape!=0,()->s.choose("Acorde",CHORD,i->shape=i));
        }
        if(mode==PIANO){
            d.key(c,958,122,75,"Escucha",listen,()->s.setPreview(!listen));
            d.key(c,1039,122,82,"X/ARP",false,s.composition::menu);
        }else d.key(c,986,122,129,"Escucha",listen,()->s.setPreview(!listen));
        if(mode==KEYS)d.key(c,1165,122,208,"♪   1/"+(3840/unit())+"    ·    "+vel,false,()->s.slider("Velocidad",1,127,vel,s::setEntryVelocity));else drawVelocityKnob(c);
        if(mode==KEYS){keyboard(c);return;}
        // A step has an absolute TIK position, independent of the visible width.
        int subdivision=mode==DRUMS?unit():Math.min(240,s.step);
        int start=viewStart(),last=start+span();
        int gridUnit=gridStep(span(),subdivision,1134f),gridFirst=start/gridUnit*gridUnit;
        c.save();c.clipRect(134,145,1268,175);
        if(mode==DRUMS&&span()<=CoreLimits.LEGACY_END){
            // Two independent rulers: musical beats above, numbered steps below.
            // When all digits cannot fit at overview zoom, consecutive ranges
            // retain the actual step numbers (never replace them with C./P.).
            float stepWidth=1134f*unit()/span();int stride=drumRulerStride(steps,stepWidth);
            int rulerUnit=unit()*stride;
            for(int t=start/960*960;t<=last;t+=960){
                float xx=x(t),beatW=1134f*960/span();
                if(t%3840==0&&beatW*4>=24)d.text(c,"C."+(t/3840+1),xx+16,151,11,d.fg);
                else if(t%3840!=0&&beatW>=28)d.text(c,"P"+(t%3840/960+1),xx+10,151,11,d.fg);
            }
            for(int t=start/rulerUnit*rulerUnit;t<=last;t+=rulerUnit){
                float xx=x(t);int first=t%3840/unit()+1,end=Math.min(steps,first+stride-1);
                float available=stepWidth*(end-first+1);
                d.text(c,first==end?""+first:first+"–"+end,xx+available/2,168,11,d.muted);
            }
        }else for(int t=gridFirst;t<=last;t+=gridUnit){
            float xx=x(t);
            if(t%3840==0){
                int every=1134f*3840/span()<38?2:1;
                if(t/3840%every==0)d.text(c,"C."+(t/3840+1),xx+16,161,13,d.fg);
            }else if(t%960==0&&1134f*960/span()>=27)d.text(c,""+(t%3840/960+1),xx+9,161,13,d.fg);
        }
        c.restore();
        if(mode==DRUMS){d.text(c,"Compás · pulso",69,151,10,d.muted);d.text(c,"Pasos 1–"+steps,69,168,12,d.fg);}
        if(mode==PIANO){
            d.text(c,"Oct. "+(low/12-1)+"–"+((low+rows-1)/12-1),62,151,11,d.muted);
            d.text(c,name(low)+" – "+name(low+rows-1),62,168,12,d.fg);
            sideKeys(c);
        }
        for(int i=0;i<rowCount();i++){
            float y=GRID_TOP+i*h();int k=noteAt(y+Math.min(1,h()/2));
            boolean black=isBlack(k);
            if(mode==DRUMS){
                boolean pressed=held.containsValue(k);
                d.box(c,10,y,verticalAvailable()?64:119,h()-1,pressed?d.accent:d.card);
                d.p.setColor(drumColor(i+drumOffset));d.p.setStyle(Paint.Style.FILL);c.drawRoundRect(13,y+4,19,y+h()-4,3,3,d.p);
                d.text(c,drumName(s.track(),i+drumOffset),verticalAvailable()?45:69,y+h()*.37f,verticalAvailable()?11:14,pressed?(s.appearance.current.onAccent()):d.fg);
                if(h()>28)d.text(c,"MIDI "+k,verticalAvailable()?45:69,y+h()*.72f,10,pressed?s.appearance.current.onAccent():d.muted);
            }
            c.save();c.clipRect(134,y,1268,y+h());
            d.p.setStyle(Paint.Style.FILL);
            if(mode==DRUMS){
                // At overview scales sub-pixel cells consume CPU while adding
                // no useful visual distinction. Paint visible beats instead.
                int cell=gridUnit;
                float w=1134f*cell/span();
                for(int t=start/cell*cell;t<last;t+=cell){
                    int beat=t/960%4;
                    d.p.setColor(s.appearance.current.tint(d.bg,d.card,beat%2==0?.34f:.60f));
                    float left=x(t);float gap=Math.min(d.geometry().style==1?3:1,w*.12f);float rr=Math.min(d.geometry().noteRadius(),Math.min(w/4,h()/4));if(w>=24)d.faces.face(c,d.geometry().style,left+gap,y+2,left+w-gap,y+h()-2,d.p.getColor(),d.line,false);else c.drawRoundRect(left+gap,y+2,left+Math.max(.5f,w-gap),y+h()-2,rr,rr,d.p);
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
        RectF cohort=null;
        Set<Integer> marked=rectSelecting&&moved?rectangleHits():Collections.emptySet();
        List<Note> drawn=groupPreview!=null?groupPreview:e.notes();
        for(int i:s.track().window.draw(drawn,start,last)){
            Note n=drawn.get(i);
            boolean sel=e.selected.contains(i)||marked.contains(i);
            int value=sel&&dragVel>0?dragVel:n.velocity();
            float left=x(n.start()),w=drawnWidth(n);
            for(int k:n.pitches()){
                int rr=row(k);if(rr<0||rr>=rowCount())continue;
                float top=GRID_TOP+rr*h();
                d.p.setStyle(Paint.Style.FILL);
                int fill=sel?s.appearance.current.color("note"):mode==DRUMS?drumColor(rr):d.trackColor(s.lane);
                d.p.setColor(fill);
                if(mode==DRUMS&&!sel){
                    int alpha=176+value*79/127;
                    int bg=s.appearance.current.tint(d.bg,d.card,n.start()/960%2==0?.34f:.60f);
                    fill=Color.rgb((Color.red(fill)*alpha+Color.red(bg)*(255-alpha))/255,
                        (Color.green(fill)*alpha+Color.green(bg)*(255-alpha))/255,
                        (Color.blue(fill)*alpha+Color.blue(bg)*(255-alpha))/255);
                    d.p.setColor(fill);
                }
                float gap=Math.min(1.7f,w*.16f);
                d.noteFace(c,left+gap,top+2,left+w-gap,top+h()-2,fill,sel);
                if(w>41&&h()>20)d.text(c,mode==DRUMS?""+value:name(k),left+w/2,top+h()/2,13,d.noteInk(fill,sel));
                if(!isGroupHit(i)&&resizeAvailable(n)&&h()>=14){
                    float a=x(n.start()),b=x(n.start()+n.length()),margin=resizeMargin(n)/2;
                    int handle=Color.luminance(fill)>.179f?0xff393c42:0xffe6e8ed;
                    if(a>=134)d.stroke(c,handle,a+margin,top+h()*.29f,a+margin,top+h()*.71f);
                    if(b<=1268)d.stroke(c,handle,b-margin,top+h()*.29f,b-margin,top+h()*.71f);
                }
                if(sel){
                    d.p.setColor(groupError==null?d.accent:0xffe05555);d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(1.7f);
                    c.drawRoundRect(left+gap,top+2,left+w-gap,top+h()-2,d.geometry().noteRadius(),d.geometry().noteRadius(),d.p);
                    RectF cell=noteBounds(n,k);
                    if(cell!=null&&cell.intersect(134,GRID_TOP,1268,gridBottom())){
                        if(cohort==null)cohort=cell;else cohort.union(cell);
                    }
                }
            }
        }
        if(cohort!=null&&e.selected.size()>1){
            d.p.setColor(groupError==null?d.accent:0xffe05555);d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(1.5f);
            d.p.setPathEffect(new DashPathEffect(new float[]{6,4},0));
            c.drawRect(cohort,d.p);d.p.setPathEffect(null);
        }
        if(rectSelecting&&moved){
            RectF box=selectionRect();
            d.p.setStyle(Paint.Style.FILL);d.p.setColor((d.accent&0xffffff)|0x20000000);c.drawRect(box,d.p);
            d.p.setColor(d.accent);d.p.setStyle(Paint.Style.STROKE);d.p.setStrokeWidth(1.6f);c.drawRect(box,d.p);
        }
        c.restore();
        if(mode==DRUMS&&verticalAvailable())scrollCursor(c,false);scrollCursor(c,true);
        int used=s.project.usedBars();
        d.timelineMarkers(c,134,1268,GRID_TOP,gridBottom(),x(s.output==null?cursor:tick),x(used*3840),used>0);
    }
    static int drumRulerStride(int steps,float stepWidth){
        int stride=1;
        if(stepWidth>=16)return stride;
        while(stride<steps&&stepWidth*stride<33)stride*=2;
        return Math.min(steps,stride);
    }
    int drumColor(int i){return d.geometry().style==6?s.appearance.current.color("track"+(i%8)):(s.light?Desk.TRACK_LIGHT:Desk.TRACK_DARK)[i%8];}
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
            d.box(c,10+i*90,256,88,387,held.containsValue(k)?d.accent:d.geometry().style==6?Color.WHITE:0xfff2f4f8);
            d.text(c,drum()?Edit.drumName(s.track(),Edit.drumRow(s.track(),k)):name(k),54+i*90,609,drum()?14:20,held.containsValue(k)?s.appearance.current.onAccent():Color.BLACK);
        }
        for(int i=1;i<14;i++)if(sharp(i)){
            int k=base+white[i]-1;
            d.box(c,i*90-18,256,56,228,held.containsValue(k)?d.accent:d.geometry().style==6?Color.BLACK:0xff171922);
            d.text(c,drum()?Edit.drumName(s.track(),Edit.drumRow(s.track(),k)):name(k),i*90+10,456,drum()?11:15,held.containsValue(k)?s.appearance.current.onAccent():Color.WHITE);
        }
    }
    void release(int pointer){
        Integer id=tokens.remove(pointer);if(id!=null)s.up(id);
        held.remove(pointer);
    }
    void cancel(){
        stopEdgeAutoScroll();endPitchScroll(true);
        for(int p:new ArrayList<>(held.keySet()))release(p);
        restoreGestureSelection();resetGroupGesture();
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
                ArrayList<Note> list=new ArrayList<>(e.notes());list.add(n);e.commit(list);
            }else{
                e.add(n);
                if(first){cursor=at+s.step;if(cursor>=viewStart()+span())setStart(cursor/3840*3840);}
            }
        }
        held.put(pointer,pitch);
        if(listen)tokens.put(pointer,s.preview(keys,vel,true));
    }
    // Visual geometry, not an arbitrary percentage of the musical duration,
    // determines whether a finger can actually distinguish move from resize.
    static final float MIN_RESIZE_WIDTH=48f,MIN_TOUCH_WIDTH=12f;
    float drawnWidth(Note n){
        float left=x(n.start());
        return mode==DRUMS?Math.max(2,x(n.start()+unit()-n.start()%unit())-left-1):
            Math.max(2,x(n.start()+n.length())-left);
    }
    boolean isGroupHit(int i){return i>=0&&e.selected.size()>1&&e.selected.contains(i);}
    boolean resizeAvailable(Note n){
        if(mode!=PIANO||h()<14)return false;
        float a=x(n.start()),b=x(n.start()+n.length());
        return b-a>=MIN_RESIZE_WIDTH&&Math.min(1268,b)-Math.max(134,a)>=MIN_RESIZE_WIDTH;
    }
    float resizeMargin(Note n){return Math.min(17,(x(n.start()+n.length())-x(n.start()))*.20f);}
    int resizeEdge(Note n,float xx){
        if(!resizeAvailable(n))return 0;
        float a=x(n.start()),b=x(n.start()+n.length()),limit=resizeMargin(n);
        if(a>=134&&xx>=a&&xx<a+limit)return -1;
        if(b<=1268&&xx<=b&&xx>b-limit)return 1;
        return 0;
    }
    int findTouch(int pitch,float xx){
        int exactOther=-1,near=-1;
        float distance=Float.POSITIVE_INFINITY;
        int padTicks=Math.max(1,(int)Math.ceil(span()*MIN_TOUCH_WIDTH/1134f));var nearby=s.track().window.exact(e.notes(),Math.max(viewStart(),raw(xx)-padTicks),Math.min(END,raw(xx)+padTicks+1));
        for(int j=nearby.size()-1;j>=0;j--){int i=nearby.get(j);
            Note n=e.notes().get(i);if(!n.pitches().contains(pitch))continue;
            RectF b=noteBounds(n,pitch);
            if(b==null||!b.intersect(134,GRID_TOP,1268,gridBottom()))continue;
            if(xx>=b.left&&xx<b.right){
                if(e.selected.contains(i))return i;
                if(exactOther<0)exactOther=i;
            }else{
                float padding=Math.max(0,(MIN_TOUCH_WIDTH-(b.right-b.left))/2f);
                if(xx>=b.left-padding&&xx<=b.right+padding){
                    float gap=Math.abs(xx-b.centerX());
                    if(gap<distance||gap==distance&&e.selected.contains(i)){distance=gap;near=i;}
                }
            }
        }
        // Never allow a padded neighbouring note to steal a real hit.
        return exactOther>=0?exactOther:near;
    }
    int arrangeRaw(float xx){return clamp(viewStart()+(int)((xx-d.laneLeft())*span()/d.laneWidth()),0,END-1);}
    int arrangeFind(float xx,float yy){
        int exactOther=-1,near=-1;
        float distance=Float.POSITIVE_INFINITY;
        float h=d.laneHeight(),center=d.laneTop()+(s.lane-s.first+.5f)*h;
        if(s.lane<s.first||s.lane>=s.first+6||yy<center-h/2||yy>=center+h/2)return -1;
        int padTicks=Math.max(1,(int)Math.ceil(span()*MIN_TOUCH_WIDTH/d.laneWidth()));var nearby=s.track().window.exact(e.notes(),Math.max(viewStart(),arrangeRaw(xx)-padTicks),Math.min(END,arrangeRaw(xx)+padTicks+1));
        for(int j=nearby.size()-1;j>=0;j--){int i=nearby.get(j);Note n=e.notes().get(i);
            for(int k:n.pitches()){
                RectF b=d.arrangeNoteBox(n,k,center,h);
                if(!b.intersect(d.laneLeft(),center-h/2,d.laneRight(),center+h/2))continue;
                if(b.contains(xx,yy)){
                    if(e.selected.contains(i))return i;
                    if(exactOther<0)exactOther=i;
                }else{
                    float pad=Math.max(0,(MIN_TOUCH_WIDTH-b.width())/2f);
                    if(xx>=b.left-pad&&xx<=b.right+pad&&yy>=b.top-4&&yy<=b.bottom+4){
                        float gap=(float)Math.hypot(xx-b.centerX(),yy-b.centerY());
                        if(gap<distance||gap==distance&&e.selected.contains(i)){near=i;distance=gap;}
                    }
                }
            }
        }
        return exactOther>=0?exactOther:near;
    }
    boolean downArrange(float xx,float yy){
        // Keep normal row click, REC, playback, paste, and all track controls
        // in Desk. Only an actual note hit in the current idle lane begins an
        // arrangement move; dragging over another lane cannot change it.
        if(!s.canEdit()||s.record||s.tool==4||xx<d.laneLeft()||xx>=d.laneRight())return false;
        int i=arrangeFind(xx,yy);if(i<0||s.tool!=0&&s.tool!=1&&!isGroupHit(i))return false;
        x0=xx;y0=yy;gestureViewStart=viewStart();startTick=arrangeRaw(xx);
        delta=pitchDelta=dragVel=edge=0;moved=false;resetGroupGesture();
        gestureSelectionBefore=new TreeSet<>(e.selected);hit=i;drag=6;
        return true;
    }
    void previewDelta(int requestTick,int requestPitch,int anchor,int quantum){
        groupPreview=null;groupError=null;
        try{
            Edit.Delta next=e.boundedDelta(requestTick,requestPitch,edge,anchor,quantum);
            delta=next.tick();pitchDelta=next.pitch();
            groupPreview=e.shifted(next,edge);
            try{Edit.validate(groupPreview);}catch(IllegalArgumentException collision){groupError="Solapes · "+Overlap.LABELS[s.overlap.ordinal()];}

        }catch(IllegalArgumentException ex){groupError=ex.getMessage();}
    }
    void sidePress(float x,float y)throws Exception{
        int pitch=x>=10&&x<(verticalAvailable()?74:129)&&y>=GRID_TOP&&y<gridBottom()?noteAt(y):-1;
        if(pitch>=0&&mode==PIANO&&x>=10+keyWidth(pitch))pitch=-1;
        if(held.getOrDefault(-1,-1)==pitch)return;
        release(-1);if(pitch<0)return;
        held.put(-1,pitch);
        // A lateral note key only auditions; never adds/records notes.
        if(listen)tokens.put(-1,s.preview(List.of(pitch),vel,true));
    }
    void down(float x,float y)throws Exception{
        x0=x;y0=y;gestureViewStart=viewStart();delta=pitchDelta=dragVel=edge=0;moved=false;resetGroupGesture();
        gestureSelectionBefore=null;
        // An armed paste only accepts an explicit grid position; touching the
        // velocity panel or lateral audition key cannot edit other data.
        if(s.tool==4&&(x<134||y>=gridBottom())){drag=-1;return;}
        if(y>=gridBottom()){drag=-1;return;}
        if(x<134){drag=3;sidePress(x,y);return;}
        s.editReady();drag=0;
        startPitch=noteAt(y);
        startTick=raw(x);
        hit=findTouch(startPitch,x);
        drag=1;
        gestureSelectionBefore=new TreeSet<>(e.selected);
        rectSelecting=hit<0&&s.tool==0;
        rectX=x;rectY=y;
        // An already selected cohort always moves, even at either end of
        // one event, and even with the drum pencil active. Duration changes
        // for multiple selection remain an explicit Grupo command.
        drumVelocityDrag=mode==DRUMS&&s.tool==1&&!isGroupHit(hit);
        if(hit>=0&&!isGroupHit(hit))edge=resizeEdge(e.notes().get(hit),x);
    }
    void move(float x,float y)throws Exception{
        if(Math.abs(x-x0)>5||Math.abs(y-y0)>5)moved=true;
        if(drag==3){sidePress(x,y);return;}
        if(drag==6&&moved){
            if(!e.selected.contains(hit))e.select(hit,false);
            Note n=e.notes().get(hit);
            int request=Math.abs(x-x0)<6?0:arrangeRaw(x)-startTick;
            previewDelta(request,0,n.start(),s.snap?pasteUnit():0);
            return;
        }
        if(drag!=1||!moved)return;
        if(rectSelecting){
            rectX=Math.max(134,Math.min(1268,x));rectY=Math.max(GRID_TOP,Math.min(gridBottom(),y));
            return;
        }
        if(hit<0||s.tool==4||s.tool!=0&&s.tool!=1&&!isGroupHit(hit))return;
        if(!e.selected.contains(hit))e.select(hit,false);
        Note n=e.notes().get(hit);
        // Keep R4's quick velocity gesture in the pencil tool. The cursor
        // tool moves Drum steps horizontally without changing their lanes.
        if(drumVelocityDrag){
            dragVel=clamp(n.velocity()+Math.round(y0-y),1,127);return;
        }
        if(edge==0&&e.selected.size()>1)updateEdgeAutoScroll(x,y);
        int anchor=n.start()+(edge>0?n.length():0);
        int requestTick=Math.abs(x-x0)<6&&viewStart()==gestureViewStart?0:raw(x)-startTick;
        int requestPitch=mode==PIANO&&edge==0?noteAt(y)-startPitch:0;
        previewDelta(requestTick,requestPitch,anchor,s.snap?unit():0);
    }
    RectF noteBounds(Note n,int pitch){
        int rr=row(pitch);if(rr<0||rr>=rowCount())return null;
        float left=x(n.start()),w=drawnWidth(n);
        return new RectF(left,GRID_TOP+rr*h(),left+w,GRID_TOP+(rr+1)*h());
    }
    RectF selectionRect(){
        return new RectF(Math.min(x0,rectX),Math.min(y0,rectY),Math.max(x0,rectX),Math.max(y0,rectY));
    }
    Set<Integer> rectangleHits(){
        RectF selection=selectionRect();Set<Integer> hits=new TreeSet<>();
        for(int i:s.track().window.exact(e.notes(),viewStart(),viewStart()+span())){
            Note n=e.notes().get(i);
            for(int k:n.pitches()){
                RectF b=noteBounds(n,k);
                if(b!=null&&RectF.intersects(selection,b)){hits.add(i);break;}
            }
        }
        return hits;
    }
    void pasteAt(int at)throws Exception{
        if(e.originalDestination()){e.paste(at);s.tool=0;return;}
        // Preserve the existing deliberate cross-track paste operation, never
        // an implicit instrument change. Destination is pinned across dialog.
        int lane=s.lane,instrument=s.track().id,root=s.track().root;
        String file=s.track().file;
        s.choose("Pegar · "+e.clipTrackName+" → "+s.track().name,
            new String[]{"Confirmar nuevo destino","Cancelar"},i->s.safe(()->{
                if(i!=0)return;
                s.editReady();req(s.lane==lane&&s.track().id==instrument&&s.track().root==root&&s.track().file.equals(file),"Destino cambiado");
                e.paste(at,true);s.tool=0;
            }));
    }
    void groupMenu(){
        int count=e.selected.size();
        s.choose("Grupo · "+count+" seleccionadas",
            new String[]{"Seleccionar todas (pista)","Deseleccionar","Copiar grupo","Pegar · tocar destino",
                "Duplicar a continuación","Cortar al portapapeles","Eliminar grupo","Duración · 1/"+(3840/s.step),"Velocidad del grupo"},i->s.safe(()->{
            s.editReady();
            switch(i){
                case 0 -> {e.selectAll();multi=true;s.tool=0;}
                case 1 -> e.clear();
                case 2 -> {e.copy();s.msg("Copiado · toca Pegar");}
                case 3 -> {req(!e.clip.isEmpty(),"Copia primero");s.tool=4;}
                case 4 -> e.duplicate(s.snap?unit():0);
                case 5 -> {e.cut();s.tool=4;s.msg("Cortado · toca para pegar");}
                case 6 -> e.remove();
                case 7 -> e.duration(s.step);
                case 8 -> {
                    req(!e.selected.isEmpty(),"Selecciona notas");
                    int lane=s.lane;
                    TreeSet<Integer> group=new TreeSet<>(e.selected);
                    s.slider("Velocidad del grupo",1,127,e.notes().get(group.first()).velocity(),v->{
                        s.editReady();req(s.lane==lane&&e.selected.equals(group),"Selección cambiada");e.velocity(v);s.setEntryVelocity(v);
                    });
                }
            }
        }));
    }
    void up(float x,float y)throws Exception{
        try{
            if(drag==3){release(-1);return;}
            if(drag==6){
                move(x,y);
                if(moved){
                    req(groupPreview!=null,groupError==null?"Movimiento no válido":groupError);
                    e.commit(groupPreview);cursor=groupPreview.get(hit).start();
                    gestureSelectionBefore=null;return;
                }
                // A plain tap keeps the existing navigation into the editor;
                // a previously selected group survives that navigation.
                int target=startTick;
                gestureSelectionBefore=null;
                open(drum()?DRUMS:PIANO);setStart(target/3840*3840);cursor=target;return;
            }
            if(drag!=1)return;
            move(x,y);
            int tick=pasteTick(startTick);
            cursor=tick;
            if(s.tool==4){
                if(!moved)pasteAt(tick);
                return;
            }
            if(rectSelecting&&moved){
                e.selectRectangle(rectangleHits(),multi);gestureSelectionBefore=null;return;
            }
            if(moved&&(s.tool==2||s.tool==3)&&!isGroupHit(hit))return;
            if(moved&&hit>=0){
                if(drumVelocityDrag){e.velocity(dragVel);gestureSelectionBefore=null;return;}
                req(groupPreview!=null,groupError==null?"Movimiento no válido":groupError);
                e.commit(groupPreview);gestureSelectionBefore=null;preview(groupPreview.get(hit));return;
            }
            if(hit>=0){
                if(s.tool==2||mode==DRUMS&&s.tool==1){e.select(hit,false);e.remove();gestureSelectionBefore=null;return;}
                if(s.tool==3){if(!e.selected.contains(hit))e.select(hit,false);e.split(mode==DRUMS?startTick:snap(startTick));gestureSelectionBefore=null;return;}
                e.select(hit,multi);gestureSelectionBefore=null;preview(e.notes().get(hit));return;
            }
            if(s.tool!=1){e.clear();gestureSelectionBefore=null;return;}
            Note n=new Note(tick,mode==DRUMS?unit()/2:s.step,vel,chord(startPitch,mode==DRUMS?0:shape));
            e.add(n);gestureSelectionBefore=null;preview(n);
        }catch(Exception ex){restoreGestureSelection();throw ex;}
        finally{stopEdgeAutoScroll();drag=-1;dragVel=0;moved=false;gestureSelectionBefore=null;resetGroupGesture();}
    }
    void preview(Note n)throws Exception{
        // During PLAY the editor changes the score, not a second CONTACT
        // gate. Explicit keyboard/pad and composition preview stay available.
        if(!listen||s.output!=null&&!s.output.modelIdle())return;
        // A preview can fail separately (e.g. unavailable sample); the note
        // transaction has already committed. Do not report the edit rejected.
        try{s.preview(n.pitches(),n.velocity(),false);}
        catch(Exception unavailable){s.msg("Preescucha no disponible · "+(unavailable.getMessage()==null?"consulta Recursos":unavailable.getMessage()));}
    }
    boolean input(MotionEvent ev){
        int action=ev.getActionMasked(),a=ev.getActionIndex();
        float x=d.logicalX(ev.getX(a)),y=d.logicalY(ev.getY(a));
        if(mode==MIXER)return false;
        if(action==MotionEvent.ACTION_CANCEL){cancel();d.invalidate();return true;}
        if(mode==KEYS&&(!held.isEmpty()||y>=256&&y<=643)){
            s.safe(()->{
                int id=ev.getPointerId(a);
                if(action==1)cancel();else if(action==6)release(id);
                else if(action==0||action==5)touchKey(id,key(x,y));
                else if(action==2&&!insert&&!s.record)for(int i=0;i<ev.getPointerCount();i++)
                    touchKey(ev.getPointerId(i),key(d.logicalX(ev.getX(i)),d.logicalY(ev.getY(i))));
            });return true;
        }
        if(mode==ARRANGE){
            if(action==MotionEvent.ACTION_DOWN)return downArrange(x,y);
            if(drag==6){
                if(action==MotionEvent.ACTION_UP)s.safe(()->up(x,y));
                else if(action==MotionEvent.ACTION_MOVE)s.safe(()->move(x,y));
                else if(action==MotionEvent.ACTION_POINTER_DOWN)cancel();
                return true;
            }
        }
        if(mode==PIANO||mode==DRUMS){
            if(action==0&&x<1268&&y>=178&&y<ROLL_BOTTOM){s.safe(()->down(x,y));return true;}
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
