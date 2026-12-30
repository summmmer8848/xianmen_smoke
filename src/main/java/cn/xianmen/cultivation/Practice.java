package cn.xianmen.cultivation;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import static cn.xianmen.cultivation.Cultivation.*;
import static cn.xianmen.cultivation.Realms.*;

final class Practice {
    private Practice(){}
    static Pair pair(CompoundTag d){return new Pair(d.getInt("stage"),d.getInt("martial"));}
    static void migrate(CompoundTag d){
        if(d.getBoolean("pathsV2"))return;
        int old=Math.clamp(d.getInt("stage"),0,Dao.OLD_NEED.length-1),i=legacy(old);
        d.putInt("stage",i);
        d.putInt("martial",0);
        d.putInt("martialXp",0);
        d.putDouble("qi",0);
        d.remove("meditate");d.remove("practice");
        d.putDouble("mana",Math.clamp(d.getDouble("mana"),0,magic(i).cap()));
        // Legacy active rituals keep the same rank, escrow, draw and elapsed ticks.
        // Their XP is held in reserve until settlement, including the old free initiation.
        String key=d.getBoolean("active")?"reserve":"xp";
        int need=magic(i).need();
        double progress=old==0?(d.getBoolean("active")?1:0):
            Math.clamp(d.getDouble(key)/Dao.OLD_NEED[old],0,1);
        double scaled=round(progress*need);
        d.putInt(key,(int)scaled);
        d.putDouble("xpFraction",round(scaled-(int)scaled));
        d.putBoolean("pathsV2",true);
    }

    static boolean breathing(CompoundTag d){return d.getInt("breathTicks")>0;}
    static double efficiency(CompoundTag d,Pair r){
        return round(r.efficiency(false)*(r.stage()==0?1:Scripture.factor(d))*EntryBonuses.efficiency(d,r));
    }
    static double martialEfficiency(CompoundTag d,Pair r){
        return round(r.efficiency(true)*EntryBonuses.efficiency(d,r));
    }
    static double xp(CompoundTag d,boolean physical){
        String key=physical?"martialXp":"xp";
        return d.getInt(key)+d.getDouble(key+"Fraction");
    }
    static void gain(CompoundTag d,Pair r,boolean physical,double energy){
        String key=physical?"martialXp":"xp";
        if(Entries.pending(d))return;
        double rate=physical?martialEfficiency(d,r):efficiency(d,r);
        int need=EntryBonuses.need(d,r,physical);
        double prior=xp(d,physical),total=Math.max(prior,advance(prior,need,rate,energy));
        d.putInt(key,(int)total);d.putDouble(key+"Fraction",round(total-(int)total));
        if(total>=need)d.remove(physical?"training":"meditate");
        if(total<=prior)return;
        EntryBonuses.earn(d,(total-prior)*10);
        if(d.getIntArray("manuals").length>0){
            double gain=round(total-prior+d.getDouble("methodFraction"));
            d.putInt("methodXp",Math.clamp((long)d.getInt("methodXp")+(int)gain,0,Integer.MAX_VALUE));
            d.putDouble("methodFraction",round(gain-(int)gain));
        }
    }
    static void external(CompoundTag d,Pair r,int units){
        gain(d,r,false,units);
        supply(d,r,units);
    }
    private static void supply(CompoundTag d,Pair r,int units){
        // A paid source can sustain recovery only up to the missing mana.
        double room=Math.max(0,values(d).mana()-d.getDouble("mana"));
        if(r.stage()<6)d.putDouble("source",Math.min(room,d.getDouble("source")+units));
        else d.putDouble("mana",Math.min(values(d).mana(),d.getDouble("mana")+units));
    }
    static boolean ritual(Pair r){return r.stage()>0&&Dao.major(r.stage());}
    static String materials(Pair r,boolean physical){
        if(r.next(physical).isEmpty())return "已至绝顶";
        if(physical||!ritual(r))return "修为满 · 脱战";
        int rank=Dao.realm(r.stage());
        int[] req=Relics.NEED[rank];
        StringBuilder info=new StringBuilder();
        for(int j=0;j<req.length;j+=2)
            info.append(Relics.NAMES[req[j]]).append("×").append(req[j+1]).append(" ");
        return info+"修为满·满血·落地离骑·灵气八成·脱战无冷却·静立"+Dao.TIME[rank]+"秒";
    }
    static boolean threshold(CompoundTag d,Pair r,boolean physical){
        return !r.next(physical).isEmpty()&&xp(d,physical)>=EntryBonuses.need(d,r,physical)
                &&EntryBonuses.foundation(d)>=EntryBonuses.required(r,physical);
    }
    static boolean ready(ServerPlayer p,CompoundTag d,Pair r,boolean physical,int[] bag){
        if(r.next(physical).isEmpty()||!threshold(d,r,physical)||d.getBoolean("active")||Entries.pending(d)
            ||breathing(d)||d.contains("chant")||d.getInt("combat")>0)return false;
        if(physical||!ritual(r))return true;
        if(d.getInt("cool")>0||p.getHealth()<p.getMaxHealth()||p.isPassenger()||!p.onGround()
            ||d.getDouble("mana")<values(d).mana()*.8)return false;
        int[] req=Relics.NEED[Dao.realm(r.stage())];
        for(int j=0;j<req.length;j+=2)if(bag[req[j]]<req[j+1])return false;
        return true;
    }
    static void describe(ServerPlayer p,CompoundTag d,CompoundTag view,int[] bag){
        var r=pair(d);
        var s=values(d);
        view.putInt("manualLimit",r.manualLimit());
        view.putIntArray("coins",Relics.coins(p,bag));
        view.putDouble("efficiency",efficiency(d,r));
        view.putDouble("martialEfficiency",martialEfficiency(d,r));
        view.putInt("daoBase",EntryBonuses.foundation(d));
        view.putInt("daoRate",EntryBonuses.foundationRate(d));
        view.putInt("daoNeed",EntryBonuses.required(r,false));
        view.putInt("martialDaoNeed",EntryBonuses.required(r,true));
        view.putDouble("melee",r.body().power());view.putDouble("spell",s.spell());
        view.putDouble("resist",EntryBonuses.resist(d,r));view.putDouble("dodgePct",s.dodge()*100);
        view.putDouble("speedPct",s.speed()*100);
        view.putDouble("natural",s.regen());view.putDouble("borrowed",r.borrowed()*Scripture.recovery(d)*EntryBonuses.regen(d));
        view.putDouble("qiRegen",r.body().regen());view.putDouble("breath",d.getInt("breathTicks")/20.);
        view.putDouble("manaMax",s.mana());view.putDouble("qiMax",EntryBonuses.qi(d,r));
        view.putDouble("life",s.hp());
        view.putDouble("xpNeed",EntryBonuses.need(d,r,false));view.putDouble("martialNeed",EntryBonuses.need(d,r,true));
        view.putString("stageName",display(r.stage(),false));view.putString("nextName",r.next(false));
        view.putString("martialName",display(r.martial(),true));view.putString("martialNext",r.next(true));
        view.putString("materials",d.getBoolean("active")?"突破中 · 静立 "+Math.max(0,Dao.TIME[Dao.realm(r.stage())]-d.getInt("elapsed")/20)+" 秒":materials(r,false));view.putString("martialMaterials",materials(r,true));
        view.putBoolean("ready",ready(p,d,r,false,bag));view.putBoolean("martialReady",ready(p,d,r,true,bag));
    }

