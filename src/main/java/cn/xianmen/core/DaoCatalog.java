package cn.xianmen.core;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class DaoCatalog {
    private DaoCatalog(){}
    public record Appearance(String id,String name,String motion,int tier){}
    public static final List<Appearance> BEASTS=List.of(load("beast",Appearance[].class));
    public static final List<Appearance> VESSELS=List.of(load("vessel",Appearance[].class));
    public static <T> T load(String name,Class<T> type){
        try(var in=DaoCatalog.class.getResourceAsStream("/xianmen/dao/"+name+".json");
            var reader=new InputStreamReader(Objects.requireNonNull(in,name),StandardCharsets.UTF_8)){
            var rows=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("entries");
            return new Gson().fromJson(Objects.requireNonNull(rows,name),type);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
