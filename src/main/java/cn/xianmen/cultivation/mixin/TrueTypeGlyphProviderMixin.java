package cn.xianmen.cultivation.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import it.unimi.dsi.fastutil.ints.IntSet;
import javax.annotation.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TrueTypeGlyphProvider.class)
abstract class TrueTypeGlyphProviderMixin {
    // Parallel font reloads can share a provider, but FreeType requires exclusive access to its face.
    @Nullable
    @WrapMethod(method = "getGlyph", remap = false)
    private GlyphInfo xianmen$getGlyph(int codePoint, Operation<GlyphInfo> original) {
        synchronized (this) {
            return original.call(codePoint);
        }
    }

    @WrapMethod(method = "getSupportedGlyphs", remap = false)
    private IntSet xianmen$getSupportedGlyphs(Operation<IntSet> original) {
        synchronized (this) {
            return original.call();
        }
    }
}
