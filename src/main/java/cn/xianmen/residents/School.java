package cn.xianmen.residents;

import cn.xianmen.core.*;
import cn.xianmen.farming.Farming;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.UUID;
import static cn.xianmen.residents.Residents.*;

final class School {
    static String task(ServerPlayer p){
        var d=Xianmen.home(p).school();
        if(!d.hasUUID("guest"))return "弟子舍补两处屋顶，屋内放床";
        if(d.getBoolean("hungry"))return "春禾缺粮 · 携带面包右键补给";
        if(!d.getBoolean("joined"))return "右键春禾，在门下页邀请";
        if(d.getBoolean("paused"))return "工单暂停 · 右键春禾继续";
        if(d.getBoolean("blocked"))return "检查道路、田和仓箱，再点重试";
        if(d.getInt("remaining")>0)return d.getBoolean("carrying")?"春禾正在送交青露草":"春禾正在照料灵田";
        if(d.getBoolean("starved")||d.getBoolean("due"))return "经营页补缴口粮和维护费";
        if(d.getBoolean("upgraded"))return d.getBoolean("auto")?"查收本日仓务，补足口粮和圆石":"可在经营页开启自动交货";
        if(d.hasUUID("clerk"))return d.getInt("jobs")==0?"经营页安排陆砚试工":"备齐五批交货与十二枚雪花钱";
        if(d.getBoolean("pairDone")||d.getInt("series")>=2)return "备好两床和口粮，在经营页招募陆砚";
        return d.getInt("delivered")==0?"右键春禾，安排照料灵田":d.getInt("series")<2?"春禾已转正，可安排连续两批":"门庭初立 · 可继续安排照料";
    }
    static BlockPos pos(CompoundTag d,String key){return BlockPos.of(d.getLong(key));}
    static boolean roof(ServerLevel w,BlockPos c,ServerPlayer mark){
        boolean ok=true;
        for(int i=1;i<=2;i++){
            var a=c.offset(i,4,13);
            if(!w.hasChunkAt(a))return false;
            if(!w.getBlockState(a).is(BlockTags.PLANKS)){
                ok=false;
                if(mark!=null)w.sendParticles(mark,ParticleTypes.HAPPY_VILLAGER,false,a.getX()+.5,a.getY()+.15,a.getZ()+.5,6,.24,.1,.24,.01);
            }
        }
        return ok;
    }
    static boolean bed(ServerLevel w,BlockPos c,BlockPos b){
        if(!w.hasChunkAt(b))return false;
        var s=w.getBlockState(b);
        if(!(s.getBlock() instanceof BedBlock)||s.getValue(BedBlock.PART)!=BedPart.HEAD)return false;
        var foot=b.relative(s.getValue(BedBlock.FACING).getOpposite());
        if(!w.hasChunkAt(foot)||!w.getBlockState(foot).is(s.getBlock()))return false;
        for(var a:new BlockPos[]{b,foot})if(Math.abs(a.getX()-c.getX())>3||Math.abs(a.getZ()-c.getZ()-12)>1||
            a.getY()!=c.getY()+1||!w.isEmptyBlock(a.above())||!w.isEmptyBlock(a.above(2)))return false;
        // Check a walkable route from the doorway, bounded to the interior.
        var door=c.offset(0,1,10);
        var visited=new java.util.HashSet<BlockPos>();
        var todo=new java.util.ArrayDeque<BlockPos>();todo.add(door);
        while(!todo.isEmpty()){
            var a=todo.remove();
            if(!visited.add(a)||!w.hasChunkAt(a)||!w.getBlockState(a).getCollisionShape(w,a).isEmpty()
                ||!w.isEmptyBlock(a.above())||!w.getBlockState(a.below()).isFaceSturdy(w,a.below(),Direction.UP))continue;
            if(a.distManhattan(b)==1||a.distManhattan(foot)==1)return true;
            for(var dir:Direction.Plane.HORIZONTAL){
                var n=a.relative(dir);
                if(Math.abs(n.getX()-c.getX())<=3&&Math.abs(n.getZ()-c.getZ()-12)<=1)todo.add(n);
            }
        }
        return false;
    }
    static boolean housed(ServerLevel w,Register.Home h){
        var c=h.quartersOrigin();var d=h.school();
        if(!roof(w,c,null))return false;
        if(d.contains("bed")&&bed(w,c,pos(d,"bed")))return true;
        for(var b:BlockPos.betweenClosed(c.offset(-3,1,11),c.offset(3,1,13)))
            if(bed(w,c,b)){d.putLong("bed",b.asLong());return true;}
        return false;
    }
    static void discover(ServerLevel w, Register.Home h){
        var d=h.school();var c=h.center();
        if(!d.contains("chest"))for(var a:BlockPos.betweenClosed(c.offset(-4,1,-3),c.offset(4,1,3))){
            if(w.hasChunkAt(a)&&w.getBlockState(a).is(Blocks.CHEST)){d.putLong("chest",a.asLong());break;}
        }
        var field=d.getBoolean("terraces")?c.offset(-30,-5,62):d.getBoolean("courts")?c.offset(-15,-5,55):d.getBoolean("palace")?c.offset(-12,-5,25):c;
        if(!d.contains("plot"))for(var a:BlockPos.betweenClosed(field.offset(-13,0,-11),field.offset(13,0,16))){
            if(Farming.age(w,a)>=0){d.putLong("plot",a.asLong());break;}
        }
    }
    static void visit(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0||p.level()!=p.server.overworld())return;
        var h=Xianmen.home(p);
        if(h==null||h.family().step()!=Household.Step.COMPLETE||!h.contains(p.blockPosition()))return;
        var d=h.school();var c=h.quartersOrigin();var w=p.serverLevel();
        if(d.hasUUID("guest")||!roof(w,c,p)||!housed(w,h))return;
        var npc=SPRING.get().create(w);if(npc==null)return;
        UUID id=UUID.nameUUIDFromBytes(("spring:"+p.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        npc.setUUID(id);npc.getPersistentData().putUUID("master",p.getUUID());
        boolean ready=w.getEntity(id)!=null;
        for(int x:new int[]{-1,0,1}){
            if(ready)break;
            var a=c.offset(x,1,9);
            if(!w.hasChunkAt(a)||!w.getBlockState(a.below()).isFaceSturdy(w,a.below(),Direction.UP))continue;
            npc.moveTo(a.getX()+.5,a.getY(),a.getZ()+.5,180,0);
            if(w.noCollision(npc)&&!w.containsAnyLiquid(npc.getBoundingBox()))ready=w.addFreshEntity(npc);
        }
        if(!ready)return;
        d.putUUID("guest",id);d.putInt("trust",20);discover(w,h);
        Xianmen.refresh(p);Xianmen.hint(p,"春禾在弟子舍门前等你。");
    }
    static boolean owns(ServerPlayer p,Resident npc){
        var h=Xianmen.home(p);
        return h!=null&&h.school().hasUUID("guest")&&h.school().getUUID("guest").equals(npc.getUUID())
            &&p.level()==p.server.overworld();
    }
    static String job(CompoundTag d){
        if(!d.getBoolean("joined"))return "来访";
        return d.getInt("delivered")==0?"试工弟子":"正式弟子";
    }
    static void view(ServerPlayer p,Resident npc,CompoundTag tag){
        if(!owns(p,npc))return;
        var d=Xianmen.home(p).school();
        tag.putBoolean("owner",true);tag.putString("rank",job(d));
        for(String key:new String[]{"joined","carrying","paused","blocked","hungry"})tag.putBoolean(key,d.getBoolean(key));
        for(String key:new String[]{"trust","remaining","delivered","series"})tag.putInt(key,d.getInt(key));
        for(String key:new String[]{"plot","chest"})tag.putString(key,d.contains(key)?pos(d,key).toShortString():"未指定");
        tag.putString("state",d.getString("state"));
    }
    static boolean take(ServerPlayer p,Item item){
        for(var s:p.getInventory().items)if(s.is(item)){s.shrink(1);p.getInventory().setChanged();return true;}
        return false;
    }
    static String act(ServerPlayer p,Resident npc,int code){
        if(!owns(p,npc)||!p.mayBuild())return "仅本宗掌门可操作";
        var h=Xianmen.home(p);var w=p.serverLevel();var d=h.school();
        if(code==19)return "";
        if(code==10&&!d.getBoolean("joined")){
            if(!housed(w,h))return "请修好屋顶并放置可达的床";
            d.putBoolean("joined",true);d.putInt("food",24000);d.putString("state","等候派工");
            Xianmen.give(p,new ItemStack(Items.BREAD));Xianmen.refresh(p);
            return "首日已用粮，另领面包一份";
        }
        if(!d.getBoolean("joined"))return "请先邀请春禾留下";
        int left=d.getInt("remaining");
        if(code==15&&d.getBoolean("hungry")){
            if(!take(p,Items.BREAD)&&!take(p,Items.BAKED_POTATO))return "请带面包或烤马铃薯";
            d.putInt("food",24000);d.remove("hungry");d.putString("state","已补给");
        }else if((code==11||code==12)&&left==0){
            if(d.getBoolean("station2")||d.getCompound("duty2").getBoolean("active"))return "请先撤回春禾的值守或宗务";
            if(code==12&&d.getInt("delivered")==0)return "试工只接一批";
            if(!housed(w,h))return "请检查床位和屋顶";
            discover(w,h);
            if(!d.contains("plot")||Farming.age(w,pos(d,"plot"))<0)return "潜行持灵锄右键指定田块";
            if(Warehouse.inventory(p,h)==null)return "潜行持草右键指定大殿仓箱";
            if(Farming.age(w,pos(d,"plot"))==0){
                if(!take(p,Farming.seed()))return "空田需要一枚青露种";
                d.putBoolean("seed",true);
            }
            d.putInt("remaining",code==12?2:1);d.putBoolean("pair",code==12);
            if(d.getInt("series")>=2)d.putBoolean("pairDone",true);
            if(code==12)d.putInt("series",0);
            d.putString("state","前往灵田");
        }else if(left>0&&code==13){
            d.putBoolean("paused",!d.getBoolean("paused")&&!d.getBoolean("blocked"));d.remove("blocked");
            npc.halt();npc.failures=0;npc.travel=0;
            d.putString("state",d.getBoolean("paused")?"留守待命":"继续工单");
        }else if(left>0&&code==14){
            npc.halt();
            if(d.getBoolean("seed"))Xianmen.give(p,new ItemStack(Farming.seed()));
            if(d.getBoolean("carrying"))Xianmen.give(p,new ItemStack(Farming.herb(),3));
            for(String key:new String[]{"seed","remaining","paused","blocked","carrying","pair"})d.remove(key);
            d.putString("state","已撤单，未用物资交还");
        }else return "请刷新门下页";
        Xianmen.refresh(p);return d.getString("state");
    }
    static boolean deposit(net.minecraft.world.Container box){
        var herbs=new ItemStack(Farming.herb(),3);
        for(int i=0;i<box.getContainerSize();i++){
            var stack=box.getItem(i);
            if(!stack.isEmpty()&&(!ItemStack.isSameItemSameComponents(stack,herbs)||stack.getCount()+3>stack.getMaxStackSize()))continue;
            if(stack.isEmpty())box.setItem(i,herbs);else stack.grow(3);
            box.setChanged();return true;
        }
        return false;
    }
    static void stop(ServerPlayer p,Resident npc,CompoundTag d,String reason){
        npc.halt();d.putBoolean("blocked",true);d.putString("state",reason);
        Xianmen.refresh(p);Xianmen.hint(p,reason+"，排除后右键春禾重试");
    }
    static void work(Resident npc,ServerLevel w){
        var id=npc.getPersistentData();
        if(!id.hasUUID("master"))return;
        var p=w.getServer().getPlayerList().getPlayer(id.getUUID("master"));
        if(p==null||!owns(p,npc)){npc.halt();return;}
        var h=Xianmen.home(p);var d=h.school();
        if(!d.getBoolean("joined")||!w.hasChunkAt(h.center()))return;
        if(d.getBoolean("hungry"))return;
        int food=d.getInt("food")-20;d.putInt("food",food);
        if(food%1200==0)Register.get(p).setDirty();
        if(food<=0){
            var box=Warehouse.inventory(p,h);
            if(box!=null)for(int i=0;i<box.getContainerSize();i++){
                var s=box.getItem(i);
                if(s.is(Items.BREAD)||s.is(Items.BAKED_POTATO)){
                    box.removeItem(i,1);box.setChanged();d.putInt("food",24000);break;
                }
            }
            if(d.getInt("food")<=0){
                d.putBoolean("hungry",true);d.putInt("trust",Math.max(0,d.getInt("trust")-5));
                d.putString("state","缺少口粮");npc.halt();
                Xianmen.hint(p,"春禾缺粮，请携带面包或烤马铃薯前去补给");Xianmen.refresh(p);return;
            }
        }
        if(d.getInt("remaining")==0||d.getBoolean("paused")||d.getBoolean("blocked"))return;
        boolean carrying=d.getBoolean("carrying");
        var at=pos(d,carrying?"chest":"plot");
        if(!w.hasChunkAt(at)||!w.hasChunkAt(h.quartersOrigin().offset(2,4,13))){npc.halt();return;}
        if(!housed(w,h)){stop(p,npc,d,"弟子舍或床位不可用");return;}
        var box=Warehouse.inventory(p,h);
        if(box==null){stop(p,npc,d,"仓箱不可用");return;}
        int age=Farming.age(w,at);
        if(!carrying&&age<0){stop(p,npc,d,"灵田已拆除");return;}
        if(!npc.approach(at,2.4)){
            d.putString("state",npc.stalled()?"道路受阻 · 自动重试":carrying?"送往大殿":"前往灵田");
            return;
        }
        if(carrying){
            if(!deposit(box)){stop(p,npc,d,"仓满，暂存青露草三株");return;}
            npc.perform();d.remove("carrying");d.putInt("remaining",d.getInt("remaining")-1);
            int count=d.getInt("delivered")+1;
            d.putInt("delivered",count);d.putInt("trust",Math.min(100,d.getInt("trust")+2));
            if(d.getBoolean("pair"))d.putInt("series",d.getInt("series")+1);
            if(d.getInt("series")>=2)d.putBoolean("pairDone",true);
            d.putString("state",d.getInt("remaining")==0?"已交货，待命":"照料下一茬");
            Xianmen.hint(p,count==1?"青露草三株入仓，春禾已转正。":"春禾已入仓三株，累计 "+count+" 批");
            Xianmen.refresh(p);return;
        }
        if(age==0){
            if(!d.getBoolean("seed")){stop(p,npc,d,"田已被收，请先复种");return;}
            if(!Farming.sow(w,at,0)){stop(p,npc,d,"田面有遮挡");return;}
            npc.perform();d.remove("seed");Register.get(p).setDirty();
        }else if(d.getBoolean("seed")){
            d.remove("seed");Xianmen.give(p,new ItemStack(Farming.seed()));Register.get(p).setDirty();
        }
        if(age<7){if(Farming.dry(w,at))npc.perform();Farming.water(w,at);d.putString("state","照料中 · 等待花开");return;}
        if(!Farming.sow(w,at,7)){stop(p,npc,d,"无法复种");return;}
        npc.perform();d.putBoolean("carrying",true);d.putString("state","留种复种，送往大殿");Xianmen.refresh(p);
    }
}