    private static String exchange(ServerPlayer p,int code){
        boolean up=code<=507;
        int lower=up?code-505:code-508;
        int ratio=value(lower+1)/value(lower);
        int[] credit=new int[4];
        credit[up?lower+1:lower]=up?1:ratio;
        return Relics.pay(p,up?lower:lower+1,up?ratio:1,credit)?"等价兑换成功":"灵钱不足、钱种未注册或行囊空间不足";
    }
    private static String spend(ServerPlayer p,CompoundTag d,Pair r,int code){
        double gap=EntryBonuses.need(d,r,false)-xp(d,false);
        boolean refill=gap<=0||r.stage()==LAST;
        int needed=refill?refillUnits(values(d).mana(),d.getDouble("mana"),d.getDouble("source"))
                :units(gap,efficiency(d,r));
        if(needed==0)return refill?"灵气已满或已蓄足，无需补灵":"暂无修为缺口";
        int available=Relics.coins(p,Relics.counts(p))[(code-100000)/10000];
        Payment bill=quoteUnits(code,available,needed);
        if(bill==null)return "所选灵钱不足";
        if(!Relics.pay(p,bill.kind(),bill.debit(),change(bill.refund())))return "请为找零腾出行囊空间，未扣款";
        if(refill)supply(d,r,bill.used());
        else external(d,r,bill.used());
        return (refill?"补灵 ":"引灵 ")+bill.used()+(bill.refund()>0?" · 已找零等值 "+bill.refund()+" 雪花钱":"");
    }

