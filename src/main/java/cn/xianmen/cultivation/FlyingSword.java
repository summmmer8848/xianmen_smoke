package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import cn.xianmen.cultivation.SwordPath.Pose;
import net.minecraft.world.entity.*;
import net.minecraft.world.damagesource.DamageSource;
import java.lang.ref.WeakReference;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static cn.xianmen.cultivation.SwordPath.*;
import static cn.xianmen.cultivation.SwordMotion.*;

final class FlyingSword {
    private static final Map<ServerPlayer,FlyingSword[]> ACTIVE=new WeakHashMap<>();
    private final int slot;
    private UUID victim;
    private final float power;
    private final Vec3 forward,side;
    private final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
    private SwordPath path;
    private Vec3 focus,previous;
    private int age;
    private WeakReference<DamageSource> lastHit=new WeakReference<>(null);

    private FlyingSword(ServerPlayer p,float power,int slot,LivingEntity target){
        this.slot=slot;
        this.power=power;
        dimension=p.level().dimension();
        forward=p.getLookAngle();
        side=right(p.getYRot());
        if(target!=null){
            victim=target.getUUID();
            focus=target.getBoundingBox().getCenter();
        }else{
            Vec3 eye=p.getEyePosition();
            focus=p.level().clip(new ClipContext(eye,eye.add(forward.scale(Cultivation.aim(p,24))),
                    ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        }
    }
    private static boolean eligible(ServerPlayer p,LivingEntity mob){
        return Scripture.target(p,mob)&&!mob.isInvisibleTo(p);
    }
    private static boolean clear(ServerPlayer p,Vec3 from,Vec3 to){
        return p.level().clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static LivingEntity acquire(ServerPlayer p){
        // AABB.clip excludes its endpoint. The squared distance below enforces the exact range.
        double range=Cultivation.aim(p,24);
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().normalize().scale(range+.001));
        Vec3 block=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        double nearest=Math.min(range*range,eye.distanceToSqr(block));
        LivingEntity best=null;
        for(LivingEntity mob:p.level().getEntitiesOfClass(LivingEntity.class,new AABB(eye,end).inflate(.01))){
            if(!eligible(p,mob))continue;
            AABB box=mob.getBoundingBox();
            Vec3 entry=box.contains(eye)?eye:box.clip(eye,end).orElse(null);
            if(entry==null||eye.distanceToSqr(entry)>nearest||!p.hasLineOfSight(mob)
                    ||!clear(p,eye,box.getCenter()))continue;
            nearest=eye.distanceToSqr(entry);
            best=mob;
        }
        return best;
    }
    static void start(ServerPlayer p,float power){
        // One cast every 20 ticks, each blade lives for 36 ticks.
        assert END<=2*Scripture.COOLDOWN_TICKS;
        var swords=ACTIVE.computeIfAbsent(p,key->new FlyingSword[3]);
        int slot=swords[0]==null?0:1;
        assert swords[slot]==null;
        swords[slot]=new FlyingSword(p,power,slot,acquire(p));
        swords[slot].broadcast(p,0,new CompoundTag());
    }
    static boolean chase(ServerPlayer p,LivingEntity target,float power){
        if(!eligible(p,target)||p.distanceToSqr(target)>24*24||!p.hasLineOfSight(target))return false;
        var swords=ACTIVE.computeIfAbsent(p,key->new FlyingSword[3]);
        // Keep the two manual-cast slots independent of the automatic follow-up blade.
        if(swords[2]!=null)return false;
        swords[2]=new FlyingSword(p,power,2,target);
        swords[2].broadcast(p,0,new CompoundTag());return true;
    }
    static void disarm(ServerPlayer p){
        var swords=ACTIVE.get(p);
        if(swords==null)return;
        for(var sword:swords){
            if(sword==null||sword.age>CHARGE)continue;
            swords[sword.slot]=null;
            sword.broadcast(p,-1,new CompoundTag());
        }
    }
    static boolean busy(ServerPlayer p){return ACTIVE.containsKey(p);}
    static void tick(ServerPlayer p){
        var swords=ACTIVE.get(p);
        if(swords==null)return;
        for(var sword:swords){
            if(sword==null)continue;
            if(++sword.age>=END||sword.dimension!=p.level().dimension()){
                swords[sword.slot]=null;
                sword.broadcast(p,-1,new CompoundTag());
            }else sword.advance(p);
        }
        if(swords[0]==null&&swords[1]==null&&swords[2]==null)ACTIVE.remove(p);
    }
    private void advance(ServerPlayer p){
        LivingEntity target=victim!=null&&p.serverLevel().getEntity(victim) instanceof LivingEntity living?living:null;
        Vec3 eye=p.getEyePosition();
        if(target!=null&&!p.isSpectator()&&eligible(p,target)&&p.hasLineOfSight(target)
                &&clear(p,eye,target.getBoundingBox().getCenter())&&focus.distanceToSqr(target.getBoundingBox().getCenter())<=16){
            Vec3 center=target.getBoundingBox().getCenter();
            focus=hit(age)?center:focus.lerp(center,.72);
        }else victim=null;
        if(age<RELEASE){
            broadcast(p,age,new CompoundTag());
            return;
        }
        if(age==RELEASE){
            Vec3 grip=finger(eye,forward,side,p.getMainArm()==HumanoidArm.RIGHT?1:-1);
            path=new SwordPath(grip.add(forward.scale(HALF)),forward,side);
            previous=eye;
        }
        Pose pose=path.sample(age,focus);
        boolean landed=false;
        if(victim!=null){
            if(!clear(p,previous,pose.center()))victim=null;
            else if(hit(age)){
                AABB box=target.getBoundingBox();
                Vec3 contact=box.contains(pose.center())?pose.center():
                        box.clip(pose.point(-HALF),pose.point(HALF)).orElse(null);
                if(contact==null||!clear(p,pose.center(),contact)||!clear(p,eye,contact))victim=null;
                else landed=strike(p,target);
            }
        }
        previous=pose.center();
        CompoundTag tag=new CompoundTag();
        if(landed)tag.putBoolean("impact",true);
        vector(tag,"c",pose.center());
        vector(tag,"a",pose.axis());
        vector(tag,"s",pose.side());
        broadcast(p,age,tag);
    }
    private boolean strike(ServerPlayer p,LivingEntity target){
        DamageSource source=p.damageSources().indirectMagic(p,p);
        DamageSource prior=lastHit.get();
        int timer=target.invulnerableTime;
        // Only our own preceding strike may open the vanilla cooldown window.
        boolean follow=prior!=null&&target.getLastDamageSource()==prior&&timer>10&&timer<=20;
        if(follow)target.invulnerableTime=10;
        try{
            if(!target.hurt(source,damage(power,age)))return false;
            lastHit=new WeakReference<>(source);
            return true;
        }finally{
            if(follow&&target.invulnerableTime==10)target.invulnerableTime=timer;
        }
    }
    private static void vector(CompoundTag tag,String key,Vec3 v){
        tag.putDouble(key+"x",v.x);tag.putDouble(key+"y",v.y);tag.putDouble(key+"z",v.z);
    }
    private void broadcast(ServerPlayer p,int age,CompoundTag tag){
        tag.putInt("swordSlot",slot);
        tag.putInt("sword",p.getId());
        tag.putInt("age",age);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(tag));
    }
}
