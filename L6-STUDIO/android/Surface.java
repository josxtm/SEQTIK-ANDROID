package studio.l6;

import android.graphics.*;
import android.view.*;
import java.util.*;

final class Surface extends ViewGroup {
    static final int BG=0xff0c1119,PANEL=0xff171f2b,KEY=0xff263344,EDGE=0xff51667e,
        TEXT=0xffeff5ff,DIM=0xffc0cedf,GREEN=0xff58e4a8,RED=0xffff5265,
        GOLD=0xffffb562,BLUE=0xff79beff,VIOLET=0xffb49aff;
    final MainActivity app;
    final Studio m;
    int page,bank=8,section,slot=48;
    final BankButton[] keys=new BankButton[9];
    final BankFollow follow;
    boolean following;
    private String source="LOCAL";
    final Hardware hardware=new Hardware();
    final Mixer mixer=new Mixer();
    final Advanced editor=new Advanced();
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Canvas g;
    private float sx,sy;
    private static class Hit {
        RectF box;
        Runnable tap;
        int id=-1;
        boolean fader;
    }
    private final List<Hit> hits=new ArrayList<>();
    private Hit active;
    private float start;
    private int base,token;
    private boolean moved;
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
        if(m.get(i)>=0)return ""+m.get(i);
        return m.previous(i)<0?"—":"~"+m.previous(i);
    }
    protected void onMeasure(int widthSpec,int heightSpec){
        super.onMeasure(widthSpec,heightSpec);
        int width=Math.max(1,getMeasuredWidth()-getPaddingLeft()-getPaddingRight());
        int height=Math.max(1,getMeasuredHeight()-getPaddingTop()-getPaddingBottom());
        for(BankButton key:keys)key.measure(
            MeasureSpec.makeMeasureSpec(Math.round(width*100f/1200),MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.round(height*59f/720),MeasureSpec.EXACTLY));
    }
    protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        float w=(getWidth()-getPaddingLeft()-getPaddingRight())/1200f;
        float h=(getHeight()-getPaddingTop()-getPaddingBottom())/720f;
        for(int i=0;i<keys.length;i++){
            int x=getPaddingLeft()+Math.round(682*w);
            int y=getPaddingTop()+Math.round((83+65*i)*h);
            keys[i].layout(x,y,x+Math.round(100*w),y+Math.round(59*h));
        }
    }
    void select(int n){
        if(n<0||n>=keys.length)return;
        follow.clearBuffer();
        app.prefs.edit().putInt("bank",n).apply();
        applyBank(n,"LOCAL");
    }
    private void applyBank(int n,String origin){
        if(n!=bank||!source.equals(origin))app.log("BANCO "+Studio.BANK[n]+" · "+origin);
        bank=n;
        source=origin;
        for(int i=0;i<keys.length;i++)keys[i].highlight(i==bank);
        invalidate();
    }
    void resetFollow(){
        follow.reset();
        source="LOCAL";
        active=null;
    }
    void switchFollow(){
        following=!following;
        follow.clearBuffer();
        app.prefs.edit().putBoolean("followCC",following).apply();
        source="LOCAL";
        invalidate();
    }
    void followSlot(int id){
        if(!following||id<0||id>=54||active!=null)return;
        for(BankButton key:keys)if(key.isPressed())return;
        if(id/6!=bank||!source.equals("RX CC"))applyBank(id/6,"RX CC");
    }
    void bankStatus(){
        text(Studio.BANK[bank]+"    /    "+source,130,356,15,source.equals("LOCAL")?TEXT:GREEN);
        button(following?"SEGUIR CC   ON":"SEGUIR CC   OFF",25,369,207,40,following?BLUE:KEY,this::switchFollow);
    }
    int encoder(int strip){return 6*bank+strip;}
    void segment(float x,float y,float radius,float start,float sweep,float width,int color){
        p.setColor(color);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);
        g.drawArc(x-radius,y-radius,x+radius,y+radius,start,sweep,false,p);
        p.setStyle(Paint.Style.FILL);
    }
    int color(int i){return i<24?BLUE:i<42?VIOLET:i<48?GOLD:GREEN;}
    void knob(float x,float y,float r,int i){
        int v=m.get(i),c=color(i);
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
        if(r>30&&v>=0)text(m.received(i)?"RX":"TX",x,y+24,12,c);
        text(val(i),x,y,r>30?24:13,v<0?(m.previous(i)<0?DIM:GOLD):TEXT);
        if(r>30)drag(i,x-53,y-r-4,106,2*r+8,false);
    }
    void drag(int i,float x,float y,float w,float h,boolean fader){
        Hit hit=new Hit();hit.box=new RectF(x,y,x+w,y+h);hit.id=i;hit.fader=fader;hits.add(hit);
    }
    void toggle(int i,String s,float x,float y,float w,float h){
        int v=m.target(i);
        boolean mute=i>=54&&i<60,lit=v>=64;
        int fill=lit?(mute?RED:GREEN):KEY;
        button("",x,y,w,h,fill,m.cc(i)<1?null:()->app.choose(i));
        String state=v<0?(m.cc(i)<1?"× SIN CC":m.previous(i)<0?"?":"?  ~"+m.previous(i))
            :(lit?"ON  ":"OFF  ")+m.origin(i);
        text(s,x+w/2,y+h*.29f,w<90?14:16,lit?BG:TEXT);
        text(state,x+w/2,y+h*.73f,14,lit?BG:v<0||!m.received(i)?GOLD:DIM);
    }
    void page(int n){
        page=n;
        for(BankButton key:keys)key.setVisibility(n==0?VISIBLE:GONE);
        app.prefs.edit().putInt("page",n).apply();invalidate();
    }
    void show(int n){section=n;app.prefs.edit().putInt("section",n).apply();page(2);}
    void fx(int i,float x,float y,float w,float h){
        button(Studio.FX[i]+(Studio.effect(m.get(64))==i?" "+m.origin(64):""),x,y,w,h,Studio.effect(m.get(64))==i?GREEN:KEY,
            ()->{if(app.ready()){if(m.cc(64)>0)m.set(64,Studio.TYPES[i]);else app.notice("FX sin CC único");}});
    }
    void pad(int i,float x,float y,float w,float h){
        Snapshot s=m.snapshot;
        boolean mapped=s!=null&&s.at(91+i)==0;
        button("P"+(i+1)+(mapped?"":" —"),x,y,w,h,mapped?KEY:BG,mapped?()->app.pad(i):null);
    }
    void scene(int i,float x,float y,float w){
        button(""+(char)('A'+i),x,y,w,46,app.sceneNumber==i?BLUE:KEY,()->app.recall(i));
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
        text("CH "+m.channel+"    /    "+(m.snapshot==null?"CC DE FÁBRICA":"MAPA L6"),141,700,15,m.snapshot==null?GOLD:GREEN);
        text("RX "+m.rxCount()+"/66   ·   TX enviado   ·   … cola   ·   ? / — sin dato   ·   ~ anterior   ·   × sin CC",582,700,15,DIM);
        text(app.editor,1030,700,15,app.awaiting()||m.snapshot==null?GOLD:TEXT);
        g.restore();g=null;
    }
    public boolean onTouchEvent(MotionEvent e){
        float x=(e.getX()-getPaddingLeft())/sx,y=(e.getY()-getPaddingTop())/sy;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            active=null;token=app.session;
            for(int j=hits.size()-1;j>=0;j--){
                Hit h=hits.get(j);
                if(!h.box.contains(x,y))continue;
                active=h;start=y;moved=false;
                // Handle a second touch before the newly selected bank has painted.
                if(page==0&&h.id>=0)h.id=encoder(h.id%6);
                if(h.id>=0){
                    if(!app.ready()){active=null;break;}
                    if(m.cc(h.id)<0){active=null;app.notice("CC sin asignación única");break;}
                    base=m.get(h.id);
                    if(base<0&&!h.fader){
                        active=null;
                        editor.assignValue(this,h.id);
                    }
                }
                break;
            }
        }
        if(active==null)return true;
        Hit h=active;
        if(action==MotionEvent.ACTION_CANCEL||token!=app.session){active=null;return true;}
        if(h.id>=0&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP)){
            int v=Math.round(h.fader?127*(h.box.bottom-y)/h.box.height():base+(start-y)*.65f);
            if(Math.abs(y-start)>2)moved=true;
            if(h.fader||moved)m.set(h.id,Math.max(0,Math.min(127,v)));
            else if(action==MotionEvent.ACTION_UP&&h.box.contains(x,y))editor.assignValue(this,h.id);
        }
        if(action==MotionEvent.ACTION_UP){
            active=null;
            if(h.tap!=null&&h.box.contains(x,y))h.tap.run();
            invalidate();
        }
        return true;
    }
}
