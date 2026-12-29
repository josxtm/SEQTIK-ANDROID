package org.mwave.seqtik.soundlab;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
public class TestDsp008Admission {
  static int checks;
  static void yes(boolean condition){if(!condition)throw new AssertionError("control "+(checks+1));checks++;}
  // Small non-executable ELF-shaped fixture for structural checks only.
  static byte[] elf(long align){byte[] a=new byte[128];ByteBuffer b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);
    b.put(0,(byte)0x7f);b.put(1,(byte)'E');b.put(2,(byte)'L');b.put(3,(byte)'F');b.put(4,(byte)2);b.put(5,(byte)1);
    b.putShort(16,(short)3);b.putShort(18,(short)183);b.putLong(32,64);b.putShort(54,(short)56);b.putShort(56,(short)1);
    b.putInt(64,1);b.putInt(68,5);b.putLong(72,0);b.putLong(80,0);b.putLong(112,align);return a;
  }
  static String hash(byte[] a)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(a));}
  public static void main(String[] args)throws Exception{
    Path p=Files.createTempDirectory("dsp-control");byte[] good=elf(16384);String h=hash(good);
    Path ns=p.resolve("libns.so"),ds=p.resolve("libsq_dsp008.so");Files.write(ns,good);Files.write(ds,good);
    class Fake implements Dsp008Admission.Loader{int calls;int[] keys={2,5,3,4};boolean fail;public int[] load(Path x){calls++;return fail?new int[]{-7,-7,0,-7}:new int[]{-7,-7,-7,-7};}}
    Fake f=new Fake();
    var ok=Dsp008Admission.inspect(p,true,"arm64-v8a",16384,h,h,f);
    yes(ok.status().equals("SEALED_LOAD_VERIFIED"));yes(f.calls==1);yes(ok.codes().equals(List.of(-7,-7,-7,-7)));yes(!ok.audioAuthorized());
    yes(Dsp008Admission.inspect(p,false,"arm64-v8a",16384,h,h,f).status().equals("ABI_BLOCKED"));
    yes(Dsp008Admission.inspect(p,true,"x86_64",16384,h,h,f).status().equals("ABI_BLOCKED"));
    yes(Dsp008Admission.inspect(p,true,"arm64-v8a",8192,h,h,f).status().equals("PAGE_BLOCKED"));yes(f.calls==1);
    Files.write(ds,elf(4096));yes(Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,f).status().equals("PIN_BLOCKED"));
    String bad=hash(elf(4096));yes(Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,bad,f).status().equals("ELF_BLOCKED"));yes(f.calls==1);
    Files.delete(ds);yes(Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,f).status().equals("MISSING_BLOCKED"));
    Files.createSymbolicLink(ds,ns);yes(Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,f).status().equals("FILE_BLOCKED"));Files.delete(ds);
    Files.write(ds,good);f.fail=true;var rejected=Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,f);yes(rejected.status().equals("GATE_BLOCKED"));yes(!rejected.audioAuthorized());
    var failure=Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,x->{throw new UnsatisfiedLinkError("fixture");});yes(failure.status().equals("ART_BLOCKED"));yes(!failure.audioAuthorized());
    yes(Dsp008Admission.inspect(p,true,"arm64-v8a",4096,h,h,x->new int[]{-7}).status().equals("GATE_BLOCKED"));
    Files.delete(ds);Files.delete(ns);Files.delete(p);System.out.println("PASS "+checks+" diagnostic controls; no JNI, audio, project or hardware.");
  }
}
