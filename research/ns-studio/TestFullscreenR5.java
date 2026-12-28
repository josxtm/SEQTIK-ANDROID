package org.mwave.seqtik.soundlab;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import android.content.res.AssetManager;
import android.content.Context;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestFullscreenR5 {
    private Studio open()throws Exception{
        var c=Robolectric.buildActivity(Studio.class);
        Studio a=c.get();
        AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new java.io.File("out/ui.zip").getAbsolutePath());
        c.setup();return a;
    }
    @Test public void initialToggleAndReturn()throws Exception{
        Studio a=open();
        a.getPreferences(Context.MODE_PRIVATE).edit().clear().commit();
        a.fullscreen=true;
        a.applyFullscreen();
        assertTrue(a.isFullscreen());
        a.toggleFullscreen();
        assertFalse(a.isFullscreen());
        a.onWindowFocusChanged(false);
        a.onWindowFocusChanged(true);
        assertFalse(a.getPreferences(Context.MODE_PRIVATE).getBoolean("fullscreen",true));
        a.toggleFullscreen();
        assertTrue(a.isFullscreen());
        assertTrue(a.getPreferences(Context.MODE_PRIVATE).getBoolean("fullscreen",false));
        a.onWindowFocusChanged(true);
        assertTrue(a.isFullscreen());
    }
    @Test public void preferencePersists()throws Exception{
        Studio a=open();
        a.getPreferences(Context.MODE_PRIVATE).edit().putBoolean("fullscreen",false).commit();
        Studio b=open();
        assertFalse(b.isFullscreen());
        b.toggleFullscreen();
        assertTrue(b.isFullscreen());
        assertTrue(open().isFullscreen());
    }
}
