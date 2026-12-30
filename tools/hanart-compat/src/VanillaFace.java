package xianmen.hanart.mixin;
import java.util.BitSet;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.*;

@Mixin(targets="net.minecraft.client.renderer.block.ModelBlockRenderer$AmbientOcclusionFace")
public interface VanillaFace {
    @Accessor("brightness") float[] hanart$brightness();
    @Accessor("lightmap") int[] hanart$map();
    @Invoker("calculate")
    void hanart$calculate(BlockAndTintGetter level,BlockState state,BlockPos pos,Direction face,float[] dims,BitSet flags,boolean shade);
}
