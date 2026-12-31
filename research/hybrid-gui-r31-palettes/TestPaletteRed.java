package org.mwave.seqtik.soundlab;
/** Actual R3 call path: selectStyle passes one global requested accent to every factory. */
public class TestPaletteRed {
 public static void main(String[] args) {
  SmartTheme a=HybridTheme.factory(0,0xff619bff,null);
  SmartTheme b=HybridTheme.factory(3,0xff619bff,a),original=HybridTheme.factory(3,null,a);
  System.out.println("R3 A accent "+SmartTheme.hex(a.color("accent"))+" → B "+SmartTheme.hex(b.color("accent"))+"; B original "+SmartTheme.hex(original.color("accent")));
  if(!b.colors().equals(original.colors()))throw new AssertionError("El acento de A contamina paleta original B");
 }
}
