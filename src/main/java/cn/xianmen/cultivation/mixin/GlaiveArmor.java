package cn.xianmen.cultivation.mixin;

import cn.xianmen.cultivation.GlaiveLimbs;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class GlaiveArmor {
    @Inject(method="copyPropertiesTo(Lnet/minecraft/client/model/HumanoidModel;)V",at=@At("TAIL"),remap=false)
    private void xianmen$copy(HumanoidModel<?> target,CallbackInfo ci){
        GlaiveLimbs.copyArmor((HumanoidModel<?>)(Object)this,target);
    }
}
