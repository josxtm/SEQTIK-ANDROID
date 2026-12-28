// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
/** No static initializer. Only an admitted owner may open the candidate. */
final class NativeDockFx implements FxRack.Backend{
 private boolean loaded;
 private void load(){if(!loaded){System.loadLibrary("dockfx");loaded=true;}}
 public long open(int type){load();return create(type);}
 public boolean set(long h,int k,int v){return loaded&&parameter(h,k,v)==0;}
 public boolean process(long h,int[] lr,int frames){return loaded&&render(h,lr,frames)==0;}
 public void close(long h){if(loaded)destroy(h);}
 private static native long create(int type);
 private static native int parameter(long handle,int key,int value);
 private static native int render(long handle,int[] lr,int frames);
 private static native int destroy(long handle);
}
