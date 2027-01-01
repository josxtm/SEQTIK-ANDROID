package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.view.*;
import android.graphics.*;
import java.io.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Render {
 static void shot(View v,String name)throws Exception{
  for(int j=0;j<3;j++){v.requestLayout();v.measure(1073741824+1920,1073741824+1200);v.layout(0,0,1920,1200);}
  Bitmap b=Bitmap.createBitmap(1920,1200,Bitmap.Config.ARGB_8888);v.draw(new Canvas(b));
  try(FileOutputStream f=new FileOutputStream(name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,f);}b.recycle();
 }
 @Test public void views() throws Exception{
  Studio s=Robolectric.buildActivity(Studio.class).create().get();
  s.dock.closeAll();
  org.json.JSONArray catalog=new org.json.JSONObject(java.nio.file.Files.readString(java.nio.file.Path.of("stage/assets/catalog.json"))).getJSONArray("engines");
  for(int i=0;i<catalog.length();i++){
    org.json.JSONObject engine=catalog.getJSONObject(i);int id=engine.getInt("engineId");
    s.engines.put(id,engine.getString("name"));org.json.JSONArray presets=engine.getJSONArray("presets");
    for(int j=0;j<presets.length();j++)s.sounds.put(id*256+presets.getJSONObject(j).getInt("presetId"),presets.getJSONObject(j).getString("name"));
  }
  Assert.assertEquals(62,s.sounds.size());
  for(int i=0;i<6;i++)for(int j=0;j<8;j++)s.project.tracks.get(i).notes.add(new Plan.Note(960*j,480,88,java.util.List.of(i==0?36:60+i)));
  String project=s.project.save();
  String[] names={"Tracks","Piano","Drums","Keys","Mixer"};
  for(int k:StyleFace.ORDER){
   s.appearance.selectStyle(k);s.appearance.restore();
   Assert.assertEquals(k,s.appearance.style);
   for(int m=0;m<5;m++){
    s.lane=m==2?0:1;s.screen.roll.mode=m;
    shot(s.dock.root,"shots/"+k+names[m]);
    Assert.assertTrue(s.screen.zones.stream().anyMatch(z->z.help()!=null&&z.help().startsWith("Stop")));
   }
   s.screen.roll.mode=0;
   s.appearance.styles();shot(s.dock.root,"shots/"+k+"Styles");
   SeqDialog d=s.dock.entries.get("hybrid-styles").dialog;
   Assert.assertTrue(d.choices.get(0).getContentDescription().toString().contains("MONOCHROME"));
   Assert.assertTrue(d.choices.get(0).getHeight()>=d.dp(48));
   s.dock.closeAll();s.pads.menu();shot(s.dock.root,"shots/"+k+"Pad");s.dock.closeAll();
   int id=20*256;
   ParameterPanel.menu(s,"BASS303",ParameterPanel.dsp(id,Dsp008Catalog.get(id).params().stream().mapToInt(p->p.def()).toArray()),-1,(p,v)->{});
   shot(s.dock.root,"shots/"+k+"DSP");s.dock.minimize(s.dock.entries.get("parameters"));shot(s.dock.root,"shots/"+k+"Dock");s.dock.closeAll();
   Assert.assertEquals(project,s.project.save());System.out.println("PASS "+k+" 9 views");
  }
  for(int density:new int[]{80,100,120}){
    s.appearance.selectStyle(6);
    s.appearance.activate(s.appearance.current.metrics(density,125,0));
    s.appearance.styles();
    SeqDialog d=s.dock.entries.get("hybrid-styles").dialog;
    for(int width:new int[]{280,470,610}){
     View panel=d.panel;
     for(int n=0;n<3;n++){
      panel.measure(1073741824+d.dp(width),1073741824+d.dp(325));panel.layout(0,0,d.dp(width),d.dp(325));
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
     }
     Assert.assertEquals(0,d.scroll.getScrollY());
     Assert.assertTrue(d.choices.get(0).getHeight()>=d.dp(48));
     Assert.assertTrue(d.choices.get(0).getWidth()>=d.dp(48));
     Assert.assertTrue(d.choices.get(0).getWidth()>=d.dp(width-35));
     Assert.assertTrue(d.choices.get(8).getParent()!=null);
     System.out.println("PASS selector "+density+"% text125 width "+width+"dp height325dp");
    }
    s.dock.closeAll();
  }
  Output owner=new Output(s,s.project);s.output=owner;owner.loop=s.loop=true;
  for(int i=0;i<9;i++)for(int j=0;j<9;j++){
   s.appearance.selectStyle(i);s.appearance.styles();
   SeqDialog d=s.dock.entries.get("hybrid-styles").dialog;
   int index=0;while(StyleFace.ORDER[index]!=j)index++;
   s.screen.touchRegion=2;s.screen.zoomDrag=true;
   Assert.assertTrue(d.choices.get(index).performClick());
   Assert.assertEquals(j,s.appearance.style);
   if(i!=j){Assert.assertFalse(s.screen.zoomDrag);Assert.assertEquals(-1,s.screen.touchRegion);}
   Assert.assertSame(owner,s.output);Assert.assertTrue(s.loop&&owner.loop&&!owner.stop&&!owner.pause);
   Assert.assertEquals(project,s.project.save());s.dock.closeAll();
  }
  s.output=null;System.out.println("PASS 81 clicks and ownership PLAY/LOOP flags, audio thread never started");
 }
}
