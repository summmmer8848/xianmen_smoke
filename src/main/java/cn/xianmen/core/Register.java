package cn.xianmen.core;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

public final class Register extends SavedData {
    public static final int RADIUS=96, GRAND_RADIUS=224;
    public record Home(BlockPos center, Household family, CompoundTag school) {
        public Home(BlockPos center, Household family){this(center,family,new CompoundTag());}
        public BlockPos quartersOrigin(){
            if(school.contains("lodgeOrigin"))return BlockPos.of(school.getLong("lodgeOrigin"));
            if(school.contains("wing13"))return BlockPos.of(school.getLong("wing13")).north(12);
            return school.getBoolean("courts")?center.offset(15,-5,43):school.getBoolean("palace")?center.offset(12,-5,12):center;
        }
        public int radius(){return school.getBoolean("mountain")?GRAND_RADIUS:RADIUS;}
        public boolean contains(BlockPos pos) {
            return Math.abs(pos.getX()-center.getX())<=radius() && Math.abs(pos.getZ()-center.getZ())<=radius();
        }
    }
    BlockPos prepared;
    CompoundTag layout=new CompoundTag();
    final Map<UUID,Home> homes = new HashMap<>();
    public static Register get(ServerPlayer p) {
        return world(p.server.overworld());
    }
    public boolean overlapsOther(BlockPos own,int x0,int z0,int x1,int z1){
        for(var h:homes.values()){
            var c=h.center();
            if(own.equals(c)||x0>c.getX()+h.radius()||x1<c.getX()-h.radius()||z0>c.getZ()+h.radius()||z1<c.getZ()-h.radius())continue;
            // Old saves can have closer neighbours. Divide only the shared zone.
            int x=c.getX()>own.getX()?Math.min(x1,c.getX()+h.radius()):Math.max(x0,c.getX()-h.radius());
            int z=c.getZ()>own.getZ()?Math.min(z1,c.getZ()+h.radius()):Math.max(z0,c.getZ()-h.radius());
            if(distance(c,x,z)<=distance(own,x,z))return true;
        }
        return false;
    }
    private static double distance(BlockPos center,int x,int z){
        return Math.hypot((double)x-center.getX(),(double)z-center.getZ());
    }
    public Home at(BlockPos pos){
        Home best=null;double nearest=Double.POSITIVE_INFINITY;
        for(var h:homes.values())if(h.contains(pos)){
            double d=distance(h.center(),pos.getX(),pos.getZ());
            if(d<nearest||d==nearest&&h.center().compareTo(best.center())<0){best=h;nearest=d;}
        }
        return best;
    }
    public static Register world(net.minecraft.server.level.ServerLevel w){
        return w.getDataStorage().computeIfAbsent(
            new Factory<>(Register::new,Register::load), "xianmen_homes");
    }
    private static Register load(CompoundTag tag, HolderLookup.Provider lookup) {
        Register r = new Register();
        r.layout=tag.getCompound("hillside");
        if(tag.contains("preparedCourt"))r.prepared=BlockPos.of(tag.getLong("preparedCourt"));
        for (Tag t : tag.getList("homes",Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag)t;
            r.homes.put(n.getUUID("owner"), new Home(BlockPos.of(n.getLong("center")),
                Household.restore(n.getString("name"),n.getString("step")),n.getCompound("school")));
        }
        return r;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        homes.forEach((id,h) -> {
            CompoundTag n = new CompoundTag();
            n.putUUID("owner", id);
            n.put("school",h.school.copy());
            n.putLong("center",h.center.asLong());
            n.putString("name",h.family.name());
            n.putString("step",h.family.step().name());
            list.add(n);
        });
        if(prepared!=null)tag.put("hillside",layout);
        if(prepared!=null)tag.putLong("preparedCourt",prepared.asLong());
        tag.putInt("version",3);
        tag.put("homes",list);
        return tag;
    }
}
