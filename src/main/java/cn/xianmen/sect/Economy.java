package cn.xianmen.sect;

import cn.xianmen.core.*;
import cn.xianmen.residents.Residents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class Economy {
    static Item stone(){return BuiltInRegistries.ITEM.get(ResourceLocation.parse("xianmen_cultivation:low_stone"));}
    static boolean present(ServerPlayer p,Register.Home h){
        return p.level()==p.server.overworld()&&h.contains(p.blockPosition())&&p.mayBuild()&&!p.isSpectator()&&p.isAlive();
    }
    static boolean pay(Container box,Item it,int cost){
        if(box==null||box.countItem(it)<cost)return false;
        for(int j=0;j<box.getContainerSize()&&cost>0;j++)if(box.getItem(j).is(it))cost-=box.removeItem(j,cost).getCount();
        box.setChanged();return true;
    }
    static boolean meal(Container box){return pay(box,Items.BREAD,1)||pay(box,Items.BAKED_POTATO,1);}
    static int slot(Container box,ItemStack s,int n){
        int empty=-1;
        for(int j=0;j<box.getContainerSize();j++){
            var other=box.getItem(j);
            if(other.isEmpty()){if(empty<0)empty=j;}
            else if(ItemStack.isSameItemSameComponents(s,other)&&other.getCount()+n<=other.getMaxStackSize())return j;
        }
        return empty;
    }
    static void put(Container box,int at,ItemStack s){
        if(box.getItem(at).isEmpty())box.setItem(at,s);else box.getItem(at).grow(s.getCount());
        box.setChanged();
    }
    static String deposit(ServerPlayer p,Container box,boolean grain){
        for(var stack:p.getInventory().items){
            if(grain?!(stack.is(Items.BREAD)||stack.is(Items.BAKED_POTATO)):!stack.is(stone()))continue;
            int n=grain?1:Math.min(12,stack.getCount());
            int at=slot(box,stack,n);
            if(at<0)return "仓箱需留出整批空间";
            put(box,at,stack.split(n));p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
            Accounts.record(Xianmen.home(p).school(),grain?"口粮入库 × 1":"掌门拨款",grain?0:n);
            return grain?"已入库一份口粮":"拨入雪花钱 "+n+" 枚";
        }
        return grain?"请携带面包或烤马铃薯":"背包中没有雪花钱";
    }
    static boolean pair(CompoundTag d){return d.getBoolean("pairDone")||d.getInt("series")>=2;}
    static int formal(CompoundTag d){return (d.getInt("delivered")>0?1:0)+(d.hasUUID("clerk")&&d.getInt("jobs")>0?1:0);}
    static int reserve(CompoundTag d){
        if(!d.contains("reserve"))return 16;
        return switch(d.getInt("reserve")){case 0,32,64->d.getInt("reserve");default->16;};
    }
    static String order(ServerPlayer p,Container box,CompoundTag d,boolean auto){
        if(d.getBoolean("station3")||Duties.active(d,3))return "陆砚正在建筑值守";
        if(!d.hasUUID("clerk")||Residents.member(p,3)==null)return "陆砚尚未到岗";
        if(d.getBoolean("starved")||d.getBoolean("due")||box==null)return "请先结清口粮和维护费";
        if(Residents.beds(p)<2)return "弟子舍需两张可用床";
        if(box.countItem(Items.COBBLESTONE)<8+(auto?reserve(d):0))return auto?"圆石不足，已保留库存":"仓中缺少八块圆石";
        var output=new ItemStack(stone(),2);int at=slot(box,output,2);
        if(at<0)return "仓里需能放下两枚雪花钱";
        var worker=Residents.member(p,3);
        if(worker==null)return "陆砚尚未到岗";
        var chest=net.minecraft.core.BlockPos.of(d.getLong("chest"));
        if(!worker.approach(chest,2.5)){
            d.putBoolean("dispatch",true);d.putBoolean("automaticOrder",auto);
            return worker.stalled()?"仓路受阻，稍后重试":"陆砚正前往仓箱";
        }
        if(!pay(box,Items.COBBLESTONE,8))return "圆石不足";
        worker.perform();d.remove("dispatch");
        put(box,at,output);d.putInt("jobs",d.getInt("jobs")+1);
        Accounts.record(d,auto?"自动交货":"陆砚交货",2);
        return d.getInt("jobs")==1?"仓务试工完成，陆砚转正":"仓务交货完成，入库两枚雪花钱";
    }
    static String settle(CompoundTag d,Container box){
        if(d.getBoolean("starved")&&meal(box)){d.remove("starved");Accounts.record(d,"陆砚用粮 × 1",0);}
        if(d.getBoolean("due")&&pay(box,stone(),1)){d.remove("due");Accounts.record(d,"山门维护",-1);}
        return d.getBoolean("starved")?"仓中缺一份口粮":d.getBoolean("due")?"仓中缺一枚雪花钱":"当日费用已结清";
    }
    static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||p.level()!=p.server.overworld())return;
        var h=Xianmen.home(p);if(h==null)return;
        var d=h.school();
        if(!d.hasUUID("clerk")||!present(p,h)||Residents.member(p,3)==null||d.getBoolean("starved")||d.getBoolean("due"))return;
        if(d.getBoolean("dispatch")){
            d.remove("dispatch");
            String result=order(p,Warehouse.inventory(p,h),d,d.getBoolean("automaticOrder"));
            if(!d.getBoolean("dispatch")){Xianmen.hint(p,result);Xianmen.refresh(p);}
        }
        int t=d.getInt("elapsedBusiness")+20;
        d.putInt("elapsedBusiness",t);
        if(t%1200==0)Register.get(p).setDirty();
        if(t<24000)return;
        d.putInt("elapsedBusiness",0);d.putInt("days",d.getInt("days")+1);
        d.putBoolean("starved",true);d.putBoolean("due",d.getBoolean("upgraded"));
        var box=Warehouse.inventory(p,h);var status=settle(d,box);
        if(d.getBoolean("upgraded")&&d.getBoolean("auto"))status=order(p,box,d,true);
        Xianmen.hint(p,"宗门日结 · "+status);
    }
    static String handle(ServerPlayer p,Register.Home h,int code){
        if(!present(p,h))return "请回到本宗领地办理";
        var d=h.school();var box=Warehouse.inventory(p,h);
        if(code>=20&&code<=25)return Residents.direct(p,code-10);
        if(box==null)return "请先检查大殿仓箱";
        Register.get(p).setDirty();
        switch(code){
            case 26,27:return deposit(p,box,code==26);
            case 28:{
                if(d.hasUUID("clerk"))return "陆砚已入门";
                if(!pair(d)||!d.getBoolean("joined"))return "春禾需先连交两批";
                if(Residents.beds(p)<2)return "需两张床，床上方留两格并保持通路";
                if(box.countItem(Items.BREAD)+box.countItem(Items.BAKED_POTATO)<1)return "仓中需备一份入门口粮";
                if(!Residents.enlist(p))return "请清理大殿案几前的空位";
                meal(box);Accounts.record(d,"陆砚入门用粮 × 1",0);
                Xianmen.refresh(p);return "已招募陆砚，完成一次仓务后转正";
            }
            case 29:{
                String result=order(p,box,d,false);Xianmen.refresh(p);return result;
            }
            case 30:{
                if(d.getBoolean("upgraded"))return "已经晋级";
                if(!pair(d)||formal(d)!=2||Residents.beds(p)<2||d.getInt("delivered")+d.getInt("jobs")<5)return "尚未达到升级条件";
                if(d.getBoolean("starved")||d.getBoolean("hungry"))return "请先给弟子补足口粮";
                if(!pay(box,stone(),12))return "仓箱需要十二枚雪花钱";
                d.putBoolean("upgraded",true);Accounts.record(d,"晋级小有名气",-12);
                Xianmen.refresh(p);return "小有名气 · 已开放自动仓务";
            }
            case 31:{
                if(!d.getBoolean("upgraded"))return "升级后开放";
                boolean on=!d.getBoolean("auto");d.putBoolean("auto",on);return on?"日结自动交货，保留十六块圆石":"已暂停自动交货";
            }
            case 32:return settle(d,box);
            case 33:{
                if(!d.getBoolean("upgraded"))return "晋级后开放";
                int keep=switch(reserve(d)){case 0->16;case 16->32;case 32->64;default->0;};
                d.putInt("reserve",keep);
                return "自动交货至少保留 "+keep+" 块圆石";
            }
            default:return "操作无效";
        }
    }
    static void describe(ServerPlayer p,CompoundTag out,CompoundTag d){
        out.putInt("beds",Residents.beds(p));out.putBoolean("clerk",d.hasUUID("clerk"));
        out.putBoolean("pairDone",pair(d));out.putInt("formal",formal(d));
        for(String k:new String[]{"jobs","days","elapsedBusiness"})out.putInt(k,d.getInt(k));
        for(String k:new String[]{"auto","upgraded","starved","due"})out.putBoolean(k,d.getBoolean(k));
        out.put("ledger",d.getList("ledger",10).copy());
        out.putInt("reserve",reserve(d));
        out.putInt("bagStone",p.getInventory().countItem(stone()));
        out.putInt("bagRock",p.getInventory().countItem(Items.COBBLESTONE));
        int logs=0;
        for(var s:p.getInventory().items)if(s.is(net.minecraft.tags.ItemTags.LOGS))logs=Math.max(logs,p.getInventory().countItem(s.getItem()));
        out.putInt("bagLogs",logs);
    }
}
