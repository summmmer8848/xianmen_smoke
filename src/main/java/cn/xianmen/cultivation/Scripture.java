package cn.xianmen.cultivation;

import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

import static cn.xianmen.cultivation.Cultivation.*;

final class Scripture {
    static final int COST=1, COOLDOWN_SECONDS=1, COOLDOWN_TICKS=20*COOLDOWN_SECONDS;
    record Book(String name,String hint,int stage,int cost,int cooldown,int element) {}
    static final Book[] BOOKS=SpellPort.books(new Book[]{
        new Book("听泉经","心法 · 回灵 +10% / 层",1,0,0,2),
        new Book("长生箓","心法 · 春回疗效 +5% / 层",4,0,0,1),
        new Book("太虚篇","心法 · 施法耗灵 -8% / 层",7,0,0,5),
        new Book("庚金剑诀","功法 · 飞剑伤害 +6% / 层",1,0,0,0),
        new Book("行云步","功法 · 移速 +3% / 层",4,0,0,5),
        new Book("紫府真解","功法 · 法强 +8% / 层",7,0,0,7),
        new Book("飞剑","按下即锁定准星前24格首个生物 · 两劈一刺，空放也会出剑",1,COST,COOLDOWN_SECONDS,0),
        new Book("春回","恢复自身气血",1,COST,COOLDOWN_SECONDS,1),
        new Book("焚心","灼烧目标",2,COST,COOLDOWN_SECONDS,3),
        new Book("凝霜","寒冰迟滞",3,COST,COOLDOWN_SECONDS,6),
        new Book("金钟","抵消一次伤害",4,COST,COOLDOWN_SECONDS,4),
        new Book("惊雷","落雷震击",5,COST,COOLDOWN_SECONDS,7),
        new Book("逐浪","水刃击退",7,COST,COOLDOWN_SECONDS,2),
        new Book("御风","凌空突进 · 缓降",9,COST,COOLDOWN_SECONDS,5),
        new Book("困龙","定身周围生物",10,COST,COOLDOWN_SECONDS,1),
        new Book("星落","天火轰击落点",14,COST,COOLDOWN_SECONDS,3)
    });
    static {
        // SpellPort supplies original 42-stage gates. Keep book IDs and hotbars stable.
        for(int i=SpellPort.FIRST;i<BOOKS.length;i++){
            Book b=BOOKS[i];
            BOOKS[i]=new Book(b.name,b.hint,Realms.legacy(b.stage),b.cost,b.cooldown,b.element);
        }
        assert java.util.Arrays.stream(BOOKS,6,BOOKS.length).allMatch(b->b.cost==1&&b.cooldown==1);
    }
    static boolean target(ServerPlayer p,LivingEntity e){
        if(e==p||!e.isAlive()||!e.isAttackable()||e.isSpectator()||e.isInvulnerable()
                ||e.isInvulnerableTo(p.damageSources().indirectMagic(p,p)))return false;
        // ServerPlayer.canHarmPlayer checks both server PvP and team friendly fire.
        return !(e instanceof Player other)||(!other.isCreative()&&!other.getAbilities().invulnerable&&p.canHarmPlayer(other));
    }
    static int price(int id,int n){return (1+Dao.realm(BOOKS[id].stage))*(1+n);}
    static int rawLevel(CompoundTag d,int id){return d.getInt("book"+id);}
    static String masteryKey(int id){return "mastery"+id;}
    static int mastery(CompoundTag d,int id){return id>=6&&id<BOOKS.length?d.getInt(masteryKey(id)):0;}
    static int level(CompoundTag d,int id){
        int raw=rawLevel(d,id);
        if(id<6||raw<=0)return raw;
        return Math.min(5,Math.max(raw,1+mastery(d,id)/5));
    }
    static double factor(CompoundTag d){
        return 1+Loadout.hearts(d)*.04-Math.clamp(d.getInt("toxin"),0,100)*(Entries.has(d,"antidote")?.0025:.005);
    }
    static double recovery(CompoundTag d){
        return 1+.10*Loadout.active(d,0);
    }
    static int practice(CompoundTag d,int stage){
        return (int)(60*Practice.pair(d).natural()*Practice.efficiency(d,Practice.pair(d)));
    }
    static Dao.Stats enhance(CompoundTag d,Dao.Stats s){
        return new Dao.Stats(s.attack(),s.spell()*(1+.08*Loadout.active(d,5)),s.mana(),
            s.regen()*recovery(d),s.hp(),s.speed()*(1+.03*Loadout.active(d,4)),s.dodge());
    }
    static void act(ServerPlayer p,CompoundTag d,int code){
        if(SpellPort.valid(code)){
            int index=code-SpellPort.COMMAND;
            int id=SpellPort.FIRST+index/4;
            if(index%4==0)learn(p,d,id);
            return;
        }
        if(code>=380){Formation.act(p,d,code-380);return;}
        if(code>=300&&code<300+SpellPort.FIRST)learn(p,d,code-300);
    }
    static boolean learn(ServerPlayer p,CompoundTag d,int id){return learn(p,d,id,false);}
    static boolean learn(ServerPlayer p,CompoundTag d,int id,boolean fromBook){
        if(id<0||id>=BOOKS.length)return false;
        Book b=BOOKS[id];
        if(rawLevel(d,id)>0){
            sync(p,d,"已学习 · "+b.name()+(id<6?"":" · 释放招式可提升熟练度"));
            return false;
        }
        if(!p.isCreative()&&d.getInt("stage")<b.stage){
            sync(p,d,Dao.stage(b.stage)+" 可参悟");
            return false;
        }
        int amount=price(id,0);
        if(!p.isCreative()){
            if(Relics.counts(p)[5]<amount){
                sync(p,d,"参悟需要雪花钱 × "+amount);
                return false;
            }
            Relics.take(p,5,amount);
        }
        d.putInt("book"+id,1);
        if(id<6&&Loadout.active(d,id)>0)apply(p,d);
        sync(p,d,(fromBook?"学习完成 · ":"")+b.name()+" · 1 重");
        return true;
    }
    static boolean learned(CompoundTag d,int id){
        return id>=6 && id<BOOKS.length && rawLevel(d,id)>0;
    }
    static void recordMastery(ServerPlayer p,CompoundTag d,int id){
        if(id<6||id>=BOOKS.length||rawLevel(d,id)<=0)return;
        assert d.contains("chant")==(id==ElementCast.FIRE||id==ElementCast.ICE);
        int before=level(d,id);
        d.putInt(masteryKey(id),mastery(d,id)+1);
        EntryBonuses.earn(d,1);
        int after=level(d,id);
        sync(p,d,after>before?"招式熟练度升级 · "+BOOKS[id].name()+" · "+after+" 重":"");
    }
    private static void motion(ServerPlayer p,int id,int ticks){
        if(id!=6&&!ElementCast.handles(id))return;
        var tag=new CompoundTag();
        tag.putInt("castMotion",p.getId());
        tag.putInt("spellId",id);
        tag.putInt("castTicks",ticks);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(tag));
    }
    static void cancel(ServerPlayer p,CompoundTag d,int id){
        if(id==6)FlyingSword.disarm(p);
        ElementCast.cancel(p);
        motion(p,id,-1);
        d.remove("chant");
    }
    static void cast(ServerPlayer p,CompoundTag d,int id){
        if(!Loadout.equippedSpell(d,id)){p.displayClientMessage(Component.literal("请先在当前轮盘装入此招"),true);return;}
        if(!learned(d,id)){
            p.displayClientMessage(Component.literal("尚未参悟此招，请按 J 查看招式"),true);return;
        }
        if(d.contains("chant")||Practice.breathing(d)||locked(p)||!SpellPort.canStart(p,id))return;
        Book b=BOOKS[id];
        if(!Cultivation.cast(p,"cd"+id,b.stage,b.cost,b.cooldown*20))return;
        d.putInt("spellTime",b.cooldown*20);
        d.putInt("chant",id);
        int windup=id<SpellPort.FIRST?8:SpellPort.ALL[id-SpellPort.FIRST].windup();
        if(id==ElementCast.STORM)windup=ElementCast.CHARGE;
        boolean projectile=id==ElementCast.FIRE||id==ElementCast.ICE;
        // Fire and ice launch immediately but keep the chant lock during flight.
        d.putInt("windup",projectile?ElementCast.RANGE/ElementCast.speed(id):windup);
        motion(p,id,projectile?0:windup);
        p.displayClientMessage(Component.literal("§b"+b.name+" · 凝气"),true);
        if(ElementCast.handles(id)){
            int n=level(d,id);
            ElementCast.start(p,id,n,spellPower(d,id,n));
            if(projectile)recordMastery(p,d,id);
        }
        if(id==6){
            float power=spellPower(d,id,level(d,id));
            power*=1+.06*Loadout.active(d,3);
            FlyingSword.start(p,power);
        }
    }
    private static float spellPower(CompoundTag d,int id,int n){
        return (float)((5+2*n)*values(d).spell()*(1+.4*share(d,1<<BOOKS[id].element)));
    }
    private static final String[] COOLDOWNS=java.util.stream.IntStream.range(6,BOOKS.length)
        .mapToObj(i->"cd"+i).toArray(String[]::new);
    static void normalizeCooldowns(CompoundTag d){
        int remaining=0;
        for(String key:COOLDOWNS){
            int ticks=Math.clamp(d.getInt(key),0,COOLDOWN_TICKS);
            if(ticks!=d.getInt(key))d.putInt(key,ticks);
            remaining=Math.max(remaining,ticks);
        }
        d.putInt("spellTime",remaining);
        for(String key:new String[]{"shield","wind","artifact"})
            if(d.getInt(key)>COOLDOWN_TICKS)d.putInt(key,COOLDOWN_TICKS);
    }
    private static void ring(ServerLevel w,ParticleOptions fx,Vec3 center,double radius,int points){
        for(int i=0;i<points;i++){
            double a=2*Math.PI*i/points;
            w.sendParticles(fx,center.x+radius*Math.cos(a),center.y,center.z+radius*Math.sin(a),3,.07,.08,.07,.01);
        }
    }
    static void wardFx(ServerPlayer p,boolean full){
        double h=p.getBbHeight();
        ring(p.serverLevel(),ParticleTypes.WAX_ON,p.position().add(0,h*.38,0),.76,6);
        if(full)ring(p.serverLevel(),ParticleTypes.END_ROD,p.position().add(0,h*.94,0),.48,5);
    }
    static void windFx(ServerPlayer p,boolean full){
        var w=p.serverLevel();
        Vec3 feet=p.position().add(0,.22,0);
        w.sendParticles(ParticleTypes.SMALL_GUST,feet.x,feet.y,feet.z,1,0,0,0,0);
        Vec3 side=SwordPath.right(p.getYRot());
        Vec3 back=p.getDeltaMovement().normalize().scale(-1);
        for(int i=0;i<(full?3:1);i++){
            Vec3 trail=feet.add(back.scale(.4*i)).add(0,.4*i,0);
            for(int sign=-1;sign<=1;sign+=2){
                var at=trail.add(side.scale(sign*(.34+.18*i)));
                w.sendParticles(ParticleTypes.CLOUD,at.x,at.y,at.z,3,.09,.05,.09,.025);
            }
        }
    }
    static void tick(ServerPlayer p,CompoundTag d){
        FiveArts.tick(p);
        if(p.tickCount%20==0){
            if(p.tickCount%600==0&&d.getInt("toxin")>0)d.putInt("toxin",d.getInt("toxin")-1);
            if(d.contains("formation"))Formation.pulse(p,d);
        }
        if(d.getInt("spellTime")>0){
            d.putInt("spellTime",d.getInt("spellTime")-1);
            for(String key:COOLDOWNS){
                if(d.getInt(key)>0)d.putInt(key,d.getInt(key)-1);
            }
        }
        FlyingSword.tick(p);
        if(!d.contains("chant")){ElementCast.cancel(p);return;}
        int id=d.getInt("chant"),t=d.getInt("windup")-1;
        if(locked(p)||p.isSpectator()||Practice.breathing(d)||d.getInt("stage")==0||!learned(d,id)||!Loadout.equippedSpell(d,id)){
            cancel(p,d,id);return;
        }
        d.putInt("windup",t);
        if(ElementCast.handles(id)){
            // advance also finishes cancelled casts, which have already cleared chant.
            if(ElementCast.advance(p,id)&&d.getInt("chant")==id){
                d.remove("chant");
                if(id==ElementCast.STORM)recordMastery(p,d,id);
            }
            return;
        }
        ElementCast.cancel(p);
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
        var w=p.serverLevel();
        // Only the local spell visuals use the resting hand. Hits still trace from the eye.
        Vec3 hand;
        if(id<SpellPort.FIRST&&id!=6){
            Vec3 right=SwordPath.right(p.yBodyRot);
            double side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
            hand=eye.add(right.scale(.4*side).add(0,-.7,0).add(dir.scale(.22)).scale(p.getScale()));
        }else hand=eye.add(dir.scale(1.15)).add(0,-.25,0);
        if(t>0){
            if(id==6)return;
            double angle=t*Math.PI/4;
            Vec3 at=id>=SpellPort.FIRST?hand.add(.28*Math.cos(angle),.28*Math.sin(angle),0):
                hand.add(SwordPath.right(p.getYRot()).scale(.14*Math.cos(angle)))
                    .add(0,.14*Math.sin(angle),0).add(dir.scale(.04*(7-t)));
            w.sendParticles(ParticleTypes.ENCHANTED_HIT,at.x,at.y,at.z,2,.04,.04,.04,.01);
            return;
        }
        d.remove("chant");
        recordMastery(p,d,id);
        int n=level(d,id);
        if(id>=SpellPort.FIRST){SpellPort.release(p,id,n,hand);return;}
        if(id==6)return;
        float power=spellPower(d,id,n);
        if(id==7||id==10||id==13){
            if(id==7){
                p.heal(p.getMaxHealth()*(.10f+.03f*n)*(1+.05f*Loadout.active(d,1)));
                for(int i=0;i<10;i++){
                    double a=i*Math.PI/3;
                    w.sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX()+.58*Math.cos(a),p.getY(.1+.09*i),
                        p.getZ()+.58*Math.sin(a),2,.06,.08,.06,.02);
                }
            }else if(id==10){
                d.putInt("ward",100+40*n);
                wardFx(p,true);
            }else{
                p.setDeltaMovement(dir.scale(1.1+.1*n).add(0,.35,0));p.hurtMarked=true;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,80+20*n));
                windFx(p,true);
            }
            return;
        }
        Vec3 end=p.pick(Cultivation.aim(p,24),1,false).getLocation();
        var fx=switch(id){
            case 15 -> ParticleTypes.FLAME;
            case 12 -> ParticleTypes.SPLASH;
            case 14 -> ParticleTypes.COMPOSTER;
            default -> ParticleTypes.END_ROD;
        };
        var targets=w.getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(6),
            e->target(p,e)&&p.hasLineOfSight(e));
        if(id==14)end=p.position();
        else if(id==15){
            for(var e:targets){
                var hit=e.getBoundingBox().inflate(.45).clip(eye,end);
                if(hit.isPresent())end=hit.get();
            }
        }
        boolean area=id==14||id==15;
        if(id==14){
            ring(w,fx,end.add(0,.2,0),5,12);
            ring(w,ParticleTypes.HAPPY_VILLAGER,end.add(0,.95,0),5,6);
        }else if(id==15){
            for(int i=0;i<10;i++){
                double u=i/9.,a=4*Math.PI*u;
                var at=end.add(.68*u*Math.cos(a),8*u,.68*u*Math.sin(a));
                w.sendParticles(fx,at.x,at.y,at.z,3,.07,.1,.07,.012);
            }
            ring(w,fx,end.add(0,.12,0),Math.sqrt(12),8);
        }else{
            Vec3 up=SwordPath.right(p.getYRot()).cross(dir);
            for(int i=0;i<18;i++){
                double u=i/17.;
                var at=hand.lerp(end,u).add(up.scale(.18*Math.sin(4*Math.PI*u)));
                w.sendParticles(fx,at.x,at.y,at.z,3,.06,.06,.06,0);
            }
        }
        int hitCount=0;
        for(var e:targets){
            if(area?e.distanceToSqr(end)>(id==14?25:12):e.getBoundingBox().inflate(.65).clip(eye,end).isEmpty())continue;
            if(!e.hurt(w.damageSources().indirectMagic(p,p),power*(id==15?2:1)))continue;
            if(id==15)e.igniteForSeconds(2+n);
            if(id==14)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40+n*12,9));
            if(id==12)e.push(dir.x*1.6,.36,dir.z*1.6);
            w.sendParticles(fx,e.getX(),e.getY(.5),e.getZ(),7,.25,.3,.25,.08);
            if(++hitCount>=8)break;
        }
    }
}
