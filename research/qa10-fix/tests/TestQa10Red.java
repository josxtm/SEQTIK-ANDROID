package org.mwave.seqtik.soundlab;
public class TestQa10Red {
 public static void main(String[] args) {
  var f=PadLayout.fit(7,400,200,48);
  if(f.hit(10,150)!=-1||f.hit(390,150)!=-1||f.hit(51,150)!=4)throw new AssertionError("7 pads: 4+3 last row must be centered; QA9 maps left margin to pad");
 }
}
