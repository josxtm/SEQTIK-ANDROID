// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.widget.*;
import android.text.*;
import java.util.*;
final class CatalogUi {
 final Studio s;CatalogUi(Studio s){this.s=s;}
 void menu(){
  s.idle();SeqDialog d=new SeqDialog(s,"BIBLIOTECA · Instrumentos",true);d.floating("catalog");
  d.paragraph("14 motores asignables · 66 presets/INIT; referencias DOCK no asignables.");
  EditText search=d.input("");search.setHint("Buscar motor, familia o versión");d.add(search);
  Switch references=d.toggleControl("Mostrar también referencias de investigación",false,on->{});d.add(references);
  ArrayList<SeqDialog.Card> all=new ArrayList<>();
  for(int id:s.engines.keySet()){String name=s.engines.get(id);all.add(SeqDialog.caption(name,s.sounds.keySet().stream().filter(k->k>>8==id).count()+" presets · Felucca",name,s.track().id>>8==id,()->s.presets(id)));}
  for(var e:Dsp008Catalog.ENGINES)all.add(SeqDialog.caption(e.name(),"INIT · experimental",e.engine()==20?"BASS303":e.engine()==21?"SLOOP":e.engine()==22?"PROPHET":"CZ-1",s.track().id==e.id(),()->s.chooseDsp(e)));
  int avail=all.size();
  for(var r:CandidateCatalog.ROWS)all.add(SeqDialog.caption(r.name()+" · "+r.version(),r.kind()+" · "+CandidateCatalog.statusLabel(r),"",false,()->detail(r)));
  int start=d.body.getChildCount();
  Runnable filter=()->{while(d.body.getChildCount()>start)d.body.removeViewAt(start);d.choices.clear();String q=search.getText().toString().toLowerCase(Locale.ROOT).trim();ArrayList<SeqDialog.Card> shown=new ArrayList<>();for(int i=0;i<all.size();i++){var c=all.get(i);if((i<avail||references.isChecked())&&(c.title()+" "+c.detail()).toLowerCase(Locale.ROOT).contains(q))shown.add(c);}if(shown.isEmpty())d.paragraph("Sin coincidencias");else d.grid(shown,4);};
  references.setOnCheckedChangeListener((b,on)->filter.run());search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence x,int a,int c,int f){}public void onTextChanged(CharSequence x,int a,int b,int c){filter.run();}public void afterTextChanged(Editable e){}});filter.run();d.showWindow();
 }
 void detail(CandidateCatalog.Row r){SeqDialog d=new SeqDialog(s,r.name()+" · Investigación",true);d.floating("catalog-detail");d.paragraph("Familia: "+r.kind()+"\nLicencia declarada: "+r.license()+"\nEstado: "+CandidateCatalog.statusLabel(r)+"\nOrigen: "+r.upstream()+"\nNo asignable. Falta admisión individual y medición real en tablet.");d.showWindow();}
}
