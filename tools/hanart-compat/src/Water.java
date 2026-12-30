package xianmen.hanart.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.particle.WaterDropParticle;
import net.minecraft.client.particle.Particle;
import xianmen.hanart.HanArt;
@Mixin(WaterDropParticle.class)
abstract class Water {
    @Inject(method="<init>",at=@At("RETURN"))
    private void hanart$drop(CallbackInfo ci){
        if(HanArt.enabled) ((Particle)(Object)this).setColor(238/255f,238/255f,238/255f);
    }
}
