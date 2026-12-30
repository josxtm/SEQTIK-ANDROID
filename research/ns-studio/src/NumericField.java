// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.widget.*;
import android.text.*;
import android.view.Gravity;
import java.util.function.IntFunction;
/** One bounded integer shared by a compact slider and exact input.
 * Invalid intermediate text does not change the slider or commit. */
final class NumericField {
 final int min,max;final SeekBar seek;final EditText input;final TextView label;
 boolean syncing; Runnable changed=()->{};
 NumericField(SeqDialog d,int min,int max,int value,IntFunction<String> display){
  this(d,min,max,value,display,false);
 }
 NumericField(SeqDialog d,int min,int max,int value,IntFunction<String> display,boolean compact){
  this.min=min;this.max=max;seek=d.seek(min,max,value);input=d.input(Integer.toString(value));input.setInputType(InputType.TYPE_CLASS_NUMBER|(min<0?InputType.TYPE_NUMBER_FLAG_SIGNED:0));input.setTextSize(15);input.setGravity(Gravity.CENTER);input.setContentDescription("Valor exacto "+min+" a "+max);
  label=d.text(display.apply(value),13,d.fg,true);
  LinearLayout row=new LinearLayout(d.getContext());row.setGravity(Gravity.CENTER_VERTICAL);row.addView(seek,new LinearLayout.LayoutParams(0,d.dp(44),1));row.addView(input,new LinearLayout.LayoutParams(d.dp(94),d.dp(44)));if(compact){row.addView(label,0,new LinearLayout.LayoutParams(d.dp(112),d.dp(48)));label.setGravity(Gravity.CENTER_VERTICAL);row.getChildAt(1).setLayoutParams(new LinearLayout.LayoutParams(0,d.dp(48),1));input.setLayoutParams(new LinearLayout.LayoutParams(d.dp(72),d.dp(48)));input.setPadding(d.dp(6),0,d.dp(6),0);d.add(row);}else{d.add(label);d.add(row);}
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean user){if(syncing)return;syncing=true;input.setText(""+(min+n));label.setText(display.apply(min+n));syncing=false;changed.run();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
  input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int a,int b,int c){}public void onTextChanged(CharSequence x,int a,int b,int c){}public void afterTextChanged(Editable e){if(syncing)return;try{int n=value();syncing=true;seek.setProgress(n-min);label.setText(display.apply(n));}catch(RuntimeException invalid){label.setText("Valor entre "+min+" y "+max);}finally{syncing=false;}changed.run();}});
 }
 void set(int n){Plan.req(n>=min&&n<=max,"Valor fuera de rango");input.setText(Integer.toString(n));}
 int value(){int n=Integer.parseInt(input.getText().toString());Plan.req(n>=min&&n<=max,"Valor fuera de rango");return n;}
}
