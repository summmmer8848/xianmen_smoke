package xianmen.hanart.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import me.pepperbell.continuity.client.util.MathUtil;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import xianmen.hanart.HanArt;

@Mixin(targets="me.pepperbell.continuity.client.processor.simple.RandomSpriteProvider",remap=false)
abstract class Tiles {
    @Shadow protected TextureAtlasSprite[] sprites;
    @Redirect(method="getSprite",at=@At(value="INVOKE",target="Lme/pepperbell/continuity/client/util/MathUtil;mix(IIIII)I"))
    private int hanart$position(int x,int y,int z,int face,int loops) {
        if (sprites.length>0 && sprites[0]!=null && sprites[0].contents().name().getPath().startsWith("block/hanart_ctm/"))
            return HanArt.index(x,y,z,face);
        return MathUtil.mix(x,y,z,face,loops);
    }
}
