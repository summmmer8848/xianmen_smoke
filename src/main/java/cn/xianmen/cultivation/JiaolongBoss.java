package cn.xianmen.cultivation;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The ordinary, entity-backed Boss counterpart of the deterministic duel projection.
 * YSM is intentionally not used for this Boss. GeckoLib owns its bones and animation clips.
 */
public final class JiaolongBoss extends PathfinderMob implements GeoEntity {
    public static final DeferredRegister<EntityType<?>> TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, "xianmen_cultivation");
    public static final DeferredHolder<EntityType<?>, EntityType<JiaolongBoss>> TYPE = TYPES.register("jiaolong_c", () ->
        EntityType.Builder.of(JiaolongBoss::new, MobCategory.MONSTER)
            .sized(2.6f, 4.8f)
            .eyeHeight(3.72f)
            .clientTrackingRange(12)
            .updateInterval(1)
            .build("xianmen_cultivation:jiaolong_c"));

    public static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.jiaolong.idle");
    public static final RawAnimation DRIFT = RawAnimation.begin().thenLoop("animation.jiaolong.drift");
    public static final RawAnimation CHARGE = RawAnimation.begin().thenPlay("animation.jiaolong.charge");
    public static final RawAnimation RELEASE = RawAnimation.begin().thenPlay("animation.jiaolong.release");
    public static final RawAnimation HIT = RawAnimation.begin().thenPlay("animation.jiaolong.hit");
    public static final RawAnimation PHASE_TRANSITION = RawAnimation.begin().thenPlay("animation.jiaolong.phase_transition");
    public static final RawAnimation DEATH = RawAnimation.begin().thenPlay("animation.jiaolong.death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int lastHitTick = -1;
    private boolean hitAnimationArmed = true;

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) ->
            event.put(TYPE.get(), createAttributes().build()));
    }

    private static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 480.0)
            .add(Attributes.ATTACK_DAMAGE, 18.0)
            .add(Attributes.MOVEMENT_SPEED, 0.22)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.FOLLOW_RANGE, 48.0)
            .add(Attributes.ARMOR, 12.0);
    }

    private JiaolongBoss(EntityType<? extends JiaolongBoss> type, Level level) {
        super(type, level);
        xpReward = 80;
        GeckoLibUtil.registerSyncedAnimatable(this);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.42));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        var controller = new AnimationController<JiaolongBoss>(this, "jiaolong_main", 5, state -> {
            if (state.isMoving()) {
                return state.setAndContinue(DRIFT);
            }
            return state.setAndContinue(IDLE);
        });
        controller.triggerableAnim("charge", CHARGE)
            .triggerableAnim("release", RELEASE)
            .triggerableAnim("hit", HIT)
            .triggerableAnim("phase_transition", PHASE_TRANSITION)
            .triggerableAnim("death", DEATH);
        controllers.add(controller);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (hurtTime <= 0) {
                hitAnimationArmed = true;
            } else if (hitAnimationArmed) {
                triggerAnim("jiaolong_main", "hit");
                lastHitTick = tickCount;
                hitAnimationArmed = false;
            }
        }
    }

    public void playCharge() {
        triggerAnim("jiaolong_main", "charge");
    }

    public void playRelease() {
        triggerAnim("jiaolong_main", "release");
    }

    public void playPhaseTransition() {
        triggerAnim("jiaolong_main", "phase_transition");
    }

    public void playDeath() {
        triggerAnim("jiaolong_main", "death");
    }
}


