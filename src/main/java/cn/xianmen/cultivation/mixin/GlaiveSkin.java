package cn.xianmen.cultivation.mixin;

import cn.xianmen.cultivation.GlaiveLimbs;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AgeableListModel.class)
abstract class GlaiveSkin {
    @Shadow protected abstract Iterable<ModelPart> headParts();
    @Shadow protected abstract Iterable<ModelPart> bodyParts();
    @Inject(method="renderToBuffer",at=@At("HEAD"),cancellable=true,remap=false)
    private void xianmen$limbs(PoseStack stack,VertexConsumer out,int light,int overlay,int tint,CallbackInfo ci){
        if((Object)this instanceof HumanoidModel<?> m&&!m.young&&GlaiveLimbs.active(m)){
            GlaiveLimbs.draw(m,headParts(),stack,out,light,overlay,tint);
            GlaiveLimbs.draw(m,bodyParts(),stack,out,light,overlay,tint);
            ci.cancel();
        }
    }
}
