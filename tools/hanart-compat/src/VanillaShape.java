package xianmen.hanart.mixin;
import java.util.BitSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.*;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ModelBlockRenderer.class)
public interface VanillaShape {
    @Invoker("calculateShape")
    void hanart$shape(BlockAndTintGetter level,BlockState state,BlockPos pos,int[] vertices,Direction face,float[] dims,BitSet flags);
}
