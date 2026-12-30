package cn.xianmen.workshop;

import cn.xianmen.core.*;
import cn.xianmen.farming.Farming;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.registries.*;
import java.util.*;

@Mod("xianmen_workshop")
public final class Workshop {
    static final String ID="xianmen_workshop";
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    static DeferredBlock<Bench> bench(String name){
        var block=BLOCKS.registerBlock(name,Bench::new,BlockBehaviour.Properties.of().strength(2).pushReaction(PushReaction.BLOCK));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }
    static final DeferredBlock<Bench> FURNACE=bench("furnace"),FORGE=bench("forge"),DESK=bench("desk"),PLATE=bench("plate"),POST=bench("post");
    static final DeferredItem<Item> PROBE=ITEMS.registerSimpleItem("probe",new Item.Properties().stacksTo(1));
    static final DeferredItem<Item> CHARM=ITEMS.registerSimpleItem("charm"),PILL=ITEMS.registerSimpleItem("pill"),ASH=ITEMS.registerSimpleItem("ash");
    public Workshop(IEventBus bus){
        Kiln.register();Vessel.MENUS.register(bus);VesselBody.TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(Kiln::drink);
        NeoForge.EVENT_BUS.addListener(Kiln::use);
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey().location().getPath().equals("ingredients"))for(var it:ITEMS.getEntries())e.accept(it.get());
        });
        BLOCKS.register(bus);ITEMS.register(bus);NeoForge.EVENT_BUS.addListener(Workshop::use);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e)->{
            if(e.getEntity() instanceof ServerPlayer p&&e.getItemStack().is(PROBE.get())&&Xianmen.home(p)!=null){
                var h=Xianmen.home(p);
                Xianmen.hint(p,"灵脉 "+Vein.read(p.server.overworld(),h)+" / 600　回流每分钟 12　阵位 "+h.school().getInt("arrayCount"));
            }
        });
    }
    static Item item(String id){return BuiltInRegistries.ITEM.get(ResourceLocation.parse("xianmen_"+id));}
    static String key(BlockPos pos){return "bench"+pos.asLong();}
    static boolean consume(ServerPlayer p,Item... needs){
        Map<Item,Integer> required=new LinkedHashMap<>();
        for(var it:needs)required.merge(it,1,Integer::sum);
        for(var e:required.entrySet()){
            int n=0;
            for(var s:p.getInventory().items)if(s.is(e.getKey()))n+=s.getCount();
            if(n<e.getValue()){
                Xianmen.hint(p,"还需 "+(e.getValue()-n)+" 份"+new ItemStack(e.getKey()).getHoverName().getString());return false;
            }
        }
        for(var s:p.getInventory().items){
            Item it=s.getItem();
            int amount=Math.min(s.getCount(),required.getOrDefault(it,0));
            if(amount>0){s.shrink(amount);required.put(it,required.get(it)-amount);}
        }
        p.getInventory().setChanged();return true;
    }
    static void complete(ServerPlayer p,Craft skill,String title,ItemStack result,ItemStack bonus){
        var d=Xianmen.home(p).school();int xp=skill.xp(d);
        int next=skill.award(d);Register.get(p).setDirty();
        if(!result.isEmpty())Xianmen.give(p,result);
        if(xp==0&&!bonus.isEmpty())Xianmen.give(p,bonus);
        Xianmen.hint(p,title+" · 熟练度 "+next+(next>=50?"  熟手":"  学徒"));
    }
    public static int daily(ServerLevel w,CompoundTag d){
        return d.getLong("orderDay")==w.getGameTime()/24000?d.getInt("today"):0;
    }
    static void use(RightClickBlock e){
        var w=e.getLevel();var at=e.getPos();var block=w.getBlockState(at).getBlock();
        var held=e.getItemStack();
        boolean order=block==Blocks.LECTERN&&held.isEmpty()&&e.getEntity().isShiftKeyDown();
        if(!order&&(!(block instanceof Bench)||block==POST.get()||held.getItem() instanceof BlockItem&&e.getEntity().isShiftKeyDown()))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(w.isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||!p.mayBuild()||!p.canInteractWithBlock(at,1)||!w.mayInteract(p,at))return;
        var h=Xianmen.home(p);
        if(h==null||w!=p.server.overworld()||!h.contains(at)||h.family().step().ordinal()<Household.Step.STORE.ordinal()){
            Xianmen.hint(p,"首收后，在本宗领地内使用");return;
        }
        var d=h.school();var world=p.serverLevel();
        if(order){
            if(!at.equals(h.center().offset(0,1,-2)))return;
            Xianmen.hint(p,"按 J 查看五艺工谱，按 K 在宗务页自拟委托。");return;

        }
        String k=key(at);
        boolean shift=p.isShiftKeyDown();
        var t=d.getCompound(k);int step=t.getInt("step");
        if(block==FURNACE.get()){
            if(step==0){
                if(held.isEmpty()){Xianmen.hint(p,"持青露草或药渣温炉 · 草两株、糖和煤各一份，药渣可抵一株草");return;}
                if(!held.is(Farming.herb())&&!held.is(ASH.get())){Xianmen.hint(p,"手持青露草或药渣右键温炉");return;}
                boolean ash=held.is(ASH.get());
                if(!consume(p,held.getItem(),Farming.herb(),Items.SUGAR,Items.COAL))return;
                t.putBoolean("ash",ash);t.putBoolean("master",Craft.ALCHEMY.skilled(d));
                t.putInt("step",1);t.putInt("seconds",20);w.scheduleTick(at,block,20);
                Xianmen.hint(p,t.getBoolean("master")?"熟手 · 二十秒后自动收火，右键取丹":"已温炉 · 二十秒后见火星，十秒内右键收火");
            }else if(step==1){Xianmen.hint(p,"尚在温养，等候火星出现");return;}
            else{
                if(step==2)complete(p,Craft.ALCHEMY,"定脉丹成",PILL.toStack(),ItemStack.EMPTY);
                else{Xianmen.give(p,ASH.toStack());Xianmen.hint(p,"错过收火，药渣可抵一株青露草");}
                t=new CompoundTag();
            }
        }else if(block==FORGE.get()){
            if(step==0){
                if(held.is(PLATE.get().asItem())){
                    if(!Craft.SMITH.skilled(d)){Xianmen.hint(p,"炼器达到 50 后可改刻测脉纹");return;}
                    if(!consume(p,PLATE.get().asItem(),Items.QUARTZ))return;
                    Xianmen.give(p,PROBE.toStack());Craft.SMITH.award(d,"probe");Register.get(p).setDirty();
                    Xianmen.hint(p,"测脉盘已制成，手持右键可远测灵脉");return;
                }
                if(!held.is(Items.COPPER_INGOT)){Xianmen.hint(p,"持铜锭选导流纹 · 铜锭两枚、脉砂一份");return;}
                if(!consume(p,Items.COPPER_INGOT,Items.COPPER_INGOT,item("farming:sand")))return;
                t.putInt("step",1);t.putInt("seconds",20);w.scheduleTick(at,block,20);Xianmen.hint(p,"导流纹定形中 · 二十秒后取盘");
            }else if(step==1&&shift&&held.isEmpty()){
                Xianmen.give(p,new ItemStack(Items.COPPER_INGOT,2));Xianmen.give(p,new ItemStack(item("farming:sand")));
                t=new CompoundTag();Xianmen.hint(p,"撤回导流纹，材料已退还");
            }else if(step==1){Xianmen.hint(p,"仍在定形，潜行空手右键可撤回");return;}
            else{
                complete(p,Craft.SMITH,"引流盘成",new ItemStack(PLATE.get()),new ItemStack(Items.COPPER_INGOT));
                t=new CompoundTag();
            }
        }else if(block==DESK.get()){
            if(step==0){
                if(shift&&held.is(Items.PAPER)&&Craft.TALISMAN.skilled(d)){
                    int batches=0;
                    while(batches<3&&consume(p,Items.PAPER,Items.INK_SAC,Farming.herb())){
                        Craft.TALISMAN.award(d);batches++;
                    }
                    if(batches>0){
                        Register.get(p).setDirty();Xianmen.give(p,new ItemStack(CHARM.get(),2*batches));
                        Xianmen.hint(p,"连描 "+batches+" 批 · 引泉符 "+2*batches+" 张");
                    }
                    return;
                }
                if(!held.is(Items.PAPER)){Xianmen.hint(p,"先铺纸，再用墨囊、青露草依次落笔");return;}
                held.shrink(1);t.putInt("step",1);Xianmen.hint(p,"源已定 · 手持墨囊绘渠");
            }else if(held.isEmpty()){Xianmen.hint(p,step==1?"手持墨囊绘渠":"手持青露草落田");return;}
            else if(step==1&&held.is(Items.INK_SAC)){t.putInt("step",2);Xianmen.hint(p,"渠已通 · 手持青露草落田");}
            else if(step==2&&held.is(Farming.herb())){
                if(!consume(p,Items.INK_SAC,Farming.herb()))return;
                complete(p,Craft.TALISMAN,"引泉符两张",new ItemStack(CHARM.get(),2),new ItemStack(Items.PAPER,3));
                t=new CompoundTag();
            }else{Xianmen.hint(p,"符位错序，只损符纸。请重新铺纸。");t=new CompoundTag();}
        }else if(block==PLATE.get()){
            if(Craft.ARRAY.skilled(d)&&shift){
                StringBuilder legs=new StringBuilder();
                for(var dir:new Direction[]{Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.NORTH}){
                    var leg=at.relative(dir,2);
                    legs.append(!w.hasChunkAt(leg)?"未载 ":w.getBlockState(leg).is(POST.get())?"通 ":"缺 ");
                }
                Xianmen.hint(p,"东南西北  "+legs+"   每轮耗灵 4");return;
            }
            if(step==1){Xianmen.hint(p,"引水阵已接通，上一轮润田 "+t.getInt("last")+" 块");return;}
            var missing=corner(world,h,at);
            if(missing!=null){Xianmen.hint(p,"缺阵脚或超出领地 "+missing.toShortString());return;}
            if(step==0){
                if(!held.is(CHARM.get())){Xianmen.hint(p,"四脚已齐，手持引泉符启动");return;}
                held.shrink(1);d.putInt("arrayCount",d.getInt("arrayCount")+1);
            }
            t.putInt("step",1);w.scheduleTick(at,block,1200);
            Xianmen.hint(p,"阵已接通，每分钟消耗四点灵气，至多润田四块");
        }
        if(t.isEmpty())d.remove(k);else d.put(k,t);
        Register.get(p).setDirty();
    }
    public static boolean arrayReady(ServerLevel w,Register.Home h,BlockPos at){
        return h!=null&&h.contains(at)&&w.hasChunkAt(at)&&w.getBlockState(at).is(PLATE.get())&&corner(w,h,at)==null;
    }
    static BlockPos corner(ServerLevel w,Register.Home h,BlockPos at){
        for(var dir:Direction.Plane.HORIZONTAL){
            var leg=at.relative(dir,2);
            if(!h.contains(leg)||!w.hasChunkAt(leg)||!w.getBlockState(leg).is(POST.get()))return leg;
        }
        return null;
    }
    static final class Bench extends Block {
        Bench(Properties props){super(props);}
        @Override protected void onRemove(BlockState s,Level level,BlockPos at,BlockState next,boolean moving){
            if(!next.is(this)&&level instanceof ServerLevel w&&w.dimension()==Level.OVERWORLD){
                var book=Register.world(w);var h=book.at(at);
                if(h!=null){
                    var d=h.school();var t=d.getCompound(key(at));int step=t.getInt("step");
                    if(step>0&&this==PLATE.get())d.putInt("arrayCount",Math.max(0,d.getInt("arrayCount")-1));
                    if(step>0&&this==FORGE.get()){
                        if(step==2)popResource(w,at,new ItemStack(PLATE.get()));
                        else {popResource(w,at,new ItemStack(Items.COPPER_INGOT,2));popResource(w,at,new ItemStack(item("farming:sand")));}
                    }else if(step>0&&this==FURNACE.get()){
                        if(step==1){
                            popResource(w,at,t.getBoolean("ash")?ASH.toStack():new ItemStack(Farming.herb()));
                            for(Item it:new Item[]{Farming.herb(),Items.SUGAR,Items.COAL})popResource(w,at,new ItemStack(it));
                        }else popResource(w,at,step==2&&t.getBoolean("master")?PILL.toStack():ASH.toStack());
                    }else if(step>0&&this==DESK.get())popResource(w,at,new ItemStack(Items.PAPER));
                    d.remove(key(at));book.setDirty();
                }
            }
            super.onRemove(s,level,at,next,moving);
        }
        @Override protected void tick(BlockState s,ServerLevel w,BlockPos at,RandomSource rng){
            var book=Register.world(w);var h=book.at(at);if(h==null)return;
            var d=h.school();var t=d.getCompound(key(at));int step=t.getInt("step");
            if(step==0)return;
            if(this==PLATE.get()&&step==1){
                if(corner(w,h,at)!=null){
                    t.putInt("step",2);book.setDirty();return;
                }
                int watered=0;
                if(Vein.spend(w,h,4)){
                    for(var a:BlockPos.betweenClosed(at.offset(-5,-1,-5),at.offset(5,1,5))){
                        if(!h.contains(a)||!Farming.dry(w,a))continue;
                        Farming.water(w,a);
                        w.sendParticles(ParticleTypes.SPLASH,a.getX()+.5,a.getY()+1.1,a.getZ()+.5,8,.2,.1,.2,.01);
                        if(++watered==4)break;
                    }
                    if(!t.getBoolean("recorded")){
                        t.putBoolean("recorded",true);
                        if(!d.getBoolean("arraySite"+at.asLong())){
                            d.putBoolean("arraySite"+at.asLong(),true);Craft.ARRAY.award(d);
                        }
                    }
                    w.sendParticles(ParticleTypes.END_ROD,at.getX()+.5,at.getY()+1.2,at.getZ()+.5,8,.33,.1,.33,.01);
                }
                t.putInt("last",watered);w.scheduleTick(at,this,1200);
            }else if(this==FURNACE.get()||this==FORGE.get()){
                int remaining=t.getInt("seconds")-1;
                if(step==1&&remaining<=0){
                    step=2;t.putInt("step",2);remaining=10;
                }else if(step==2&&remaining<=0){step=3;t.putInt("step",3);}
                if(step==2)w.sendParticles(ParticleTypes.FLAME,at.getX()+.5,at.getY()+1.1,at.getZ()+.5,9,.25,.14,.25,.01);
                t.putInt("seconds",remaining);
                if(step==1||this==FURNACE.get()&&step==2&&!t.getBoolean("master"))w.scheduleTick(at,this,20);
            }
            book.setDirty();
        }
    }
}
