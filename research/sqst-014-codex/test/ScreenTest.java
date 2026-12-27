package org.mwave.seqtik.soundlab;
import android.view.*;
import android.graphics.*;
import android.widget.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE)
public class ScreenTest {
    void shot(int width,int height,String name)throws Exception{
        org.robolectric.shadows.ShadowStatFs.registerStats(android.os.Environment.getExternalStorageDirectory(),1000000,900000,900000);
        Lab a=Robolectric.buildActivity(Lab.class).setup().get();
        assertFalse(((Button)getField(a,"primary")).isEnabled());render(a,width,height,name);
    }
    static void render(Lab a,int width,int height,String name)throws Exception{
        View root=((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
        root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        root.layout(0,0,width,height);
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        root.jumpDrawablesToCurrentState();root.draw(new Canvas(b));
        try(var f=new FileOutputStream("evidence/r6/"+name+".png")){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,f));}
        b.recycle();
    }
    @Test @Config(qualifiers="w1280dp-h800dp-land-hdpi") public void landscape()throws Exception{shot(1920,1200,"horizontal");}
    @Test @Config(qualifiers="w800dp-h1280dp-port-hdpi") public void portrait()throws Exception{shot(1200,1920,"vertical");}
}
