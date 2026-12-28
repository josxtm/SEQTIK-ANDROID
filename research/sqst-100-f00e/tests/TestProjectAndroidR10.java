package org.mwave.seqtik.soundlab;
import android.app.*;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.content.res.AssetManager;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static android.provider.DocumentsContract.Document.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=36,manifest=Config.NONE,qualifiers="w1280dp-h800dp-land-hdpi")
public class TestProjectAndroidR10 {
 static final String AUTH=ProjectBackupUi.AUTH, A="primary:Music/Sessions QA", B="ABCD-1234:Copias";
 static final Uri TREE_A=DocumentsContract.buildTreeDocumentUri(AUTH,A),TREE_B=DocumentsContract.buildTreeDocumentUri(AUTH,B);
 static class LocalProvider extends ContentProvider{
  final Map<String,Path> roots=new HashMap<>();
  final Map<String,String> mimes=new HashMap<>();
  boolean failReceipt=false,renameNext=false;int writes=0,creates=0;
  LocalProvider(Path d)throws Exception{roots.put(A,Files.createDirectory(d.resolve("primary")));roots.put(B,Files.createDirectory(d.resolve("sd")));roots.put("primary:Documents/Proyecto",Files.createDirectory(d.resolve("home")));}
  public boolean onCreate(){return true;}
  String canon(String id){return BackupTransfer.canonicalDocId(id);}
  Path root(String id){Path p=roots.get(canon(id));if(p==null)throw new IllegalArgumentException("unknown root");return p;}
  Path file(String id)throws FileNotFoundException{
   String a=canon(id);for(String root:roots.keySet())if(a.startsWith(root+"/")){
    String n=a.substring(root.length()+1);if(n.contains("/")||n.isEmpty())throw new FileNotFoundException();return roots.get(root).resolve(n);
   }throw new FileNotFoundException();
  }
  MatrixCursor cursor(String[] projection){return new MatrixCursor(projection==null?new String[]{COLUMN_DOCUMENT_ID,COLUMN_DISPLAY_NAME,COLUMN_MIME_TYPE}:projection);}
  void row(MatrixCursor c,String id,String name,String mime){Object[] vals=new Object[c.getColumnCount()];String[] p=c.getColumnNames();for(int i=0;i<p.length;i++){if(p[i].equals(COLUMN_DOCUMENT_ID))vals[i]=id;else if(p[i].equals(COLUMN_DISPLAY_NAME))vals[i]=name;else if(p[i].equals(COLUMN_MIME_TYPE))vals[i]=mime;}c.addRow(vals);}
  @Override public Cursor query(Uri uri,String[] projection,String sel,String[] args,String sort){
   MatrixCursor c=cursor(projection);String id=DocumentsContract.getDocumentId(uri);
   if(uri.getLastPathSegment().equals("children")){
    try(var files=Files.list(root(id))){files.sorted().forEach(p->{String n=p.getFileName().toString();String doc=canon(id)+"/"+n;row(c,doc,n,mimes.getOrDefault(doc,"application/octet-stream"));});}
    catch(IOException e){throw new RuntimeException(e);}
   }else if(roots.containsKey(canon(id)))row(c,canon(id),"Folder",MIME_TYPE_DIR);
   return c;
  }
  @Override public Bundle call(String method,String arg,Bundle extras){
   if(method.equals("android:renameDocument")){
    Uri from=extras.getParcelable("uri",Uri.class);String name=extras.getString(COLUMN_DISPLAY_NAME);
    String id=DocumentsContract.getDocumentId(from);Path old;try{old=file(id);Files.move(old,old.resolveSibling(name));}catch(IOException e){throw new RuntimeException(e);}
    String doc=id.substring(0,id.lastIndexOf('/')+1)+name;Bundle b=new Bundle();b.putParcelable("uri",DocumentsContract.buildDocumentUriUsingTree(from,doc));return b;
   }
   if(!method.equals("android:createDocument"))return super.call(method,arg,extras);
   Uri parent=extras.getParcelable("uri",Uri.class);String id=DocumentsContract.getDocumentId(parent);
   String name=extras.getString(COLUMN_DISPLAY_NAME);
   if(failReceipt&&name.endsWith(".receipt"))throw new IllegalStateException("injected marker write failure");
   if(renameNext){renameNext=false;name="renamed-"+name;}
   Path p=root(id).resolve(name);
   try{Files.createFile(p);}catch(IOException e){throw new RuntimeException(e);}
   String doc=canon(id)+"/"+name;mimes.put(doc,extras.getString(COLUMN_MIME_TYPE));creates++;
   Bundle out=new Bundle();out.putParcelable("uri",DocumentsContract.buildDocumentUriUsingTree(parent,doc));return out;
  }
  @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
   Path p=file(DocumentsContract.getDocumentId(uri));
   if(mode.equals("w"))writes++;
   return ParcelFileDescriptor.open(p.toFile(),mode.equals("w")?ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE:ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public String getType(Uri u){return "application/octet-stream";}
  public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
  public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
  public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 }
 static SeqDialog dialog(){Dialog d=ShadowDialog.getLatestDialog();assertTrue(d instanceof SeqDialog);assertTrue(d.isShowing());return (SeqDialog)d;}
 static void choice(int i){assertTrue(dialog().choices.get(i).performClick());}
 static ProjectBackupUi ui(Studio a)throws Exception{var f=Studio.class.getDeclaredField("projectBackupUi");f.setAccessible(true);return (ProjectBackupUi)f.get(a);}
 static void waitIo(Studio a)throws Exception{
  var u=ui(a);var f=ProjectBackupUi.class.getDeclaredField("running");f.setAccessible(true);Future<?> task=(Future<?>)f.get(u);assertNotNull(task);task.get(20,TimeUnit.SECONDS);Shadows.shadowOf(Looper.getMainLooper()).idle();
 }
 static class Fixture implements AutoCloseable{
  final org.robolectric.android.controller.ActivityController<Studio> c;
  final Studio a;final LocalProvider p;
  Fixture()throws Exception{
   c=Robolectric.buildActivity(Studio.class);a=c.get();
   AssetManager.class.getMethod("addAssetPath",String.class).invoke(a.getAssets(),new File("out/ui.zip").getAbsolutePath());c.setup();
   assertEquals(62,a.sounds.size());a.screen.roll.listen=false;
   p=new LocalProvider(Files.createTempDirectory("seqtik-r10-saf-provider"));
   ProviderInfo info=new ProviderInfo();info.authority=AUTH;info.exported=true;
   p.attachInfo(a,info);ShadowContentResolver.registerProviderInternal(AUTH,p);
   a.project.tracks.get(0).notes.add(new Plan.Note(120,240,64,List.of(60)));
   a.project.tracks.get(0).volume=73;
  }
  ShadowActivity.IntentForResult pick(boolean export){
   a.projectBackups();choice(export?0:2);assertTrue(dialog().accept.performClick());
   var opened=Shadows.shadowOf(a).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,opened.intent.getAction());assertTrue(opened.intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
   return opened;
  }
  void result(ShadowActivity.IntentForResult r,Uri tree){
   a.onActivityResult(r.requestCode,Activity.RESULT_OK,new Intent().setData(tree).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
  }
  public void close(){Dialog d=ShadowDialog.getLatestDialog();if(d!=null&&d.isShowing())d.dismiss();c.pause().stop().destroy();}
 }
 static String onlyId(LocalProvider p,String root)throws Exception{
  try(var stream=Files.list(p.root(root))){var list=stream.map(x->x.getFileName().toString()).filter(x->x.endsWith(".receipt")).toList();assertEquals(1,list.size());return list.get(0).replace(".receipt","");}
 }
 static android.widget.EditText editText(android.view.View v){
  if(v instanceof android.widget.EditText)return (android.widget.EditText)v;
  if(v instanceof android.view.ViewGroup g)for(int i=0;i<g.getChildCount();i++){var e=editText(g.getChildAt(i));if(e!=null)return e;}return null;
 }
 static void enter(String text){SeqDialog d=dialog();var e=editText(d.getWindow().getDecorView());assertNotNull(e);e.setText(text);assertTrue(d.accept.performClick());}
 @Test public void saveAsAndOpenLocalWithRememberedFolder()throws Exception{
  try(Fixture f=new Fixture()){
   byte[] original=f.a.project.save().getBytes(java.nio.charset.StandardCharsets.UTF_8);
   f.a.saveAs();choice(0);assertTrue(dialog().accept.performClick());var r=Shadows.shadowOf(f.a).getNextStartedActivityForResult();
   assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,r.intent.getAction());f.result(r,TREE_A);enter("Mi canción");
   Path seq=f.p.root(A).resolve("Mi canción.seq");assertArrayEquals(original,Files.readAllBytes(seq));
   assertTrue(f.a.projectLocation.contains("Music/Sessions QA"));assertEquals("Mi canción",f.a.slot);
   assertArrayEquals(original,Files.readAllBytes(f.a.getFilesDir().toPath().resolve("Mi canción.seq")));
   // A second Save cannot truncate the external original.
   f.a.project.bpm=140;f.a.files(true);choice(0);enter("Mi canción");
   assertArrayEquals(original,Files.readAllBytes(seq));
   f.a.files(true);choice(0);enter("Mi canción toma 2");assertTrue(Files.exists(f.p.root(A).resolve("Mi canción toma 2.seq")));
   f.a.files(false);choice(0);assertTrue(dialog().accept.performClick());var open=Shadows.shadowOf(f.a).getNextStartedActivityForResult();
   assertEquals(TREE_A,open.intent.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI,Uri.class));f.result(open,TREE_A);choice(1);
   // alphabetical first/second may differ; verify exact chosen project.
   assertTrue(f.a.projectLocation.contains(".seq"));assertEquals(120,f.a.project.bpm);
   System.out.println("PASS API36 Save As, no overwrite, repeated destination, open local project");
  }
 }
 @Test public void oldUuidBackupIntoIndependentPrivateRoot()throws Exception{
  try(Fixture f=new Fixture()){
   byte[] original=f.a.project.save().getBytes();Path temp=Files.createTempDirectory("r10-legacy");Path zip=temp.resolve("old.zip");
   var pb=new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),f.a.sounds.keySet(),Plan::wav,ProjectBackupUi::syncAndroidDir);
   pb.export(f.a.getFilesDir().toPath(),original,"Proyecto histórico","org.mwave.seqtik.nativestudio.r9",zip);String id=pb.inspect(zip).id();
   var store=new ProjectBackupUi.Saf(f.a.getContentResolver(),TREE_A);BackupTransfer.publish(store,zip,id);
   f.result(f.pick(false),TREE_A);waitIo(f.a);choice(0);enter("Histórico recuperado");waitIo(f.a);
   assertArrayEquals(original,Files.readAllBytes(f.a.getFilesDir().toPath().resolve("Histórico recuperado.seq")));
   Path separate=Files.createTempDirectory("other-app-private-root");Path received=temp.resolve("received.zip");String receivedId=BackupTransfer.recoverNamed(store,received,id);assertEquals(id,receivedId);
   var other=new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),f.a.sounds.keySet(),Plan::wav,ProjectBackupUi::syncAndroidDir);
   var restored=other.restore(separate,other.inspect(received),"Otro aplicativo",ProjectBackup.NO_FAULT);assertArrayEquals(original,Files.readAllBytes(restored));
   try{other.restore(separate,other.inspect(received),"Otro aplicativo",ProjectBackup.NO_FAULT);fail("overwrite");}catch(IOException expected){}
   System.out.println("PASS legacy UUID with verified human title; independent private storage and no overwrite");
  }
 }
 @Test public void parameterCardsRetainOriginalIndices()throws Exception{
  try(Fixture f=new Fixture()){
   f.a.requested=-1;Output o=new Output(f.a,f.a.project);f.a.output=o;
   String[] labels=new String[16];labels[2]="0,127,33,Control A";labels[6]="0,127,66,Control B";
   f.a.parameters(o,labels);assertEquals(2,dialog().choices.size());
   choice(1);assertTrue(dialog().heading.getText().toString().contains("Control B"));assertTrue(dialog().accept.performClick());
   assertEquals(66,f.a.track().params[6]);assertEquals(Plan.Track.DEFAULT,f.a.track().params[1]);
   System.out.println("PASS omitted unavailable controls, original parameter index preserved");
  }
 }
 @Test public void actualActivityExportImportTwoFolders()throws Exception{
  try(Fixture f=new Fixture()){
   byte[] original=f.a.project.save().getBytes(java.nio.charset.StandardCharsets.UTF_8);
   Path orig=f.a.getFilesDir().toPath().resolve("Original.seq");Files.write(orig,original);
   f.result(f.pick(true),TREE_A);waitIo(f.a);String id=onlyId(f.p,A);
   assertEquals(2,f.p.writes);
   var other=f.pick(true);assertEquals(TREE_A,other.intent.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI,Uri.class));f.result(other,TREE_B);waitIo(f.a);String id2=onlyId(f.p,B);assertNotEquals(id,id2);
   var rec=f.pick(false);assertEquals(TREE_B,rec.intent.getParcelableExtra(DocumentsContract.EXTRA_INITIAL_URI,Uri.class));f.result(rec,TREE_A);waitIo(f.a);choice(0);enter("Restaurado QA");waitIo(f.a);
   Path saved=f.a.getFilesDir().toPath().resolve("Restaurado QA.seq");
   if(!Files.exists(saved))for(var l:ShadowLog.getLogsForTag("SeqtikBackup")){System.out.println("BACKUP "+l.msg);if(l.throwable!=null)l.throwable.printStackTrace(System.out);}assertTrue("restored file present; check platform dir sync",Files.exists(saved));assertArrayEquals(original,Files.readAllBytes(saved));assertArrayEquals(original,Files.readAllBytes(orig));
   assertEquals(f.a.project.save(),new String(original,java.nio.charset.StandardCharsets.UTF_8));assertEquals(4,f.p.writes);
   System.out.println("PASS API36 real Studio dialogs -> SAF ContentResolver -> provider fixture -> seal -> recovery, alternate root, hint, original preserved");
  }
 }
 @Test public void providerRejectsOverwriteCloudRenameAndPartialReceipt()throws Exception{
  try(Fixture f=new Fixture()){
   var local=Files.createTempDirectory("r9-real-saf");var pb=new ProjectBackup(Set.of(Plan.DSP,Pin.R1,Plan.R2,Plan.NS006),f.a.sounds.keySet(),Plan::wav,ProjectBackupUi::syncAndroidDir);
   Path z=local.resolve("backup.zip");pb.export(f.a.getFilesDir().toPath(),f.a.project.save().getBytes(),"Fixture",f.a.getPackageName(),z);String id=pb.inspect(z).id();
   var s=new ProjectBackupUi.Saf(f.a.getContentResolver(),TREE_A);BackupTransfer.publish(s,z,id);
   try{BackupTransfer.publish(s,z,id);fail("duplicate accepted");}catch(IOException expected){}
   assertArrayEquals(Files.readAllBytes(z),Files.readAllBytes(f.p.root(A).resolve(id+".zip")));
   f.p.failReceipt=true;var sd=new ProjectBackupUi.Saf(f.a.getContentResolver(),TREE_B);
   try{BackupTransfer.publish(sd,z,id);fail("partial seal accepted");}catch(Exception expected){}assertEquals(0,sd.receipts().length);f.p.failReceipt=false;
   // Same UUID in another local folder may have unsealed orphan; not overwritten.
   try{BackupTransfer.publish(sd,z,id);fail("orphan overwritten");}catch(IOException expected){}
   var home=DocumentsContract.buildTreeDocumentUri(AUTH,"home:Proyecto");
   var h=new ProjectBackupUi.Saf(f.a.getContentResolver(),home);f.p.renameNext=true;
   try{BackupTransfer.publish(h,z,id);fail("rename accepted");}catch(IOException expected){}assertEquals(0,h.receipts().length);
   try{new ProjectBackupUi.Saf(f.a.getContentResolver(),DocumentsContract.buildTreeDocumentUri("com.google.android.apps.docs.storage","primary:Music"));fail();}catch(IOException expected){}
   assertTrue(ProjectBackupUi.initialFolder(f.a.getPreferences(Activity.MODE_PRIVATE))==null);
   System.out.println("PASS API36 provider boundary: duplicate unchanged, receipt failure unsealed, rename rejected, cloud rejected, home accepted");
  }
 }
}
