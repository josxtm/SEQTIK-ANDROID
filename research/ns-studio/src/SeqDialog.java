// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Internal SEQTIK windows, using real Android widgets (keyboard, sliders,
 * scrolling, focus and Back) but our own layout, colors and action cards. */
final class SeqDialog extends Dialog {
    final Studio s;
    final int surface,card,fg,muted,edge,accent,activeBg;
    final LinearLayout panel,body;
    final TextView heading;
    final TextView close;
    // Stable menu action order for virtual control validation.
    final ArrayList<View> choices=new ArrayList<>();
    View accept;
    SeqDialog(Studio s,String title){
        super(s.dialogContext());this.s=s;
        surface=s.light?0xfff8f8fa:0xff101116;card=s.light?0xffffffff:0xff1a1b22;
        fg=s.light?0xff191b20:0xfff4f4f7;muted=s.light?0xff4b505b:0xffb8bac5;
        edge=s.light?0xffc7c9d0:0xff41434f;accent=s.light?0xffb94900:0xffbcff00;
        activeBg=s.light?0xffffe8d0:0xff283a0e;
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        panel=new LinearLayout(getContext());panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(fill(surface,20,edge));panel.setPadding(dp(20),dp(14),dp(20),dp(18));
        LinearLayout header=new LinearLayout(getContext());header.setGravity(Gravity.CENTER_VERTICAL);
        heading=text(title,22,fg,true);heading.setMaxLines(2);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        close=button("×",false);close.setTextSize(25);close.setContentDescription("Cerrar ventana");
        close.setOnClickListener(v->dismiss());header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        panel.addView(header,new LinearLayout.LayoutParams(-1,-2));
        View rule=new View(getContext());rule.setBackgroundColor(accent);
        LinearLayout.LayoutParams rl=new LinearLayout.LayoutParams(-1,dp(2));rl.topMargin=dp(8);rl.bottomMargin=dp(10);panel.addView(rule,rl);
        ScrollView scroll=new ScrollView(getContext()){
            @Override protected void onMeasure(int w,int h){
                int cap=Math.min(getResources().getDisplayMetrics().heightPixels*72/100,dp(540));
                int mode=View.MeasureSpec.getMode(h),size=View.MeasureSpec.getSize(h);
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(mode==View.MeasureSpec.UNSPECIFIED?cap:Math.min(size,cap),View.MeasureSpec.AT_MOST));
            }
        };
        scroll.setFillViewport(false);scroll.setClipToPadding(false);
        body=new LinearLayout(getContext());body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        setContentView(panel);setCanceledOnTouchOutside(true);
        if(getWindow()!=null){
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            getWindow().setDimAmount(.58f);
            getWindow().setGravity(Gravity.CENTER);
        }
        setOnDismissListener(d->{if(s.screen!=null){s.screen.invalidate();s.screen.post(()->s.screen.requestFocus());}});
    }
    int dp(float v){return Math.max(1,Math.round(v*getContext().getResources().getDisplayMetrics().density));}
    GradientDrawable fill(int color,int radius,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));
        if(border!=0)g.setStroke(dp(1),border);return g;
    }
    Drawable pressable(boolean selected){
        return new RippleDrawable(ColorStateList.valueOf(s.light?0x22b94900:0x30bcff00),fill(selected?activeBg:card,12,selected?accent:edge),null);
    }
    TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    TextView button(String title,boolean selected){
        TextView t=text(title,16,selected?accent:fg,true);t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));t.setPadding(dp(10),dp(6),dp(10),dp(6));
        t.setBackground(pressable(selected));t.setFocusable(true);t.setClickable(true);return t;
    }
    void label(String title){
        TextView t=text(title,13,accent,true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(10);p.bottomMargin=dp(7);body.addView(t,p);
    }
    void paragraph(String message){
        TextView t=text(message,16,fg,false);t.setLineSpacing(dp(2),1.05f);
        t.setPadding(dp(4),dp(5),dp(4),dp(8));body.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(5);p.bottomMargin=dp(6);body.addView(v,p);}
    void footer(String positive,Studio.Action action){
        LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        TextView cancel=button("Cancelar",false);cancel.setOnClickListener(v->dismiss());row.addView(cancel,new LinearLayout.LayoutParams(dp(120),-2));
        TextView ok=button(positive,true);accept=ok;ok.setOnClickListener(v->{dismiss();s.safe(action);});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(124),-2);p.leftMargin=dp(9);row.addView(ok,p);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);panel.addView(row,rp);
    }
    int columns(int preferred){return Math.max(1,Math.min(preferred,(int)(getContext().getResources().getDisplayMetrics().widthPixels/getContext().getResources().getDisplayMetrics().density/245f)));}
    record Card(String title,String detail,String icon,Plan.Track track,int trackIndex,boolean selected,Studio.Action action){}
    static Card card(String title,String icon,Studio.Action a){return new Card(title,"",icon,null,-1,false,a);}
    static Card caption(String title,String detail,String icon,boolean selected,Studio.Action a){return new Card(title,detail,icon,null,-1,selected,a);}
    void grid(List<Card> cards,int wanted){
        int columns=columns(wanted);
        for(int i=0;i<cards.size();){
            LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.CENTER_VERTICAL);
            for(int j=0;j<columns;j++){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(4),dp(4),dp(4),dp(4));
                if(i>=cards.size()){row.addView(new View(getContext()),p);continue;}
                Card data=cards.get(i++);LinearLayout tile=new LinearLayout(getContext());tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setOrientation(LinearLayout.HORIZONTAL);tile.setMinimumHeight(dp(64));tile.setPadding(dp(10),dp(9),dp(10),dp(9));
                tile.setBackground(pressable(data.selected));tile.setClickable(true);tile.setFocusable(true);
                if(data.track!=null||!data.icon.isEmpty()){
                    Icon icon=new Icon(data);tile.addView(icon,new LinearLayout.LayoutParams(dp(37),dp(40)));
                }
                LinearLayout labels=new LinearLayout(getContext());labels.setOrientation(LinearLayout.VERTICAL);
                TextView name=text(data.title,16,data.selected?accent:fg,true);name.setMaxLines(2);labels.addView(name,new LinearLayout.LayoutParams(-1,-2));
                if(!data.detail.isEmpty()){TextView info=text(data.detail,13,muted,false);info.setMaxLines(2);labels.addView(info,new LinearLayout.LayoutParams(-1,-2));}
                tile.addView(labels,new LinearLayout.LayoutParams(0,-2,1));tile.setSelected(data.selected);
                tile.setContentDescription(data.title+(data.detail.isEmpty()?"":", "+data.detail)+(data.selected?", seleccionado":""));
                tile.setOnClickListener(v->{dismiss();s.safe(data.action);});choices.add(tile);row.addView(tile,p);
            }
            body.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
    }
    void selection(String[] names,java.util.function.IntConsumer action){
        ArrayList<Card> cards=new ArrayList<>();for(int i=0;i<names.length;i++){int n=i;cards.add(card(names[i],"",()->action.accept(n)));}
        grid(cards,names.length>4?3:2);
    }
    final class Icon extends View{
        final Card data;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Card d){super(SeqDialog.this.getContext());data=d;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(dp(1.5f),dp(1.5f));
            int color=data.track==null?accent:s.screen.trackColor(data.trackIndex);
            if(data.track!=null)InstrumentIcon.draw(c,p,data.track,0,0,color);
            else {
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(color);
                switch(data.icon){
                    case "new"->{c.drawRoundRect(-9,-12,9,12,2,2,p);line(c,-5,0,5,0);line(c,0,-5,0,5);}
                    case "open"->{line(c,-11,8,-11,-7,-3,-7,0,-4,10,-4,10,8,-11,8);line(c,-11,8,-5,0,13,0,10,8);}
                    case "save"->{line(c,-10,-11,7,-11,10,-8,10,11,-10,11,-10,-11);c.drawRect(-5,-11,5,-4,p);c.drawRect(-6,2,6,11,p);}
                    case "prev"->line(c,4,-9,-5,0,4,9);
                    case "next"->line(c,-4,-9,5,0,-4,9);
                    case "theme"->{c.drawCircle(0,0,5,p);for(int k=0;k<8;k++){double a=k*Math.PI/4;line(c,7*(float)Math.cos(a),7*(float)Math.sin(a),11*(float)Math.cos(a),11*(float)Math.sin(a));}}
                    case "resources","scope"->{c.drawRoundRect(-12,-9,12,9,2,2,p);line(c,-10,3,-6,3,-2,-6,1,6,5,-3,10,-3);}
                    case "help"->{c.drawCircle(0,0,11,p);c.drawArc(-4,-7,4,1,180,270,false,p);line(c,0,1,0,4);c.drawPoint(0,7,p);}
                    case "cut"->{line(c,-5,5,10,-10);line(c,5,5,-10,-10);c.drawCircle(-7,7,3,p);c.drawCircle(7,7,3,p);}
                    case "copy"->{c.drawRect(-11,-6,2,11,p);line(c,-5,-9,-5,-11,11,-11,11,6,5,6);}
                    case "settings","params"->{for(int k=-1;k<=1;k++){int x=k*7;line(c,x,-11,x,11);c.drawCircle(x,k*4,2,p);}}
                    case "tracks"->{for(int k=-1;k<=1;k++)line(c,-10,k*7,10,k*7);}
                    case "pcm"->{c.drawRoundRect(-11,-10,11,10,3,3,p);line(c,-8,0,-5,0,-3,-7,0,7,3,-3,6,2,8,2);}
                    case "edit"->{line(c,-10,9,-7,0,7,-11,11,-7,-2,7,-10,9);}
                    case "FM6"->{c.drawCircle(-6,0,5,p);c.drawCircle(4,0,7,p);}
                    case "PHASE"->{c.drawCircle(0,0,10,p);line(c,0,0,8,-5);}
                    case "LOFI"->line(c,-11,6,-11,-6,-5,-6,-5,1,1,1,1,-2,6,-2,6,6,11,6);
                    case "VOICE"->{c.drawRoundRect(-4,-11,4,3,4,4,p);c.drawArc(-8,-8,8,7,0,180,false,p);line(c,0,7,0,12);}
                    case "TRIO"->{for(int i=-1;i<=1;i++)line(c,i*7,-10,i*7,10);}
                    case "WHEEL"->{c.drawCircle(0,0,10,p);c.drawCircle(0,0,3,p);line(c,0,-10,0,-3);line(c,0,3,0,10);}
                    case "PHYS"->{line(c,-11,0,11,0);c.drawCircle(-6,0,3,p);c.drawCircle(6,0,3,p);line(c,-10,-8,-2,8);}
                    case "NOISE"->line(c,-11,1,-8,-7,-5,6,-2,-4,1,8,4,-8,7,4,11,-1);
                    case "DRUM"->{c.drawOval(-11,-10,11,-2,p);line(c,-11,-6,-11,7,11,7,11,-6);line(c,-8,1,-4,7,0,1,4,7,8,1);}
                    default->line(c,-11,7,-11,-7,0,7,0,-7,11,7,11,-7);
                }
            }
            c.restore();
        }
        void line(Canvas c,float...xy){for(int i=2;i<xy.length;i+=2)c.drawLine(xy[i-2],xy[i-1],xy[i],xy[i+1],p);}
    }
    void showWindow(){
        show();if(getWindow()!=null){
            var m=getContext().getResources().getDisplayMetrics();
            getWindow().setLayout(Math.min(m.widthPixels-dp(24),dp(900)),-2);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
    }
    void closeButton(){TextView t=button("Cerrar",true);accept=t;t.setOnClickListener(v->dismiss());add(t);}
    SeekBar seek(int min,int max,int value){
        SeekBar seek=new SeekBar(getContext());seek.setMax(max-min);seek.setProgress(value-min);
        seek.setProgressTintList(ColorStateList.valueOf(accent));seek.setThumbTintList(ColorStateList.valueOf(accent));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(edge));seek.setPadding(dp(12),dp(12),dp(12),dp(12));return seek;
    }
    EditText input(String initial){
        EditText text=new EditText(getContext());text.setSingleLine();text.setTextColor(fg);text.setHintTextColor(muted);
        text.setTextSize(18);text.setPadding(dp(12),dp(10),dp(12),dp(10));text.setBackground(fill(card,9,accent));
        text.setText(initial);text.selectAll();return text;
    }
    void toggle(String title,boolean checked,java.util.function.Consumer<Boolean> action){
        Switch control=new Switch(getContext());control.setText(title);control.setTextColor(fg);control.setTextSize(16);control.setChecked(checked);control.setMinHeight(dp(54));
        control.setPadding(dp(10),dp(2),dp(10),dp(2));control.setBackground(fill(card,10,edge));
        int[][] states={{android.R.attr.state_checked},{}};control.setThumbTintList(new ColorStateList(states,new int[]{accent,muted}));
        control.setTrackTintList(new ColorStateList(states,new int[]{activeBg,edge}));
        control.setOnCheckedChangeListener((b,on)->s.safe(()->action.accept(on)));choices.add(control);add(control);
    }
    void theme(){
        LinearLayout row=new LinearLayout(getContext());for(boolean light:new boolean[]{false,true}){
            TextView t=button(light?"☀ Claro":"☾ Oscuro",s.light==light);
            t.setOnClickListener(v->{dismiss();s.light=light;s.screen.invalidate();s.screen.settings();});
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(4),dp(3),dp(4),dp(3));row.addView(t,p);
        }add(row);
    }
    static void message(Studio s,String title,String message){SeqDialog d=new SeqDialog(s,title);d.paragraph(message);d.closeButton();d.showWindow();}
    static void toast(Studio s,String message){
        // Foreground, non-modal notification: preserve the old behavior for
        // status/errors during editing or PLAY (no blocking confirmation).
        Toast t=new Toast(s);TextView text=new TextView(s);text.setText(message);text.setTextColor(s.light?0xff191b20:0xfff4f4f7);text.setTextSize(16);
        float dp=s.getResources().getDisplayMetrics().density;
        GradientDrawable bg=new GradientDrawable();bg.setColor(s.light?0xfffdfdfd:0xff17191e);bg.setStroke(Math.max(1,(int)dp),s.light?0xffb94900:0xffbcff00);bg.setCornerRadius(12*dp);
        text.setBackground(bg);text.setPadding((int)(18*dp),(int)(12*dp),(int)(18*dp),(int)(12*dp));text.setMaxWidth((int)(650*dp));text.setGravity(Gravity.CENTER);
        t.setView(text);t.setDuration(Toast.LENGTH_LONG);t.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,(int)(52*dp));t.show();
    }
}
