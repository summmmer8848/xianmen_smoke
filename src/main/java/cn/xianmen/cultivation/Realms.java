package cn.xianmen.cultivation;

/** Server and assertion suite share the same table. Rates are per second, resist is a percentage. */
public final class Realms {
    private Realms(){}
    public static final int IMMORTAL=65536;
    public record Row(String name,int cap,double regen,int breathTicks,double power,double resist,
                      int need,double efficiency,int life){}
    private static final Row[] MAGIC={
        new Row("凡人",0,0,0,0,0,10,.5,80),
        new Row("铜皮境",20,0.5,0,0.8,2,10,1,82),
        new Row("草根境",35,0.8,0,1,2.5,25,1.1,84),
        new Row("柳筋境",50,1,0,1.1,3,50,1.2,87),
        new Row("骨气境",70,1.3,0,1.4,3.5,80,1.3,90),
        new Row("筑庐境",100,1.8,0,1.6,4,120,1.5,93),
        new Row("洞府境初入",150,3,0,2,4.5,200,1.8,96),
        new Row("洞府境中期",200,4,0,2.4,5,300,2,99),
        new Row("洞府境圆满",260,5,0,2.8,5.5,450,2.2,103),
        new Row("观海境初入",400,7,0,3.4,6,700,2.5,108),
        new Row("观海境中期",550,9,0,4,6.5,1000,2.8,113),
        new Row("观海境圆满",700,12,0,4.8,7,1500,3.2,119),
        new Row("龙门境初入",1000,15,0,5.8,7.5,2200,3.5,127),
        new Row("龙门境中期",1400,20,0,6.9,8,3200,4,135),
        new Row("龙门境圆满",2000,25,0,8.3,8.5,4500,4.5,145),
        new Row("金丹境初入",3000,35,0,9.9,9,6500,5,158),
        new Row("金丹境中期",4000,45,0,11.9,9.5,9000,5.5,171),
        new Row("金丹境圆满",5500,60,0,14.2,10,12000,6,184),
        new Row("元婴境初入",8000,80,0,17,11,18000,7,205),
        new Row("元婴境中期",11000,110,0,20.3,11.5,25000,8,226),
        new Row("元婴境圆满",15000,150,0,24.4,12,35000,9,250),
        new Row("玉璞境天",25000,250,0,29.2,26,50000,10,283),
        new Row("玉璞境地",40000,400,0,34.9,28,70000,12,316),
        new Row("仙人境初入",70000,700,0,41.8,30,100000,15,479),
        new Row("仙人境圆满",120000,1200,0,50,32,150000,18,642),
        new Row("飞升境",300000,3000,0,125,34,250000,30,2277),
        new Row("失传十四境",1500000,20000,0,667,36,400000,100,IMMORTAL),
        new Row("失传十五境",10000000,100000,0,4167,38,600000,500,IMMORTAL),
        new Row("十六境",100000000,1000000,0,31250,40,5000000,2000,IMMORTAL),
    };
    private static final Row[] BODY={
        new Row("未入门",0,0,0,1,0,10,.5,80),
        new Row("泥胚境",20,0,100,1.3,6,10,1,83),
        new Row("木胎境",40,0,90,1.6,10,30,1.15,86),
        new Row("水银境",70,0,80,2,16,60,1.3,89),
        new Row("英魂境",120,0,70,2.8,22,100,1.5,92),
        new Row("雄魄境",200,0,60,3.8,28,180,1.8,97),
        new Row("武胆境",350,0,50,5.5,34,300,2.2,105),
        new Row("金身境",700,0,40,8,42,600,3,121),
        new Row("羽化境",1500,25,0,12,50,1200,4,149),
        new Row("山巅境",3500,50,0,18,58,2500,5.5,204),
        new Row("止境·气盛",8000,100,0,26,64,5000,7,300),
        new Row("止境·归真",15000,180,0,36,68,10000,9,454),
        new Row("止境·神到",30000,350,0,50,72,20000,12,685),
        new Row("武神境",10000000,100000,0,4167,78,600000,500,IMMORTAL),
    };
    public static final int LAST=MAGIC.length-1, MARTIAL_LAST=BODY.length-1;
    public static Row magic(int i){return MAGIC[i];}
    public static Row body(int i){return BODY[i];}
    public static int major(int index,boolean physical){
        if(physical)return index<=10?index:index<=12?10:11;
        return index<=5?index:index<=20?6+(index-6)/3:
            index<=22?11:index<=24?12:index-12;
    }
    public static String display(int index,boolean physical){
        String raw=(physical?BODY:MAGIC)[index].name;
        return index==0?raw:"第"+major(index,physical)+"境·"+raw;
    }
    public record Pair(int stage,int martial){
        public int manualLimit(){
            return 1+Math.max(major(stage,false),major(martial,true));
        }
        public Row magic(){return MAGIC[stage];}
        public Row body(){return BODY[martial];}
        public int life(){return Math.min(IMMORTAL,magic().life+body().life-80);}
        public double resist(){return martial>0?body().resist:magic().resist;}
        public double spell(){return stage==0&&martial>0?1:magic().power;}
        public double natural(){return stage<6?0:magic().regen;}
        public double borrowed(){return stage<6?magic().regen:0;}
        public boolean dual(){return stage>0&&martial>0;}
        public int need(boolean physical){return (physical?body():magic()).need*(dual()?5:1);}
        public double efficiency(boolean physical){return (physical?body():magic()).efficiency*(dual()?.5:1);}
        public String next(boolean physical){
            if(physical)return martial==MARTIAL_LAST?"":display(martial+1,true);
            return stage==LAST?"":display(stage+1,false);
        }
    }

