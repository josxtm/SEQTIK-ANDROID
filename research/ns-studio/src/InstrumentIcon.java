// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import android.graphics.*;
import static org.mwave.seqtik.soundlab.Plan.Track;

/** Icon identifies the assigned source, never the editable track name or lane.
 * Preset-specific bass/pad families below use the original pinned catalog IDs;
 * otherwise the engine family determines the icon. PCM is a sample, not the
 * residual native engine ID retained by the existing project format. */
final class InstrumentIcon {
    enum Role { DRUMS, BASS, KEYS, WAVE, MIC, NOTE }
    static Role kind(Track t){
        if(t.pcm())return Role.NOTE;
        int engine=t.id>>>8,preset=t.id&255;
        if(engine==10||engine==Dsp008Catalog.DRUM||engine==FmxManifest.DRUM_ENGINE)return Role.DRUMS;
        if(engine==Dsp008Catalog.BASS)return Role.BASS;
        if(engine==Dsp008Catalog.PROPHET||engine==Dsp008Catalog.CZ||engine==FmxPilot.ENGINE)return Role.KEYS;
        // SQR BASS / SUB BASS, FM BASS, WAVE BASS, WOW BASS, FAT BASS.
        if(engine==0&&(preset==2||preset==7)||engine==12&&preset==2||
            engine==3&&preset==1||engine==5&&preset==2||engine==6&&preset==0)return Role.BASS;
        // SOFT PAD / PWM STR / STRINGS and FM6 PAD.
        if(engine==0&&(preset==1||preset==3||preset==11)||engine==12&&preset==4)return Role.WAVE;
        return switch(engine){case 5->Role.MIC;case 0,6,7,12->Role.KEYS;case 2,3,9,11->Role.WAVE;default->Role.NOTE;};
    }
    static String glyph(Track t){return switch(kind(t)){
        case DRUMS->"🥁";case BASS->"♬";case KEYS->"▥";case WAVE->"∿";case MIC->"🎙";case NOTE->"♪";
    };}
    private static void line(Canvas c,Paint p,float... a){for(int i=2;i<a.length;i+=2)c.drawLine(a[i-2],a[i-1],a[i],a[i+1],p);}
    static void draw(Canvas c,Paint base,Track track,float x,float y,int color){
        Paint p=new Paint(base);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.9f);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setPathEffect(null);
        c.save();c.translate(x,y);
        switch(kind(track)){
            case DRUMS -> {c.drawOval(-11,-9,11,-2,p);line(c,p,-11,-5,-11,6,11,6,11,-5);c.drawArc(-11,2,11,10,0,180,false,p);line(c,p,-8,-1,-5,6,0,-1,5,6,8,-1);line(c,p,-7,-13,1,-7);line(c,p,7,-13,-1,-7);}
            case BASS -> {c.drawOval(-11,0,1,11,p);line(c,p,-4,4,8,-11,11,-9,0,6);line(c,p,5,-12,11,-7);line(c,p,-8,4,-3,8);}
            case KEYS -> {c.drawRoundRect(-12,-7,12,8,2,2,p);for(int i=-8;i<12;i+=4)line(c,p,i,-6,i,7);p.setStyle(Paint.Style.FILL);for(int i:new int[]{-8,-4,4,8})c.drawRect(i-1,-7,i+1,1,p);}
            case WAVE -> {Path w=new Path();w.moveTo(-12,0);w.cubicTo(-8,-14,-4,-14,0,0);w.cubicTo(4,14,8,14,12,0);c.drawPath(w,p);}
            case MIC -> {c.drawRoundRect(-4,-11,4,3,4,4,p);c.drawArc(-8,-4,8,10,0,180,false,p);line(c,p,-8,-1,-8,3);line(c,p,8,-1,8,3);line(c,p,0,10,0,13);line(c,p,-5,13,5,13);}
            case NOTE -> {c.drawOval(-10,4,-1,10,p);line(c,p,-1,7,-1,-11,8,-8,5,-4);}
        }
        c.restore();
    }
}
