import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.InflaterInputStream;
import net.minecraft.nbt.*;
public final class CheckSave {
    public static void main(String[] args) throws Exception {
        Path folder=Path.of(args[0]);
        var level=NbtIo.readCompressed(folder.resolve("level.dat"),NbtAccounter.unlimitedHeap()).getCompound("Data");
        if(!level.getString("LevelName").startsWith("清溪城 · 三门闹市") || level.getInt("DataVersion")!=3955 || level.contains("Player") || level.getInt("SpawnZ")!=242 || level.getFloat("SpawnAngle")!=-180)throw new IOException("level.dat");
        int chunks=0,entities=0,tiles=0;
        var names=new TreeSet<String>();
        for(String group:List.of("region","entities")){
            try(var files=Files.newDirectoryStream(folder.resolve(group),"*.mca")){
                for(Path file:files){
                    byte[] bytes=Files.readAllBytes(file);
                    var b=ByteBuffer.wrap(bytes);
                    for(int i=0;i<1024;i++){
                        int ref=b.getInt(i*4);if(ref==0)continue;
                        int offset=(ref>>>8)*4096;
                        int size=b.getInt(offset)-1;
                        if(b.get(offset+4)!=2)throw new IOException("codec");
                        try(var buf=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(bytes,offset+5,size)))){
                            var c=NbtIo.read(buf);
                            if(c.getInt("DataVersion")!=3955)throw new IOException("version");
                            if(group.equals("entities")){entities+=c.getList("Entities",10).size();continue;}
                            if(!"minecraft:full".equals(c.getString("Status")))throw new IOException("status");
                            chunks++;
                            tiles+=c.getList("block_entities",10).size();
                            for(var s:c.getList("sections",10)){
                                var p=((CompoundTag)s).getCompound("block_states");
                                var states=p.getList("palette",10);
                                if(states.isEmpty())throw new IOException("palette");
                                for(var state:states)names.add(((CompoundTag)state).getString("Name"));
                                if(states.size()>1){
                                    int bits=Math.max(4,32-Integer.numberOfLeadingZeros(states.size()-1)),n=64/bits;
                                    if(p.getLongArray("data").length!=(4096+n-1)/n)throw new IOException("section");
                                }
                            }
                        }
                    }
                }
            }
        }
        if(chunks!=1156||entities<3||!names.containsAll(Set.of("minecraft:light","minecraft:white_wall_banner","minecraft:red_wall_banner","minecraft:cherry_planks")))throw new IOException("content");
        System.out.printf("%s : %d chunks, %d entities, %d block entities, %d block IDs%n",level.getString("LevelName"),chunks,entities,tiles,names.size());
    }
}
