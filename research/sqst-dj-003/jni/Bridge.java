package org.mwave.seqtik.lab;
import java.security.MessageDigest;

/** Experimental isolation-only bridge; never added to production app. External admission required. */
final class Bridge implements AutoCloseable {
 private static final String SHA="fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe";
 private static String hex(byte[] data){StringBuilder b=new StringBuilder(data.length*2);for(byte x:data){int n=x&255;b.append(Character.forDigit(n>>>4,16)).append(Character.forDigit(n&15,16));}return b.toString();}
 private long handle;
 private final long generation;
 private Bridge(byte[] fw,long gen) throws Exception {
  if(gen<1||fw.length!=610286||!SHA.equals(hex(MessageDigest.getInstance("SHA-256").digest(fw))))throw new IllegalArgumentException("pin");
  generation=gen;handle=nCreate(fw);if(handle==0)throw new IllegalStateException("boot");
 }
 // Deliberately no loadLibrary or public start path. Only an admitted lab runner may bind this.
 static Bridge afterAdmission(byte[] fw,long generation, Runnable externalGate) throws Exception {if(externalGate==null)throw new IllegalArgumentException("admission");externalGate.run();return new Bridge(fw.clone(),generation);}
 private void live(){if(handle==0)throw new IllegalStateException("closed");}
 synchronized int midi(long gen,int status,int a,int b){live();if(gen!=generation)return -6;if(status<128||status>191|| (status&240)!=128&&(status&240)!=144&&(status&240)!=176||a<0||a>127||b<0||b>127)return -1;return nMidi(handle,status,a,b);}
 synchronized int render(int frames,float[] interleaved){live();if(frames<1||frames>1024||interleaved.length<frames*2)throw new IllegalArgumentException("frames");return nRender(handle,frames,interleaved);}
 synchronized long[] diagnostics(){live();long[] d=new long[3];if(nDiag(handle,d)!=0)throw new IllegalStateException("diag");return d;}
 public synchronized void close(){if(handle!=0){long h=handle;handle=0;nClose(h);}}
 private static native long nCreate(byte[] fw);
 private static native int nMidi(long handle,int status,int a,int b);
 private static native int nRender(long handle,int frames,float[] interleaved);
 private static native int nDiag(long handle,long[] result);
 private static native void nClose(long handle);
}
