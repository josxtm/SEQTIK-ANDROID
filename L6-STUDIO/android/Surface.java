package studio.l6;

import android.graphics.*;
import android.view.*;
import java.util.*;

final class Surface extends View {
    static final int BG=0xff0c1119,PANEL=0xff171f2b,KEY=0xff263344,EDGE=0xff3e5065,
        TEXT=0xffeff5ff,DIM=0xffa3b4c7,GREEN=0xff58e4a8,RED=0xffff5265,
        GOLD=0xffffb562,BLUE=0xff79beff,VIOLET=0xffb49aff;
    final MainActivity app;
    final Studio m;
    int page,bank=8,section,slot=48;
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
    Surface(MainActivity a){
        super(a);app=a;m=a.model;
        page=a.prefs.getInt("page",1);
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
    String val(int i){return m.cc(i)<0?"×":m.get(i)<0?"—":""+m.get(i);}
    int color(int i){return i<24?BLUE:i<42?VIOLET:i<48?GOLD:GREEN;}
    void knob(float x,float y,float r,int i){
        int v=m.get(i),c=color(i);
        dot(x,y,r+3,BG);dot(x,y,r-3,KEY);
        for(int j=0;j<=16;j++){
            double a=Math.toRadians(135+j*270/16.0);
            dot(x+(float)Math.cos(a)*r,y+(float)Math.sin(a)*r,Math.max(1.7f,r*.058f),
               v>=0&&j*127<=v*16?c:EDGE);
        }
        if(v>=0){
            double a=Math.toRadians(135+270*v/127f);
            dot(x+(float)Math.cos(a)*r*.69f,y+(float)Math.sin(a)*r*.69f,r*.10f,c);
        }
        text(val(i),x,y,Math.min(25,r*.65f),v<0?DIM:TEXT);
        drag(i,x-r-18,y-r-4,2*r+36,2*r+8,false);
    }
    void drag(int i,float x,float y,float w,float h,boolean fader){
        Hit hit=new Hit();hit.box=new RectF(x,y,x+w,y+h);hit.id=i;hit.fader=fader;hits.add(hit);
    }
    void toggle(int i,String s,float x,float y,float w,float h){
        int v=m.get(i);
        boolean mute=i>=54&&i<60;
        button(s+(v<0?"  ?":v<64?"  ○":"  ●"),x,y,w,h,v>=64?(mute?RED:GREEN):KEY,()->{
            if(!app.ready())return;
            if(m.cc(i)<0){app.notice("CC sin asignación única");return;}
            if(v<0 && !mute)app.confirm("Estado desconocido. ¿Activar "+Studio.name(i)+"?",()->m.set(i,127));
            else m.set(i,m.get(i)>=64?0:127);
        });
    }
    void page(int n){
        page=n;app.prefs.edit().putInt("page",n).apply();invalidate();
    }
    void show(int n){section=n;page(2);}
    void fx(int i,float x,float y,float w,float h){
        button(Studio.FX[i],x,y,w,h,m.get(64)>=(i==0?0:Studio.TYPES[i])&&(i==4||m.get(64)<Studio.TYPES[i+1])?GREEN:KEY,
            ()->{if(app.ready())m.set(64,Studio.TYPES[i]);});
    }
    void scene(int i,float x,float y,float w){
        button(""+(char)('A'+i),x,y,w,46,KEY,()->app.recall(i));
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
        text("—  Sin dato      ×  CC ambiguo      ·      "+(page==0?"Gris: solo físico":"Arrastra en vertical"),587,700,15,DIM);
        text(app.editor,1030,700,15,DIM);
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
                active=h;start=y;
                if(h.id>=0){
                    if(!app.ready()||m.cc(h.id)<0){active=null;break;}
                    base=m.get(h.id);
                    if(base<0&&!h.fader){
                        active=null;
                        app.notice("Sin dato · mueve el encoder físico o usa el editor CC");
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
            if(h.fader||Math.abs(y-start)>2)m.set(h.id,Math.max(0,Math.min(127,v)));
        }
        if(action==MotionEvent.ACTION_UP){
            active=null;
            if(h.tap!=null&&h.box.contains(x,y))h.tap.run();
            invalidate();
        }
        return true;
    }
}
