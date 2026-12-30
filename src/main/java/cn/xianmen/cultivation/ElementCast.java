package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class ElementCast {
    static final int FIRE=8, ICE=9, STORM=11;
    static final int START=0, PIERCE=1, IMPACT=2, MISS=3, CANCEL=4;
    static final int CHARGE=12, RANGE=24;
    static final double RADIUS=3;
    private static final Map<ServerPlayer,ElementCast> ACTIVE=new WeakHashMap<>();
    private final Set<Integer> pierced=new HashSet<>();
    private final int id,rank;
    private final float power;
    private final Vec3 origin,dir;
    private Vec3 end;
    private int age;
    private double drop;

    static boolean handles(int id){return id==FIRE||id==ICE||id==STORM;}
    static int speed(int id){return id==ICE?4:2;}

    private ElementCast(ServerPlayer p,int id,int rank,float power){
        this.id=id;this.rank=rank;this.power=power;
        origin=p.getEyePosition();
        dir=p.getLookAngle().normalize();
        var ray=clip(p,origin,origin.add(dir.scale(RANGE)));
        end=ray.getLocation();
        if(id==STORM){
            var hits=contacts(p,origin,end);
            if(!hits.isEmpty())end=hits.getFirst().at;
            end=end.subtract(dir.scale(.04));
            var floor=clip(p,end,end.add(0,-6,0));
            if(floor.getType()==HitResult.Type.BLOCK)end=floor.getLocation().add(0,.04,0);
            else if(hits.isEmpty()&&ray.getType()==HitResult.Type.MISS)end=null;
        }
    }

    static void start(ServerPlayer p,int id,int rank,float power){
        cancel(p);
        var cast=new ElementCast(p,id,rank,power);
        if(cast.end==null){
            cast.send(p,MISS,cast.origin.add(cast.dir.scale(RANGE)));
            return;
        }
        ACTIVE.put(p,cast);
        cast.send(p,START,cast.end);
    }
    static void leave(EntityLeaveLevelEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            var d=Cultivation.data(p);
            if(d.contains("chant"))Scripture.cancel(p,d,d.getInt("chant"));
        }
    }
    static void cancel(ServerPlayer p){
        var cast=ACTIVE.remove(p);
        if(cast!=null)cast.send(p,CANCEL,cast.end);
    }

    // Keep the existing chant lock until contact, including the last swept segment.
    static boolean advance(ServerPlayer p,int id){
        var c=ACTIVE.get(p);
        if(c==null||c.id!=id){Scripture.cancel(p,Cultivation.data(p),id);return true;}
        if(!c.step(p))return false;
        ACTIVE.remove(p);
        return true;
    }
    private boolean step(ServerPlayer p){
        if(id==STORM){
            if(++age<CHARGE)return false;
            if(clip(p,origin,end).getType()!=HitResult.Type.MISS){
                Scripture.cancel(p,Cultivation.data(p),id);
                return true;
            }
            burst(p,end);
            return true;
        }
        int speed=speed(id);
        Vec3 from=origin.add(dir.scale(age*speed));
        Vec3 to=origin.add(dir.scale(++age*speed));
        assert age*speed<=RANGE && RANGE%speed==0;
        var block=clip(p,from,to);
        var stop=block.getLocation();
        for(var hit:contacts(p,from,stop)){
            if(id==FIRE){
                burst(p,hit.at);
                return true;
            }
            if(pierced.size()<16&&pierced.add(hit.mob.getId())&&hurt(p,hit.mob)){
                hit.mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,40+rank*12,2));
                send(p,PIERCE,hit.at);
            }
        }
        boolean wall=block.getType()==HitResult.Type.BLOCK;
        if(!wall&&age*speed<RANGE)return false;
        if(wall)stop=stop.subtract(dir.scale(.035));
        if(id==FIRE){
            if(wall)burst(p,stop);
            else send(p,MISS,stop);
        }else{
            var floor=clip(p,stop,stop.add(0,-3,0));
            boolean grounded=floor.getType()==HitResult.Type.BLOCK;
            if(grounded)drop=stop.y-floor.getLocation().y-.035;
            send(p,wall||grounded?IMPACT:MISS,stop);
        }
        return true;
    }

    private static BlockHitResult clip(ServerPlayer p,Vec3 a,Vec3 b){
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    private record Contact(LivingEntity mob,Vec3 at){}
    private List<Contact> contacts(ServerPlayer p,Vec3 a,Vec3 b){
        List<Contact> hits=new ArrayList<>();
        for(var mob:enemies(p,new AABB(a,b).inflate(.3))){
            var box=mob.getBoundingBox().inflate(.18);
            Vec3 hit=box.contains(a)?a:box.clip(a,b.add(dir.scale(.001))).orElse(null);
            if(hit!=null&&clip(p,hit,mob.getBoundingBox().getCenter()).getType()==HitResult.Type.MISS)
                hits.add(new Contact(mob,hit));
        }
        hits.sort(Comparator.comparingDouble(h->a.distanceToSqr(h.at)));
        return hits;
    }
    private static List<LivingEntity> enemies(ServerPlayer p,AABB bounds){
        return p.level().getEntitiesOfClass(LivingEntity.class,bounds,
            e->Scripture.target(p,e));
    }
    private boolean hurt(ServerPlayer p,LivingEntity mob){
        return mob.hurt(p.damageSources().indirectMagic(p,p),power*(id==STORM?1.5f:1));
    }
    private void burst(ServerPlayer p,Vec3 at){
        send(p,IMPACT,at);
        double radius=id==STORM?RADIUS:1.85;
        for(var mob:enemies(p,new AABB(at,at).inflate(radius))){
            Vec3 center=mob.getBoundingBox().getCenter();
            if(mob.getBoundingBox().distanceToSqr(at)>radius*radius
                ||clip(p,at,center).getType()!=HitResult.Type.MISS||!hurt(p,mob))continue;
            if(id==FIRE)mob.igniteForSeconds(2+rank);
            else{
                Vec3 push=new Vec3(center.x-at.x,0,center.z-at.z).normalize().scale(.65);
                mob.push(push.x,.42,push.z);
            }
        }
    }
    private void send(ServerPlayer p,int phase,Vec3 at){
        var tag=new CompoundTag();
        tag.putInt("elementFx",p.getId());
        tag.putInt("spell",id);tag.putInt("phase",phase);
        tag.putString("world",p.level().dimension().location().toString());
        tag.putDouble("x",origin.x);tag.putDouble("y",origin.y);tag.putDouble("z",origin.z);
        tag.putDouble("tx",at.x);tag.putDouble("ty",at.y);tag.putDouble("tz",at.z);
        if(id==ICE&&phase==IMPACT)tag.putDouble("drop",drop);
        if(id==STORM&&phase==IMPACT)
            tag.putDouble("height",clip(p,at,at.add(0,13,0)).getLocation().y-at.y);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(tag));
    }
}
