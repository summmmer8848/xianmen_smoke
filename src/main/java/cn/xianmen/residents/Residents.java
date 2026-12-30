package cn.xianmen.residents;

import cn.xianmen.core.Xianmen;
import net.minecraft.core.BlockPos;
import cn.xianmen.cultivation.Dao;
import cn.xianmen.cultivation.Cultivation;
import java.util.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;

@Mod(Residents.ID)
public class Residents {
    static final String ID="xianmen_residents";
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    static final DeferredHolder<EntityType<?>,EntityType<Resident>> GARDENER=register("gardener"), HEALER=register("healer"), SPRING=register("spring"),CLERK=register("clerk");
    static DeferredHolder<EntityType<?>,EntityType<Resident>> register(String id){
        return TYPES.register(id,()->EntityType.Builder.<Resident>of(Resident::new,MobCategory.CREATURE)
            .sized(.6f,1.8f).clientTrackingRange(6).build(ID+":"+id));
    }
    record Offer(String cost,int count,String product,int amount){
        Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id.contains(":")?id:"xianmen_cultivation:"+id));}
        ItemStack price(){return new ItemStack(item(cost),count);}
        ItemStack result(){return new ItemStack(item(product),amount);}
        int owned(Player p){
            int total=0;
            ItemStack target=price();
            for(var s:p.getInventory().items)if(ItemStack.isSameItemSameComponents(s,target))total+=s.getCount();
            return total;
        }
        boolean exchange(ServerPlayer p){
            var quote=Cultivation.tradePrice(p,cost,count);
            if(owned(p)<quote.tender())return false;
            int needed=quote.due();
            ItemStack target=price();
            for(var s:p.getInventory().items){
                if(!ItemStack.isSameItemSameComponents(s,target))continue;
                int take=Math.min(needed,s.getCount());s.shrink(take);needed-=take;
                if(needed==0)break;
            }
            Cultivation.recordTrade(p,cost,quote);
            Xianmen.give(p,result());
            p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            return true;
        }
    }
    record Profile(String name,String role,int stage,String root,int[] axes,Offer[] trades,String greeting,String[][] topics){
        cn.xianmen.cultivation.Lineage traits(){
            int mask=1<<java.util.Arrays.asList(Dao.ROOTS).indexOf(root);
            if(this==LIN)return new cn.xianmen.cultivation.Lineage(2,2,mask,false,3,1);
            if(this==SHEN)return new cn.xianmen.cultivation.Lineage(7,3,mask,false,7,3);
            if(this==CHUN)return new cn.xianmen.cultivation.Lineage(5,1,mask,false,1,1);
            return new cn.xianmen.cultivation.Lineage(4,2,mask,true,2,5);
        }
        Dao.Stats stats(){return traits().boost(Dao.stats(stage,axes));}
    }
    static final Profile LIN=new Profile("林青禾","灵植师",3,"木",new int[]{24,27,30,31,28},new Offer[]{
        new Offer("xianmen_farming:herb",3,"low_stone",1),
        new Offer("low_stone",1,"xianmen_farming:seed",3),
        new Offer("low_stone",2,"xianmen_farming:jade_hoe",1),
        new Offer("low_stone",1,"minecraft:bone_meal",5),
        new Offer("low_stone",2,"xianmen_farming:sand",2),
        new Offer("minecraft:wheat",8,"low_stone",1),
        new Offer("low_stone",2,"xianmen:star_orchid",1),
        new Offer("low_stone",2,"xianmen:ember_cap",1),
        new Offer("low_stone",2,"xianmen:moon_lotus",1),
        new Offer("low_stone",2,"xianmen:golden_root",1),
        new Offer("low_stone",2,"xianmen:wind_bell",1),
        new Offer("low_stone",2,"xianmen:ink_bamboo",1),
        new Offer("low_stone",2,"xianmen:thunder_vine",1),
        new Offer("low_stone",2,"xianmen:glass_fruit",1),
        new Offer("low_stone",2,"xianmen:frost_bloom",1),
        new Offer("low_stone",2,"xianmen:dragon_sun",1)
    },"掌门，东畦土松，晨露还没散呢。",new String[][]{
        {"如何开垦灵田？","出殿往左看，石路旁有几块泥土。手持青玉灵锄右键泥土，再拿青露种右键灵田就好。"},
        {"什么时候能收成？","看花。青露草开出白花时，空手右键田面便能采收。留好种子，下一茬还用得上。"},
        {"收来的草有何用？","大殿已有仓箱。青露草是养炉的好药引，我也收，三株换一枚雪花钱。"}});
    static final Profile SHEN=new Profile("沈怀川","丹师",7,"火",new int[]{25,33,32,26,24},new Offer[]{
        new Offer("xianmen_farming:herb",2,"qi_powder",1),
        new Offer("low_stone",3,"heal_pill",1),
        new Offer("mid_stone",2,"foundation_pill",1),
        new Offer("low_stone",4,"xianmen_workshop:azure_fire",1),
        new Offer("low_stone",6,"xianmen_workshop:sun_fire",1),
        new Offer("minecraft:redstone",8,"low_stone",1),
        new Offer("xianmen:dark_iron",1,"low_stone",2),
        new Offer("xianmen:sun_copper",1,"low_stone",3),
        new Offer("xianmen:sky_jade",1,"low_stone",4),
        new Offer("xianmen:moon_silver",1,"low_stone",5),
        new Offer("xianmen:storm_crystal",1,"low_stone",6)
    },"掌门，今日这炉引气散，火候正好。",new String[][]{
        {"如何入门？","按 J 打开道途，在「借物修行」中点「开始静修」。修为满 10 后，到「突破」页查看条件。"},
        {"借物静修用什么？","雪花钱、小暑钱、谷雨钱都能用。选好灵钱和数量，先看看能增长多少修为，再开始静修。"},
        {"渡劫前要准备什么？","先看突破页的材料清单，补足生命和灵力。在补给槽放一颗回春丹，血量低到一半时就能自动服用。"}});
    static final Profile CHUN=new Profile("春禾","灵植",1,"木",new int[]{25,25,28,30,32},new Offer[]{
        new Offer("low_stone",1,"minecraft:bread",3),
        new Offer("low_stone",1,"minecraft:baked_potato",3),
        new Offer("minecraft:carrot",8,"low_stone",1),
        new Offer("low_stone",1,"minecraft:wheat_seeds",6)
    },
        "掌门，这块田往后让我来照看吧。",new String[][]{
        {"如何交给你照料？","在门下页邀请我，再点照料灵田。空田需交一枚青露种，已经种好的田我会接着照料。"},
        {"如何更换田块和仓箱？","没有工单时，潜行持灵锄右键灵田，持青露草右键大殿仓箱。接单以后我会按指定位置交货。"},
        {"你需要哪些补给？","每天一份面包或烤马铃薯，放在仓箱里就好。缺粮停工时，可以直接来找我补给。"}});
    static final Profile YAN=new Profile("陆砚","仓务",2,"土",new int[]{30,25,32,28,25},new Offer[]{
        new Offer("low_stone",1,"xianmen_farming:sand",1),
        new Offer("low_stone",3,"heal_pill",1),
        new Offer("low_stone",1,"xianmen_farming:seed",3),
        new Offer("low_stone",2,"minecraft:spruce_planks",16),
        new Offer("low_stone",1,"minecraft:barrel",1),
        new Offer("low_stone",1,"minecraft:copper_ingot",4)
    },"掌门，账本和仓里的存货都核过了。",new String[][]{
        {"怎样安排仓务？","在宗门簿的经营页下单。八块圆石换两枚雪花钱，材料和收益都走大殿仓箱。"},
        {"每天要备什么？","仓中给每位弟子各留一份面包或烤马铃薯。门庭小有名气后，每个经营日还需一枚雪花钱。"},
        {"如何重振门庭？","两名正式弟子，合计交货五批，仓内再备十二枚雪花钱。掌门可在经营页确认升级。"}});
    public static int beds(ServerPlayer p){
        var h=Xianmen.home(p);var c=h.quartersOrigin();var w=p.server.overworld();
        if(!School.roof(w,c,null))return 0;
        int count=0;
        for(var b:net.minecraft.core.BlockPos.betweenClosed(c.offset(-3,1,11),c.offset(3,1,13)))
            if(School.bed(w,c,b))count++;
        return count;
    }
    public static boolean enlist(ServerPlayer p){
        var h=Xianmen.home(p);var d=h.school();var w=p.server.overworld();
        if(d.hasUUID("clerk")||beds(p)<2||!School.housed(w,h))return false;
        var npc=CLERK.get().create(w);if(npc==null)return false;
        UUID uid=UUID.nameUUIDFromBytes(("clerk:"+p.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        npc.setUUID(uid);var c=h.center();
        for(int dx:new int[]{-2,-1,1,2}){
            var a=c.offset(dx,1,-1);
            if(!w.hasChunkAt(a)||!w.getBlockState(a.below()).isFaceSturdy(w,a.below(),net.minecraft.core.Direction.UP))continue;
            npc.moveTo(a.getX()+.5,a.getY(),a.getZ()+.5,0,0);
            if(w.noCollision(npc)&&!w.containsAnyLiquid(npc.getBoundingBox())&&w.addFreshEntity(npc)){
                d.putUUID("clerk",uid);return true;
            }
        }
        return false;
    }
    public static String direct(ServerPlayer p,int order){
        var npc=member(p,2);if(npc==null)return "春禾未在附近加载";
        return School.act(p,npc,order);
    }
    public Residents(IEventBus bus){
        TYPES.register(bus);bus.addListener(Residents::createAttributes);bus.addListener(Channel::init);
        NeoForge.EVENT_BUS.addListener(Residents::settle);
        Xianmen.linkSchool(School::task);
        cn.xianmen.farming.Farming.irrigation=cn.xianmen.cultivation.Cultivation::water;
        cn.xianmen.cultivation.Cultivation.meditation=p->{
            var h=Xianmen.home(p);
            if(h!=null&&p.level()==p.server.overworld()&&h.contains(p.blockPosition()))
                cn.xianmen.core.Vein.spend(p.serverLevel(),h,4);
        };
        NeoForge.EVENT_BUS.addListener(School::visit);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e)->visits.remove(e.getEntity()));
    }
    static void createAttributes(EntityAttributeCreationEvent e){
        e.put(GARDENER.get(),attributes(LIN));e.put(HEALER.get(),attributes(SHEN));e.put(SPRING.get(),attributes(CHUN));e.put(CLERK.get(),attributes(YAN));
    }
    static net.minecraft.world.entity.ai.attributes.AttributeSupplier attributes(Profile f){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,f.stats().hp())
            .add(Attributes.ATTACK_DAMAGE,1+f.stats().attack()).add(Attributes.MOVEMENT_SPEED,.22*f.stats().speed()).build();
    }
    public static class Resident extends PathfinderMob {
        private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> QI=
            net.minecraft.network.syncher.SynchedEntityData.defineId(Resident.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
        @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b){
            super.defineSynchedData(b);b.define(QI,0);
        }
        private final Dao.Stats abilities;
        public int mana(){return getEntityData().get(QI);}
        public int limit(){return abilities.mana();}
        public void perform(){
            getEntityData().set(QI,Math.max(0,mana()-5));swing(InteractionHand.MAIN_HAND);
        }
        @Override public void addAdditionalSaveData(CompoundTag tag){
            super.addAdditionalSaveData(tag);tag.putInt("XianmenMana",mana());
        }
        @Override public void readAdditionalSaveData(CompoundTag tag){
            super.readAdditionalSaveData(tag);
            if(tag.contains("XianmenMana"))getEntityData().set(QI,Math.clamp(tag.getInt("XianmenMana"),0,limit()));
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(abilities.hp());
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1+abilities.attack());
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.22*abilities.speed());
        }
        Resident(EntityType<? extends Resident> type,Level world){
            super(type,world);abilities=profile().stats();getEntityData().set(QI,limit());
            if(getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation nav)nav.setCanOpenDoors(true);
            setPersistenceRequired();setCustomName(Component.literal(profile().name+" · "+profile().role));
            setCustomNameVisible(true);setInvulnerable(true);
        }
        int failures,travel;
        private net.minecraft.core.BlockPos destination,lastStep;
        private int retryAt;
        private final ArrayDeque<BlockPos> route=new ArrayDeque<>();
        // Cross the pond, terrace and fences through their actual entrances. Keep
        // waypoints short so vanilla navigation need not explore unloaded chunks.
        private void courtRoute(BlockPos target){
            if(!(level() instanceof net.minecraft.server.level.ServerLevel w))return;
            var home=cn.xianmen.core.Register.world(w).at(target);
            if(home==null||!home.school().getBoolean("terraces"))return;
            var c=home.center().below(5);
            var from=blockPosition().subtract(c);var to=target.subtract(c);
            boolean returning=Math.abs(to.getX())<=7&&Math.abs(to.getZ())<=8;
            var end=returning?from:to;
            var path=new ArrayList<BlockPos>();
            if(home.school().contains("wing12")){
                var work=returning?blockPosition():target;
                for(int kind:new int[]{7,8}){
                    var origin=BlockPos.of(home.school().getLong("wing"+kind));
                    if(Math.abs(work.getX()-origin.getX())<=18 && Math.abs(work.getZ()-origin.getZ())<=16){
                        for(long point:home.school().getLongArray("trail"+kind))path.add(BlockPos.of(point));
                        break;
                    }
                }
                if(path.isEmpty())return;
            }else{
                boolean field=Math.abs(end.getX()+30)<=17&&end.getZ()>=47&&end.getZ()<=78;
                boolean mine=Math.abs(end.getX()-55)<=12&&end.getZ()<-15;
                if(!field&&!mine)return;
                for(var p:new int[][]{{0,6,6},{0,6,13},{0,1,21},{0,1,32},{0,1,44}})
                    path.add(c.offset(p[0],p[1],p[2]));
                if(field){
                    for(int x:new int[]{-10,-20,-30})path.add(c.offset(x,1,44));
                    path.add(c.offset(-30,1,51));
                    path.add(c.offset(-30,1,58));
                }else{
                    for(int x:new int[]{10,20,30,42})path.add(c.offset(x,1,44));
                    for(int z:new int[]{34,24,14,4,-6,-14})path.add(c.offset(42,1,z));
                    path.add(c.offset(53,1,-14));
                }
            }
            if(returning)Collections.reverse(path);
            int near=0;
            for(int i=1;i<path.size();i++)
                if(path.get(i).distSqr(blockPosition())<path.get(near).distSqr(blockPosition()))near=i;
            if(path.get(near).distSqr(blockPosition())>18*18)return;
            route.addAll(path.subList(near,path.size()));
        }
        public void halt(){
            getNavigation().stop();route.clear();destination=null;lastStep=null;failures=travel=retryAt=0;
        }
        public boolean stalled(){return failures>=4;}
        // Reuse live paths. Long routes advance one loaded segment at a time.
        public boolean approach(net.minecraft.core.BlockPos at,double reach){
            var feet=blockPosition();
            if(!at.equals(destination)){halt();destination=at;courtRoute(at);}
            if(!level().hasChunkAt(at)){halt();return false;}
            var center=net.minecraft.world.phys.Vec3.atCenterOf(at);
            getLookControl().setLookAt(center.x,center.y,center.z,35,35);
            if(distanceToSqr(center)<=reach*reach){
                var hit=level().clip(new net.minecraft.world.level.ClipContext(getEyePosition(),center,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this));
                if(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS||hit.getBlockPos().equals(at)){
                    halt();return true;
                }
            }
            while(!route.isEmpty()&&feet.distSqr(route.peek())<=4){
                route.remove();failures=retryAt=0;lastStep=null;
            }
            if(tickCount<retryAt)return false;
            if(lastStep!=null&&feet.closerThan(lastStep,1.5))failures++;else failures=0;
            lastStep=feet;
            retryAt=tickCount+(stalled()?100:40);
            if(!getNavigation().isDone()&&failures==0)return false;
            if(!route.isEmpty()){
                if(!level().hasChunkAt(route.peek()))return false;
                if(failures>=3)route.remove();
                if(!route.isEmpty())center=net.minecraft.world.phys.Vec3.atCenterOf(route.peek());
            }
            var delta=center.subtract(position());
            double fraction=Math.min(1,12/Math.max(1,delta.horizontalDistance()));
            var target=position().add(delta.scale(fraction));
            var step=net.minecraft.core.BlockPos.containing(target);
            if(!level().hasChunkAt(step))return false;
            if(fraction<1){
                int y=level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,step.getX(),step.getZ());
                if(Math.abs(y-feet.getY())<=5)step=step.atY(y);
            }
            if(failures>0){
                var side=net.minecraft.core.Direction.from2DDataValue(failures%4);
                step=step.relative(side,fraction<1?3:1);
            }
            if(level().hasChunkAt(step))getNavigation().moveTo(step.getX()+.5,step.getY(),step.getZ()+.5,1.08);
            return false;
        }
        Profile profile(){return getType()==CLERK.get()?YAN:getType()==GARDENER.get()?LIN:getType()==SPRING.get()?CHUN:SHEN;}
        @Override public void tick(){
            super.tick();
            if(!level().isClientSide&&tickCount%20==0&&mana()<limit())getEntityData().set(QI,Math.min(limit(),mana()+(int)Math.ceil(abilities.regen())));
            if(tickCount%20==0&&level() instanceof net.minecraft.server.level.ServerLevel w&&getType()==SPRING.get())School.work(this,w);
        }
        @Override protected void registerGoals(){
            goalSelector.addGoal(0,new FloatGoal(this));
            goalSelector.addGoal(1,new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this,true));
            goalSelector.addGoal(2,new LookAtPlayerGoal(this,Player.class,6,1));
            goalSelector.addGoal(3,new RandomLookAroundGoal(this));
        }
        @Override public boolean isPushable(){return false;}
        @Override public boolean canBeLeashed(){return false;}
        @Override public InteractionResult mobInteract(Player player,InteractionHand hand){
            if(player instanceof ServerPlayer p&&valid(p,this))send(p,this,"",true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
    }
    // Record each arrival once per sect. No chunk forcing or periodic entity searches.
    static void settle(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||p.level()!=p.server.overworld())return;
        var data=p.getPersistentData();
        if(!data.contains("PlayerPersisted"))data.put("PlayerPersisted",new CompoundTag());
        var saved=data.getCompound("PlayerPersisted");
        int mask=saved.getInt(ID);
        if(mask==3)return;
        var home=Xianmen.home(p);
        if(home==null||home.family().name().isEmpty()||!home.contains(p.blockPosition()))return;
        var w=p.serverLevel();
        for(int j=0;j<2;j++){
            if((mask&(1<<j))!=0)continue;
            var pos=home.center().offset(j==0?-2:2,1,j==0?3:1);
            if(!w.hasChunkAt(pos))continue;
            var npc=(j==0?GARDENER:HEALER).get().create(w);
            if(npc==null)continue;
            npc.setUUID(UUID.nameUUIDFromBytes((ID+p.getUUID()+j).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            boolean arrived=w.getEntity(npc.getUUID())!=null;
            for(int dz:new int[]{0,-1,1,-2}){
                if(arrived)break;
                var at=pos.offset(0,0,dz);
                if(!w.hasChunkAt(at)||!w.getBlockState(at.below()).isFaceSturdy(w,at.below(),net.minecraft.core.Direction.UP))continue;
                npc.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,j==0?-135:115,0);
                if(w.noCollision(npc)&&!w.containsAnyLiquid(npc.getBoundingBox()))arrived=w.addFreshEntity(npc);
            }
            if(arrived){mask|=1<<j;saved.putInt(ID,mask);}
        }
    }
    record Visit(Resident npc,int token,long expires){}
    static final Map<ServerPlayer,Visit> visits=new WeakHashMap<>();
    public static Resident member(ServerPlayer p,int index){
        if(index<0||index>3||Xianmen.home(p)==null)return null;
        var d=Xianmen.home(p).school();
        if(index==3&&!d.hasUUID("clerk")||index==2&&!d.hasUUID("guest"))return null;
        UUID id=index==3?d.getUUID("clerk"):index==2?d.getUUID("guest"):UUID.nameUUIDFromBytes((ID+p.getUUID()+index).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return p.server.overworld().getEntity(id) instanceof Resident npc?npc:null;
    }
    public static boolean visit(ServerPlayer p,int index){
        var npc=member(p,index);
        if(npc==null||!valid(p,npc))return false;
        send(p,npc,"",true);return true;
    }
    static boolean valid(ServerPlayer p,Resident npc){
        return p.isAlive()&&!p.isSpectator()&&npc.isAlive()&&!npc.isRemoved()&&npc.level()==p.level()
            &&p.distanceToSqr(npc)<=25&&p.hasLineOfSight(npc)&&p.containerMenu==p.inventoryMenu;
    }
    static void send(ServerPlayer p,Resident npc,String msg,boolean open){
        int token=p.getRandom().nextInt();
        visits.put(p,new Visit(npc,token,p.serverLevel().getGameTime()+6000));
        var d=new CompoundTag();d.putInt("id",npc.getId());d.putInt("token",token);
        if(npc.profile()==CHUN)School.view(p,npc,d);
        int favor=Cultivation.favor(p,npc.profile()==LIN||npc.profile()==CHUN);
        d.putInt("favor",favor);
        if(d.contains("trust"))d.putInt("trust",Math.clamp(d.getInt("trust")+favor,0,100));
        d.putInt("tradeDiscount",Cultivation.discount(p));
        var offers=npc.profile().trades();
        int[] prices=new int[offers.length];
        for(int j=0;j<prices.length;j++)prices[j]=Cultivation.tradePrice(p,offers[j].cost,offers[j].count).due();
        d.putIntArray("prices",prices);
        d.putString("msg",msg);d.putBoolean("open",open);Channel.send(p,d);
    }
    static void action(ServerPlayer p,int code,int token){
        Visit v=visits.get(p);
        if(v==null||v.token!=token)return;
        visits.remove(p);
        if(code==-1)return;
        if(!valid(p,v.npc)||Cultivation.locked(p)||v.expires<p.serverLevel().getGameTime()){
            Channel.send(p,new CompoundTag());return;
        }
        if(v.npc.profile()==CHUN&&code>=10){send(p,v.npc,School.act(p,v.npc,code),false);return;}
        Offer[] offers=v.npc.profile().trades();
        if(code<0||code>=offers.length)return;
        Offer o=offers[code];
        send(p,v.npc,o.exchange(p)?"交易完成":"所需物品不足",false);
    }
}
