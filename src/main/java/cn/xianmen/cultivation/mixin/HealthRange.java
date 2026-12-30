package cn.xianmen.cultivation.mixin;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Vanilla's 1024 ceiling truncates 飞升境. Preserve larger values supplied by other mods.
@Mixin(RangedAttribute.class)
abstract class HealthRange {
    @Inject(method="sanitizeValue", at=@At("RETURN"),cancellable=true,remap=false)
    private void xianmen$ceiling(double v,CallbackInfoReturnable<Double> result){
        if(v>1024 && (Object)this==Attributes.MAX_HEALTH.value() && result.getReturnValue()<v)
            result.setReturnValue(Math.max(result.getReturnValue(),Math.min(cn.xianmen.cultivation.Realms.IMMORTAL,v)));
    }
}
