package org.mwave.seqtik.soundlab;
import android.view.*;
import android.widget.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestProjectMenuR12{
 static View find(View v,String label){
  if(v instanceof TextView t&&label.contentEquals(t.getText()))return t;
  if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),label);if(r!=null)return r;}
  return null;
 }
 static void tapLabel(String label){
  var d=TestProjectManagerAndroidR12.dialog();View v=find(d.getWindow().getDecorView(),label);assertNotNull(label,v);
  while(v!=null&&!v.isClickable())v=v.getParent() instanceof View group?group:null;
  assertNotNull(v);assertTrue(v.performClick());
 }
 @Test public void actualMenuReachableAndSettings()throws Exception{
  try(TestProjectManagerAndroidR12.Fixture f=new TestProjectManagerAndroidR12.Fixture()){
   f.a.screen.layout(0,0,1920,1200);f.change(136);f.a.screen.menu();tapLabel("Proyectos");
   SeqDialog d=TestProjectManagerAndroidR12.dialog();assertTrue(d.heading.getText().toString().contains("PROYECTOS"));
   for(String n:new String[]{"Nuevo","Abrir","Guardar","Guardar como","Recientes","Recuperar borrador","Copias locales","Autosave"})assertNotNull(n,find(d.getWindow().getDecorView(),n));
   tapLabel("Autosave");d=TestProjectManagerAndroidR12.dialog();assertEquals("Autosave local",d.heading.getText().toString());
   for(String n:new String[]{"15 s","30 s","60 s"})assertNotNull(n,find(d.getWindow().getDecorView(),n));
   tapLabel("60 s");assertEquals(60000,f.a.projects.interval());
   System.out.println("PASS real R12 main menu -> Project Manager -> Autosave 60s setting, all project actions visible");
  }
 }
}
