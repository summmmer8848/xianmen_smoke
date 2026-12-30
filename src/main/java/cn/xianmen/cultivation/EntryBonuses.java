package cn.xianmen.cultivation;

import net.minecraft.nbt.CompoundTag;
import static cn.xianmen.cultivation.Entries.has;

/** All percentages are in percentage points. A group uses its strongest positive and negative. */
public final class EntryBonuses {
    private EntryBonuses(){}
    static int life(CompoundTag d,int base){
        if(base>=Realms.IMMORTAL)return base;
        int bonus=0,penalty=0;
        for(String slot:Entries.SLOTS){
            var e=Entries.get(d.getString(slot));
            if(e!=null){bonus=Math.max(bonus,e.life());penalty=Math.min(penalty,e.life());}
        }
        return Math.clamp(base+bonus+penalty,1,Realms.IMMORTAL);
    }
    static int foundation(CompoundTag d){
        int positive=0,negative=0;
        for(String slot:Entries.SLOTS){
            var e=Entries.get(d.getString(slot));
            if(e!=null){positive=Math.max(positive,e.base());negative=Math.min(negative,e.base());}
        }
        return Math.max(0,d.getInt("daoEarned")+positive+negative);
    }
    static int required(Realms.Pair pair,boolean physical){
        if(pair.next(physical).isEmpty())return 0;
        return Dao.foundationNeed(physical?pair.martial()+1:Realms.major(pair.stage()+1,false));
    }
    static int foundationRate(CompoundTag d){
        int best=0,worst=0;
        for(String slot:Entries.SLOTS){
            var e=Entries.get(d.getString(slot));
            if(e!=null){best=Math.max(best,e.gain());worst=Math.min(worst,e.gain());}
        }
        return Math.clamp(best+worst,-30,50);
    }
    static void earn(CompoundTag d,double units){
        if(units<=0||Entries.pending(d))return;
        double result=Realms.round(d.getDouble("daoFraction")+units*(100+foundationRate(d))/100);
        d.putInt("daoEarned",Math.clamp((long)d.getInt("daoEarned")+(int)result,0,Integer.MAX_VALUE-100));
        d.putDouble("daoFraction",Realms.round(result-(int)result));
    }
    static double efficiency(CompoundTag d,Realms.Pair pair){
        boolean night=d.getBoolean("entryNight");
        int best=has(d,"envy")||has(d,"wisdom")||has(d,"omen")||has(d,"dual")&&pair.dual()||
            has(d,night?"night":"dawn")||night&&has(d,"sleep")?10:has(d,"disciple")?8:
            has(d,"body")||has(d,"seed")||has(d,"martial")||has(d,"redheart")||has(d,"visitor")||
            has(d,"swordheart")&&Loadout.active(d,3)>0?5:has(d,"clever")||has(d,"single")&&!pair.dual()?3:0;
        int worst=night&&has(d,"whisper")||pair.dual()&&has(d,"single")?10:
            has(d,"fog")?8:has(d,"stagnant")||!night&&has(d,"sleep")?5:0;
        // The original sleep/night pair is the only positive stacking exception.
        if(night&&has(d,"night")&&has(d,"sleep"))best+=10;
        return (100+Math.clamp(best-worst,-50,20))/100.;
    }
    static int need(CompoundTag d,Realms.Pair pair,boolean physical){
        int off=has(d,"dual")&&pair.dual()?10:
            has(d,"envy")||has(d,"wisdom")||has(d,"fog")||has(d,"foundation")?5:has(d,"closed")?3:0;
        if(pair.dual()&&has(d,"single"))off-=10;
        return Math.max(1,(int)Math.round(pair.need(physical)*(100-off)/100.));
    }
    static int mana(CompoundTag d,int base){
        int bonus=has(d,"root")||has(d,"daochild")?5:
            has(d,"seedmana")||has(d,"earth")||has(d,"hollow")?3:0;
        return (int)Math.round(base*(100+bonus-(has(d,"closed")?5:0))/100.);
    }
    static double regen(CompoundTag d){
        int best=has(d,"root")?10:has(d,"thunder")?5:0;
        return (100+best-(has(d,"hollow")?10:0))/100.;
    }
    static int qi(CompoundTag d,Realms.Pair pair){
        int bonus=has(d,"warrior")?5:has(d,"vital")?3:0;
        return (int)Math.round(pair.body().cap()*(100+bonus-(has(d,"leak")?5:0))/100.);
    }
    static int breath(CompoundTag d,int base){
        if(base==0)return 0;
        return Math.max(1,base+(has(d,"leak")||has(d,"rust")?10:0)-(has(d,"warrior")?10:0));
    }
    static double speed(CompoundTag d){
        boolean night=d.getBoolean("entryNight"),sneak=d.getBoolean("entryCrouch");
        int best=night&&sneak&&has(d,"shadow")?20:sneak&&(has(d,"shy")||has(d,"cold"))?10:
            has(d,"hot")||night&&has(d,"nightmare")||d.getBoolean("entryAngry")?5:0;
        return (100+best)/100.;
    }
    static double resist(CompoundTag d,Realms.Pair pair){
        int bonus=has(d,"goldbody")?3:has(d,"bone")?2:
            has(d,"body")||has(d,"martial")||has(d,"stagnant")||has(d,"earth")||has(d,"demonbone")||
            has(d,"oldtree")||has(d,"rust")?1:0;
        int loss=d.getBoolean("entryAngry")?2:has(d,"weak")||has(d,"envy")?1:0;
        return Math.min(100,pair.resist()+Math.clamp(bonus-loss,-5,5));
    }
    static int damage(CompoundTag d,boolean melee,boolean spell,boolean blade,boolean battle,boolean solo,boolean raider){
        int best=has(d,"heaven")?10:has(d,"goldbody")?6:has(d,"foes")?5:has(d,"seed")?3:0;
        if(battle&&has(d,"battle")||raider&&has(d,"star")||blade&&has(d,"swordheart"))best=Math.max(best,5);
        if(melee){
            if(has(d,"brawler")||has(d,"martial")||has(d,"demonbone")||solo&&has(d,"lonely"))best=Math.max(best,5);
            else if(has(d,"leak")||has(d,"arsenal")||has(d,"wander")||has(d,"anger")||solo&&has(d,"lone"))
                best=Math.max(best,3);
        }
        if(spell){
            if(has(d,"spell"))best=Math.max(best,8);
            if(has(d,"daochild")||has(d,"weak")||has(d,"blood")||has(d,"whisper")||has(d,"empty")||
                    has(d,"thunder")||has(d,"bladeTwo"))best=Math.max(best,5);
            else if(has(d,"bladeOne"))best=Math.max(best,3);
            if(has(d,"brawler"))best-=5;
        }
        return Math.clamp(best,-15,15);
    }
    static int resonance(CompoundTag d){
        return has(d,"resonance")||has(d,"echoThree")?10:has(d,"echoTwo")?8:has(d,"echoOne")?5:0;
    }
    static int vampire(CompoundTag d){
        return has(d,"vampThree")?3:has(d,"vampTwo")?2:has(d,"vampOne")?1:0;
    }
    static int discount(CompoundTag d){
        int best=has(d,"beloved")?15:has(d,"kind")||has(d,"beauty")||has(d,"merchant")||
                has(d,"bargain")||has(d,"trader")?10:has(d,"social")?5:0;
        return best-(has(d,"poor")?10:has(d,"shy")?5:0);
    }
    public record Quote(int due,int remainder) {
        public int tender(){return Math.max(1,due);}
    }
    public static Quote quote(int price,int discount,int remainder){
        // Negative credit is a surcharge. Truncating toward zero preserves either kind of fraction.
        int credit=price*Math.clamp(discount,-30,30)+Math.clamp(remainder,-99,99);
        return new Quote(Math.max(0,price-credit/100),credit%100);
    }
    static int favor(CompoundTag d,boolean gardener){
        int friend=has(d,"beauty")||has(d,"beloved")||has(d,"spar")&&d.getBoolean("entryVictory")?15:
            has(d,"seed")||has(d,"kind")||has(d,"social")||has(d,"body")||has(d,"daochild")||
            has(d,"disciple")||has(d,"scholar")||has(d,"wander")||has(d,"omen")||
            gardener&&has(d,"herbal")?10:has(d,"luck")||has(d,"visitor")||has(d,"trader")?5:0;
        int penalty=has(d,"lonely")||has(d,"foes")?20:has(d,"lone")?15:
            has(d,"shadow")||has(d,"cold")||has(d,"rumor")||has(d,"demonbone")||has(d,"notoriety")?10:0;
        return Math.clamp(friend-penalty,-30,30);
    }
    static int drops(CompoundTag d,boolean animal,boolean raider){
        int amount=has(d,"luck")||has(d,"koi")||has(d,"omen")||animal&&has(d,"friend")||
                raider&&(has(d,"star")||has(d,"notoriety"))?10:
                has(d,"lost")||has(d,"shallow")||has(d,"recoil")||has(d,"visitor")?5:has(d,"lonely")?3:0;
        return Math.clamp(amount-(has(d,"badluck")?10:0),-30,30);
    }
    static int chest(CompoundTag d){
        int best=has(d,"chest")?20:has(d,"koi")||has(d,"poor")||has(d,"disaster")||has(d,"recoil")?10:0;
        return best-(has(d,"shallow")||has(d,"badluck")?10:0);
    }
    static int herbs(CompoundTag d){
        return has(d,"herbal")?15:has(d,"pot")||has(d,"slip")?10:has(d,"oldtree")?5:0;
    }
    static int adjustDrop(int count,int limit,int percent,int roll){
        if(count<=0||limit<=1||percent==0||count>limit)return count;
        int weight=count*Math.abs(Math.clamp(percent,-30,30));
        int change=weight/100+(roll<weight%100?1:0);
        return Math.clamp(count+Integer.signum(percent)*change,1,limit);
    }
}
