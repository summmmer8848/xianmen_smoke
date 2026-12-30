package cn.xianmen.cultivation;

import com.kltyton.lumenfx.api.client.EffectHandle;
import com.kltyton.lumenfx.api.client.VfxEffects;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.particlefxlib.api.client.Particles;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;

public final class GlaiveComboFx {
    private static final Map<Integer,State> ACTIVE=new HashMap<>();
    private static final class State {
        final AbstractClientPlayer player;
        final int stage;
        final int slot;
        final ItemStack weapon;
        final GlaiveSequence.Clip clip;
        final int start;
        final java.util.ArrayDeque<Integer> pending=new java.util.ArrayDeque<>(3);
        float previous=-1;
        EffectHandle trail;
        GlaiveRig.Pose pose;
        float renderedAge;
        State(AbstractClientPlayer p,int stage){
            player=p;this.stage=stage;clip=GlaiveSequence.clip(stage);start=p.tickCount;
            slot=p.getInventory().selected;
            weapon=p.getMainHandItem().copy();
        }
        int age(){return player.tickCount-start;}
        int side(){return player.getMainArm()==HumanoidArm.RIGHT?1:-1;}
        boolean slim(){return player.getSkin().model()==PlayerSkin.Model.SLIM;}
        GlaiveRig.Pose sample(float age){return GlaiveRig.sample(clip.frame(age),side(),slim());}
        void close(){if(trail!=null)trail.close();}
        boolean valid(){
            return player.isAlive()&&!player.isSpectator()&&GlaiveCombo.isGlaive(player.getMainHandItem())
                    && player.getInventory().selected==slot
                    && player.getMainHandItem().getItem()==weapon.getItem()
                    && age()>=0 && age()<=clip.length();
        }
    }