    // Return false only for a validated legacy ceremony, which owns its escrow and timer.
    static boolean act(ServerPlayer p,CompoundTag d,int code){
        var r=pair(d);
        String message;
        if(code>=505&&code<=510)message=exchange(p,code);
        else if(code==504){
            message=startBreath(p,d,r)?"换气中":"真气已满、无需换气或尚在调息";
        }else if(breathing(d)||d.contains("chant")||d.getInt("combat")>0){
            message="请先脱战并结束换气或施法";
        }else if(payment(code))message=spend(p,d,r,code);
        else if(code==1||code==501){
            boolean physical=code==501;
            String key=physical?"training":"meditate";
            if(d.getBoolean(key)){d.remove(key);message="已收功";}
            else if(!physical&&r.stage()<6)message=Dao.stage(6)+"起方可自然静修";
            else if(r.next(physical).isEmpty()||xp(d,physical)>=EntryBonuses.need(d,r,physical))message="修为已满";
            else if(p.isPassenger()||!p.onGround())message="请落地静立";
            else{
                d.remove("training");d.remove("meditate");
                anchor(p,d);d.putBoolean(key,true);d.putInt("sessionTicks",0);
                message=physical?"静立锻体":"吐纳静修";
            }
        }else if(code==502||code==503){
            boolean physical=code==503;
            int required=EntryBonuses.required(r,physical);
            if(EntryBonuses.foundation(d)<required)message="大道之基不足 · "+EntryBonuses.foundation(d)+" / "+required;
            else if(!ready(p,d,r,physical,Relics.counts(p)))message=materials(r,physical);
            else{
                d.remove("training");d.remove("meditate");
                if(!physical&&ritual(r))return false;
                if(physical){
                    d.putInt("martial",r.martial()+1);
                    d.putInt("martialXp",0);d.putDouble("martialXpFraction",0);
                    d.putDouble("qi",EntryBonuses.qi(d,pair(d)));
                }else{
                    d.putInt("stage",r.stage()+1);
                    d.putInt("xp",0);d.putDouble("xpFraction",0);
                }
                apply(p,d);milestone(p,"initiated");
                message="晋升至"+r.next(physical);
            }
        }else return true;
        sync(p,d,message);return true;
    }

    static boolean startBreath(ServerPlayer p,CompoundTag d,Pair r){
        int duration=EntryBonuses.breath(d,r.body().breathTicks());
        if(duration==0||breathing(d)||d.getInt("rest")>0||d.getBoolean("active")
                ||d.getDouble("qi")>=EntryBonuses.qi(d,r))return false;
        d.remove("chant");p.stopUsingItem();d.putInt("breathTicks",duration);apply(p,d);
        return true;
    }
    static void interrupt(ServerPlayer p,CompoundTag d){
        d.remove("meditate");d.remove("training");
        if(breathing(d)){
            d.remove("breathTicks");d.putInt("rest",20);apply(p,d);
            p.displayClientMessage(Component.literal("换气中断"),true);
        }
    }
    static void tick(ServerPlayer p,CompoundTag d){
        if(p.isSpectator())return;
        var r=pair(d);
        if(breathing(d)){
            int ticks=d.getInt("breathTicks")-1;
            d.putInt("breathTicks",ticks);
            if(ticks==0){d.putDouble("qi",EntryBonuses.qi(d,r));apply(p,d);}
            if(ticks%5==0&&d.getBoolean("open"))sync(p,d,"");
        }else if(r.martial()>0&&d.getDouble("qi")<=0)startBreath(p,d,r);
        if(p.tickCount%20==0){
            if(r.body().regen()>0)d.putDouble("qi",Math.min(EntryBonuses.qi(d,r),d.getDouble("qi")+r.body().regen()));
            double mana=d.getDouble("mana");
            if(r.stage()>=6){
                d.remove("source");
                if(!d.getBoolean("meditate"))mana+=values(d).regen();
            }else{
                double source=d.getDouble("source");
                double amount=Math.min(source,r.borrowed()*Scripture.recovery(d)*EntryBonuses.regen(d));
                d.putDouble("source",round(source-amount));mana+=amount;
            }
            d.putDouble("mana",Math.min(values(d).mana(),round(mana)));
            if(d.getBoolean("open"))sync(p,d,"");
        }
        boolean physical=d.getBoolean("training");
        if(!physical&&!d.getBoolean("meditate"))return;
        if(moved(p,d)||p.isPassenger()||d.getInt("combat")>0||(!physical&&r.stage()<6)){
            d.remove("training");d.remove("meditate");return;
        }
        if(breathing(d))return;
        int ticks=d.getInt("sessionTicks")+1;
        d.putInt("sessionTicks",ticks);
        if(ticks%20!=0)return;
        if(physical){
            if(r.martial()>0){
                if(d.getDouble("qi")<1)return;
                d.putDouble("qi",d.getDouble("qi")-1);
            }
            p.causeFoodExhaustion(.1f);
            gain(d,r,true,1);
        }else{
            if(ticks%1200==0)meditation.accept(p);
            gain(d,r,false,values(d).regen());
        }
        if(d.getBoolean("open")&&xp(d,physical)>=EntryBonuses.need(d,r,physical))sync(p,d,"修为已满");
    }
}
