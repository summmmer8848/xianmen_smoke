package xianmen.hanart.mixin;

import java.util.List;
import java.util.concurrent.Executor;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SpriteLoader.class)
abstract class Atlas {
    // Legacy stitching uses the common power-of-two factor of the sprite dimensions.
    // Sodium keeps the requested mip count even for HanArt's original 64x65 vine.
    // Detect the current reload's atlas directly, including on the first pack switch.
    @ModifyVariable(method="stitch", at=@At("HEAD"), argsOnly=true, ordinal=0)
    private int hanart$mipLevel(int level, List<SpriteContents> sprites, int requested, Executor executor) {
        if (level > 0) for (SpriteContents s : sprites) {
            if (s.height()==65 && s.width()==64 && s.name().getPath().equals("block/hanart_ctm/vine/inf/2")
                    && s.name().getNamespace().equals("minecraft")) return 0;
        }
        return level;
    }
}
