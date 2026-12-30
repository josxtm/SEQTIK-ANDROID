package org.mwave.seqtik.soundlab;
public class TestLayoutR2Red{
 public static void main(String[] args)throws Exception{
  float l=HybridLayout.class.getDeclaredField("LANE_LEFT").getFloat(null);
  if(l>216)throw new AssertionError("cabecera no compactada");System.out.println("PASS compactación");
 }
}
