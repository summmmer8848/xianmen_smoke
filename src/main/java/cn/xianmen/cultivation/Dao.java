package cn.xianmen.cultivation;

import java.util.*;
import java.util.function.IntUnaryOperator;

public final class Dao {
    private Dao(){}
    public static final String[] AXES={"力","法","神","体","速"};
    public static final String[] ROOTS={"金","木","水","火","土","风","冰","雷"};
    public static String roots(int mask){
        if(mask<=0)return "灵根未测";
        StringBuilder b=new StringBuilder();
        for(int j=0;j<ROOTS.length;j++)if((mask&(1<<j))!=0)b.append(ROOTS[j]);
        return b+"灵根";
    }
    public static final String[] REALMS={"凡人","铜皮","洞府","观海","龙门","金丹","元婴","玉璞","仙人","飞升"};
    static final int[] OLD_NEED={0,200,400,600,800,1000,1200,1400,1600,1800,
        4000,6000,8000,12000,12000,18000,24000,36000,32000,48000,64000,96000,
        80000,120000,160000,240000,
        160000,240000,320000,480000,320000,480000,640000,960000,
        640000,960000,1280000,1920000,1280000,1920000,2560000,3840000};
    public static final int LAST=Realms.LAST;
    private static final int[] FOUNDATION={0,10,100,500,1000,1500,2000,2500,3000,3500,4000,4500,5000,5500,6000,6500,7000};
    public static int foundationNeed(int rank){
        return FOUNDATION[Math.clamp(rank,0,FOUNDATION.length-1)];
    }
    public static final int[] NEED=java.util.stream.IntStream.rangeClosed(0,LAST)
            .map(i->Realms.magic(i).need()).toArray();
    static final int[] TIME={10,30,60,90,120,135,150,165,180}, COST={0,80,200,500,1000,3000,6000,12000,24000};
    static final int[] GAP={0,0,15,12,10,10,10,9,8}, HITS={0,0,3,6,9,10,12,14,18}, PCT={0,0,20,12,9,8,7,6,5};
    static final String[] RITUAL={"引气","凝道基","三魂结丹","化婴","悟道","炼神返虚","身魂合一","九霄天劫","圆满归真"};
    public static int realm(int i){return Realms.band(i);}
    public static boolean major(int i){return i<LAST && realm(i)!=realm(i+1);}
    static int ritualSeconds(int stage){
        return stage>0&&major(stage)?TIME[realm(stage)]:0;
    }
    public static String stage(int i){return Realms.display(Math.clamp(i,0,LAST),false);}
    public static int pool(int fromRealm){return 20<<fromRealm;}
    public static int[] roll(int fromRealm,IntUnaryOperator random){
        int[] r=new int[5];
        for(int i=0;i<pool(fromRealm);i++)r[random.applyAsInt(5)]++;
        return r;
    }
    public static boolean validDraw(int fromRealm,int[] draw){
        return draw.length==5 && Arrays.stream(draw).allMatch(n->n>=0)
            && Arrays.stream(draw).asLongStream().sum()==pool(fromRealm);
    }
    public static int[] ascend(int[] base,int fromRealm,int[] r){
        if(!validDraw(fromRealm,r))throw new IllegalArgumentException();
        int[] v=new int[5];
        for(int i=0;i<5;i++){
            if(r[i]<0||base[i]<0)throw new IllegalArgumentException();
            v[i]=2*base[i]+(4<<fromRealm)+r[i];
        }
        return v;
    }
    public record Stats(double attack,double spell,int mana,double regen,int hp,double speed,double dodge){}
    public static Stats stats(int stage,int[] v){
        double s=Math.max(0,v[4]-10), a=s/(s+100);
        int n=stage==0?0:v[2];
        return new Stats(.2*Math.max(0,v[0]-10),1+.01*Math.max(0,v[1]-10),
            20*n,.1*n,Math.min(1024,2*v[3]),1+.5*a,.3*a);
    }
    public static Stats equippedStats(int stage,int[] axes,int charm){
        Stats s=stats(stage,axes);
        return new Stats(s.attack,s.spell,charm==28?s.mana*120/100:s.mana,s.regen,
            charm==27?(int)Math.round(s.hp*1.15):s.hp,s.speed,s.dodge);
    }
    public static int lightning(int realm,int tick){
        return GAP[realm]==0?0:Math.max(0,HITS[realm]-tick/(GAP[realm]*20));
    }
    public static int nextStrike(int realm,int tick){
        if(lightning(realm,tick)==0)return -1;
        int interval=GAP[realm]*20;
        return interval-tick%interval;
    }
    public static int retained(int xp){return (int)(xp*9L/10);}
    public static final int[] BONUS={0,1,2,3,4,2};
    public static int[] effective(int[] base,int gear){
        int[] v=base.clone();
        for(int i=0;i<BONUS.length;i++) if((gear&(1<<i))!=0)v[BONUS[i]]+=3;
        return v;
    }
}
