package cn.xianmen.cultivation;

import java.util.Locale;

/** Shared by the authoritative stat calculation and both character sheets. */
public record Lineage(int body,int grade,int roots,boolean demonic,int alchemy,int forging) {
    public static final String[] GRADES={"下品","中品","上品","极品","仙品"};
    private static final int[] PERCENT={4,8,12,18,26};
    private static final String[] STATS={"生命上限","灵力上限","每秒回灵","移速","攻击"};
    private static final int[] ELEMENT={4,0,2,1,0,3,1,4};
    public enum Body {
        JADE("琉璃玉骨",0,1), SEA("沧海灵体",1,2), SPRING("长生木体",2,0),
        CLOUD("流云道体",3,2), TIGER("白虎战体",4,0), LOTUS("净莲灵体",0,2),
        MOON("太阴玄体",1,3), SUN("赤阳真体",4,1), WIND("御风仙骨",3,4), STAR("星河道胎",2,1);
        public final String name;
        final int main,second;
        Body(String n,int main,int second){name=n;this.main=main;this.second=second;}
    }
    private static final Body[] TYPES=Body.values();
    public Lineage {
        body=Math.clamp(body,0,TYPES.length-1);grade=Math.clamp(grade,0,4);roots&=255;
        alchemy=Math.clamp(alchemy,1,9);forging=Math.clamp(forging,1,9);
    }
    public static int rank(int xp){return 1+Math.clamp(xp/50,0,8);}
    public static Lineage player(net.minecraft.nbt.CompoundTag d){
        return new Lineage(d.getInt("body"),d.getInt("grade"),d.getInt("root"),d.getBoolean("demonic"),
                rank(d.getInt("pillXp")),rank(d.getInt("forgeXp")));
    }
    public String path(){return demonic?"魔道":"正道";}
    public String detail(int field){
        var type=TYPES[body];int pct=PERCENT[grade];
        return switch(field){
            case 0 -> path()+(demonic?"  ·  逆行问心":"  ·  守心济世");
            case 1,2 -> "一二三四五六七八九".charAt((field==1?alchemy:forging)-1)+"品"+(field==1?"炼丹师":"炼器师")+"  ·  最高九品";
            case 3 -> GRADES[grade]+" · "+type.name+"\n"+STATS[type.main]+" +"+pct+"%  "+STATS[type.second]+" +"+pct/2+"%";
            default -> {
                if(roots==0)yield "灵根未测 · 前往大殿测灵碑";
                StringBuilder b=new StringBuilder(Dao.roots(roots));
                for(int j=0;j<ELEMENT.length;j++)if((roots&(1<<j))!=0)
                    b.append("\n").append(Dao.ROOTS[j]).append(" · ").append(STATS[ELEMENT[j]])
                        .append(String.format(Locale.ROOT," +%.1f%%",10.0/Integer.bitCount(roots)));
                yield b.toString();
            }
        };
    }
    public Dao.Stats boost(Dao.Stats s){
        var type=TYPES[body];double[] bonus={1,1,1,1,1};
        bonus[type.main]+=PERCENT[grade]/100.;bonus[type.second]+=PERCENT[grade]/200.;
        for(int j=0;j<ELEMENT.length;j++)if((roots&(1<<j))!=0)bonus[ELEMENT[j]]+=.10/Integer.bitCount(roots);
        return new Dao.Stats((1+s.attack())*bonus[4]-1,s.spell(),(int)Math.round(s.mana()*bonus[1]),
            s.regen()*bonus[2],(int)Math.round(s.hp()*bonus[0]),s.speed()*bonus[3],s.dodge());
    }
}
