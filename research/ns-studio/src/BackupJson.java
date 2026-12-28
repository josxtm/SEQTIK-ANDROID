// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.IOException;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;

/** Bounded strict JSON for the backup boundary. Neither string coercion nor
 * duplicate-key last-wins is allowed. No DSP, Android or I/O dependencies. */
final class BackupJson {
    private final String s;
    private int pos, count;
    private BackupJson(byte[] bytes)throws IOException{
        try{s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();}
        catch(CharacterCodingException e){throw new IOException("JSON UTF-8 inválido",e);}
    }
    static Object parse(byte[] bytes)throws IOException{
        BackupJson p=new BackupJson(bytes);Object o=p.value(0);p.ws();p.need(p.pos==p.s.length(),"JSON sobrante");return o;
    }
    private void need(boolean b,String message)throws IOException{if(!b)throw new IOException(message+" @"+pos);}
    private void ws(){while(pos<s.length()&&" \t\r\n".indexOf(s.charAt(pos))>=0)pos++;}
    private boolean take(char c){ws();if(pos<s.length()&&s.charAt(pos)==c){pos++;return true;}return false;}
    private Object value(int depth)throws IOException{
        ws();need(depth<=12&&++count<=200000&&pos<s.length(),"Límite JSON");
        char c=s.charAt(pos);
        if(c=='{'){
            pos++;Map<String,Object> m=new LinkedHashMap<>();
            if(take('}'))return m;
            do{ws();String key=string();need(!m.containsKey(key),"Clave duplicada");need(take(':'),"Falta :");m.put(key,value(depth+1));}while(take(','));
            need(take('}'),"Falta }");return m;
        }
        if(c=='['){
            pos++;List<Object> a=new ArrayList<>();if(take(']'))return a;
            do{need(a.size()<16384,"Lista excesiva");a.add(value(depth+1));}while(take(','));
            need(take(']'),"Falta ]");return a;
        }
        if(c=='"')return string();
        if(s.startsWith("true",pos)){pos+=4;return Boolean.TRUE;}
        if(s.startsWith("false",pos)){pos+=5;return Boolean.FALSE;}
        // This contract uses integral values only, no NaN/infinity, exponent,
        // floating point or coercible string. No null fields.
        int start=pos;if(c=='-')pos++;
        need(pos<s.length()&&s.charAt(pos)>='0'&&s.charAt(pos)<='9',"Número entero");
        if(s.charAt(pos)=='0')pos++;else while(pos<s.length()&&s.charAt(pos)>='0'&&s.charAt(pos)<='9')pos++;
        try{return Long.valueOf(s.substring(start,pos));}catch(NumberFormatException e){throw new IOException("Entero fuera de rango",e);}
    }
    private String string()throws IOException{
        need(pos<s.length()&&s.charAt(pos++)=='"',"Cadena requerida");StringBuilder b=new StringBuilder();
        while(pos<s.length()){
            char c=s.charAt(pos++);if(c=='"'){String r=b.toString();for(int i=0;i<r.length();i++){char u=r.charAt(i);if(Character.isHighSurrogate(u)){need(i+1<r.length()&&Character.isLowSurrogate(r.charAt(++i)),"Unicode inválido");}else need(!Character.isLowSurrogate(u),"Unicode inválido");}return r;}
            need(c>=32,"Control en cadena");
            if(c=='\\'){
                need(pos<s.length(),"Escape truncado");char e=s.charAt(pos++);
                switch(e){
                  case '"','\\','/' -> b.append(e);
                  case 'b' -> b.append('\b');case 'f' -> b.append('\f');case 'n' -> b.append('\n');case 'r' -> b.append('\r');case 't' -> b.append('\t');
                  case 'u' -> {need(pos+4<=s.length(),"Escape Unicode truncado");int n=0;for(int i=0;i<4;i++){int digit=Character.digit(s.charAt(pos++),16);need(digit>=0,"Escape Unicode inválido");n=n*16+digit;}b.append((char)n);}
                  default -> throw new IOException("Escape inválido");
                }
            }else b.append(c);
            need(b.length()<=4096,"Cadena excesiva");
        }throw new IOException("Cadena truncada");
    }
    static String quote(String s){StringBuilder b=new StringBuilder("\"");for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c=='"'||c=='\\')b.append('\\').append(c);else if(c<32)b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));else b.append(c);}return b.append('"').toString();}
}
