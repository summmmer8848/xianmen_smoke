package cn.xianmen.core;

import java.util.EnumSet;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.vehicle.Boat;
import org.joml.Vector3f;

/** A private, articulated map miniature. Never reposes the world player or its renderer. */
final class AtlasAvatar {
    private static final int LIGHT = LightTexture.FULL_BRIGHT, UV = OverlayTexture.NO_OVERLAY;
    // Match the head and torso to preserve the player's proportions in every travel pose.
    private static final float BODY_SCALE = .82f;
    private static final Vector3f KEY = new Vector3f(-.57f, -.48f, .72f).normalize();
    private static final Vector3f FILL = new Vector3f(.59f, .12f, .78f).normalize();
    private static final int INK = 0x272d28, GOLD = 0xffca65, JADE = 0x1d6b62, RED = 0xb23c24;
    private static final TagKey<EntityType<?>> AIRSHIP = mount("atlas_airships");
    private static final TagKey<EntityType<?>> BLADE = mount("atlas_flying_swords");
    private static final ModelPart.Cube UNIT = new ModelPart.Cube(0, 0, -.5f, -.5f, -.5f,
        1, 1, 1, 0, 0, 0, false, 4, 4, EnumSet.allOf(Direction.class));
    private final PlayerModel<?>[] skins = new PlayerModel<?>[2];

    enum Mode {
        WALK(1.02f), HORSE(.93f), BOAT(.98f), SWORD(.99f), AIRSHIP(.91f);
        final float scale;
        Mode(float scale) { this.scale = scale; }
    }

