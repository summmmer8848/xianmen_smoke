package cn.xianmen.core;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class LingheRenderer extends EntityRenderer<Linghe> {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath("xianmen","textures/dao/linghe.png");
    private final DaoModel model=DaoModel.get("linghe");

    LingheRenderer(EntityRendererProvider.Context context){
        super(context);
        shadowRadius=.68f;
    }
    @Override public ResourceLocation getTextureLocation(Linghe bird){return TEXTURE;}

    @Override public void render(Linghe bird,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float time=bird.tickCount+partial;
        int fade=bird.clip.startsWith("step_")||bird.previous.startsWith("step_")?3:6;
        float blend=Math.min(1,(time-bird.transition)/fade);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,bird.yBodyRotO,bird.yBodyRot)));
        model.draw(pose,buffers,light,bird.clip,(time-bird.start)/20,Linghe.HEIGHT,
            bird.previous,(time-bird.previousStart)/20,blend*blend*(3-2*blend));
        pose.popPose();
        super.render(bird,yaw,partial,pose,buffers,light);
    }
}
