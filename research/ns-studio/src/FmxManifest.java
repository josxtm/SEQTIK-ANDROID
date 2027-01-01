// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
import static org.mwave.seqtik.soundlab.Plan.req;
final class FmxManifest {
 static final int SYNTH_ENGINE=24, DRUM_ENGINE=25, SYNTH_ID=6144, DRUM_ID=6400, SYNTH_KEY=6, DRUM_KEY=7, DRUM_PARAMS=35;
 static final int[] MIDI={36,38,39,42,46,45,37,56};
 static final String[] SOUND={"Kick","Snare","Clap","Hat CL","Hat OP","Tom","Rim","Bell"};
 static final String[] KITS={"TECHNO","MINIMAL","HOUSE","ACID","ELECTRO"};
 static final int[] SCALE={10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10,1000,10,10,10};
 private static final int[][] FACTORY={{-15,320,1080,-1500,660,680,960,-1000,440,620,840,-500,520,640,800,1500,240,740,760,1000,620,700,740,-2500,560,520,780,2000,280,680,760,0,480,620,680},{-20,100,920,500,360,420,900,3000,240,480,740,2500,280,540,700,4000,140,820,720,3500,340,760,640,1500,320,360,720,5000,180,740,820,4000,300,420,700},{-15,180,1150,1500,520,540,920,1000,460,580,820,500,560,600,840,0,300,640,760,500,680,620,780,0,480,460,740,1000,300,550,750,2000,440,480,680},{-10,440,1120,-2000,720,780,950,-2500,520,720,860,-1500,600,700,820,-1000,260,700,750,-1000,740,680,760,-4000,640,660,820,-2000,360,720,780,-3000,580,780,740},{-15,260,1240,-1000,800,600,960,2000,580,760,880,1500,440,720,840,2500,200,800,780,2000,540,740,740,3000,460,580,780,3500,240,700,800,5000,660,720,820}};
 static final String[] PARAM_NAMES={"Master Volume \u00d710 dB","Master Drive \u00d710 %","Stereo Width \u00d710 %","Kick Tune \u00d71000 st","Kick Decay \u00d710 %","Kick Tone \u00d710 %","Kick Level \u00d710 %","Snare Tune \u00d71000 st","Snare Decay \u00d710 %","Snare Tone \u00d710 %","Snare Level \u00d710 %","Clap Tune \u00d71000 st","Clap Decay \u00d710 %","Clap Tone \u00d710 %","Clap Level \u00d710 %","Closed Hat Tune \u00d71000 st","Closed Hat Decay \u00d710 %","Closed Hat Tone \u00d710 %","Closed Hat Level \u00d710 %","Open Hat Tune \u00d71000 st","Open Hat Decay \u00d710 %","Open Hat Tone \u00d710 %","Open Hat Level \u00d710 %","Tom Tune \u00d71000 st","Tom Decay \u00d710 %","Tom Tone \u00d710 %","Tom Level \u00d710 %","Rim Tune \u00d71000 st","Rim Decay \u00d710 %","Rim Tone \u00d710 %","Rim Level \u00d710 %","Bell Tune \u00d71000 st","Bell Decay \u00d710 %","Bell Tone \u00d710 %","Bell Level \u00d710 %"};
 static final int[] MIN={-600,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0,-12000,0,0,0}, MAX={120,1000,1500,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000,12000,1000,1000,1000};
 static boolean drum(int id){return id>=DRUM_ID&&id<DRUM_ID+KITS.length;}
 static boolean fmx(int id){return id==SYNTH_ID||drum(id);}
 static int count(int id){return drum(id)?35:16;}
 static int route(int pitch){for(int i=0;i<MIDI.length;i++)if(MIDI[i]==pitch)return i;return -1;}
 static boolean note(int id,int pitch){return !drum(id)||route(pitch)>=0;}
 static int[] values(int id,boolean qa){req(drum(id),"Kit");int[] v=FACTORY[id-DRUM_ID].clone();if(qa)v[0]=-180;return v;}
 static List<Dsp008Catalog.Param> parameters(int id){int[] v=values(id,false);var out=new ArrayList<Dsp008Catalog.Param>();for(int i=0;i<35;i++)out.add(new Dsp008Catalog.Param(PARAM_NAMES[i],MIN[i],MAX[i],v[i]));return List.copyOf(out);}
 static void loadTrack(Plan.Track t){t.params=new int[count(t.id)];Arrays.fill(t.params,Plan.Track.DEFAULT);if(drum(t.id))System.arraycopy(values(t.id,true),0,t.params,0,35);}
 static boolean length(int id,int n){return drum(id)?n==35:n==8||n==16;}
 static final String DRUM_FMX="05dda5e7a56577882ee3ab02aa4b572a9a9d4d7f6e21d201dc6ef94bde5d6352",DRUM_WASM="6384bdbb192d9826ebf15cbcdc92d1ee91661d5bbfa53ddbe1c36d18155a8617",DRUM_AOT="a79829b600b5f9090954fd3b688e88b86776238250e27908f4aff6cb2f1b9541";
 static boolean sameMotor(int a,int b){return fmx(a)&&fmx(b)&&(a>>8)==(b>>8);}
}
