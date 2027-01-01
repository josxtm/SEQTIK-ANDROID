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
 final Studio s;final FrameLayout root,workspace;final LinearLayout bar;final FrameLayout dockFrame;final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();final ArrayList<String> order=new ArrayList<>();
 String edge;boolean labels,collapsed,auto;int density,opacity;String focused;final String previousOpen;
 final SharedPreferences prefs;
 static final int MAX=8;
 static final class Entry{SeqDialog dialog;boolean minimized,pinned,maximized;String anchor="free",parent;PanelGeometry.Bounds normal;Entry(SeqDialog d){dialog=d;}}
 PanelDock(Studio s,Desk desk){
  this.s=s;prefs=s.getSharedPreferences("smart-panels",0);
  previousOpen=prefs.getString("open","");edge=prefs.getString("edge","bottom");if(!Set.of("bottom","left","right").contains(edge))edge="bottom";
  labels=prefs.getBoolean("labels",false);opacity=Math.max(60,Math.min(100,prefs.getInt("opacity",94)));collapsed=prefs.getBoolean("collapsed",false);auto=prefs.getBoolean("auto",false);density=Math.max(80,Math.min(120,prefs.getInt("density",100)));
  String raw=prefs.getString("order","");for(String k:raw.split("\\|"))if(k.matches("[A-Za-z0-9_-]{1,32}")&&!order.contains(k))order.add(k);
  root=new FrameLayout(s);workspace=new FrameLayout(s);workspace.addView(desk,new FrameLayout.LayoutParams(-1,-1));
  bar=new LinearLayout(s);bar.setGravity(Gravity.CENTER);dockFrame=new FrameLayout(s);dockFrame.addView(bar,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
  root.addView(workspace,new FrameLayout.LayoutParams(-1,-1));root.addView(dockFrame,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
  configure();workspace.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot){for(var e:entries.values())restore(e);}});
  root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)positionDock();});
 }
 int dp(float x){return Math.max(1,Math.round(x*s.getResources().getDisplayMetrics().density));}
 int usableHeight(){return Math.max(1,workspace.getHeight()-StyleGeometry.of(s.appearance.style).insetBottom(workspace.getHeight()));}
 int top(){return Math.min(workspace.getHeight()-1,Math.max(dp(48),Math.round(workspace.getHeight()*StyleGeometry.of(s.appearance.style).bands[StyleGeometry.BODY].y()/720)));}
 String orientation(){return s.getResources().getConfiguration().orientation==2?"land":"port";}
 String pref(Entry e){return orientation()+"."+e.dialog.panelKey+".";}
 void configure(){
  bar.setOrientation(edge.equals("bottom")?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
  prefs.edit().putInt("opacity",opacity).putString("edge",edge).putBoolean("labels",labels).putBoolean("collapsed",collapsed).putBoolean("auto",auto).putInt("density",density).apply();refresh();
 }
 int dockSize(){return entries.isEmpty()?0:dp(HybridLayout.dockReserveDp(entries.size(),labels,density));}
 void positionDock(){
  boolean side=!edge.equals("bottom"),present=!entries.isEmpty();int reserve=present?dockSize():0;
  root.setBackgroundColor(s.appearance.current.color("background"));workspace.setBackgroundColor(s.appearance.current.color("background"));
  var w=(FrameLayout.LayoutParams)workspace.getLayoutParams();int left=edge.equals("left")?reserve:0,right=edge.equals("right")?reserve:0,bottom=side?0:reserve;
  if(w.leftMargin!=left||w.rightMargin!=right||w.bottomMargin!=bottom){w.setMargins(left,0,right,bottom);workspace.setLayoutParams(w);}
  int major=dp(Math.max(48,Math.round((labels?58:48)*density/100f))*entries.size()+8);
  int limit=side?root.getHeight():root.getWidth();if(limit>0)major=Math.min(major,limit);
  int width=side?reserve:major,height=side?major:reserve;
  int gravity=side?(edge.equals("left")?Gravity.LEFT:Gravity.RIGHT)|Gravity.CENTER_VERTICAL:Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
  var p=(FrameLayout.LayoutParams)dockFrame.getLayoutParams();
  if(p.width!=width||p.height!=height||p.gravity!=gravity){p.width=width;p.height=height;p.gravity=gravity;dockFrame.setLayoutParams(p);}
  dockFrame.setVisibility(present?View.VISIBLE:View.GONE);
 }
 boolean show(SeqDialog d){
  if(entries.size()>=MAX&&!entries.containsKey(d.panelKey)){s.msg("Máximo "+MAX+" paneles; cierra uno");return false;}
  Entry old=entries.get(d.panelKey);String parent=navigationParent!=null&&entries.containsKey(navigationParent)?navigationParent:old==null?null:old.parent;navigationParent=null;if(Objects.equals(parent,d.panelKey))parent=null;for(String k=parent;k!=null;){if(k.equals(d.panelKey)){parent=old==null?null:old.parent;break;}Entry ancestor=entries.get(k);k=ancestor==null?null:ancestor.parent;}int scroll=old==null?0:old.dialog.scroll.getScrollY();
  if(old!=null){save(old);remove(old,true);}Entry e=new Entry(d);e.parent=parent;entries.put(d.panelKey,e);if(parent!=null&&!parent.equals(d.panelKey)){Entry from=entries.get(parent);if(from!=null&&!from.minimized)minimize(from);}
  if(!order.contains(d.panelKey)){if(order.size()>=64)order.remove(0);order.add(d.panelKey);persistOrder();}
  d.panel.setClickable(true);d.panel.setFocusableInTouchMode(true);d.panel.setElevation(dp(3));
  FrameLayout.LayoutParams start=new FrameLayout.LayoutParams(dp(420),dp(360));start.topMargin=Math.max(0,top());workspace.addView(d.panel,start);d.panel.setVisibility(View.VISIBLE);
  d.panel.post(()->{if(entries.get(d.panelKey)==e){restore(e);d.scroll.scrollTo(0,scroll);focus(e);}});
  d.panel.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN)focus(e);return true;});
  TextView handle=d.heading;handle.setContentDescription("Asa: mover "+d.heading.getText());handle.setOnTouchListener(new Drag(e,false));
  d.panelControls(e,this);focus(e);rememberOpen();refresh();return true;
 }
 void focus(Entry e){if(Objects.equals(focused,e.dialog.panelKey))return;if(focused!=null&&focused.equals("performance-pad"))s.pads.cancel();focused=e.dialog.panelKey;e.dialog.panel.bringToFront();refresh();}
 void restore(Entry e){
  int w=workspace.getWidth(),h=usableHeight();if(w<=0||h<=0)return;String p=pref(e);int wantW=Math.max(dp(160),Math.min(w-dp(12),dp(StyleGeometry.of(s.appearance.style).panelWidth(e.dialog.panelKey))));
  int measuredW=Math.max(dp(120),Math.min(w-dp(12),prefs.getInt(p+"w",wantW)));
  int inner=Math.max(dp(80),measuredW-e.dialog.panel.getPaddingLeft()-e.dialog.panel.getPaddingRight());
  e.dialog.body.measure(View.MeasureSpec.makeMeasureSpec(inner,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  int chrome=e.dialog.measuredChrome(inner);
  int wantH=HybridLayout.clampPanelHeight(e.dialog.body.getMeasuredHeight(),chrome+dp(4),h-top()-dp(8),dp(150));
  if("performance-pad".equals(e.dialog.panelKey))wantH=Math.min(h-top()-dp(4),Math.max(dp(380),Math.round(wantW*.70f)));
  var b=new PanelGeometry.Bounds(prefs.getInt(p+"x",Math.max(0,(w-wantW)/2)),prefs.getInt(p+"y",top()+Math.max(dp(4),(h-top()-wantH)/2)),prefs.getInt(p+"w",Math.min(w-dp(12),wantW)),prefs.getInt(p+"h",wantH));
  e.anchor=prefs.getString(p+"anchor","free");e.pinned=prefs.getBoolean(p+"pin",false);e.normal=b;e.maximized=prefs.getBoolean(p+"max",false);
  apply(e,e.maximized?new PanelGeometry.Bounds(0,top(),w,h-top()):b);
 }
 PanelGeometry.Bounds bounds(Entry e){FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)e.dialog.panel.getLayoutParams();return new PanelGeometry.Bounds(p.leftMargin,p.topMargin,p.width,p.height);}
 void apply(Entry e,PanelGeometry.Bounds r){
  int w=workspace.getWidth(),h=usableHeight();if(w<=0||h<=0)return;
  boolean pad="performance-pad".equals(e.dialog.panelKey);
  boolean assign="pad-assign".equals(e.dialog.panelKey);
  int minW=pad?dp(400):assign?dp(420):dp(294),minH=pad?dp(196+48*PadLayout.rows(s.pads.bank==null?16:s.pads.bank.pads().size())):assign?dp(452):dp(150);
  var b=PanelGeometry.clamp(r,w,h,top(),minW,minH);
  if(!e.maximized){if(e.anchor.equals("left"))b=new PanelGeometry.Bounds(0,b.y(),b.w(),b.h());if(e.anchor.equals("right"))b=new PanelGeometry.Bounds(w-b.w(),b.y(),b.w(),b.h());if(e.anchor.equals("bottom"))b=new PanelGeometry.Bounds(b.x(),h-b.h(),b.w(),b.h());}
  FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(b.w(),b.h());p.leftMargin=b.x();p.topMargin=b.y();e.dialog.panel.setLayoutParams(p);
 }
 void save(Entry e){if(workspace.getWidth()<=0)return;String p=pref(e);var b=e.maximized&&e.normal!=null?e.normal:bounds(e);prefs.edit().putInt(p+"x",b.x()).putInt(p+"y",b.y()).putInt(p+"w",b.w()).putInt(p+"h",b.h()).putString(p+"anchor",e.anchor).putBoolean(p+"pin",e.pinned).putBoolean(p+"max",e.maximized).putBoolean(p+"min",e.minimized).apply();}
 void remove(Entry e,boolean callback){workspace.removeView(e.dialog.panel);entries.remove(e.dialog.panelKey);if(callback)e.dialog.floatingClosed();if(Objects.equals(focused,e.dialog.panelKey))focused=null;}
 void rememberOpen(){prefs.edit().putString("open",String.join("|",entries.keySet())).apply();}
 String navigationParent;
 void navigate(String parent,Studio.Action action)throws Exception{String before=navigationParent;navigationParent=parent;try{action.run();}finally{navigationParent=before;}}
 void close(SeqDialog d){Entry e=entries.get(d.panelKey);if(e==null||e.dialog!=d)return;String parent=e.parent;save(e);remove(e,true);Entry from=entries.get(parent);if(from!=null&&from.minimized)minimize(from);rememberOpen();refresh();}
 void minimize(Entry e){if(e.dialog.panelKey.equals("performance-pad")){s.pads.cancel();s.stopPadAudition();}e.minimized=!e.minimized;e.dialog.panel.setVisibility(e.minimized?View.GONE:View.VISIBLE);if(!e.minimized)focus(e);else if(Objects.equals(focused,e.dialog.panelKey))focused=null;save(e);refresh();}
 void back(Entry e){String parent=e.parent;if(parent!=null&&entries.containsKey(parent)){close(e.dialog);}else minimize(e);}
 boolean back(){Entry e=entries.get(focused);if(e!=null&&!e.minimized){back(e);return true;}var list=new ArrayList<>(entries.values());for(int i=list.size()-1;i>=0;i--)if(!list.get(i).minimized){minimize(list.get(i));return true;}return false;}
 void maximize(Entry e){if(e.pinned)return;if(!e.maximized)e.normal=bounds(e);e.maximized=!e.maximized;apply(e,e.maximized?new PanelGeometry.Bounds(0,top(),workspace.getWidth(),usableHeight()-top()):e.normal);save(e);}
 void options(Entry e){SeqDialog d=new SeqDialog(s,"Panel · "+e.dialog.heading.getText(),true);d.grid(List.of(SeqDialog.card(e.pinned?"Desfijar":"Fijar","params",()->{e.pinned=!e.pinned;save(e);}),SeqDialog.card("Anclar izquierda","prev",()->anchor(e,"left")),SeqDialog.card("Anclar derecha","next",()->anchor(e,"right")),SeqDialog.card("Anclar abajo","tracks",()->anchor(e,"bottom")),SeqDialog.card("Libre","tracks",()->anchor(e,"free")),SeqDialog.card("Maximizar/restaurar","tracks",()->maximize(e)),SeqDialog.card("Ayuda","help",()->s.notice("Ayuda · "+e.dialog.heading.getText(),SmartHelp.example(e.dialog.panelKey).isBlank()?"Arrastra la cabecera para mover, minimiza desde el Dock.":SmartHelp.example(e.dialog.panelKey))),SeqDialog.card("Cerrar","stop",()->close(e.dialog)),SeqDialog.card("Antes","prev",()->reorder(e,-1)),SeqDialog.card("Después","next",()->reorder(e,1))),2);d.showWindow();}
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
 TextView chip(String t,boolean active){TextView v=new TextView(s);v.setText(t);v.setTypeface(android.graphics.Typeface.create(StyleFace.FONT[s.appearance.style],android.graphics.Typeface.BOLD));v.setTextSize(13*s.appearance.current.textScale()/100f);v.setGravity(Gravity.CENTER);v.setTextColor(s.appearance.current.color(active?"accent":"text"));v.setMinWidth(dp(46));v.setMinHeight(dp(42));v.setPadding(dp(6),0,dp(6),0);return v;}
 void reflowStyle(){for(Entry e:entries.values())apply(e,bounds(e));refresh();}
 void refresh(){
  bar.removeAllViews();boolean side=!edge.equals("bottom");
  positionDock();if(entries.isEmpty())return;
  GradientDrawable capsule=new GradientDrawable();int bg=s.appearance.current.color("surface");capsule.setColor((bg&0xffffff)|(Math.round(opacity*255/100f)<<24));capsule.setCornerRadius(dp(StyleGeometry.of(s.appearance.style).dialogRadius()+3));capsule.setStroke(dp(1),s.appearance.current.color("border"));bar.setBackground(capsule);bar.setPadding(dp(4),dp(3),dp(4),dp(3));
  LinearLayout items=new LinearLayout(s);items.setOrientation(side?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);items.setGravity(Gravity.CENTER);
  for(String key:order){Entry e=entries.get(key);if(e==null)continue;String title=e.dialog.heading.getText().toString();
   LinearLayout tile=new LinearLayout(s);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER);
   String icon=switch(key){case "chords","composition"->"chord";case "arp"->"play";case "rhythm"->"DRUM";case "performance-pad"->"pad";case "pad-settings"->"padconfig";case "pad-assign"->"edit";case "pad-banks"->"save";case "pad-quant"->"chord";case "drum-variant","drum-note"->"DRUM";case "swing","humanizer"->"PHASE";case "generative"->"NOISE";case "arranger","menu"->"tracks";case "automation"->"tracks";case "parameter","parameters"->"params";case "production"->"save";case "connect","universe"->"connect";case "live","resources","universe-status"->"resources";case "appearance","theme-editor","themes","theme-detail"->"theme";case "instrument"->"ANALOG";case "presets"->"pcm";case "catalog"->"open";case "spectrum"->"resources";case "tempo"->"params";case "track-picker","track-menu"->"tracks";case "hybrid-styles","color-wheel"->"theme";default->"edit";};
   SeqDialog.Icon v=e.dialog.new Icon(SeqDialog.card(title,icon,()->{}));int is=dp(Math.round(26*density/100f));tile.addView(v,new LinearLayout.LayoutParams(is,is));
   if(labels){TextView name=chip(title.split(" · ")[0],!e.minimized);name.setTextSize(8);name.setMinHeight(0);name.setMinWidth(0);name.setMaxLines(1);name.setPadding(0,0,0,0);tile.addView(name,new LinearLayout.LayoutParams(dp(54),dp(12)));}
   View dot=new View(s);GradientDrawable mark=new GradientDrawable();mark.setColor(e.minimized?Color.TRANSPARENT:s.appearance.current.color("accent"));if(e.minimized)mark.setStroke(dp(1),s.appearance.current.color("muted"));mark.setCornerRadius(dp(StyleGeometry.of(s.appearance.style).controlRadius()/3));dot.setBackground(mark);tile.addView(dot,new LinearLayout.LayoutParams(dp(4),dp(4)));
   tile.setContentDescription(title+(e.minimized?", minimizado":", visible"));tile.setOnClickListener(a->minimize(e));tile.setOnLongClickListener(a->{options(e);return true;});
   final float[] begin={0};tile.setOnTouchListener((a,m)->{if(m.getActionMasked()==MotionEvent.ACTION_DOWN)begin[0]=side?m.getRawY():m.getRawX();if(m.getActionMasked()==MotionEvent.ACTION_UP){float delta=(side?m.getRawY():m.getRawX())-begin[0];if(Math.abs(delta)>dp(40)){reorder(e,delta>0?1:-1);return true;}}return false;});
   int size=dp(Math.max(48,Math.round((labels?58:48)*density/100f)));items.addView(tile,new LinearLayout.LayoutParams(size,size));
  }
  if(side){ScrollView sc=new ScrollView(s);sc.setVerticalScrollBarEnabled(false);sc.addView(items);bar.addView(sc,new LinearLayout.LayoutParams(-2,-2));}else{HorizontalScrollView sc=new HorizontalScrollView(s);sc.setHorizontalScrollBarEnabled(false);sc.addView(items);bar.addView(sc,new LinearLayout.LayoutParams(-2,-2));}
 }
 void restorePrevious()throws Exception{
  for(String key:previousOpen.split("\\|")){
   if(entries.containsKey(key))continue;Studio.Action a=switch(key){
    case "menu"->s.screen::menu;case "composition"->s.composition::menu;case "resources"->s::metrics;case "chords"->s.composition::chords;case "arp"->s.composition::arp;
    case "rhythm"->s.rhythm::menu;case "swing"->()->s.rhythm.settings(false);case "humanizer"->()->s.rhythm.settings(true);case "generative"->s.rhythm::generative;
    case "arranger"->s.arranger::menu;case "automation"->s.automationUi::menu;case "production"->s.production::menu;case "connect"->s.connect::menu;case "universe"->s.universe::menu;case "live"->s.universe::live;case "performance-pad"->s.pads::menu;case "appearance"->s.appearance::menu;case "catalog"->s.catalogUi::menu;case "spectrum"->s.screen::spectrum;case "tempo"->()->TempoPanel.show(s);case "track-picker"->()->s.pickTrack(s.screen.roll::lane);case "instrument"->s::instrument;default->null;};
   if(a!=null){boolean min=prefs.getBoolean(orientation()+"."+key+".min",false);s.safe(a);Entry e=entries.get(key);if(e!=null&&min&&!e.minimized)minimize(e);}
  }
 }
 void settings(){SeqDialog d=new SeqDialog(s,"Dock · disposición",true);d.floating("dock-settings");d.paragraph("Margen mínimo, cápsula local; no tapa la cuadrícula. Mantén un icono para fijar, anclar o cerrar.");d.grid(List.of(SeqDialog.caption("Abajo","","",edge.equals("bottom"),()->{edge="bottom";configure();settings();}),SeqDialog.caption("Izquierda","","",edge.equals("left"),()->{edge="left";configure();settings();}),SeqDialog.caption("Derecha","","",edge.equals("right"),()->{edge="right";configure();settings();}),SeqDialog.card("Recuperar paneles anteriores","tracks",this::restorePrevious),SeqDialog.card("Restablecer posiciones","home",()->{for(Entry e:entries.values()){String p=pref(e);SharedPreferences.Editor ed=prefs.edit();for(String k:List.of("x","y","w","h","anchor","pin","max","min"))ed.remove(p+k);ed.apply();restore(e);} }),SeqDialog.card("Densidad 80%","params",()->{density=80;configure();settings();}),SeqDialog.card("Densidad 100%","params",()->{density=100;configure();settings();}),SeqDialog.card("Densidad 120%","params",()->{density=120;configure();settings();})),3);d.toggle("Mostrar nombres",labels,on->{labels=on;configure();});d.label("Opacidad 60–100%");SeekBar alpha=d.seek(60,100,opacity);d.add(alpha);alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){opacity=60+v;prefs.edit().putInt("opacity",opacity).apply();refresh();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});d.showWindow();}
 void closeAll(){for(Entry e:new ArrayList<>(entries.values())){save(e);remove(e,true);}rememberOpen();refresh();}
 void shutdown(){rememberOpen();for(Entry e:new ArrayList<>(entries.values())){save(e);remove(e,true);}}
}
