package xianmen.hanart.mixin;

import java.util.BitSet;
import net.caffeinemc.mods.sodium.client.model.light.data.*;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xianmen.hanart.HanArt;

// HanArt's large angled leaves extend beyond the block. Use Minecraft's own
// shape and light calculation there. This hook is absent without Sodium.
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.model.light.smooth.SmoothLightPipeline",remap=false)
abstract class Canopy {
    @Shadow @Final private LightDataAccess lightCache;
    @Unique private VanillaFace hanart$face;
    @Unique private int[] hanart$vertices;
    @Unique private float[] hanart$dims;
    @Unique private BitSet hanart$flags;
    @Unique private boolean hanart$fallback;

    @Inject(method="calculate(Lnet/caffeinemc/mods/sodium/client/model/quad/ModelQuadView;Lnet/minecraft/core/BlockPos;Lnet/caffeinemc/mods/sodium/client/model/light/data/QuadLightData;Lnet/minecraft/core/Direction;Lnet/minecraft/core/Direction;ZZ)V",at=@At("HEAD"),cancellable=true,require=0)
    private void hanart$canopy(ModelQuadView quad,BlockPos pos,QuadLightData out,Direction cull,Direction face,boolean shade,boolean enhanced,CallbackInfo ci) {
        if(!HanArt.enabled || hanart$fallback || cull!=null || face==null) return;
        var world=lightCache.getLevel();
        var state=world.getBlockState(pos);
        if(!state.is(Blocks.OAK_LEAVES) && !state.is(Blocks.SPRUCE_LEAVES)) return;
        if(hanart$face==null) {
            try {
                var ctor=Class.forName("net.minecraft.client.renderer.block.ModelBlockRenderer$AmbientOcclusionFace").getDeclaredConstructor();
                ctor.setAccessible(true);
                hanart$face=(VanillaFace)ctor.newInstance();
                hanart$vertices=new int[32];
                hanart$dims=new float[12];
                hanart$flags=new BitSet(3);
            } catch(ReflectiveOperationException | RuntimeException e) {
                hanart$fallback=true;
                System.err.println("[HanArt] Falling back to renderer leaf lighting: "+e);
                return;
            }
        }
        for(int i=0;i<4;i++){
            hanart$vertices[i*8]=Float.floatToRawIntBits(quad.sodium$getX(i));
            hanart$vertices[i*8+1]=Float.floatToRawIntBits(quad.sodium$getY(i));
            hanart$vertices[i*8+2]=Float.floatToRawIntBits(quad.sodium$getZ(i));
        }
        var renderer=Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        ((VanillaShape)renderer).hanart$shape(world,state,pos,hanart$vertices,face,hanart$dims,hanart$flags);
        hanart$face.hanart$calculate(world,state,pos,face,hanart$dims,hanart$flags,shade);
        System.arraycopy(hanart$face.hanart$brightness(),0,out.br,0,4);
        System.arraycopy(hanart$face.hanart$map(),0,out.lm,0,4);
        ci.cancel();
    }
}
