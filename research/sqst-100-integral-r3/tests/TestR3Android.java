package org.mwave.seqtik.soundlab;
import android.content.*;import android.content.pm.ProviderInfo;import android.net.Uri;import android.os.*;import android.provider.DocumentsContract;
import java.io.*;import java.nio.file.*;import org.junit.*;import org.junit.runner.RunWith;
import org.robolectric.*;import org.robolectric.annotation.*;import org.robolectric.shadows.*;
import static org.junit.Assert.*;import static org.robolectric.shadows.ShadowContentResolver.registerProviderInternal;
import static org.mwave.seqtik.soundlab.TestProjectManagerAndroidR12.*;import static org.mwave.seqtik.soundlab.TestCompositionAndroidR13.*;
import static org.mwave.seqtik.soundlab.TestBackupAndroidR9.*;
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestR3Android{
 static class R3Provider extends TestBackupAndroidR9.LocalProvider{
  boolean collide,failWrite,failFinal;
  R3Provider(Path d)throws Exception{super(d);}
  @Override public Bundle call(String method,String arg,Bundle extras){
   if(method.equals("android:renameDocument")||method.equals("android:deleteDocument")){
    Uri src=extras.getParcelable("uri",Uri.class);String id=DocumentsContract.getDocumentId(src);
    try{
     Path p=file(id);
     if(method.equals("android:deleteDocument")){Files.delete(p);return new Bundle();}
     String name=extras.getString("android:displayName");if(name==null)name=extras.getString(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
     Path dest=p.resolveSibling(name);if(collide){Files.write(dest,new byte[]{9},StandardOpenOption.CREATE_NEW);throw new IOException("collision");}
     Files.move(p,dest);String doc=id.substring(0,id.lastIndexOf('/')+1)+name;
     Bundle out=new Bundle();out.putParcelable("uri",DocumentsContract.buildDocumentUriUsingTree(src,doc));return out;
    }catch(IOException e){throw new IllegalStateException(e);}
   }
   return super.call(method,arg,extras);
  }
  @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
   String id=DocumentsContract.getDocumentId(uri);
   if(failWrite&&mode.equals("w")&&id.endsWith(".tmp"))throw new FileNotFoundException("injected write failure");
   if(failFinal&&mode.equals("r")&&id.endsWith("Uncertain.seq"))throw new FileNotFoundException("injected final read");
   return super.openFile(uri,mode);
  }
 }
 static void rejected(Studio.Action a)throws Exception{try{a.run();fail("expected rejection");}catch(Exception good){}}
 @Test public void actualSafProviderTransaction()throws Exception{
  try(TestProjectManagerAndroidR12.Fixture f=new TestProjectManagerAndroidR12.Fixture()){
   var local=new R3Provider(Files.createTempDirectory("seqtik-r3-saf"));ProviderInfo info=new ProviderInfo();info.authority=AUTH;local.attachInfo(f.a,info);registerProviderInternal(AUTH,local);
   var store=new ProjectBackupUi.Saf(f.a.getContentResolver(),TREE_A);byte[] bytes=f.a.project.save().getBytes("UTF-8");
   store.publishSeq("Safe.seq",bytes);assertArrayEquals(bytes,Files.readAllBytes(local.roots.get(A).resolve("Safe.seq")));
   rejected(()->store.publishSeq("Safe.seq",new byte[]{7}));assertArrayEquals(bytes,Files.readAllBytes(local.roots.get(A).resolve("Safe.seq")));
   local.failWrite=true;rejected(()->store.publishSeq("Fail.seq",bytes));local.failWrite=false;assertFalse(Files.exists(local.roots.get(A).resolve("Fail.seq")));
   local.collide=true;rejected(()->store.publishSeq("Race.seq",bytes));local.collide=false;assertArrayEquals(new byte[]{9},Files.readAllBytes(local.roots.get(A).resolve("Race.seq")));
   local.failFinal=true;rejected(()->store.publishSeq("Uncertain.seq",bytes));local.failFinal=false;assertArrayEquals(bytes,Files.readAllBytes(local.roots.get(A).resolve("Uncertain.seq")));
   try(var files=Files.list(local.roots.get(A))){assertEquals(0,files.filter(p->p.getFileName().toString().endsWith(".tmp")).count());}
   assertNull(f.a.output);assertNull(f.a.audition);System.out.println("PASS actual Android SAF API / injected local provider: publish, race, write failure, uncertain final, stage cleanup");
  }
 }
 @Test public void actualUiGatesAndCandidateStatus()throws Exception{
  try(TestProjectManagerAndroidR12.Fixture f=new TestProjectManagerAndroidR12.Fixture()){
   lane(f);String before=f.a.project.save();f.a.instrument();boolean found=false;
   for(var v:TestProjectManagerAndroidR12.dialog().choices)if(v.getContentDescription().toString().startsWith("PCM · importar WAV local")){found=true;assertFalse(v.isEnabled());}
   assertTrue(found);capture(TestProjectManagerAndroidR12.dialog(),"r3-instrument-gate");
   choose("Biblioteca / DOCK");choose("CS-1");assertNull(TestProjectManagerAndroidR12.dialog().accept);capture(TestProjectManagerAndroidR12.dialog(),"r3-cs1-candidate");
   assertEquals(before,f.a.project.save());assertNull(f.a.output);System.out.println("PASS real view: PCM import gated outside tablet, CS-1 remains non-selectable");
  }
 }
}
