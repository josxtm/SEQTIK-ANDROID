// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** In-Activity panels, never SYSTEM_ALERT_WINDOW. The top transport remains outside every panel. */
final class PanelDock {
 final Studio s;final FrameLayout root,workspace;final LinearLayout layout,bar;final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();final ArrayList<String> order=new ArrayList<>();
 String edge;boolean labels,collapsed,auto;int density;String focused;final String previousOpen;
 final SharedPreferences prefs;
 static final int MAX=8;
 static final class Entry{SeqDialog dialog;boolean minimized,pinned,maximized;String anchor="free";PanelGeometry.Bounds normal;Entry(SeqDialog d){dialog=d;}}
 PanelDock(Studio s,Desk desk){
  this.s=s;prefs=s.getSharedPreferences("smart-panels",0);
  previousOpen=prefs.getString("open","");edge=prefs.getString("edge","bottom");if(!Set.of("bottom","left","right").contains(edge))edge="bottom";
  labels=prefs.getBoolean("labels",true);collapsed=prefs.getBoolean("collapsed",false);auto=prefs.getBoolean("auto",false);density=Math.max(80,Math.min(120,prefs.getInt("density",100)));
  String raw=prefs.getString("order","");for(String k:raw.split("\\|"))if(k.matches("[A-Za-z0-9_-]{1,32}")&&!order.contains(k))order.add(k);
  root=new FrameLayout(s);layout=new LinearLayout(s);root.addView(layout,new FrameLayout.LayoutParams(-1,-1));workspace=new FrameLayout(s);workspace.addView(desk,new FrameLayout.LayoutParams(-1,-1));bar=new LinearLayout(s);bar.setGravity(Gravity.CENTER);configure();workspace.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot){for(var e:entries.values())restore(e);}});
 }
 int dp(float x){return Math.max(1,Math.round(x*s.getResources().getDisplayMetrics().density));}
 int top(){return Math.min(workspace.getHeight()-1,Math.max(dp(48),Math.round(workspace.getHeight()*100f/720)));}
 String orientation(){return s.getResources().getConfiguration().orientation==2?"land":"port";}
 String pref(Entry e){return orientation()+"."+e.dialog.panelKey+".";}
 void configure(){
  if(layout.getChildCount()>0)layout.removeAllViews();
  boolean side=!edge.equals("bottom");layout.setOrientation(side?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);bar.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
  int size=dp(PanelGeometry.dock(edge,collapsed,Math.round((labels&&side?98:51)*density/100f)));
  if(edge.equals("left"))layout.addView(bar,new LinearLayout.LayoutParams(size,-1));
  layout.addView(workspace,side?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));
  if(!edge.equals("left"))layout.addView(bar,side?new LinearLayout.LayoutParams(size,-1):new LinearLayout.LayoutParams(-1,size));
  prefs.edit().putString("edge",edge).putBoolean("labels",labels).putBoolean("collapsed",collapsed).putBoolean("auto",auto).putInt("density",density).apply();refresh();
 }
 boolean show(SeqDialog d){
  if(entries.size()>=MAX&&!entries.containsKey(d.panelKey)){s.msg("Máximo "+MAX+" paneles; cierra uno");return false;}
  Entry old=entries.get(d.panelKey);int scroll=old==null?0:old.dialog.scroll.getScrollY();
  if(old!=null){save(old);remove(old,true);}Entry e=new Entry(d);entries.put(d.panelKey,e);
  if(!order.contains(d.panelKey)){if(order.size()>=64)order.remove(0);order.add(d.panelKey);persistOrder();}
  d.panel.setClickable(true);d.panel.setFocusableInTouchMode(true);d.panel.setElevation(dp(6));
  workspace.addView(d.panel,new FrameLayout.LayoutParams(dp(420),dp(360)));d.panel.setVisibility(View.VISIBLE);
  d.panel.post(()->{if(entries.get(d.panelKey)==e){restore(e);d.scroll.scrollTo(0,scroll);focus(e);}});
  d.panel.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN)focus(e);return true;});
  TextView handle=d.heading;handle.setContentDescription("Asa: mover "+d.heading.getText());handle.setOnTouchListener(new Drag(e,false));
  d.panelControls(e,this);focus(e);rememberOpen();refresh();return true;
 }
 void focus(Entry e){if(Objects.equals(focused,e.dialog.panelKey))return;focused=e.dialog.panelKey;e.dialog.panel.bringToFront();refresh();}
 void restore(Entry e){
  int w=workspace.getWidth(),h=workspace.getHeight();if(w<=0||h<=0)return;String p=pref(e);int wantW=dp(e.dialog.panelKey.equals("menu")?1040:710),wantH=e.dialog.panelKey.equals("menu")?h-top()-dp(8):dp(450);var b=new PanelGeometry.Bounds(prefs.getInt(p+"x",Math.max(0,(w-wantW)/2)),prefs.getInt(p+"y",top()+dp(4)),prefs.getInt(p+"w",Math.min(w-dp(12),wantW)),prefs.getInt(p+"h",Math.min(h-top()-dp(8),wantH)));
  e.anchor=prefs.getString(p+"anchor","free");e.pinned=prefs.getBoolean(p+"pin",false);e.normal=b;e.maximized=prefs.getBoolean(p+"max",false);
  apply(e,e.maximized?new PanelGeometry.Bounds(0,top(),w,h-top()):b);
 }
 PanelGeometry.Bounds bounds(Entry e){FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)e.dialog.panel.getLayoutParams();return new PanelGeometry.Bounds(p.leftMargin,p.topMargin,p.width,p.height);}
 void apply(Entry e,PanelGeometry.Bounds r){
  int w=workspace.getWidth(),h=workspace.getHeight();if(w<=0||h<=0)return;
  var b=PanelGeometry.clamp(r,w,h,top(),dp(220),dp(150));
  if(!e.maximized){if(e.anchor.equals("left"))b=new PanelGeometry.Bounds(0,b.y(),b.w(),b.h());if(e.anchor.equals("right"))b=new PanelGeometry.Bounds(w-b.w(),b.y(),b.w(),b.h());if(e.anchor.equals("bottom"))b=new PanelGeometry.Bounds(b.x(),h-b.h(),b.w(),b.h());}
  FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(b.w(),b.h());p.leftMargin=b.x();p.topMargin=b.y();e.dialog.panel.setLayoutParams(p);
 }
 void save(Entry e){if(workspace.getWidth()<=0)return;String p=pref(e);var b=e.maximized&&e.normal!=null?e.normal:bounds(e);prefs.edit().putInt(p+"x",b.x()).putInt(p+"y",b.y()).putInt(p+"w",b.w()).putInt(p+"h",b.h()).putString(p+"anchor",e.anchor).putBoolean(p+"pin",e.pinned).putBoolean(p+"max",e.maximized).putBoolean(p+"min",e.minimized).apply();}
 void remove(Entry e,boolean callback){workspace.removeView(e.dialog.panel);entries.remove(e.dialog.panelKey);if(callback)e.dialog.floatingClosed();if(Objects.equals(focused,e.dialog.panelKey))focused=null;}
 void rememberOpen(){prefs.edit().putString("open",String.join("|",entries.keySet())).apply();}
 void close(SeqDialog d){Entry e=entries.get(d.panelKey);if(e==null||e.dialog!=d)return;save(e);remove(e,true);rememberOpen();if(auto&&entries.isEmpty()){collapsed=true;configure();}else refresh();}
 void minimize(Entry e){e.minimized=!e.minimized;e.dialog.panel.setVisibility(e.minimized?View.GONE:View.VISIBLE);if(!e.minimized)focus(e);else if(Objects.equals(focused,e.dialog.panelKey))focused=null;save(e);refresh();}
 boolean back(){Entry e=entries.get(focused);if(e!=null&&!e.minimized){minimize(e);return true;}var list=new ArrayList<>(entries.values());for(int i=list.size()-1;i>=0;i--)if(!list.get(i).minimized){minimize(list.get(i));return true;}return false;}
 void maximize(Entry e){if(e.pinned)return;if(!e.maximized)e.normal=bounds(e);e.maximized=!e.maximized;apply(e,e.maximized?new PanelGeometry.Bounds(0,top(),workspace.getWidth(),workspace.getHeight()-top()):e.normal);save(e);}
 void options(Entry e){SeqDialog d=new SeqDialog(s,"Panel · "+e.dialog.heading.getText(),true);d.grid(List.of(SeqDialog.card(e.pinned?"Desfijar":"Fijar","params",()->{e.pinned=!e.pinned;save(e);}),SeqDialog.card("Anclar izquierda","prev",()->anchor(e,"left")),SeqDialog.card("Anclar derecha","next",()->anchor(e,"right")),SeqDialog.card("Anclar abajo","tracks",()->anchor(e,"bottom")),SeqDialog.card("Libre","tracks",()->anchor(e,"free")),SeqDialog.card("Cerrar","stop",()->close(e.dialog)),SeqDialog.card("Antes","prev",()->reorder(e,-1)),SeqDialog.card("Después","next",()->reorder(e,1))),2);d.showWindow();}
 void anchor(Entry e,String a){e.anchor=a;apply(e,bounds(e));save(e);}
 void reorder(Entry e,int shift){int i=order.indexOf(e.dialog.panelKey),j=i+shift;if(i>=0&&j>=0&&j<order.size()){Collections.swap(order,i,j);persistOrder();refresh();}}
 void persistOrder(){prefs.edit().putString("order",String.join("|",order)).apply();}
 final class Drag implements View.OnTouchListener{
  final Entry e;final boolean resize;float x,y;PanelGeometry.Bounds start;String oldAnchor;boolean active;
  Drag(Entry e,boolean resize){this.e=e;this.resize=resize;}
  public boolean onTouch(View v,MotionEvent m){
   switch(m.getActionMasked()){
    case MotionEvent.ACTION_DOWN->{focus(e);if(e.pinned||e.maximized)return true;x=m.getRawX();y=m.getRawY();active=true;start=bounds(e);oldAnchor=e.anchor;return true;}
    case MotionEvent.ACTION_MOVE->{if(active){int dx=Math.round(m.getRawX()-x),dy=Math.round(m.getRawY()-y);if(!resize)e.anchor="free";apply(e,resize?new PanelGeometry.Bounds(start.x(),start.y(),start.w()+dx,start.h()+dy):new PanelGeometry.Bounds(start.x()+dx,start.y()+dy,start.w(),start.h()));}return true;}
    case MotionEvent.ACTION_UP->{if(active)save(e);active=false;return true;}
    case MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_POINTER_DOWN->{if(active){e.anchor=oldAnchor;apply(e,start);}active=false;return true;}
   }return true;
  }
 }
 TextView chip(String t,boolean active){TextView v=new TextView(s);v.setText(t);v.setTextSize(13*s.appearance.current.textScale()/100f);v.setGravity(Gravity.CENTER);v.setTextColor(s.appearance.current.color(active?"accent":"text"));v.setMinWidth(dp(46));v.setMinHeight(dp(42));v.setPadding(dp(6),0,dp(6),0);return v;}
 void refresh(){
  bar.removeAllViews();bar.setBackgroundColor(s.appearance.current.color("surface"));boolean side=!edge.equals("bottom");
  TextView launcher=chip(collapsed?"▴":"◈",false);launcher.setContentDescription("Dock · abrir herramientas");launcher.setOnClickListener(v->{if(collapsed){collapsed=false;configure();}else s.screen.menu();});launcher.setOnLongClickListener(v->{settings();return true;});bar.addView(launcher,side?new LinearLayout.LayoutParams(-1,dp(46)):new LinearLayout.LayoutParams(dp(48),-1));
  if(collapsed)return;
  LinearLayout items=new LinearLayout(s);items.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);items.setGravity(Gravity.CENTER);
  for(String key:order){Entry e=entries.get(key);if(e==null)continue;String title=e.dialog.heading.getText().toString();TextView v=chip((e.minimized?"○ ":"● ")+(labels?title.split(" · ")[0]:title.substring(0,Math.min(2,title.length()))),!e.minimized);v.setContentDescription(title+(e.minimized?", minimizado":", visible"));v.setMaxLines(side?2:1);v.setOnClickListener(a->minimize(e));v.setOnLongClickListener(a->{options(e);return true;});final float[] begin={0};v.setOnTouchListener((a,m)->{if(m.getActionMasked()==MotionEvent.ACTION_DOWN)begin[0]=side?m.getRawY():m.getRawX();if(m.getActionMasked()==MotionEvent.ACTION_UP){float delta=(side?m.getRawY():m.getRawX())-begin[0];if(Math.abs(delta)>dp(40)){reorder(e,delta>0?1:-1);return true;}}return false;});items.addView(v,side?new LinearLayout.LayoutParams(-1,dp(48)):new LinearLayout.LayoutParams(-2,-1));}
  if(side){ScrollView sc=new ScrollView(s);sc.setFillViewport(true);sc.addView(items);bar.addView(sc,new LinearLayout.LayoutParams(-1,0,1));}else{HorizontalScrollView sc=new HorizontalScrollView(s);sc.setFillViewport(true);sc.addView(items);bar.addView(sc,new LinearLayout.LayoutParams(0,-1,1));}
  TextView gear=chip("⚙",false);gear.setContentDescription("Configurar Dock");gear.setOnClickListener(v->settings());bar.addView(gear,side?new LinearLayout.LayoutParams(-1,dp(46)):new LinearLayout.LayoutParams(dp(48),-1));
 }
 void restorePrevious()throws Exception{
  for(String key:previousOpen.split("\\|")){
   if(entries.containsKey(key))continue;Studio.Action a=switch(key){
    case "menu"->s.screen::menu;case "chords"->s.composition::chords;case "arp"->s.composition::arp;
    case "rhythm"->s.rhythm::menu;case "swing"->()->s.rhythm.settings(false);case "humanizer"->()->s.rhythm.settings(true);case "generative"->s.rhythm::generative;
    case "arranger"->s.arranger::menu;case "automation"->s.automationUi::menu;case "production"->s.production::menu;case "connect"->s.connect::menu;case "universe"->s.universe::menu;case "live"->s.universe::live;default->null;};
   if(a!=null){boolean min=prefs.getBoolean(orientation()+"."+key+".min",false);s.safe(a);Entry e=entries.get(key);if(e!=null&&min&&!e.minimized)minimize(e);}
  }
 }
 void settings(){SeqDialog d=new SeqDialog(s,"Dock · disposición",true);d.paragraph("Borde reservado, no tapa la cuadrícula. Mantén un icono para fijar, anclar o cerrar.");d.grid(List.of(SeqDialog.caption("Abajo","","",edge.equals("bottom"),()->{edge="bottom";configure();settings();}),SeqDialog.caption("Izquierda","","",edge.equals("left"),()->{edge="left";configure();settings();}),SeqDialog.caption("Derecha","","",edge.equals("right"),()->{edge="right";configure();settings();}),SeqDialog.card("Recuperar paneles anteriores","tracks",this::restorePrevious),SeqDialog.card("Restablecer posiciones","home",()->{for(Entry e:entries.values()){String p=pref(e);SharedPreferences.Editor ed=prefs.edit();for(String k:List.of("x","y","w","h","anchor","pin","max","min"))ed.remove(p+k);ed.apply();restore(e);} }),SeqDialog.card("Densidad 80%","params",()->{density=80;configure();settings();}),SeqDialog.card("Densidad 100%","params",()->{density=100;configure();settings();}),SeqDialog.card("Densidad 120%","params",()->{density=120;configure();settings();})),3);d.toggle("Mostrar nombres",labels,on->{labels=on;configure();});d.toggle("Auto-ocultar sin paneles",auto,on->{auto=on;collapsed=on&&entries.isEmpty();configure();});d.toggle("Contraer Dock",collapsed,on->{collapsed=on;configure();});d.showWindow();}
 void closeAll(){for(Entry e:new ArrayList<>(entries.values())){save(e);remove(e,true);}rememberOpen();refresh();}
 void shutdown(){rememberOpen();for(Entry e:new ArrayList<>(entries.values())){save(e);remove(e,true);}}
}
