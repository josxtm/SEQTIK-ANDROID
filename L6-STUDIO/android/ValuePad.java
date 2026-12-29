package studio.l6;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import static studio.l6.Surface.*;

/** In-app keypad. All edits stay local until the user presses ENVIAR. */
final class ValuePad extends LinearLayout {
    private final Surface desk;
    private final int id,session,cc;
    private final TextView readout,send;
    private int value;
    private boolean replace=true;

    ValuePad(Surface u,int slot){
        super(u.app);
        desk=u;id=slot;session=u.app.session;cc=u.m.cc(slot);
        value=u.m.get(id);
        setBackgroundColor(0xf50c1119);
        setClickable(true);
        setOrientation(VERTICAL);
        LinearLayout title=row(1);
        cell(title,Studio.name(id)+"   /   CC"+cc,BLUE,null);
        cell(title,"VALOR MIDI   0 – 127",DIM,null);
        LinearLayout display=row(1.35f);
        cell(display,"− 1",TEXT,()->step(-1));
        readout=cell(display,"",GREEN,null);
        cell(display,"+ 1",TEXT,()->step(1));
        for(int r=0;r<3;r++){
            LinearLayout line=row(1);
            for(int j=1;j<=3;j++){
                int n=r*3+j;
                cell(line,""+n,TEXT,()->digit(n));
            }
        }
        LinearLayout last=row(1);
        cell(last,"REF · "+Studio.nominal(id),GOLD,()->{value=Studio.nominal(id);replace=true;refresh();});
        cell(last,"0",TEXT,()->digit(0));
        cell(last,"BORRAR",TEXT,()->{value=value<10?-1:value/10;replace=false;refresh();});
        LinearLayout actions=row(1.1f);
        cell(actions,"CANCELAR",TEXT,u::closePad);
        send=cell(actions,"ENVIAR",BG,()->{
            if(value>=0&&session==u.app.session&&cc==u.m.cc(id)&&u.app.ready()){
                u.m.set(id,value);
                u.invalidate();
            }
            u.closePad();
        });
        refresh();
    }
    private LinearLayout row(float weight){
        LinearLayout line=new LinearLayout(getContext());
        addView(line,new LayoutParams(-1,0,weight));
        return line;
    }
    private GradientDrawable face(int color){
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(12);d.setColor(color);
        return d;
    }
    private TextView cell(LinearLayout line,String s,int color,Runnable click){
        TextView v=new TextView(getContext());
        v.setText(s);v.setTextColor(color);v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        if(click!=null){
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed},face(EDGE));
            bg.addState(new int[0],face(color==BG?GREEN:KEY));
            v.setBackground(bg);
            v.setOnClickListener(view->click.run());
        }
        LayoutParams params=new LayoutParams(0,-1,1);
        params.setMargins(5,4,5,4);line.addView(v,params);
        return v;
    }
    protected void onMeasure(int width,int height){
        int w=MeasureSpec.getSize(width),h=MeasureSpec.getSize(height);
        int px=Math.max(w/12,(w-h)/2);
        setPadding(px,h/16,px,h/16);
        float size=Math.min((w-2*px)/22f,h/22f);
        for(int i=0;i<getChildCount();i++){
            LinearLayout line=(LinearLayout)getChildAt(i);
            for(int j=0;j<line.getChildCount();j++){
                TextView label=(TextView)line.getChildAt(j);
                label.setTextSize(0,size*(label==readout?1.8f:i==0?.79f:1));
            }
        }
        super.onMeasure(width,height);
    }
    private void digit(int n){
        int next=replace||value<0?n:value*10+n;
        if(next>127){desk.app.notice("Máximo 127");return;}
        value=next;replace=false;refresh();
    }
    private void step(int n){
        value=Math.max(0,Math.min(127,(value<0?Studio.dragStart(id):value)+n));
        replace=true;refresh();
    }
    private void refresh(){
        readout.setText(value<0?"—":""+value);
        send.setEnabled(value>=0);
        send.setAlpha(value<0?.35f:1f);
    }
}
