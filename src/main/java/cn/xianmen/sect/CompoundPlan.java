package cn.xianmen.sect;

import cn.xianmen.core.Register;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import static cn.xianmen.sect.Blueprint.*;

/** One site table drives terrain, actual placement and the management ledger. */
final class CompoundPlan {
    private record Wing(int kind,int x,int z){}
    private static final List<Wing> COURT=List.of(
        new Wing(9,0,0), new Wing(13,15,55));
    private static BlockPos origin(BlockPos base,Wing wing,boolean mountain){
        return mountain&&wing.kind==12?Valley.gate(base):base.offset(wing.x,0,wing.z);
    }
    static void register(ServerPlayer p, Register.Home h){
        var d=h.school();
        var base=h.center().below(5);
        d.putBoolean("courts",false);
        d.putBoolean("terraces",false);
        if(!d.contains("hallBase"))d.putLong("hallBase",base.asLong());
        if(!d.contains("lodgeBase"))d.putLong("lodgeBase",base.offset(15,0,55).asLong());
        d.putLong("lodgeOrigin",BlockPos.of(d.getLong("lodgeBase")).north(12).asLong());
        d.putBoolean("starterBuildings",true);
    }
    private final Map<BlockPos,BlockState> paths=new LinkedHashMap<>();
    private void road(int x,int z,int endX,int endZ,int radius){
        for(int i=x;i<=endX;i++)for(int j=z;j<=endZ;j++)for(int k=-radius;k<=radius;k++){
            var q=new BlockPos(i+(x==endX?k:0),0,j+(z==endZ?k:0));
            var tile=Math.abs(k)==radius?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS;
            paths.put(q,tile.defaultBlockState());
        }
    }
    CompoundPlan(){
        road(0,12,0,55,2);
        road(0,55,15,55,2);
    }
    BlockPos place(ServerLevel w,BlockPos at,int tolerance){
        // Check all columns before the first write, including new wings on uneven terrain.
        var columns=new LinkedHashSet<>(paths.keySet());
        for(var wing:COURT){
            var plan=ALL[wing.kind];
            for(int x=-plan.w;x<=plan.w;x++)for(int z=-plan.d;z<=plan.d;z++)
                columns.add(new BlockPos(wing.x+x,0,wing.z+z));
        }
        var floors=new HashMap<BlockPos,Integer>();
        int low=w.getMaxBuildHeight(),high=w.getMinBuildHeight();
        for(var c:columns){
            var q=at.offset(c);
            if(!w.getWorldBorder().isWithinBounds(q))return null;
            int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q.getX(),q.getZ())-1;
            // Heightmaps include trunks. Grade the site against the terrain below them.
            while(y>w.getMinBuildHeight()&&w.getBlockState(new BlockPos(q.getX(),y,q.getZ())).is(net.minecraft.tags.BlockTags.LOGS))y--;
            if(y<=w.getMinBuildHeight())return null;
            floors.put(c,y);low=Math.min(low,y);high=Math.max(high,y);
            if(high-low>tolerance)return null;
        }
        int grade=floors.values().stream().mapToInt(Integer::intValue).sorted().skip(floors.size()/2).findFirst().orElseThrow();
        if(grade+ALL[9].height>w.getMaxBuildHeight())return null;
        BlockPos base=new BlockPos(at.getX(),grade,at.getZ());
        Map<BlockPos,Integer> tops=new HashMap<>();
        for(var c:columns){
            var q=base.offset(c);
            int top=w.getHeight(Heightmap.Types.WORLD_SURFACE,q.getX(),q.getZ())-1;
            tops.put(c,top);
            for(int y=Math.min(grade,floors.get(c));y<=top;y++){
                var pos=new BlockPos(q.getX(),y,q.getZ());
                var b=w.getBlockState(pos);
                if(b.hasBlockEntity()||b.getDestroySpeed(w,pos)<0)return null;
            }
        }
        var nearby=w.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                new net.minecraft.world.phys.AABB(base).inflate(80,35,80),e->e.isAlive()&&!e.isSpectator());
        for(var c:columns){
            var q=base.offset(c);
            for(int y=tops.get(c);y>grade;y--)w.setBlock(q.above(y-grade),Blocks.AIR.defaultBlockState(),18);
            for(int y=floors.get(c)+1;y<=grade;y++)w.setBlock(q.below(grade-y),Blocks.STONE_BRICKS.defaultBlockState(),18);
        }
        // Lift creatures left below the new grade before testing actual building collisions.
        for(var e:nearby){
            var key=e.blockPosition().subtract(base).atY(0);
            if(columns.contains(key)&&e.getY()<=grade&&e.getY()>=floors.get(key)-1)
                e.teleportTo(e.getX(),grade+1,e.getZ());
        }
        paths.forEach((c,b)->w.setBlock(base.offset(c),b,18));
        for(var wing:COURT){
            var origin=base.offset(wing.x,0,wing.z);
            var plan=ALL[wing.kind];
            for(var part:plan.parts)w.setBlock(origin.offset(part.delta()),part.state(),18);
            plan.evacuate(w,origin,0);
            Decor.place(w,wing.kind,origin,ROT[0]);
        }
        return base.above(5);
    }
}
