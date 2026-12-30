package xianmen.hanart.mixin;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import xianmen.hanart.HanArt;
import org.lwjgl.opengl.GL11;

@Mixin(LightTexture.class)
abstract class Light {
    // Under I6 the daylight end of the light map resolves to entry 15, not the
    // average of entries 14 and 15. Preserve the user's brightness setting.
    @ModifyArg(method="turnOnLightLayer",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/systems/RenderSystem;texParameter(III)V"),index=2,require=2)
    private int hanart$light(int filter) {
        return HanArt.enabled ? GL11.GL_NEAREST : filter;
    }
}
