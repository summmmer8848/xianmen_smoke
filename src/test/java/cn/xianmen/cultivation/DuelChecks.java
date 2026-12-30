package cn.xianmen.cultivation;

import static cn.xianmen.cultivation.DuelBout.*;

/** Reproducible single-player trial, using only accepted inputs and visible state. */
public final class DuelChecks {
    public static void main(String[] args){ run(); }
    private static void advance(DuelBout b,int count){
        for(int i=0;i<count;i++) b.tick();
    }
    private static DuelBout ready(){
        var b=new DuelBout();
        assert b.view().phase()==Phase.ENTER;
        assert !b.choose(b.view().serial(),Art.AZURE);
        advance(b,24);
        assert b.view().phase()==Phase.CHOOSE;
        return b;
    }
    public static void run(){
        var b=ready();
        var wait=b.view();
        advance(b,600);
        assert b.view().mana()==2&&b.view().life()==100&&b.view().rival()==172;
        assert b.choose(wait.serial(),Art.SUN);
        assert !b.choose(wait.serial(),Art.SUN);
        assert b.view().mana()==1;
        advance(b,29);
        assert b.view().rival()==172;
        advance(b,4);
        assert b.view().rival()==139;
        advance(b,25);
        assert b.view().phase()==Phase.VOLLEY;
        System.out.println("Duel: entry, selection, single cost and contact OK");
        var storm=ready();
        assert storm.choose(storm.view().serial(),Art.STORM);
        int action=storm.view().serial();
        advance(storm,24);assert storm.view().rival()==156;
        advance(storm,16);assert storm.view().rival()==140;
        advance(storm,9);
        assert !storm.press(action-1,0,Input.BOOST,49);
        assert !storm.press(action,1,Input.BOOST,49);
        assert !storm.press(action,0,Input.PARRY,49);
        assert !storm.press(action,0,Input.BOOST,53);
        assert storm.press(action,0,Input.BOOST,49);
        assert !storm.press(action,0,Input.BOOST,49);
        advance(storm,7);
        assert storm.view().rival()==107&&storm.view().mana()==0;
        var early=ready();
        assert early.choose(early.view().serial(),Art.AZURE);
        advance(early,23);
        assert early.press(early.view().serial(),0,Input.BOOST,23);
        advance(early,4);
        assert !early.press(early.view().serial(),0,Input.BOOST,27);
        advance(early,6);
        assert early.view().rival()==153&&early.view().mana()==3;
        // A slow render can run several client ticks before it drains the next server report.
        // The cue must advance monotonically and stay within a tick of the last action report.
        for(var phase:Phase.values()){
            int age=-1;
            for(int t=0;t<=80;t++){
                var v=new View(1,phase,t,1,Art.SUN,LIFE,RIVAL,2,Result.NONE,Result.NONE,Result.NONE,0,0,0,0,BossKind.NONE);
                if(!v.syncClock())continue;
                int gap=phase==Phase.CHOOSE||phase==Phase.RESULT?20:1;
                assert t%gap==0;
                for(int extra=0;extra<=15;extra++){
                    int now=v.displayAge(extra);
                    assert now==t+Math.min(extra,gap)&&now>=age;
                    age=now;
                }
            }
        }
        // Contact still resolves at the same server tick. Future and late packets stay invalid.
        var jitter=ready();
        assert jitter.choose(jitter.view().serial(),Art.SUN);
        advance(jitter,23);
        int spell=jitter.view().serial();
        assert !jitter.press(spell,0,Input.BOOST,26);
        advance(jitter,2);
        assert jitter.press(spell,0,Input.BOOST,26);
        assert !jitter.press(spell,0,Input.BOOST,25);
        advance(jitter,6);
        assert jitter.view().rival()==172;
        advance(jitter,1);
        assert jitter.view().rival()==125;
        advance(jitter,26+30);
        int salvo=jitter.view().serial();
        assert !jitter.press(salvo,0,Input.PARRY,33);
        advance(jitter,2);
        assert jitter.press(salvo,0,Input.PARRY,33);
        advance(jitter,31);
        assert !jitter.press(salvo,1,Input.PARRY,60);
        assert jitter.press(salvo,1,Input.DODGE,61);
        advance(jitter,11);
        assert jitter.view().life()==100&&jitter.view().counters()==0;
        System.out.println("Duel: three pulses, bounded latency, timing, duplicates and stale inputs OK");
        // First volley lands at 36 and 62. Only a pair of parries earns the return.
        int v=b.view().serial();
        advance(b,34);
        assert !b.press(v,0,Input.BOOST,34);
        assert b.press(v,0,Input.PARRY,33);
        advance(b,28);
        assert !b.press(v,1,Input.PARRY,62);
        assert !b.press(v,1,Input.PARRY,59);
        assert b.press(v,1,Input.PARRY,61);
        advance(b,12);
        assert b.view().phase()==Phase.RETURN&&b.view().life()==100;
        assert b.view().mana()==3;
        advance(b,26);
        assert b.view().rival()==109;
        advance(b,14);
        assert b.view().rival()==109&&b.view().phase()==Phase.CHOOSE&&b.view().round()==2;
        assert !b.press(v,1,Input.PARRY,60);
        assert !b.choose(wait.serial(),Art.SUN);

        advance(storm,15+30);
        int s=storm.view().serial();
        assert storm.press(s,0,Input.DODGE,30);
        assert !storm.press(s,0,Input.PARRY,31);
        advance(storm,30);assert storm.press(s,1,Input.PARRY,60);
        advance(storm,14);
        assert storm.view().phase()==Phase.CHOOSE&&storm.view().life()==100&&storm.view().mana()==1;
        assert !storm.choose(storm.view().serial(),Art.STORM);
        assert storm.choose(storm.view().serial(),Art.WARD);
        advance(storm,32+74);
        assert storm.view().life()==90&&storm.view().mana()==3;

        advance(early,12+32);
        assert early.press(early.view().serial(),0,Input.PARRY,32);
        advance(early,3);
        assert !early.press(early.view().serial(),0,Input.PARRY,35);
        advance(early,39);
        assert early.view().life()==64&&early.view().round()==2;
        System.out.println("Duel: two parries, single counter, mixed evasion, ward and misses OK");
        var loss=ready();
        for(int i=0;i<3;i++){
            assert loss.choose(loss.view().serial(),Art.AZURE);
            advance(loss,45+74);
        }
        assert loss.view().life()==0&&loss.view().phase()==Phase.RESULT;
        var win=ready();
        for(int i=0;i<2;i++){
            assert win.choose(win.view().serial(),Art.STORM);
            advance(win,71);
            int h0=i==0?36:30,h1=i==0?62:64;
            advance(win,h0-2);
            assert win.press(win.view().serial(),0,Input.PARRY,h0-2);
            advance(win,h1-h0);
            assert win.press(win.view().serial(),1,Input.PARRY,h1-2);
            advance(win,74-h1+2+40);
        }
        assert win.view().rival()==16;
        assert win.choose(win.view().serial(),Art.STORM);
        advance(win,34);
        assert win.view().rival()==0&&win.view().phase()==Phase.RESULT;
        assert !win.choose(win.view().serial(),Art.AZURE);
        advance(win,200);
        assert win.view().life()==100&&win.view().counters()==2&&win.view().round()==3;
        var reversed=ready();
        for(int i=0;i<2;i++){
            assert reversed.choose(reversed.view().serial(),Art.STORM);
            advance(reversed,52);
            assert reversed.press(reversed.view().serial(),0,Input.BOOST,52);
            advance(reversed,19);
            int h0=i==0?36:30,h1=i==0?62:64;
            advance(reversed,h0-1);
            assert reversed.press(reversed.view().serial(),0,Input.PARRY,h0-1);
            advance(reversed,h1-h0);
            assert reversed.press(reversed.view().serial(),1,Input.PARRY,h1-1);
            advance(reversed,74-h1+1+40);
        }
        assert reversed.view().rival()==0&&reversed.view().phase()==Phase.RESULT;
        assert reversed.view().parries()==4&&reversed.view().boosts()==2&&reversed.view().counters()==2;
        System.out.println("Duel: victory, defeat, lethal early strike cancels remaining pulses OK");
        var jiao=new DuelBout(BossKind.JIAO_LONG);
        assert jiao.view().boss()==BossKind.JIAO_LONG&&jiao.view().rival()==260;
        advance(jiao,24); assert jiao.choose(jiao.view().serial(),Art.AZURE);
        advance(jiao,45); assert jiao.view().phase()==Phase.VOLLEY;
        assert jiao.view().impact(0)==34&&jiao.view().impact(1)==64;
        int ja=jiao.view().serial(); advance(jiao,31);
        assert jiao.press(ja,0,Input.PARRY,31);
        var shan=new DuelBout(BossKind.SHAN_JUN);
        assert shan.view().boss()==BossKind.SHAN_JUN&&shan.view().impact(0)==29&&shan.view().impact(1)==61;
        System.out.println("Duel: jiaolong and shanjun boss timings, parry windows and boss identity OK");
    }
}
