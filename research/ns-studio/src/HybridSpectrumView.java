// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.graphics.*;
import android.view.*;
final class HybridSpectrumView extends View {
 final Studio s;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 HybridSpectrumView(Studio s){super(s);this.s=s;setContentDescription("Espectro medido de salida común");}
 @Override protected void onDraw(Canvas c){
  if(!isShown())return;
  var t=s.appearance.current;float w=getWidth(),h=getHeight(),pad=Math.min(w,h)*.08f;
  c.drawColor(t.color("background"));p.setTextSize(13*s.getResources().getDisplayMetrics().scaledDensity);p.setColor(t.color("muted"));
  for(int i=0;i<4;i++){float x=pad+(w-2*pad)*i/3;c.drawLine(x,pad,x,h-2*pad,p);p.setTextAlign(i==3?Paint.Align.RIGHT:Paint.Align.LEFT);c.drawText(new String[]{"20 Hz","200 Hz","2 kHz","20 kHz"}[i],x,h-pad,p);}
  Output o=s.output;MeterTelemetry.Frame f=o==null?null:o.meterNow();
  if(f!=null){o.meter.update();p.setColor(t.color("accent"));p.setStrokeWidth(2);float[] bands=o.meter.bands;for(int i=1;i<bands.length;i++)c.drawLine(pad+(w-2*pad)*(i-1)/63,h-2*pad-bands[i-1]*(h-3*pad),pad+(w-2*pad)*i/63,h-2*pad-bands[i]*(h-3*pad),p);}
  else{p.setTextAlign(Paint.Align.CENTER);c.drawText(ResourcePanel.idleMeasurement(o),w/2,h/2,p);}
  postInvalidateDelayed(250);
 }
 @Override protected void onVisibilityChanged(View changed,int visibility){super.onVisibilityChanged(changed,visibility);if(visibility==VISIBLE)invalidate();}
}
