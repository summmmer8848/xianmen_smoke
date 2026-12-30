package cn.xianmen.sect;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;

/** Only touch the new-world temporary export. The generated save owns its preset. */
public final class SummitPreset {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("xianmen");
    private static JsonObject load(Path file)throws IOException{
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    private static JsonObject op(String type,Object a,Object b){
        var result=new JsonObject();
        result.addProperty("type","minecraft:"+type);
        result.add("argument1",a instanceof Number n?new JsonPrimitive(n):(JsonElement)a);
        result.add("argument2",b instanceof Number n?new JsonPrimitive(n):(JsonElement)b);
        return result;
    }
    public static synchronized void prepare(Path folder){
        if(!Files.isDirectory(folder))return;
        try(var entries=Files.newDirectoryStream(folder,"reterraforged-preset-*.zip")){
            for(Path file:entries){
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))continue;
                Path tmp=Files.createTempFile(folder,"summit",".tmp");
                try{
                    Files.copy(file,tmp,StandardCopyOption.REPLACE_EXISTING);
                    if(adjust(tmp)){
                        Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
                        LOG.info("Summit preset applied to {}",file);
                    }
                }finally{Files.deleteIfExists(tmp);}
            }
        }catch(IOException|RuntimeException e){LOG.warn("Keeping original terrain preset",e);}
    }
    private static boolean adjust(Path file)throws IOException{
        try(var zip=FileSystems.newFileSystem(file,Map.of())){
            var root=zip.getPath("/data/minecraft");
            var dim=root.resolve("dimension_type/overworld.json");
            if(!Files.exists(dim))return false;
            var type=load(dim);
            if(type.get("height").getAsInt()!=384)return false;
            var settings=root.resolve("worldgen/noise_settings/overworld.json");
            var noise=load(settings);
            var df=root.resolve("worldgen/density_function/overworld");
            var depth=load(df.resolve("depth.json"));
            var offset=load(df.resolve("offset.json"));
            var preset=zip.getPath("/data/reterraforged/reterraforged/worldgen/preset/preset.json");
            var config=load(preset);
            var general=config.getAsJsonObject("terrain").getAsJsonObject("general");
            // Respect non-default RTF exports and never rewrite an existing save.
            if(general.get("terrainSeedOffset").getAsInt()!=0 || general.get("terrainRegionSize").getAsInt()!=1200)
                return false;
            try(var in=SummitPreset.class.getResourceAsStream("/xianmen/plains_mountains.json")){
                if(in==null)return false;
                config=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            }
            if(!offset.toString().contains("reterraforged:height"))return false;
            type.addProperty("height",768);
            type.addProperty("logical_height",768);
            noise.getAsJsonObject("noise").addProperty("height",768);
            // Preserve sea level and floodplains. Original gradient falls by 1/128 per block.
            var gradient=depth.getAsJsonObject("argument1");
            gradient.addProperty("to_y",704);
            gradient.addProperty("to_value",-4.5);
            // Preserve the foothills, extend only remote ridges above Y=230. RTF exported the noise in units of 1/256.
            var ridge=op("max",0,op("add",offset,1.00375-230.0/128));
            var lifted=op("min",601.0/128-1.00375,op("add",offset,op("mul",1.20,ridge)));
            Files.writeString(preset,config.toString());
            Files.writeString(dim,type.toString());
            Files.writeString(settings,noise.toString());
            Files.writeString(df.resolve("depth.json"),depth.toString());
            Files.writeString(df.resolve("offset.json"),lifted.toString());
            return true;
        }
    }
}
