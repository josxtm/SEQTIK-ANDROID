// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;
import java.util.function.IntConsumer;
/** Common local HSV color control: touch ring for hue, touch square for S/V.
 * It edits a draft; only Aplicar commits. No color sliders. */
final class HybridColorPicker {
 static void show(Studio s,String title,int initial,IntConsumer apply){show(s,title,initial,apply,c->{},()->{});}
 static void show(Studio s,String title,int initial,IntConsumer apply,IntConsumer preview,Runnable cancel){
  SeqDialog d=new SeqDialog(s,title,true);d.floating("color-wheel");
  LinearLayout fields=new LinearLayout(s);EditText hex=d.input(SmartTheme.hex(initial));hex.setSelectAllOnFocus(true);
  TextView sample=d.text("●",26,initial,true);d.tones.remove(sample);sample.setGravity(Gravity.CENTER);
  fields.addView(sample,new LinearLayout.LayoutParams(d.dp(48),d.dp(48)));fields.addView(hex,new LinearLayout.LayoutParams(0,d.dp(48),1));d.add(fields);
  final boolean[] syncing={false},accepted={false};
  d.setOnDismissListener(dialog->{if(!accepted[0])cancel.run();});
  Wheel wheel=new Wheel(s,initial,c->{syncing[0]=true;hex.setText(SmartTheme.hex(c));sample.setTextColor(c);syncing[0]=false;preview.accept(c);});
  LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,d.dp(220));d.body.addView(wheel,size);
  hex.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence t,int a,int b,int c){}public void onTextChanged(CharSequence t,int a,int b,int c){if(!syncing[0])try{int x=SmartTheme.parse(t.toString());wheel.set(x);sample.setTextColor(x);preview.accept(x);}catch(IllegalArgumentException ignored){}}public void afterTextChanged(Editable e){}});
  d.label("Acentos rápidos");
  LinearLayout row=new LinearLayout(s);
  for(int i=0;i<HybridTheme.ACCENTS.length;i++){int color=HybridTheme.ACCENTS[i];TextView chip=d.text("●",22,color,true);d.tones.remove(chip);chip.setGravity(Gravity.CENTER);chip.setContentDescription(HybridTheme.ACCENT_NAMES[i]+" "+SmartTheme.hex(color));chip.setOnClickListener(v->hex.setText(SmartTheme.hex(color)));row.addView(chip,new LinearLayout.LayoutParams(0,d.dp(48),1));}d.add(row);
  var prefs=s.getSharedPreferences("hybrid-colors",0);
  String recent=prefs.getString("recent","");String fav=prefs.getString("favorites","");
  for(String raw:new String[]{fav,recent})if(!raw.isBlank()){
   d.label(raw.equals(fav)?"Favoritos":"Recientes");LinearLayout colors=new LinearLayout(s);
   for(String code:raw.split(","))try{int c=SmartTheme.parse(code);TextView chip=d.text("●",22,c,true);d.tones.remove(chip);chip.setGravity(Gravity.CENTER);chip.setContentDescription(code);chip.setOnClickListener(v->hex.setText(code));colors.addView(chip,new LinearLayout.LayoutParams(0,d.dp(48),1));}catch(Exception ignored){}
   d.add(colors);
  }
  TextView rgb=d.button("RGB · entrada exacta",false);rgb.setOnClickListener(v->{SeqDialog sub=new SeqDialog(s,"RGB · 0–255");int value;try{value=SmartTheme.parse(hex.getText().toString());}catch(Exception ex){value=initial;}EditText red=sub.input(""+Color.red(value)),green=sub.input(""+Color.green(value)),blue=sub.input(""+Color.blue(value));sub.label("R");sub.add(red);sub.label("G");sub.add(green);sub.label("B");sub.add(blue);sub.footer("Aplicar",()->{int rr=Integer.parseInt(red.getText().toString()),gg=Integer.parseInt(green.getText().toString()),bb=Integer.parseInt(blue.getText().toString());SmartTheme.require(rr>=0&&rr<=255&&gg>=0&&gg<=255&&bb>=0&&bb<=255,"RGB 0–255");hex.setText(SmartTheme.hex(Color.rgb(rr,gg,bb)));});sub.showWindow();});d.add(rgb);
  TextView favorite=d.button("☆  Favorito",false);favorite.setOnClickListener(v->s.safe(()->{int color=SmartTheme.parse(hex.getText().toString());prefs.edit().putString("favorites",updated(prefs.getString("favorites",""),color)).apply();s.msg("Color favorito guardado");}));d.add(favorite);
  d.footer("Aplicar",()->{int color=SmartTheme.parse(hex.getText().toString());apply.accept(color);accepted[0]=true;prefs.edit().putString("recent",updated(prefs.getString("recent",""),color)).apply();d.dismiss();});d.showWindow();
 }
 static String updated(String current,int color){LinkedHashSet<String> a=new LinkedHashSet<>();a.add(SmartTheme.hex(color));for(String x:current.split(","))if(x.matches("#[0-9A-Fa-f]{6}")&&a.size()<8)a.add(x.toUpperCase(Locale.ROOT));return String.join(",",a);}
 static final class Wheel extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float[] hsv=new float[3];final IntConsumer changed;final Studio s;
  float cx,cy,r,half;int part,pointer=-1,original;
  Wheel(Studio s,int value,IntConsumer changed){super(s);this.s=s;this.changed=changed;set(value);setContentDescription("Rueda de color: anillo matiz, interior saturación y brillo");}
  void set(int color){Color.colorToHSV(color,hsv);invalidate();}
  int value(){return HybridTheme.hsv(hsv[0],hsv[1],hsv[2]);}
  @Override protected void onDraw(Canvas c){
   cx=getWidth()/2f;cy=getHeight()/2f;r=Math.max(1,Math.min(cx,cy)*.84f);half=r*.48f;
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(r*.20f);p.setShader(new SweepGradient(cx,cy,new int[]{Color.RED,Color.YELLOW,Color.GREEN,Color.CYAN,Color.BLUE,Color.MAGENTA,Color.RED},null));c.drawCircle(cx,cy,r,p);p.setShader(null);
   p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(cx-half,cy,cx+half,cy,Color.WHITE,HybridTheme.hsv(hsv[0],1,1),Shader.TileMode.CLAMP));c.drawRect(cx-half,cy-half,cx+half,cy+half,p);
   p.setShader(new LinearGradient(cx,cy-half,cx,cy+half,0x00000000,Color.BLACK,Shader.TileMode.CLAMP));c.drawRect(cx-half,cy-half,cx+half,cy+half,p);p.setShader(null);
   double h=Math.toRadians(hsv[0]);marker(c,cx+r*(float)Math.cos(h),cy+r*(float)Math.sin(h));marker(c,cx-half+2*half*hsv[1],cy-half+2*half*(1-hsv[2]));
  }
  void marker(Canvas c,float x,float y){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);p.setColor(Color.BLACK);c.drawCircle(x,y,7,p);p.setStrokeWidth(2);p.setColor(Color.WHITE);c.drawCircle(x,y,7,p);}
  void change(float x,float y){if(part==1)hsv[0]=HybridTheme.hue(x-cx,y-cy);else{hsv[1]=HybridTheme.clamp((x-cx+half)/(2*half));hsv[2]=1-HybridTheme.clamp((y-cy+half)/(2*half));}changed.accept(value());invalidate();}
  @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN){float x=e.getX(),y=e.getY();double dist=Math.hypot(x-cx,y-cy);part=Math.abs(x-cx)<=half&&Math.abs(y-cy)<=half?2:dist>=r*.8&&dist<=r*1.2?1:0;if(part==0)return false;pointer=e.getPointerId(0);original=value();getParent().requestDisallowInterceptTouchEvent(true);change(x,y);return true;}
   if(pointer<0)return false;if(a==MotionEvent.ACTION_CANCEL||a==MotionEvent.ACTION_POINTER_DOWN){set(original);changed.accept(original);pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);return true;}int i=e.findPointerIndex(pointer);if(i>=0&&(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP))change(e.getX(i),e.getY(i));if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_POINTER_UP){pointer=-1;getParent().requestDisallowInterceptTouchEvent(false);performClick();}return true;
  }
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
