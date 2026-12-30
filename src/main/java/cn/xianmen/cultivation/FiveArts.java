package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** Game rules stay on the server. A pulse records a fixed world point, never a client target. */
final class FiveArts {
    static final int FIRST=16; // zero-based offset within spells.json, after shufa_016
    static final List<String> KEYS=List.of("sunfall","abyss","sky_storm","gold_ward","pure_water");
    static final int SUN=0, ABYSS=1, STORM=2, WARD=3, WATER=4;
    static final int FIRST_THUNDER=10, THUNDER_GAP=16;
    private static final Map<ServerPlayer,List<Cast>> ACTIVE=new WeakHashMap<>();
    private record Cast(int art,SpellPort.Spell spell,Vec3 point,String world,long start,int rank,float power){}
    static boolean handles(int index){return index>=FIRST&&index<FIRST+KEYS.size();}
    static String hint(int index){
        return switch(index-FIRST){
            case SUN -> "天火降临 · 范围灼烧 4 秒";
            case ABYSS -> "控场 · 缚足 3 秒";
            case STORM -> "雷域 · 三重落雷";
            case WARD -> "护阵 · 阵内减伤 8 秒";
            case WATER -> "净化 · 清除负面并回春";
            default -> throw new IllegalArgumentException();
        };
    }
    private static Vec3 focus(ServerPlayer p,double distance) {
        var eye=p.getEyePosition();
        var ray=p.pick(Cultivation.aim(p,distance),1,false);
        Vec3 end=ray.getLocation();
        var target=p.serverLevel().getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(.65),
            e->Scripture.target(p,e)&&!p.isAlliedTo(e)&&p.hasLineOfSight(e)
                &&e.getBoundingBox().inflate(.4).clip(eye,end).isPresent())
            .stream().min(Comparator.comparingDouble(p::distanceToSqr));
        if(target.isPresent())return target.get().position();
        if(ray instanceof BlockHitResult hit && ray.getType()==HitResult.Type.BLOCK)
            return end.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(.035));
        // A horizontal cast in open air lands on the first solid surface below the reticle.
        var floor=p.level().clip(new ClipContext(end,end.add(0,-4,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return floor.getType()==HitResult.Type.BLOCK?floor.getLocation():end;
    }
    static void release(ServerPlayer p,int index,int rank){
        int art=index-FIRST;
        var s=SpellPort.ALL[index];
        var w=p.serverLevel();
        var at=art>=WARD?p.position():focus(p,s.range());
        String world=w.dimension().location().toString();
        float power=(float)((s.spellDamage()*Cultivation.values(Cultivation.data(p)).spell()
                +s.physical()*p.getAttributeValue(Attributes.ATTACK_DAMAGE))*(1+.12*(rank-1)));
        var cast=new Cast(art,s,at,world,w.getGameTime(),rank,power);
        var list=ACTIVE.computeIfAbsent(p,k->new ArrayList<>());
        if(art>=WARD)list.removeIf(old->old.art==art);
        list.add(cast);
        CompoundTag msg=new CompoundTag();
        msg.putInt("castFx",index);msg.putInt("caster",p.getId());msg.putString("world",world);
        msg.putDouble("tx",at.x);msg.putDouble("ty",at.y);msg.putDouble("tz",at.z);
        msg.putFloat("yaw",p.getYRot());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(msg));
        if(art>=WARD)assist(p,cast,0);
    }
    static boolean busy(ServerPlayer p){return ACTIVE.containsKey(p);}
    static void tick(ServerPlayer p){
        var list=ACTIVE.get(p);
        if(list==null)return;
        String world=p.level().dimension().location().toString();
        long now=p.level().getGameTime();
        for(var iter=list.iterator();iter.hasNext();){
            var cast=iter.next();
            long age=now-cast.start;
            if(!world.equals(cast.world)||age<0||age>=cast.spell.duration()||p.isSpectator()||!p.isAlive()){
                iter.remove();continue;
            }
            if(cast.art>=WARD){
                if(age>0 && age%(cast.art==WARD?10:60)==0)assist(p,cast,age);
            }else{
                int gap=cast.art==STORM?THUNDER_GAP:1;
                long since=age-switch(cast.art){case SUN->14;case STORM->FIRST_THUNDER;default->4;};
                if(since>=0&&since%gap==0){
                    strike(p,cast);
                    if(since/gap+1>=cast.spell.hits())iter.remove();
                }
            }
        }
        if(list.isEmpty())ACTIVE.remove(p);
    }
    private static boolean inside(LivingEntity target,Vec3 at,double radius){
        double dx=target.getX()-at.x,dz=target.getZ()-at.z;
        return dx*dx+dz*dz<=radius*radius&&Math.abs(target.getY()-at.y)<=2.5;
    }
    private static void assist(ServerPlayer p,Cast c,long age){
        for(var ally:p.serverLevel().players()){
            if(ally!=p&&!p.isAlliedTo(ally)||!ally.isAlive()||ally.isSpectator()||!inside(ally,c.point,c.spell.friendRange()))continue;
            if(c.art==WARD){
                ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,12,0,false,false));
            }else{
                if(age==0){
                    ally.clearFire();
                    int left=c.spell.cleanse();
                    for(var fx:List.copyOf(ally.getActiveEffects()))
                        if(fx.getEffect().value().getCategory()==MobEffectCategory.HARMFUL&&ally.removeEffect(fx.getEffect())&&--left<=0)break;
                }
                ally.heal((float)(c.spell.heal()*(1+.12*(c.rank-1))));
            }
        }
    }
    private static void strike(ServerPlayer p,Cast c){
        var w=p.serverLevel();
        double r=c.spell.radius();
        var victims=w.getEntitiesOfClass(LivingEntity.class,new AABB(c.point,c.point).inflate(r,2.5,r),
            e->Scripture.target(p,e)&&!p.isAlliedTo(e)&&inside(e,c.point,r)&&p.hasLineOfSight(e));
        victims.sort(Comparator.comparingDouble(e->e.distanceToSqr(c.point)));
        int hit=0;
        for(var e:victims){
            if(!e.hurt(w.damageSources().indirectMagic(p,p),c.power))continue;
            if(c.art==SUN)e.igniteForSeconds(4);
            if(c.art==ABYSS)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,c.spell.rootTicks(),8,false,false));
            if(++hit>=c.spell.targets())break;
        }
    }
}
