package org.mwave.seqtik.soundlab;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.io.ByteArrayInputStream;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static org.mwave.seqtik.soundlab.SoundContract.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=36,manifest=Config.NONE)
public class Api36Test {
    Lab a;
    @Before public void init(){
        a=Robolectric.buildActivity(Lab.class).setup().get();
        assertEquals(36,Build.VERSION.SDK_INT);
    }
    TextView find(View v,String label){
        if(v instanceof TextView t && t.getText().toString().contains(label))return t;
        if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            TextView found=find(g.getChildAt(i),label);
            if(found!=null)return found;
        }
        return null;
    }
    TextView view(String label){
        TextView t=find(a.getWindow().getDecorView(),label);
        assertNotNull(label,t);
        return t;
    }
    @Test public void coldStart(){
        assertFalse(((CheckBox)view("Soy el propietario")).isChecked());
        assertTrue(view("Seleccionar FWSC").performClick());
        var next=shadowOf(a).getNextStartedActivityForResult();
        assertEquals(2,next.requestCode);
        assertEquals(Intent.ACTION_OPEN_DOCUMENT,next.intent.getAction());
        assertEquals("*/*",next.intent.getType());
        assertTrue(next.intent.hasCategory(Intent.CATEGORY_OPENABLE));
        assertTrue(next.intent.getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
        assertEquals(0,next.intent.getFlags()&Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        assertFalse(next.intent.hasExtra(DocumentsContract.EXTRA_INITIAL_URI));
    }
    @Test public void folderIsSeparate(){
        a.pick(true);
        var next=shadowOf(a).getNextStartedActivityForResult();
        assertEquals(1,next.requestCode);
        assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE,next.intent.getAction());
        a.onActivityResult(1,Activity.RESULT_OK,new Intent().setData(DocumentsContract.buildTreeDocumentUri(LOCAL_AUTHORITY,"primary:Download")));
        view("Elige Documents/");
        a.pick(false);
        assertEquals(2,shadowOf(a).getNextStartedActivityForResult().requestCode);
    }
    @Test public void diagnostics(){
        a.onActivityResult(2,Activity.RESULT_CANCELED,null);
        view("Selección cancelada");
        a.onActivityResult(2,Activity.RESULT_OK,null);
        view("no devolvió");
        view("Analizar Felucca").performClick();
        view("valida primero");
        a.onActivityResult(2,Activity.RESULT_OK,new Intent().setData(Uri.parse("content://cloud/document/123")).addFlags(1));
        view("archivo local mediante Archivos");
    }
    Uri provider(String authority,String id){
        ProviderInfo pi=new ProviderInfo();
        pi.authority=authority;pi.packageName="test.documents";pi.name="TestProvider";
        pi.applicationInfo=new ApplicationInfo();pi.applicationInfo.packageName=pi.packageName;
        pi.applicationInfo.flags=ApplicationInfo.FLAG_SYSTEM;
        var pm=shadowOf(a.getPackageManager());
        pm.addOrUpdateProvider(pi);
        ResolveInfo r=new ResolveInfo();r.providerInfo=pi;
        pm.addResolveInfoForIntent(new Intent("android.content.action.DOCUMENTS_PROVIDER"),r);
        return DocumentsContract.buildDocumentUri(authority,id);
    }
    @Test public void downloadsReadOnlyCallback(){
        Uri uri=provider(Policy.DOWNLOADS,"msf:123");
        a.onActivityResult(2,Activity.RESULT_OK,new Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        view("Conectando al servicio local");
        a.onNullBinding(null);
        view("Servicio detenido");
        a.pick(false);
    }
    @Test public void invalidFirmwareAndNoTree() throws Exception {
        Uri uri=provider(LOCAL_AUTHORITY,"primary:Download/test.fwsc");
        shadowOf(a.getContentResolver()).registerInputStream(uri,new ByteArrayInputStream(new byte[5]));
        Bundle result=importFile(uri);
        assertFalse(result.getBoolean("verified"));
        assertTrue(result.toString(),result.getString("text").contains("5 bytes"));
    }
    Bundle importFile(Uri uri)throws Exception{
        Worker w=Robolectric.buildService(Worker.class).create().get();
        Bundle job=new Bundle();job.putString("action","import");job.putString("fw",uri.toString());
        java.util.concurrent.atomic.AtomicReference<Bundle> result=new java.util.concurrent.atomic.AtomicReference<>();
        Message m=Message.obtain(null,1);m.setData(job);
        m.replyTo=new Messenger(new Handler(Looper.getMainLooper(),reply->{
            if(reply.what==3)result.set(reply.getData());
            return true;
        }));
        new Messenger(w.onBind(new Intent())).send(m);
        for(int i=0;i<200 && result.get()==null;i++){
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        assertNotNull(result.get());
        return result.get();
    }
    @Test public void originalDownloads() throws Exception {checkImport(Policy.DOWNLOADS,"msf:124");}
    @Test public void originalDocuments() throws Exception {checkImport(LOCAL_AUTHORITY,"primary:Documents/FM1/original.fwsc");}
    @Test public void originalInternal() throws Exception {checkImport(LOCAL_AUTHORITY,"primary:Firmware/custom-name.bin");}
    void checkImport(String authority,String id)throws Exception{
        byte[] fw=java.nio.file.Files.readAllBytes(java.nio.file.Path.of(System.getenv("FWSC")));
        Uri u=provider(authority,id);
        shadowOf(a.getContentResolver()).registerInputStream(u,new ByteArrayInputStream(fw));
        Worker w=Robolectric.buildService(Worker.class).create().get();
        shadowOf(a.getApplication()).setComponentNameAndServiceForBindService(
            new ComponentName(a,Worker.class),w.onBind(new Intent()));
        a.onActivityResult(2,Activity.RESULT_OK,new Intent().setData(u).addFlags(1));
        for(int i=0;i<200 && find(a.getWindow().getDecorView(),"SHA-256 correcto")==null;i++){
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(10);
        }
        view("610286 bytes · SHA-256 correcto");
        view("Analizar Felucca").performClick();
        view("Confirma primero la declaración");
        assertTrue(a.getContentResolver().getPersistedUriPermissions().isEmpty());
    }
    @Test public void shaFailureOnRightSize() throws Exception {
        Uri u=provider(Policy.DOWNLOADS,"123");
        shadowOf(a.getContentResolver()).registerInputStream(u,new ByteArrayInputStream(new byte[Policy.SIZE]));
        Exception e=assertThrows(Exception.class,()->Library.firmware(a,u));
        assertTrue(e.toString(),e.getMessage().contains("SHA-256 incorrecto"));
    }
}
