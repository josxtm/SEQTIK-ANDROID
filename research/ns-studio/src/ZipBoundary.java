// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Narrow ZIP v1 envelope: single disk, no ZIP64, no symlinks, no trailing
 * bytes, local/central names equal. Payload hashes/CRC checked separately. */
final class ZipBoundary {
    private static void need(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
    private static ByteBuffer at(FileChannel c,long off,int len)throws IOException{
        need(off>=0&&len>=0&&off<=c.size()-len,"ZIP fuera de límites");
        ByteBuffer b=ByteBuffer.allocate(len).order(ByteOrder.LITTLE_ENDIAN);
        while(b.hasRemaining()){int n=c.read(b,off+b.position());need(n>0,"ZIP truncado");}b.flip();return b;
    }
    private static int u16(ByteBuffer b,int i){return Short.toUnsignedInt(b.getShort(i));}
    private static long u32(ByteBuffer b,int i){return Integer.toUnsignedLong(b.getInt(i));}
    static void verify(Path p,int limit)throws IOException{
        try(FileChannel c=FileChannel.open(p,READ,NOFOLLOW_LINKS)){
            long length=c.size();need(length>=22&&length<=limit,"ZIP tamaño");
            ByteBuffer e=at(c,length-22,22);need(e.getInt(0)==0x06054b50&&u16(e,4)==0&&u16(e,6)==0&&u16(e,20)==0,"ZIP EOCD no admitido");
            int count=u16(e,10);need(count>=2&&count<=18&&u16(e,8)==count,"ZIP conteo");
            long offset=u32(e,16),size=u32(e,12),end=length-22;
            need(offset+size==end&&offset>0,"ZIP directorio");
            long pos=offset;Set<Long> locals=new HashSet<>();
            for(int i=0;i<count;i++){
                ByteBuffer cen=at(c,pos,46);need(cen.getInt(0)==0x02014b50,"ZIP CEN inválido");int flags=u16(cen,8),method=u16(cen,10);
                need((flags&~0x080e)==0&&(method==0||method==8)&&u16(cen,34)==0,"ZIP flags o método");
                long attr=u32(cen,38);int type=(int)((attr>>>16)&0170000);need((type==0||type==0100000)&&(attr&0x10)==0,"ZIP enlace o directorio");
                int name=u16(cen,28),extra=u16(cen,30),comment=u16(cen,32);long local=u32(cen,42),compressed=u32(cen,20);
                need(name>0&&name<=128&&pos+46L+name+extra+comment<=end&&local<offset&&locals.add(local),"ZIP entrada");
                ByteBuffer header=at(c,local,30);
                need(header.getInt(0)==0x04034b50&&u16(header,6)==flags&&u16(header,8)==method&&u16(header,26)==name,"ZIP cabecera local");
                need(local+30L+name+u16(header,28)+compressed<=offset,"ZIP datos fuera");
                need(Arrays.equals(at(c,pos+46,name).array(),at(c,local+30,name).array()),"ZIP nombre local diferente");
                pos+=46L+name+extra+comment;
            }need(pos==end,"ZIP directorio incompleto");
        }
    }
}
