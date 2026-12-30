package cn.xianmen.cultivation;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class JiaolongBossRenderer extends GeoEntityRenderer<JiaolongBoss> {
    public JiaolongBossRenderer(EntityRendererProvider.Context context) {
        super(context, new JiaolongBossModel());
        shadowRadius = 2.15f;
        scaleWidth = 1.45f;
        scaleHeight = 1.45f;
    }
}
