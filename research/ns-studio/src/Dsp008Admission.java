// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.nio.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.*;

/** Read-only, synchronous diagnostic. No audio, provider initialization,
 * project changes or admission capability can be issued by this class. */
final class Dsp008Admission {
    private static final String ORIGINAL="09dbf845e6fb1992d6916d14c78383d036479c5350d38998dbde9aebf6fac469";
    private static final String SEALED="a7d64ff42467dcc22f4f809122798aec85a49bbd7696184a76e5711963163264";
    private static final long MAX_BYTES=16L*1024*1024;
    interface Loader { int[] load(Path exactLibrary); }
    record Report(String status,String detail,List<Integer> codes) {
        boolean audioAuthorized(){return false;}
        String describe(){StringBuilder b=new StringBuilder(status+"\n"+detail+"\n");
            String[] names={"BASS303","SLOOP DRUM SYNTH","PROPHET INIT","CZ-1 INIT"};
            for(int i=0;i<names.length;i++)b.append(names[i]).append(": ").append(i<codes.size()?codes.get(i)==-7?"SEALED (correcto)":"rechazo/valor inesperado "+codes.get(i):"N/D").append(" · apertura sin permiso bloqueada\n");
            return b.append("\nNo se ha solicitado render de audio. Este diagnóstico no cualifica acústica ni concede un permiso musical. La ruta musical requiere un permiso independiente ligado al propietario del render.").toString();}
    }
    private static Report block(String s,String why){return new Report(s,why,List.of());}
    /** The installed diagnostic has exactly one fixed pin authority.
     * Callers cannot inline or supply pins, including across incremental builds. */
    static Report inspectInstalled(Path directory,boolean process64,String abi,long page,Loader loader){
        return inspect(directory,process64,abi,page,ORIGINAL,SEALED,loader);
    }
    private static Report inspect(Path directory, boolean process64,String abi,long page,String pinOriginal,String pinSealed,Loader loader){
        if(!process64||!"arm64-v8a".equals(abi))return block("ABI_BLOCKED","Requiere proceso ARM64 real.");
        if(page!=4096&&page!=16384)return block("PAGE_BLOCKED","Tamaño de página no admitido.");
        if(directory==null)return block("MISSING_BLOCKED","Directorio de bibliotecas no disponible.");
        Path ns=directory.resolve("libns.so"), candidate=directory.resolve("libsq_dsp008.so");
        try{
            for(Path p:List.of(ns,candidate)){
                if(!Files.exists(p,LinkOption.NOFOLLOW_LINKS))return block("MISSING_BLOCKED","Falta una de las bibliotecas fijadas.");
                if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)||Files.isSymbolicLink(p)||Files.size(p)>MAX_BYTES)return block("FILE_BLOCKED","Tipo o tamaño de biblioteca inválido.");
            }
            byte[] n=readExact(ns),d=readExact(candidate);
            if(!sha(n).equals(pinOriginal)||!sha(d).equals(pinSealed))return block("PIN_BLOCKED","SHA-256 distinto del manifiesto fijo.");
            if(!elf(n)||!elf(d))return block("ELF_BLOCKED","ELF no es AArch64 ET_DYN con LOAD 16 KiB.");
            int[] codes=loader.load(candidate.toAbsolutePath());
            if(codes==null||codes.length!=4)return block("GATE_BLOCKED","Respuesta incompleta.");
            List<Integer> tmp=new ArrayList<>(4);for(int c:codes)tmp.add(c);List<Integer> values=List.copyOf(tmp);
            return new Report(values.stream().allMatch(v->v==-7)?"SEALED_LOAD_VERIFIED":"GATE_BLOCKED","ABI ARM64 · página "+page+" · SHA/ELF de las dos bibliotecas verificados. Carga JNI no acústica.",values);
        }catch(IOException|GeneralSecurityException|SecurityException ex){return block("FILE_BLOCKED","No se pudieron leer/verificar bibliotecas.");}
         catch(LinkageError|RuntimeException ex){return block("ART_BLOCKED","La carga JNI o el control sellado han fallado; no se autoriza audio.");}
    }
    private static byte[] readExact(Path p)throws IOException{
        try(InputStream in=Files.newInputStream(p,LinkOption.NOFOLLOW_LINKS);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("size");out.write(b,0,n);}return out.toByteArray();}
    }
    private static String sha(byte[] b)throws GeneralSecurityException{byte[] h=MessageDigest.getInstance("SHA-256").digest(b);char[] out=new char[h.length*2];String hex="0123456789abcdef";for(int i=0;i<h.length;i++){int v=h[i]&255;out[2*i]=hex.charAt(v>>>4);out[2*i+1]=hex.charAt(v&15);}return new String(out);}
    static boolean elf(byte[] a){
        if(a.length<64||a[0]!=0x7f||a[1]!='E'||a[2]!='L'||a[3]!='F'||a[4]!=2||a[5]!=1)return false;
        ByteBuffer b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);
        if(b.getShort(16)!=3||b.getShort(18)!=183||Short.toUnsignedInt(b.getShort(54))!=56)return false;
        long off=b.getLong(32);int num=Short.toUnsignedInt(b.getShort(56));if(off<64||num==0||off>a.length||(long)num*56>a.length-off)return false;
        int loads=0;for(int i=0;i<num;i++){int p=(int)off+i*56;if(b.getInt(p)==1){loads++;long align=b.getLong(p+48);if(align<16384||(align&(align-1))!=0||(b.getLong(p+8)-b.getLong(p+16))%16384!=0||(b.getInt(p+4)&3)==3)return false;}}return loads>0;
    }
}
