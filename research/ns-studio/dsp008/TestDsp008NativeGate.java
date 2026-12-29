// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.lang.reflect.*;
import java.nio.*;
public class TestDsp008NativeGate{
 public static void main(String[] args)throws Exception{
  System.load(args[0]); // guarded Linux test library only; no Android runtime or sound
  Class<?> c=Dsp008Bus.class;
  Method open=c.getDeclaredMethod("openNative",int.class);open.setAccessible(true);
  for(int k:new int[]{2,5,3,4})if((Long)open.invoke(null,k)!=-7L)throw new AssertionError("Native gate open");
  Method cmd=c.getDeclaredMethod("commandNative",long.class,int.class,int.class,int.class,int.class);cmd.setAccessible(true);
  if((Integer)cmd.invoke(null,1L,2,2,60,90)!=-7)throw new AssertionError("Unexpected control");
  Method block=c.getDeclaredMethod("renderNative",long.class,int.class,ByteBuffer.class,int.class);block.setAccessible(true);
  ByteBuffer b=ByteBuffer.allocateDirect(512).order(ByteOrder.nativeOrder());for(int i=0;i<128;i++)b.putFloat(i*4,17);
  if((Integer)block.invoke(null,1L,2,b,128)!=-7)throw new AssertionError("Gate not sealed");
  for(int i=0;i<128;i++)if(b.getFloat(i*4)!=0)throw new AssertionError("Nonzero rejected output");
  if((Integer)block.invoke(null,1L,2,ByteBuffer.allocate(512),128)!=-1)throw new AssertionError("Non-direct buffer accepted");
  if((Integer)block.invoke(null,1L,2,b,64)!=-1)throw new AssertionError("Wrong block accepted");
  System.out.println("PASS guarded host JNI: 4 sealed opens, command refusal, 128 zero sentinels, non-direct and length refusal; no DSP render");
 }
}
