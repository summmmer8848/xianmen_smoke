package cn.xianmen.sect;

import cn.xianmen.core.*;
import java.util.*;
import net.minecraft.core.*;
import java.io.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public final class Blueprint {
    record Site(int kind,int turn,BlockPos base){}
    record Piece(BlockPos delta,BlockState state){}
    private static final Block WOOD=Blocks.SPRUCE_PLANKS,STONE=Blocks.COBBLESTONE;
    // Keep the first nine wire IDs stable. Records predating HanArt use the original geometry.
    static final Blueprint[] ALL={
        new Blueprint("仓库","cangku",new BlockPos(0,1,-2)),
        new Blueprint("炼丹房","liandan",new BlockPos(0,1,0)),
        new Blueprint("炼器房","lianqi",new BlockPos(0,1,0)),
        new Blueprint("中式牌坊","gate"),new Blueprint("琼云阁","pavilion"),
        new Blueprint("城楼","tower"),new Blueprint("樱花龙亭","sakura"),
        new Blueprint("灵田","lingtian",new BlockPos(0,1,-2)),
        new Blueprint("矿区","kuangqu",new BlockPos(0,1,-2)),
        new Blueprint("宗门大殿","chengxiao",new BlockPos(0,6,-2)),
        new Blueprint("藏经阁","cangjing",new BlockPos(0,1,-2)),
        new Blueprint("比武台","biwu",new BlockPos(0,1,0)),
        new Blueprint("山门","shanmen",BlockPos.ZERO),
        new Blueprint("弟子舍","dizi",BlockPos.ZERO)};
    private static final Blueprint[] LEGACY={new Blueprint("储物亭","木桶",Blocks.BARREL,1,1),
        new Blueprint("炉房","熔炉",Blocks.FURNACE,2,1),new Blueprint("木作坊","工作台",Blocks.CRAFTING_TABLE,2,2),
        ALL[3],ALL[4],ALL[5],ALL[6],
        new Blueprint("灵田","堆肥桶",Blocks.COMPOSTER,2,2),new Blueprint("矿区","切石机",Blocks.STONECUTTER,2,2)};
    private static final Blueprint OLD_GARDEN=new Blueprint("灵田","lingtian_v1",new BlockPos(0,1,-2));
    static Blueprint recorded(net.minecraft.nbt.CompoundTag tag){
        int k=tag.getInt("kind");
        if(k==7&&tag.getBoolean("hanart")&&!tag.getBoolean("terraces"))return OLD_GARDEN;
        return !tag.getBoolean("hanart")&&k<LEGACY.length?LEGACY[k]:ALL[k];
    }
    final BlockPos anchor;
    final boolean large;
    static final Rotation[] ROT=Rotation.values();
    final String name,station;
    final Block utility;
    final int w,d,width,depth,height;
    final ResourceLocation image;
    final byte[] surface;
    final Map<Integer,List<BlockPos>> piers=new LinkedHashMap<>();
    final BitSet solid=new BitSet();
    final Map<Long,Integer> skyline=new HashMap<>();
    boolean grand(){return image!=null;}
    final List<BlockPos> soil=new ArrayList<>();
    final List<Piece> parts=new ArrayList<>();
    final Map<Item,Integer> cost=new LinkedHashMap<>();
    private void add(int x,int y,int z,Block block){
        BlockState state=block.defaultBlockState();
        if(block==Blocks.BARREL)state=state.setValue(BarrelBlock.FACING,Direction.SOUTH);
        if(block==Blocks.FURNACE)state=state.setValue(FurnaceBlock.FACING,Direction.SOUTH);
        if(block==Blocks.DIRT)soil.add(new BlockPos(x,y,z));
        parts.add(new Piece(new BlockPos(x,y,z),state));
        cost.merge(block.asItem(),1,Integer::sum);
    }
    private Blueprint(String name,String station,Block utility,int w,int d){
        anchor=new BlockPos(0,0,-d);large=false;this.name=name;this.station=station;this.utility=utility;this.w=w;this.d=d;surface=new byte[0];image=null;width=w*2+1;depth=d*2+1;height=5;
        if(utility==Blocks.COMPOSTER||utility==Blocks.STONECUTTER){
            boolean garden=utility==Blocks.COMPOSTER;
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
                if(x==0&&z==-2)add(x,0,z,utility);
                else if(Math.abs(x)==2&&Math.abs(z)==2){
                    add(x,0,z,STONE);add(x,1,z,WOOD);
                    if(!garden){add(x,2,z,WOOD);add(x,3,z,STONE);}
                }else if(Math.abs(x)==2||Math.abs(z)==2){
                    if(x!=0||z<0)add(x,0,z,garden?WOOD:STONE);
                    if(!garden)add(x,3,z,WOOD);
                }else if(garden)add(x,0,z,Blocks.DIRT);
                else if(x!=0&&z!=0)add(x,0,z,STONE);
            }
            return;
        }
        for(int x=-w;x<=w;x++)for(int z=-d;z<=d;z++){
            boolean corner=Math.abs(x)==w&&Math.abs(z)==d;
            if(corner)for(int y=0;y<3;y++)add(x,y,z,y==0?STONE:WOOD);
            else if(z==-d&&x!=0)add(x,0,z,WOOD);
            else if(d==2&&Math.abs(x)==w&&z<=0)add(x,0,z,WOOD);
            add(x,3,z,Math.abs(z)==d?STONE:WOOD);
            if(z==0||corner)add(x,4,z,STONE);
        }
        add(0,0,-d,utility);
    }
    // Only load shipped palettes. No external entity data, inventories or commands.
    private static <T extends Comparable<T>> BlockState property(BlockState s,Property<T> key,String v){
        return s.setValue(key,key.getValue(v).orElseThrow());
    }
    private static BlockState decode(String line,boolean rotate){
        var args=line.split(" ");
        var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(args[0])).orElseThrow();
        var state=block.defaultBlockState();
        for(int i=1;i<args.length;i++){
            String[] pair=args[i].split("=");
            var key=block.getStateDefinition().getProperty(pair[0]);
            if(key==null)throw new IllegalArgumentException(line);
            state=property(state,key,pair[1]);
        }
        return rotate?state.rotate(Rotation.CLOCKWISE_90):state;
    }
    Blueprint(String name,String id){this(name,id,null);}
    private Blueprint(String name,String id,BlockPos anchor){
        this.name=name;station="";
        large=anchor==null||id.equals("chengxiao");
        image=ResourceLocation.parse("xianmen_sect:textures/plan/"+id+".png");
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                Blueprint.class.getResourceAsStream("/xianmen/plans/"+id+".gz"))))){
            width=in.readUnsignedByte();height=in.readUnsignedByte();depth=in.readUnsignedByte();
            w=width/2;d=depth/2;
            boolean rotate=in.readBoolean();
            BlockState[] palette=new BlockState[in.readUnsignedShort()];
            for(int i=0;i<palette.length;i++)palette[i]=decode(in.readUTF(),rotate);
            int count=in.readInt();
            if(count<1||count>50000)throw new IOException("Plan size");

            for(int i=0;i<count;i++){
                int x=in.readUnsignedByte(),y=in.readUnsignedByte(),z=in.readUnsignedByte();
                BlockState state=palette[in.readUnsignedByte()];
                var at=new BlockPos(x-w,y,z-d);
                if(state.is(Blocks.DIRT)&&id.startsWith("lingtian"))soil.add(at);
                parts.add(new Piece(at,state));
                solid.set((y*depth+z)*width+x);
                skyline.merge(at.atY(0).asLong(),y+1,Math::max);
                if(y==0)piers.computeIfAbsent((x/5)*256+z/5,k->new ArrayList<>()).add(at);
            }
            this.anchor=anchor==null?parts.getFirst().delta():anchor;
            utility=parts.stream().filter(piece->piece.delta().equals(this.anchor)).findFirst().orElseThrow().state().getBlock();
            int size=in.readInt();
            if(size<=0||size%13!=0||size>1500000)throw new IOException("Plan mesh");
            surface=new byte[size];in.readFully(surface);
            // Bundled construction cost fits even the original single chest.
            int units=(count+1023)/1024;
            cost.put(WOOD.asItem(),units*12);cost.put(STONE.asItem(),units*20);if(id.equals("liandan")||id.equals("lianqi"))cost.put(utility.asItem(),1);
            else if(!large&&(id.equals("kuangqu")||id.equals("lingtian")||id.equals("cangku")))cost.put(utility.asItem(),1);
            else cost.put(Economy.stone(),units*2);
        }catch(IOException ex){throw new IllegalStateException(id,ex);}
    }
    String price(){
        if(grand())return cost.entrySet().stream().map(e->e.getKey().getDescription().getString()+" "+e.getValue()).collect(java.util.stream.Collectors.joining("  "));
        return "云杉木板 "+cost.get(WOOD.asItem())+"  圆石 "+cost.get(STONE.asItem())+"  "+station+" 1"+(utility==Blocks.COMPOSTER?" 泥土9":"");
    }
    static boolean within(BlockPos center,BlockPos base,int w,int d){
        return Math.abs((long)base.getX()-center.getX())+w<=Register.RADIUS&&Math.abs((long)base.getZ()-center.getZ())+d<=Register.RADIUS&&
            Math.abs((long)base.getY()-center.getY())<=32;
    }
    AABB bounds(int turn){
        var r=ROT[turn];
        var a=new BlockPos(-w,0,-d).rotate(r);
        var b=new BlockPos(width-w-1,height-1,depth-d-1).rotate(r);
        return new AABB(a).minmax(new AABB(b));
    }
    boolean inRange(BlockPos center,BlockPos base,int turn){
        AABB b=bounds(turn).move(base);
        int limit=large?Register.GRAND_RADIUS:Register.RADIUS;
        return b.minX>=center.getX()-limit&&b.maxX<=center.getX()+limit+1
            &&b.minZ>=center.getZ()-limit&&b.maxZ<=center.getZ()+limit+1
            &&Math.abs((long)base.getY()-center.getY())<=(large?48:32);
    }
    private String survey(Level level,BlockPos center,BlockPos base,int turn,ServerPlayer p,List<Piece> supports){
        if(!inRange(center,base,turn))return "超出营建范围";
        AABB area=bounds(turn).move(base);
        if(level.isOutsideBuildHeight(base)||level.isOutsideBuildHeight(base.above(height-1)))return "超过世界高度";
        int x0=(int)area.minX,z0=(int)area.minZ,x1=(int)area.maxX-1,z1=(int)area.maxZ-1;
        if(!level.getWorldBorder().isWithinBounds(new BlockPos(x0,0,z0))||
           !level.getWorldBorder().isWithinBounds(new BlockPos(x1,0,z1)))return "超过世界边界";
        for(int i=x0>>4;i<=x1>>4;i++)for(int j=z0>>4;j<=z1>>4;j++)
            if(!level.hasChunk(i,j))return "工地未完全加载";
        if(p!=null&&Register.get(p).overlapsOther(center,x0,z0,x1,z1))return "与其他宗门重叠";
        // A high column can be replaced. Only low columns need supports.
        for(var group:piers.values()){
            boolean grounded=false;
            for(var foot:group){
                var start=base.offset(foot.rotate(ROT[turn]));
                int drop=base.getY()-level.getHeight(Heightmap.Types.WORLD_SURFACE,start.getX(),start.getZ());
                if(drop<0){grounded=true;break;}
                if(drop>16)continue;
                var pos=start.below(drop+1);var state=level.getBlockState(pos);
                if(!state.isFaceSturdy(level,pos,Direction.UP)||state.hasBlockEntity()||!state.getFluidState().isEmpty())continue;
                if(supports!=null)for(int i=1;i<=drop;i++)
                    supports.add(new Piece(start.below(i).subtract(base),Blocks.STONE_BRICKS.defaultBlockState()));
                grounded=true;break;
            }
            if(!grounded)return "基柱需16格内实地";
        }
        if(p!=null)for(var list:List.of(parts,supports))for(var piece:list){
            var q=base.offset(list==parts?piece.delta.rotate(ROT[turn]):piece.delta);
            var old=level.getBlockState(q);
            if(!level.mayInteract(p,q)||old.getDestroySpeed(level,q)<0)return "此处受保护";
            if(old.hasBlockEntity())return "请先移走容器或设备";
        }
        return "";
    }
    String check(Level level,BlockPos center,BlockPos base,int turn,ServerPlayer p){
        return survey(level,center,base,turn,p,p==null?null:new ArrayList<>());
    }
    public static BlockPos found(net.minecraft.server.level.ServerLevel world,BlockPos at,int tolerance){
        return new CompoundPlan().place(world,at,tolerance);
    }
    public static void signs(ServerPlayer p,Register.Home h){Wayboard.migrate(p,h);}
    public static void registerCourt(ServerPlayer p,Register.Home h){CompoundPlan.register(p,h);}
    // Reserve standable ground outside the rotated footprint, nearest first.
    private static BlockPos landing(Level w,AABB area,LivingEntity e,List<AABB> reserved){
        double best=Double.MAX_VALUE;
        BlockPos dest=null;
        int margin=(int)Math.ceil(e.getBbWidth()/2);
        for(int ring=margin;ring<=margin+7;ring++){
            int x0=(int)area.minX-ring,x1=(int)area.maxX-1+ring;
            int z0=(int)area.minZ-ring,z1=(int)area.maxZ-1+ring;
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                if(x!=x0&&x!=x1&&z!=z0&&z!=z1)continue;
                if(!w.hasChunk(x>>4,z>>4))continue;
                var q=new BlockPos(x,w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);
                double dist=e.distanceToSqr(x+.5,q.getY(),z+.5);
                if(dist>=best||!w.getWorldBorder().isWithinBounds(q)||w.isOutsideBuildHeight(q))continue;
                var floor=w.getBlockState(q.below());
                if(!floor.isFaceSturdy(w,q.below(),Direction.UP)||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)
                   ||floor.is(Blocks.CAMPFIRE)||!floor.getFluidState().isEmpty()||!w.isEmptyBlock(q)||!w.isEmptyBlock(q.above()))continue;
                var box=e.getBoundingBox().move(x+.5-e.getX(),q.getY()-e.getY(),z+.5-e.getZ());
                if(!w.noCollision(e,box)||reserved.stream().anyMatch(box::intersects))continue;
                best=dist;dest=q;
            }
            if(dest!=null)break;
        }
        return dest;
    }
    private Map<LivingEntity,BlockPos> relocate(Level w,BlockPos origin,int turn,List<Piece> supports){
        var area=bounds(turn).move(origin);
        var moved=new LinkedHashMap<LivingEntity,BlockPos>();
        var reserved=new ArrayList<AABB>();
        for(var e:w.getEntitiesOfClass(LivingEntity.class,area.expandTowards(0,-16,0),a->a.isAlive()&&!a.isSpectator())){
            var box=e.getBoundingBox();
            boolean hit=supports.stream().anyMatch(piece->box.intersects(new AABB(origin.offset(piece.delta))));
            for(var q:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),
                    BlockPos.containing(box.maxX-.00001,box.maxY-.00001,box.maxZ-.00001))){
                var rel=q.subtract(origin).rotate(ROT[(4-turn)%4]);
                int x=rel.getX()+this.w,y=rel.getY(),z=rel.getZ()+d;
                if(x>=0&&x<width&&z>=0&&z<depth&&y>=0&&y<height&&solid.get((y*depth+z)*width+x)){hit=true;break;}
            }
            if(!hit)continue;
            var q=landing(w,area,e,reserved);
            if(q==null)return null;
            moved.put(e,q);
            reserved.add(box.move(q.getX()+.5-e.getX(),q.getY()-e.getY(),q.getZ()+.5-e.getZ()));
        }
        return moved;
    }
    private static void move(Map<LivingEntity,BlockPos> moves){
        moves.forEach((entity,to)->{
            entity.stopRiding();
            if(entity instanceof net.minecraft.world.entity.Mob mob)mob.getNavigation().stop();
            entity.teleportTo(to.getX()+.5,to.getY(),to.getZ()+.5);
            entity.fallDistance=0;
        });
    }
    void evacuate(Level w,BlockPos base,int turn){
        var moves=relocate(w,base,turn,List.of());
        if(moves!=null)move(moves);
    }
    static String build(ServerPlayer p,Register.Home h,Site s){
        if(!Economy.present(p,h)||!p.onGround()||p.isPassenger()||p.isSleeping())return "请在本宗领地内站稳";
        if(s.kind<0||s.kind>=ALL.length||s.turn<0||s.turn>=4)return "图纸无效";
        if(Sites.full(h))return "营建簿已满，请清理已拆除记录";
        var plan=ALL[s.kind];var w=p.serverLevel();var box=Warehouse.inventory(p,h);
        boolean free=p.isCreative();
        if(!free&&box==null)return "请先绑定可用的大殿仓箱";
        var supports=new ArrayList<Piece>();
        String error=plan.grand()?plan.survey(w,h.center(),s.base,s.turn,p,supports):plan.check(w,h.center(),s.base,s.turn,p);if(!error.isEmpty())return error;
        if(!free)for(var entry:plan.cost.entrySet())if(box.countItem(entry.getKey())<entry.getValue())
            return "仓内缺少"+entry.getKey().getDescription().getString()+" × "+(entry.getValue()-box.countItem(entry.getKey()));
        var moves=plan.relocate(w,s.base,s.turn,supports);
        if(moves==null)return "附近没有安全的生灵落点";
        List<BlockSnapshot> changes=new ArrayList<>();
        var rotation=ROT[s.turn];
        boolean committed=false;
        try{
            for(var list:List.of(supports,plan.parts))for(var part:list){
                var at=s.base.offset(list==supports?part.delta:part.delta.rotate(rotation));
                if(w.getBlockState(at)==part.state.rotate(rotation))continue;
                changes.add(BlockSnapshot.create(w.dimension(),w,at));
                if(!w.setBlock(at,part.state.rotate(rotation),plan.grand()?18:2))return "落成失败，已撤回";
            }
            if(changes.isEmpty())return "此处已落成";
            if(EventHooks.onMultiBlockPlace(p,changes,Direction.UP))return "此处受保护";
            if(!free){
                var current=Warehouse.inventory(p,h);
                if(current==null)return "仓箱不可用";
                for(var entry:plan.cost.entrySet())if(current.countItem(entry.getKey())<entry.getValue())return "库存变化，请重试";
                for(var entry:plan.cost.entrySet())Economy.pay(current,entry.getKey(),entry.getValue());
            }
            committed=true;
        }finally{
            if(!committed)for(var snap:changes.reversed())snap.restore(plan.grand()?18:2);
        }
        move(moves);
        Sites.add(p,h,s);
        Decor.place(w,s.kind,s.base,rotation);
        Accounts.record(h.school(),plan.name+"落成",0);
        Register.get(p).setDirty();
        return plan.name+"已落成";
    }
}
