package cn.xianmen.sect;

import cn.xianmen.core.*;
import cn.xianmen.residents.Residents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import java.util.*;

final class Duties {
    static final String[] OFFICES={"未任职","长老","灵植堂","丹鼎堂","器作堂","庶务堂","内门","外门"};
    static final String[] WORK={"巡查","值守","研修"};
    static final String[] MEMBER={"林青禾","沈怀川","春禾","陆砚"};
    static int worker(int member){return member==0?4:member;}
    static int member(int worker){return worker==4?0:worker;}
    static boolean active(CompoundTag d,int n){return d.getCompound("duty"+n).getBoolean("active");}
    static boolean available(CompoundTag d,int n){return n>=0&&n<4&&(n<2||(n==2?d.getBoolean("joined"):d.hasUUID("clerk")));}
    static String assign(ServerPlayer p,Register.Home h,int code){
        if(!Economy.present(p,h))return "请回本宗领地";
        int n=code/10,office=code%10;
        var d=h.school();
        if(!available(d,n)||office>=OFFICES.length)return "请先邀请入门";
        d.putInt("office"+n,office);Register.get(p).setDirty();
        return MEMBER[n]+"  ·  "+OFFICES[office];
    }
    static void describe(CompoundTag d,CompoundTag out){
        for(int n=0;n<4;n++){
            for(String k:List.of("office","merit","paid"))out.putInt(k+n,d.getInt(k+n));
            out.put("duty"+n,d.getCompound("duty"+n).copy());
        }
    }
    static Item item(String id){
        var key=ResourceLocation.tryParse(id);
        return key==null?Items.AIR:BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
    }
    static String edit(ServerPlayer p,Register.Home h,Channel.Decree cmd){
        var d=h.school();var n=cmd.member();
        if(!Economy.present(p,h)||!available(d,n))return "请回本宗并选择已入门的门人";
        var npc=Residents.member(p,n);
        if(cmd.mode()==-1){
            if(active(d,n)&&npc!=null)npc.halt();
            d.remove("duty"+n);Register.get(p).setDirty();return "已撤销，未结算物资";
        }
        String title=cmd.title().strip();
        if(title.isBlank()||title.codePoints().anyMatch(c->Character.isISOControl(c)||c==167))return "请填写任务名称";
        if(cmd.mode()<0||cmd.mode()>=WORK.length||cmd.duration()<5||cmd.duration()>300)return "工时或类型无效";
        if(d.getBoolean("station"+worker(n))||n==2&&d.getInt("remaining")>0||n==3&&d.getBoolean("dispatch"))
            return "请先撤回建筑值守或结束原工单";
        var a=new CompoundTag();
        if(cmd.site()!=-1){
            var sites=Sites.sites(h);
            if(cmd.site()<0||cmd.site()>=sites.size())return "建筑已变更";
            var site=sites.getCompound(cmd.site());
            a.putLong("site",site.getLong("base"));a.putInt("kind",site.getInt("kind"));
        }
        if(cmd.need()<0||cmd.need()>64||cmd.pay()<0||cmd.pay()>64||
           cmd.need()>0&&item(cmd.cost())==Items.AIR||cmd.pay()>0&&item(cmd.reward())==Items.AIR)return "物资无效";
        a.putString("title",title);a.putInt("mode",cmd.mode());a.putInt("duration",cmd.duration());
        a.putString("cost",cmd.cost());a.putString("reward",cmd.reward());
        a.putInt("need",cmd.need());a.putInt("pay",cmd.pay());
        a.putBoolean("active",true);a.putString("status","待出发");
        if(npc!=null)npc.halt();
        d.put("duty"+n,a);Register.get(p).setDirty();
        return "已派给"+MEMBER[n];
    }
    private static int count(Container box,Item item){
        int count=0;
        if(box!=null)for(int j=0;j<box.getContainerSize();j++){
            var s=box.getItem(j);
            if(s.is(item)&&s.getComponentsPatch().isEmpty())count+=s.getCount();
        }
        return count;
    }
    private static void take(Container box,Item item,int n){
        for(int j=0;n>0&&j<box.getContainerSize();j++){
            var s=box.getItem(j);
            if(s.is(item)&&s.getComponentsPatch().isEmpty())n-=box.removeItem(j,n).getCount();
        }
        box.setChanged();
    }
    static void tick(ServerPlayer p,Register.Home h){
        var d=h.school();
        for(int n=0;n<4;n++)if(active(d,n)){
            var a=d.getCompound("duty"+n);
            a.putString("status",work(p,h,n,a));Register.get(p).setDirty();
        }
    }
    private static String work(ServerPlayer p,Register.Home h,int n,CompoundTag a){
        var d=h.school();var npc=Residents.member(p,n);
        if(npc==null||!npc.isAlive())return "等待门人加载";
        BlockPos to=h.center().offset(0,1,1);
        int t=a.getInt("elapsed"),duration=a.getInt("duration"),mode=a.getInt("mode");
        if(a.contains("site")){
            var list=Sites.sites(h);CompoundTag site=null;
            for(int i=0;i<list.size();i++){
                var row=list.getCompound(i);
                if(row.getLong("base")==a.getLong("site")&&row.getInt("kind")==a.getInt("kind")){site=row;break;}
            }
            if(site==null||!Sites.intact(p.serverLevel(),site)){npc.halt();return "目标未加载或需修复";}
            var plan=Blueprint.recorded(site);
            to=Sites.base(site).offset(new BlockPos(0,1,plan.d+1).rotate(Blueprint.ROT[site.getInt("turn")]));
        }
        int need=a.getInt("need"),pay=a.getInt("pay");
        var cost=item(a.getString("cost"));var reward=item(a.getString("reward"));
        var box=Warehouse.inventory(p,h);
        if(need+pay>0&&(box==null||count(box,cost)<need+(cost==reward?pay:0)||count(box,reward)<pay)){
            npc.halt();return "仓内材料或奖励不足";
        }
        if(mode==0&&t>=duration/2)to=h.center().offset(0,1,3);
        if(!npc.approach(to,2.4))return npc.stalled()?"路途受阻 · 重试中":"前往"+(mode==0&&t>=duration/2?"大殿":"任务地点");
        npc.perform();a.putInt("elapsed",++t);
        if(t<duration)return WORK[mode]+"中 "+t+"/"+duration+" 秒";
        if(need>0)take(box,cost,need);
        if(pay>0){
            take(box,reward,pay);
            var purse=npc.getPersistentData().getCompound("xianmenWages");
            String key=a.getString("reward");purse.putLong(key,purse.getLong(key)+pay);
            npc.getPersistentData().put("xianmenWages",purse);
            d.putInt("paid"+n,d.getInt("paid"+n)+pay);
        }
        d.putInt("merit"+n,d.getInt("merit"+n)+(mode==2?2:1));
        a.putBoolean("active",false);npc.halt();Accounts.record(d,MEMBER[n]+" · 宗务完成",0);
        Xianmen.hint(p,MEMBER[n]+"已完成「"+a.getString("title")+"」");return "已完成 · 已结算";
    }
}
