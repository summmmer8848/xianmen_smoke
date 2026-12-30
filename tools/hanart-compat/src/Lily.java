package xianmen.hanart.mixin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import xianmen.hanart.HanArt;

@Mixin(BlockColors.class)
abstract class Lily {
    @Inject(method="getColor(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;I)I",at=@At("HEAD"),cancellable=true)
    private void hanart$lily(BlockState s,BlockAndTintGetter world,BlockPos pos,int tint,CallbackInfoReturnable<Integer> result) {
        if(HanArt.enabled && s.is(Blocks.LILY_PAD) && world!=null)result.setReturnValue(0x4d993d);
    }
}
