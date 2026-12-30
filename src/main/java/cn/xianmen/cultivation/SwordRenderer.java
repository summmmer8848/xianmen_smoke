package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import cn.xianmen.cultivation.SwordPath.Pose;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import org.joml.*;
import static cn.xianmen.cultivation.SwordPath.*;
import static cn.xianmen.cultivation.SwordMotion.*;

final class SwordRenderer {
    private static final ModelResourceLocation MODEL=ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("xianmen","item/feijian"));
    private record Blade(int caster,int slot){}
    private static final Map<Blade,SwordRenderer> ACTIVE=new HashMap<>();
    private final Deque<Pose> history=new ArrayDeque<>();
    private long updated;
    private int age,impactAge=-1;
    private Vec3 impactCenter;
    private static ShaderInstance impactShader;

    static void shaders(RegisterShadersEvent event){
        impactShader=null;
        try{
            var id=ResourceLocation.fromNamespaceAndPath("xianmen","sword_impact");
            event.registerShader(new ShaderInstance(event.getResourceProvider(),id,DefaultVertexFormat.POSITION_TEX_COLOR),
                    shader->{
                        impactShader=shader;
                        org.slf4j.LoggerFactory.getLogger("xianmen/sword").info("sword_impact loaded");
                    });
        }catch(java.io.IOException | RuntimeException ex){
            org.slf4j.LoggerFactory.getLogger("xianmen/sword").error("Cannot load sword_impact",ex);
        }
    }
    private Object world;
    private Pose lastHeld;

    private static final Map<PlayerSkin.Model,PlayerModel<AbstractClientPlayer>> RIGS=new EnumMap<>(PlayerSkin.Model.class);
    static void layers(EntityRenderersEvent.AddLayers event){
        RIGS.clear();
        for(var skin:event.getSkins()){
            boolean slim=skin==PlayerSkin.Model.SLIM;
            RIGS.put(skin,new PlayerModel<>(event.getContext().bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim));
        }
    }
    static void hand(RenderHandEvent event){
        var mc=Minecraft.getInstance();
        var player=mc.player;
        if(player==null||mc.getCameraEntity()!=player||!RIGS.containsKey(player.getSkin().model()))return;
        var motion=CastMotion.current(player);
        boolean main=event.getHand()==InteractionHand.MAIN_HAND;
        if(motion==null||!main&&!motion.twoHands())return;
        if(motion.sword()){
            // The flying sword draws its own arm with the world projection until launch.
            for(int slot=0;slot<3;slot++){
                var sword=ACTIVE.get(new Blade(player.getId(),slot));
                if(sword!=null&&sword.world==player.level()&&sword.age<RELEASE
                        &&player.level().getGameTime()-sword.updated<=3){
                    event.setCanceled(true);
                    return;
                }
            }
            return;
        }
        event.setCanceled(true);
        boolean right=main==(player.getMainArm()==HumanoidArm.RIGHT);
        int sign=right?1:-1;
        Vec3 grip=motion.firstGrip(sign,event.getPartialTick());
        Vec3 aim=grip.subtract(.46*sign,-.48,.04).normalize();
        var stack=event.getPoseStack();
        var buffers=event.getMultiBufferSource();
        firstArm(player,stack,buffers,grip,aim,aim.cross(new Vec3(0,1,0)).normalize(),right,event.getPackedLight());
        if(!event.getItemStack().isEmpty()){
            stack.pushPose();
            stack.translate(grip.x,grip.y,grip.z);
            stack.mulPose(new Quaternionf().rotationTo(0,0,-1,(float)aim.x,(float)aim.y,(float)aim.z));
            mc.gameRenderer.itemInHandRenderer.renderItem(player,event.getItemStack(),
                    right?ItemDisplayContext.FIRST_PERSON_RIGHT_HAND:ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    !right,stack,buffers,event.getPackedLight());
            stack.popPose();
        }
    }

    static void firstArm(AbstractClientPlayer player,PoseStack stack,MultiBufferSource buffers,
                                 Vec3 grip,Vec3 aim,Vec3 side,boolean right,int light){
        var model=RIGS.get(player.getSkin().model());
        if(model==null||player.isInvisible()||Minecraft.getInstance().options.hideGui)return;
        var arm=right?model.rightArm:model.leftArm;
        var sleeve=right?model.rightSleeve:model.leftSleeve;
        stack.pushPose();
        stack.translate(grip.x,grip.y,grip.z);
        Vec3 x=side.scale(-1);
        stack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(
                x.toVector3f(),aim.toVector3f(),x.cross(aim).toVector3f())));
        arm.resetPose();
        arm.visible=true;
        arm.xRot=arm.yRot=arm.zRot=0;
        sleeve.copyFrom(arm);
        sleeve.visible=player.isModelPartShown(right?PlayerModelPart.RIGHT_SLEEVE:PlayerModelPart.LEFT_SLEEVE);
        double offset=(right?-1:1)*(player.getSkin().model()==PlayerSkin.Model.SLIM?.5:1);
        stack.translate(-(arm.x+offset)/16,-(arm.y+10)/16, -arm.z/16);
        var type=RenderType.entityTranslucent(player.getSkin().texture());
        var out=buffers.getBuffer(type);
        arm.render(stack,out,light,OverlayTexture.NO_OVERLAY);
        sleeve.render(stack,out,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    static void register(ModelEvent.RegisterAdditional event){event.register(MODEL);}
    static void clear(){ACTIVE.clear();}
    private static Vec3 vector(CompoundTag tag,String k){
        return new Vec3(tag.getDouble(k+"x"),tag.getDouble(k+"y"),tag.getDouble(k+"z"));
    }
    static void receive(CompoundTag tag){
        var level=Minecraft.getInstance().level;
        int slot=tag.getInt("swordSlot"),age=tag.getInt("age");
        if(slot<0||slot>2)return;
        var blade=new Blade(tag.getInt("sword"),slot);
        if(age<0||level==null){ACTIVE.remove(blade);return;}
        var state=ACTIVE.computeIfAbsent(blade,k->new SwordRenderer());
        if(state.world!=level||age!=state.age+1){
            state.history.clear();
            state.impactAge=-1;
            state.lastHeld=null;
        }
        state.world=level;
        state.updated=level.getGameTime();
        state.age=age;

        if(age>=RELEASE){
            // Launch from the suspended blade, never from the server's hand anchor.
            Pose frame=age==RELEASE&&state.lastHeld!=null
                    ?new Pose(state.lastHeld.point(.24),state.lastHeld.axis(),state.lastHeld.side())
                    :new Pose(vector(tag,"c"),vector(tag,"a"),vector(tag,"s"));
            state.history.addFirst(frame);
            if(impactIndex(age,tag.getBoolean("impact"))>=0){
                state.impactAge=age;
                state.impactCenter=state.history.getFirst().center();
            }
            if(state.history.size()>6)state.history.removeLast();
        }
    }
    static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES||ACTIVE.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null){clear();return;}
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(var it=ACTIVE.entrySet().iterator();it.hasNext();){
            var entry=it.next();
            var state=entry.getValue();
            var entity=mc.level.getEntity(entry.getKey().caster);

            if(state.world!=mc.level||mc.level.getGameTime()-state.updated>3
                    ||!(entity instanceof AbstractClientPlayer caster)||!caster.isAlive()){
                it.remove();continue;
            }
            state.draw(event,caster,partial);
        }
    }
    private static Pose mix(Pose a,Pose b,double f){
        Vec3 axis=a.axis().lerp(b.axis(),f).normalize();
        Vec3 side=a.side().lerp(b.side(),f);
        return new Pose(a.center().lerp(b.center(),f),axis,
                side.subtract(axis.scale(axis.dot(side))).normalize());
    }
    private void draw(RenderLevelStageEvent event,AbstractClientPlayer caster,float partial){
        var mc=Minecraft.getInstance();
        var stack=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        Vec3 camera=event.getCamera().getPosition();
        double time=age+partial;
        float size=(float)(2*HALF*ease(time/(CHARGE+2))*(1-ease((time-LAST-2)/4)));
        if(size<.005f&&age>=RELEASE)return;
        Pose pose;
        if(age<RELEASE){
            boolean first=event.getCamera().getEntity()==caster&&!event.getCamera().isDetached();
            Vec3 eye=first?camera:caster.getEyePosition(partial);
            Vec3 aim=first?new Vec3(event.getCamera().getLookVector()):caster.getViewVector(partial);
            Vec3 side=right(first?event.getCamera().getYRot():caster.getViewYRot(partial));
            Vec3 up=side.cross(aim);
            double draw=ease((time-CHARGE)/(RELEASE-CHARGE));
            int hand=caster.getMainArm()==HumanoidArm.RIGHT?1:-1;
            if(first){
                var motion=CastMotion.current(caster);
                Vec3 grip=displayGrip(eye,aim,side,hand,draw);
                if(motion!=null&&motion.sword())firstArm(caster,stack,buffers,grip.subtract(camera),aim,side,
                        hand==1,mc.getEntityRenderDispatcher().getPackedLightCoords(caster,partial));
            }
            // Roll the guard across the projected blade, perpendicular to the eye offset.
            Vec3 base=first
                    ?eye.add(side.scale(.48*hand)).add(up.scale(.33)).add(aim.scale(.74-.11*draw))
                    :CastMotion.swordPalm(caster,hand,partial).add(up.scale(.49)).add(aim.scale(.28-.12*draw));
            if(first)size*=1.30f;
            Vec3 guard=side.scale(.6).subtract(up.scale(.8));
            pose=new Pose(base.add(aim.scale(size*.5)),aim,guard);
            lastHeld=pose;
            if(size<.005f)return;
        }else{
            var frames=history.iterator();
            pose=frames.next();
            if(age==RELEASE&&lastHeld!=null)pose=mix(lastHeld,pose,ease(partial));
            else if(frames.hasNext())pose=mix(frames.next(),pose,partial);
        }
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        if(age<RELEASE){
            stack.pushPose();
            Vec3 c=pose.center(),x=pose.side(),y=pose.axis();
            stack.translate(c.x,c.y,c.z);
            stack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(
                    x.toVector3f(),y.toVector3f(),x.cross(y).toVector3f())));
            stack.scale(size,size,size);
            stack.translate(-.5,-.5,-.5);
            var model=mc.getModelManager().getModel(MODEL);
            var type=RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
            var out=buffers.getBuffer(type);
            RandomSource random=RandomSource.create(42);
            for(int face=-1;face<6;face++){
                var direction=face<0?null:net.minecraft.core.Direction.from3DDataValue(face);
                for(var quad:model.getQuads(null,direction,random))
                    out.putBulkData(stack.last(),quad,1,1,1,1,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            }
            buffers.endBatch(type);
            stack.popPose();
        }else{
            var glow=RenderType.lightning();
            var out=buffers.getBuffer(glow);
            Vec3 from=pose.point(-size*.5),to=pose.point(size*.5);
            Vec3 width=pose.axis().cross(camera.subtract(pose.center()).normalize());
            if(width.lengthSqr()<.0001){
                width=pose.side();
                Vec3 span=width.cross(pose.axis()).scale(size*.07);
                from=pose.center().subtract(span);
                to=pose.center().add(span);
            }
            width=width.normalize().scale(size/(2*HALF));
            streak(stack,out,from,to,width.scale(.115),8,185,185,90);
            streak(stack,out,from,to,width.scale(.052),25,245,224,185);
            streak(stack,out,from,to,width.scale(.019),112,255,245,245);
            if(history.size()>=2)ribbon(stack,out,pose,partial,camera);
            buffers.endBatch(glow);
        }
        if(impactShader!=null&&impactAge>=0&&age-impactAge<GAP){
            float life=(age+partial-impactAge)/GAP;
            Vec3 toward=camera.subtract(impactCenter);
            Vec3 center=impactCenter.add(toward.normalize().scale(java.lang.Math.min(.53,toward.length()*.4)));
            stack.pushPose();
            stack.translate(center.x,center.y,center.z);
            stack.mulPose(event.getCamera().rotation());
            float radius=impactAge==LAST?1.72f:1.45f;
            var quad=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for(int i=0;i<4;i++){
                float u=i==1||i==2?1:0,v=i>=2?1:0;
                quad.addVertex(stack.last().pose(),(2*u-1)*radius,(2*v-1)*radius,0)
                        .setUv(u,v).setColor(life,impactIndex(impactAge,true),0f,1f);
            }
            stack.popPose();
            var previous=RenderSystem.getShader();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            try{
                RenderSystem.setShader(()->impactShader);
                BufferUploader.drawWithShader(quad.buildOrThrow());
            }finally{
                RenderSystem.setShader(()->previous);
                RenderSystem.depthMask(true);
                RenderSystem.disableBlend();
            }
        }
        stack.popPose();
    }
    private void ribbon(PoseStack stack,VertexConsumer out,Pose head,float partial,Vec3 camera){
        var frames=history.iterator();
        frames.next();
        Pose end=frames.next();
        if(age<FIRST&&history.size()==age-RELEASE+1){
            // Keep the launch and arrival points fixed once the blade starts its first cut.
            Vec3 start=history.getLast().center();
            Vec3 tip=age<=ARRIVE?head.center():history.stream().skip(age-ARRIVE).findFirst().orElseThrow().center();
            Vec3 axis=tip.subtract(start);
            Vec3 toward=camera.subtract(start).normalize();
            Vec3 width=axis.cross(toward);
            if(width.lengthSqr()<.0001){
                // Viewed directly down the path, show a compact end-on flash.
                width=head.side().cross(toward);
                if(width.lengthSqr()<.0001)width=head.axis().cross(toward);
                Vec3 span=toward.cross(width).normalize().scale(.095);
                tip=start.add(span);
                start=start.subtract(span);
            }
            width=width.normalize();
            double fade=1-ease((age+partial-ARRIVE-1)/(FIRST-ARRIVE-1));
            streak(stack,out,start,tip,width.scale(.16),10,195,185,(int)(65*fade));
            streak(stack,out,start,tip,width.scale(.085),32,240,220,(int)(130*fade));
            streak(stack,out,start,tip,width.scale(.035),96,255,240,(int)(250*fade));
        }

        if(age<=ARRIVE)return;
        int step=0;
        while(frames.hasNext()&&age-step>ARRIVE){
            Pose older=frames.next(),tail=mix(older,end,partial);
            int alpha=(int)((1-ease((age+partial-LAST-1)/4))*(155-36*step++));
            strip(stack,out,head,tail,.04,.81,alpha/3);
            strip(stack,out,head,tail,.72,.83,alpha);
            head=tail;
            end=older;
        }
    }
    private static void streak(PoseStack stack,VertexConsumer out,Vec3 from,Vec3 to,Vec3 offset,
                               int red,int green,int blue,int alpha){
        for(int i=0;i<4;i++){
            Vec3 v=(i<2?from:to).add(offset.scale(i==1||i==2?1:-1));
            out.addVertex(stack.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                    .setColor(red,green,blue,i<2?alpha*3/4:alpha);
        }
    }
    private static void strip(PoseStack stack,VertexConsumer out,Pose a,Pose b,double lo,double hi,int alpha){
        for(int i=0;i<4;i++){
            Vec3 v=(i<2?a:b).point(i==1||i==2?hi:lo);
            out.addVertex(stack.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                    .setColor(44,255,227,i<2?alpha:alpha*3/4);
        }
    }
}
