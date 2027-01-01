// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/** Internal SEQTIK windows, using real Android widgets (keyboard, sliders,
 * scrolling, focus and Back) but our own layout, colors and action cards. */
final class SeqDialog extends Dialog {
    final Studio s;
    int surface,card,fg,muted,edge,accent,activeBg;
    final IdentityHashMap<View,Boolean> tinted=new IdentityHashMap<>();
    final IdentityHashMap<TextView,String> tones=new IdentityHashMap<>();
    final IdentityHashMap<TextView,Integer> baseSizes=new IdentityHashMap<>();
    View accentRule;
    final LinearLayout panel,body;
    final ScrollView scroll;
    final boolean compact;
    final TextView heading;
    final TextView close;
    final LinearLayout header;
    String panelKey; boolean internal; android.content.DialogInterface.OnDismissListener floatingListener;
    // Stable menu action order for virtual control validation.
    final ArrayList<View> choices=new ArrayList<>();
    final ArrayList<LinearLayout> styleTiles=new ArrayList<>();
    View accept;
    SeqDialog(Studio s,String title){this(s,title,false);}
    SeqDialog(Studio s,String title,boolean compact){
        super(s.dialogContext());this.s=s;this.compact=compact;
        SmartTheme t=s.appearance.current;
        surface=t.color("surface");card=t.color("card");fg=t.color("text");muted=t.color("muted");edge=t.color("border");accent=t.color("accent");
        activeBg=t.tint(card,accent,.04f);
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        panel=new LinearLayout(getContext()){@Override public boolean dispatchTouchEvent(MotionEvent event){if(internal&&event.getActionMasked()==MotionEvent.ACTION_DOWN&&s.dock!=null){var e=s.dock.entries.get(panelKey);if(e!=null&&e.dialog==SeqDialog.this)s.dock.focus(e);}return super.dispatchTouchEvent(event);}};panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(fill(surface,20,edge));panel.setPadding(dp(8),dp(compact?3:6),dp(8),dp(compact?3:6));
        header=new LinearLayout(getContext());header.setGravity(Gravity.CENTER_VERTICAL);
        heading=text(title,compact?17:19,fg,true);heading.setMaxLines(2);
        header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        close=headerButton("×");close.setTextSize(23);close.setContentDescription("Cerrar ventana");
        close.setOnClickListener(v->dismiss());header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView back=headerButton("‹");back.setContentDescription("Atrás");back.setOnClickListener(v->{if(internal){var entry=s.dock.entries.get(panelKey);if(entry!=null)s.dock.back(entry);}else dismiss();});header.addView(back,0,new LinearLayout.LayoutParams(dp(48),dp(48)));
        panel.addView(header,new LinearLayout.LayoutParams(-1,-2));
        View rule=new View(getContext());accentRule=rule;rule.setBackgroundColor(edge);
        LinearLayout.LayoutParams rl=new LinearLayout.LayoutParams(-1,dp(1));rl.topMargin=dp(1);rl.bottomMargin=dp(2);panel.addView(rule,rl);
        scroll=new ScrollView(getContext()){
            @Override protected void onMeasure(int w,int h){
                // Use the actually laid-out application surface rather than
                // the AlertDialog context metrics. Preserve header, X and
                // system-bar space even when non-immersive or font scale grows.
                if(internal){super.onMeasure(w,h);return;}
                int height=surfaceHeight();
                int cap=compact?Math.max(dp(120),height-dp(105)):Math.min(height*72/100,dp(540));
                int mode=View.MeasureSpec.getMode(h),size=View.MeasureSpec.getSize(h);
                super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(mode==View.MeasureSpec.UNSPECIFIED?cap:Math.min(size,cap),View.MeasureSpec.AT_MOST));
            }
        };
        scroll.setFillViewport(false);scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(true);
        // A newly opened menu starts at its first row. Do not let a native
        // child focus or the initial narrow AlertDialog measure auto-scroll it.
        panel.setFocusableInTouchMode(true);
        body=new LinearLayout(getContext());body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));panel.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        setCanceledOnTouchOutside(true);
        if(getWindow()!=null){
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            getWindow().setDimAmount(.58f);
            getWindow().setGravity(Gravity.CENTER);
        }
        setOnDismissListener(d->{if(s.screen!=null){s.screen.invalidate();s.screen.post(()->s.screen.requestFocus());}});
    }
    int dp(float v){return Math.max(1,Math.round(v*getContext().getResources().getDisplayMetrics().density));}
    TextView headerButton(String title){TextView v=text(title,20,fg,true);v.setGravity(Gravity.CENTER);v.setBackground(null);v.setClickable(true);v.setFocusable(true);return v;}
    int surfaceWidth(){
        int width=s.screen==null?0:s.screen.getWidth();
        return width>0?width:s.getResources().getDisplayMetrics().widthPixels;
    }
    int surfaceHeight(){
        int height=s.screen==null?0:s.screen.getHeight();
        return height>0?height:s.getResources().getDisplayMetrics().heightPixels;
    }
    int windowWidth(){int preferred=panelKey!=null?HybridLayout.panelWidthDp(panelKey):(compact?650:600);return Math.max(dp(160),Math.min(surfaceWidth()-dp(24),dp(preferred)));}
    int measuredChrome(int inner){
        int total=panel.getPaddingTop()+panel.getPaddingBottom();
        for(int i=0;i<panel.getChildCount();i++){View v=panel.getChildAt(i);if(v==scroll||v==body||v.getVisibility()==View.GONE)continue;
            ViewGroup.LayoutParams lp=v.getLayoutParams();int w=lp.width>=0?Math.min(lp.width,inner):inner;
            v.measure(View.MeasureSpec.makeMeasureSpec(w,lp.width>=0||lp.width==-1?View.MeasureSpec.EXACTLY:View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(Math.max(0,lp.height),lp.height>=0?View.MeasureSpec.EXACTLY:View.MeasureSpec.UNSPECIFIED));
            total+=v.getMeasuredHeight();if(lp instanceof ViewGroup.MarginLayoutParams m)total+=m.topMargin+m.bottomMargin;
        }return total;
    }

    GradientDrawable fill(int color,int radius,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(color);int st=s.appearance.style;g.setCornerRadius(dp(java.util.Arrays.asList(HybridTheme.STYLES).contains(s.appearance.current.name())?StyleGeometry.of(st).dialogRadius():s.appearance.current.radius()));
        if(st==1||st==3||st==5||st==8){int ink=s.appearance.current.color("text");g.setColors(new int[]{HybridTheme.padBevel(color,ink,.05f,ink),color});g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);if(border==0)border=s.appearance.current.color("border");}
        if(st==6&&border==0)border=s.appearance.current.color("text");
        if(st==7)g.setCornerRadii(new float[]{dp(14),dp(14),0,0,dp(14),dp(14),0,0});
        if(border!=0)g.setStroke(dp(st==1||st==5?2:1),border);return g;
    }
    Drawable pressable(boolean selected){
        return new RippleDrawable(ColorStateList.valueOf(s.appearance.current.noticeColors().ripple()),fill(selected?activeBg:s.appearance.current.color("button"),12,selected?accent:Color.TRANSPARENT),null);
    }
    TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(getContext());t.setText(value);t.setTextSize(sp*s.appearance.current.textScale()/100f);baseSizes.put(t,sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.create(StyleFace.FONT[s.appearance.style],Typeface.BOLD));tones.put(t,color==accent?"accent":color==muted?"muted":"text");return t;
    }
    TextView button(String title,boolean selected){
        TextView t=text(title,16,selected?accent:fg,true);t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));t.setPadding(dp(7),dp(3),dp(7),dp(3));
        t.setBackground(pressable(selected));tinted.put(t,selected);t.setFocusable(true);t.setClickable(true);return t;
    }
    void label(String title){
        TextView t=text(title,13,accent,true);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(compact?3:6);p.bottomMargin=dp(2);body.addView(t,p);
    }
    void paragraph(String message){
        TextView t=text(message,16,fg,false);t.setLineSpacing(dp(2),1.05f);
        t.setPadding(dp(3),dp(2),dp(3),dp(4));body.addView(t,new LinearLayout.LayoutParams(-1,-2));
    }
    void help(String key){String message=SmartHelp.example(key);if(message.isBlank())return;
        TextView title=headerButton("ⓘ  Guía y ejemplo");title.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);title.setTextSize(13);title.setMinHeight(dp(34));title.setTextColor(accent);tones.put(title,"accent");
        TextView details=text(message,13,fg,false);details.setPadding(dp(6),dp(2),dp(6),dp(5));details.setVisibility(View.GONE);
        title.setOnClickListener(v->details.setVisibility(details.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));add(title);add(details);
    }
    void add(View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(compact?1:3);p.bottomMargin=dp(compact?1:3);body.addView(v,p);}
    void footer(String positive,Studio.Action action){
        LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        TextView cancel=button("Cancelar",false);cancel.setOnClickListener(v->dismiss());row.addView(cancel,new LinearLayout.LayoutParams(dp(108),-2));
        TextView ok=button(positive,true);accept=ok;ok.setOnClickListener(v->{if(!internal){dismiss();s.safe(action);}else s.safe(()->{s.dock.navigate(panelKey,()->checked(action));if(panelKey.equals("proposal")||panelKey.equals("parameter")){var entry=s.dock.entries.get(panelKey);if(entry!=null&&entry.parent!=null){var parent=s.dock.entries.get(entry.parent);if(parent!=null&&parent.minimized)s.dock.minimize(parent);}dismiss();}});});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(116),-2);p.leftMargin=dp(6);row.addView(ok,p);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(8);panel.addView(row,rp);
    }
    int columns(int preferred){
        // Base the number of columns on the actual window width, not the
        // physical screen width before the 900/1040dp window cap. Compact
        // main menu cards fit four columns on the horizontal reference tablet.
        int available=windowWidth()-dp(24);
        return Math.max(1,Math.min(preferred,available/dp("hybrid-styles".equals(panelKey)?178:compact?138:170)));
    }
    record Card(String title,String detail,String icon,Plan.Track track,int trackIndex,boolean selected,Studio.Action action){}
    static Card card(String title,String icon,Studio.Action a){return new Card(title,"",icon,null,-1,false,a);}
    static Card optional(String title,String icon,boolean enabled,String disabledReason,Studio.Action a){return new Card(title,enabled?"":disabledReason,icon,null,-1,false,enabled?a:null);}
    static Card caption(String title,String detail,String icon,boolean selected,Studio.Action a){return new Card(title,detail,icon,null,-1,selected,a);}
    LinearLayout tile(Card data){
        LinearLayout tile=new LinearLayout(getContext());tile.setGravity(Gravity.CENTER_VERTICAL);
        boolean vertical=s.appearance.style==4||s.appearance.style==8;tile.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);tile.setGravity(vertical?Gravity.CENTER:Gravity.CENTER_VERTICAL);tile.setMinimumHeight(dp(Math.max(48,(compact?48:50)*s.appearance.current.density()/100f)));
        tile.setPadding(dp(5),dp(2),dp(5),dp(2));
        boolean enabled=data.action!=null;
        tile.setBackground(enabled?pressable(data.selected):fill(card,12,edge));if(enabled)tinted.put(tile,data.selected);tile.setClickable(enabled);tile.setFocusable(enabled);tile.setEnabled(enabled);
        if(data.track!=null||!data.icon.isEmpty()){
            Icon icon=new Icon(data);
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(compact?20:26),dp(compact?20:26));
            if(vertical)ip.bottomMargin=dp(3);else ip.rightMargin=dp(6);tile.addView(icon,ip);
        }
        LinearLayout labels=new LinearLayout(getContext());labels.setOrientation(LinearLayout.VERTICAL);
        TextView name=text(data.title,compact?13:15,!enabled?muted:data.selected?accent:fg,true);
        // Keep text legible even with the owner's Android font scale; wrap
        // naturally rather than overlapping the accompanying icon or ellipsizing.
        labels.addView(name,new LinearLayout.LayoutParams(-1,-2));
        if(!data.detail.isEmpty()){TextView info=text(data.detail,compact?11:12,muted,false);labels.addView(info,new LinearLayout.LayoutParams(-1,-2));}
        if(vertical){name.setGravity(Gravity.CENTER);tile.addView(labels,new LinearLayout.LayoutParams(-1,-2));}else tile.addView(labels,new LinearLayout.LayoutParams(0,-2,1));tile.setSelected(data.selected);
        styleTiles.add(tile);tile.setContentDescription(data.title+(data.detail.isEmpty()?"":", "+data.detail)+(data.selected?", seleccionado":"")+(!enabled?", no disponible":""));
        if(enabled){tile.setOnClickListener(v->{if(!internal)dismiss();s.safe(()->{if(internal)s.dock.navigate(panelKey,()->checked(data.action));else checked(data.action);});});TextView help=text(SmartHelp.parameter(data.title,data.detail),12,muted,false);help.setVisibility(View.GONE);labels.addView(help,new LinearLayout.LayoutParams(-1,-2));tile.setOnLongClickListener(v->{help.setVisibility(help.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);return true;});}else tile.setAlpha(.65f);return tile;
    }
    void grid(List<Card> cards,int wanted){
        ArrayList<View> tiles=new ArrayList<>();for(Card c:cards){View tile=tile(c);choices.add(tile);tiles.add(tile);}
        // A floating selector may measure much narrower than the display.
        // Reflow before layout, including the first frame and IME resizing.
        class Cards extends LinearLayout {
            java.util.function.IntConsumer arrange;
            Cards(){super(SeqDialog.this.getContext());setOrientation(VERTICAL);}
            @Override protected void onMeasure(int w,int h){
                if("hybrid-styles".equals(panelKey)&&MeasureSpec.getMode(w)!=MeasureSpec.UNSPECIFIED)
                    arrange.accept(Math.max(1,Math.min(wanted,MeasureSpec.getSize(w)/dp(178*s.appearance.current.textScale()/100f))));
                super.onMeasure(w,h);
            }
        }
        Cards group=new Cards();
        final int[] shown={0};
        java.util.function.IntConsumer arrange=count->{
            if(count==shown[0])return;shown[0]=count;
            for(View t:tiles)if(t.getParent() instanceof ViewGroup parent)parent.removeView(t);
            group.removeAllViews();
            for(int i=0;i<tiles.size();){
                LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.CENTER_VERTICAL);
                for(int j=0;j<count;j++){
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));
                    row.addView(i<tiles.size()?tiles.get(i++):new View(getContext()),lp);
                }group.addView(row,new LinearLayout.LayoutParams(-1,-2));
            }
        };
        group.arrange=arrange;arrange.accept(columns(wanted));if(!"hybrid-styles".equals(panelKey))group.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int count=Math.max(1,Math.min(wanted,Math.max(1,r-l)/dp("hybrid-styles".equals(panelKey)?178:compact?138:170)));
            if(count!=shown[0])group.post(()->{if(group.getWidth()==r-l)arrange.accept(count);});
        });body.addView(group,new LinearLayout.LayoutParams(-1,-2));
    }
    void selection(String[] names,java.util.function.IntConsumer action){
        ArrayList<Card> cards=new ArrayList<>();for(int i=0;i<names.length;i++){int n=i;cards.add(card(names[i],"",()->{if(internal)dismiss();action.accept(n);}));}
        grid(cards,names.length>4?3:2);
    }
    final class Icon extends View{
        final Card data;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Icon(Card d){super(SeqDialog.this.getContext());data=d;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(Canvas c){
            c.save();c.translate(getWidth()/2f,getHeight()/2f);float iconScale=Math.min(getWidth(),getHeight())*.80f/26f;c.scale(iconScale,iconScale);
            int color=data.action==null?muted:data.track==null?accent:s.screen.trackColor(data.trackIndex);
            if(data.icon.startsWith("face")){
                int k=data.icon.charAt(4)-'0';SmartTheme swatch=StylePalettes.factory(k,100,100);
                s.screen.faces.face(c,k,-15,-13,15,13,swatch.color("surface"),swatch.color("text"),k==6);
                p.setColor(swatch.color("accent"));p.setStyle(Paint.Style.FILL);c.drawCircle(0,0,5,p);
            }else if(data.track!=null)InstrumentIcon.draw(c,p,data.track,0,0,color);
            else {
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(color);
                switch(data.icon){
                    case "new"->{c.drawRoundRect(-9,-12,9,12,2,2,p);line(c,-5,0,5,0);line(c,0,-5,0,5);}
                    case "open"->{line(c,-11,8,-11,-7,-3,-7,0,-4,10,-4,10,8,-11,8);line(c,-11,8,-5,0,13,0,10,8);}
                    case "save"->{line(c,-10,-11,7,-11,10,-8,10,11,-10,11,-10,-11);c.drawRect(-5,-11,5,-4,p);c.drawRect(-6,2,6,11,p);}
                    case "stop"->{c.drawRect(-9,-9,9,9,p);}
                    case "play"->line(c,-7,-10,10,0,-7,10,-7,-10);
                    case "pause"->{c.drawRect(-8,-10,-3,10,p);c.drawRect(3,-10,8,10,p);}
                    case "loop"->{line(c,-10,1,-10,-7,9,-7);line(c,5,-11,10,-7,5,-3);line(c,10,-1,10,7,-9,7);line(c,-5,3,-10,7,-5,11);}
                    case "erase"->{line(c,-11,-7,11,-7);line(c,-4,-7,-4,-11,4,-11,4,-7);line(c,-8,-7,-7,11,7,11,8,-7);line(c,-3,-3,-2,7);line(c,3,-3,2,7);}
                    case "mute"->{line(c,-11,-4,-6,-4,0,-10,0,10,-6,4,-11,4,-11,-4);line(c,4,-4,11,4);line(c,11,-4,4,4);}
                    case "solo"->{c.drawCircle(0,0,10,p);c.drawCircle(0,0,3,p);}
                    case "prev"->line(c,4,-9,-5,0,4,9);
                    case "next"->line(c,-4,-9,5,0,-4,9);
                    case "theme","sun"->{c.drawCircle(0,0,5,p);for(int k=0;k<8;k++){double a=k*Math.PI/4;line(c,7*(float)Math.cos(a),7*(float)Math.sin(a),11*(float)Math.cos(a),11*(float)Math.sin(a));}}
                    case "moon"->{Path moon=new Path();moon.moveTo(6,-10);moon.cubicTo(-9,-12,-15,4,-3,10);moon.cubicTo(2,13,9,10,11,5);moon.cubicTo(3,8,-3,1,1,-6);moon.cubicTo(2,-8,4,-9,6,-10);c.drawPath(moon,p);}
                    case "resources","scope"->{c.drawRoundRect(-12,-9,12,9,2,2,p);line(c,-10,3,-6,3,-2,-6,1,6,5,-3,10,-3);}
                    case "help"->{c.drawCircle(0,0,11,p);c.drawArc(-4,-7,4,1,180,270,false,p);line(c,0,1,0,4);c.drawPoint(0,7,p);}
                    case "cut"->{line(c,-5,5,10,-10);line(c,5,5,-10,-10);c.drawCircle(-7,7,3,p);c.drawCircle(7,7,3,p);}
                    case "copy"->{c.drawRect(-11,-6,2,11,p);line(c,-5,-9,-5,-11,11,-11,11,6,5,6);}
                    case "duplicate"->{c.drawRect(-11,-6,2,11,p);line(c,-5,-9,-5,-11,11,-11,11,-2);line(c,7,1,7,11);line(c,3,6,12,6);}
                    case "paste"->{line(c,-9,-8,-9,12,9,12,9,-8,5,-8,5,-12,-5,-12,-5,-8,-9,-8);line(c,-5,0,5,0);line(c,-5,5,5,5);}
                    case "settings","params"->{for(int k=-1;k<=1;k++){int x=k*7;line(c,x,-11,x,11);c.drawCircle(x,k*4,2,p);}}
                    case "tracks"->{for(int k=-1;k<=1;k++)line(c,-10,k*7,10,k*7);}
                    case "pad"->{for(int x=0;x<2;x++)for(int y=0;y<2;y++)c.drawRoundRect(-11+x*12,-11+y*12,-1+x*12,-1+y*12,2,2,p);}
                    case "padconfig"->{for(int y=-1;y<=1;y++){line(c,-11,y*7,11,y*7);c.drawCircle(y*4,y*7,2.4f,p);}}
                    case "import"->{c.drawRoundRect(-10,-2,10,11,2,2,p);line(c,0,-12,0,5);line(c,-5,0,0,5,5,0);}
                    case "export"->{c.drawRoundRect(-10,-2,10,11,2,2,p);line(c,0,3,0,-12);line(c,-5,-7,0,-12,5,-7);}
                    case "pcm"->{c.drawRoundRect(-11,-10,11,10,3,3,p);line(c,-8,0,-5,0,-3,-7,0,7,3,-3,6,2,8,2);}
                    case "edit"->{line(c,-10,9,-7,0,7,-11,11,-7,-2,7,-10,9);}
                    case "chord"->{for(int k=0;k<3;k++){c.drawOval(-11+k*7,4-k*5,-5+k*7,9-k*5,p);line(c,-5+k*7,6-k*5,-5+k*7,-7-k*2);}}
                    case "connect"->{line(c,-10,0,-3,0,-3,-5,4,-5,4,5,-3,5,-3,0);line(c,4,0,11,0);}
                    case "BASS303"->line(c,-11,7,-11,-7,-4,-7,-4,7,3,7,3,-7,11,7);
                    case "SLOOP"->{c.drawCircle(0,0,10,p);c.drawCircle(0,0,4,p);line(c,0,-10,5,-5);}
                    case "PROPHET"->{line(c,-11,7,-7,-7,-3,7,1,-7,5,7,9,-7);line(c,-11,11,11,11);}
                    case "CZ-1"->{c.drawArc(-11,-9,4,9,65,278,false,p);line(c,3,-8,11,-8,3,8,11,8);}
                    case "ANALOG"->line(c,-11,8,-3,-8,-3,8,5,-8,5,8,11,-5);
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
    SeqDialog floating(String key){panelKey=key;return this;}
    Plan openedProject;Plan.Track openedTrack;int openedLane,openedId;
    void checked(Studio.Action a)throws Exception{
        if(internal&&panelKey!=null&&panelKey.matches("automation.*|arranger.*|parameter.*|instrument|presets|catalog"))
          Plan.req(openedProject==s.project&&openedLane==s.lane&&openedTrack==s.track()&&(panelKey.matches("instrument|presets|catalog")||openedId==s.track().id),"Pista/proyecto cambiado: vuelve a abrir el panel");
        a.run();
    }
    @Override public void setOnDismissListener(android.content.DialogInterface.OnDismissListener l){floatingListener=l;super.setOnDismissListener(l);}
    @Override public boolean isShowing(){return internal?panel.getParent()!=null:super.isShowing();}
    @Override public void dismiss(){if(internal){s.dock.close(this);return;}super.dismiss();}
    void floatingClosed(){internal=false;if(floatingListener!=null)floatingListener.onDismiss(this);}
    void panelControls(PanelDock.Entry entry,PanelDock dock){
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1,0,1));heading.setSingleLine(true);heading.setTextSize(15);baseSizes.put(heading,15);
        if("performance-pad".equals(panelKey)){
            scroll.removeView(body);panel.removeView(scroll);panel.addView(body,2,new LinearLayout.LayoutParams(-1,0,1));
            panel.setBackground(fill(HybridTheme.hardwarePad(s.appearance.current),20,edge));heading.setTextColor(fg);
            View grip=new View(getContext());GradientDrawable gripBg=new GradientDrawable();gripBg.setColor(0xff767b85);gripBg.setCornerRadius(dp(3));grip.setBackground(gripBg);
            LinearLayout.LayoutParams gripSize=new LinearLayout.LayoutParams(dp(54),dp(4));gripSize.gravity=Gravity.CENTER_HORIZONTAL;gripSize.topMargin=dp(3);gripSize.bottomMargin=dp(3);panel.addView(grip,0,gripSize);grip.setContentDescription("Arrastra para mover panel");grip.setOnTouchListener(dock.new Drag(entry,false));
        }
        if("performance-pad".equals(panelKey)){
            heading.setTextSize(18);baseSizes.put(heading,18);FrameLayout settings=new FrameLayout(getContext());Icon icon=new Icon(card("Configurar pads","padconfig",()->{}));
            settings.addView(icon,new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));settings.setContentDescription("Configurar pads");settings.setOnClickListener(v->s.safe(()->dock.navigate(panelKey,s.pads::settings)));settings.setOnLongClickListener(v->{dock.options(entry);return true;});
            header.addView(settings,header.getChildCount()-1,new LinearLayout.LayoutParams(dp(48),dp(48)));
            TextView min=headerButton("⌄");min.setContentDescription("Minimizar Performance Pad");min.setOnClickListener(v->dock.minimize(entry));min.setOnLongClickListener(v->{dock.maximize(entry);return true;});header.addView(min,header.getChildCount()-1,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }
        else for(String name:new String[]{"−","⋯"}){TextView b=headerButton(name);b.setTextSize(17);b.setContentDescription(name.equals("?")?"Ayuda":name.equals("−")?"Minimizar":name.equals("↗")?"Ampliar/restaurar":"Opciones de panel");b.setOnClickListener(v->{if(name.equals("?"))s.notice("Ayuda · "+heading.getText(),SmartHelp.example(panelKey).isBlank()?"Arrastra la cabecera para mover. Atrás recupera el panel anterior. Mantén un control para ayuda.":SmartHelp.example(panelKey));else if(name.equals("−"))dock.minimize(entry);else if(name.equals("↗"))dock.maximize(entry);else dock.options(entry);});b.setOnLongClickListener(v->{if(name.equals("−"))dock.maximize(entry);else s.notice("Ayuda · "+heading.getText(),SmartHelp.example(panelKey).isBlank()?"Arrastra la cabecera para mover. Atrás recupera el panel anterior. Mantén un control para ayuda.":SmartHelp.example(panelKey));return true;});header.addView(b,header.getChildCount()-1,new LinearLayout.LayoutParams(dp(48),dp(48)));}
        if("performance-pad".equals(panelKey))for(int i=0;i<header.getChildCount();i++)if(header.getChildAt(i) instanceof TextView tv)tv.setTextColor(fg);
        LinearLayout corner=new LinearLayout(getContext());corner.setGravity(Gravity.RIGHT);TextView resize=headerButton("⌟");resize.setTextSize(17);resize.setContentDescription("Arrastra para redimensionar");resize.setOnTouchListener(dock.new Drag(entry,true));corner.addView(resize,new LinearLayout.LayoutParams(dp(44),dp(26)));panel.addView(corner,new LinearLayout.LayoutParams(-1,dp(26)));
    }
    void restyleTile(LinearLayout tile){
        boolean vertical=s.appearance.style==4||s.appearance.style==8;tile.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);tile.setGravity(vertical?Gravity.CENTER:Gravity.CENTER_VERTICAL);
        if(tile.getChildCount()>1){View icon=tile.getChildAt(0);LinearLayout.LayoutParams ip=(LinearLayout.LayoutParams)icon.getLayoutParams();ip.rightMargin=vertical?0:dp(6);ip.bottomMargin=vertical?dp(3):0;icon.setLayoutParams(ip);}
        View labels=tile.getChildAt(tile.getChildCount()-1);labels.setLayoutParams(vertical?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
        if(labels instanceof LinearLayout l&&l.getChildCount()>0&&l.getChildAt(0) instanceof TextView tv)tv.setGravity(vertical?Gravity.CENTER:Gravity.LEFT);
    }
    void retheme(){for(LinearLayout tile:styleTiles)restyleTile(tile);
        SmartTheme t=s.appearance.current;surface=t.color("surface");card=t.color("card");fg=t.color("text");muted=t.color("muted");edge=t.color("border");accent=t.color("accent");activeBg=t.tint(card,accent,.04f);
        panel.setBackground("performance-pad".equals(panelKey)?fill(HybridTheme.hardwarePad(t),20,edge):fill(surface,20,edge));if("performance-pad".equals(panelKey))heading.setTextColor(fg);if(accentRule!=null)accentRule.setBackgroundColor(edge);
        for(var e:tinted.entrySet())e.getKey().setBackground(pressable(e.getValue()));
        for(var e:tones.entrySet())e.getKey().setTextColor(t.color(e.getValue()));
        for(var e:baseSizes.entrySet()){TextView v=e.getKey();v.setTextSize(e.getValue()*t.textScale()/100f);if(v.getTypeface()!=null&&v.getTypeface().isBold())v.setTypeface(Typeface.create(StyleFace.FONT[s.appearance.style],Typeface.BOLD));}
        if("performance-pad".equals(panelKey))for(int i=0;i<header.getChildCount();i++)if(header.getChildAt(i) instanceof TextView tv)tv.setTextColor(fg);
        panel.invalidate();
    }
    void showWindow(){
        if(panelKey!=null&&s.dock!=null){
            openedProject=s.project;openedLane=s.lane;openedTrack=s.track();openedId=s.track().id;internal=true;
            if(panel.getParent() instanceof android.view.ViewGroup g)g.removeView(panel);
            if(!s.dock.show(this)){floatingClosed();}return;
        }
        // Set final dimensions before the first layout as well as after
        // Dialog.show(); Android's themed window may otherwise remeasure.
        setContentView(panel);if(getWindow()!=null)getWindow().setLayout(windowWidth(),-2);
        show();if(getWindow()!=null){
            getWindow().setLayout(windowWidth(),-2);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        panel.requestFocus();scroll.scrollTo(0,0);
        scroll.post(()->{if(isShowing())scroll.scrollTo(0,0);});
    }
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
    Switch toggleControl(String title,boolean checked,java.util.function.Consumer<Boolean> action){
        Switch control=new Switch(getContext());control.setText(title);control.setTextColor(fg);control.setTextSize(16);control.setChecked(checked);control.setMinHeight(dp(54));
        control.setPadding(dp(10),dp(2),dp(10),dp(2));control.setBackground(fill(card,10,edge));
        int[][] states={{android.R.attr.state_checked},{}};control.setThumbTintList(new ColorStateList(states,new int[]{accent,muted}));
        control.setTrackTintList(new ColorStateList(states,new int[]{activeBg,edge}));
        control.setContentDescription(title);
        control.setOnCheckedChangeListener((b,on)->s.safe(()->action.accept(on)));choices.add(control);return control;
    }
    void toggle(String title,boolean checked,java.util.function.Consumer<Boolean> action){add(toggleControl(title,checked,action));}
    void paired(View left,View right){
        if(columns(2)<2){add(left);add(right);return;}
        LinearLayout row=new LinearLayout(getContext());row.setGravity(Gravity.CENTER_VERTICAL);
        for(View control:new View[]{left,right}){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(control,p);}
        body.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    void theme(){
        // Both segments use the same vector icon/layout as menu cards;
        // selected segment is a visual and accessibility state.
        Card dark=caption("Oscuro","","moon",!s.light,()->{s.setLight(false);s.screen.settings();});
        Card light=caption("Claro","","sun",s.light,()->{s.setLight(true);s.screen.settings();});
        paired(tile(dark),tile(light));
    }
    static void message(Studio s,String title,String message){SeqDialog d=new SeqDialog(s,title);d.paragraph(message);d.showWindow();}
    static void toast(Studio s,String message){
        // Foreground, non-modal notification: preserve the old behavior for
        // status/errors during editing or PLAY (no blocking confirmation).
        if(s.isFinishing()||s.isDestroyed())return;
        if(s.currentToast!=null)s.currentToast.cancel();
        SmartTheme theme=s.appearance.current;SmartTheme.NoticeColors colors=theme.noticeColors();
        Toast t=new Toast(s);TextView text=new TextView(s);text.setText(message);text.setTextColor(colors.text());text.setTextSize(14*theme.textScale()/100f);
        float dp=s.getResources().getDisplayMetrics().density;
        GradientDrawable bg=new GradientDrawable();bg.setColor(colors.surface());bg.setStroke(Math.max(1,(int)dp),colors.border());bg.setCornerRadius(Math.max(4,theme.radius())*dp);
        text.setBackground(bg);text.setPadding((int)(12*dp),(int)(7*dp),(int)(12*dp),(int)(7*dp));text.setMaxWidth(Math.min((int)(540*dp),Math.max((int)(130*dp),s.getResources().getDisplayMetrics().widthPixels-(int)(24*dp))));text.setGravity(Gravity.CENTER);
        // Keep the grid free: short, replaceable notification near the
        // transport. Theme colors are current, not light/dark approximations.
        t.setView(text);t.setDuration(Toast.LENGTH_SHORT);t.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,(int)(6*dp));s.currentToast=t;t.show();
    }
}
