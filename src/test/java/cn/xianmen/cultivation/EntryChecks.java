package cn.xianmen.cultivation;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import net.minecraft.nbt.CompoundTag;

/** Headless progression assertions. These use the same NBT and action handlers as the server. */
public final class EntryChecks {
    private EntryChecks(){}
    private static int revision(CompoundTag d){return d.getInt("entryRevision");}
    private static CompoundTag data(String main,String sub,String fixed){
        var d=new CompoundTag();
        d.putString("entryMain",main);d.putString("entrySub",sub);d.putString("entryPermanent",fixed);
        return d;
    }
    public static void run(){
        if(!EntryChecks.class.desiredAssertionStatus())throw new IllegalStateException("Enable assertions");
        draw();
        for(int i=0;i<3;i++)cycle(i);
        gates();effects();
        System.out.println("Xianmen entries passed: 106 definitions, 5000 draws, reroll replay, 3 rebirth branches, dual gates, damage, barter, loot");
    }
    private static void draw(){
        Random rng=new Random(425113);
        var kinds=new HashSet<String>();
        for(int i=0;i<5000;i++){
            var d=new CompoundTag();
            if(i%5==0)d.putBoolean("entryExtra",true);
            if(i%7==0)d.putBoolean("entryExtraSub",true);
            Rebirth.prepare(d,rng::nextInt);
            assert Entries.valid(d)&&d.getInt("entryRandomLeft")==1;
            assert Entries.count(d)==3;
            int rev=revision(d);
            assert !Entries.choose(d,Channel.CHOOSE+Entries.count(d),rev,rng::nextInt);
            int lock=i%4-1;
            var before=d.copy();
            assert !Entries.choose(d,Channel.REROLL+4,rev,rng::nextInt);
            assert Entries.choose(d,Channel.REROLL+lock+1,rev,rng::nextInt);
            for(int k=0;k<3;k++)assert (Entries.option(d,k)==Entries.option(before,k))==(k==lock);
            assert !Entries.choose(d,Channel.CHOOSE,rev,rng::nextInt);
            assert !Entries.choose(d,Channel.REROLL,revision(d),rng::nextInt);
            var saved=d.copy();
            Rebirth.prepare(d,rng::nextInt);
            assert d.equals(saved)&&Entries.valid(d)&&d.getInt("entryRandomLeft")==0;
            int j=i%Entries.count(d);
            var picked=Entries.option(d,j);
            assert Entries.choose(d,Channel.CHOOSE,revision(d),rng::nextInt);
            assert !Entries.choose(d,Channel.CHOOSE,revision(d),rng::nextInt);
            for(int k=0;k<3;k++)assert Entries.option(saved,k).id().equals(d.getString(Entries.SLOTS[k]));
            assert picked.id().equals(d.getString(Entries.SLOTS[j]))&&!Entries.pending(d);
            assert !d.getString("entryMain").equals(d.getString("entrySub"));
            assert !Entries.conflict(d.getString("entryMain"),d.getString("entrySub"));
            for(String slot:Entries.SLOTS){
                var entry=Entries.get(d.getString(slot));
                assert entry!=null&&!entry.name().isBlank()&&!entry.detail().isBlank();
                assert entry.grade()>=1&&entry.grade()<=5;
                kinds.add(entry.id());
            }
        }
        assert kinds.size()==106:kinds;
        assert Entries.conflict("single","dual")&&Entries.conflict("dual","single");
        assert Entries.conflict("night","dawn")&&Entries.conflict("echoOne","echoThree");
        var old=new CompoundTag();
        old.putInt("path",2);old.putInt("foundation",3);old.putInt("stage",18);old.putInt("martial",2);
        old.putBoolean("active",true);Rebirth.prepare(old,rng::nextInt);
        assert !Entries.pending(old)&&!old.contains("foundation")&&!old.contains("path");
        assert old.getInt("daoEarned")==4000&&old.getInt("stage")==18;
        old.remove("active");Rebirth.prepare(old,rng::nextInt);assert Entries.valid(old);
        old.remove("entryOption1");old.putInt("entryRandomLeft",0);
        Rebirth.prepare(old,rng::nextInt);
        assert Entries.valid(old)&&old.getInt("entryRandomLeft")==0;
    }
    private static void cycle(int pick){
        var d=data("chest","badluck","seed");
        Random random=new Random(8732+pick);
        d.putInt("stage",9);d.putInt("martial",5);
        d.putInt("xp",123);d.putInt("martialXp",100);d.putDouble("martialXpFraction",.5);
        d.putInt("book0",3);d.putInt("methodXp",42);d.putDouble("methodFraction",.25);
        d.putInt("book6",2);d.putInt("mastery6",19);d.putInt("book205",1);d.putInt("mastery205",8);
        d.putInt("fist",7);d.putInt("sword",4);d.putInt("axe",5);d.putInt("polearm",1);d.putInt("archery",2);
        d.putIntArray("manuals",new int[]{0});d.putIntArray("wheelSlots",new int[]{6,205});
        d.putInt("daoEarned",3819);d.putInt("pillXp",57);
        Rebirth.prepare(d,random::nextInt);
        assert !Entries.pending(d);
        Rebirth.die(d,206,"overworld · 44, 72, 8");
        assert d.getBoolean("rebirthPending")&&!d.getBoolean("entryPending");
        assert d.getInt("prevMoves")==51&&d.getInt("prevManuals")==52;
        assert !d.contains("entryMain")&&!d.contains("entrySub")&&!d.contains("entryPermanent");
        var dead=d.copy();
        Rebirth.die(d,206,"another death");
        Rebirth.prepare(d,random::nextInt);assert dead.equals(d);
        assert !Entries.choose(d,Channel.REROLL,revision(d),random::nextInt);
        assert !Rebirth.inherit(d,Channel.INHERIT+3,revision(d),random::nextInt);
        assert !Rebirth.inherit(d,Channel.INHERIT+pick,revision(d)-1,random::nextInt);
        assert d.equals(dead);
        int rev=revision(d);
        double xp=pick==2?123:61,martial=pick==2?100.5:50.25;
        assert Rebirth.inherited(d,false,pick==2)==xp&&Rebirth.inherited(d,true,pick==2)==martial;
        assert Rebirth.inherit(d,Channel.INHERIT+pick,rev,random::nextInt);
        assert !Rebirth.inherit(d,Channel.INHERIT+2,rev,random::nextInt);
        assert !d.contains("entryLegacy")&&!d.getBoolean("rebirthPending")&&d.getBoolean("entryPending");
        assert Entries.count(d)==3&&Entries.valid(d)&&d.getInt("entryRandomLeft")==1;
        assert Entries.choose(d,Channel.REROLL,revision(d),random::nextInt);
        assert Entries.choose(d,Channel.CHOOSE,revision(d),random::nextInt);
        Rebirth.prepare(d,random::nextInt);
        assert !Entries.pending(d)&&Entries.get(d.getString("entryPermanent"))!=null;
        assert d.getInt("stage")==9&&d.getInt("martial")==5&&d.getInt("daoEarned")==3819;
        assert d.getInt("pillXp")==57&&d.getIntArray("manuals")[0]==0&&d.getIntArray("wheelSlots")[1]==205;
        assert d.getInt("book6")==(pick==0?2:1)&&d.getInt("book0")==(pick==1?3:1);
        assert d.getInt("mastery6")==(pick==0?19:0)&&d.getInt("mastery205")==(pick==0?8:0);
        assert Arrays.equals(Rebirth.proficiencies(d),pick==0?new int[]{1,4,7,2,5}:new int[5]);
        assert d.getInt("methodXp")==(pick==1?42:0)&&d.getDouble("methodFraction")==(pick==1?.25:0);
        assert Practice.xp(d,false)==xp&&Practice.xp(d,true)==martial;
        System.out.println("Rebirth "+pick+" passed: 123 -> "+xp+", 100.5 -> "+martial+", three equal entries, rerolled and confirmed");
    }
    private static void gates(){
        int[] table={0,10,100,500,1000,1500,2000,2500,3000,3500,4000,4500,5000,5500,6000,6500,7000};
        for(int i=0;i<table.length;i++)assert Dao.foundationNeed(i)==table[i];
        for(boolean physical:new boolean[]{false,true}){
            for(int i=0;i<=(physical?Realms.MARTIAL_LAST:Realms.LAST);i++){
                var r=new Realms.Pair(physical?0:i,physical?i:0);
                var d=new CompoundTag();
                int seconds=Dao.ritualSeconds(r.stage());
                assert (seconds>0)==Practice.ritual(r);
                if(seconds>0)assert seconds==Dao.TIME[Dao.realm(i)];
                int required=EntryBonuses.required(r,physical);
                String key=physical?"martialXp":"xp";
                d.putInt(key,r.need(physical));
                if(r.next(physical).isEmpty()){assert required==0&&!Practice.threshold(d,r,physical);continue;}
                assert required==table[physical?i+1:Realms.major(i+1,false)];
                d.putInt("daoEarned",required-1);assert !Practice.threshold(d,r,physical);
                d.putInt("daoEarned",required);assert Practice.threshold(d,r,physical);
                assert d.getInt("daoEarned")==required;
                d.putInt(key,r.need(physical)-1);assert !Practice.threshold(d,r,physical);
            }
        }
        var d=new CompoundTag();
        d.putIntArray("manuals",new int[]{0});d.putInt("book0",1);
        var pair=new Realms.Pair(0,0);
        Practice.gain(d,pair,true,2);
        assert d.getInt("martialXp")==1&&d.getInt("methodXp")==1&&d.getInt("daoEarned")==10;
        d.putInt("martialXp",20);Practice.gain(d,pair,true,100);
        assert d.getInt("martialXp")==20&&d.getInt("methodXp")==1&&d.getInt("daoEarned")==10;
    }
    private static void effects(){
        var d=data("heaven","battle","seed");
        assert EntryBonuses.damage(d,true,false,false,true,true,false)==10;
        assert EntryBonuses.life(d,80)==92&&EntryBonuses.life(d,Realms.IMMORTAL)==Realms.IMMORTAL;
        EntryBonuses.earn(d,10);EntryBonuses.earn(d,10);
        assert EntryBonuses.foundation(d)==38;
        d=data("dual","leak","envy");
        var both=new Realms.Pair(2,2);
        assert EntryBonuses.need(d,both,false)==113&&EntryBonuses.need(d,both,true)==135;
        assert EntryBonuses.qi(d,both)==38&&EntryBonuses.resist(d,both)==9;
        d=data("merchant","social","beauty");
        assert EntryBonuses.favor(d,false)==15&&EntryBonuses.discount(d)==10;
        for(int price:new int[]{1,2,3,8,10})for(int discount:new int[]{-10,-5,0,5,10,15}){
            int carry=0,paid=0;
            for(int i=0;i<100;i++){
                var q=EntryBonuses.quote(price,discount,carry);
                assert q.tender()>0&&q.due()>=0;
                carry=q.remainder();paid+=q.due();
            }
            assert carry==0&&paid==price*(100-discount);
        }
        assert EntryBonuses.adjustDrop(1,64,-30,0)==1;
        assert EntryBonuses.adjustDrop(10,64,10,99)==11;
        assert EntryBonuses.adjustDrop(10,64,-10,99)==9;
        assert EntryBonuses.adjustDrop(64,64,20,0)==64;
        assert EntryBonuses.adjustDrop(1,1,20,0)==1;
        d=data("friend","lost","luck");assert EntryBonuses.drops(d,true,false)==10;
        d=data("spell","brawler","swordheart");assert EntryBonuses.damage(d,false,true,false,false,false,false)==3;
        assert EntryBonuses.damage(d,true,false,true,false,true,false)==5;
        d=data("single","sleep","wisdom");
        assert EntryBonuses.need(d,both,true)==158;
        assert EntryBonuses.efficiency(d,both)==1;
        d=data("night","sleep","body");d.putBoolean("entryNight",true);
        assert EntryBonuses.efficiency(d,both)==1.2;
        d=data("sick","empty","body");d.putInt("daoEarned",12);
        assert EntryBonuses.foundation(d)==20&&EntryBonuses.life(d,80)==82;
        assert EntryBonuses.foundationRate(d)==5;
        d=data("rust","leak","oldtree");
        assert EntryBonuses.breath(d,80)==90&&EntryBonuses.breath(d,0)==0;
        assert EntryBonuses.herbs(d)==5;
        d=data("beloved","poor","bargain");
        assert EntryBonuses.discount(d)==5&&EntryBonuses.chest(d)==10;
        d=data("resonance","echoOne","koi");
        assert EntryBonuses.resonance(d)==10&&EntryBonuses.chest(d)==10;
        d=data("vampThree","vampOne","koi");
        assert EntryBonuses.vampire(d)==3;
        d=data("herbal","shy","oldtree");d.putBoolean("entryCrouch",true);
        assert EntryBonuses.herbs(d)==15&&EntryBonuses.speed(d)==1.1;
        assert EntryBonuses.favor(d,true)==10&&EntryBonuses.favor(d,false)==0;
        d=data("chest","badluck","koi");
        assert EntryBonuses.chest(d)==10&&EntryBonuses.drops(d,false,false)==0;
        d=data("star","shallow","visitor");assert EntryBonuses.drops(d,false,true)==10;
        d=data("earth","single","demonbone");assert EntryBonuses.resist(d,both)==11;
    }
}
