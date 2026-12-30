package cn.xianmen.farming;

import cn.xianmen.core.*;
import cn.xianmen.core.Household.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.registries.*;

@Mod("xianmen_farming")
public final class Farming {
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("xianmen_farming");
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("xianmen_farming");
    private static final DeferredBlock<Plot> FIELD=BLOCKS.registerBlock("field",Plot::new,
        BlockBehaviour.Properties.of().strength(0.8f).pushReaction(PushReaction.BLOCK));
    private static final DeferredItem<Item> HOE=ITEMS.registerSimpleItem("jade_hoe",new Item.Properties().stacksTo(1));
    private static final DeferredItem<Item> SAND=ITEMS.registerSimpleItem("sand");
    private static final DeferredItem<Item> SEED=ITEMS.registerSimpleItem("seed");
    private static final DeferredItem<Item> HERB=ITEMS.registerSimpleItem("herb");
    public Farming(IEventBus bus){
        BLOCKS.register(bus);
        ITEMS.register(bus);
        Xianmen.linkFarm(p->{Xianmen.give(p,HOE.toStack()); Xianmen.give(p,SEED.toStack());});
        NeoForge.EVENT_BUS.addListener(Farming::use);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Close e)->{
            if(e.getEntity() instanceof ServerPlayer p&&e.getContainer() instanceof net.minecraft.world.inventory.ChestMenu)checkStore(p);
        });
    }

    public static java.util.function.Predicate<ServerPlayer> irrigation=p->false;
    public static int age(ServerLevel w,BlockPos at){
        if(!w.hasChunkAt(at))return -1;
        var s=w.getBlockState(at);
        return s.is(FIELD.get())?s.getValue(Plot.AGE):-1;
    }
    public static boolean sow(ServerLevel w,BlockPos at,int expected){
        if((expected!=0&&expected!=7)||age(w,at)!=expected||!w.isEmptyBlock(at.above()))return false;
        if(!w.setBlock(at,FIELD.get().defaultBlockState().setValue(Plot.AGE,1).setValue(Plot.WET,true),2))return false;
        w.scheduleTick(at,FIELD.get(),600);return true;
    }
    public static boolean dry(ServerLevel w,BlockPos at){
        int a=age(w,at);return a>=0&&a<7&&!w.getBlockState(at).getValue(Plot.WET);
    }
    public static void water(ServerLevel w,BlockPos at){
        var s=w.getBlockState(at);
        int a=age(w,at);
        if(a<0||a==7||s.getValue(Plot.WET))return;
        w.setBlock(at,s.setValue(Plot.WET,true),2);
        if(a>0)w.scheduleTick(at,FIELD.get(),600);
    }
    public static Item seed(){return SEED.get();}
    public static Item herb(){return HERB.get();}
    private static void checkStore(ServerPlayer p){
        var h=Xianmen.home(p);var w=p.serverLevel();
        if(h==null||h.family().step()!=Step.STORE||p.isSpectator()||w!=p.server.overworld()||!h.contains(p.blockPosition()))return;
        var c=h.center();
        for(var a:BlockPos.betweenClosed(c.offset(-4,1,-3),c.offset(4,1,3))){
            if(!w.hasChunkAt(a)||!w.getBlockState(a).is(Blocks.CHEST)||!(w.getBlockEntity(a) instanceof ChestBlockEntity box))continue;
            if(box.countItem(HERB.get())>0){reward(p,a);return;}
        }
    }
    private static void reward(ServerPlayer p,BlockPos pos){
        var h=Xianmen.home(p);if(h.family().step()!=Step.STORE)return;
        h.school().putLong("chest",pos.asLong());Xianmen.finish(p,Step.STORE);
        Xianmen.give(p,new ItemStack(Items.SPRUCE_PLANKS,2));Xianmen.give(p,new ItemStack(Items.WHITE_BED));
        Xianmen.hint(p,"入仓完成。用木板补弟子舍屋顶两处绿光，再在屋内放床。");
    }
    private static void use(RightClickBlock e){
        var held=e.getItemStack();
        var world=e.getLevel();
        BlockPos pos=e.getPos();
        var state=world.getBlockState(pos);
        boolean till=held.is(HOE.get()) && (state.is(Blocks.DIRT)||state.is(Blocks.GRASS_BLOCK));
        boolean store=held.is(HERB.get()) && state.is(Blocks.CHEST);
        if(!till && !store && !state.is(FIELD.get())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(world.isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p) || !p.mayBuild() || p.isSpectator()) return;
        var home=Xianmen.home(p);
        if(home==null || world.dimension()!=Level.OVERWORLD || !home.contains(pos) ||
            !world.mayInteract(p,pos) || !p.canInteractWithBlock(pos,1.0)){
            Xianmen.hint(p,"请在本宗领地内操作");return;
        }
        if(state.is(FIELD.get())&&state.getValue(Plot.AGE)==0){
            var above=pos.above();var top=world.getBlockState(above);
            if(top.getBlock() instanceof cn.xianmen.core.Spirit.Bloom){
                if(top.getValue(cn.xianmen.core.Spirit.Bloom.AGE)==2&&world.mayInteract(p,above))world.destroyBlock(above,true,p);
                else Xianmen.hint(p,"灵植生长中 · 每阶段消耗 3 灵气");
                return;
            }
            int kind=cn.xianmen.core.Spirit.index(held);
            if(kind>=0&&kind<10&&world.isEmptyBlock(above)&&world.mayInteract(p,above)){
                var crop=cn.xianmen.core.Spirit.CROPS.get(kind).get();
                if(world.setBlock(above,crop.defaultBlockState(),3)){held.consume(1,p);world.scheduleTick(above,crop,900);}
                return;
            }
        }
        Step step=home.family().step();
        if(step==Step.COMPLETE&&p.isShiftKeyDown()&&home.school().getInt("remaining")==0){
            if(state.is(FIELD.get())&&held.is(HOE.get())){
                home.school().putLong("plot",pos.asLong());Register.get(p).setDirty();Xianmen.hint(p,"已指定弟子照料此田");return;
            }
            if(store&&Math.abs(home.center().getX()-pos.getX())<=4&&Math.abs(home.center().getZ()-pos.getZ())<=3&&pos.getY()==home.center().getY()+1){
                home.school().putLong("chest",pos.asLong());Register.get(p).setDirty();Xianmen.hint(p,"已指定交货仓箱");return;
            }
        }
        if(step==Step.NAME) return;
        if(till){
            if(!world.isEmptyBlock(pos.above())){Xianmen.hint(p,"先清理上方杂草");return;}
            var d=home.school();
            boolean extra=d.contains("plot")&&(!world.hasChunkAt(BlockPos.of(d.getLong("plot")))||age(p.serverLevel(),BlockPos.of(d.getLong("plot")))>=0);
            var sand=p.getInventory().items.stream().filter(s->s.is(SAND.get())).findFirst();
            if(extra&&!p.isCreative()&&sand.isEmpty()){Xianmen.hint(p,"扩田需一份脉砂，砂砾两份与骨粉一份合成");return;}
            if(world.setBlock(pos,FIELD.get().defaultBlockState(),3)){
                if(extra){
                    if(!p.isCreative())sand.orElseThrow().shrink(1);
                    d.putLong("expansion",pos.asLong());
                }else d.putLong("plot",pos.asLong());
                Register.get(p).setDirty();
                Xianmen.finish(p,Step.TILL);
            }
        } else if(store){
            if(step!=Step.STORE){Xianmen.hint(p,"空手右键可打开箱子");return;}
            BlockPos b=home.center();
            if(Math.abs(b.getX()-pos.getX())>4 || Math.abs(b.getZ()-pos.getZ())>3 ||
                pos.getY()!=b.getY()+1 || !(world.getBlockEntity(pos) instanceof ChestBlockEntity box)){
                Xianmen.hint(p,"请将箱子放在大殿的木地板上");return;
            }
            for(int i=0;i<box.getContainerSize();i++){
                if(!box.getItem(i).isEmpty()) continue;
                box.setItem(i,held.split(1));
                box.setChanged();
                reward(p,pos);
                return;
            }
            Xianmen.hint(p,"箱中需留一个空位");
        } else {
            int age=state.getValue(Plot.AGE);
            if(age<7&&!state.getValue(Plot.WET)&&(held.is(Items.WATER_BUCKET)||held.isEmpty()&&p.isShiftKeyDown())){
                if(held.is(Items.WATER_BUCKET)){
                    if(!p.isCreative())p.setItemInHand(e.getHand(),new ItemStack(Items.BUCKET));
                }else if(!irrigation.test(p)){Xianmen.hint(p,"可用水桶润田，或入门后以 5 点灵力引水");return;}
                water(p.serverLevel(),pos);Xianmen.hint(p,"灵田已湿润，可供一茬");return;
            }
            if(age==0 && held.is(SEED.get())){
                boolean first=step==Step.SOW;
                world.setBlock(pos,state.setValue(Plot.AGE,1).setValue(Plot.FIRST,first).setValue(Plot.WET,first||state.getValue(Plot.WET)),2);
                held.consume(1,p);
                if(first||state.getValue(Plot.WET))world.scheduleTick(pos,FIELD.get(),first?200:600);
                else Xianmen.hint(p,"种子已入土，持水桶或潜行空手右键润田");
                Xianmen.finish(p,Step.SOW);
                var d=home.school();
                if(d.contains("expansion")&&d.getLong("expansion")==pos.asLong()&&!d.getBoolean("expanded")&&d.getInt("plantXp")>0){
                    d.putBoolean("expanded",true);Register.get(p).setDirty();
                    Xianmen.give(p,new ItemStack(Items.SUGAR));Xianmen.give(p,new ItemStack(Items.COAL));
                    Xianmen.hint(p,"多开一畦 · 获得糖和煤炭各一份");
                }
            } else if(age==7){
                world.setBlock(pos,state.setValue(Plot.AGE,0).setValue(Plot.WET,false).setValue(Plot.FIRST,false),2);
                Xianmen.give(p,new ItemStack(HERB.get(),cn.xianmen.cultivation.Cultivation.pickedHerbs(p,3)));
                var d=home.school();
                if(Craft.HERBS.skilled(d)&&p.isShiftKeyDown()&&world.isEmptyBlock(pos.above())){
                    world.setBlock(pos,FIELD.get().defaultBlockState().setValue(Plot.AGE,1),2);
                    Xianmen.hint(p,"已留种复播，请润田");
                }else Xianmen.give(p,SEED.toStack());
                int xp=Craft.HERBS.award(d);Register.get(p).setDirty();
                Xianmen.hint(p,"灵植熟练度 "+xp+(xp>=50?" · 熟手":" · 学徒"));
                if(step==Step.GROW){
                    home.school().putLong("plot",pos.asLong());
                    Xianmen.finish(p,Step.GROW);
                    if(Warehouse.inventory(p,home)==null)Xianmen.give(p,new ItemStack(Items.CHEST));checkStore(p);
                }
            } else p.displayClientMessage(net.minecraft.network.chat.Component.literal(
                age==0?"请手持青露种播种":!state.getValue(Plot.WET)?"缺水 · 持水桶或潜行空手右键润田":"青露生长中 · 约 "+((7-age)*(state.getValue(Plot.FIRST)?10:30))+" 秒"),true);
        }
    }
}
