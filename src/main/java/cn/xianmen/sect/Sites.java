package cn.xianmen.sect;

import cn.xianmen.core.*;
import cn.xianmen.residents.Residents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;

final class Sites {
    static final String KEY="buildings";
    static final int FARM=7,MINE=8,MAX=64;
    static boolean production(int k){return k==FARM||k==MINE;}
    static ListTag sites(Register.Home h){return h.school().getList(KEY,Tag.TAG_COMPOUND);}
    static boolean full(Register.Home h){return sites(h).size()>=MAX;}
    static BlockPos base(CompoundTag a){return BlockPos.of(a.getLong("base"));}
    static BlockPos utility(CompoundTag a){
        var plan=Blueprint.recorded(a);
        BlockPos offset=plan.anchor;
        return base(a).offset(offset.rotate(Blueprint.ROT[a.getInt("turn")]));
    }
    static void add(ServerPlayer p,Register.Home h,Blueprint.Site site){
        var list=sites(h);var a=new CompoundTag();
        if(site.kind()==FARM)a.putBoolean("terraces",true);
        a.putBoolean("hanart",true);a.putInt("kind",site.kind());a.putLong("base",site.base().asLong());a.putInt("turn",site.turn());
        a.putInt("stage",BuildingStages.RUIN);
        a.putInt("water",80);a.putLong("day",p.serverLevel().getDayTime()/24000);
        list.add(a);h.school().put(KEY,list);
        Wayboard.site(p.serverLevel(),a);
        BuildingStages.applyStage(p.serverLevel(),Blueprint.recorded(a),site.base(),site.turn(),BuildingStages.RUIN);
        if(site.kind()==MINE)survey(p.serverLevel(),a);
    }
    private static boolean loaded(ServerLevel w,CompoundTag a){
        var at=base(a);int r=a.getBoolean("terraces")?13:2;
        return w.hasChunksAt(at.offset(-r,0,-r),at.offset(r,0,r))&&w.hasChunkAt(utility(a));
    }
    static boolean intact(ServerLevel w,CompoundTag a){
        var plan=Blueprint.recorded(a);var at=utility(a);
        if(!w.hasChunkAt(at)||!w.getBlockState(at).is(plan.utility))return false;
        if(!production(a.getInt("kind")))return true;
        if(a.getBoolean("terraces")){
            if(!loaded(w,a))return false;
            var rotation=Blueprint.ROT[a.getInt("turn")];
            for(var bed:plan.soil){
                var q=base(a).offset(bed.rotate(rotation));
                if(w.getBlockState(q).is(net.minecraft.tags.BlockTags.DIRT)||cn.xianmen.farming.Farming.age(w,q)>=0)return true;
            }
            return false;
        }
        // A player can decorate a working yard. Validate only the bed and work surface.
        if(a.getBoolean("hanart")){
            var base=base(a);
            for(var q:BlockPos.betweenClosed(base.offset(-1,0,-1),base.offset(1,0,1))){
                if(!w.hasChunkAt(q))return false;
                var state=w.getBlockState(q);
                if(a.getInt("kind")==FARM?!(state.is(Blocks.DIRT)||state.is(Blocks.GRASS_BLOCK)||cn.xianmen.farming.Farming.age(w,q)>=0):
                    !state.isFaceSturdy(w,q,net.minecraft.core.Direction.UP))return false;
            }
            return true;
        }
        for(var piece:plan.parts){
            var q=base(a).offset(piece.delta().rotate(Blueprint.ROT[a.getInt("turn")]));
            if(!w.hasChunkAt(q))return false;
            var actual=w.getBlockState(q);
            if(piece.state().is(Blocks.DIRT)&&actual.is(Blocks.GRASS_BLOCK))continue;
            if(!actual.is(piece.state().getBlock()))return false;
        }
        return true;
    }
    // Read only the loaded columns inside this mine. Production never changes the deposit.
    static void survey(ServerLevel w,CompoundTag a){
        var at=base(a);int mask=0;
        boolean complete=true;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            var q=at.offset(x,-1,z).mutable();
            if(!w.hasChunkAt(q)){complete=false;continue;}
            for(;q.getY()>=w.getMinBuildHeight();q.move(0,-1,0)){
                var b=w.getBlockState(q).getBlock();
                for(int n=0;n<5;n++)if(b==Spirit.ORES.get(n).get())mask|=1<<n;
                if(b==Blocks.GOLD_ORE||b==Blocks.DEEPSLATE_GOLD_ORE)mask|=32;
                if(b==Blocks.DIAMOND_ORE||b==Blocks.DEEPSLATE_DIAMOND_ORE)mask|=64;
                if(b==Blocks.COPPER_ORE||b==Blocks.DEEPSLATE_COPPER_ORE)mask|=128;
            }
        }
        if(complete){a.putInt("veins",mask);a.putLong("scan",w.getGameTime());}
    }
    static final String[] ORE_NAMES={"玄铁晶","赤阳铜","碧霄玉","月华银","紫雷晶","金","钻石","铜"};
    static List<Item> minerals(int mask){
        List<Item> values=new ArrayList<>(List.of(Items.COAL,Items.RAW_IRON));
        for(int n=0;n<8;n++)if((mask&(1<<n))!=0)values.add(switch(n){
            case 5->Items.RAW_GOLD;case 6->Items.DIAMOND;case 7->Items.RAW_COPPER;default->Spirit.item(20+n);
        });
        return values;
    }
    static String act(ServerPlayer p,Register.Home h,int request){
        if(!Economy.present(p,h))return "请回到本宗领地";
        var list=sites(h);int idx=request/16,op=request%16;
        if(idx>=list.size())return "建筑记录已变更";
        var a=list.getCompound(idx);int k=a.getInt("kind"),old=a.getInt("worker");
        var w=p.serverLevel();var d=h.school();
        if(op==0||op==4){
            if(op==4&&(!loaded(w,a)||intact(w,a)))return "仅可移除已拆除的记录";
            if(old!=0){d.remove("station"+old);var npc=Residents.member(p,Duties.member(old));if(npc!=null)npc.halt();}
            a.remove("worker");a.remove("status");
            if(op==4){
                for(int left=a.getInt("cargo");left>0;left-=64)Xianmen.give(p,new ItemStack(Spirit.item(a.getInt("harvest")),Math.min(64,left)));
                list.remove(idx);
            }
        }else if(op==1||op==2||op==8||op==9){
            int who=op==8?4:op==9?1:op+1;
            if(Duties.active(d,Duties.member(who)))return "请先撤回该门人的宗务";
            if(old!=0&&old!=who)return "此处已有门人，请先撤回";
            if(!production(k)||!intact(w,a))return "请先修复生产建筑";
            if(Residents.member(p,Duties.member(who))==null||who==2&&!d.getBoolean("joined"))return "弟子未入门或未加载";
            if(who==2&&d.getInt("remaining")>0)return "请先完成春禾原工单";
            if(old!=who&&d.getBoolean("station"+who))return "该弟子已在别处值守";
            if(who==3&&d.getBoolean("dispatch"))return "请先完成陆砚的仓务";
            if(old!=0){
                var prior=Residents.member(p,Duties.member(old));if(prior!=null)prior.halt();
                d.remove("station"+old);
            }
            a.putInt("worker",who);d.putBoolean("station"+who,true);a.remove("pause");a.putString("status","前往工地");
        }else if(op==3){
            a.putBoolean("pause",!a.getBoolean("pause"));
            var prior=Residents.member(p,Duties.member(old));if(old>0&&prior!=null)prior.halt();
        }
        else if(op==10)return BuildingStages.requestSiteUpgrade(p,h,idx);
        else if(op==5&&k==FARM){
            if(a.getInt("beds")>0){
                int next=((a.contains("next")?a.getInt("next"):a.getInt("crop"))+1)%10;
                a.putInt("next",next);Register.get(p).setDirty();return "下茬改种"+Spirit.NAMES[next];
            }
            a.putInt("crop",(a.getInt("crop")+1)%10);a.putInt("work",0);
        }else if(op==6&&k==MINE){
            if(w.getGameTime()-a.getLong("scan")<100)return "勘探间隔为五秒";
            survey(w,a);
        }else if(op==7&&k==FARM)a.putInt("water",100);
        else return "操作无效";
        Register.get(p).setDirty();return "已更新营建簿";
    }
    static int temp(ServerLevel w,BlockPos pos){
        return Math.round(8+20*w.getBiome(pos).value().getBaseTemperature())+(w.isDay()?3:-3);
    }
    static int rate(ServerLevel w,Register.Home h,CompoundTag a){
        int worker=a.getInt("worker");
        if(a.getInt("kind")==MINE)return Math.clamp((worker==3?125:100)*BuildingStages.efficiency(a.getInt("stage"))/100,20,150);
        int t=temp(w,base(a));
        int base=40+Vein.read(w,h)/12+a.getInt("water")/4+(worker==2?20:0)-Math.abs(22-t);
        return Math.clamp(base*BuildingStages.efficiency(a.getInt("stage"))/100,20,150);
    }
    static String garden(ServerPlayer p,Register.Home h,CompoundTag a,Container box,int speed){
        var w=p.serverLevel();var at=base(a);
        if(a.getInt("beds")==0&&a.contains("next")){a.putInt("crop",a.getInt("next"));a.remove("next");}
        int i=a.getInt("crop");var crop=Spirit.CROPS.get(i).get();var herb=Spirit.item(i);
        if(w.isRainingAt(at.above(2))||a.getInt("water")<=15)a.putInt("water",100);
        int work=a.getInt("work"),beds=0,collected=0;
        var rotation=Blueprint.ROT[a.getInt("turn")];
        int seeds=work==0?box.countItem(herb):0;
        for(var bed:Blueprint.recorded(a).soil){
            var q=at.offset(bed.rotate(rotation)).above();
            if(!w.mayInteract(p,q))continue;
            var s=w.getBlockState(q);
            if(s.is(crop)){
                if(work>=6000){
                    if(w.removeBlock(q,false))collected+=3;
                    else beds++;
                }else{
                    beds++;int age=work>=4000?2:work>=2000?1:0;
                    if(s.getValue(Spirit.Bloom.AGE)!=age)w.setBlock(q,s.setValue(Spirit.Bloom.AGE,age),2);
                }
            }else if(work==0&&seeds>0&&w.isEmptyBlock(q)&&w.getBlockState(q.below()).is(net.minecraft.tags.BlockTags.DIRT)&&cn.xianmen.farming.Farming.age(w,q.below())<0){
                if(w.setBlock(q,crop.defaultBlockState(),3)){
                    if(Economy.pay(box,herb,1)){beds++;seeds--;}else w.removeBlock(q,false);
                }
            }
        }
        a.putInt("beds",beds);
        if(work>=6000){
            if(beds==0)a.putInt("work",0);
            if(collected==0)return beds>0?"收割受阻":"等待补种";
            a.putInt("cargo",collected);a.putInt("harvest",i);
            return "收获 "+collected+" 份 · 送往大殿";
        }
        if(beds==0){a.putInt("work",0);return "仓内需留种或清理田面";}
        if(work==0&&!Vein.spend(w,h,a.getBoolean("terraces")?Math.ceilDiv(beds,9):beds))return "等待灵气回流";
        a.putInt("work",Math.min(6000,work+speed));a.putInt("water",Math.max(0,a.getInt("water")-1));
        return "照料中 · "+beds+" 株";
    }
    static String process(ServerPlayer p,Register.Home h,CompoundTag a){
        var w=p.serverLevel();var pos=base(a);int who=a.getInt("worker");
        var npc=Residents.member(p,Duties.member(who));
        if(npc==null||!npc.isAlive())return "弟子未到岗";
        if(who==2?h.school().getBoolean("hungry"):who==3&&(h.school().getBoolean("starved")||h.school().getBoolean("due"))){
            npc.halt();return "缺粮或欠费";
        }
        var box=Warehouse.inventory(p,h);
        if(box==null){npc.halt();return "仓箱不可用";}
        int cargo=a.getInt("cargo");
        if(cargo>0){
            var chest=BlockPos.of(h.school().getLong("chest"));
            if(!npc.approach(chest,2.5))return npc.stalled()?"仓路受阻 · 自动重试":"携带 "+cargo+" 份回仓";
            var stack=new ItemStack(Spirit.item(a.getInt("harvest")));
            int slot=Economy.slot(box,stack,1);if(slot<0)return "仓满 · 携货等候";
            int sent=Math.min(cargo,stack.getMaxStackSize()-box.getItem(slot).getCount());
            stack.setCount(sent);Economy.put(box,slot,stack);npc.perform();
            a.putInt("total",a.getInt("total")+sent);
            if(sent<cargo){a.putInt("cargo",cargo-sent);return "分批入仓 · 余 "+(cargo-sent)+" 份";}
            a.remove("cargo");a.remove("harvest");return "已入仓 · 返回复种";
        }
        if(!intact(w,a)){npc.halt();return "缺块或区块未加载";}
        boolean farm=a.getInt("kind")==FARM;
        var entrance=pos.offset(new BlockPos(0,a.getBoolean("hanart")?1:0,2).rotate(Blueprint.ROT[a.getInt("turn")]));
        if(!npc.approach(entrance,1.85))return npc.stalled()?"道路受阻 · 自动重试":farm?"前往灵田":"前往矿区";
        npc.getLookControl().setLookAt(pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,45,45);
        int speed=rate(w,h,a);
        if(farm){
            int before=a.getInt("work"),water=a.getInt("water");
            var result=garden(p,h,a,box,speed);
            if(a.getInt("cargo")>0||water<a.getInt("water")||before/1000!=a.getInt("work")/1000||before==0&&a.getInt("work")>0)
                npc.perform();
            return result;
        }
        if(w.getGameTime()-a.getLong("scan")>=1200||a.getInt("work")+speed>=3000&&a.getInt("work")<3000)survey(w,a);
        int work=Math.min(3000,a.getInt("work")+speed);a.putInt("work",work);
        if(work/600!=(work-speed)/600)npc.perform();
        if(work<3000)return "开采中";
        var pool=minerals(a.getInt("veins"));int done=a.getInt("total");
        var stack=new ItemStack(pool.get(Math.floorMod(done,pool.size())));
        int slot=Economy.slot(box,stack,1);if(slot<0)return "仓满 · 等待空位";
        Economy.put(box,slot,stack);a.putInt("total",done+1);a.putInt("work",0);
        return "已入库 · "+stack.getHoverName().getString();
    }
    static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||p.level()!=p.server.overworld())return;
        var h=Xianmen.home(p);if(h==null||!Economy.present(p,h))return;
        Duties.tick(p,h);
        for(Tag tag:sites(h)){
            var a=(CompoundTag)tag;
            if(!production(a.getInt("kind"))||a.getInt("worker")==0||a.getBoolean("pause"))continue;
            a.putString("status",process(p,h,a));Register.get(p).setDirty();
        }
    }
    static void describe(ServerPlayer p,Register.Home h,CompoundTag out){
        var list=sites(h).copy();var w=p.server.overworld();
        for(Tag tag:list){
            var a=(CompoundTag)tag;var pos=base(a);
            if(!a.contains("stage"))a.putInt("stage",BuildingStages.PRESTIGE);
            if(!loaded(w,a))continue;
            a.putBoolean("loaded",true);a.putBoolean("intact",intact(w,a));
            a.putInt("efficiency",BuildingStages.efficiency(a.getInt("stage")));
            if(production(a.getInt("kind"))){a.putInt("speed",rate(w,h,a));a.putInt("temp",temp(w,pos));}
            else if(w.getBlockEntity(utility(a)) instanceof Container c){
                int used=0;for(int i=0;i<c.getContainerSize();i++)if(!c.getItem(i).isEmpty())used++;
                a.putString("storage",used+" / "+c.getContainerSize()+" 格");
            }
        }
        out.put(KEY,list);
    }
}
