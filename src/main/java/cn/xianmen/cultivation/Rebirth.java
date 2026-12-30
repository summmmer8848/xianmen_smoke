package cn.xianmen.cultivation;

import java.util.function.IntUnaryOperator;
import net.minecraft.nbt.CompoundTag;

/** Only XP is at stake. Keep book ownership, equipped slots, realms, crafting and the sect intact. */
final class Rebirth {
    private Rebirth(){}
    static final String[] WEAPONS={"polearm","sword","fist","archery","strange","axe"};
    private static final String[] PRACTICE={"xp","martialXp"};
    private static final String MEMORY="entryLegacy";

    static void prepare(CompoundTag d,IntUnaryOperator random){
        if(!d.getBoolean("entryMigrated")){
            // Previous versions used path and foundation (1..3) for the retired choice of direction.
            d.remove("path");
            d.remove("foundation");
            int attained=Math.max(Realms.major(d.getInt("stage"),false),d.getInt("martial"));
            d.putInt("daoEarned",Math.max(10,Math.max(d.getInt("daoEarned"),Dao.foundationNeed(attained))));
            d.putBoolean("entryMigrated",true);
        }
        Entries.begin(d,random);
    }

    static int[] proficiencies(CompoundTag d){
        return new int[]{d.getInt("polearm"),d.getInt("sword"),d.getInt("fist"),d.getInt("archery"),d.getInt("strange")+d.getInt("axe")};
    }
    static int training(CompoundTag d,boolean manuals,int end){
        int amount=manuals?d.getInt("methodXp"):0;
        if(!manuals)for(String key:WEAPONS)amount+=d.getInt(key);
        for(int id=manuals?0:6;id<(manuals?6:end);id++){
            if(!manuals)amount+=d.getInt("mastery"+id);
            // Legacy book ranks above one were paid upgrades.
            amount+=Math.max(0,d.getInt("book"+id)-1)*5;
        }
        return amount;
    }
    private static void take(CompoundTag d,CompoundTag saved,String key){
        if(d.contains(key)){
            saved.put(key,d.get(key).copy());
            d.remove(key);
        }
    }
    static void die(CompoundTag d,int end,String location){
        // Further deaths or disconnects while a choice is outstanding must not erase the original.
        if(Entries.pending(d)||d.getString("entryMain").isEmpty())return;
        var legacy=new CompoundTag();
        var moves=new CompoundTag();
        var manuals=new CompoundTag();
        d.putInt("prevMoves",training(d,false,end));
        d.putInt("prevManuals",training(d,true,end));
        for(String key:WEAPONS)take(d,moves,key);
        take(d,manuals,"methodXp");take(d,manuals,"methodFraction");
        for(int id=0;id<end;id++){
            if(id>=6)take(d,moves,"mastery"+id);
            String key="book"+id;
            if(d.getInt(key)>1){
                (id<6?manuals:moves).putInt(key,d.getInt(key));
                d.putInt(key,1);
            }
        }
        legacy.put("moves",moves);
        legacy.put("manuals",manuals);
        for(String key:PRACTICE){
            take(d,legacy,key);
            take(d,legacy,key+"Fraction");
        }
        d.put(MEMORY,legacy);

        d.putBoolean("entryExtraSub",Entries.has(d,"badluck"));
        if(Entries.has(d,"fragment")||Entries.has(d,"rumor"))d.putString("lastRest",location);
        else d.remove("lastRest");
        for(String slot:Entries.SLOTS)d.remove(slot);
        d.remove("entrySaved");d.remove("entryHits");
        for(String key:new String[]{"entryVictory","entryAngry","angerUntil","unityUntil","unityHits","battleUntil","spiritUntil","drainUntil","siphonPaid"})
            d.remove(key);
        d.putBoolean("rebirthPending",true);
        Entries.advance(d);
    }
    static double inherited(CompoundTag d,boolean martial,boolean full){
        String key=martial?"martialXp":"xp";
        var old=d.getCompound(MEMORY);
        // Preserve fractional progress on full inheritance. Whole odd XP follows the original floor rule.
        double fraction=old.getDouble(key+"Fraction");
        return full?old.getInt(key)+fraction:old.getInt(key)/2+Realms.round(fraction/2);
    }
    static boolean inherit(CompoundTag d,int code,int revision,IntUnaryOperator random){
        int pick=code-Channel.INHERIT;
        if(pick<0||pick>2||!d.getBoolean("rebirthPending")||!d.contains(MEMORY)||revision!=d.getInt("entryRevision"))return false;
        var legacy=d.getCompound(MEMORY);
        if(pick<2)d.merge(legacy.getCompound(pick==0?"moves":"manuals"));
        for(String key:PRACTICE){
            double amount=inherited(d,key.equals("martialXp"),pick==2);
            d.putInt(key,(int)amount);
            d.putDouble(key+"Fraction",Realms.round(amount-(int)amount));
        }
        d.remove(MEMORY);d.remove("prevMoves");d.remove("prevManuals");d.remove("rebirthPending");
        Entries.begin(d,random);
        return true;
    }
}
