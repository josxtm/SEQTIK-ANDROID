package org.mwave.seqtik.soundlab;
/** Export actual Java factory colors, no Android rendering. */
public final class ExportFactoryPalettes {
 public static void main(String[] args) {
  System.out.println("style,background,surface,card,button,text,muted,accent,grid,border,note,icons");
  String[] roles={"background","surface","card","button","text","muted","accent","grid","border","note","icons"};
  for(int i=0;i<9;i++){SmartTheme t=StylePalettes.initial().select(i).actual();System.out.print(t.name());for(String role:roles)System.out.print(","+SmartTheme.hex(t.color(role)));System.out.println();}
 }
}
