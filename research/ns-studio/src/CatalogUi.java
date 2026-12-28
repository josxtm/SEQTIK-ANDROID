// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** Explicitly separates available instruments and experimental candidates. */
final class CatalogUi {
 final Studio s;CatalogUi(Studio s){this.s=s;}
 void menu(){
  s.idle();SeqDialog d=new SeqDialog(s,"BIBLIOTECA · Instrumentos",true);
  d.paragraph("Felucca original: "+s.engines.size()+" motores · "+s.sounds.size()+" presets disponibles. Candidatos DOCK de investigación (no asignables). No .dock ejecutado en Android.");
  List<SeqDialog.Card> cards=new ArrayList<>();for(var r:CandidateCatalog.ROWS)cards.add(SeqDialog.caption(r.name()+" · "+r.version(),CandidateCatalog.statusLabel(r),"",false,()->detail(r)));
  d.grid(cards,3);d.showWindow();
 }
 void detail(CandidateCatalog.Row r){
  SeqDialog d=new SeqDialog(s,r.name()+" · Investigación",true);
  d.paragraph("Familia: "+r.kind()+"\nLicencia declarada: "+r.license()+"\nEstado: "+CandidateCatalog.statusLabel(r)+"\nOrigen: "+r.upstream()+"\nNo se puede asignar a una pista. Falta admisión individual y medición real en tablet.");
  d.showWindow();
 }
}
