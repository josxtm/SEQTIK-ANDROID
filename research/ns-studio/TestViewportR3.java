// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** Neutral geometry controls: no Android audio, no media, no tablet. */
public class TestViewportR3 {
    static int checks;
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);checks++;}
    public static void main(String[] args){
        Viewport v=new Viewport(100);
        int[] p={25,50,100,200,400,800,1600};
        double[] bars={32,16,8,4,2,1,.5};
        for(int i=0;i<p.length;i++){
            v.percent(p[i]);check(v.span()==bars[i]*3840,"extent "+p[i]);
            check(Math.abs(v.percent()-p[i])<.001,"percentage "+p[i]);
        }
        v.percent(125);v.start(9000);
        double anchor=v.tick(.40),span=v.span();
        v.transform(span,anchor,200,300,.55);
        check(Math.abs(v.tick(.55)-anchor)<1,"pinch anchor");
        check(Math.abs(v.percent()-187.5)<.01,"continuous zoom");
        double t=v.tick(.55);span=v.span();v.transform(span,t,300,300,.45);
        check(Math.abs(v.tick(.45)-t)<1,"two-finger pan");
        v.transform(span,t,300,2,.10);
        check(v.span()==Viewport.FULL&&v.start()==0,"min zoom");
        v.transform(span,t,300,20000,.90);
        check(v.span()==Viewport.MIN,"max zoom");
        v.start(-1);check(v.start()==0,"left clamp");
        v.start(Integer.MAX_VALUE);check(v.start()+v.span()==Viewport.FULL,"right clamp");
        Viewport drums=new Viewport(800);
        v.percent(100);check(drums.percent()==800,"independent view states");
        v.start(0);v.follow(32000);check(v.start()<=32000&&32000<v.start()+v.span(),"follow head");
        v.follow(0);check(v.start()==0,"follow wrap");
        System.out.println("PASS "+checks+" neutral viewport controls; no audio/Android execution");
    }
}
