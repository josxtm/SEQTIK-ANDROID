// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;

/** Presentation of authoritative parameter bounds. No DSP invocation from UI. */
final class ParameterPanel {
 record Param(int index,String name,int min,int max,int value,boolean fx,String[] choices,String help){
  Param{req(index>=0&&index<16&&min<=max&&min<=value&&value<=max&&name!=null&&!name.isBlank(),"Metadato de parámetro inválido");}
 }
 static List<Param> dsp(int id,int[] values){
  var e=Dsp008Catalog.get(id);req(e!=null,"DSP inválido");ArrayList<Param> out=new ArrayList<>();
  for(int i=0;i<e.params().size();i++){
   var p=e.params().get(i);String[] choices=null;String help=p.name()+" · rango original "+p.min()+" a "+p.max();
   if(id==Dsp008Catalog.BASS*256&&i==8)help="Cantidad de saturación, independiente del tipo DrvTyp.";
   if(id==Dsp008Catalog.BASS*256&&i==9){choices=new String[]{"OFF","SOFT","RAT"};help="Tipo de saturación, independiente del nivel Drive.";}
   if(id==Dsp008Catalog.BASS*256&&i==5){choices=new String[]{"Saw","Sqr"};help="Selector de forma de onda original: Saw (diente de sierra), Sqr (cuadrada).";}
   out.add(new Param(i,p.name(),p.min(),p.max(),values[i],id==Dsp008Catalog.BASS*256&&(i==8||i==9),choices,help));
  }
  return out;
 }
 static List<Param> nativeLabels(String[] labels,boolean playing,int engine,java.util.function.IntUnaryOperator current){
  ArrayList<Param> out=new ArrayList<>();if(labels==null)return out;
  for(int i=0;i<labels.length;i++){
   if(labels[i]==null||playing&&!LiveParams.supports(engine,i))continue;
   try{String[] a=labels[i].split(",",4);if(a.length!=4)continue;int min=Integer.parseInt(a[0]),max=Integer.parseInt(a[1]),v=playing?current.applyAsInt(i):Integer.parseInt(a[2]);
    if(playing){min=Math.max(0,min);max=Math.min(127,max);}
    if(v<min||v>max)continue;
    out.add(new Param(i,a[3],min,max,v,i>=12,null,a[3]+" · rango original "+min+" a "+max+(i>=12?" · efectos según ruta original":"")));
   }catch(RuntimeException bad){/* metadata without usable range is not exposed */}
  }return out;
 }
 interface Apply{void set(Param p,int value)throws Exception;}
 static void menu(Studio s,String title,List<Param> params,int requested,Apply apply){
  if(requested>=0){for(Param p:params)if(p.index()==requested){detail(s,p,apply);return;}s.msg("Parámetro no disponible en este contexto");return;}
  SeqDialog d=new SeqDialog(s,title+" · Parámetros",true);d.floating("parameters");
  if(s.output!=null)d.paragraph("PLAY · valores solicitados al propietario DSP; se aplican en fronteras de bloque. Recursos indica rechazos.");
  if(params.isEmpty())d.paragraph("No hay parámetros originales disponibles en esta ruta.");
  for(boolean fx:new boolean[]{false,true}){
   var part=params.stream().filter(p->p.fx()==fx).toList();if(part.isEmpty())continue;
   d.label(fx?"EFECTOS":"SÍNTESIS");
   LinearLayout row=null;int columns=d.columns(3),index=0;
   for(Param p:part){
     if(index++%columns==0){row=new LinearLayout(s);d.add(row);}
     Apply next=(changed,value)->{apply.set(changed,value);List<Param> updated=params.stream().map(x->x.index()==changed.index()?new Param(x.index(),x.name(),x.min(),x.max(),value,x.fx(),x.choices(),x.help()):x).toList();menu(s,title,updated,-1,apply);};
     View tile=new DialTile(d,p,next);
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d.dp(100),1);lp.setMargins(d.dp(2),0,d.dp(2),0);row.addView(tile,lp);
   }
   if(row!=null&&index%columns!=0)for(int i=index%columns;i<columns;i++)row.addView(new View(s),new LinearLayout.LayoutParams(0,1,1));
  }
  d.showWindow();
 }
 /** Continuous parameters use one-finger relative preview and one commit.
  * Discrete controls and precise entry still use the authoritative detail. */
 static final class DialTile extends View {
  final SeqDialog d;final Param param;final Apply apply;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  int candidate,pointer=-1;float downY;boolean moved;long downAt;
  DialTile(SeqDialog d,Param p,Apply apply){super(d.getContext());this.d=d;this.param=p;this.apply=apply;candidate=p.value();setContentDescription(p.name()+" "+p.value()+" · "+p.help());}
  boolean discrete(){return param.choices()!=null||param.max()-param.min()<=3;}
  @Override protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),x=w/2,y=h*.44f,r=Math.min(d.dp(20),Math.min(w,h)*.24f);var t=d.s.appearance.current;
   paint.setStyle(Paint.Style.FILL);paint.setColor(t.color("card"));c.drawRoundRect(0,0,w,h,d.dp(t.radius()),d.dp(t.radius()),paint);paint.setColor(HybridTheme.hardwarePad(t));c.drawCircle(x,y,r-2,paint);d.s.screen.faces.dial(c,d.s.appearance.style,x,y,r,t.color("muted"));paint.setTypeface(Typeface.create(StyleFace.FONT[d.s.appearance.style],Typeface.BOLD));
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d.dp(3));paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(t.color("border"));c.drawArc(x-r,y-r,x+r,y+r,135,270,false,paint);
   float f=(candidate-param.min())/(float)Math.max(1,param.max()-param.min());paint.setColor(t.color("accent"));c.drawArc(x-r,y-r,x+r,y+r,135,270*f,false,paint);double angle=Math.toRadians(135+270*f);c.drawLine(x+(r-d.dp(8))*(float)Math.cos(angle),y+(r-d.dp(8))*(float)Math.sin(angle),x+(r-d.dp(3))*(float)Math.cos(angle),y+(r-d.dp(3))*(float)Math.sin(angle),paint);
   paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(d.dp(12));paint.setColor(t.color("text"));String value=param.choices()!=null&&candidate-param.min()<param.choices().length?param.choices()[candidate-param.min()]:Integer.toString(candidate);
   c.drawText(value,x,y+d.dp(4),paint);paint.setTextSize(d.dp(12));c.drawText(param.name()+(discrete()?" ▾":""),x,h-d.dp(12),paint);
  }
  void detail(){d.s.safe(()->d.s.dock.navigate(d.panelKey,()->ParameterPanel.detail(d.s,param,apply)));}
  @Override public boolean onTouchEvent(MotionEvent e){
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_DOWN->{pointer=e.getPointerId(0);downY=e.getY();downAt=e.getEventTime();candidate=param.value();moved=false;getParent().requestDisallowInterceptTouchEvent(true);return true;}
    case MotionEvent.ACTION_MOVE->{int i=e.findPointerIndex(pointer);if(i>=0&&!discrete()){float delta=downY-e.getY(i);if(Math.abs(delta)>d.dp(4))moved=true;if(moved){candidate=Edit.clamp(param.value()+Math.round(delta*(param.max()-param.min())/d.dp(140)),param.min(),param.max());invalidate();}}return true;}
    case MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{pointer=-1;candidate=param.value();invalidate();getParent().requestDisallowInterceptTouchEvent(false);return true;}
    case MotionEvent.ACTION_UP->{if(pointer<0)return true;pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);
     if(moved&&!discrete()&&candidate!=param.value())d.s.safe(()->apply.set(param,candidate));else performClick();return true;}
   }return true;
  }
  @Override public boolean performClick(){super.performClick();detail();return true;}
 }
 static void detail(Studio s,Param p,Apply apply){
  SeqDialog d=new SeqDialog(s,p.name(),true);d.floating("parameter");d.paragraph(p.help());
  if(p.choices()!=null&&p.choices().length==p.max()-p.min()+1){
    Spinner choices=new Spinner(d.getContext());choices.setAdapter(new ArrayAdapter<>(d.getContext(),android.R.layout.simple_spinner_dropdown_item,p.choices()));choices.setSelection(p.value()-p.min());d.add(choices);d.footer("Aplicar",()->apply.set(p,p.min()+choices.getSelectedItemPosition()));
  }else if(p.max()-p.min()<=3){
    Spinner choices=new Spinner(d.getContext());List<String> names=new ArrayList<>();for(int i=p.min();i<=p.max();i++)names.add(""+i);choices.setAdapter(new ArrayAdapter<>(d.getContext(),android.R.layout.simple_spinner_dropdown_item,names));choices.setSelection(p.value()-p.min());d.add(choices);d.footer("Aplicar",()->apply.set(p,p.min()+choices.getSelectedItemPosition()));
  }else{
    NumericField field=new NumericField(d,p.min(),p.max(),p.value(),n->p.name()+" · "+n);
    View knob=new View(d.getContext()){
     final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);float y,start;boolean active;
     @Override protected void onDraw(Canvas c){float x=getWidth()/2f,cy=getHeight()/2f,r=Math.min(x,cy)*.72f;
      paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d.dp(5));paint.setStrokeCap(Paint.Cap.ROUND);paint.setColor(d.edge);c.drawArc(x-r,cy-r,x+r,cy+r,135,270,false,paint);
      float f=field.seek.getProgress()/(float)Math.max(1,p.max()-p.min());paint.setColor(d.accent);c.drawArc(x-r,cy-r,x+r,cy+r,135,270*f,false,paint);}
     @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){
      case MotionEvent.ACTION_DOWN-> {active=true;y=e.getY();start=field.seek.getProgress();getParent().requestDisallowInterceptTouchEvent(true);}
      case MotionEvent.ACTION_MOVE-> {if(active){field.seek.setProgress(Edit.clamp(Math.round(start+(y-e.getY())*(p.max()-p.min())/d.dp(160)),0,p.max()-p.min()));invalidate();}}
      case MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{if(active)field.seek.setProgress(Math.round(start));active=false;getParent().requestDisallowInterceptTouchEvent(false);invalidate();}
      case MotionEvent.ACTION_UP->{active=false;getParent().requestDisallowInterceptTouchEvent(false);}
     }return true;}
    };
    knob.setContentDescription("Potenciómetro "+p.name()+" · arrastra verticalmente");d.body.addView(knob,new LinearLayout.LayoutParams(-1,d.dp(88)));field.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(!field.syncing){field.syncing=true;field.input.setText(""+(p.min()+n));field.label.setText(p.name()+" · "+(p.min()+n));field.syncing=false;}knob.invalidate();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
    d.footer("Aplicar",()->apply.set(p,field.value()));
  }d.showWindow();
 }
}