    private static TagKey<EntityType<?>> mount(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("xianmen", id));
    }

    static Mode mode(LocalPlayer p) {
        Entity mount = p.getVehicle();
        if (mount != null) {
            if (mount.getType().is(AIRSHIP)) return Mode.AIRSHIP;
            if (mount.getType().is(BLADE)) return Mode.SWORD;
            if (mount instanceof AbstractHorse) return Mode.HORSE;
            if (mount instanceof Boat boat)
                return boat.isNoGravity() && !boat.isInWater() && !boat.onGround() ? Mode.AIRSHIP : Mode.BOAT;
            return Mode.WALK;
        }
        boolean flying = p.getAbilities().flying || p.isFallFlying()
            || (!p.onGround() && !p.isInWater() && p.hasEffect(MobEffects.SLOW_FALLING));
        if (flying) {
            if (p.isHolding(stack -> stack.is(ItemTags.BOATS) || stack.is(ItemTags.CHEST_BOATS))) return Mode.AIRSHIP;
            if (p.isHolding(stack -> stack.is(ItemTags.SWORDS))) return Mode.SWORD;
        }
        return Mode.WALK;
    }

    private PlayerModel<?> model(PlayerSkin skin) {
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        int index = slim ? 1 : 0;
        if (skins[index] == null) {
            var mesh = PlayerModel.createMesh(CubeDeformation.NONE, slim);
            skins[index] = new PlayerModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot(), slim);
        }
        return skins[index];
    }

    void draw(GuiGraphics g, LocalPlayer player, double x, double y, float partial, float reveal) {
        Mode mode = mode(player);
        var source = player.getVehicle() == null ? player : player.getVehicle();
        float yaw = Mth.rotLerp(partial, source.yRotO, source.getYRot());
        float time = player.tickCount + partial;
        float bob = Mth.sin(time * .105f);
        float stride = player.walkAnimation.speed(partial) * Mth.sin(player.walkAnimation.position(partial));
        if (source instanceof AbstractHorse horse)
            stride = horse.walkAnimation.speed(partial) * Mth.sin(horse.walkAnimation.position(partial));
        float scale = mode.scale * reveal;
        var pose = g.pose();
        g.flush();
        pose.pushPose();
        try {
            pose.translate(x, y, 80);
            pose.scale(scale, scale, 1);
            // Project the direction tip onto the ground, independently of the head animation.
            double angle = Math.toRadians(AtlasView.modelTurn(yaw));
            double radius = mode == Mode.WALK ? 11 : mode == Mode.HORSE ? 20 : 23;
            g.fill(-7, -1, 7, 2, 0x6422160e);
            g.fill(-5, -2, 5, 3, 0x4622160e);
            RenderSystem.enableBlend();
            double tip = radius * Math.cos(angle) * AtlasView.PITCH;
            if (tip < 0) tip += (mode == Mode.WALK ? 26 : 34) * Math.cos(angle);
            InkMap.arrow(g, -radius * Math.sin(angle), tip,
                AtlasView.rotation(yaw), .34f);
            g.flush();
            RenderSystem.setShaderLights(KEY, FILL);
            pose.scale(16, 16, -16 * scale);
            pose.mulPose(Axis.XP.rotation((float)Math.asin(AtlasView.PITCH)));
            pose.mulPose(Axis.YP.rotationDegrees(AtlasView.modelTurn(yaw)));
            if (mode != Mode.WALK) {
                var paint = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(InkMap.Art.LACQUER.texture));
                switch (mode) {
                    case HORSE -> horse(pose, paint, source, stride);
                    case BOAT -> boat(pose, paint, time);
                    case SWORD -> sword(pose, paint, bob);
                    case AIRSHIP -> airship(pose, paint, bob);
                    default -> { }
                }
            }
            var skin = player.getSkin();
            var fabric = g.bufferSource().getBuffer(RenderType.entityCutoutNoCull(skin.texture()));
            rider(pose, fabric, model(skin), player, mode, stride, bob);
            g.flush();
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
        }
    }

    // Model coordinates are sixteenths of a block. Y points down, the bow points toward -Z.
    private static void shift(PoseStack pose, float x, float y, float z) {
        pose.translate(x / 16f, y / 16f, z / 16f);
    }

    private static void layer(PoseStack pose, VertexConsumer fabric, ModelPart base, ModelPart outer,
                              boolean enabled, float angle, float side, float size) {
        pose.pushPose();
        shift(pose, base.x, base.y * .76f, base.z);
        pose.scale(size, size, size);
        pose.translate(-base.x / 16f, -base.y / 16f, -base.z / 16f);
        base.xRot = angle;
        base.zRot = side;
        base.render(pose, fabric, LIGHT, UV);
        if (enabled) {
            outer.copyFrom(base);
            outer.render(pose, fabric, LIGHT, UV);
        }
        pose.popPose();
    }

    private static void rider(PoseStack pose, VertexConsumer v, PlayerModel<?> m, LocalPlayer p,
                              Mode mode, float stride, float bob) {
        boolean saddle = mode == Mode.HORSE, rowing = mode == Mode.BOAT;
        float hip = saddle ? -19 : rowing ? -6 : -9;
        shift(pose, 0, hip - 9, saddle ? 1 : rowing ? 2 : 0);
        float step = mode == Mode.WALK ? stride * .88f : mode == Mode.SWORD ? .38f : 0;
        float legs = rowing ? -1.28f : saddle ? -.53f : 0;
        float spread = saddle ? .62f : rowing ? .12f : .045f;
        float arms = saddle ? -.93f : rowing ? -.84f + .22f * bob : 0;
        float balance = mode == Mode.SWORD ? .64f : mode == Mode.AIRSHIP ? .24f : .12f;
        layer(pose, v, m.leftLeg, m.leftPants, p.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG),
            legs - step, -spread, .77f);
        layer(pose, v, m.rightLeg, m.rightPants, p.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG),
            legs + step, spread, .77f);
        layer(pose, v, m.body, m.jacket, p.isModelPartShown(PlayerModelPart.JACKET), 0, 0, BODY_SCALE);
        layer(pose, v, m.leftArm, m.leftSleeve, p.isModelPartShown(PlayerModelPart.LEFT_SLEEVE),
            arms + step, -balance, .81f);
        layer(pose, v, m.rightArm, m.rightSleeve, p.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE),
            arms - step, balance, .81f);
        layer(pose, v, m.head, m.hat, p.isModelPartShown(PlayerModelPart.HAT), -.18f, 0, BODY_SCALE);
    }

    private static void box(PoseStack pose, VertexConsumer v, int rgb, float x, float y, float z,
                            float width, float height, float depth) {
        pose.pushPose();
        shift(pose, x, y, z);
        pose.scale(width, height, depth);
        UNIT.compile(pose.last(), v, LIGHT, UV, 0xff000000 | rgb);
        pose.popPose();
    }

    private static void horse(PoseStack pose, VertexConsumer v, Entity mount, float step) {
        int coat = mount instanceof Horse horse ? switch (horse.getVariant()) {
            case WHITE -> 0xf4edda;
            case CREAMY -> 0xe0b677;
            case CHESTNUT -> 0xbd6136;
            case BLACK -> 0x393735;
            case GRAY -> 0xa59f99;
            case DARK_BROWN -> 0x674032;
            default -> 0x935438;
        } : 0x93705a;
        for (int side = -1; side <= 1; side += 2) {
            for (int end = -1; end <= 1; end += 2) {
                pose.pushPose();
                shift(pose, side * 3.5f, -11, end * 6);
                pose.mulPose(Axis.XP.rotation(.68f * step * side * end));
                box(pose,v,coat,0,4,0,3,9,3);
                box(pose,v,INK,0,10,0,3.3f,3,3.6f);
                pose.popPose();
            }
        }
        box(pose,v,coat,0,-13,0,10,9,18);
        box(pose,v,INK,0,-10,10,3,11,3);
        box(pose,v,RED,0,-16,1,11,5,10);
        box(pose,v,GOLD,0,-14,1,11.4f,1,10.5f);
        box(pose,v,INK,0,-19,1,9,2,7);
        pose.pushPose();
        shift(pose,0,-15,-7);
        pose.mulPose(Axis.XP.rotation(.48f));
        box(pose,v,coat,0,-4,-1,5,11,6);
        box(pose,v,INK,0,-6,2,3,10,2);
        pose.popPose();
        box(pose,v,coat,0,-23,-13,6,7,8);
        box(pose,v,0x694233,0,-21,-18,5,4,4);
        box(pose,v,GOLD,0,-22,-16,6.5f,6,1);
        for (int side = -1; side <= 1; side += 2) {
            box(pose,v,coat,side*2,-28,-11,1.5f,4,2);
            box(pose,v,INK,side*3,-24,-14,1,1.5f,1.5f);
            box(pose,v,RED,side*3,-22,-11,1,1,10);
        }
        shift(pose,0,-1,0);
    }

    private static void boat(PoseStack pose, VertexConsumer v, float time) {
        box(pose,v,0x603923,0,-1,0,13,3,26);
        box(pose,v,0xcb8943,0,-3,0,12,2,25);
        for (int side = -1; side <= 1; side += 2) {
            box(pose,v,0x8e4929,side*7,-4,0,2,6,28);
            box(pose,v,0xf0b45d,side*7,-7,0,2,1,28);
            box(pose,v,0x8e4929,0,-5,side*14,15,6,3);
            box(pose,v,GOLD,0,-8,side*14,15,1,3);
            pose.pushPose();
            shift(pose,side*7,-6,0);
            pose.mulPose(Axis.YP.rotation(side*(.43f+.24f*Mth.sin(time*.21f))));
            pose.mulPose(Axis.ZP.rotation(.41f*side));
            box(pose,v,0x522e21,side*2,0,0,17,1.3f,1.3f);
            box(pose,v,0xc18440,side*10,0,0,5,1.6f,4);
            pose.popPose();
        }
    }

    private static void sword(PoseStack pose, VertexConsumer v, float bob) {
        shift(pose,0,-6+bob,0);
        box(pose,v,0x0a585a,0,1,0,6,1.7f,26);
        box(pose,v,0x95f5df,0,.65f,-1,7,1,24);
        box(pose,v,0xffffff,0,0,-2,1.6f,1,27);
        box(pose,v,0xcafff7,0,.7f,-15,3.6f,1.1f,6);
        box(pose,v,0xffffff,0,.7f,-19,1.6f,1,3);
        box(pose,v,GOLD,0,0,12,12,3,2);
        box(pose,v,JADE,0,0,16,2,2,7);
        box(pose,v,GOLD,0,0,20,3,3,2);
        box(pose,v,RED,0,1+bob,24,1.4f,1.4f,7);
        for (int side = -1; side <= 1; side += 2)
            box(pose,v,0x8dfbff,side*5,2,6+3*side,1,.75f,16);
    }

    private static void airship(PoseStack pose, VertexConsumer v, float bob) {
        shift(pose,0,-11+bob,0);
        box(pose,v,INK,0,4,0,11,5,31);
        box(pose,v,0xca7b38,0,1,0,14,2,34);
        box(pose,v,GOLD,0,6,0,4,2,28);
        for (int side = -1; side <= 1; side += 2) {
            box(pose,v,JADE,side*7,0,0,2,6,34);
            box(pose,v,GOLD,side*7,-3,0,2,1,34);
            box(pose,v,JADE,0,-2,side*18,12,6,5);
            box(pose,v,GOLD,0,-5,side*18,12,1,5);
            box(pose,v,RED,0,-6,side*21,6,4,3);
            pose.pushPose();
            shift(pose,side*8,1,4);
            pose.mulPose(Axis.ZP.rotation(-.29f*side));
            for (int i=0;i<3;i++) {
                box(pose,v,i==0 ? GOLD : 0x6be2c8,side*(3+i*3),0,i*5,4,1,15-i*3);
            }
            pose.popPose();
        }
        // Stern mast, battened ochre silk, vermilion pennant and hanging lantern.
        box(pose,v,0x673828,0,-17,13,1.6f,36,1.6f);
        for (int i=0;i<4;i++) {
            box(pose,v,0xffe3a0,-1,-11-i*5,13,17-i*2,5,1);
            box(pose,v,0xcb7534,-1,-13-i*5,13,18-i*2,1,1.5f);
        }
        box(pose,v,RED,0,-33,17,1,4,9);
        box(pose,v,GOLD,0,-10,-21,2,5,2);
        box(pose,v,RED,0,-13,-21,4,4,4);
        box(pose,v,GOLD,0,-16,-21,4,1,4);
    }
}
