package cn.xianmen.core;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.commands.Commands;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.registries.*;

@Mod("xianmen")
public final class Xianmen {
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("xianmen");
    private static final DeferredItem<Item> SEAL=ITEMS.registerSimpleItem("seal",new Item.Properties().stacksTo(1));
    private static Consumer<ServerPlayer> supplies;
    private static java.util.function.Function<ServerPlayer,String> school;
    public static void linkSchool(java.util.function.Function<ServerPlayer,String> next){school=next;}
    public static void refresh(ServerPlayer p){Register.get(p).setDirty();sync(p,false);}
    public static void linkFarm(Consumer<ServerPlayer> onName){ supplies=onName; }
    public Xianmen(IEventBus bus){
        Linghe.register(bus,ITEMS);
        Spirit.init(bus);
        cn.xianmen.sect.MountainGrove.register(bus);
        ITEMS.register(bus);
        bus.addListener(Wire::init);
        var events=NeoForge.EVENT_BUS;
        events.addListener(Xianmen::prepare);
        events.addListener(Xianmen::login);
        events.addListener(Xianmen::arrive);
        events.addListener(AtlasChart::tick);
        events.addListener(cn.xianmen.sect.Valley::warm);
        events.addListener(Xianmen::commands);
        events.addListener(Xianmen::seal);
        events.addListener(Xianmen::sealOnBlock);
    }
    public static Register.Home home(ServerPlayer p){return Register.get(p).homes.get(p.getUUID());}
    public static void give(ServerPlayer p,ItemStack stack){
        p.getInventory().add(stack);
        if(stack.isEmpty())return;
        var h=home(p);
        if(h==null){p.drop(stack,false,true);return;}
        var list=h.school().getList("pending",10);
        list.add(stack.save(p.registryAccess()));
        h.school().put("pending",list);Register.get(p).setDirty();
        hint(p,"背包已满，腾出空间后使用 /xianmen claim 领取");
    }
    public static void claim(ServerPlayer p){
        var h=home(p);if(h==null||p.isSpectator())return;
        var list=h.school().getList("pending",10);
        for(int i=list.size()-1;i>=0;i--){
            var stack=ItemStack.parseOptional(p.registryAccess(),list.getCompound(i));
            if(stack.isEmpty())continue;
            p.getInventory().add(stack);
            if(stack.isEmpty())list.remove(i);else list.set(i,stack.save(p.registryAccess()));
        }
        Register.get(p).setDirty();hint(p,"剩余待领 "+list.size()+" 组");
    }
    private static void prepare(net.neoforged.neoforge.event.level.LevelEvent.CreateSpawnPosition e){
        if(!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel w)||w.dimension()!=Level.OVERWORLD)return;
        var book=Register.world(w);
        if(!book.homes.isEmpty())return;
        if(book.prepared==null){
            book.prepared=cn.xianmen.sect.Valley.generate(w,book.layout);
            book.setDirty();
        }
        e.getSettings().setSpawn(cn.xianmen.sect.Valley.start(book.prepared,book.layout),180);
        e.setCanceled(true);
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)) return;
        for(var h:Register.get(p).homes.values())Courtyard.sendBoard(p,h);
        if(home(p)!=null){cn.xianmen.sect.Blueprint.signs(p,home(p));equip(p);Courtyard.plaque(p,home(p));sync(p,true);}
        else if(Register.get(p).prepared!=null&&!p.isSpectator())start(p);
        else if(cn.xianmen.sect.YangshuoWorld.isMainWorld(p.serverLevel())&&!p.isSpectator()){
            var book=Register.get(p);
            book.prepared=cn.xianmen.sect.YangshuoWorld.prepare(p.serverLevel(),book.layout);
            book.setDirty();
            start(p);
        }
        else if(p.server.overworld().getGameTime()<1200 && Register.get(p).homes.isEmpty()) start(p);
        else hint(p,"旧世界或多人服请由管理员在空地使用 /xianmen start");
    }
    private static void start(ServerPlayer p){
        if(home(p)!=null){sync(p,true);return;}
        if(p.level().dimension()!=Level.OVERWORLD || p.isSpectator()) return;
        Register book=Register.get(p);
        var world=p.server.overworld();
        boolean mountain=book.prepared!=null;
        BlockPos center=mountain?book.prepared:Courtyard.build(world,p.blockPosition(),book);
        if(mountain&&cn.xianmen.sect.YangshuoWorld.isMainWorld(world))
            center=cn.xianmen.sect.YangshuoWorld.ensureBuilt(world,center,book.layout);
        if(center==null && book.homes.isEmpty() && world.getGameTime()<1200) center=Courtyard.nearby(world,p.blockPosition(),book);
        if(center==null){hint(p,"此地不宜建宗，请换一处平坦空地使用 /xianmen start");return;}
        book.homes.put(p.getUUID(),new Register.Home(center,new Household()));
        home(p).school().putBoolean("palace",true);
        if(mountain){home(p).school().merge(book.layout);home(p).school().putBoolean("mountain",true);book.prepared=null;}
        cn.xianmen.sect.Blueprint.registerCourt(p,home(p));
        cn.xianmen.sect.BuildingStages.initialize(p,home(p),mountain);
        cn.xianmen.sect.Blueprint.signs(p,home(p));
        book.setDirty();Vein.read(world,home(p));
        var spawn=mountain?cn.xianmen.sect.Valley.start(center,home(p).school()):center.above();
        p.teleportTo(world,spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,mountain?180:0,0);
        equip(p);
        give(p,SEAL.toStack());
        Wire.send(p,"RITE");
        sync(p,true);
    }
    private static void arrive(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%40!=0||p.level()!=p.server.overworld())return;
        var h=home(p);
        if(h!=null&&!h.school().getBoolean("facilities")&&p.serverLevel().hasChunkAt(h.center())){
            equip(p);
            Courtyard.plaque(p,h);
        }
    }
    private static void equip(ServerPlayer p){
        var h=home(p);var w=p.server.overworld();var d=h.school();
        if(d.getBoolean("facilities")||!w.hasChunkAt(h.center()))return;
        var chest=h.center().offset(-2,1,1);
        if(!d.contains("chest")){
            if(w.isEmptyBlock(chest)&&w.isEmptyBlock(chest.above()))w.setBlockAndUpdate(chest,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            if(w.getBlockState(chest).is(net.minecraft.world.level.block.Blocks.CHEST))d.putLong("chest",chest.asLong());
        }
        var pillar=h.center().offset(2,1,-2);
        var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("xianmen_cultivation:stele"));
        if(block!=net.minecraft.world.level.block.Blocks.AIR&&w.isEmptyBlock(pillar)&&w.isEmptyBlock(pillar.above()))w.setBlockAndUpdate(pillar,block.defaultBlockState());
        d.putBoolean("facilities",true);Register.get(p).setDirty();
    }
    static void name(ServerPlayer p,String value){
        var h=home(p);
        if(h==null||p.isSpectator()||p.level()!=p.server.overworld())return;
        if(value.startsWith("EDIT|")){
            if(h.family().step()==Household.Step.NAME||!h.contains(p.blockPosition())){hint(p,"请在本宗领地内题字");return;}
            if(!h.family().rename(value.substring(5))){Wire.send(p,"ERROR");return;}
            Register.get(p).setDirty();Courtyard.plaque(p,h);sync(p,false);return;
        }
        if(h.family().step()!=Household.Step.NAME)return;
        if(!h.family().accept(value)){Wire.send(p,"ERROR");return;}
        Register.get(p).setDirty();
        Courtyard.plaque(p,h);
        if(supplies!=null) supplies.accept(p);
        sync(p,false);
    }
    public static void finish(ServerPlayer p,Household.Step step){
        var h=home(p);
        if(h!=null && h.family().advance(step)){
            Register.get(p).setDirty();
            sync(p,false);
        }
    }
    private static void sync(ServerPlayer p,boolean focus){
        var h=home(p);
        if(h==null) return;
        var f=h.family();
        String task=goal(p);
        String stage=f.step().name();
        if(f.step()==Household.Step.COMPLETE&&school!=null&&h.school().getInt("delivered")==0)stage="SCHOOL";
        sendGoal(p,h,f,stage,task,focus);
    }
    public static String goal(ServerPlayer p){
        var f=home(p).family();
        String task=switch(f.step()){
            case NAME -> "为宗门落款";
            case TILL -> "用灵锄右键西南灵田泥土";
            case SOW -> "将青露种种入灵田";
            case GROW -> "静待青露花开，右键采收";
            case STORE -> "青露草入库 · 大殿仓箱";
            case COMPLETE -> "初有生计　灵田可继续复种";
        };
        if(f.step()!=Household.Step.NAME && supplies==null) task="已接印　可安装灵植篇";
        return f.step()==Household.Step.COMPLETE&&school!=null?school.apply(p):task;
    }
    private static void sendGoal(ServerPlayer p,Register.Home h,Household f,String stage,String task,boolean focus){
        var d=h.school();
        int flags=0;
        boolean[] steps={!f.name().isEmpty(),f.step().ordinal()>=2,f.step().ordinal()>=3,f.step().ordinal()>=4,
            f.step()==Household.Step.COMPLETE,d.hasUUID("guest"),d.getBoolean("joined"),d.getInt("delivered")>0,
            d.getBoolean("pairDone"),d.hasUUID("clerk"),d.getBoolean("upgraded"),d.getBoolean("identified"),
            d.getBoolean("initiated"),d.getBoolean("brewDone"),d.getBoolean("smithDone")};
        for(int j=0;j<steps.length;j++)if(steps[j])flags|=1<<j;
        Wire.send(p,"TASK"+flags);
        Wire.send(p,stage+"|"+f.name()+"|"+task);
        if(focus && f.step()!=Household.Step.NAME){
            hint(p,f.name()+"　大殿坐标 "+h.center().toShortString());
            if(f.step()==Household.Step.COMPLETE){
                int q=Vein.read(p.server.overworld(),h);
                hint(p,"灵脉 "+q+" / 600　每分钟回流 12"+(q<60?"　供灵偏低":""));
            }
        }
    }
    public static void hint(ServerPlayer p,String s){p.displayClientMessage(Component.literal("§6"+s),false);}
    public static Consumer<ServerPlayer> ledger;
    private static void seal(PlayerInteractEvent.RightClickItem e){
        if(e.getItemStack().is(SEAL.get()) && e.getEntity() instanceof ServerPlayer p){
            if(ledger!=null&&!p.isShiftKeyDown()&&home(p)!=null&&!home(p).family().name().isEmpty())ledger.accept(p);
            else sync(p,true);
        }
    }
    private static void sealOnBlock(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var h=home(p);
        if(h!=null&&h.school().getBoolean("palace")&&p.level()==p.server.overworld()&&!h.family().name().isEmpty()){
            var delta=e.getPos().subtract(h.center());
            if(Math.abs(delta.getX())<=4&&Math.abs(delta.getY()-8)<=1&&delta.getZ()==8
                ||e.getItemStack().is(SEAL.get())&&p.isShiftKeyDown()&&h.contains(p.blockPosition())){
                Wire.send(p,"INSCRIBE|"+h.family().name());e.setCanceled(true);return;
            }
        }
        if(e.getItemStack().is(SEAL.get()))sync(p,true);
    }
    private static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("xianmen")
            .executes(ctx->{sync(ctx.getSource().getPlayerOrException(),true); return 1;})
            .then(Commands.literal("claim").executes(ctx->{claim(ctx.getSource().getPlayerOrException());return 1;}))
            .then(Commands.literal("seal").executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();
                if(home(p)!=null && !p.getInventory().contains(SEAL.toStack()) && p.getInventory().getFreeSlot()>=0) give(p,SEAL.toStack());
                return 1;
            }))
            .then(Commands.literal("start").requires(src->src.hasPermission(2)||src.getServer().isSingleplayer())
                .executes(ctx->{start(ctx.getSource().getPlayerOrException());return 1;})));
    }
}
