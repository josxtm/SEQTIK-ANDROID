package org.mwave.seqtik.soundlab;
import android.content.Intent;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestRecentSafR12{
 @Test public void actualExternalRecentAndUnavailableFolder()throws Exception{
  try(TestProjectAndroidR10.Fixture f=new TestProjectAndroidR10.Fixture()){
   f.a.project.bpm=135;f.a.saveAs();TestProjectAndroidR10.choice(0);assertTrue(TestProjectAndroidR10.dialog().accept.performClick());
   var r=Shadows.shadowOf(f.a).getNextStartedActivityForResult();assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,r.intent.getAction());
   f.result(r,TestProjectAndroidR10.TREE_A);TestProjectAndroidR10.enter("Mi reciente");
   TestProjectManagerAndroidR12.drain(f.a);
   var rec=f.a.projects.recents();assertEquals("Mi reciente.seq",rec.get(0).file());assertNotNull(rec.get(0).tree());assertEquals(135,f.a.project.bpm);
   f.a.newProject();assertEquals(120,f.a.project.bpm);f.a.projects.recentMenu();TestProjectAndroidR10.choice(0);
   assertEquals(135,f.a.project.bpm);assertTrue(f.a.projectLocation.contains("Music/Sessions QA"));
   f.p.roots.remove(TestProjectAndroidR10.A);f.a.projects.recentMenu();TestProjectAndroidR10.choice(0);assertEquals(135,f.a.project.bpm);
   assertTrue(TestProjectAndroidR10.dialog().heading.getText().toString().contains("Carpeta no disponible"));
   System.out.println("PASS actual SAF recent reopens verified project, unavailable root rejected without changing project");
  }
 }
}
