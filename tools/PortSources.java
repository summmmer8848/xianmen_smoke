import jadx.api.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Offline conversion only. Never add the 1.20.1 input or its libraries to the game's class path. */
class PortSources {
    static final String PACKAGE="com.longyu.xunxian.";
    static final String ROOT="src/main/resources/";
    static void entry(ZipOutputStream out,String name,byte[] data) throws Exception {
        if(!name.matches("[a-zA-Z0-9_./$-]+")||name.contains("..")||name.startsWith("/"))
            throw new IllegalArgumentException(name);
        ZipEntry e=new ZipEntry(name);
        e.setTime(0);out.putNextEntry(e);out.write(data);out.closeEntry();
    }
    static void read(Path input,Map<String,String> src,Set<String> retry,boolean simple) throws Exception {
        JadxArgs args=new JadxArgs();
        args.setThreadsCount(2);
        args.setInputFile(input.toFile());
        args.setSkipResources(true);
        args.setSkipFilesSave(true);
        if(simple)args.setDecompilationMode(DecompilationMode.SIMPLE);
        try(JadxDecompiler d=new JadxDecompiler(args)){
            d.load();
            for(JavaClass c:d.getClasses()){
                String key=c.getFullName();
                if(!key.startsWith(PACKAGE)||simple&&!retry.contains(key))continue;
                String s=c.getCode();
                if(s==null||s.isBlank()||s.contains("Method not decompiled")||s.contains("JADX ERROR")){
                    if(simple)throw new IllegalStateException(key);
                    retry.add(key);
                } else if(src.put(key,s)!=null)throw new IllegalStateException(key);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Path input=Path.of(args[0]),output=Path.of(args[1]);
        var digest=java.security.MessageDigest.getInstance("SHA-256");
        try(var raw=new java.security.DigestInputStream(Files.newInputStream(input),digest)){raw.transferTo(java.io.OutputStream.nullOutputStream());}
        if(!HexFormat.of().formatHex(digest.digest()).equals("5a919e1a6adfcef26e77fc8491369e5d8ee73c3ee33b11840a943dabcf5c460d"))
            throw new IllegalArgumentException("Unexpected input");
        var src=new TreeMap<String,String>();
        var retry=new TreeSet<String>();
        read(input,src,retry,false);
        read(input,src,retry,true);
        int count=0;
        Files.createDirectories(output.getParent());
        try(var out=new ZipOutputStream(Files.newOutputStream(output));var jar=new ZipFile(input.toFile())){
            entry(out,"README.txt",("Xunxian 0.3.0 - LongYu_ - All Rights Reserved. Private authorized port reference.\n"
                +"Reconstructed with JADX 1.5.7 for Forge 1.20.1. Not a buildable 1.21.1 mod. No relicense.\n"
                +"SIMPLE control flow: "+retry+"\n").getBytes(StandardCharsets.UTF_8));
            for(var item:src.entrySet())
                entry(out,"src/main/java/"+item.getKey().replace('.','/')+".java",item.getValue().getBytes(StandardCharsets.UTF_8));
            for(var it=jar.entries();it.hasMoreElements();){
                var z=it.nextElement();
                String n=z.getName();
                if(z.isDirectory()||!n.startsWith("assets/xunxian/")&&!n.startsWith("data/xunxian/")&&!n.startsWith("META-INF/licenses/xunxian-"))continue;
                if(n.endsWith(".class")||n.endsWith(".dll")||n.endsWith(".jar"))continue;
                try(var bytes=jar.getInputStream(z)){entry(out,ROOT+n,bytes.readAllBytes());}
                count++;
            }
        }
        System.out.println("Recovered "+src.size()+" top-level sources, "+retry.size()+" SIMPLE, "+count+" resources");
    }
}