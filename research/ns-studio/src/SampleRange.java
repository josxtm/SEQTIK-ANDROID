// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import static org.mwave.seqtik.soundlab.Plan.req;
/** A local source-frame view. Never writes or changes the referenced WAV. */
record SampleRange(int start,int end){
 static final int MAX=(8*1024*1024-44)/4;
 SampleRange{req(start>=0&&end<=MAX&&end-start>=2,"Rango WAV fuera de límites");}
 int length(){return end-start;}
 boolean within(int frames){return end<=frames;}
 static int framesFromBytes(long bytes){req(bytes>=52&&bytes<=8*1024*1024&&(bytes-44)%4==0,"Geometría PCM WAV");return (int)((bytes-44)/4);}
}
