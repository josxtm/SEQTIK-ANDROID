// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;

import java.io.*;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.nio.charset.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** App-private, bounded two-slot draft journal. No SAF, network, WAV copies
 * or writes to saved .seq files. The existing project lock serializes all
 * local writers. A successful slot is fsynced, read back and atomically moved. */
final class DraftStore {
    static final int MAX_SESSIONS=4, MAX_RECORD=ProjectBackup.PROJECT+16384;
    private static final int MAGIC=0x53514431; // SQD1
    interface Validator{void validate(byte[] bytes)throws IOException;}
    interface Fault{void at(String phase)throws IOException;}
    static final Fault NO_FAULT=phase->{};
    record Draft(String session,long sequence,long created,AutosavePort.Snapshot snapshot){}
    record Scan(List<Draft> drafts,int rejected){}
    private final Path root,dir;
    private final Validator validator;
    private final ProjectBackup.DirSync sync;
    DraftStore(Path root,Validator validator,ProjectBackup.DirSync sync){
        this.root=root;this.dir=root.resolve(".seqtik-drafts-v1");this.validator=validator;this.sync=sync;
    }
    Path directory(){return dir;}
    private static void need(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
    private static byte[] digest(byte[] b)throws IOException{
        try{return MessageDigest.getInstance("SHA-256").digest(b);}catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    private void directory(boolean create)throws IOException{
        if(!Files.exists(dir,NOFOLLOW_LINKS)&&create){
            try{Files.createDirectory(dir);}catch(FileAlreadyExistsException ignored){}
            sync.sync(root);
        }
        if(Files.exists(dir,NOFOLLOW_LINKS))need(Files.isDirectory(dir,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(dir),"Carpeta de borradores inválida");
    }
    private static boolean slotName(String n){return n.length()==44&&ProjectBackup.id(n.substring(0,36))&&(n.endsWith(".0.draft")||n.endsWith(".1.draft"));}
    private static boolean stageName(String n){return n.startsWith(".stage-")&&ProjectBackup.id(n.substring(7));}
    private static void text(DataOutputStream d,String s,int max)throws IOException{
        need(s!=null&&!s.isBlank()&&s.length()<=max&&!s.codePoints().anyMatch(Character::isISOControl),"Metadato inválido");
        byte[] bytes=s.getBytes(StandardCharsets.UTF_8);d.writeInt(bytes.length);d.write(bytes);
    }
    private static String text(DataInputStream d,int max)throws IOException{
        int n=d.readInt();need(n>0&&n<=max*4,"Metadato excede límite");byte[] b=new byte[n];d.readFully(b);
        String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString();
        need(s.length()<=max&&!s.isBlank()&&!s.codePoints().anyMatch(Character::isISOControl),"Metadato inválido");return s;
    }
    private byte[] encode(Draft draft)throws IOException{
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeInt(MAGIC);text(out,draft.session,36);out.writeLong(draft.sequence);out.writeLong(draft.created);
            text(out,draft.snapshot.projectName(),128);text(out,draft.snapshot.location(),2048);
            text(out,draft.snapshot.sha256(),64);byte[] p=draft.snapshot.project();
            need(p.length>0&&p.length<=ProjectBackup.PROJECT&&ProjectBackup.sha(p).equals(draft.snapshot.sha256()),"SHA del borrador inválido");
            out.writeInt(p.length);out.write(p);
        }
        byte[] clear=body.toByteArray();ByteArrayOutputStream all=new ByteArrayOutputStream();
        all.write(clear);all.write(digest(clear));return all.toByteArray();
    }
    private Draft decode(byte[] all,boolean verifyProject)throws IOException{
        need(all.length>32&&all.length<=MAX_RECORD,"Tamaño de borrador inválido");
        byte[] body=Arrays.copyOf(all,all.length-32),hash=Arrays.copyOfRange(all,all.length-32,all.length);
        need(MessageDigest.isEqual(digest(body),hash),"SHA de registro incorrecto");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(body))){
            need(in.readInt()==MAGIC,"Versión de borrador inválida");
            String id=text(in,36);long seq=in.readLong(),created=in.readLong();
            need(ProjectBackup.id(id)&&seq>0&&created>0,"Identidad de borrador inválida");
            String name=text(in,128),location=text(in,2048),sha=text(in,64);
            int n=in.readInt();need(n>0&&n<=ProjectBackup.PROJECT&&in.available()==n,"Longitud .seq inválida");
            byte[] p=new byte[n];in.readFully(p);need(ProjectBackup.sha(p).equals(sha),"SHA .seq incorrecto");
            if(verifyProject)validator.validate(p);return new Draft(id,seq,created,new AutosavePort.Snapshot(name,location,sha,p));
        }
    }
    private Draft read(Path path,boolean slot,boolean verifyProject)throws IOException{
        need(Files.isRegularFile(path,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(path),"Borrador no regular");
        need(Files.size(path)<=MAX_RECORD,"Borrador demasiado grande");
        Draft d=decode(ProjectBackup.read(Files.newInputStream(path,READ,NOFOLLOW_LINKS),MAX_RECORD),verifyProject);
        if(slot)need(path.getFileName().toString().equals(d.session+"."+(d.sequence&1)+".draft"),"Identidad del slot no corresponde");
        return d;
    }
    private List<Path> files()throws IOException{
        ArrayList<Path> paths=new ArrayList<>();if(!Files.exists(dir,NOFOLLOW_LINKS))return paths;
        try(DirectoryStream<Path> stream=Files.newDirectoryStream(dir)){
            for(Path p:stream){need(paths.size()<64,"Directorio de borradores fuera de límites");paths.add(p);}
        }return paths;
    }
    private void cleanStages()throws IOException{
        for(Path p:files())if(stageName(p.getFileName().toString())){
            need(Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Staging inesperado");
            Files.deleteIfExists(p); // only our own abandoned scratch record
        }
    }
    private Scan scanLocked()throws IOException{
        directory(false);Map<String,Draft> best=new HashMap<>();int rejected=0;
        for(Path p:files()){
            if(!slotName(p.getFileName().toString()))continue;
            try{Draft d=read(p,true,true);Draft old=best.get(d.session);if(old==null||old.sequence<d.sequence)best.put(d.session,d);}
            catch(IOException|RuntimeException invalid){rejected++;}
        }
        ArrayList<Draft> recent=new ArrayList<>(best.values());
        recent.sort(Comparator.comparingLong(Draft::created).reversed().thenComparing(Draft::session));
        return new Scan(List.copyOf(recent),rejected);
    }
    Scan scan()throws IOException{return ProjectBackup.locked(root,this::scanLocked);}
    /** A new manual save may retire only drafts of the exact session. */
    void clear(String session)throws IOException{
        need(ProjectBackup.id(session),"Sesión inválida");ProjectBackup.locked(root,()->{
            directory(false);if(Files.exists(dir,NOFOLLOW_LINKS)){
                for(int slot=0;slot<2;slot++){
                    Path p=dir.resolve(session+"."+slot+".draft");
                    if(Files.exists(p,NOFOLLOW_LINKS)){need(Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Slot inválido");Files.delete(p);}
                }sync.sync(dir);
            }return null;
        });
    }
    private void rotate(String preserve)throws IOException{
        // Corrupt generated slots rank oldest; no unrelated files removed.
        Map<String,Long> sessions=new HashMap<>();
        List<Path> paths=files();
        long total=paths.stream().filter(p->slotName(p.getFileName().toString())).map(p->p.getFileName().toString().substring(0,36)).distinct().count();
        if(total<=MAX_SESSIONS)return;
        for(Path p:paths)if(slotName(p.getFileName().toString())){
            String id=p.getFileName().toString().substring(0,36);
            long time=Long.MIN_VALUE;try{time=read(p,true,false).created;}catch(IOException|RuntimeException ignored){}
            sessions.merge(id,time,Math::max);
        }
        if(sessions.size()<=MAX_SESSIONS)return;
        ArrayList<String> ids=new ArrayList<>(sessions.keySet());
        ids.remove(preserve);ids.sort(Comparator.<String>comparingLong(sessions::get).thenComparing(s->s));
        for(int i=0;i<sessions.size()-MAX_SESSIONS;i++)for(int slot=0;slot<2;slot++){
            Path p=dir.resolve(ids.get(i)+"."+slot+".draft");
            if(Files.exists(p,NOFOLLOW_LINKS)){need(Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Rotación insegura");Files.delete(p);}
        }
    }
    Draft write(String session,AutosavePort.Snapshot snapshot,long created,Fault fault)throws IOException{
        need(ProjectBackup.id(session)&&created>0,"Sesión inválida");
        byte[] payload=snapshot.project();need(payload.length>0&&payload.length<=ProjectBackup.PROJECT&&ProjectBackup.sha(payload).equals(snapshot.sha256()),"Snapshot inválido");
        return ProjectBackup.locked(root,()->{
            directory(true);sync.sync(root);cleanStages();rotate(session);validator.validate(payload);
            Draft previous=null;
            for(int i=0;i<2;i++){
                Path p=dir.resolve(session+"."+i+".draft");
                if(Files.exists(p,NOFOLLOW_LINKS)){
                    need(Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Slot inseguro");
                    try{Draft old=read(p,true,false);if(previous==null||old.sequence>previous.sequence)previous=old;}catch(IOException|RuntimeException ignored){}
                }
            }
            if(previous!=null&&previous.snapshot.sha256().equals(snapshot.sha256())){
                rotate(session);sync.sync(dir);return previous;
            }
            long seq=previous==null?1:Math.addExact(previous.sequence,1);
            Draft fresh=new Draft(session,seq,created,snapshot);byte[] bytes=encode(fresh);
            Path stage=dir.resolve(".stage-"+UUID.randomUUID()),target=dir.resolve(session+"."+(seq&1)+".draft");
            try{
                fault.at("before-write");
                Files.write(stage,bytes,CREATE_NEW,WRITE,NOFOLLOW_LINKS);
                try(FileChannel c=FileChannel.open(stage,WRITE,NOFOLLOW_LINKS)){c.force(true);}
                need(Arrays.equals(bytes,ProjectBackup.read(Files.newInputStream(stage,READ,NOFOLLOW_LINKS),MAX_RECORD)),"Relectura staging distinta");
                read(stage,false,false);fault.at("before-publish");
                // Only an app-owned alternating draft slot can be replaced.
                if(Files.exists(target,NOFOLLOW_LINKS))need(Files.isRegularFile(target,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(target),"Slot inseguro");
                Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                sync.sync(dir);fault.at("after-publish");
                Draft checked=read(target,true,false);need(checked.sequence==seq&&checked.snapshot.sha256().equals(snapshot.sha256()),"Relectura borrador diferente");
                rotate(session);sync.sync(dir);return checked;
            }finally{Files.deleteIfExists(stage);}
        });
    }
    Draft reread(String session,long sequence)throws IOException{
        need(ProjectBackup.id(session)&&sequence>0,"Identidad inválida");
        return ProjectBackup.locked(root,()->{directory(false);Draft d=read(dir.resolve(session+"."+(sequence&1)+".draft"),true,true);
            need(d.sequence==sequence,"Borrador reemplazado; actualiza lista");return d;});
    }
}
