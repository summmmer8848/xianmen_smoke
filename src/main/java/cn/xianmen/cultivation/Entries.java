package cn.xianmen.cultivation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.nbt.CompoundTag;

/** Shared by the server, the two choice screens and J. Saves contain stable IDs, never table indices. */
public final class Entries {
    private Entries() {}
    static final int GREEN=1, BLUE=2, PURPLE=3, GOLD=4, RED=5;
    // Keep the three legacy save keys. Their order has no gameplay meaning.
    static final String[] SLOTS={"entryMain","entrySub","entryPermanent"};
    private static final int[] COLORS={0,0xff84dfac,0xff78caff,0xffd5a0ff,0xffffd46f,0xffff7663};
    private static final int[] INK={0,0xff246746,0xff20588a,0xff764392,0xff91580d,0xffae2821};
    record Entry(String id,String name,int grade,String effect,int base,int gain,int life) {
        String quality(){return " 绿蓝紫金红".substring(grade,grade+1)+"色";}
        int color(){return COLORS[grade];}
        int ink(){return INK[grade];}
        String detail(){
            String s=effect;
            if(base!=0)s+=" · 大道之基 "+(base>0?"+":"")+base;
            if(gain!=0)s+=" · 道基获取 "+(gain>0?"+":"")+gain+"%";
            return s;
        }
    }
    private static final Map<String,Entry> ENTRIES=new LinkedHashMap<>();
    private static void add(String id,String name,int grade,String text,int base,int gain,int life){
        Entry e=new Entry(id,name,grade,text,base,gain,life);
        if(ENTRIES.putIfAbsent(id,e)!=null)throw new IllegalStateException(id);
    }
    static {
        add("seed","山门道种",PURPLE,"最终伤害 +3%，修炼速度 +5%，门人好感 +10",10,5,0);
        add("body","先天道体",PURPLE,"寿元 +5，修炼速度 +5%，肉身减伤 +1%，门人好感 +10",10,5,5);
        add("martial","武胆先天",PURPLE,"近战伤害 +5%，肉身减伤 +1%，修炼速度 +5%",10,5,0);
        add("envy","天妒之资",BLUE,"修炼速度 +10%，突破所需修为 -5%，寿元 -5，肉身减伤 -1%",0,10,-5);
        add("beauty","倾城之貌",PURPLE,"门人好感 +15，交易折扣 10%",0,0,0);
        add("luck","福缘深厚",BLUE,"击杀掉落 +10%，门人好感 +5，寿元 +2",0,5,2);
        add("swordheart","剑心通明",BLUE,"剑类伤害 +5%，运转庚金剑诀时修炼速度 +5%",0,10,0);
        add("redheart","赤子之心",GOLD,"修炼速度 +5%，寿元 +5",5,0,5);
        add("daochild","道子先天",GOLD,"术法伤害 +5%，灵气上限 +5%，门人好感 +10",10,5,0);

        add("friend","动物之友",GREEN,"动物不主动攻击，动物掉落 +10%",0,0,0);
        add("kind","人美心善",GREEN,"门人好感 +10，交易折扣 10%",0,0,0);
        add("merchant","商道通达",BLUE,"交易折扣 10%",0,0,0);
        add("ironhead","铁头娃",GREEN,"摔落与撞墙伤害 -10%",0,0,0);
        add("night","夜猫子",BLUE,"夜间视野增强，夜间修炼速度 +10%",0,0,0);
        add("dawn","早起鸟",GREEN,"白天修炼速度 +10%，清晨回复 2 点寿元",0,0,0);
        add("antidote","丹毒不侵",BLUE,"丹毒积累 -30%，丹毒对修炼的影响减半",0,0,0);
        add("chest","福星高照",PURPLE,"宝箱额外掉落 +20%",0,0,0);
        add("root","灵根亲和",BLUE,"灵气上限 +5%，回灵 +10%",0,5,0);
        add("warrior","武夫筋骨",BLUE,"真气上限 +5%，换气时间 -0.5 秒",0,5,0);
        add("dual","双修奇才",PURPLE,"双修时突破所需修为 -10%，修炼速度 +10%",0,10,0);
        add("longevity","寿元绵长",BLUE,"寿元 +5",5,0,5);
        add("bone","铜皮铁骨",BLUE,"肉身减伤 +2%",0,0,0);
        add("spell","术法奇才",BLUE,"术法伤害 +8%，灵气消耗 +5%",0,5,0);
        add("brawler","近战莽夫",GREEN,"近战伤害 +5%，术法伤害 -5%",0,5,0);
        add("immortal","不死小强",PURPLE,"本世首次受到致命伤时保留 1 点寿元，冷却 10 分钟",5,0,0);
        add("fragment","记忆碎片",BLUE,"下次重生时保留前世陨落位置，悬停词条查看",0,5,0);
        add("battle","残躯战意",BLUE,"寿元不足三成时受击，最终伤害 +5% 持续 10 秒，冷却 60 秒",0,5,0);
        add("blood","血灵秘法",BLUE,"术法伤害 +5%，缺灵气时消耗双倍寿元补足，冷却 30 秒",0,0,0);
        add("resonance","四象共鸣",PURPLE,"术法命中有 10% 概率追加三成伤害，冷却 20 秒",0,5,0);
        add("flower","青帝遗录",PURPLE,"濒死时回春，恢复三成寿元，冷却 30 分钟",10,0,0);
        add("swordspirit","红尘剑魂",BLUE,"命中百次后下一次术法唤出剑影，10 秒内术法额外伤害 +10%",0,10,0);
        add("goldbody","金身道胎",GOLD,"寿元 +8，肉身减伤 +3%，最终伤害 +6%",10,0,8);

        add("clever","机灵鬼",GREEN,"修炼速度 +3%",0,3,0);
        add("fat","心宽体胖",GREEN,"寿元 +2",2,0,2);
        add("vital","气血充盈",GREEN,"真气上限 +3%",0,3,0);
        add("seedlife","寿元之种",GREEN,"寿元 +2",2,0,2);
        add("seedmana","灵气之种",GREEN,"灵气上限 +3%",0,3,0);
        add("martialintro","武法入门",GREEN,"近战攻击冷却 -5%",0,3,0);
        add("spellintro","灵法入门",GREEN,"远程术法的指向距离 +5%",0,3,0);
        add("shadow","阴暗扭曲",GREEN,"夜间潜行移动速度 +20%，门人好感 -10",0,0,0);
        add("social","社牛",GREEN,"门人好感 +10，交易折扣 5%",0,0,0);
        add("lost","路痴",GREEN,"探索击杀掉落 +5%",0,0,0);
        add("slip","手滑",GREEN,"近战有 5% 概率额外损耗武器，采集掉落 +10%",0,0,0);
        add("lonely","天煞孤星",GREEN,"门人好感 -20，独战近战伤害 +5%，击杀掉落 +3%",0,0,0);
        add("badluck","霉运当头",GREEN,"击杀掉落 -10%，下世首抽有一项择优",0,-5,0);
        add("weak","肉身孱弱",GREEN,"肉身减伤 -1%，术法伤害 +5%",0,-5,0);
        add("closed","灵窍闭塞",BLUE,"灵气上限 -5%，突破所需修为 -3%",0,-5,0);
        add("leak","真气外泄",BLUE,"真气上限 -5%，换气时间 +0.5 秒，近战伤害 +3%",0,-5,0);
        add("stagnant","经脉滞涩",GREEN,"修炼速度 -5%，肉身减伤 +1%",0,-5,0);
        add("whisper","心魔低语",BLUE,"夜间修炼速度 -10%，术法伤害 +5%",0,-5,0);
        add("sick","体弱多病",GREEN,"寿元 -3，丹药疗效 +10%",-2,0,-3);
        add("empty","血气虚浮",BLUE,"寿元 -3，术法伤害 +5%",-2,0,-3);
        add("fog","悟性蒙尘",BLUE,"修炼速度 -8%，突破所需修为 -5%",0,-10,0);
        add("foundation","道基虚浮",BLUE,"突破所需修为 -5%",0,-10,0);
        add("star","灾星入命",PURPLE,"对掠夺者伤害 +5%、掉落 +10%，自身受击伤害 +3%",0,-10,0);
        add("nightmare","夜路惊魂",GREEN,"夜间移动速度 +5%",0,0,0);
        add("heaven","逆天改命",RED,"寿元 +12，最终伤害 +10%",15,15,12);

        add("foes","四面树敌",GREEN,"最终伤害 +5%，门人好感 -20",0,5,0);
        add("bargain","市侩精明",GREEN,"交易折扣 10%",0,0,0);
        add("koi","锦鲤福缘",PURPLE,"击杀掉落 +10%，宝箱掉落 +10%",0,5,0);
        add("arsenal","兵械通明",GREEN,"近战伤害 +3%，近战命中有 10% 概率修复 1 点武器耐久",0,0,0);
        add("disciple","三清道童",BLUE,"修炼速度 +8%，寿元 +3，门人好感 +10",5,5,3);
        add("thunder","风雷道胎",BLUE,"术法伤害 +5%，回灵 +5%",0,5,0);
        add("earth","土木道胎",GREEN,"寿元 +3，肉身减伤 +1%，灵气上限 +3%",5,0,3);
        add("demonbone","魔胎武骨",BLUE,"近战伤害 +5%，肉身减伤 +1%，门人好感 -10",0,5,0);
        add("oldtree","古树灵躯",BLUE,"寿元 +5，肉身减伤 +1%，采药额外 +5%",5,0,5);
        add("wisdom","慧心明性",BLUE,"修炼速度 +10%，突破所需修为 -5%",0,10,0);
        add("visitor","异世来客",GREEN,"击杀掉落 +5%，修炼速度 +5%，门人好感 +5",0,5,0);

        add("beloved","人见人爱",BLUE,"门人好感 +15，交易折扣 15%",0,0,0);
        add("herbal","药香满身",GREEN,"采药额外 +15%，灵植师好感 +10",0,0,0);
        add("smith","铁匠之眼",GREEN,"炼器炉主材有 20% 概率节省 1 件，近战命中有 10% 概率修复 1 点武器耐久",0,0,0);
        add("trader","商贾之心",GREEN,"交易折扣 10%，门人好感 +5",0,0,0);
        add("scholar","书香门第",GREEN,"读书成功有 5% 概率保留原书，门人好感 +10",0,0,0);
        add("wander","江湖气",GREEN,"近战伤害 +3%，门人好感 +10",0,0,0);
        add("drain","血魇大法",BLUE,"攻击敌对生物后 5 秒内汲取附近敌人的伤势，每秒最多回复 1 点寿元",0,0,0);
        add("unity","归一诀",BLUE,"受击 20 次后获得 10% 减伤，持续 5 秒，冷却 60 秒",0,5,0);
        add("insight","通天之眼",GOLD,"与其他玩家交手后，有 5% 概率领悟一门低阶招式，冷却 180 个游戏日",0,5,0);
        add("swift","脚底抹油",GREEN,"寿元不足三成时受击，疾行 5 秒并摆脱附近追击，冷却 60 秒",0,0,0);
        add("hunter","猎灵",BLUE,"击杀敌对生物有 5% 概率掉落灵魄，拾取恢复 2% 灵气并减少术法冷却 1 秒",0,5,0);
        add("bladeOne","剑灵入门",BLUE,"术法伤害 +3%，命中触发飞剑追击，冷却 5 秒",0,5,0);
        add("bladeTwo","剑灵精通",GOLD,"术法伤害 +5%，命中触发飞剑追击并回灵 0.5%，冷却 5 秒",0,5,0);
        add("echoOne","共鸣入门",GREEN,"术法命中有 5% 概率追加 20% 伤害，冷却 20 秒",0,5,0);
        add("echoTwo","共鸣进阶",BLUE,"术法命中有 8% 概率追加 20% 伤害，冷却 20 秒",0,5,0);
        add("echoThree","共鸣精通",PURPLE,"术法命中有 10% 概率追加 20% 伤害，冷却 20 秒",0,5,0);
        add("vampOne","血魔入门",BLUE,"对敌对生物造成的伤害有 1% 转为寿元，每秒最多 1 点",0,5,0);
        add("vampTwo","血魔进阶",PURPLE,"对敌对生物造成的伤害有 2% 转为寿元，每秒最多 1 点",0,5,0);
        add("vampThree","血魔精通",RED,"对敌对生物造成的伤害有 3% 转为寿元，每秒最多 1 点",0,5,0);
        add("spar","切磋之交",GREEN,"战胜其他玩家后，本世门人好感 +15",0,3,0);

        add("shy","社恐",GREEN,"潜行移速 +10%，交易价格 +5%",0,0,0);
        add("omen","事件体质",BLUE,"击杀掉落 +10%，好感 +10，修炼速度 +10%，受击伤害 +3%",0,10,0);
        add("hot","菊花烫",GREEN,"移动速度 +5%，从背后受到的伤害 +5%",0,3,0);
        add("single","双修苦手",GREEN,"双修时突破所需修为 +10%、修炼速度 -10%，单修时修炼速度 +3%",0,-10,0);
        add("poor","破财命",GREEN,"交易价格 +10%，灵钱掉落 -10%，宝箱掉落 +10%",0,-5,0);
        add("pot","药罐子",GREEN,"丹毒积累 +20%，采药额外 +10%",0,0,0);
        add("disaster","招灾体",BLUE,"受击时有 10% 概率反击，宝箱掉落 +10%，自身受击伤害 +3%",0,-5,0);
        add("lone","孤辰命",GREEN,"门人好感 -15，独战近战伤害 +3%",0,0,0);
        add("rumor","口舌是非",GREEN,"门人好感 -10，死亡后保留位置线索",0,0,0);
        add("anger","易怒",GREEN,"近战伤害 +3%，受击后 5 秒移速 +5%、肉身减伤 -2%",0,0,0);
        add("timid","胆怯",GREEN,"被怪物锁定时有 10% 概率获得 3 秒疾行，冷却 30 秒",0,0,0);
        add("sleep","贪睡",GREEN,"白天修炼速度 -5%，夜间修炼速度 +10%",0,0,0);
        add("hollow","丹田漏气",BLUE,"回灵 -10%，灵气上限 +3%",0,-5,0);
        add("rust","武骨锈蚀",BLUE,"换气时间 +0.5 秒，肉身减伤 +1%",0,-5,0);
        add("shallow","福缘浅薄",GREEN,"宝箱掉落 -10%，击杀掉落 +5%",0,-5,0);
        add("cold","人缘淡薄",GREEN,"门人好感 -10，潜行移速 +10%",0,0,0);
        add("recoil","气运反噬",BLUE,"击杀掉落 +5%，宝箱掉落 +10%，稀有战利品掉落 -10%",0,-5,0);
        add("notoriety","市井恶名",GREEN,"门人好感 -10，对掠夺者的击杀掉落 +10%",0,0,0);
    }
    static Entry get(String id){return ENTRIES.get(id);}
    static boolean has(CompoundTag d,String id){
        return id.equals(d.getString("entryMain"))||id.equals(d.getString("entrySub"))||id.equals(d.getString("entryPermanent"));
    }
    static boolean pending(CompoundTag d){return d.getBoolean("entryPending")||d.getBoolean("rebirthPending");}
    static int count(CompoundTag d){return SLOTS.length;}
    static Entry option(CompoundTag d,int i){return get(d.getString("entryOption"+i));}
    private static boolean allowed(CompoundTag d,Entry e){
        for(int j=0;j<SLOTS.length;j++){
            Entry other=option(d,j);
            if(other!=null&&(other==e||conflict(e.id,other.id)))return false;
        }
        return true;
    }
    static boolean valid(CompoundTag d){
        for(int i=0;i<SLOTS.length;i++){
            Entry e=option(d,i);
            if(e==null)return false;
            for(int j=0;j<i;j++){
                Entry other=option(d,j);
                if(e==other||conflict(e.id,other.id))return false;
            }
        }
        return true;
    }
    private static void draw(CompoundTag d,IntUnaryOperator random,int locked){
        var pool=new ArrayList<>(ENTRIES.values());
        for(int i=0;i<SLOTS.length;i++){
            if(d.getBoolean("entryPending"))pool.remove(option(d,i));
            if(i!=locked)d.remove("entryOption"+i);
        }
        d.remove("entryOption3");d.remove("entryExtra");
        for(int i=0;i<SLOTS.length;i++){
            if(i==locked)continue;
            pool.removeIf(e->!allowed(d,e));
            Entry e=pool.remove(random.applyAsInt(pool.size()));
            if(i==0&&!d.getBoolean("entryPending")&&d.getBoolean("entryExtraSub")){
                Entry alt=pool.get(random.applyAsInt(pool.size()));
                if(alt.grade>e.grade)e=alt;
            }
            d.putString("entryOption"+i,e.id);
        }
        d.putBoolean("entryPending",true);
        d.putInt("entryLock",locked+1);
        advance(d);
    }
    static void advance(CompoundTag d){d.putInt("entryRevision",d.getInt("entryRevision")+1);}
    static void begin(CompoundTag d,IntUnaryOperator random){
        if(d.getBoolean("rebirthPending")||d.getBoolean("active"))return;
        if(d.getBoolean("entryPending")){
            if(!valid(d))draw(d,random,-1);
        }else if(get(d.getString("entryMain"))==null){
            d.putInt("entryRandomLeft",1);
            draw(d,random,-1);
        }
    }
    static boolean conflict(String a,String b){
        return a.equals("night")&&b.equals("dawn")||a.equals("dawn")&&b.equals("night")
            ||a.equals("dual")&&b.equals("single")||a.equals("single")&&b.equals("dual")
            ||a.startsWith("echo")&&b.startsWith("echo")
            ||a.startsWith("vamp")&&b.startsWith("vamp")
            ||a.startsWith("blade")&&b.startsWith("blade");
    }
    static boolean choose(CompoundTag d,int code,int revision,IntUnaryOperator random){
        if(!d.getBoolean("entryPending")||d.getBoolean("rebirthPending")||revision!=d.getInt("entryRevision"))return false;
        if(!valid(d))return false;
        if(code>=Channel.REROLL&&code<=Channel.REROLL+SLOTS.length){
            if(d.getInt("entryRandomLeft")<=0)return false;
            d.putInt("entryRandomLeft",0);
            draw(d,random,code-Channel.REROLL-1);
            return true;
        }
        if(code!=Channel.CHOOSE)return false;
        for(int j=0;j<SLOTS.length;j++)d.putString(SLOTS[j],option(d,j).id);
        d.remove("entryLock");
        for(int j=0;j<4;j++)d.remove("entryOption"+j);
        d.remove("entryExtra");d.remove("entryExtraSub");d.remove("entryPending");d.remove("entryRandomLeft");
        advance(d);
        return true;
    }
}
