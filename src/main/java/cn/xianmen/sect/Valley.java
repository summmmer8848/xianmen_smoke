package cn.xianmen.sect;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.*;
import static java.lang.Math.*;

/** New worlds only. The generator owns the landscape, we cut individual foundations and paths. */
public final class Valley {
    public static volatile int progress=-1;
    static final long SEED=732916235L;
    static final int HALL_X=3456,HALL_Z=-1920;
    public static final int CITY_X = RiverCity.X, CITY_Z = RiverCity.Z;

    public static boolean hasRiverCity(ServerLevel world, BlockPos hall) {
        return world.getSeed() == SEED && hall != null && hall.getX() == HALL_X && hall.getZ() == HALL_Z;
    }

    public static boolean isYangshuo(ServerLevel world) {
        return YangshuoWorld.isMainWorld(world);
    }

    private static final int RADIUS=25, BACKGROUND=131*131;
    private static final TicketType<ChunkPos> SURVEY=TicketType.create("xianmen_valley",Comparator.comparingLong(ChunkPos::toLong));
    private static final TicketType<ChunkPos> WARM=TicketType.create("xianmen_warm",Comparator.comparingLong(ChunkPos::toLong),120);
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("xianmen");
    private final ServerLevel w;
    private final CompoundTag layout;
    private final DensityFunction depth;
    private final List<BlockPos> route=new ArrayList<>();
    private final Set<ChunkPos> tickets=new LinkedHashSet<>();
    private final boolean flat;
    private Valley(ServerLevel world,CompoundTag data){
        w=world;layout=data;
        flat=w.getChunkSource().getGenerator() instanceof FlatLevelSource;
        depth=w.getChunkSource().randomState().router().depth();
    }
    // Compatibility with unclaimed estates created before hillside layouts.
    static BlockPos gate(BlockPos base){return base.offset(0,-18,122);}
    public static BlockPos start(BlockPos center,CompoundTag data){
        if(data.getBoolean("yangshuo"))return center.above();
        if(data.contains("lodgeBase"))return BlockPos.of(data.getLong("lodgeBase")).offset(0,1,9);
        return (data.contains("wing12")?BlockPos.of(data.getLong("wing12")):gate(center.below(5))).offset(0,1,9);
    }
    private int estimate(int x,int z){
        return (int)round(99.2+128*depth.compute(new DensityFunction.SinglePointContext(x,64,z)));
    }
    private BlockPos survey(){
        if(flat||w.getMaxBuildHeight()<640)return BlockPos.ZERO;
        if(w.getSeed()==SEED && abs(estimate(HALL_X,HALL_Z)-148)<=2
                && abs(estimate(HALL_X,HALL_Z+128)-107)<=2 && abs(estimate(RiverCity.X,RiverCity.Z)-75)<=2){
            return new BlockPos(HALL_X,148,HALL_Z);
        }
        if(w.getSeed()==6371908L && abs(estimate(3168,1120)-197)<=2 && abs(estimate(3168,1248)-161)<=2){
            var site=new BlockPos(3168,197,1120);
            // Sample the density field without loading the remote summit chunks.
            var peak=site;
            for(int dx=-640;dx<=640;dx+=64)for(int dz=-768;dz<0;dz+=64){
                int x=site.getX()+dx,z=site.getZ()+dz,height=estimate(x,z);
                if(height>peak.getY())peak=new BlockPos(x,height,z);
            }
            LOG.info("Estimated ridge near the default terrace {}",peak);
            return site;
        }
        double best=Double.NEGATIVE_INFINITY;
        BlockPos site=BlockPos.ZERO;
        int peak=0,plain=0,water=0;
        // Sample density only. Generating all survey chunks would stall the integrated server.
        int[][] grid=new int[481][481];
        boolean[][] river=new boolean[481][481];
        var cache=w.getChunkSource();
        var biomes=cache.getGenerator().getBiomeSource();
        var sampler=cache.randomState().sampler();
        for(int i=0;i<481;i++){
            for(int j=0;j<481;j++){
                int x=(i-240)*32,z=(j-240)*32;
                grid[i][j]=estimate(x,z);
                if(grid[i][j]<=65)river[i][j]=biomes.getNoiseBiome(x>>2,15,z>>2,sampler)
                    .is(net.minecraft.tags.BiomeTags.IS_RIVER);
            }
            progress=i/31;
        }
        int highest=0;
        for(int i=15;i<466;i++)for(int j=15;j<466;j++){
            int y=grid[i][j];
            if(y<99||y>330)continue;
            int penalty=abs(y-205),drop=y-grid[i][j+4];
            if(drop<10||drop>68)continue;
            for(int b=-1;b<=4;b++)for(int a=-1;a<=1;a++){
                int ideal=y-max(0,b-1)*12;
                penalty+=abs(grid[i+a][j+b]-ideal)*4;
                if(grid[i+a][j+b]<66)penalty+=1200;
            }
            if(2300-penalty<best)continue;
            int high=0,level=0,wet=0;
            for(int a=-14;a<=14;a++)for(int b=-14;b<=14;b++){
                int v=grid[i+a][j+b];
                if(b<0)high=max(high,v);
                if(v>=65&&v<=87)level++;
                if(a*a+b*b<=196&&river[i+a][j+b])wet++;
            }
            highest=max(highest,high);
            int x=(i-240)*32,z=(j-240)*32;
            int score=min(600,high)+min(level,90)*4+min(10,wet)*20+(wet>0?1100:0)-penalty;
            if(score<=best)continue;
            for(int a=-42;a<=42;a+=14)for(int b=-30;b<=135;b+=15){
                int delta=abs(estimate(x+a,z+b)-(y-max(0,b-36)*36/103));
                score-=max(0,delta-5);
            }
            if(score>best){
                LOG.info("Candidate {},{} y={} peak={} river={} plains={} foot={} grade={}",x,z,y,high,wet,level,grid[i][j+4],score);
                best=score;site=new BlockPos(x,y,z);
                peak=high;plain=level;water=wet;
            }
        }
        int summit=0;
        for(int a=-10;a<=10;a++)for(int b=-12;b<0;b++){
            int y=grid[site.getX()/32+240+a][site.getZ()/32+240+b];
            if(y>summit){
                summit=y;
                if(y>=598)LOG.info("Summit ridge x={} z={} y={}",site.getX()+32*a,site.getZ()+32*b,y);
            }
        }
        for(int a=-12;a<=12;a++)for(int b=-12;b<=12;b++){
            int i=site.getX()/32+240+a,j=site.getZ()/32+240+b;
            if(river[i][j] && a*a+b*b<=144 && water>0){
                LOG.info("River sample x={} z={} elevation={}",site.getX()+32*a,site.getZ()+32*b,grid[i][j]);
                water=-water;
            }
        }
        LOG.info("Summit maximum sampled {}",highest);
        LOG.info("Summit survey {} peak={} plain={} water={} seed={}",site,peak,plain,abs(water),w.getSeed());
        return site;
    }
    // A single request at a time. Save a cursor, never permanently force the outer chunks.
    public static void warm(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)||p.tickCount<200||p.tickCount%6!=0
            ||p.serverLevel()!=p.server.overworld()||p.server.getAverageTickTimeNanos()>38_000_000L)return;
        var home=cn.xianmen.core.Xianmen.home(p);
        if(home==null||!home.contains(p.blockPosition()))return;
        var tag=home.school();
        int n=tag.getInt("surveyNext");
        int limit=tag.getInt("surveyLimit");
        if(limit<=0)limit=65*65; // Keep old saves on their original budget.
        if(n<625||n>=limit)return;
        int radius=((int)sqrt(n)+1)/2;
        int index=n-(2*radius-1)*(2*radius-1),side=index/(2*radius),k=index%(2*radius)-radius;
        int dx=switch(side){case 0->k;case 1->radius;case 2->-k;default->-radius;};
        int dz=switch(side){case 0->-radius;case 1->k;case 2->radius;default->-k;};
        var origin=new ChunkPos(start(home.center(),tag));
        var cache=p.serverLevel().getChunkSource();
        int x=origin.x+dx,z=origin.z+dz;
        // getChunkFuture blocks when called by the tick thread. Let the distance
        // manager schedule one full chunk and poll only the already loaded cache.
        var pos=new ChunkPos(x,z);
        if(cache.getChunkNow(x,z)==null){
            cache.addRegionTicket(WARM,pos,0,pos);
            return;
        }
        cache.removeRegionTicket(WARM,pos,0,pos);
        tag.putInt("surveyNext",n+1);
        if(n+1==limit||(n+1)%512==0)LOG.info("Valley warm {}/{}",n+1,limit);
        if(n%16==0||n+1==limit)cn.xianmen.core.Register.get(p).setDirty();
    }
    private int ground(int x,int z){
        int y=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        while(y>w.getMinBuildHeight()&&w.getBlockState(new BlockPos(x,y,z)).is(net.minecraft.tags.BlockTags.LOGS))y--;
        return y;
    }
    public static BlockPos generate(ServerLevel w,CompoundTag data){
        if (YangshuoWorld.isMainWorld(w)) return YangshuoWorld.prepare(w, data);
        var v=new Valley(w,data);
        progress=0;
        try{return v.raise();}
        finally{
            for(var c:v.tickets)w.getChunkSource().removeRegionTicket(SURVEY,c,0,c);
            progress=-1;
        }
    }
    private record Yard(int z,int left,int right,int west,int east){}
    private static final Yard[] ROWS={
        new Yard(64,10,8,18,18),new Yard(100,7,11,24,22),new Yard(122,0,13,17,17)};
    private BlockPos raise(){
        long started=System.nanoTime();
        var site=survey();
        progress=16;
        var spawn=new ChunkPos(site.south(148));
        for(int r=0;r<=RADIUS;r++)for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)
            if(max(abs(i),abs(j))==r)tickets.add(new ChunkPos(spawn.x+i,spawn.z+j));
        var cache=w.getChunkSource();
        boolean buildTown=hasRiverCity(w,site);
        int count=tickets.size();
        var townChunks=new HashSet<ChunkPos>();
        if(buildTown){
            RiverCity.prepare(townChunks,site);
            tickets.addAll(townChunks);
        }
        var chunks=new ArrayList<>(tickets);
        for(int i=0;i<chunks.size();i+=48){
            int end=min(i+48,chunks.size());
            for(var c:chunks.subList(i,end))cache.addRegionTicket(SURVEY,c,0,c);
            for(int j=i;j<end;j++){
                var c=chunks.get(j);
                w.getChunk(c.x,c.z);
                progress=16+56*(j+1)/chunks.size();
            }
            // Keep the estate and town cached. Outer rings can save and unload as we go.
            for(var c:chunks.subList(i,end)){
                if(max(abs(c.x-spawn.x),abs(c.z-spawn.z))>12&&!townChunks.contains(c)){
                    cache.removeRegionTicket(SURVEY,c,0,c);
                    tickets.remove(c);
                }
            }
        }
        int x=site.getX(),z=site.getZ();
        int floor=ground(x,z),foot=ground(x,z+139);
        int drop=flat?0:max(35,min(39,floor-foot));
        int top=flat?floor:min(w.getMaxBuildHeight()-50,max(w.getSeaLevel()+drop+2,max(floor+2,foot+drop)));
        var hall=site.atY(top);
        LOG.info("Terrace survey {}",java.util.stream.IntStream.rangeClosed(-2,9).map(i->ground(x,z+i*16)).boxed().toList());
        if(!flat)landscape(hall,drop);
        building(9,hall);
        // The first construction state deliberately starts with only the hall and
        // the disciple lodge. Other wings are unlocked by the later blueprint loop.
        var lodge=hall.offset(15,0,55).atY(top-loss(64,drop));
        line(hall.south(12),lodge,route);
        building(13,lodge);
        layout.putBoolean("starterBuildings",true);
        layout.putLong("hallBase",hall.asLong());
        layout.putLong("lodgeBase",lodge.asLong());
        BuildingStages.applyStage(w,Blueprint.ALL[9],hall,0,BuildingStages.RUIN);
        BuildingStages.applyStage(w,Blueprint.ALL[13],lodge,0,BuildingStages.RUIN);
        if(buildTown){
            progress=96;
            RiverCity.build(w,hall.south(80));
        }
        layout.putInt("surveyNext",count);
        layout.putInt("surveyLimit",BACKGROUND);
        progress=99;
        LOG.info("Hillside ready hall={} lodge={} chunks={} height={} elapsedMs={}",hall,lodge,chunks.size(),w.getMaxBuildHeight(),(System.nanoTime()-started)/1_000_000);
        return hall.above(5);
    }
    private static int loss(int z,int drop){
        return switch(z){case 64->drop/6;case 100->drop*4/9;default->drop*3/4;};
    }
    // Blend the gardens into the original hillside. Do not touch chunks outside the estate.
    private void landscape(BlockPos hall,int drop){
        for(int x=-74;x<=74;x++)for(int z=-48;z<=163;z++){
            int width=z<34?41:z<=67?57:z<104?42:z<125?28:13;
            int rim=max(abs(x)-width,max(-36-z,z-149));
            if(rim>=16)continue;
            var p=hall.offset(x,0,z);
            int y=ground(p.getX(),p.getZ());
            // The two courts need level floors, but the gap between them follows
            // the entire stair flight. This avoids a trench along the centre path.
            double down=0;
            int before=36;
            double lane=Math.clamp((9.0-abs(x))/5,0,1);
            for(var row:ROWS){
                if(z<=before)break;
                int depth=row.z==64?23:row.z==100?31:17;
                double run=row.z-before-depth*(1-lane);
                down+=(loss(row.z,drop)-down)*min(1,(z-before)/run);
                before=row.z+1;
            }
            if(z>123)down+=(drop-down)*min(11,z-123)/11;
            int goal=hall.getY()-(int)round(down);
            if(rim>0){
                double a=rim/16.;
                goal+=(int)round((y-goal)*a*a*(3-2*a));
            }
            if(abs(y-goal)<2)continue;
            int roof=w.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ())-1;
            for(int j=roof;j>goal;j--)w.setBlock(p.atY(j),Blocks.AIR.defaultBlockState(),18);
            for(int j=min(y,goal-1);j<goal;j++)
                w.setBlock(p.atY(j),(j<goal-3?Blocks.STONE:Blocks.DIRT).defaultBlockState(),18);
            if(rim<=0&&abs(x)>6&&(z>=65&&z<=68||z>=101&&z<=104)){
                // Recessed masonry between adjacent terraces, interrupted by moss.
                for(int j=1;j<=3;j++){
                    var wall=floorMod(x,6)==0?Blocks.ANDESITE:
                        floorMod(x*17+z*31+j*19,7)==0?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS;
                    w.setBlock(p.atY(goal-j),wall.defaultBlockState(),18);
                }
            }
            w.setBlock(p.atY(goal),Blocks.GRASS_BLOCK.defaultBlockState(),18);
            if(rim<0&&floorMod(31*x+57*z+x*z,19)==0)w.setBlock(p.atY(goal+1),Blocks.SHORT_GRASS.defaultBlockState(),18);
        }
    }
    private void wing(int kind,BlockPos node,int dx){
        var plan=Blueprint.ALL[kind];
        var door=node.offset(dx,0,0);
        var base=door.north(plan.d+2);
        building(kind,base);
        for(int side:new int[]{-1,1}){
            var tree=base.offset(side*(plan.w+2),0,plan.d-2);
            if(kind==13&&side<0)continue;
            int land=ground(tree.getX(),tree.getZ());
            if(abs(land-base.getY())>2)continue;
            tree=tree.atY(land);
            for(int h=1;h<=4;h++)w.setBlock(tree.above(h),Blocks.CHERRY_LOG.defaultBlockState(),18);
            var leaves=Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            for(int h=3;h<=5;h++)for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
                var pos=tree.offset(i,h,j);
                if(i*i+j*j<=(h==5?2:5)&&w.isEmptyBlock(pos))w.setBlock(pos,leaves,18);
            }
        }
        var branch=new ArrayList<>(route);
        line(node,door,branch);
        if(kind==13){
            var corner=base.west(plan.w+2);
            line(corner.south(plan.d+2),corner.north(plan.d+2),branch);
            line(corner.north(plan.d+2),base.north(plan.d+2),branch);
        }
        if(kind==7||kind==8)layout.putLongArray("trail"+kind,branch.stream().mapToLong(BlockPos::asLong).toArray());
    }
    private void switchback(BlockPos start,BlockPos end,int sign){
        int span=end.getZ()-start.getZ(),bend=sign*(span>=20?4:3);
        int[] steps={0,span/3,span/3,span*2/3,span*2/3,span};
        int[] dx={0,0,bend,bend,0,0};
        follow(start,end,steps,dx,span+2*abs(bend));
    }
    private void follow(BlockPos start,BlockPos end,int[] steps,int[] dx,int run){
        int done=0;
        var prev=start;
        for(int i=1;i<steps.length;i++){
            done+=abs(dx[i]-dx[i-1])+steps[i]-steps[i-1];
            var point=start.offset(dx[i],(end.getY()-start.getY())*done/run,steps[i]);
            line(prev,point,route);
            prev=point;
        }
    }
    private final Set<BlockPos> axis=new HashSet<>();
    private void line(BlockPos a,BlockPos b,List<BlockPos> track){
        gradingPath=true;
        int dx=Integer.signum(b.getX()-a.getX()),dz=Integer.signum(b.getZ()-a.getZ());
        int length=abs(b.getX()-a.getX())+abs(b.getZ()-a.getZ());
        int dy=b.getY()-a.getY();
        var facing=Direction.fromDelta(dx,0,dz);
        for(int i=0;i<=length;i++){
            int height=dy*i/length;
            var center=a.offset(i*dx,height,i*dz);
            if(i%7==0||i==length)track.add(center.above());
            // Put the tread in the higher floor, keeping the top at the surveyed grade.
            boolean step=dy<0?i<length&&dy*(i+1)/length<height:i>0&&dy*(i-1)/length<height;
            int radius=track==route?2:1;
            for(int k=-radius;k<=radius;k++){
                var p=center.offset(k*dz,0,k*dx);
                // Shoulders at a bend must not erase the previous flight or its last stair.
                var key=p.atY(0);
                if(axis.contains(key)&&(k!=0||!step))continue;
                if(k==0)axis.add(key);
                grade(p,k==0?Blocks.STONE_BRICKS:Blocks.POLISHED_ANDESITE);
                if(step)w.setBlock(p,Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                    .setValue(StairBlock.FACING,dy<0?facing.getOpposite():facing),18);
            }
        }
    }
    private boolean gradingPath;
    private void grade(BlockPos p,Block surface){
        int x=p.getX(),z=p.getZ(),y=p.getY();
        int old=ground(x,z);
        int high=w.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
        boolean span=y-old>6;
        boolean post=Math.floorMod(x,5)==0 && Math.floorMod(z,5)==0;
        boolean road=gradingPath;
        if(road){
            post=Math.floorMod(x+z,5)==0;
            if(old-y>10 && w.getBlockState(p.above(7)).isSolid()){
                // Short galleries through projecting rock instead of a vertical cut to the sky.
                high=y+5;
                w.setBlock(p.above(6),((x+z)%6==0?Blocks.DARK_OAK_WOOD:Blocks.STONE_BRICKS).defaultBlockState(),18);
                if(post)w.setBlock(p.above(6),Blocks.OCHRE_FROGLIGHT.defaultBlockState(),18);
            }
        }
        for(int j=high;j>y;j--)w.setBlock(p.atY(j),Blocks.AIR.defaultBlockState(),18);
        if(span){
            if(post)for(int j=old+1;j<y-1;j++)
                w.setBlock(p.atY(j),(j<old+4?Blocks.STONE_BRICKS:Blocks.DARK_OAK_LOG).defaultBlockState(),18);
            w.setBlock(p.below(),Blocks.DARK_OAK_PLANKS.defaultBlockState(),18);
            if(!road && (x%5==0||z%5==0))
                for(int j=y-9;j>old+2;j-=7)w.setBlock(p.atY(j),Blocks.DARK_OAK_WOOD.defaultBlockState(),18);
            if(post||(!road&&(x%5==0||z%5==0)))
                w.setBlock(p.below(2),Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState(),18);
        }else for(int j=max(old+1,w.getMinBuildHeight());j<y;j++)
            w.setBlock(p.atY(j),Blocks.STONE_BRICKS.defaultBlockState(),18);
        w.setBlock(p,surface.defaultBlockState(),18);
    }
    private void building(int kind,BlockPos base){
        gradingPath=false;
        var plan=Blueprint.ALL[kind];
        layout.putLong("wing"+kind,base.asLong());
        for(int i=-plan.w-1;i<=plan.w+1;i++)for(int j=-plan.d-1;j<=plan.d+1;j++)
            grade(base.offset(i,0,j),Blocks.STONE_BRICKS);
        for(var part:plan.parts)w.setBlock(base.offset(part.delta()),part.state(),18);
        plan.evacuate(w,base,0);
        Decor.place(w,kind,base,Blueprint.ROT[0]);
        Wayboard.install(w,new CompoundTag(),"sign",kind,plan,base,0);
        LOG.info("Hillside {} {}",plan.name,base);
    }
}
