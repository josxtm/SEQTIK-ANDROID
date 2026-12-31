// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

/** Horizontal tick viewport. Rendering only; it never mutates musical timing. */
final class Viewport {
    static final int BAR=3840, FULL=CoreLimits.END, BASE=8*BAR, MIN=BAR/2;
    static final float MIN_PERCENT=BASE*100f/FULL;
    private double start;
    private double visible;
    Viewport(float percent){visible=extent(percent);}
    private static double clamp(double n,double a,double b){return Math.max(a,Math.min(n,b));}
    static double extent(float percent){
        if(!Float.isFinite(percent))return BASE;
        return clamp(BASE*100.0/clamp(percent,MIN_PERCENT,1600),MIN,FULL);
    }
    int start(){return (int)Math.round(start);}
    int span(){return (int)Math.round(visible);}
    float percent(){return (float)(BASE*100.0/visible);}
    void start(int value){start=clamp(value,0,FULL-visible);}
    void percent(float value){visible=extent(value);start=clamp(start,0,FULL-visible);}
    double tick(double fraction){return start+visible*fraction;}
    /** Translate only: retain exact (unrounded) scale. */
    void pan(double anchor,double fraction){
        if(!Double.isFinite(anchor)||!Double.isFinite(fraction))return;
        start=clamp(anchor-visible*clamp(fraction,0,1),0,FULL-visible);
    }
    /** Preserve old midpoint's absolute tick beneath new midpoint while changing scale. */
    void transform(double initialSpan,double anchor,double initialDistance,double distance,double fraction){
        if(!Double.isFinite(distance)||initialDistance<=0||distance<=0||!Double.isFinite(fraction))return;
        visible=clamp(initialSpan*initialDistance/distance,MIN,FULL);
        start=clamp(anchor-visible*clamp(fraction,0,1),0,FULL-visible);
    }
    void follow(int tick){
        if(tick<0||tick>=FULL)return;
        if(tick<start||tick>=start+visible)start((int)Math.floor(Math.floor(tick/visible)*visible));
    }
}
