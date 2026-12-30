// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.util.*;
/** Shared tokens. Accent is independently chosen, then adjusted only enough to meet 4.5:1. */
final class HybridTheme {
 static final String[] STYLES={"HYBRID DARK","GROOVEBOX","NEON DARK","VINTAGE AMBER","ORGANIC","INDUSTRIAL","MONOCHROME","CYBER NEON","RETRO STUDIO"};
 static final String[] ACCENT_NAMES={"Lima","Azul","Turquesa","Violeta","Naranja","Rojo","Esmeralda","Plata"};
 static final int[] ACCENTS={0xffbbff00,0xff619bff,0xff67dac6,0xffb59de5,0xffff9b76,0xffff626c,0xff35c98b,0xffbfc8d0};
 static final int[][] PALETTES={
 {0xff10191e,0xff26353e,0xffff9b76,0xffdce9ec},
 {0xffd9dddf,0xffeef1f2,0xffff783c,0xff28333a},
 {0xff0f1013,0xff24272d,0xffbbff00,0xffe7e9ed},
 {0xff181710,0xff302b1d,0xffefb552,0xffe9d1a0},
 {0xffe5dfcf,0xffc5cabb,0xffc67760,0xff344d40},
 {0xff323638,0xff494e50,0xffeaa044,0xffe4e6e5},
 {0xffe7e7e7,0xffc7c7c7,0xff222222,0xff222222},
 {0xff091724,0xff162b40,0xff42d9ff,0xffc4ecfa},
 {0xffe4dfcd,0xffc4bfad,0xffc84535,0xff30322e}};
 static int blend(int a,int b,float f){int x=0xff000000;for(int q:new int[]{0,8,16})x|=Math.round(((a>>q)&255)*(1-f)+((b>>q)&255)*f)<<q;return x;}
 static boolean readable(int c,Map<String,Integer> m){for(String bg:List.of("background","surface","card","button"))if(SmartTheme.contrast(c,m.get(bg))<4.5)return false;return true;}
 static int fit(int color,Map<String,Integer> m,boolean light){
  if(readable(color,m))return color;
  int endpoint=light?0xff000000:0xffffffff;
  for(int i=1;i<=100;i++){int c=blend(color,endpoint,i/100f);if(readable(c,m))return c;}
  throw new IllegalArgumentException("La combinación no permite contraste de texto");
 }
 static SmartTheme factory(int style,Integer choice,SmartTheme metrics){
  SmartTheme.require(style>=0&&style<STYLES.length,"Estilo");int[] p=PALETTES[style];boolean light=SmartTheme.luminance(p[0])>.4;
  SmartTheme legacy=SmartTheme.preset(light,light?"Naranja":"Lima");
  var m=new LinkedHashMap<>(legacy.colors());
  m.put("background",p[0]);m.put("surface",p[1]);m.put("card",blend(p[1],p[0],.25f));m.put("button",m.get("card"));
  m.put("border",blend(p[1],p[3],.22f));m.put("grid",blend(p[0],p[3],.42f));
  m.put("text",fit(p[3],m,light));m.put("icons",m.get("text"));m.put("muted",fit(blend(p[3],p[1],.22f),m,light));
  int accent=fit(choice==null?p[2]:choice,m,light);m.put("accent",accent);m.put("note",accent);
  return new SmartTheme(STYLES[style],light,m,metrics==null?100:metrics.density(),metrics==null?100:metrics.textScale(),metrics==null?10:metrics.radius());
 }
 static SmartTheme accent(SmartTheme current,int requested){
  return current.withColor("accent",fit(requested,current.colors(),current.light()));
 }
 static float clamp(float x){return Math.max(0,Math.min(1,x));}
 static float hue(float x,float y){float h=(float)Math.toDegrees(Math.atan2(y,x));return (h+360)%360;}
 static int hsv(float h,float s,float v){h=(h%360+360)%360;s=clamp(s);v=clamp(v);float c=v*s,q=c*(1-Math.abs(h/60%2-1)),m=v-c;float r=0,g=0,b=0;switch((int)(h/60)){case 0:r=c;g=q;break;case 1:r=q;g=c;break;case 2:g=c;b=q;break;case 3:g=q;b=c;break;case 4:r=q;b=c;break;default:r=c;b=q;}return 0xff000000|Math.round((r+m)*255)<<16|Math.round((g+m)*255)<<8|Math.round((b+m)*255);}
}
