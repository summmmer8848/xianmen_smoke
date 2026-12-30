package xianmen.hanart.mixin;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xianmen.hanart.HanArt;

@Mixin(value=MultiPartBakedModel.class,priority=1500)
abstract class Leaves {
    // Some renderers reuse the model selection RNG when probing the render layer.
    // HanArt leaf rotations all share one layer. Keep that probe independent.
    @Redirect(method="getQuads",at=@At(value="INVOKE",target="Lnet/minecraft/client/resources/model/BakedModel;getRenderTypes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;)Lnet/neoforged/neoforge/client/ChunkRenderTypeSet;"),require=0)
    private ChunkRenderTypeSet hanart$layer(BakedModel part,BlockState state,RandomSource random,ModelData data) {
        return part.getRenderTypes(state,HanArt.enabled && state!=null && state.is(BlockTags.LEAVES) ? RandomSource.create(0L) : random,data);
    }
}
