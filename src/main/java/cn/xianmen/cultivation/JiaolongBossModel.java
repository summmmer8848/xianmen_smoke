package cn.xianmen.cultivation;

import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class JiaolongBossModel extends GeoModel<JiaolongBoss> {
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(
        "xianmen_cultivation", "geo/jiaolong_c.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "xianmen_cultivation", "textures/entity/jiaolong_c.png");
    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
        "xianmen_cultivation", "animations/jiaolong_c.animation.json");

    @Override
    public ResourceLocation getModelResource(JiaolongBoss animatable) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(JiaolongBoss animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(JiaolongBoss animatable) {
        return ANIMATIONS;
    }
}
