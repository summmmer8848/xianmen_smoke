package cn.xianmen.sect;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import static java.lang.Math.*;

/** Local woodland on the original RTF surface, including chunks first visited long after the start. */
public final class MountainGrove extends Feature<NoneFeatureConfiguration> {
    private MountainGrove(){super(NoneFeatureConfiguration.CODEC);}
    public static void register(IEventBus bus){
        DeferredRegister<Feature<?>> features=DeferredRegister.create(Registries.FEATURE,"xianmen");
        features.register("mountain_grove",MountainGrove::new);
        features.register(bus);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context){
        WorldGenLevel level=context.level();
        if(level.getSeed()!=Valley.SEED||level.getMaxBuildHeight()<640)return false;
        BlockPos origin=context.origin();
        int dx=origin.getX()-Valley.HALL_X,dz=origin.getZ()-Valley.HALL_Z;
        double distance=hypot(dx,dz);
        if(distance>3850)return false;
        var rng=context.random();
        boolean changed=false;
        int tries=distance<3200?9:(int)((3850-distance)*9/650);
        for(int i=0;i<tries;i++){
            int x=origin.getX()+rng.nextInt(16),z=origin.getZ()+rng.nextInt(16);
            int u=x-Valley.HALL_X,v=z-Valley.HALL_Z;
            if(v>=-43&&v<=156&&abs(u)<(v<36?46:v<70?63:v<110?46:v<132?31:15))continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
            if(y<80||y>394||y>318&&rng.nextInt(76)<y-318)continue;
            if(y<96 && rng.nextInt(16)>y-80)continue;
            var base=new BlockPos(x,y,z);
            var floor=level.getBlockState(base.below());
            if(!floor.is(BlockTags.DIRT)&&!floor.is(Blocks.STONE)&&!floor.is(Blocks.SNOW_BLOCK)
                    &&!floor.is(Blocks.GRAVEL)&&!floor.is(Blocks.ANDESITE))continue;
            double patch=sin(u*.051+cos(v*.086))+cos(v*.069+u*.024);
            boolean flower=y<204&&rng.nextInt(100)<(patch>1.05?68:8);
            if(plant(level,base,rng,flower)){
                if(!floor.is(BlockTags.DIRT))level.setBlock(base.below(),Blocks.PODZOL.defaultBlockState(),18);
                changed=true;
            }
        }
        return changed;
    }

    private static boolean paved(LevelAccessor level,BlockPos p){
        var s=level.getBlockState(p);
        return s.is(Blocks.STONE_BRICKS)||s.is(Blocks.STONE_BRICK_STAIRS)||s.is(Blocks.POLISHED_ANDESITE)
            ||s.is(Blocks.MOSSY_STONE_BRICKS)||s.is(Blocks.SPRUCE_PLANKS);
    }
    static boolean plant(LevelAccessor level,BlockPos base,RandomSource rng,boolean flower){
        int height=flower?4+rng.nextInt(4):7+rng.nextInt(8);
        for(int y=0;y<=height+1;y++){
            var state=level.getBlockState(base.above(y));
            if(!state.canBeReplaced()||!state.getFluidState().isEmpty()||state.is(BlockTags.LEAVES))return false;
        }
        Block log=flower?Blocks.CHERRY_LOG:Blocks.SPRUCE_LOG;
        Block leaves=flower?Blocks.CHERRY_LEAVES:Blocks.SPRUCE_LEAVES;
        var crown=leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int y=0;y<height;y++)level.setBlock(base.above(y),log.defaultBlockState(),18);
        int lift=flower?height-2:height/3;
        for(int y=lift;y<=height+1;y++){
            int depth=height+1-y;
            int radius=flower?(depth==0?2:3):depth==0?0:min(3,(depth+2)/3)-(depth%3==1&&depth>2?1:0);
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
                int r=x*x+z*z;
                if(r>radius*radius+1||r>2&&rng.nextInt(6)==0)continue;
                var p=base.offset(x,y,z);
                if(!level.isEmptyBlock(p))continue;
                if(level instanceof net.minecraft.server.level.ServerLevel && (paved(level,p.below())||paved(level,p.below(2))))continue;
                level.setBlock(p,crown,18);
            }
        }
        return true;
    }
}
