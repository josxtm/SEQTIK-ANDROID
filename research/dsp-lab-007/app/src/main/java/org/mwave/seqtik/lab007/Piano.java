// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab007;

import android.content.Context;
import android.graphics.*;
import android.view.*;


/** Pointer ownership survives a part change. Coalesce fingers on the same note. */
final class Piano extends View {
    private static final int[] WHITE={0,2,4,5,7,9,11,12}, BLACK={1,3,-1,6,8,10,-1};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final Touches fingers=new Touches();
    boolean layers;
    int key=2, base=48, velocity=99;
    Session live;
    Piano(Context c) {
        super(c);
        dp=getResources().getDisplayMetrics().density;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(13*dp);
        setContentDescription("Teclado multitáctil de una octava");
        setFilterTouchesWhenObscured(true);
    }
    private int hit(float x,float y) {
        if (x<0 || y<0 || x>=getWidth() || y>=getHeight()) return -1;
        float unit=8*x/getWidth();
        int semitone=WHITE[Math.min(7,(int)unit)];
        int edge=Math.round(unit);
        if (y<getHeight()*0.61f && edge>0 && edge<8 &&
            Math.abs(unit-edge)<0.31f && BLACK[edge-1]>0) semitone=BLACK[edge-1];
        int n=base+semitone;
        return n>=1 && n<=127 ? n : -1;
    }
    private void change(int id,int n) {
        fingers.change(id,n,velocity,live);
        invalidate();
    }
    void clear() {
        fingers.clear(live);
        invalidate();
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (live==null || !live.ready) return false;
        int action=e.getActionMasked(), index=e.getActionIndex(), id=e.getPointerId(index);
        if (action==MotionEvent.ACTION_CANCEL) { clear(); return true; }
        if (action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN) {
            if (id>=32) return false;
            fingers.begin(id,key,layers);
            change(id,hit(e.getX(index),e.getY(index)));
        } else if (action==MotionEvent.ACTION_MOVE) {
            for (int i=0;i<e.getPointerCount();i++)
                change(e.getPointerId(i),hit(e.getX(i),e.getY(i)));
        } else if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP) {
            change(id,-1);
        }
        return true;
    }
    private void drawKey(Canvas c,int n,float l,float r,float h,boolean black) {
        boolean valid=n>0 && n<=127;
        p.setColor(!valid?0xff344355:fingers.down(key,n)?0xff50e1bf:black?0xff121b2c:0xffe6edf2);
        c.drawRoundRect(l+dp,0,r-dp,h,5*dp,5*dp,p);
        p.setColor(black?0xffc7d4ee:0xff243148);
        if (valid) c.drawText(String.valueOf(n),(l+r)/2,h-10*dp,p);
    }
    @Override protected void onDraw(Canvas c) {
        float w=getWidth()/8f;
        for (int i=0;i<8;i++) drawKey(c,base+WHITE[i],w*i,w*(i+1),getHeight(),false);
        for (int i=0;i<7;i++) if (BLACK[i]>0)
            drawKey(c,base+BLACK[i],w*(i+0.69f),w*(i+1.31f),getHeight()*0.61f,true);
    }
}
