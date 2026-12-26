package org.mwave.seqtik.soundlab;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static android.provider.DocumentsContract.*;
import static org.mwave.seqtik.soundlab.SoundContract.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE,shadows={R4Test.Proc.class,R4Test.OS.class})
public class R4Test {
    @Implements(android.os.Process.class)
    public static class Proc extends ShadowProcess {
        @Implementation public static boolean is64Bit(){return true;}
    }
    @Implements(android.system.Os.class)
    public static class OS {
        @Implementation public static long sysconf(int key){return 4096;}
    }
    static final Uri A=buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:Documents/SEQTIK PCM");
    static final Uri B=buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:Música/2026/Tomas #1");
    static final int RW=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
    Lab a;
    Provider provider;
    static class Provider extends ContentProvider {
        Map<String,File> files=new HashMap<>();
        boolean missing,readonly;
        @Override public boolean onCreate(){return true;}
        @Override public String getType(Uri u){return Document.MIME_TYPE_DIR;}
        @Override public Cursor query(Uri u,String[] cols,String sel,String[] args,String order){
            MatrixCursor c=new MatrixCursor(cols);
            String parent=getTreeDocumentId(u);
            if(u.getLastPathSegment().equals("children")){
                for(String id:files.keySet())if(id.startsWith(parent+"/"))c.addRow(new Object[]{id});
            }else if(!missing)c.addRow(new Object[]{parent,Document.MIME_TYPE_DIR,readonly?0:Document.FLAG_DIR_SUPPORTS_CREATE});
            return c;
        }
        @Override public Bundle call(String method,String arg,Bundle in){
            if(!"android:createDocument".equals(method))throw new AssertionError(method);
            Uri base=in.getParcelable("uri");
            String id=getDocumentId(base)+"/"+in.getString(Document.COLUMN_DISPLAY_NAME);
            File file=new File(getContext().getCacheDir(),UUID.randomUUID().toString());
            assertNull(files.put(id,file));
            Bundle out=new Bundle();out.putParcelable("uri",buildDocumentUriUsingTree(base,id));return out;
        }
        @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
            return ParcelFileDescriptor.open(files.get(getDocumentId(u)),ParcelFileDescriptor.parseMode(mode));
        }
        @Override public int update(Uri u,ContentValues v,String s,String[] args){throw new AssertionError();}
        @Override public int delete(Uri u,String s,String[] args){throw new AssertionError();}
        @Override public Uri insert(Uri u,ContentValues v){throw new AssertionError();}
    }
    @Before public void init(){
        ShadowBuild.setProduct("T60_Pro_EEA");
        ShadowBuild.setSupported64BitAbis(new String[]{"arm64-v8a"});
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED);
        ShadowEnvironment.setIsExternalStorageEmulated(true);
        ShadowEnvironment.setExternalStorageRemovable(Environment.getExternalStorageDirectory(),false);
        a=Robolectric.buildActivity(Lab.class).setup().get();
        ProviderInfo pi=new ProviderInfo();pi.authority=LOCAL_AUTHORITY;pi.packageName="android";pi.name="Storage";
        pi.applicationInfo=new ApplicationInfo();pi.applicationInfo.packageName="android";
        pi.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;
        PackageInfo pkg=new PackageInfo();pkg.packageName="android";pkg.applicationInfo=pi.applicationInfo;
        pkg.signatures=new android.content.pm.Signature[]{new android.content.pm.Signature("abcd")};
        shadowOf(a.getPackageManager()).installPackage(pkg);
        shadowOf(a.getPackageManager()).addOrUpdateProvider(pi);
        provider=new Provider();provider.attachInfo(a,pi);
        ShadowContentResolver.registerProviderInternal(LOCAL_AUTHORITY,provider);
    }
    boolean has(View v,String label){
        if(v instanceof TextView t&&t.getText().toString().contains(label))return true;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)if(has(g.getChildAt(i),label))return true;
        return false;
    }
    String saved(){return a.getSharedPreferences("destination",0).getString("tree",null);}
    @Test public void existingAndNew(){
        for(Uri u:List.of(A,B,buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:Samples"))){
            a.pick(true);var i=shadowOf(a).getNextStartedActivityForResult().intent;
            assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,i.getAction());
            assertTrue(i.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
            assertEquals(RW,i.getFlags()&RW);
            assertNotEquals(0,i.getFlags()&Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            a.onActivityResult(1,Activity.RESULT_OK,new Intent().setData(u).addFlags(RW));
            assertEquals(u.toString(),saved());
            assertTrue(has(a.getWindow().getDecorView(),Library.path(u)));
        }
    }
    @Test public void providers(){
        for(Uri u:List.of(buildTreeDocumentUri("com.google.android.apps.docs.storage","primary:Documents"),
            buildTreeDocumentUri(LOCAL_AUTHORITY,"ABCD-1234:Music"),buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:x/../y"),
            buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:/absolute"),buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:x//y"),
            Uri.parse("https://remote/tree/primary%3Ax"),Uri.parse(A+"?query"),buildDocumentUri(LOCAL_AUTHORITY,"primary:x")))
            assertThrows(IllegalArgumentException.class,()->Library.idOf(u));
    }
    @Test public void persistChangeRecover(){
        a.chooseFolder(A,RW);
        var journal=a.getSharedPreferences("pilot-"+Policy.digest(A.toString()),0);
        journal.edit().putString("job","local-test-id").commit();
        a.chooseFolder(B,RW);
        assertFalse(a.getSharedPreferences("pilot-"+Policy.digest(B.toString()),0).contains("job"));
        a=Robolectric.buildActivity(Lab.class).setup().get();
        assertTrue(has(a.getWindow().getDecorView(),Library.path(B)));
        a.chooseFolder(A,RW);
        assertTrue(has(a.getWindow().getDecorView(),"diario pendiente"));
        assertTrue(journal.contains("job"));
    }
    @Test public void failedSwitchKeepsPrevious(){
        a.chooseFolder(A,RW);
        a.onActivityResult(1,Activity.RESULT_CANCELED,null);
        assertThrows(IllegalArgumentException.class,()->a.chooseFolder(B,1));
        provider.readonly=true;
        assertThrows(IllegalArgumentException.class,()->a.chooseFolder(B,RW));
        provider.readonly=false;provider.missing=true;
        assertThrows(IllegalArgumentException.class,()->a.chooseFolder(B,RW));
        assertEquals(A.toString(),saved());
    }
    @Test public void revoked(){
        a.chooseFolder(A,RW);
        a.getContentResolver().releasePersistableUriPermission(A,RW);
        a.showFolder();
        assertTrue(has(a.getWindow().getDecorView(),"Permiso persistente"));
        assertThrows(IllegalArgumentException.class,()->new Library(a,true,A));
        a.chooseFolder(A,RW);Library.access(a,A);
    }
    @Test public void active(){
        Bundle j=new Bundle();j.putString("action","scan");a.submit(j);
        assertThrows(IllegalArgumentException.class,()->a.pick(true));
        assertThrows(IllegalArgumentException.class,()->a.chooseFolder(A,RW));
        a.cancel();a.chooseFolder(B,RW);
    }
    @Test public void readWriteAndRescan()throws Exception{
        a.chooseFolder(A,RW);
        Library lib=new Library(a,true,A);
        String name="qa-test.json";byte[] data="{}".getBytes();
        assertArrayEquals(data,lib.put(name,data));
        assertThrows(IllegalArgumentException.class,()->lib.put(name,data));
        a.chooseFolder(B,RW);
        Library second=new Library(a,true,B);second.scan();assertTrue(second.children.isEmpty());
        a.chooseFolder(A,RW);
        Library restored=new Library(a,true,A);restored.scan();
        assertArrayEquals(data,restored.get(name,2));
    }
}
