package cn.xianmen.sect;

import cn.xianmen.core.*;
import cn.xianmen.residents.Residents;
import cn.xianmen.cultivation.Cultivation;
import cn.xianmen.workshop.Workshop;
import cn.xianmen.farming.Farming;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("xianmen_sect")
public final class Sect {
    private record Visit(int token,long expires){}
    private static final Map<ServerPlayer,Visit> sessions=new WeakHashMap<>();
    public Sect(IEventBus bus){
        bus.addListener(Channel::init);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Economy::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BuildingStages::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Sites::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WorldActors::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WorldActors::use);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Wayboard::use);
        Xianmen.ledger=p->action(p,0,0);
    }
    private static boolean near(ServerPlayer p,BlockPos at){
        return p.serverLevel()==p.server.overworld()&&p.canInteractWithBlock(at,0)&&p.mayBuild();
    }
    static void saveCamera(ServerPlayer p,Channel.Camera c){
        var visit=sessions.get(p);var home=Xianmen.home(p);
        if(visit==null||home==null||visit.token()!=c.token()||!Float.isFinite(c.yaw())
            ||!Float.isFinite(c.pitch())||!Float.isFinite(c.radius()))return;
        var camera=new CompoundTag();
        camera.putFloat("yaw",net.minecraft.util.Mth.wrapDegrees(c.yaw()));
        camera.putFloat("pitch",Math.clamp(c.pitch(),35f,86f));
        camera.putFloat("radius",Math.clamp(c.radius(),14f,168f));
        home.school().put("camera",camera);Register.get(p).setDirty();
    }
    static void action(ServerPlayer p,int code,int token){action(p,code,token,null);}
    static void action(ServerPlayer p,int code,int token,Blueprint.Site site){action(p,code,token,site,null);}
    static void action(ServerPlayer p,int code,int token,Blueprint.Site site,Channel.Decree cmd){
        action(p,code,token,site,cmd,-1);
    }
    static void action(ServerPlayer p,int code,int token,Blueprint.Site site,Channel.Decree cmd,int jump){
        if(!p.isAlive()||p.isSpectator()||p.containerMenu!=p.inventoryMenu)return;
        var h=Xianmen.home(p);
        if(h==null||h.family().name().isEmpty()){Xianmen.hint(p,"请先用掌门印完成宗门落款");return;}
        var w=p.server.overworld();long now=w.getGameTime();
        var v=sessions.get(p);
        if(code!=0&&code!=34&&(v==null||v.token()!=token))return;
        sessions.remove(p);
        if(code<0)return;
        String msg="";
        if(code==34&&!Economy.present(p,h)){Xianmen.hint(p,"请回本宗领地俯瞰山门");return;}
        if(code!=0&&code!=34&&now>v.expires())msg="已更新，请重新确认";
        else if(code==35&&site!=null)msg=Blueprint.build(p,h,site);
        else if(code==37&&site!=null)msg=BuildingStages.requestUpgrade(p,h,site.kind(),site.turn());
        else if(code==36&&cmd!=null)msg=Duties.edit(p,h,cmd);
        else if(code>=300&&code<340)msg=Duties.assign(p,h,code-300);
        else if(code>=1000&&code<2024)msg=Sites.act(p,h,code-1000);
        else if(code==2){
            if(Warehouse.inventory(p,h)!=null){
                var at=BlockPos.of(h.school().getLong("chest"));
                if(near(p,at)){
                    var menu=w.getBlockState(at).getMenuProvider(w,at);
                    if(menu!=null&&p.openMenu(menu).isPresent())return;
                }
            }
            msg="请靠近可开启的仓箱";
        }else if(code==3){
            Xianmen.claim(p);msg="已领取可装入背包的物品";
        }
        else if(code>=20&&code<=33)msg=Economy.handle(p,h,code);
        else if(code>=10&&code<=13){
            if(Residents.visit(p,code-10))return;
            msg="请走到对方面前再交谈";
        }
        int next=p.getRandom().nextInt();
        sessions.put(p,new Visit(next,now+6000));
        CompoundTag out=new CompoundTag();out.putInt("token",next);out.putBoolean("open",code==0||code==34);out.putBoolean("built",code==35&&msg.endsWith("已落成"));
        out.putBoolean("aerial",code==34);out.putBoolean("inside",Economy.present(p,h));
        if(h.school().contains("camera"))out.put("camera",h.school().getCompound("camera").copy());
        out.putBoolean("creative",p.isCreative());
        if(jump>=0)out.putInt("openSite",jump);
        out.putLong("origin",h.center().asLong());out.putLong("lodge",h.quartersOrigin().offset(0,0,12).asLong());out.putBoolean("palace",h.school().getBoolean("palace"));out.putString("msg",msg);
        out.putString("name",h.family().name());out.putString("goal",Xianmen.goal(p));out.putString("hall",h.center().toShortString());
        var city=CityRegistry.nearest(w,h.center());
        if(city!=null){out.putString("city",city.id());out.putString("cityName",h.school().getString("cityName"));
            out.putBoolean("cityRegistered",h.school().getBoolean("cityRegistered"));
            out.putInt("cityReputation",h.school().getInt("cityReputation"));
            out.putBoolean("cityDock",h.school().contains("cityDock"));}
        out.putInt("stoneRoutes",TravelNetwork.openCount(w,"stone"));
        out.putInt("riverRoutes",TravelNetwork.openCount(w,"river"));
        out.putInt("qi",Vein.read(w,h));out.putInt("step",h.family().step().ordinal());
        var d=h.school();out.putInt("today",Workshop.daily(w,d));out.putInt("pending",d.getList("pending",10).size());
        for(var craft:Craft.values())out.putInt(craft.key,craft.xp(d));
        for(String k:new String[]{"trust","delivered","series","remaining","food","arrayCount","contribution"})out.putInt(k,d.getInt(k));
        for(String k:new String[]{"joined","paused","blocked","carrying","hungry"})out.putBoolean(k,d.getBoolean(k));
        out.putString("state",d.getString("state"));out.putBoolean("guest",d.hasUUID("guest"));
        Duties.describe(d,out);Economy.describe(p,out,d);
        for(int i=0;i<4;i++){
            var m=Residents.member(p,i);
            if(m!=null){
                out.putString("pos"+i,m.blockPosition().toShortString());
                if(p.level()==w)out.putInt("npc"+i,m.getId());
            }
        }
        if(d.contains("plot")){
            var a=BlockPos.of(d.getLong("plot"));int age=Farming.age(w,a);
            out.putString("plot",age<0?"未加载或已拆":age==0?"待播种":age==7?"可采收":Farming.dry(w,a)?"待润田":"生长中");
        }
        if(d.contains("chest")){
            var at=BlockPos.of(d.getLong("chest"));out.putString("chest",at.toShortString());
            Container box=Warehouse.inventory(p,h);
            if(box!=null){
                out.putInt("funds",box.countItem(Economy.stone()));
                out.putInt("rocks",box.countItem(net.minecraft.world.item.Items.COBBLESTONE));
                out.putInt("grain",box.countItem(net.minecraft.world.item.Items.BREAD)+box.countItem(net.minecraft.world.item.Items.BAKED_POTATO));
                out.putBoolean("near",near(p,at));out.putInt("size",box.getContainerSize());
                ListTag slots=new ListTag();
                for(int i=0;i<box.getContainerSize();i++){
                    var stack=box.getItem(i);if(stack.isEmpty())continue;
                    var entry=new CompoundTag();entry.putInt("slot",i);entry.putInt("n",stack.getCount());
                    entry.putString("item",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                    entry.putString("label",stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)?stack.getHoverName().getString().substring(0,Math.min(48,stack.getHoverName().getString().length())):"");
                    slots.add(entry);
                }
                out.put("slots",slots);
            }
        }
        Sites.describe(p,h,out);
        BuildingStages.describe(h,out);
        Cultivation.describe(p,out);Channel.send(p,out);
    }
}
