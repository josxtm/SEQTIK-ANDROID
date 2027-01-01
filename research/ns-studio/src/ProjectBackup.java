// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
import java.io.*;
import java.nio.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.zip.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

/** Local project archive. The visible new .seq is the commit marker: verified
 * immutable hash-addressed blobs are moved first, project last. No extraction
 * of names from ZIP to disk. No audio generation, network, UI or DSP. */
final class ProjectBackup {
    static final int PROJECT=CoreLimits.PROJECT_BYTES, SAMPLE=8<<20, TOTAL_SAMPLES=32<<20, ARCHIVE=PROJECT+TOTAL_SAMPLES+(8<<20), MANIFEST=64<<10;
    static final String FORMAT="seqtik.project.backup/v1";
    interface SampleCheck {void verify(byte[] bytes)throws Exception;}
    interface Fault {void at(String phase)throws IOException;}
    static final Fault NO_FAULT=phase->{};
    private final Set<String> dspPins;
    private final Set<Integer> ids;
    private final SampleCheck sampleCheck;
    interface DirSync {void sync(Path p)throws IOException;}
    interface Locked<T>{T run()throws IOException;}
    private final DirSync dirSync;
    ProjectBackup(Set<String> pins,Set<Integer> ids,SampleCheck check){
        this(pins,ids,check,ProjectBackup::syncDirJvm);
    }
    ProjectBackup(Set<String> pins,Set<Integer> ids,SampleCheck check,DirSync sync){
        this.dspPins=Set.copyOf(pins);this.ids=Dsp008Catalog.ids(ids);this.sampleCheck=Objects.requireNonNull(check);this.dirSync=Objects.requireNonNull(sync);
    }
    private static void need(boolean b,String m)throws IOException{if(!b)throw new IOException(m);}
    static String sha(byte[] b)throws IOException{try{StringBuilder out=new StringBuilder(64);for(byte v:MessageDigest.getInstance("SHA-256").digest(b))out.append(String.format(Locale.ROOT,"%02x",v&255));return out.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}}
    static boolean digest(String s){return s!=null&&s.matches("[a-f0-9]{64}");}
    static boolean id(String s){return s!=null&&s.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");}
    static byte[] read(InputStream in,int max)throws IOException{
        if(in==null)throw new IOException("Lectura no disponible");try(in;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] b=new byte[16384];for(int n;(n=in.read(b))!=-1;){need(n<=max-o.size(),"Tamaño excedido");o.write(b,0,n);}return o.toByteArray();}
    }
    private static byte[] readFile(Path p,int limit)throws IOException{
        need(Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Archivo local inválido");
        need(Files.size(p)<=limit,"Archivo excede límite");
        return read(Files.newInputStream(p,READ,NOFOLLOW_LINKS),limit);
    }
    private static Path root(Path p)throws IOException{
        need(Files.isDirectory(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p),"Raíz local inválida");
        return p.toRealPath();
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> obj(Object o)throws IOException{need(o instanceof Map,"Objeto requerido");return (Map<String,Object>)o;}
    @SuppressWarnings("unchecked") private static List<Object> arr(Object o)throws IOException{need(o instanceof List,"Lista requerida");return (List<Object>)o;}
    private static void keys(Map<String,Object> m,String required,String optional)throws IOException{
        Set<String> req=Set.of(required.split(" "));Set<String> allow=new HashSet<>(req);if(!optional.isEmpty())allow.addAll(List.of(optional.split(" ")));
        need(m.keySet().containsAll(req)&&allow.containsAll(m.keySet()),"Campos incompatibles");
    }
    private static String str(Object x)throws IOException{need(x instanceof String,"Cadena requerida");return (String)x;}
    private static long n(Object x,long min,long max)throws IOException{need(x instanceof Long,"Entero requerido");long v=(Long)x;need(v>=min&&v<=max,"Rango inválido");return v;}
    private static void bool(Object x)throws IOException{need(x instanceof Boolean,"Boolean requerido");}
    private record Description(int version,String dsp,int bpm,long end,Set<String> samples,Map<String,Integer> trims){}
    private Description project(byte[] bytes)throws IOException{
        need(bytes.length>0&&bytes.length<=PROJECT,"Tamaño de proyecto");
        Map<String,Object> p=obj(BackupJson.parse(bytes));keys(p,"version ppqn dsp bpm tracks","master automation arrangement");
        boolean packed=n(p.get("version"),2,3)==3;n(p.get("ppqn"),960,960);String dsp=str(p.get("dsp"));need(dspPins.contains(dsp),"DSP no admitido");
        int bpm=(int)n(p.get("bpm"),30,300);if(p.containsKey("master"))n(p.get("master"),0,100);
        List<Object> tracks=arr(p.get("tracks"));need(tracks.size()>0&&tracks.size()<=(packed?CoreLimits.TRACKS:CoreLimits.LEGACY_TRACKS),"Pistas");long end=0,pitchCount=0;Set<String> refs=new TreeSet<>();Map<String,Integer> trims=new HashMap<>();
        for(Object item:tracks){
            Map<String,Object> t=obj(item);keys(t,"name engine preset E wav root mute solo notes","volume pan trim");
            String name=str(t.get("name"));need(!name.trim().isEmpty()&&name.length()<=128&&name.codePoints().noneMatch(Character::isISOControl),"Nombre de pista");
            int engine=(int)n(t.get("engine"),0,255),preset=(int)n(t.get("preset"),0,255);need(ids.contains(engine*256+preset),"Instrumento no admitido");
            List<Object> e=arr(t.get("E"));need(FmxManifest.length(engine*256+preset,e.size()),"Geometría parámetros");
            // First 8 engine-specific integer ranges are validated by the existing
            // engine controls at playback, not guessed here. No DSP execution.
            for(Object v:e)n(v,Integer.MIN_VALUE,Integer.MAX_VALUE);
            String wav=str(t.get("wav"));need(wav.isEmpty()||digest(wav),"Referencia WAV inválida");
            if(Dsp008Catalog.candidateEngine(engine)){int[] params=new int[FmxManifest.count(engine*256+preset)];Arrays.fill(params,Plan.Track.DEFAULT);for(int k=0;k<e.size();k++)params[k]=((Long)e.get(k)).intValue();try{Dsp008Catalog.validateTrack(engine*256+preset,wav,params);}catch(IllegalArgumentException ex){throw new IOException(ex.getMessage(),ex);}}if(!wav.isEmpty())refs.add(wav);
            if(t.containsKey("trim")){List<Object> range=arr(t.get("trim"));need(!wav.isEmpty()&&range.size()==2,"Trim sin WAV");int from=(int)n(range.get(0),0,SampleRange.MAX-2),to=(int)n(range.get(1),2,SampleRange.MAX);need(to-from>=2,"Trim inválido");trims.merge(wav,to,Math::max);}
            n(t.get("root"),1,127);bool(t.get("mute"));bool(t.get("solo"));if(t.containsKey("volume"))n(t.get("volume"),0,100);if(t.containsKey("pan"))n(t.get("pan"),-64,63);
            if(packed){long[] last={0};try{int count=PackedNotes.scan(arr(t.get("notes")),!wav.isEmpty(),(at,len,vel,keys,qty)->{for(int j=0;j<qty;j++)Plan.req(FmxManifest.note(engine*256+preset,keys[j]),"DRUM: MIDI no admitido");last[0]=Math.max(last[0],(long)at+len);});pitchCount+=count;need(pitchCount<=CoreLimits.PITCHES,"Demasiados eventos");end=Math.max(end,last[0]);}catch(IllegalArgumentException ex){throw new IOException("Notas v3: "+ex.getMessage(),ex);}}
            else for(Object event:arr(t.get("notes"))){
                List<Object> note=arr(event);need(note.size()==4,"Evento inválido");long start=n(note.get(0),0,CoreLimits.LEGACY_END-1),len=n(note.get(1),1,CoreLimits.LEGACY_END);need(start+len<=CoreLimits.LEGACY_END,"Nota fuera de proyecto");
                end=Math.max(end,start+len);n(note.get(2),1,127);List<Object> pitches=arr(note.get(3));need(!pitches.isEmpty()&&pitches.size()<=16,"Acorde inválido");Set<Long> distinct=new HashSet<>();
                for(Object pitch:pitches){long key=n(pitch,wav.isEmpty()?1:0,127);need(distinct.add(key)&&FmxManifest.note(engine*256+preset,(int)key),"Pitch duplicado o no admitido");}
                pitchCount+=pitches.size();need(pitchCount<=CoreLimits.LEGACY_PITCHES,"Demasiados eventos");
            }
        }
        if(p.containsKey("automation")){
            List<Object> points=arr(p.get("automation"));need(points.size()<=Automation.MAX,"Demasiados puntos");
            Set<String> seen=new HashSet<>();
            for(Object v:points){
                List<Object> a=arr(v);need(a.size()==5||a.size()==6&&a.get(5) instanceof Boolean,"Punto inválido");
                int tick=(int)n(a.get(0),0,packed?CoreLimits.END-1:CoreLimits.LEGACY_END-1),lane=(int)n(a.get(1),0,tracks.size()-1),instrument=(int)n(a.get(2),0,65535),param=(int)n(a.get(3),-2,FmxManifest.count(instrument)-1);
                var dspParam=Dsp008Catalog.param(instrument,param);n(a.get(4),dspParam!=null?dspParam.min():param==Automation.PAN?-64:0,dspParam!=null?dspParam.max():param==Automation.PAN?63:param==Automation.VOL?100:127);
                Map<String,Object> tr=obj(tracks.get(lane));
                int actual=(int)n(tr.get("engine"),0,255)*256+(int)n(tr.get("preset"),0,255);
                need(actual==instrument&&(param<0||str(tr.get("wav")).isEmpty()&&LiveParams.supports(instrument>>8,param)),"Ruta de automatización incompatible");
                need(seen.add(tick+":"+lane+":"+param),"Punto duplicado");
                need(a.size()!=6||!Boolean.TRUE.equals(a.get(5))||(!Dsp008Catalog.candidate(instrument)||param<0)&&Automation.linearAllowed(param),"Curva no admitida");
            }
        }
        if(p.containsKey("arrangement")){try{var clip=ClipArrangement.decode(p.get("arrangement"),tracks.size());if(clip.enabled)end=(long)clip.project().bars()*3840;}catch(RuntimeException invalid){throw new IOException("Clips inválidos",invalid);}}
        return new Description(packed?3:2,dsp,bpm,end,Set.copyOf(refs),Map.copyOf(trims));
    }
    private void sample(String hash,byte[] content,Description description)throws IOException{
        if(description.trims.containsKey(hash))need(content.length>=44L+4L*description.trims.get(hash),"Trim excede WAV original");
        need(content.length>0&&content.length<=SAMPLE&&sha(content).equals(hash),"Hash/tamaño WAV");
        try{sampleCheck.verify(content);}catch(Exception e){throw new IOException("WAV no admitido",e);}
    }
    private static void label(String s)throws IOException{need(s!=null&&!s.trim().isEmpty()&&s.length()<=128&&s.codePoints().noneMatch(Character::isISOControl),"Nombre inválido");}
    private static void pkg(String s)throws IOException{need(s!=null&&s.length()<=128&&s.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"),"Paquete inválido");}
    private static String q(String s){return BackupJson.quote(s);}
    private static String entry(String path,String kind,byte[] bytes)throws IOException{
        return "{\"id\":"+q(path)+",\"kind\":"+q(kind)+",\"size\":"+bytes.length+",\"sha256\":"+q(sha(bytes))+"}";
    }
    private static void put(ZipOutputStream z,String path,byte[] b)throws IOException{ZipEntry e=new ZipEntry(path);z.putNextEntry(e);z.write(b);z.closeEntry();}
    private static void flush(Path p)throws IOException{try(FileChannel ch=FileChannel.open(p,WRITE,NOFOLLOW_LINKS)){ch.force(true);}}
    private static void syncDirJvm(Path p)throws IOException{try(FileChannel ch=FileChannel.open(p,READ,NOFOLLOW_LINKS)){ch.force(true);}}
    // Both names are in the same app-private filesystem. ATOMIC_MOVE may replace an
    // existing target on Linux, therefore all app-private writers share this lock
    // and we check existence immediately before rename. No cross-FS/copy fallback.
    static <T> T locked(Path sandbox,Locked<T> op)throws IOException{
        Path src=root(sandbox),lockFile=src.resolve(".seqtik-backup.lock");
        try(FileChannel lock=FileChannel.open(lockFile,CREATE,WRITE,NOFOLLOW_LINKS);FileLock held=lock.lock()){
            return op.run();
        }catch(OverlappingFileLockException e){throw new IOException("Operación de almacenamiento en curso",e);}
    }
    private static void publishAbsent(Path target,Path staged)throws IOException{
        if(Files.exists(target,NOFOLLOW_LINKS))throw new FileAlreadyExistsException("Destino existente");
        Files.move(staged,target,StandardCopyOption.ATOMIC_MOVE);
    }
    // Private cache export uses a unique per-operation directory; synchronized
    // publication prevents an overlapping export inside the single app process.
    private static synchronized void publishExport(Path target,Path staged)throws IOException{publishAbsent(target,staged);}
    /** Produces one sealed-internal ZIP, then re-reads it before no-overwrite publication. */
    void export(Path sandbox,byte[] project,String name,String sourcePackage,Path target)throws IOException{
        Path src=root(sandbox),parent=root(target.toAbsolutePath().getParent());Path out=parent.resolve(target.getFileName());
        label(name);pkg(sourcePackage);byte[] bytes=project.clone();Description d=project(bytes);
        need(!Files.exists(out,NOFOLLOW_LINKS),"Destino existente");String id=UUID.randomUUID().toString();
        Path tmp=Files.createTempFile(parent,".seqtik-export-",".tmp");
        try{
            List<String> entries=new ArrayList<>();long total=0;
            try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(tmp,TRUNCATE_EXISTING,WRITE,NOFOLLOW_LINKS))){
                put(z,"project.seq",bytes);entries.add(entry("project.seq","project",bytes));
                for(String h:new TreeSet<>(d.samples)){
                    byte[] b=readFile(src.resolve(h),SAMPLE);sample(h,b,d);total+=b.length;need(total<=TOTAL_SAMPLES,"Límite WAV agregado");
                    String path="samples/"+h+".wav";put(z,path,b);entries.add(entry(path,"sample",b));
                }
                String manifest="{\"format\":"+q(FORMAT)+",\"id\":"+q(id)+",\"name\":"+q(name)+",\"sourcePackage\":"+q(sourcePackage)+",\"sourceFormat\":\"plan-v"+d.version+"\",\"sourceRevision\":"+q(sha(bytes))+",\"sourceDSP\":"+q(d.dsp)+",\"created\":"+q(Instant.now().toString())+",\"bpm\":"+d.bpm+",\"endTick\":"+d.end+",\"entries\":["+String.join(",",entries)+"]}";
                put(z,"manifest.json",manifest.getBytes(StandardCharsets.UTF_8));
            }
            flush(tmp);inspect(tmp);publishExport(out,tmp);inspect(out);
        }finally{Files.deleteIfExists(tmp);}
    }
    final class Verified {
        private final String id, name, created;
        private final byte[] project;
        private final Map<String,byte[]> samples;
        private final ProjectBackup issuer;
        private Verified(String id,String name,String created,byte[] project,Map<String,byte[]> samples){this.id=id;this.name=name;this.created=created;this.project=project;this.samples=Map.copyOf(samples);issuer=ProjectBackup.this;}
        String id(){return id;}String name(){return name;}String created(){return created;}byte[] project(){return project.clone();}
        String destination(){return "Importado "+id+".seq";}
    }
    private static byte[] item(ZipFile zip,ZipEntry e,int max)throws IOException{
        need(e!=null&&!e.isDirectory()&&e.getSize()>=0&&e.getSize()<=max,"Entrada inválida");
        byte[] b=read(zip.getInputStream(e),max);CRC32 crc=new CRC32();crc.update(b);need(b.length==e.getSize()&&crc.getValue()==e.getCrc(),"CRC/tamaño ZIP incorrecto");return b;
    }
    Verified inspect(Path file)throws IOException{
        need(Files.isRegularFile(file,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(file)&&Files.size(file)<=ARCHIVE,"ZIP local inválido");
        ZipBoundary.verify(file,ARCHIVE);
        try(ZipFile zip=new ZipFile(file.toFile())){
            need(zip.size()>=2&&zip.size()<=18,"Inventario ZIP");Map<String,ZipEntry> all=new HashMap<>();
            Enumeration<? extends ZipEntry> list=zip.entries();while(list.hasMoreElements()){
                ZipEntry e=list.nextElement();String p=e.getName();need(!e.isDirectory()&&(p.equals("project.seq")||p.equals("manifest.json")||p.matches("samples/[a-f0-9]{64}\\.wav"))&&all.put(p,e)==null,"Entrada inesperada/duplicada");
            }
            byte[] m=item(zip,all.get("manifest.json"),MANIFEST);
            Map<String,Object> meta=obj(BackupJson.parse(m));keys(meta,"format id name sourcePackage sourceFormat sourceRevision sourceDSP created bpm endTick entries","");
            need(FORMAT.equals(meta.get("format"))&&Set.of("plan-v2","plan-v3").contains(meta.get("sourceFormat")),"Contrato no admitido");
            String id=str(meta.get("id")),name=str(meta.get("name"));need(id(id),"Identificador inválido");label(name);pkg(str(meta.get("sourcePackage")));
            try{Instant.parse(str(meta.get("created")));}catch(Exception e){throw new IOException("Fecha inválida",e);}
            byte[] project=item(zip,all.get("project.seq"),PROJECT);Description d=project(project);
            need(("plan-v"+d.version).equals(meta.get("sourceFormat"))&&sha(project).equals(meta.get("sourceRevision"))&&d.dsp.equals(meta.get("sourceDSP"))&&d.bpm==n(meta.get("bpm"),30,300)&&d.end==n(meta.get("endTick"),0,CoreLimits.END),"Metadatos no corresponden");
            Set<String> expected=new HashSet<>(Set.of("project.seq","manifest.json"));for(String h:d.samples)expected.add("samples/"+h+".wav");
            need(all.keySet().equals(expected),"Referencias incompletas o extras");List<Object> entries=arr(meta.get("entries"));need(entries.size()==expected.size()-1,"Manifiesto incompleto");
            Set<String> seen=new HashSet<>();Map<String,byte[]> samples=new TreeMap<>();long total=0;
            for(Object x:entries){
                Map<String,Object> e=obj(x);keys(e,"id kind size sha256","");String p=str(e.get("id"));
                need(!p.equals("manifest.json")&&expected.contains(p)&&seen.add(p),"Manifiesto duplicado/ajeno");boolean proj=p.equals("project.seq");
                need((proj?"project":"sample").equals(e.get("kind")),"Tipo de entrada");
                byte[] b=proj?project:item(zip,all.get(p),SAMPLE);
                need(b.length==n(e.get("size"),1,proj?PROJECT:SAMPLE)&&sha(b).equals(e.get("sha256")),"SHA256/tamaño incorrecto");
                if(!proj){String h=p.substring(8,p.length()-4);sample(h,b,d);total+=b.length;need(total<=TOTAL_SAMPLES,"Límite WAV agregado");samples.put(h,b);}
            }
            return new Verified(id,name,str(meta.get("created")),project,samples);
        }
    }
    /** Re-read hashes before atomic same-filesystem move; validated samples are
     * safe to retain/deduplicate if a process crashes before project publication. */
    void validateProject(Path sandbox,byte[] bytes)throws IOException{
        Description d=project(bytes);Path root=root(sandbox);
        for(String h:d.samples)sample(h,readFile(root.resolve(h),SAMPLE),d);
    }
    private static Path draftTarget(Path root,String name)throws IOException{
        need(BackupTransfer.projectName(name),"Nombre de destino inválido");
        return root.resolve(name+".seq");
    }
    private static boolean draftSidecar(Path target){
        return Files.exists(target.resolveSibling(target.getFileName()+".bak"),NOFOLLOW_LINKS)
            ||Files.exists(target.resolveSibling(target.getFileName()+".new"),NOFOLLOW_LINKS);
    }
    /** UI suggestion only. The actual operation independently rechecks under lock. */
    String suggestDraftName(Path sandbox,byte[] bytes,String base)throws IOException{
        Path src=root(sandbox);byte[] expected=bytes.clone();project(expected);
        need(BackupTransfer.projectName(base),"Nombre de destino inválido");
        return locked(src,()->{
            for(int i=1;i<=100;i++){
                String suffix=i==1?"":" "+i;
                String name=base.substring(0,Math.min(base.length(),48-suffix.length())).trim()+suffix;
                Path target=draftTarget(src,name);
                if(draftSidecar(target))continue;
                if(Files.notExists(target,NOFOLLOW_LINKS))return name;
                try{if(Arrays.equals(readFile(target,PROJECT),expected))return name;}
                catch(IOException unusable){/* preserve original and suggest another name */}
            }
            throw new IOException("Elige otro nombre de recuperación");
        });
    }
    /** A verified identical prior recovery can be reopened without rewriting.
     * A different file, symlink or interrupted manual save is never replaced. */
    boolean restoreDraftCopy(Path sandbox,byte[] bytes,String name)throws IOException{
        Path src=root(sandbox);byte[] expected=bytes.clone();
        return locked(src,()->{
            validateProject(src,expected);
            Path target=draftTarget(src,name);
            need(!draftSidecar(target),"Guardado pendiente con ese nombre; elige otro");
            if(!Files.notExists(target,NOFOLLOW_LINKS)){
                need(Arrays.equals(readFile(target,PROJECT),expected),"Ya existe otro proyecto con ese nombre; elige otro");
                return true;
            }
            dirSync.sync(src);
            Path stage=Files.createTempDirectory(src,".seqtik-stage-");
            try{
                Path p=stage.resolve("project.seq");write(p,expected);
                need(Arrays.equals(readFile(p,PROJECT),expected),"Fallo relectura");
                dirSync.sync(src);
                publishAbsent(target,p);dirSync.sync(src);
                need(Arrays.equals(readFile(target,PROJECT),expected),"Fallo relectura proyecto");
                return false;
            }finally{cleanStage(stage);}
        });
    }
    Path restore(Path sandbox,Verified v,Fault fault)throws IOException{return restore(sandbox,v,v.destination().substring(0,v.destination().length()-4),fault);}
    Path restore(Path sandbox,Verified v,String name,Fault fault)throws IOException{
        need(BackupTransfer.projectName(name),"Nombre de destino inválido");
        need(v!=null&&v.issuer==this,"Recibo ajeno");Path src=root(sandbox);
        return locked(src,()->{
            // A directory sync unsupported by this filesystem fails before publication.
            dirSync.sync(src);
            recoverStaging(src);Path target=src.resolve(name+".seq");need(!Files.exists(target,NOFOLLOW_LINKS)&&!Files.exists(src.resolve(name+".seq.bak"),NOFOLLOW_LINKS)&&!Files.exists(src.resolve(name+".seq.new"),NOFOLLOW_LINKS),"Proyecto ya existe, no se sobrescribe");
            for(var e:v.samples.entrySet()){
                Path dst=src.resolve(e.getKey());if(Files.exists(dst,NOFOLLOW_LINKS)){byte[] prev=readFile(dst,SAMPLE);need(Arrays.equals(prev,e.getValue()),"Conflicto de muestra existente");}
            }
            Path stage=Files.createTempDirectory(src,".seqtik-stage-");
            try{
                Path p=stage.resolve("project.seq");write(p,v.project);need(Arrays.equals(readFile(p,PROJECT),v.project),"Fallo relectura");
                for(var e:v.samples.entrySet()){
                    Path dst=src.resolve(e.getKey());if(!Files.exists(dst,NOFOLLOW_LINKS)){
                        Path f=stage.resolve(e.getKey());write(f,e.getValue());need(Arrays.equals(readFile(f,SAMPLE),e.getValue()),"Fallo relectura muestra");
                        fault.at("before-sample");try{publishAbsent(dst,f);}catch(FileAlreadyExistsException race){need(Arrays.equals(readFile(dst,SAMPLE),e.getValue()),"Colisión muestra");}
                    }
                }
                dirSync.sync(src);fault.at("before-project");
                // Project is published last, atomically in the private filesystem.
                publishAbsent(target,p);dirSync.sync(src);need(Arrays.equals(readFile(target,PROJECT),v.project),"Fallo relectura proyecto");return target;
            }finally{cleanStage(stage);}
        });
    }
    private static void write(Path p,byte[] b)throws IOException{Files.write(p,b,CREATE_NEW,WRITE,NOFOLLOW_LINKS);flush(p);}
    private static void cleanStage(Path dir)throws IOException{
        if(!Files.isDirectory(dir,NOFOLLOW_LINKS)||Files.isSymbolicLink(dir))return;
        try(DirectoryStream<Path> children=Files.newDirectoryStream(dir)){
            for(Path p:children){String n=p.getFileName().toString();if((n.equals("project.seq")||digest(n))&&Files.isRegularFile(p,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(p))Files.deleteIfExists(p);else throw new IOException("Staging inesperado; no borrar");}
        }Files.deleteIfExists(dir);
    }
    private static void recoverStaging(Path root)throws IOException{
        try(DirectoryStream<Path> stages=Files.newDirectoryStream(root,".seqtik-stage-*")){
            for(Path p:stages)if(p.getFileName().toString().matches("\\.seqtik-stage-[0-9]+"))cleanStage(p);
        }
    }
    static byte[] receipt(Path zip,String id)throws IOException{
        need(id(id),"ID inválido");need(Files.isRegularFile(zip,NOFOLLOW_LINKS)&&!Files.isSymbolicLink(zip),"ZIP local inválido");
        try{MessageDigest md=MessageDigest.getInstance("SHA-256");int total=0;
            try(InputStream in=Files.newInputStream(zip,READ,NOFOLLOW_LINKS)){byte[] b=new byte[16384];for(int n;(n=in.read(b))!=-1;){need(n<=ARCHIVE-total,"Límite copia");md.update(b,0,n);total+=n;}}
            StringBuilder h=new StringBuilder();for(byte v:md.digest())h.append(String.format(Locale.ROOT,"%02x",v&255));
            return (h+"  "+id+".zip\n"+total+"\n").getBytes(StandardCharsets.UTF_8);
        }catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    static void verifyReceipt(Path zip,String id,byte[] receipt)throws IOException{need(Arrays.equals(receipt(zip,id),receipt),"Recibo ausente o incorrecto");}
}
