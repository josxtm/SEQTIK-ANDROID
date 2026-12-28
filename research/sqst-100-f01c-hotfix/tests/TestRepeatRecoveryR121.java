package org.mwave.seqtik.soundlab;
import android.app.Dialog;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import java.nio.file.*;
import java.util.*;
import static org.junit.Assert.*;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestRepeatRecoveryR121 {
  @Test public void sameDraftCanBeRecoveredAgainAfterReopeningWithoutOverwrite()throws Exception{
    byte[] expected; String session; long sequence; Path saved; java.nio.file.attribute.FileTime savedTime;
    try(Fixture first=new Fixture()){
      first.change(137);first.a.newProject();drain(first.a);
      DraftStore.Draft draft=store(first.a).scan().drafts().get(0);
      expected=draft.snapshot().project();session=draft.session();sequence=draft.sequence();
      first.a.projects.recover(draft,"Recuperado");drain(first.a);drain(first.a);
      saved=first.a.getFilesDir().toPath().resolve("Recuperado.seq");
      assertArrayEquals(expected,Files.readAllBytes(saved));assertEquals(137,first.a.project.bpm);
      savedTime=Files.getLastModifiedTime(saved);
      assertArrayEquals(expected,store(first.a).reread(session,sequence).snapshot().project());
    }
    try(Fixture second=new Fixture()){
      assertEquals(120,second.a.project.bpm);
      Dialog d=ShadowDialog.getLatestDialog();if(d!=null&&d.isShowing())d.dismiss();
      DraftStore.Draft again=store(second.a).reread(session,sequence);
      second.a.projects.recover(again,"Recuperado");drain(second.a);drain(second.a);
      assertEquals("Repeated recovery must open the verified existing copy",137,second.a.project.bpm);
      assertArrayEquals(expected,second.a.project.save().getBytes("UTF-8"));
      assertArrayEquals(expected,Files.readAllBytes(saved));
      assertEquals("Existing copy must not be rewritten",savedTime,Files.getLastModifiedTime(saved));
      assertArrayEquals(expected,store(second.a).reread(session,sequence).snapshot().project());
      assertFalse(second.a.projects.dirty());
      assertEquals("Recuperado.seq",second.a.projects.recents().get(0).file());
    }
  }
  @Test public void recoverCurrentDraftWithoutRetiringIt()throws Exception{
    try(Fixture f=new Fixture()){
      f.change(146); f.a.projects.observeAt(android.os.SystemClock.elapsedRealtime(),true);drain(f.a);
      var draft=store(f.a).scan().drafts().get(0);
      f.a.projects.recover(draft,"Recuperado mismo");drain(f.a);drain(f.a);
      assertEquals(146,f.a.project.bpm);
      assertArrayEquals(draft.snapshot().project(),store(f.a).reread(draft.session(),draft.sequence()).snapshot().project());
    }
  }
}