    // Old spell tiers, rituals and beast ranks share these nine bands.
    private static final int[] FIRST={0,1,6,9,12,15,18,21,23,25,29};
    public static int band(int stage){
        int b=0;
        while(b<9&&stage>=FIRST[b+1])b++;
        return b;
    }
    public static int legacy(int i){
        i=Math.clamp(i,0,41);
        if(i==0)return 0;
        int b=i<=9?1:2+(i-10)/4;
        int offset=b==1?i-1:(i-10)%4;
        return FIRST[b]+offset*(FIRST[b+1]-FIRST[b]-1)/(b==1?8:3);
    }

    private static final int[] VALUES={1,100,1000,10000};
    public static int value(int id){return VALUES[id];}
    public static boolean payment(int code){return code>=100001&&code<=139999&&code%10000!=0;}
    public record Payment(int kind,int debit,int used,int refund){}
    // Pending borrowed mana already belongs to the player. Round only the uncovered gap.
    public static int refillUnits(double max,double mana,double source){
        return units(max-mana-source,1);
    }
    public static Payment quote(int code,int available,double gap,double rate){
        return quoteUnits(code,available,units(gap,rate));
    }
    public static Payment quoteUnits(int code,int available,int needed){
        if(!payment(code))return null;
        int kind=(code-100000)/10000,count=code%10000,unit=value(kind);
        if(count>available)return null;
        int used=Math.min(needed,count*unit);
        if(used<=0)return null;
        int debit=(used+unit-1)/unit;
        return new Payment(kind,debit,used,debit*unit-used);
    }
    public static int[] change(int amount){
        if(amount<0)throw new IllegalArgumentException();
        int[] counts=new int[4];
        for(int k=3;k>=0;k--){
            counts[k]=amount/VALUES[k];
            amount%=VALUES[k];
        }
        return counts;
    }
    // Round once to millionths, so a value such as 3 * 1.1 never costs a fourth unit.
    public static double round(double value){return Math.round(value*1000000)/1000000.;}
    public static int units(double gap,double efficiency){
        long left=Math.round(gap*1000000),rate=Math.round(efficiency*1000000);
        return left<=0||rate<=0?0:Math.toIntExact(1+(left-1)/rate);
    }
    public static double advance(double xp,int need,double efficiency,double energy){
        return Math.min(need,round(xp+energy*efficiency));
    }
}
