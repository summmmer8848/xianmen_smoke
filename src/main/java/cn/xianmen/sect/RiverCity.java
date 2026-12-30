package cn.xianmen.sect;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import static java.lang.Math.*;

/** Qingxi, laid out on the west bank of the surveyed river. Only called during first spawn. */
final class RiverCity {
    static final int X=3424,Z=-736;
    private static final int EDGE=72;
    private static final Map<String,Blueprint> PLANS=new HashMap<>();
    private final ServerLevel w;
    private final RandomSource rng=RandomSource.create(Valley.SEED);
    private final BlockPos town;

    private RiverCity(ServerLevel w){
        this.w=w;
        town=new BlockPos(X,max(w.getSeaLevel()+2,ground(X,Z)),Z);
    }
    private int ground(int x,int z){
        int y=w.getChunk(x>>4,z>>4).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15);
        while(y>w.getMinBuildHeight()&&w.getBlockState(new BlockPos(x,y,z)).is(BlockTags.LOGS))y--;
        return y;
    }
    private void set(BlockPos p,Block b){w.setBlock(p,b.defaultBlockState(),18);}
    private void pad(BlockPos p,Block surface){
        int y=ground(p.getX(),p.getZ());
        int height=w.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ());
        for(int i=height-1;i>p.getY();i--)set(p.atY(i),Blocks.AIR);
        for(int i=y+1;i<p.getY();i++)set(p.atY(i),i<p.getY()-2?Blocks.STONE:Blocks.DIRT);
        set(p,surface);
    }
    private void place(String name,BlockPos p,Rotation turn){
        var plan=PLANS.computeIfAbsent(name,k->new Blueprint(k,"river_"+k));
        for(var part:plan.parts)w.setBlock(p.offset(part.delta().rotate(turn)),part.state().rotate(turn),18);
    }
    private void label(BlockPos p,String name){
        w.setBlock(p,Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION,0),18);
        if(w.getBlockEntity(p) instanceof SignBlockEntity sign){
            var t=sign.getFrontText().setColor(DyeColor.YELLOW).setHasGlowingText(true)
                .setMessage(1,Component.literal(name)).setMessage(2,Component.literal("· 清溪城 ·"));
            sign.setText(t,true);sign.setWaxed(true);sign.setChanged();
        }
    }
    private void building(String key,int x,int z,String name){
        var base=town.offset(x,0,z);
        place(key,base,Rotation.NONE);
        var plan=PLANS.get(key);
        label(base.offset(3,1,plan.d+1),name);
    }
    private void lantern(BlockPos p){
        set(p,Blocks.CHISELED_STONE_BRICKS);
        set(p.above(),Blocks.DARK_OAK_FENCE);set(p.above(2),Blocks.DARK_OAK_FENCE);
        set(p.above(3),Blocks.OCHRE_FROGLIGHT);set(p.above(4),Blocks.DEEPSLATE_TILE_SLAB);
    }
    private void walls(){
        for(var rot:Rotation.values()){
            var gate=town.offset(new BlockPos(0,0,EDGE).rotate(rot));
            for(int x=-EDGE;x<=EDGE;x++)for(int z=-2;z<=2;z++){
                var p=gate.offset(new BlockPos(x,0,z).rotate(rot));
                boolean arch=abs(x)<=4;
                for(int y=1;y<=8;y++){
                    if(arch&&y<=min(6,8-abs(x)))continue;
                    var b=y==8?Blocks.POLISHED_ANDESITE:
                            y<=2||y==7||abs(x)==5||x%12==0?Blocks.DEEPSLATE_BRICKS:
                            rng.nextInt(12)==0?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS;
                    set(p.above(y),b);
                }
                if(abs(x)>8&&abs(x)<EDGE-5&&abs(z)==2){
                    set(p.above(9),Blocks.STONE_BRICKS);
                    if(z==2&&(x&2)==0)set(p.above(10),Blocks.STONE_BRICK_SLAB);
                }
            }
            for(int s:new int[]{-1,1}){
                var pillar=gate.offset(new BlockPos(s*5,0,3).rotate(rot));
                for(int i=1;i<=7;i++)set(pillar.above(i),Blocks.STRIPPED_MANGROVE_LOG);
                set(pillar.above(8),Blocks.WAXED_CUT_COPPER);
                lantern(gate.offset(new BlockPos(s*7,1,5).rotate(rot)));
                // Stair up from the inner street to the parapet.
                for(int i=1;i<=8;i++)for(int k=0;k<3;k++){
                    var p=gate.offset(new BlockPos(s*(14+k),0,i-11).rotate(rot));
                    for(int j=1;j<i;j++)set(p.above(j),Blocks.STONE_BRICKS);
                    w.setBlock(p.above(i),Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING,rot.rotate(Direction.SOUTH)),18);
                    if(i==8)set(gate.offset(new BlockPos(s*(14+k),9,-2).rotate(rot)),Blocks.AIR);
                }
            }
            place("gate",gate.above(8),rot);
            place("watch",gate.offset(new BlockPos(EDGE,8,0).rotate(rot)),rot);
        }
    }
    private static boolean avenue(int x,int z){
        int ax=abs(x);
        if(ax<=3&&(z>=-24||z<=-61)||abs(ax-23)<=2||abs(ax-64)<=2)return true;
        if(abs(z-5)<=3||abs(z)<=2&&ax>=60||abs(z-35)<=2||abs(z-60)<=2)return true;
        if(abs(z+63)<=2||abs(z+24)<=2)return true;
        return z>5&&abs(ax-45)<=1;
    }
    private void streets(){
        for(int i=-94;i<=94;i++)for(int j=-94;j<=94;j++){
            int d=max(abs(i),abs(j))-78;
            if(d>0){
                int y=ground(X+i,Z+j);
                if(y>w.getSeaLevel()+1 && abs(y-town.getY())>=2){
                    int goal=town.getY()+round((y-town.getY())*d/16f);
                    pad(new BlockPos(X+i,goal,Z+j),Blocks.GRASS_BLOCK);
                }
                continue;
            }
            var p=town.offset(i,0,j);
            var b=avenue(i,j)?((abs(i)==3||floorMod(j,11)==0)?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS):Blocks.GRASS_BLOCK;
            pad(p,b);
        }
        walls();
        building("court",0,-42,"清溪府衙");
        building("inn",-43,-10,"听雨酒楼");building("smith",43,-10,"百炼铁铺");
        for(int s:new int[]{-1,1}){
            building("villa",s*46,-43,s<0?"沈氏别院":"林氏园林");
            for(int i=0;i<3;i++){
                int x=s*(12+21*i);
                for(int j=0;j<=1;j++){
                    int k=floorMod(i+j+s,3);
                    building("house"+k,x,21+26*j,new String[]{"舆图人家","织造坊","制箭坊"}[k]);
                }
            }
            for(int i=0;i<2;i++)place("market"+i,town.offset(s*12,0,-7-10*i),Rotation.NONE);
            for(int x:new int[]{5,26,61})for(int z:new int[]{-23,8,35,60})lantern(town.offset(s*x,1,z));
            for(int x:new int[]{6,27,40,60})for(int z:new int[]{12,31,39,56}){
                MountainGrove.plant(w,town.offset(s*x,1,z),rng,z!=39);
            }
            for(int z:new int[]{-54,-41,-31}){
                MountainGrove.plant(w,town.offset(s*28,1,z),rng,true);
            }
        }
        // Residents can reach the beds and workstations on either side of the market.
        for(int x:new int[]{-44,-32,-21,-12,12,21,32,44}){
            var villager=EntityType.VILLAGER.create(w);
            if(villager==null)continue;
            villager.moveTo(X+x+.5,town.getY()+1,Z+5.5,0,0);
            w.addFreshEntity(villager);
        }
    }
    private void quay(){
        int shore=79;
        while(shore<191&&ground(X+shore,Z)>w.getSeaLevel())shore++;
        int deck=w.getSeaLevel()+1;
        for(int i=79;i<=shore+11;i++){
            int y=town.getY()-(town.getY()-deck)*min(i-78,shore-78)/max(1,shore-78);
            for(int j=-2;j<=2;j++){
                var p=new BlockPos(X+i,y,Z+j);
                if(i<shore)pad(p,Blocks.STONE_BRICKS);
                else set(p,Blocks.SPRUCE_PLANKS);
                if(abs(j)==2&&i%4==0){
                    for(int k=1;k<=14&&w.getBlockState(p.below(k)).canBeReplaced();k++)set(p.below(k),Blocks.SPRUCE_LOG);
                    set(p.above(),Blocks.SPRUCE_LOG);set(p.above(2),Blocks.LANTERN);
                }
            }
        }
    }
    private void path(BlockPos a,BlockPos b){
        int dx=b.getX()-a.getX(),dz=b.getZ()-a.getZ(),len=max(1,max(abs(dx),abs(dz)));
        for(int i=0;i<=len;i++){
            int x=a.getX()+round((float)i*dx/len),z=a.getZ()+round((float)i*dz/len);
            int y=a.getY()+round((float)i*(b.getY()-a.getY())/len);
            var p=new BlockPos(x,y,z);
            for(int s=-2;s<=2;s++){
                var q=abs(dz)>=abs(dx)?p.offset(s,0,0):p.offset(0,0,s);
                pad(q,abs(s)==2?Blocks.POLISHED_ANDESITE:((x+z+s)%9==0?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS));
            }

        }
    }
    private void mountain(BlockPos start){
        var last=start;
        // Survey the long road along the west bank, maintaining a walkable grade.
        int span=town.getZ()-78-start.getZ();
        for(int dz=12;dz<span-6;dz+=12){
            double t=(double)dz/span;
            int curve=(int)round(sin(PI*t)*(24*sin(5*PI*t)+9*sin(11*PI*t)));
            int x=start.getX()+(int)round(t*(X-start.getX()))+curve,z=start.getZ()+dz;
            int rise=max(-10,min(10,ground(x,z)-last.getY()));
            var end=new BlockPos(x,last.getY()+rise,z);
            path(last,end);
            if(dz%60==0){
                var shoulder=end.east((dz%120==0?1:-1)*4);
                pad(shoulder,Blocks.STONE_BRICKS);lantern(shoulder.above());
            }
            if(dz%24==0){
                for(int s:new int[]{-1,1}){
                    int tx=x+s*(7+rng.nextInt(3));
                    var tree=new BlockPos(tx,ground(tx,z)+1,z);
                    if(w.getBlockState(tree.below()).is(BlockTags.DIRT))MountainGrove.plant(w,tree,rng,dz%120==0);
                }
            }
            last=end;
        }
        path(last,town.north(78));
        var tower=start.offset(-73,0,-143);
        tower=tower.atY(ground(tower.getX(),tower.getZ())+1);
        for(int i=-12;i<=12;i++)for(int j=-12;j<=12;j++)pad(tower.offset(i,0,j),Blocks.STONE_BRICKS);
        place("pagoda",tower,Rotation.NONE);
        var foot=start.offset(-46,0,-86);
        path(tower.south(12),foot.offset(-14,0,-16).atY(tower.getY()-3));
        var bend=foot.west(14).atY(ground(foot.getX(),foot.getZ()));
        path(foot.offset(-14,0,-16).atY(tower.getY()-3),bend);
        path(bend,foot.west(2).atY(bend.getY()));
        for(int i=0;i<560;i++){
            int x=start.getX()+rng.nextInt(209)-104,z=start.getZ()+rng.nextInt(203)-190;
            int y=ground(x,z);
            var p=new BlockPos(x,y,z);
            if(!w.getBlockState(p).is(BlockTags.DIRT))continue;
            if(abs(x-start.getX())<10||p.distManhattan(tower)<=16||p.getZ()>start.getZ()-145&&abs(x-start.getX())<48&&p.getZ()<start.getZ()-104)continue;
            MountainGrove.plant(w,p.above(),rng,rng.nextInt(4)==0);
        }
    }

    static void prepare(Set<ChunkPos> chunks,BlockPos hall){
        // Height queries on missing chunks return the build floor. Load the road and riverbank first.
        for(int cx=(X-96)>>4;cx<=(X+202)>>4;cx++)
            for(int cz=(Z-96)>>4;cz<=(Z+96)>>4;cz++)chunks.add(new ChunkPos(cx,cz));
        for(int cx=(Math.min(X,hall.getX())-48)>>4;cx<=(Math.max(X,hall.getX())+48)>>4;cx++)
            for(int cz=(hall.getZ()+148)>>4;cz<(Z-96)>>4;cz++)chunks.add(new ChunkPos(cx,cz));
    }

    static void build(ServerLevel w,BlockPos start){
        var city=new RiverCity(w);
        city.streets();
        Valley.progress=97;
        city.mountain(start);
        city.quay();
        CityRegistry.registerQingxi(w,city.town);
        org.slf4j.LoggerFactory.getLogger("xianmen").info("Qingxi ready at {}",city.town);
    }
}
