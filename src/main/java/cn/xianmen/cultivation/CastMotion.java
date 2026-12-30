package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import static cn.xianmen.cultivation.ElementCast.*;

public final class CastMotion {
    private static final Map<Integer,CastMotion> ACTIVE=new HashMap<>();
    private final AbstractClientPlayer player;
    private final int id,start,windup,lower,recovery;

    private CastMotion(AbstractClientPlayer player,int id,int ticks){
        this.player=player;
        this.id=id;
        start=player.tickCount;
        windup=ticks;
        lower=sword()?SwordMotion.RELEASE+1:ticks+2;
        recovery=sword()||id==ICE?3:5;
    }
    static void receive(CompoundTag tag){
        var level=Minecraft.getInstance().level;
        int caster=tag.getInt("castMotion"),ticks=tag.getInt("castTicks"),id=tag.getInt("spellId");
        if(id!=6&&!handles(id))return;
        if(ticks<0){
            var old=ACTIVE.get(caster);
            if(old!=null&&old.id==id)ACTIVE.remove(caster);
            return;
        }
        if(level==null||!tag.contains("castTicks",3)||ticks>CHARGE
                ||!(level.getEntity(caster) instanceof AbstractClientPlayer p))return;
        ACTIVE.put(caster,new CastMotion(p,id,ticks));
    }
    static void clear(){ACTIVE.clear();}
    private boolean valid(){
        var level=Minecraft.getInstance().level;
        return level!=null&&level==player.level()&&level.getEntity(player.getId())==player
                &&player.isAlive()&&!player.isSpectator()&&player.tickCount-start<lower+recovery;
    }
    static void tick(ClientTickEvent.Post event){
        ACTIVE.values().removeIf(m->!m.valid());
        SpellInk.tick();
    }
    static CastMotion current(AbstractClientPlayer player){
        var m=ACTIVE.get(player.getId());
        return m!=null&&m.player==player&&m.valid()?m:null;
    }
    boolean sword(){return id==6;}

    boolean twoHands(){return id==FIRE;}

    // Degrees from the sight line. Positive pitch lowers the hand, positive yaw opens it outward.
    private record Pose(float pitch,float yaw){}
    private static final Pose FORWARD=new Pose(0,0);
    private static float ease(float t){return (float)SwordMotion.ease(t);}
    private static Pose pose(int id,float sinceRelease){
        return switch(id){
            case FIRE -> {
                // Both palms push forward together and spread as the flame clears them.
                float t=ease(sinceRelease/2);
                yield new Pose(13-18*t,-15+23*t);
            }
            case ICE -> {
                float recoil=ease(sinceRelease-1);
                yield new Pose(-3+19*recoil,-17+8*recoil);
            }
            case STORM -> {
                float slam=ease(1+sinceRelease/3);
                yield new Pose(-74+99*slam,16-27*slam);
            }
            case 6 -> FORWARD;
            default -> throw new IllegalArgumentException("Unknown arm motion "+id);
        };
    }
    private float weight(float age){
        float lift=sword()?ease(age/1.6f):id==STORM?ease(age/4):1;
        float weight=lift*(1-ease((age-lower)/recovery));
        assert weight>=0&&weight<=1;
        assert age!=windup||weight==1;
        return weight;
    }
    public static void apply(PlayerModel<?> model,AbstractClientPlayer player,float partial){
        var motion=current(player);
        if(motion==null)return;
        float age=player.tickCount-motion.start+partial;
        var pose=pose(motion.id,age-motion.windup);
        float weight=motion.weight(age);
        boolean right=player.getMainArm()==HumanoidArm.RIGHT;
        if(right||motion.twoHands())arm(model,model.rightArm,model.rightSleeve,1,pose,weight);
        if(!right||motion.twoHands())arm(model,model.leftArm,model.leftSleeve,-1,pose,weight);
    }
    private static void arm(PlayerModel<?> model,ModelPart part,ModelPart sleeve,int side,Pose pose,float weight){
        part.xRot=Mth.lerp(weight,part.xRot,model.head.xRot-Mth.HALF_PI+pose.pitch*Mth.DEG_TO_RAD);
        float relativeYaw=Mth.wrapDegrees(model.head.yRot*Mth.RAD_TO_DEG);
        part.yRot=Mth.lerp(weight,part.yRot,(relativeYaw+side*pose.yaw)*Mth.DEG_TO_RAD);
        part.zRot*=1-weight;
        sleeve.copyFrom(part);
    }

    private static Vec3 grip(Pose pose,int side){
        return new Vec3(side*(.31+.005*pose.yaw),-.24-.003*pose.pitch,
                -.91+.005*(Math.abs(pose.yaw)+Math.abs(pose.pitch)));
    }
    Vec3 firstGrip(int side,float partial){
        float age=player.tickCount-start+partial;
        return new Vec3(.51*side,-.51,-.69).lerp(grip(pose(id,age-windup),side),weight(age));
    }

    // Freeze the launch point at release so turning cannot drag a projectile.
    static Vec3 origin(int caster,int id,Vec3 fallback){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(caster) instanceof AbstractClientPlayer p))return fallback;
        int side=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        Pose pose=pose(id,0);
        if(id==FIRE)return palm(p,pose,side).lerp(palm(p,pose,-side),.5);
        return palm(p,pose,side);
    }
    private static Vec3 palm(AbstractClientPlayer p,Pose pose,int side){
        var mc=Minecraft.getInstance();
        if(mc.getCameraEntity()==p&&mc.options.getCameraType().isFirstPerson()){
            Vec3 offset=grip(pose,side),right=SwordPath.right(p.getViewYRot(1)),aim=p.getViewVector(1);
            return p.getEyePosition().add(right.scale(offset.x)).add(right.cross(aim).scale(offset.y)).add(aim.scale(-offset.z));
        }
        return worldPalm(p,pose,side,1);
    }
    static Vec3 swordPalm(AbstractClientPlayer player,int side,float partial){
        return worldPalm(player,FORWARD,side,partial);
    }
    private static Vec3 worldPalm(AbstractClientPlayer p,Pose pose,int side,float partial){
        float body=Mth.rotLerp(partial,p.yBodyRotO,p.yBodyRot);
        float head=Mth.rotLerp(partial,p.yHeadRotO,p.yHeadRot);
        Vec3 shoulder=p.getEyePosition(partial).add(SwordPath.right(body).scale(.293*side*p.getScale()))
                .add(0,-.30*p.getScale(),0);
        Vec3 direction=Vec3.directionFromRotation(p.getViewXRot(partial)+pose.pitch,head+side*pose.yaw);
        return shoulder.add(direction.scale(.59*p.getScale()));
    }
}
