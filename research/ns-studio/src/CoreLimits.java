// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** Logical project capacity is not proof of a physical voice or context. */
final class CoreLimits {
 static final int TRACKS=128,BARS=2048,BAR=3840,END=BARS*BAR,PITCHES=1_000_000;
 static final int LEGACY_TRACKS=16,LEGACY_BARS=32,LEGACY_END=LEGACY_BARS*BAR,LEGACY_PITCHES=8192;
 static final int PATTERNS=1024,SCENES=512,REPEATS=256;
 static final int PROJECT_BYTES=32<<20,PLAYBACK_PITCHES=100_000,PLAYBACK_EDGES=2*PLAYBACK_PITCHES+TRACKS;
 static final int NATIVE_PARTS=4,NATIVE_VOICES=8,DSP_CONTEXTS=4,PCM_VOICES=24;
 static int count(java.util.List<Plan.Note> notes){int total=0;for(var n:notes){total+=n.pitches().size();Plan.req(total<=PITCHES,"Máximo 1.000.000 de alturas de nota");}return total;}
 static String audioBudget(){return NATIVE_PARTS+" partes / "+NATIVE_VOICES+" voces Felucca, "+DSP_CONTEXTS+" contextos DSP008; capacidad física no ampliada";}
}
