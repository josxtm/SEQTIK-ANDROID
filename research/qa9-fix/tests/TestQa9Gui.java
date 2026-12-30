package org.mwave.seqtik.soundlab;
import java.util.*;
public class TestQa9Gui {
 static int n;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("PASS "+(++n)+" "+m);}
 static int on(List<Sampler.Event> a){return (int)a.stream().filter(e->e.velocity()>0).count();}
 public static void main(String[] args)throws Exception{
  var drum=new Plan.Track("SLOOP",Dsp008Catalog.DRUM*256);
  ok(Edit.drumCount(drum)==16,"16 voces originales de SLOOP");
  for(int k=0;k<16;k++)ok(Edit.drumRow(drum,Edit.drumPitch(drum,k))==k&&!Edit.drumName(drum,k).isBlank(),"representante MIDI exacto voz "+k);
  ok(Edit.drumRow(drum,35)==14&&Edit.drumRow(drum,40)==15&&Edit.drumRow(drum,82)==9&&Edit.drumRow(drum,127)==9&&Edit.drumRow(drum,1)==0,"bordes DS_MAP y fallback original");
  var p=new Plan();p.tracks.add(drum);var b=PadConfig.initial(p,16);
  ok(b.pads().stream().map(x->Edit.drumRow(drum,x.pitch())).distinct().count()==16,"banco SLOOP inicial sin duplicar voces");
  ok(PadConfig.decode(PadConfig.encode(b)).equals(b),"banco v1 igualdad exacta");
  var custom=new PadConfig.Pad("Kick personalizado",0xffaabbcc,0,drum.id,"",60,36,127,false);
  ok(PadConfig.decode(PadConfig.encode(new PadConfig.Bank("Banco",List.of(custom,custom,custom,custom),240,true))).pads().get(0).name().equals(custom.name()),"nombre personalizado intacto");
  for(int count=4;count<=16;count++){var fit=PadLayout.fit(count,800,400,48);ok(fit.minimum()&&fit.hit((count-1)%fit.columns()*fit.cellW()+1,(count-1)/fit.columns()*fit.cellH()+1)==count-1,"geometría "+count+" íntegra");}
  ok(ScrollCursor.value(-5,0,8,10,110)==0&&ScrollCursor.value(150,0,8,10,110)==8,"cursor recorta extremos");
  ok(ScrollCursor.value(60,0,8,10,110)==4&&ScrollCursor.position(4,0,8,10,110)==60,"cursor proporcional ida/vuelta");
  ok(ScrollCursor.value(200,0,0,0,100)==0,"proyecto completo sin recorrido");
  for(var engine:Dsp008Catalog.ENGINES){int[] values=new int[16];for(int i=0;i<engine.params().size();i++)values[i]=engine.params().get(i).def();var params=ParameterPanel.dsp(engine.id(),values);ok(params.size()==engine.params().size(),"parámetros originales "+engine.name());for(var m:params){var orig=engine.params().get(m.index());ok(m.min()==orig.min()&&m.max()==orig.max()&&m.value()==orig.def(),"rango "+engine.name()+" "+m.name());}}
  int[] values=new int[16];var bass=ParameterPanel.dsp(Dsp008Catalog.BASS*256,values);
  ok(bass.get(8).fx()&&bass.get(9).fx()&&bass.get(8).max()==127&&bass.get(9).max()==2&&bass.get(9).choices().length==3,"Drive cantidad y tipo independientes");
  String[] labels=new String[16];labels[0]="0,5,1,Selector";labels[12]="0,127,7,Drive";labels[13]="garbage";labels[14]="10,0,3,Invalido";
  ok(ParameterPanel.nativeLabels(labels,false,0,i->0).size()==2,"metadatos inválidos excluidos");
  ok(ParameterPanel.nativeLabels(labels,true,0,i->7).size()==1,"PLAY solo parámetro acreditado");
  List<Sampler.Event> edges=new ArrayList<>();Live l=new Live();int hit=l.hit(0,36,90);l.pump(edges::add);
  l.scoreBlock(List.of(new Sampler.Event(0,1,0,1,36,100,1)),edges::add);
  ok(on(edges)==2&&!l.hasContact(hit)&&l.references(0,36)==1,"golpe breve no enmascara nuevo ataque SCORE");
  l.finish(edges::add);ok(l.routes()==0,"cierre sin rutas");
  // Exercise actual Output mailbox, never its rendering or Android AudioTrack.
  p.parts[0]=-1;p.dspParts[0]=false;Output output=new Output(null,p);
  ok(!output.mix(0,20,10,true,false)&&output.meterFrame==null,"ruta no preparada rechaza mixer, no medidor ficticio");
  output.readyForKeys=true;output.plan.parts[0]=0;
  ok(output.mix(0,20,10,true,false)&&output.mixPending()&&output.pendingMix[0].volume()==20&&output.pendingMix[0].pan()==10&&output.pendingMix[0].mute(),"buzón real volumen PAN y Mute");
  ok(output.mix(0,82,-21,false,true)&&output.pendingMix[0].solo()&&!output.pendingMix[0].mute(),"Solo independiente y coalescencia");
  ok(output.master(55)&&output.mixPending(),"MASTER buzón real");output.stop=true;ok(!output.mix(0,90,0,false,false),"STOP rechaza mixer obsoleto");
  System.out.println("TOTAL "+n+" controles host sin audio; no ART ni píxeles físicos");
 }
}
