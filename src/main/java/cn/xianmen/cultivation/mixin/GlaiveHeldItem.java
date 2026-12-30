package cn.xianmen.cultivation.mixin;

import cn.xianmen.cultivation.GlaiveComboFx;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class GlaiveHeldItem {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true,remap=false)
    private void xianmen$grip(LivingEntity entity,ItemStack item,ItemDisplayContext context,HumanoidArm arm,
                              PoseStack pose,MultiBufferSource out,int light,CallbackInfo ci){
        if(entity instanceof AbstractClientPlayer p&&cn.xianmen.cultivation.DuelPose.casting(p)){ci.cancel();return;}
        if(entity instanceof AbstractClientPlayer player && arm==player.getMainArm()
                && GlaiveComboFx.held(player,item,pose,out,light))ci.cancel();
    }
}
