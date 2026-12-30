package cn.xianmen.cultivation;

/** One sparring match. All numbers here apply to the projection only, never to a character save. */
final class DuelBout {
    static final int LIFE=100, RIVAL=172, CAP=3;
    enum BossKind {
        NONE("守山甲士",172,0), JIAO_LONG("雾隐玉龙",260,1), SHAN_JUN("雪岭墨痕",230,2);
        final String name;
        final int rival, style;
        BossKind(String name,int rival,int style){this.name=name;this.rival=rival;this.style=style;}
        boolean boss(){return this!=NONE;}
    }
    enum Phase { ENTER, CHOOSE, CAST, VOLLEY, RETURN, RESULT }
    enum Art {
        AZURE("青岚印",0,19,9,14,29,45),
        SUN("焚天神柱",1,33,14,16,30,58),
        STORM("九霄雷狱",2,16,17,12,54,71),
        WARD("金阙护阵",0,0,0,12,0,32);
        final String name;
        final int cost, power, bonus, release, contact, length;
        Art(String name,int cost,int power,int bonus,int release,int contact,int length){
            this.name=name; this.cost=cost; this.power=power; this.bonus=bonus;
            this.release=release; this.contact=contact; this.length=length;
        }
    }
    enum Input { BOOST(5), DODGE(6), PARRY(3); final int ticks; Input(int ticks){this.ticks=ticks;} }
    enum Result { NONE, EARLY, BOOST, DODGE, PARRY }
    static final int LEAD=14, CONFIRM=2, DISPLAY_LEAD=1;
    record View(int serial,Phase phase,int age,int round,Art art,int life,int rival,int mana,
                Result boost,Result first,Result second,int counters,int dodges,int parries,int boosts,
                BossKind boss){
        Result defense(int beat){return beat==0?first:second;}
        int impact(int beat){return volleyHit(boss,round,beat);}
        String foe(){return boss.name;}
        private int interval(){return phase==Phase.CHOOSE||phase==Phase.RESULT?20:DISPLAY_LEAD;}
        boolean syncClock(){return age%interval()==0;}
        int displayAge(int elapsed){return age+Math.clamp(elapsed,0,interval());}
    }
    static int volleyHit(int round,int beat){return volleyHit(BossKind.NONE,round,beat);}
    static int volleyHit(BossKind boss,int round,int beat){
        if(boss==BossKind.JIAO_LONG)return (round&1)==0?(beat==0?27:58):(beat==0?34:64);
        if(boss==BossKind.SHAN_JUN)return (round&1)==0?(beat==0?35:67):(beat==0?29:61);
        if((round&1)==0)return beat==0?30:64;
        return beat==0?36:62;
    }
    static final int RETURN_HIT=23, RETURN_POWER=30;
    private final BossKind boss;
    private Result boost=Result.NONE, first=Result.NONE, second=Result.NONE;
    private int counters, dodges, parries, boosts, finish;
    private int serial=1, age, round=1, life=LIFE, rival, mana=2;
    private Phase phase=Phase.ENTER;
    private Art art=Art.AZURE;
    DuelBout(){this(BossKind.NONE);}
    DuelBout(BossKind boss){this.boss=boss==null?BossKind.NONE:boss; this.rival=this.boss.rival;}
    View view(){return new View(serial,phase,age,round,art,life,rival,mana,
            boost,first,second,counters,dodges,parries,boosts,boss);}
    private boolean enter(Phase next){phase=next; age=0; serial++; return true;}
    boolean choose(int action,Art next){
        if(action!=serial||phase!=Phase.CHOOSE||next==null||mana<next.cost)return false;
        art=next; boost=first=second=Result.NONE; mana-=art.cost;
        return enter(Phase.CAST);
    }
    boolean press(int action,int beat,Input input,int stamp){
        if(finish!=0||action!=serial||input==null||stamp<age-CONFIRM||stamp>age+DISPLAY_LEAD)return false;
        int hit;
        if(phase==Phase.CAST){
            if(art==Art.WARD||beat!=0||input!=Input.BOOST||boost!=Result.NONE)return false;
            hit=art.contact;
        }else if(phase==Phase.VOLLEY){
            if(input==Input.BOOST||beat<0||beat>1||(beat==0?first:second)!=Result.NONE)return false;
            hit=volleyHit(boss,round,beat);
        }else return false;
        int left=hit-stamp;
        if(left<=0||left>LEAD||age>=hit+CONFIRM)return false;
        Result result=left>input.ticks?Result.EARLY:switch(input){
            case BOOST -> Result.BOOST;
            case DODGE -> Result.DODGE;
            case PARRY -> Result.PARRY;
        };
        if(input==Input.BOOST)boost=result; else if(beat==0)first=result; else second=result;
        return true;
    }
    boolean tick(){
        age++;
        if(finish!=0)return --finish==0&&enter(Phase.RESULT);
        boolean update=switch(phase){
            case ENTER -> age==24&&enter(Phase.CHOOSE);
            case CAST -> cast();
            case VOLLEY -> volley();
            case RETURN -> {
                if(age==RETURN_HIT+CONFIRM){counters++; rival=Math.max(0,rival-RETURN_POWER); yield true;}
                yield age>=40&&nextRound();
            }
            default -> false;
        };
        if(update&&(life==0||rival==0))finish=7;
        return update;
    }
    private boolean cast(){
        if(age==art.length)return enter(Phase.VOLLEY);
        if(art==Art.WARD&&age==art.release){mana=Math.min(CAP,mana+2);return true;}
        int before=art.contact+CONFIRM-age;
        if(art!=Art.WARD&&(before==0||art==Art.STORM&&(before==16||before==32))){
            rival=Math.max(0,rival-art.power-(before==0&&boost==Result.BOOST?art.bonus:0));
            if(before==0&&boost==Result.BOOST)boosts++;
            if(art==Art.AZURE)mana=Math.min(CAP,mana+1);
            return true;
        }
        return false;
    }
    private boolean volley(){
        for(int beat=0;beat<2;beat++)if(age==volleyHit(boss,round,beat)+CONFIRM){
            switch(beat==0?first:second){
                case PARRY -> {parries++; mana=Math.min(CAP,mana+1);}
                case DODGE -> dodges++;
                default -> life=Math.max(0,life-(art==Art.WARD?5:beat==0?16:20));
            }
            return true;
        }
        if(age<74)return false;
        if(first==Result.PARRY&&second==Result.PARRY)return enter(Phase.RETURN);
        return nextRound();
    }
    private boolean nextRound(){round++;return enter(Phase.CHOOSE);}
}
