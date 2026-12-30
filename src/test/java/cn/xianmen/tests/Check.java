package cn.xianmen.tests;
import cn.xianmen.core.Household;
import cn.xianmen.cultivation.Dao;
import cn.xianmen.cultivation.SwordMotion;
import static cn.xianmen.cultivation.SwordMotion.*;
import cn.xianmen.cultivation.Realms;
import cn.xianmen.cultivation.Loadout.Data;
import cn.xianmen.cultivation.Loadout.Rules;
import cn.xianmen.cultivation.Lineage;
import java.util.Arrays;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import cn.xianmen.core.Household.Step;
public class Check implements Data {
    private final java.util.Map<String,Object> values=new java.util.HashMap<>();
    public int getInt(String key){return (int)values.getOrDefault(key,0);}
    public int[] getIntArray(String key){return (int[])values.getOrDefault(key,new int[0]);}
    public void putInt(String key,int value){values.put(key,value);}
    public void putIntArray(String key,int[] value){values.put(key,value);}
    public void remove(String key){values.remove(key);}
    public boolean contains(String key){return values.containsKey(key);}
    private static void loadouts(){
        for(int i=0;i<=5;i++)assert new Realms.Pair(i,0).manualLimit()==1+i;
        for(int i=6;i<=8;i++)assert new Realms.Pair(i,5).manualLimit()==7;
        for(int i=10;i<=12;i++)assert new Realms.Pair(9,i).manualLimit()==11;
        assert new Realms.Pair(28,13).manualLimit()==17;
        assert new Realms.Pair(0,13).manualLimit()==12;
        var d=new Check();
        d.putInt("stage",1);
        d.putInt("heart",1);d.putInt("art",5);
        d.putInt("book0",2);d.putInt("book4",3);d.putInt("book5",1);
        d.putInt("slot2",7);d.putInt("book7",1);d.putInt("book6",1);
        Rules.normalize(d,206);
        assert Arrays.equals(d.getIntArray("manuals"),new int[]{0,4});
        assert Rules.active(d,4)==3&&Rules.active(d,5)==0;
        assert !Rules.edit(d,80005,206)&&!Rules.edit(d,80003,206);
        assert Rules.edit(d,80004,206)&&Rules.active(d,4)==0;
        assert Rules.edit(d,80000,206);
        int[] slots=d.getIntArray("wheelSlots");
        assert slots.length==200&&slots[2]==7&&slots[0]==0;
        assert !Rules.edit(d,21000+8*256+7,206);
        assert !Rules.edit(d,21000+8,206)&&!Rules.edit(d,21000+4,206);
        assert Rules.edit(d,21000+7,206)&&d.getIntArray("wheelSlots")[2]==0;
        assert Rules.edit(d,21000,206);
        Rules.normalize(d,206);
        assert d.getIntArray("manuals").length==0&&!Rules.equippedSpell(d,7);
        assert !Rules.edit(d,20025,206)&&Rules.edit(d,20024,206);
        d.putInt("book205",1);
        assert Rules.edit(d,21000+199*256+205,206)&&Rules.equippedSpell(d,205);
        assert !Rules.edit(d,21000+200*256,206)&&!Rules.edit(d,21000+199*256+206,206);
        assert Rules.edit(d,20000,206)&&!Rules.equippedSpell(d,205);
        assert !Rules.edit(d,320,206)&&!Rules.edit(d,1001,206);
        var old=new Check();
        for(int id=6;id<=15;id++)old.putInt("book"+id,1);
        Rules.normalize(old,206);
        assert Arrays.equals(Arrays.copyOf(old.getIntArray("wheelSlots"),9),new int[]{6,7,8,9,10,11,12,13,0});
        System.out.println("Loadout migration, page bounds and manual limits passed");
    }
    private static String resource(String file) throws IOException {
        try(var stream=Check.class.getResourceAsStream("/assets/xianmen/shaders/core/"+file)){
            assert stream!=null:file;
            return new String(stream.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    private static void swordShader(){
        try{
            String config=resource("sword_impact.json");
            assert config.contains("xianmen:atlas_veil")&&config.contains("xianmen:sword_impact");
            String vertex=resource("atlas_veil.vsh"),fragment=resource("sword_impact.fsh");
            for(String field:new String[]{"vec2 tex","vec4 tint"})
                assert vertex.contains("out "+field)&&fragment.contains("in "+field);
            System.out.println("Sword impact resources, shader interface and hit/miss indices passed");
        }catch(IOException ex){throw new AssertionError(ex);}
    }
    private static void swordPath(){
        assert CHARGE==8&&RELEASE==14&&ARRIVE==17&&END==36;
        assert SwordMotion.at(20).yawSlope()>1&&SwordMotion.at(25).yawSlope()<-1;
        assert SwordMotion.at(28).depth()<-1&&SwordMotion.at(30).depth()==0;
        assert SwordMotion.at(30).yawSlope()==0&&SwordMotion.at(30).pitchSlope()==0;
        int count=0;
        float total=0;
        for(int age=0;age<=END;age++){
            assert impactIndex(age,false)==-1;
            assert impactIndex(age,true)==(age==20?0f:age==25?.5f:age==30?1f:-1f);
            if(!hit(age))continue;
            assert age==20+5*count;
            count++;
            total+=damage(7.42f,age);
        }
        assert count==3&&Math.abs(total-7.42f)<.00001;
        for(float power:new float[]{1f,7f,11.73f,1000f})
            assert Math.abs(damage(power,FIRST)+damage(power,FIRST+GAP)+damage(power,LAST)-power)<=Math.ulp(power);
        SwordMotion prev=SwordMotion.at(RELEASE);
        assert prev.blend()==0&&prev.lateral()==0&&prev.vertical()==0;
        for(int i=RELEASE*100+1;i<=END*100;i++){
            SwordMotion next=SwordMotion.at(i/100.);
            assert next.blend()>=prev.blend()&&next.blend()<=1;
            assert Math.abs(next.lateral()-prev.lateral())<.05;
            assert Math.abs(next.vertical()-prev.vertical())<.05;
            assert Math.abs(next.depth()-prev.depth())<.05;
            assert Math.abs(next.yawSlope()-prev.yawSlope())<.06;
            assert Math.abs(next.pitchSlope()-prev.pitchSlope())<.06;
            assert Math.abs(next.roll()-prev.roll())<.06;
            if(i%100==0&&hit(i/100)){
                assert next.blend()==1&&Math.abs(next.depth())<1e-7;
                assert Math.hypot(next.lateral(),next.vertical())<1e-7;
            }
            prev=next;
        }
    }
    public static void main(String[] args){
        cn.xianmen.cultivation.GlaiveChecks.run();
        cn.xianmen.cultivation.DuelChecks.run();
        cn.xianmen.cultivation.EntryChecks.run();
        swordPath();
        swordShader();
        loadouts();
        cn.xianmen.core.InkMapCheck.run();
        for(String dir:new String[]{"beast","vessel"}){
            var models=java.nio.file.Path.of("src/main/resources/assets/xianmen/dao",dir).toFile().list();
            assert models!=null && models.length==(dir.equals("beast")?132:55);
            for(String model:models){
                String texture=dir+"/"+model.replace(".json",".png");
                assert Check.class.getResource("/assets/xianmen/textures/dao/"+texture)!=null:texture;
            }
        }
        for(int i=1;i<=190;i++){
            String key=String.format(java.util.Locale.ROOT,"shufa_%03d",i);
            for(String section:new String[]{"icon","atlas"})
                assert Check.class.getResource("/assets/xianmen/textures/dao/"+section+"/"+key+".png")!=null:key;
        }
        System.out.println("190 spell icons and atlases, 132 beast and 55 vessel models and textures passed");
        for(int kind:new int[]{0,1,2,7,8,9,10,11,12,13})
            assert cn.xianmen.sect.WayboardPolicy.functional(kind):"Missing management sign for "+kind;
        for(int kind:new int[]{3,4,5,6,-1,14})
            assert !cn.xianmen.sect.WayboardPolicy.functional(kind):"Unexpected management sign for "+kind;
        System.out.println("Wayboards: 10 functional types, 4 test structures and unknown IDs excluded");
        var h=new Household();
        for(String invalid:new String[]{"", "  ","天地玄黄宇宙洪荒日月盈昃辰","§a山门","|","一\n二","···"})
            assert !h.accept(invalid);
        assert !h.advance(Step.TILL);
        assert h.accept("  听松门  ") && h.name().equals("听松门");
        assert !h.accept("改名");
        assert !h.advance(Step.GROW);
        for(Step step:new Step[]{Step.TILL,Step.SOW,Step.GROW,Step.STORE}){
            assert h.advance(step);
            assert !h.advance(step);
        }
        assert !h.advance(Step.COMPLETE);
        assert new Household().accept("天地玄黄宇宙洪荒日月盈昃");
        checkPaths();
        int[] start={10,10,10,10,10};
        assert Dao.roots(224).equals("风冰雷灵根");
        for(int r=5;r<=8;r++)assert Dao.lightning(r,3600)==0 && Dao.nextStrike(r,0)>0;
        int[] initiation={6,3,5,2,4};
        assert Dao.validDraw(0,initiation)&&!Dao.validDraw(1,initiation);
        assert !Dao.validDraw(1,new int[0]);
        assert !Dao.validDraw(1,new int[]{-1,11,10,10,10});
        assert !Dao.validDraw(1,new int[]{Integer.MAX_VALUE,Integer.MAX_VALUE,42,0,0});
        var first=Dao.ascend(start,0,initiation);
        assert Arrays.equals(first,new int[]{30,27,29,26,28});
        assert Arrays.equals(Dao.ascend(first,1,new int[]{8,7,10,9,6}),new int[]{76,69,76,69,70});
        assert Dao.stats(0,start).hp()==20 && Dao.stats(0,start).mana()==0;
        assert Dao.stats(1,first).mana()==580 && Dao.stats(1,first).attack()==4;
        assert Dao.equippedStats(1,first,28).mana()==696;
        assert Dao.equippedStats(0,start,28).mana()==0;
        assert Dao.equippedStats(0,start,27).hp()==23;
        assert Dao.equippedStats(1,first,27).mana()==580;
        assert Dao.equippedStats(1,first,0).equals(Dao.stats(1,first));
        assert Dao.stats(1,new int[]{10,100,20,20,110}).spell()==1.9;
        assert Dao.stats(1,new int[]{10,100,20,20,110}).dodge()==.15;
        assert Dao.retained(1800)==1620;
        assert Lineage.Body.values().length==10;
        assert Lineage.rank(0)==1 && Lineage.rank(49)==1 && Lineage.rank(50)==2;
        assert Lineage.rank(400)==9 && Lineage.rank(Integer.MAX_VALUE)==9;
        var stats=new Dao.Stats(99,1,1000,100,1000,1,.1);
        for(var body:Lineage.Body.values()){
            var previous=stats;
            for(int grade=0;grade<5;grade++){
                var traits=new Lineage(body.ordinal(),grade,0,false,1,9);
                var next=traits.boost(stats);
                assert next.hp()>=previous.hp() && next.mana()>=previous.mana();
                assert next.regen()>=previous.regen() && next.attack()>=previous.attack() && next.speed()>=previous.speed();
                assert !next.equals(previous) && traits.detail(3).contains(Lineage.GRADES[grade]);
                assert traits.detail(1).startsWith("一品") && traits.detail(2).startsWith("九品");
                previous=next;
            }
        }
        for(int bit=1;bit<=128;bit<<=1){
            var single=new Lineage(0,0,bit,false,1,1);
            assert single.detail(4).contains("10.0%");
            assert !single.boost(stats).equals(new Lineage(0,0,0,false,1,1).boost(stats));
        }
        assert new Lineage(0,0,31,true,1,1).detail(4).contains("2.0%");
        System.out.println("10 physiques x 5 tiers, craft ranks and elemental bonuses passed");
        var rng=new java.util.Random(537);
        for(int test=0;test<100;test++){
            int[] base=start;
            for(int r=0;r<9;r++){
                base=Dao.ascend(base,r,Dao.roll(r,rng::nextInt));
                assert Arrays.stream(base).sum()==new int[]{140,360,880,2080,4800,10880,24320,53760,117760}[r];
                assert Arrays.stream(Dao.effective(base,63)).sum()==Arrays.stream(base).sum()+18;
                int count=0;
                for(int t=0;t<3600;t++)if(Dao.nextStrike(r,t)==1)count++;
                assert count==new int[]{0,0,3,6,9,10,12,14,18}[r];
            }
        }
        System.out.println("Legacy gear and rituals, 900 rolls, stats, gear and lightning schedules passed");
    }

    private static void checkPaths(){
        assert Dao.LAST==28&&Realms.MARTIAL_LAST==13;
        assert Realms.magic(1).name().equals("铜皮境")&&Realms.magic(5).name().equals("筑庐境");
        assert Realms.magic(6).name().equals("洞府境初入")&&Realms.magic(28).name().equals("十六境");
        assert Realms.display(0,false).equals("凡人")&&Realms.display(0,true).equals("未入门");
        assert Dao.stage(-1).equals("凡人")&&Dao.stage(0).equals("凡人");
        assert Dao.stage(3).equals("第3境·柳筋境");
        assert Dao.stage(6).equals("第6境·洞府境初入")&&Dao.stage(8).equals("第6境·洞府境圆满");
        assert Dao.stage(Dao.LAST+1).equals("第16境·十六境");
        for(int i=1;i<=Dao.LAST;i++)assert Dao.stage(i).equals(new Realms.Pair(i-1,0).next(false));
        assert new Realms.Pair(7,11).next(false).equals("第6境·洞府境圆满");
        assert new Realms.Pair(7,11).next(true).equals("第10境·止境·神到");
        assert Realms.display(28,false).equals("第16境·十六境");
        var base=new Realms.Pair(0,0);
        assert base.life()==80&&base.magic().cap()==0&&base.body().cap()==0;
        assert base.body().power()==1&&base.spell()==0&&base.resist()==0;
        assert base.need(false)==10&&base.need(true)==10&&base.efficiency(false)==.5;
        assert Realms.magic(20).life()==250&&Realms.body(10).life()==300;
        assert Realms.magic(25).life()==2277&&Realms.magic(28).cap()==100000000;
        assert Realms.body(13).need()==600000&&Realms.body(13).efficiency()==500;
        assert Realms.magic(24).power()==50&&Realms.magic(28).power()==31250;
        for(int i=0;i<=Dao.LAST;i++)for(int j=0;j<=Realms.MARTIAL_LAST;j++){
            var r=new Realms.Pair(i,j);
            boolean both=i>0&&j>0;
            assert r.need(false)==Dao.NEED[i]*(both?5:1);
            assert r.need(true)==r.body().need()*(both?5:1);
            assert r.efficiency(false)==r.magic().efficiency()*(both?.5:1);
            assert r.efficiency(true)==r.body().efficiency()*(both?.5:1);
            assert r.resist()==(j==0?r.magic().resist():r.body().resist());
            assert r.spell()==(i==0&&j>0?1:r.magic().power());
            assert r.life()==(i>=26||j==13?Realms.IMMORTAL:r.magic().life()+r.body().life()-80);
            assert r.next(false).isEmpty()==(i==28)&&r.next(true).isEmpty()==(j==13);
            assert (r.natural()==0)==(i<6)&&(r.borrowed()>0)==(i>0&&i<6);
            assert r.body().breathTicks()==(j==0||j>=8?0:110-10*j);
            assert (r.body().regen()>0)==(j>=8);
            for(boolean physical:new boolean[]{false,true}){
                int need=r.need(physical);double rate=r.efficiency(physical);
                int count=Realms.units(need,rate);
                assert Realms.advance(0,need,rate,count)==need;
                assert Realms.advance(0,need,rate,count-1)<need;
            }
        }
        for(int i=0;i<=41;i++){
            int level=Realms.legacy(i);
            assert Dao.realm(level)==(i==0?0:i<=9?1:2+(i-10)/4);
            assert i==0||level>=Realms.legacy(i-1);
        }
        assert Realms.legacy(41)==28&&Realms.legacy(0)==0;
        // Scripture translates SpellPort's 1..9 tier gates exactly once.
        int[] gates={1,6,9,12,15,18,21,23,25};
        for(int tier=1;tier<=gates.length;tier++){
            int old=tier==1?1:10+(tier-2)*4;
            assert Realms.legacy(old)==gates[tier-1]&&gates[tier-1]<=Dao.LAST;
        }
        // At the fifth stage, full XP can coexist with less than 80% mana.
        int cap=Realms.magic(5).cap();
        assert Realms.refillUnits(cap,63.25,15.5)==22;
        assert Realms.refillUnits(cap,63.25,36.75)==0;
        assert Realms.refillUnits(cap,90,15)==0;
        assert Realms.refillUnits(cap,cap,0)==0&&Realms.refillUnits(0,0,0)==0;
        assert Realms.refillUnits(20,18.9,.1)==1;
        assert Realms.refillUnits(20,19.999999,0)==1;
        assert Realms.refillUnits(Realms.magic(Realms.LAST).cap(),0,0)==100000000;
        assert Realms.quoteUnits(110001,1,Realms.refillUnits(cap,75,25))==null;
        assert Realms.quoteUnits(110001,1,Realms.refillUnits(cap,75,4.5))
                .equals(new Realms.Payment(1,1,21,79));
        assert Realms.quoteUnits(100005,5,Realms.refillUnits(cap,75,0))
                .equals(new Realms.Payment(0,5,5,0));
        assert Realms.quoteUnits(130002,2,Realms.refillUnits(cap,99.5,0))
                .equals(new Realms.Payment(3,1,1,9999));
        assert Realms.advance(38,50,1.2,10)==50;
        assert Realms.advance(39,50,1.2,10)==50;
        double xp=0;
        for(int i=0;i<10;i++)xp=Realms.advance(xp,50,1.1,1);
        assert xp==11&&Realms.units(3.3,1.1)==3&&Realms.units(0,1.1)==0;
        for(int code:new int[]{-1,Integer.MIN_VALUE,1,100,111,99999,100000,110000,120000,130000,140001,Integer.MAX_VALUE})
            assert !Realms.payment(code);
        assert Realms.quote(100001,0,1,1)==null;
        assert Realms.quote(100001,1,0,1)==null;
        assert Realms.quote(100000,1,1,1)==null;
        assert Realms.quote(100025,25,10,.5).equals(new Realms.Payment(0,20,20,0));
        assert Realms.quote(130001,1,12,1.2).equals(new Realms.Payment(3,1,10,9990));
        for(int k=0;k<4;k++){
            assert Realms.value(k)==new int[]{1,100,1000,10000}[k];
            assert Realms.payment(100001+k*10000)&&Realms.payment(109999+k*10000);
            for(int spent=1;spent<=Realms.value(k);spent++){
                var bill=Realms.quote(100001+k*10000,1,spent,1);
                assert bill.debit()==1&&bill.kind()==k&&bill.used()==spent;
                var change=Realms.change(bill.refund());
                int total=spent;
                for(int j=0;j<4;j++)total+=change[j]*Realms.value(j);
                assert total==Realms.value(k);
            }
        }
        System.out.println("406 path combinations, 42 legacy levels, 11101 change amounts and fractional XP passed");
    }
}

