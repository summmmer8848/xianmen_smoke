package cn.xianmen.cultivation.mixin;

import cn.xianmen.cultivation.CastMotion;
import cn.xianmen.cultivation.GlaiveComboFx;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class CastArmPose {
    @org.spongepowered.asm.mixin.Unique private boolean xianmen$posed;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("HEAD"),remap=false)
    private void xianmen$release(LivingEntity entity,float walk,float stride,float time,float yaw,float pitch,CallbackInfo ci){
        if(!xianmen$posed)return;
        var model=(PlayerModel<?>)(Object)this;
        cn.xianmen.cultivation.GlaiveLimbs.release(model);
        model.head.resetPose();model.body.resetPose();
        model.rightArm.resetPose();model.leftArm.resetPose();
        model.rightLeg.resetPose();model.leftLeg.resetPose();
        xianmen$posed=false;
    }
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"),remap=false)
    private void xianmen$cast(LivingEntity entity,float walk,float stride,float time,float yaw,float pitch,CallbackInfo ci){
        // PlayerRenderer also calls setupAnim with zero time when drawing a vanilla first-person arm.
        if(time>0&&entity instanceof AbstractClientPlayer player)
            CastMotion.apply((PlayerModel<?>)(Object)this,player,Math.clamp(time-player.tickCount,0f,1f));
        if(time>0&&entity instanceof AbstractClientPlayer player)
            xianmen$posed=cn.xianmen.cultivation.DuelPose.apply((PlayerModel<?>)(Object)this,player,Math.clamp(time-player.tickCount,0f,1f))
                    ||GlaiveComboFx.apply((PlayerModel<?>)(Object)this,player,Math.clamp(time-player.tickCount,0f,1f));
    }
}
