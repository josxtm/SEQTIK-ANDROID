package studio.l6;

import android.graphics.*;
import android.view.*;
import java.util.*;

final class Surface extends ViewGroup {
    static final int BG=0xff0c1119,PANEL=0xff171f2b,KEY=0xff263344,EDGE=0xff7289a3,
        TEXT=0xffeff5ff,DIM=0xffd4e0ef,GREEN=0xff58e4a8,RED=0xffff5265,
        GOLD=0xffffb562,BLUE=0xff79beff,VIOLET=0xffb49aff;
    final MainActivity app;
    final Studio m;
    int page,bank=8,section,slot=48;
    final BankButton[] keys=new BankButton[9];
    final BankFollow follow;
    boolean following;
    private String source="LOCAL";
    private int deferred=-1;
    ValuePad pad;
    void closePad(){
        if(pad==null)return;
        ((ViewGroup)pad.getParent()).removeView(pad);
        pad=null;
        flushFollow();
    }
    void flushFollow(){
        if(deferred<0||active!=null||pad!=null)return;
        int next=deferred;
        deferred=-1;
        followSlot(next);
    }
    final Hardware hardware=new Hardware();
    final Mixer mixer=new Mixer();
    final Advanced editor=new Advanced();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas g;
    private float sx,sy;
    private static class Hit {
        RectF box;
        Runnable tap;
        int id=-1,padIndex=-1;
        boolean fader;
    }
    private final List<Hit> hits=new ArrayList<>();
    private Hit active;
    private float start,startX;
    private int lastId=-1,lastValue;
    private long lastUp;
    private final Runnable exact=this::openExact;
    private void openExact(){
        if(active==null||active.id<0||active.fader||drift||moved||token!=app.session)return;
        int id=active.id;
        cancelGesture();
        editor.assignValue(this,id);
        flushFollow();
    }
    void cancelGesture(){
        removeCallbacks(exact);
        lastId=-1;
        active=null;
    }
    private int base,token;
    private boolean moved,drift;
    static int holdTime(){return Math.max(650,ViewConfiguration.getLongPressTimeout());}
    Surface(MainActivity a){
        super(a);app=a;m=a.model;
        bank=a.prefs.getInt("bank",8);
        if(bank<0||bank>=9)bank=8;
        setWillNotDraw(false);
        follow=new BankFollow(m);
        following=a.prefs.getBoolean("followCC",true);
        section=a.prefs.getInt("section",0);
        page=a.prefs.getInt("page",1);
        for(int i=0;i<keys.length;i++){
            BankButton key=new BankButton(this,i);
            keys[i]=key;
            key.setVisibility(page==0?VISIBLE:GONE);
            key.highlight(i==bank);
            addView(key);
        }
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        for(int i=0;i<54;i++){
            int packed=a.prefs.getInt("mod"+i,5*256+8);
            Studio.Mod mod=m.mods[i];
            mod.shape=packed>>16;mod.rate=packed>>8&255;mod.depth=packed&255;
        }
    }
    void panel(float x,float y,float w,float h,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);
        g.drawRoundRect(x,y,x+w,y+h,8,8,p);
    }
    void power(float x,float y){
        p.setColor(TEXT);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f);
        g.drawArc(x-9,y-9,x+9,y+9,-58,296,false,p);
        g.drawLine(x,y-11,x,y,p);
        p.setStyle(Paint.Style.FILL);
    }
    void dot(float x,float y,float r,int c){
        p.setStyle(Paint.Style.FILL);p.setColor(c);g.drawCircle(x,y,r,p);
    }
    void text(String s,float x,float y,float size,int c){
        p.setStyle(Paint.Style.FILL);p.setTextSize(size);p.setColor(c);
        g.drawText(s,x,y+size*.34f,p);
    }
    void button(String s,float x,float y,float w,float h,int color,Runnable tap){
        panel(x,y,w,h,color);
        text(s,x+w/2,y+h/2,Math.min(17,1.58f*(w-8)/Math.max(1,s.length())),
            color==RED||color==GREEN||color==BLUE||color==GOLD?BG:tap==null?DIM:TEXT);
        if(tap!=null){
            Hit hit=new Hit();hit.box=new RectF(x,y,x+w,y+h);hit.tap=tap;hits.add(hit);
        }
    }
    String val(int i){
        if(m.cc(i)<0)return "×";
        if(m.get(i)>=0)return (m.requested(i)?"↑":"")+m.get(i);
        return m.previous(i)<0?"—":"~"+m.previous(i);
    }
    protected void onMeasure(int widthSpec,int heightSpec){
        super.onMeasure(widthSpec,heightSpec);
        int width=Math.max(1,getMeasuredWidth()-getPaddingLeft()-getPaddingRight());
        int height=Math.max(1,getMeasuredHeight()-getPaddingTop()-getPaddingBottom());
        for(BankButton key:keys)key.measure(
            MeasureSpec.makeMeasureSpec(Math.round(width*Hardware.BANK_W/1200),MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.round(height*Hardware.BANK_H/720),MeasureSpec.EXACTLY));
    }
    protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        float w=(getWidth()-getPaddingLeft()-getPaddingRight())/1200f;
        float h=(getHeight()-getPaddingTop()-getPaddingBottom())/720f;
        for(int i=0;i<keys.length;i++){
            int x=getPaddingLeft()+Math.round(Hardware.BANK_X*w);
            int y=getPaddingTop()+Math.round((Hardware.BANK_Y+Hardware.BANK_STEP*i)*h);
            keys[i].layout(x,y,x+Math.round(Hardware.BANK_W*w),y+Math.round(Hardware.BANK_H*h));
        }
    }
    void select(int n){
        if(n<0||n>=keys.length)return;
        deferred=-1;
        cancelGesture();
        follow.clearBuffer();
        app.prefs.edit().putInt("bank",n).apply();
        applyBank(n,"LOCAL");
    }
    private void applyBank(int n,String origin){
        if(n!=bank)lastId=-1;
        if(n!=bank||!source.equals(origin))app.log("BANCO "+Studio.BANK[n]+" · "+origin);
        bank=n;
        source=origin;
        for(int i=0;i<keys.length;i++)keys[i].highlight(i==bank);
        invalidate();
    }
    void resetFollow(){
        deferred=-1;
        closePad();
        follow.reset();
        source="LOCAL";
        cancelGesture();
    }
    void switchFollow(){
        following=!following;
        deferred=-1;
        cancelGesture();
        follow.clearBuffer();
        app.prefs.edit().putBoolean("followCC",following).apply();
        source="LOCAL";
        invalidate();
    }
    void followSlot(int id){
        if(!following||id<0||id>=54)return;
        // Hold the original target through release. Only the newest external CC wins.
        if(active!=null||pad!=null){deferred=id;return;}
        for(BankButton key:keys)if(key.isPressed())return;
        if(id/6!=bank||!source.equals("RX CC"))applyBank(id/6,"RX CC");
    }
    void bankStatus(){
        text(Studio.BANK[bank]+"  /  "+(source.equals("LOCAL")?"TABLET":"RX CC"),130,356,15,source.equals("LOCAL")?TEXT:GREEN);
        button(following?"SEGUIR CC   ON":"SEGUIR CC   OFF",25,369,207,40,following?BLUE:KEY,this::switchFollow);
    }
    void hardwareStatus(int x,int y,int w,int h){
        button("",x,y,w,h,following?Hardware.ACTIVE:Hardware.PALE,this::switchFollow);
        text("SEGUIR CC "+(following?"ON":"OFF"),x+w/2,y+h/2,14,Hardware.DARK);
        text(Studio.BANK[bank]+" / "+(source.equals("LOCAL")?"TABLET":"RX CC"),x+w/2,y+h+8,12,Hardware.INK);
    }
    void hardwareKnob(float x,float y,float r,int i){
        int v=m.get(i);
        dot(x,y,r+5,0xff252729);dot(x,y,r-4,0xff74797b);
        dot(x,y-1,r-8,0xff585e61);
        int leds=25,pos=Math.round((leds-1)*v/127f);
        boolean bipolar=i<6||i>=12&&i<24||i>=42&&i<48;
        int origin=bipolar?leds/2:0;
        float step=276f/leds;
        for(int j=0;j<leds;j++){
            boolean lit=v>=0&&j>=Math.min(origin,pos)&&j<=Math.max(origin,pos);
            segment(x,y,r,132+j*step,step*.76f,5,lit?Hardware.ORANGE:Hardware.UNLIT);
        }
        if(v>=0){
            float angle=132+276*v/127f;
            segment(x,y,r*.76f,angle-4,8,5,Hardware.INK);
        }
        text(val(i),x,y-4,20,Hardware.INK);
        if(v>=0)text(m.origin(i),x,y+17,10,Hardware.INK);
        // Keep the tap/long/double/drag handling and capture a single original parameter.
        drag(i,x-50,y-35,100,81,false);
    }
    int encoder(int strip){return 6*bank+strip;}
    void segment(float x,float y,float radius,float start,float sweep,float width,int color){
        p.setColor(color);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);
        g.drawArc(x-radius,y-radius,x+radius,y+radius,start,sweep,false,p);
        p.setStyle(Paint.Style.FILL);
    }
    int color(int i){return i<24?BLUE:i<42?VIOLET:i<48?GOLD:GREEN;}
    void knob(float x,float y,float r,int i){
        int v=m.get(i),c=m.requested(i)?GOLD:color(i);
        dot(x,y,r+4,0xff080d14);
        dot(x,y,r-3,0xff354459);
        dot(x,y+1,r-5,0xff172332);
        int leds=r>30?25:15;
        float step=276f/leds;
        int pos=Math.round((leds-1)*v/127f);
        boolean bipolar=i<6||i>=12&&i<24||i>=42&&i<48;
        int origin=bipolar?leds/2:0;
        for(int j=0;j<leds;j++){
            boolean lit=v>=0&&j>=Math.min(origin,pos)&&j<=Math.max(origin,pos);
            segment(x,y,r,132+j*step,step*.76f,r*.13f,lit?c:0xff43526a);
        }
        if(v>=0){
            float angle=132+276*v/127f;
            segment(x,y,r*.76f,angle-4,8,r*.19f,TEXT);
        }
        if(r>30&&v>=0)text(m.origin(i),x,y+24,12,c);
        if(r>30)text(val(i),x,y,22,v<0?(m.previous(i)<0?DIM:GOLD):TEXT);
        else if(v>=0)text(m.origin(i),x,y,11,m.received(i)?TEXT:GOLD);
        if(r>30)drag(i,x-54,y-80,108,193,false);
    }
    void drag(int i,float x,float y,float w,float h,boolean fader){
        Hit hit=new Hit();hit.box=new RectF(x,y,x+w,y+h);hit.id=i;hit.fader=fader;hits.add(hit);
    }
    void toggle(int i,String s,float x,float y,float w,float h){
        int v=m.get(i);
        boolean mute=i>=54&&i<60;
        String state=v<0?(m.cc(i)<1?"×":m.previous(i)<0?"?":"? "+val(i)):(v<64?"OFF ":"ON ")+m.origin(i);
        int bg=page==0?(v>=64?Hardware.ACTIVE:Hardware.PALE):v>=64?(mute?RED:GREEN):KEY;
        button("",x,y,w,h,bg,()->app.choose(i));
        int ink=page==0?Hardware.DARK:v>=64?BG:TEXT;
        if(page==0&&h<45){
            text(s,x+w/2,y+h*.27f,11,ink);
            text(state,x+w/2,y+h*.73f,11,ink);
        }else if(w<110){
            text(s,x+w/2,y+h*.29f,15,ink);
            text(state,x+w/2,y+h*.73f,15,ink);
        }else text(s+"  "+state,x+w/2,y+h/2,17,ink);
    }
    void page(int n){
        app.pads.releaseAll(MainActivity.now());
        cancelGesture();
        flushFollow();
        page=n;
        for(BankButton key:keys)key.setVisibility(n==0?VISIBLE:GONE);
        app.prefs.edit().putInt("page",n).apply();invalidate();
    }
    void show(int n){section=n;app.prefs.edit().putInt("section",n).apply();page(2);}
    void fx(int i,float x,float y,float w,float h){
        boolean selected=Studio.effect(m.get(64))==i;
        button(page==0?"":Studio.FX[i]+(selected?" "+m.origin(64):""),x,y,w,h,page==0?(selected?Hardware.ACTIVE:Hardware.PALE):selected?GREEN:KEY,
            ()->{if(app.ready()){if(m.cc(64)>0)m.set(64,Studio.TYPES[i]);else app.notice("FX sin CC único");}});
        if(page==0)text(Studio.FX[i]+(selected?" "+m.origin(64):""),x+w/2,y+h/2,12,Hardware.DARK);
    }
    void pad(int i,float x,float y,float w,float h){
        Snapshot s=m.snapshot;
        String blocked=app.padBlock(i);
        boolean mapped=blocked.isEmpty(),held=app.pads.down(i);
        boolean flash=app.pads.recent(i,MainActivity.now());
        if(flash)postInvalidateDelayed(410);
        String event=app.pads.last(i);
        int fill=held?GOLD:flash?(event.startsWith("RX")?GREEN:BLUE):mapped?KEY:BG;
        int ink=held||flash?BG:mapped?TEXT:DIM;
        if(page==0){fill=held||flash?Hardware.ACTIVE:mapped?Hardware.PALE:Hardware.DARK;ink=held||flash||mapped?Hardware.DARK:Hardware.INK;}
        panel(x,y,w,h,fill);
        String label="P"+(i+1);
        String info=mapped?""+s.at(87+i):w>=150||w>=75&&blocked.length()<=9?blocked:"—";
        if(mapped&&w>75)label+=" · "+s.at(87+i);
        if(mapped&&w>75)info=PadGate.MODES[s.at(6+i)];
        if(held||flash)info=held?"TX ON":event;
        text(label,x+w/2,y+.30f*h,w>=150?21:15,ink);
        text(info,x+w/2,y+.73f*h,w<60?11:14,ink);
        Hit hit=new Hit();
        hit.padIndex=i;hit.box=new RectF(x,y,x+w,y+h);
        hits.add(hit);
    }
    void localTap(float x,float y,float w,float h){
        int ms=app.tapTime.ms();
        button("",x,y,w,h,page==0?Hardware.PALE:KEY,()->app.tapTime.tap(MainActivity.now()));
        text("TAP LOCAL",x+w/2,y+h*.29f,13,page==0?Hardware.DARK:BLUE);
        text(ms<0?"— ms":ms+" ms",x+w/2,y+h*.72f,14,page==0?Hardware.DARK:TEXT);
    }
    private boolean padGesture;
    private int padSession;
    private int padAt(MotionEvent e,int index){
        float x=(e.getX(index)-getPaddingLeft())/sx,y=(e.getY(index)-getPaddingTop())/sy;
        for(Hit h:hits)if(h.padIndex>=0&&h.box.contains(x,y))return h.padIndex;
        return -1;
    }
    // Own the entire pointer stream when the first contact is a pad. No crossing
    // into faders, navigation or native bank buttons while playing a chord.
    public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked(),k=e.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN){
            if(padGesture)app.pads.releaseAll(MainActivity.now());
            padGesture=padAt(e,k)>=0;
            if(padGesture){cancelGesture();padSession=app.session;}
        }
        if(!padGesture)return super.dispatchTouchEvent(e);
        if(padSession==app.session&&(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN)){
            int i=padAt(e,k);
            if(i>=0)app.pressPad(i,e.getPointerId(k));
        }
        if(action==MotionEvent.ACTION_POINTER_UP||action==MotionEvent.ACTION_UP)
            app.pads.release(e.getPointerId(k),MainActivity.now());
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP){
            padGesture=false;
            app.pads.releaseAll(MainActivity.now());
        }
        if(action!=MotionEvent.ACTION_MOVE)invalidate();
        return true;
    }
    void scene(int i,float x,float y,float w){
        boolean selected=app.sceneNumber==i;
        String label=""+(char)('A'+i)+(selected?(app.sceneRx?" RX":" TX"):"");
        button(page==0?"":label,x,y,w,46,page==0?(selected?Hardware.ACTIVE:Hardware.PALE):selected?(app.sceneRx?BLUE:GOLD):KEY,()->app.recall(i));
        if(page==0)text(label,x+w/2,y+23,15,Hardware.DARK);
    }
    protected void onDraw(Canvas canvas){
        g=canvas;hits.clear();g.drawColor(BG);
        sx=(getWidth()-getPaddingLeft()-getPaddingRight())/1200f;
        sy=(getHeight()-getPaddingTop()-getPaddingBottom())/720f;
        g.save();g.translate(getPaddingLeft(),getPaddingTop());g.scale(sx,sy);
        text("L6",38,31,31,GREEN);text("STUDIO",111,31,21,TEXT);
        String[] names={"HARDWARE","MIXER","EDITOR"};
        for(int i=0;i<3;i++){
            final int n=i;
            button(names[i],176+i*153,8,147,46,page==i?GREEN:KEY,()->page(n));
        }
        button(m.running()?"■  STOP LFO":"∿  LFO",649,8,134,46,m.running()?GOLD:KEY,
             ()->{if(m.running())m.stop();else show(4);});
        button(app.status,794,8,246,46,app.connected?GREEN:app.status.startsWith("Error")?RED:GOLD,app::usb);
        button("≡   MIDI",1050,8,140,46,KEY,app::console);
        if(page==0)hardware.draw(this);
        if(page==1)mixer.draw(this);
        if(page==2)editor.draw(this);
        text("CH "+m.channel+"    /    "+(m.mapLabel()),141,700,15,m.snapshot==null?GOLD:GREEN);
        String detail=app.sceneNumber>=0&&m.rxCount()<66?
            "Escena "+(char)('A'+app.sceneNumber)+"   ·   — pendiente de CC   ·   ↑ local":
            "↑ local   ·   … cola   ·   — / ? sin dato   ·   ~ anterior   ·   × sin CC";
        text("RX "+m.rxCount()+"/66    "+detail,563,700,15,DIM);
        text(app.editor,1030,700,15,app.awaiting()||m.snapshot==null?GOLD:TEXT);
        g.restore();g=null;
    }
    // Native RadioButtons supply checked state, touch and accessibility. Paint
    // their visible captions in the same live bounds after child backgrounds,
    // avoiding stale TextView text layout when the window changes size.
    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        if(page!=0)return;
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);p.setColor(Hardware.DARK);
        for(BankButton key:keys){
            if(key.getVisibility()!=VISIBLE)continue;
            int w=key.getWidth(),h=key.getHeight();
            if(w<=12||h<=0)continue;
            String name=key.getText().toString();
            p.setTextSize(Math.min(w*.16f,h*.32f));
            float measured=p.measureText(name);
            if(measured>w-12)p.setTextSize(p.getTextSize()*(w-12)/measured);
            Paint.FontMetrics f=p.getFontMetrics();
            canvas.drawText(name,key.getLeft()+w/2f,key.getTop()+h/2f-(f.ascent+f.descent)/2f,p);
        }
        p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=(e.getX()-getPaddingLeft())/sx,y=(e.getY()-getPaddingTop())/sy;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
            cancelGesture();
            flushFollow();
            return true;
        }
        if(action==MotionEvent.ACTION_DOWN){
            removeCallbacks(exact);
            active=null;token=app.session;
            for(int j=hits.size()-1;j>=0;j--){
                Hit h=hits.get(j);
                if(!h.box.contains(x,y))continue;
                active=h;start=y;startX=x;moved=drift=false;
                if(page==0&&h.id>=0)h.id=encoder(h.id%6);
                if(h.id>=0){
                    if(!app.ready()){cancelGesture();break;}
                    if(m.cc(h.id)<0){cancelGesture();app.notice("CC sin asignación única");break;}
                    base=lastValue=m.get(h.id);
                    if(!h.fader)postDelayed(exact,holdTime());
                }
                break;
            }
            if(active==null||active.id!=lastId||e.getEventTime()-lastUp>ViewConfiguration.getDoubleTapTimeout())lastId=-1;
        }
        if(active==null)return true;
        Hit h=active;
        if(token!=app.session){cancelGesture();return true;}
        boolean up=action==MotionEvent.ACTION_UP;
        if(h.id>=0&&(action==MotionEvent.ACTION_MOVE||up)){
            int slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
            // Horizontal drift cancels the keypad but keeps the original strip captured.
            // Include batched samples so a return to the start is not a long press.
            if(!drift&&!h.fader){
                for(int j=0;j<=e.getHistorySize();j++){
                    float dx=(j==e.getHistorySize()?e.getX():e.getHistoricalX(j))-getPaddingLeft()-startX*sx;
                    float dy=(j==e.getHistorySize()?e.getY():e.getHistoricalY(j))-getPaddingTop()-start*sy;
                    if(dx*dx+dy*dy>=slop*slop*.25f){
                        drift=true;
                        lastId=-1;
                        removeCallbacks(exact);
                        break;
                    }
                }
            }
            if(!moved&&Math.abs(y-start)*sy>=slop){
                moved=true;
                lastId=-1;
                removeCallbacks(exact);
                if(!h.fader){
                    base=lastValue=m.get(h.id);
                    if(base<0)base=Studio.dragStart(h.id);
                }
            }
            if(h.fader||moved){
                float raw=h.fader?127*(h.box.bottom-y)/h.box.height():base+(start-y)*.65f;
                int v=Math.max(0,Math.min(127,Math.round(raw)));
                if(v!=lastValue){m.set(h.id,v);lastValue=v;invalidate();}
                if(!h.fader&&(raw<0||raw>127)){base=v;start=y;}
            }else if(up&&!drift&&h.box.contains(x,y)){
                if(lastId==h.id){
                    m.set(h.id,Studio.nominal(h.id));
                    lastId=-1;
                }else{lastId=h.id;lastUp=e.getEventTime();}
            }
        }
        if(up){
            removeCallbacks(exact);
            active=null;
            if(h.tap!=null&&h.box.contains(x,y))h.tap.run();
            flushFollow();
            invalidate();
        }
        return true;
    }
}
