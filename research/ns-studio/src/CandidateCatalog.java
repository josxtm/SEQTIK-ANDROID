// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** F08 reference catalog projection, not an instrument backend. Pinned to
 * DOCK 859f94a8efa8e7261e910ccb53dc173446d187ea. No trial preset or polyphony invented. */
final class CandidateCatalog {
 record Row(String id,String name,String kind,String version,String license,String status,String upstream){
  boolean selectable(){return false;}
 }
 static final List<Row> ROWS=List.of(
  new Row("cs1","CS-1","analog","0.9.0","GPL-3.0-only","ARM64_R3_CS1_256","https://github.com/twochannels/CS-1"),
  new Row("scintilla","SCINTILLA","analog","0.9.0","GPL-3.0-only","ARM64_R3_PATCH_BLOCKED","https://github.com/joakimeriksson/scintilla-fm1"),
  new Row("obervave","OBERVAVE","analog","4.0","GPL-3.0-only","BLOCKED_JIELI","https://github.com/zvenson/obervave"),
  new Row("fm1-sid","FM-1 SID","digital","0.4","GPL-3.0-only (reSID: GPL-2.0-or-later)","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-sid"),
  new Row("amb","AMB-1","ambient","1.3.3","MPL-2.0","DOCUMENTED_ONLY","https://charlesvestal.github.io/fm1-amb/"),
  new Row("fomni","FOMNI","ambient","0.5.1","GPL-3.0-only","DOCUMENTED_ONLY","https://charlesvestal.github.io/fm1-fomni/"),
  new Row("fm106","FM-106","analog","Beta 6+","GPL-3.0-only","BLOCKED_JIELI","https://github.com/PatttF/fm-106"),
  new Row("monk","MONK-1","ambient","0.9.1+","GPL-3.0-only (MonkSynth: MIT)","DOCUMENTED_ONLY","https://charlesvestal.github.io/fm1-monk/"),
  new Row("fimba","FIMBA","keys","0.7.0","GPL-3.0-only","DOCUMENTED_ONLY","https://jadamsowers.github.io/fm1-fimba/"),
  new Row("gator","GATOR","digital","0.6","GPL-3.0-only (Plaits, stmlib: MIT)","DOCUMENTED_ONLY","https://npi3pak.github.io/fm1-gator/"),
  new Row("dub","DUB-1","ambient","1.4.3+","GPL-3.0-only","DOCUMENTED_ONLY","https://sbegueria.github.io/fm1-dub/"),
  new Row("hyp","HYP-1","ambient","1.5.83","GPL-3.0-only","DOCUMENTED_ONLY","https://rustypawz.github.io/fm1-HYP1/hyp/"),
  new Row("prophet","PROPHET","analog","adca3a3","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/keremimo/melodee"),
  new Row("fm6","FM6","digital","73b54d4","GPL-3.0-only","RELATED_EXISTING_FM6","https://github.com/keremimo/melodee"),
  new Row("b3","B3 ORGAN","keys","0.8.1","GPL-3.0-only (its organ model after setBfree, GPL-2.0-or-later)","DOCUMENTED_ONLY","https://github.com/R-Jeb/setBfree-fm1"),
  new Row("niagara","NIAGARA","ambient","0.2.1","GPL-3.0-only","DOCUMENTED_ONLY","https://evanyerburgh.github.io/niagara-drift/"),
  new Row("artihive","ARTIHIVE","digital","2.0.3","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/KHAVld/ARTIHIVE"),
  new Row("fmini","FMINI-1","analog","2.6.0","GPL-3.0-only (Felucca-Engines' DSP helpers MIT)","DOCUMENTED_ONLY","https://github.com/ruppert/fmini-1"),
  new Row("atek303","ATEK303","analog","1.6.1","GPL-3.0-or-later (Open303: MIT)","DOCUMENTED_ONLY","https://animatek.github.io/FM1-Animatek/"),
  new Row("bassline","BASSLINE","analog","0.2","GPL-3.0-only","DOCUMENTED_ONLY","https://mighty-stack444.github.io/Bassline-fm1/"),
  new Row("flat20","FLAT-20","analog","0.3.2","GPL-3.0","DOCUMENTED_ONLY","https://github.com/thenewwazoo/FLAT-20"),
  new Row("jt80x0","JT-80X0","analog","3.0","GPL-3.0","DOCUMENTED_ONLY","https://github.com/bk40-home/M-vance"),
  new Row("vector37","VECTOR37","digital","1","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/genkigenki/Vector37"),
  new Row("keys","KEYS","keys","4","GPL-3.0-only (Plaits / stmlib parts: MIT)","ARM64_R3_KEYS_44100","https://github.com/joakimeriksson/fm1-dock/tree/main/modules/keys"),
  new Row("esq1","ESQ-1","digital","0.1.0","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-esq"),
  new Row("arp2600","ARP 2600","analog","1","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-dock/tree/main/modules/arp2600"),
  new Row("eminent","EMINENT","analog","1","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-dock/tree/main/modules/eminent"),
  new Row("minipops","MINIPOPS","analog","1","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-dock/tree/main/modules/minipops"),
  new Row("ensemble","ENSEMBLE","analog","1","GPL-3.0-only (its DSP blocks from Felucca-Engines: MIT)","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-dock/tree/main/modules/ensemble"),
  new Row("orrery","ORRERY","analog","2.1.0","GPL-3.0-only (the ENSEMBLE pads' DSP blocks from Felucca-Engines: MIT)","DOCUMENTED_ONLY","https://github.com/joakimeriksson/orrery-fm1"),
  new Row("sine","SINE","utility","None","GPL-3.0-only","UTILITY_NOT_NEW_ENGINE","https://github.com/zvenson/dinghy"),
  new Row("s1vave","S1VAVE","analog","2.0.1","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/AndrewGG88/S1Vave"),
  new Row("varia","VARIA","analog","0.3.1","GPL-3.0-only","DOCUMENTED_ONLY","None"),
  new Row("klingklang","KLINGKLANG","analog","3","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-klingklang"),
  new Row("minimoog","MINIMOOG","analog","3","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-klingklang"),
  new Row("vocoder","VOCODER","analog","4","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/joakimeriksson/fm1-klingklang"),
  new Row("robotique","ROBOTIQUE","analog","3","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/Santein/emuwave/tree/main/instruments/robotique"),
  new Row("barkep","BARK-EP","keys","20261206.0","GPL-3.0-only (fonts: SIL OFL 1.1)","DOCUMENTED_ONLY","https://github.com/areichow/bark-ep"),
  new Row("kr-1","KR-1","analog","2","GPL-3.0-only","DOCUMENTED_ONLY","https://github.com/cmatsuoka/fm1-dock-module-kr-1")
 );
 static String statusLabel(Row r){return switch(r.status){
  case "ARM64_R3_CS1_256"->"ARM64 aislado, bloque 256; pendiente admisión";
  case "ARM64_R3_PATCH_BLOCKED"->"ARM64 aislado; fuente de patch pendiente";
  case "ARM64_R3_KEYS_44100"->"ARM64 44100 candidato; pendiente admisión sonora";
  case "ARM64_R2_ISOLATED_SOURCE"->"ARM64 R2 aislado, sin admisión sonora";
  case "ARM64_CORE_LINKED"->"Núcleo ARM64 enlazado, sin admisión";
  case "ARM64_OBJECT_ONLY"->"Objeto ARM64, host pendiente";
  case "BLOCKED_JIELI"->"Dependencia JieLi, bloqueado";
  case "RELATED_EXISTING_FM6"->"Relacionado con FM6 existente";
  case "UTILITY_NOT_NEW_ENGINE"->"Utilidad, no nuevo motor";
  default->"Referencia documental";
 };}
}
