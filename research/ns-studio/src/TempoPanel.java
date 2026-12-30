// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
/** Tempo is a local draft; no changes during transport or from stale project. */
final class TempoPanel {
 static int bounded(int v){return Math.max(30,Math.min(300,v));}
 static int parse(String value){Plan.req(value!=null&&value.matches("[0-9]{2,3}"),"BPM entero de 30 a 300");int n=Integer.parseInt(value);Plan.req(n==bounded(n),"BPM de 30 a 300");return n;}
 static int drag(int start,float dy,float density){return bounded(start+Math.round(dy/Math.max(.5f,density)*.65f));}
 static void show(Studio s){
  s.idle();Plan snapshot=s.project;int old=snapshot.bpm;
  SeqDialog d=new SeqDialog(s,"TEMPO · BPM",true);d.floating("tempo");
  EditText input=d.input(""+old);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});input.setSelectAllOnFocus(true);input.setGravity(Gravity.CENTER);
  int[] draft={old};boolean[] syncing={false};
  class Dial extends View{
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);int pointer=-1,original;float down;
   Dial(){super(d.getContext());setContentDescription("Tempo · arrastra verticalmente con un dedo");}
   void propose(int n){draft[0]=bounded(n);syncing[0]=true;input.setText(""+draft[0]);syncing[0]=false;invalidate();}
   @Override protected void onDraw(Canvas c){
    float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(d.dp(43),Math.min(x,y)*.76f);SmartTheme t=s.appearance.current;
    p.setStyle(Paint.Style.FILL);p.setColor(HybridTheme.hardwarePad(t));c.drawCircle(x,y,r-3,p);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d.dp(4));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(t.color("border"));c.drawArc(x-r,y-r,x+r,y+r,135,270,false,p);
    p.setColor(t.color("accent"));float f=(draft[0]-30)/270f;c.drawArc(x-r,y-r,x+r,y+r,135,270*f,false,p);
    double a=Math.toRadians(135+270*f);p.setStrokeWidth(d.dp(3));c.drawLine(x+(r-14)*(float)Math.cos(a),y+(r-14)*(float)Math.sin(a),x+(r-5)*(float)Math.cos(a),y+(r-5)*(float)Math.sin(a),p);
    p.setStyle(Paint.Style.FILL);p.setColor(t.color("text"));p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.MONOSPACE);p.setTextSize(d.dp(22));c.drawText(""+draft[0],x,y+d.dp(5),p);
   }
   @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();
    if(a==MotionEvent.ACTION_DOWN){pointer=e.getPointerId(0);down=e.getY();original=draft[0];getParent().requestDisallowInterceptTouchEvent(true);return true;}
    if(a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){if(pointer>=0)propose(original);pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);return true;}
    int i=e.findPointerIndex(pointer);if(i>=0&&(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP))propose(drag(original,down-e.getY(i),getResources().getDisplayMetrics().density));
    if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);}return true;
   }
  }
  Dial dial=new Dial();d.body.addView(dial,new LinearLayout.LayoutParams(-1,d.dp(112)));
  input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence t,int a,int b,int c){}public void onTextChanged(CharSequence t,int a,int b,int c){if(!syncing[0])try{draft[0]=parse(t.toString());dial.invalidate();}catch(IllegalArgumentException ignored){}}public void afterTextChanged(Editable e){}});
  LinearLayout fields=new LinearLayout(s);TextView minus=d.button("−",false),plus=d.button("+",false);minus.setContentDescription("Restar un BPM");plus.setContentDescription("Sumar un BPM");
  fields.addView(minus,new LinearLayout.LayoutParams(d.dp(48),d.dp(48)));fields.addView(input,new LinearLayout.LayoutParams(0,d.dp(48),1));fields.addView(plus,new LinearLayout.LayoutParams(d.dp(48),d.dp(48)));
  minus.setOnClickListener(v->dial.propose(draft[0]-1));plus.setOnClickListener(v->dial.propose(draft[0]+1));d.add(fields);
  d.footer("Aplicar",()->{s.idle();Plan.req(s.project==snapshot&&snapshot.bpm==old,"Proyecto o tempo cambiado: vuelve a abrir Tempo");int next=parse(input.getText().toString());if(next!=old){s.remember();snapshot.bpm=next;}d.dismiss();});d.showWindow();
 }
}
