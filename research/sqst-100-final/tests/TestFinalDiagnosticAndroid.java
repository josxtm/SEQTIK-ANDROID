package org.mwave.seqtik.soundlab;
import android.widget.TextView;
import android.view.View;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestFinalDiagnosticAndroid {
  static TextView find(android.view.View v,String text){
    if(v instanceof TextView t&&t.getText().toString().equals(text))return t;
    if(v instanceof android.view.ViewGroup g)for(int i=0;i<g.getChildCount();i++){TextView t=find(g.getChildAt(i),text);if(t!=null)return t;}
    return null;
  }
  @Test public void actualResourcesConfirmationAndSealedState()throws Exception{
    try(Fixture f=new Fixture()){
      Studio a=f.a;String before=a.project.save();a.metrics();
      SeqDialog d=dialog();assertEquals("Recursos · SEQTIK STUDIO",d.heading.getText().toString());
      TextView v=find(d.body,"Diagnóstico DSP 008 · sin audio");assertNotNull(v);assertTrue(v.isEnabled());assertTrue(v.performClick());
      assertEquals("DSP 008 · diagnóstico sellado",dialog().heading.getText().toString());assertNotNull(dialog().accept);
      // Cancel the physical-only diagnostic on this host. No ART load or DSP context.
      dialog().dismiss();assertEquals(before,a.project.save());assertNull(a.output);assertNull(a.audition);
      assertFalse(Dsp008Catalog.AUDIO_ADMITTED);
      assertEquals(10,a.engines.size());assertEquals(62,a.sounds.size());
      System.out.println("PASS actual Android resources UI, explicit diagnostic confirmation, cancellation, unchanged project and gates.");
    }
  }
}
