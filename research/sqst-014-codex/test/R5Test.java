package org.mwave.seqtik.soundlab;
import android.os.*;
import android.widget.*;
import java.util.*;
import org.junit.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;
import static org.mwave.seqtik.soundlab.BatchTest.*;

@Config(sdk=36,manifest=Config.NONE,shadows={R4Test.Proc.class,R4Test.OS.class})
public class R5Test extends R4Test {
    void select(){
        a.chooseFolder(A,RW);
        Bundle e=new Bundle();e.putString("flash",flash);e.putString("witness",witness);
        setField(a,"evidence",e);
        ((EditText)getField(a,"name")).setText(pilot.soundId());
        ((CheckBox)getField(a,"confirm")).setChecked(true);
        ((CheckBox)getField(a,"owner")).setChecked(true);
        setField(a,"approved",pilot.key());
    }
    @Test public void planAndRecovery(){
        select();a.savePlan(p);a.configure();
        assertTrue(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
        a=Robolectric.buildActivity(Lab.class).setup().get();
        assertTrue(has(a.getWindow().getDecorView(),"Plan local guardado"));
        select();
        assertThrows(IllegalArgumentException.class,()->a.scanBatch(true));
        a.scanBatch(false);
        Message m=Message.obtain(null,3);Bundle b=m.getData();
        b.putStringArrayList("keys",new ArrayList<>(List.of(pilot.key())));
        b.putStringArrayList("labels",new ArrayList<>(List.of("N60 V64")));
        b.putInt("code",5);a.receive(m);
        assertTrue(has(a.getWindow().getDecorView(),"5 pendientes"));
        a.chooseFolder(B,RW);
        assertThrows(IllegalArgumentException.class,()->a.cancelBatch());
        a.chooseFolder(A,RW);a.cancelBatch();
        assertThrows(IllegalArgumentException.class,()->a.scanBatch(false));
    }
    @Test public void workerGate(){
        Worker w=Robolectric.buildService(Worker.class).create().get();
        Bundle j=new Bundle();j.putString("action","capture");j.putBoolean("auto",true);
        try{
            var perform=Worker.class.getDeclaredMethod("perform",Bundle.class);
            perform.setAccessible(true);
            var e=assertThrows(java.lang.reflect.InvocationTargetException.class,()->perform.invoke(w,j));
            assertTrue(e.getCause().getMessage().contains("SQST-015"));
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
}
