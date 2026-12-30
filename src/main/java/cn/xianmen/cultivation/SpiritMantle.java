package cn.xianmen.cultivation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Physical fittings on existing animated bodies. All sizes below are relative to the host. */
final class SpiritMantle {
    private static final Block[] INLAY={Blocks.GOLD_BLOCK,Blocks.EMERALD_BLOCK,Blocks.PRISMARINE_BRICKS,
        Blocks.REDSTONE_BLOCK,Blocks.CUT_COPPER,Blocks.OXIDIZED_COPPER,Blocks.BLUE_ICE,Blocks.AMETHYST_BLOCK};
    private static final Block BONE=Blocks.SMOOTH_QUARTZ, SHELL=Blocks.POLISHED_BLACKSTONE;
    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final int light;
    private final Block gem;
    private SpiritMantle(RenderLivingEvent.Post<?,?> e,int element){
        pose=e.getPoseStack();buffers=e.getMultiBufferSource();light=e.getPackedLight();gem=INLAY[element];
    }
    static void model(RenderLivingEvent.Pre<?,?> event){
        var mob=event.getEntity();
        if(!mob.hasCustomName()||mob.isInvisible()||!Beasts.KIN.containsKey(mob.getType()))return;
        var skin=Beasts.skin(mob);
        if(!mob.getCustomName().getString().startsWith(skin.name()+" · "))return;
        float partial=event.getPartialTick();
        float speed=mob.walkAnimation.speed(partial);
        String action=mob.deathTime>0?"death":mob.hurtTime>0?"hurt":mob.swinging?"attack":
                speed>.65f?"run":speed>.06f?"walk":"idle";
        float time=switch(action){
            case "death" -> (mob.deathTime+partial)/20;
            case "hurt" -> (mob.hurtDuration-mob.hurtTime+partial)/20;
            case "attack" -> mob.getAttackAnim(partial);
            default -> (mob.tickCount+partial)/20;
        };
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot)));
        cn.xianmen.core.DaoModel.get("beast/"+skin.id()).draw(pose,event.getMultiBufferSource(),
            event.getPackedLight(),action,time,Math.max(mob.getBbHeight(),mob.getBbWidth()*.8f));
        pose.popPose();
        event.setCanceled(true);
    }
    static void draw(RenderLivingEvent.Post<?,?> e){
        var mob=e.getEntity();var s=Beasts.KIN.get(mob.getType());
        if(s==null||!mob.hasCustomName()||mob.isInvisible()||mob.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>48*48)return;
        if(!mob.getCustomName().getString().startsWith(s.name()+" · "))return;
        var f=new SpiritMantle(e,s.element());
        float partial=e.getPartialTick(),t=(mob.tickCount+partial)*.09f;
        var m=f.pose;m.pushPose();
        float yaw=Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot);
        m.mulPose(Axis.YP.rotationDegrees(-yaw));
        float h=mob.getBbHeight(),w=mob.getBbWidth();
        m.scale(w,h,w);
        switch(s.form()){
            case ANTLERS -> {
                m.translate(0,.93,0);
                m.mulPose(Axis.YP.rotationDegrees(yaw-Mth.rotLerp(partial,mob.yHeadRotO,mob.yHeadRot)));
                f.crown(s.tier());
            }
            case CARAPACE -> f.shell();
            case FINS -> f.fins(Mth.sin(t));
            case PLUMES -> f.wings(Mth.sin(t*1.7f));
            case HALO -> f.halo(t);
        }
        m.popPose();
    }
    private void piece(Block block,double x,double y,double z,double dx,double dy,double dz,float roll,float pitch){
        pose.pushPose();pose.translate(x,y,z);
        if(roll!=0)pose.mulPose(Axis.ZP.rotationDegrees(roll));
        if(pitch!=0)pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.scale((float)dx,(float)dy,(float)dz);pose.translate(-.5,-.5,-.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(block.defaultBlockState(),pose,buffers,
            block==gem?0xf000f0:light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    private void crown(int tier){
        piece(gem,0,.05,.445,.16,.067,.08,45,0);
        for(int s:new int[]{-1,1}){
            piece(SHELL,.37*s,.03,0,.22,.09,.24,0,0);
            piece(gem,.51*s,.115,-.06,.13,.23,.14,-s*36,-23);
            piece(BONE,.68*s,.245,-.15,.08,.17,.09,s*8,-26);
            piece(BONE,.48*s,.222,-.12,.07,.12,.08,s*18,-8);
            if(tier>=2)piece(gem,.74*s,.175,-.12,.19,.044,.065,s*18,0);
        }
    }
    private void shell(){
        for(int i=0;i<3;i++){
            double y=.85-i*.095,z=-.25+i*.22,r=.36-i*.054;
            piece(SHELL,0,y,z,r*2,.19,.255,0,-18);
            piece(gem,0,y+.105,z,.13,.065,.175,0,-18);
            for(int s:new int[]{-1,1})piece(i==1?BONE:gem,s*r,y,z,.09,.23,.18,-s*33,-26);
        }
    }
    private void fins(float wave){
        piece(gem,0,.94,-.22,.065,.31,.47,0,-30);
        for(int s:new int[]{-1,1}){
            for(int j=0;j<3;j++)piece(j==1?BONE:gem,(.45+.085*j)*s,.64-.1*j,-.12-j*.105,
                .10,.29,.32,-s*(42+wave*12),-45);
            piece(gem,.32*s,.86,.32,.075,.24,.075,-s*20,-25);
        }
    }
    private void wings(float flap){
        for(int s:new int[]{-1,1}){
            pose.pushPose();pose.translate(.28*s,.70,-.22);
            pose.mulPose(Axis.YP.rotationDegrees((26+flap*19)*s));
            piece(SHELL,.38*s,.05,0,.87,.11,.16,s*14,0);
            for(int j=0;j<5;j++){
                double x=.20+.21*j,y=.04+j*.048;
                piece(j%2==0?gem:BONE,x*s,y-.1,-.06,.21,.38-j*.034,.095,s*(30+j*4),-26);
                piece(gem,x*s,y+.045,.025,.225,.074,.105,s*15,0);
            }
            pose.popPose();
        }
    }
    private void halo(float t){
        for(int j=0;j<12;j++){
            double a=t*.24+j*Math.PI/6;
            piece(j%3==0?gem:BONE,Math.sin(a)*.77,.82+Math.cos(a)*.26,-.43,.31,.039,.073,(float)-Math.toDegrees(a),0);
        }
        for(int s:new int[]{-1,1})piece(gem,.55*s,.53+.025*Mth.sin(t),-.16,.12,.22,.14,s*14,0);
    }
}