    public static void press(InputEvent.InteractionKeyMappingTriggered e){
        Minecraft mc=Minecraft.getInstance();
        var p=mc.player;
        if(e.isCanceled()||p==null||mc.getCameraEntity()!=p||p.isSpectator()||!p.isAlive()
                ||!GlaiveCombo.isGlaive(p.getMainHandItem()))return;
        int id=-1;
        if(mc.hitResult instanceof EntityHitResult hit){
            if(!(hit.getEntity() instanceof LivingEntity))return;
            id=hit.getEntity().getId();
        }
        // Block destruction remains vanilla. An air click must not trigger vanilla's miss delay.
        if(!(mc.hitResult instanceof BlockHitResult b && b.getType()==HitResult.Type.BLOCK)){
            e.setCanceled(true);
            e.setSwingHand(false);
        }
        Channel.request(Channel.GLAIVE,id);
    }
    static void receive(net.minecraft.nbt.CompoundTag tag){
        var level=Minecraft.getInstance().level;
        int id=tag.getInt("glaiveCombo"),stage=tag.getInt("stage");
        State old=ACTIVE.get(id);
        if(level!=null&&stage>=1&&stage<=4&&level.getEntity(id) instanceof AbstractClientPlayer p){
            // A stalled frame can deliver several ordered packets in the same tick. Keep
            // presentation local. A delayed sequence must never send extra attacks.
            if(old!=null&&old.player==p&&old.valid()&&old.pending.size()<3){
                int last=old.pending.isEmpty()?old.stage:old.pending.getLast();
                if(stage==last%4+1&&(old.age()<old.clip.length()||!old.pending.isEmpty())){
                    old.pending.addLast(stage);
                    return;
                }
            }
            ACTIVE.put(id,new State(p,stage));
        }else ACTIVE.remove(id);
        if(old!=null)old.close();
    }
    static void clear(){ACTIVE.values().forEach(State::close);ACTIVE.clear();GlaiveLimbs.clear();}
    private static State current(AbstractClientPlayer player){
        State s=ACTIVE.get(player.getId());
        return s!=null&&s.player==player&&s.valid()?s:null;
    }
    private static Vec3 world(AbstractClientPlayer p,Vec3 local){
        double scale=p.getScale()*.9375;
        Vec3 offset=new Vec3(local.x/16,1.501-local.y/16,-local.z/16).scale(scale);
        return p.position().add(offset.yRot(-p.yBodyRot*Mth.DEG_TO_RAD)).add(0,p.isCrouching()?-p.getScale()*.125:0,0);
    }
    private static EffectHandle spawn(String name,Vec3 pos,int seed){
        var key=ResourceLocation.fromNamespaceAndPath("xianmen",name);
        return VfxEffects.hasEffect(key)?VfxEffects.spawn(Minecraft.getInstance().level,key,pos,seed):null;
    }
    static void tick(ClientTickEvent.Post ignored){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null){clear();return;}
        if(mc.isPaused())return;
        for(var it=ACTIVE.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            State s=entry.getValue();
            var p=s.player;
            if(mc.level.getEntity(p.getId())!=p||!s.valid()){s.close();it.remove();continue;}
            if(s.age()>=s.clip.length()&&!s.pending.isEmpty()){
                State next=new State(p,s.pending.removeFirst());
                next.pending.addAll(s.pending);
                s.close();
                entry.setValue(next);
                s=next;
            }
            float frame=s.clip.frame(s.age());
            if(frame==s.previous)continue;
            var blade=s.sample(s.age()).blade();
            Vec3 base=world(p,blade.base()),tip=world(p,blade.tip());
            boolean first=p==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson();
            if(frame>=GlaiveSequence.TRAIL&&s.trail==null){
                s.trail=spawn("glaive_trail",tip,p.getId()+s.start);
                if(s.trail!=null)s.trail.trackRenderSamples();
            }
            if(s.trail!=null){
                s.trail.setFirstPerson(first);
                s.trail.moveTo(tip);
                s.trail.setBladeSegment(base,tip);
            }
            if(s.previous<s.clip.flash()&&frame>=s.clip.flash()){
                // Case MI_DG1_Spark1. Keep the glints on the cutting edge.
                for(int k=0;k<5;k++)Particles.orb().color(0xddecff).size(.065f).life(4)
                        .sizeOverLife(1,.1f).opacityOverLife(.82f,0).spawn(base.lerp(tip,k*.25));
            }
            if(s.clip.ground()>0&&s.previous<s.clip.ground()&&frame>=s.clip.ground()){
                Vec3 ray=new Vec3(tip.x,p.getY()+1.1,tip.z);
                var hit=mc.level.clip(new ClipContext(ray,ray.add(0,-2.6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                if(hit.getType()==HitResult.Type.BLOCK)
                    spawn(s.stage==4?"glaive_slam":"glaive_ground",hit.getLocation().add(0,.025,0),p.getId()+s.start);
            }
            s.previous=frame;
        }
    }
    private static void joint(ModelPart part,GlaiveRig.Joint j){
        Vec3 v=j.pivot();
        part.setPos((float)v.x,(float)v.y,(float)v.z);
        Vector3f e=j.angles();
        part.setRotation(e.x,e.y,e.z);
    }
    public static boolean apply(PlayerModel<?> m,AbstractClientPlayer player,float partial){
        State s=current(player);
        if(s==null){
            if(!(player.getVehicle() instanceof cn.xianmen.core.Linghe bird))return false;
            boolean slim=player.getSkin().model()==PlayerSkin.Model.SLIM;
            var riding=CranePose.sample(m,bird,partial,slim,player.isUsingItem()||player.swinging||CastMotion.current(player)!=null);
            return bindPose(m,riding,true,slim);
        }
        s.renderedAge=s.age()+partial;
        var pose=s.pose=s.sample(s.renderedAge);
        return bindPose(m,pose,s.side()==1,s.slim());
    }
    private static boolean bindPose(PlayerModel<?> m,GlaiveRig.Pose pose,boolean right,boolean slim){
        joint(m.head,pose.head());joint(m.body,pose.body());
        double offset=slim?.5:1;
        joint(m.rightArm,(right?pose.main():pose.other()).mount(-offset));
        joint(m.leftArm,(right?pose.other():pose.main()).mount(offset));
        joint(m.rightLeg,(right?pose.frontLeg():pose.otherLeg()).mount(0));
        joint(m.leftLeg,(right?pose.otherLeg():pose.frontLeg()).mount(0));
        GlaiveLimbs.bind(m,pose,right);
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);m.rightSleeve.copyFrom(m.rightArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
        return true;
    }
    public static boolean held(AbstractClientPlayer p,ItemStack item,PoseStack stack,MultiBufferSource out,int light){
        State s=current(p);
        if(s==null||s.pose==null||!GlaiveCombo.isGlaive(item))return false;
        stack.pushPose();
        stack.scale(1/16f,1/16f,1/16f);
        GlaiveRender.draw(p,item,s.stage,s.renderedAge,s.pose.blade(),s.side(),s.slim(),false,stack,out,light);
        stack.popPose();
        return true;
    }
    static void hand(RenderHandEvent e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.player==null||mc.getCameraEntity()!=mc.player||e.getHand()!=InteractionHand.MAIN_HAND)return;
        if(!GlaiveCombo.isGlaive(e.getItemStack()))return;
        State s=current(mc.player);
        if(s==null)return;
        e.setCanceled(true);
        float age=s.age()+e.getPartialTick();
        var pose=s.sample(age);
        double support=GlaiveRig.supportWeight(s.clip.frame(age));
        var blade=pose.blade().firstPerson(s.side(),support);
        GlaiveLimbs.hands(mc.player,pose,blade,s.side(),support,e.getPoseStack(),e.getMultiBufferSource(),e.getPackedLight());
        GlaiveRender.draw(mc.player,e.getItemStack(),s.stage,age,blade,s.side(),s.slim(),true,
                e.getPoseStack(),e.getMultiBufferSource(),e.getPackedLight());
    }
}

