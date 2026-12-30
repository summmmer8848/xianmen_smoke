package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The server accepts only discrete presses. Vanilla attack damage is resolved at contact. */
final class GlaiveCombo {
    private record Active(GlaiveSequence combo, ItemStack weapon, int slot, int ownerId,
                          net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
        boolean matches(ServerPlayer p){
            return p.getId()==ownerId && p.level().dimension()==dimension && p.getInventory().selected==slot
                    && p.getMainHandItem()==weapon;
        }
    }
    private static final Map<UUID,Active> ACTIVE=new HashMap<>();
    static boolean isGlaive(ItemStack stack){
        return stack.getItem() instanceof PolearmItem
            && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("moon_glaive");
    }
    private static boolean allowed(ServerPlayer p){
        if(!p.isAlive()||p.isSpectator()||p.isUsingItem()||!isGlaive(p.getMainHandItem()))return false;
        var d=Cultivation.data(p);
        return !Cultivation.locked(p)&&!Practice.breathing(d)&&(d.getInt("martial")<=0||d.getDouble("qi")>=1);
    }
    static void input(ServerPlayer p,int id){
        if(!allowed(p))return;
        long now=p.level().getGameTime();
        Active a=ACTIVE.get(p.getUUID());
        if(a==null||!a.matches(p)){
            a=new Active(new GlaiveSequence(),p.getMainHandItem(),p.getInventory().selected,p.getId(),p.level().dimension());
            ACTIVE.put(p.getUUID(),a);
        }
        if(a.combo.press(now,id))send(p,a.combo.stage);
    }
    static void tick(ServerPlayer p){
        Active a=ACTIVE.get(p.getUUID());
        if(a==null)return;
        long now=p.level().getGameTime();
        GlaiveSequence s=a.combo;
        // Normal timeout only forgets the server combo. The last client clip may
        // still be playing after a network stall. Explicit interruption cancels it.
        if(s.expired(now)){clear(p);return;}
        if(!a.matches(p)||!allowed(p)){
            clear(p);
            send(p,0);
            return;
        }
        if(s.impact(now))strike(p,s);
        if(s.advance(now))send(p,s.stage);
    }
    private static void strike(ServerPlayer p,GlaiveSequence s){
        var primary=p.level().getEntity(s.target);
        Vec3 look=p.getLookAngle();
        if(primary instanceof LivingEntity target && Scripture.target(p,target)
                && !p.isAlliedTo(target) && p.canInteractWithEntity(target,0) && p.hasLineOfSight(target)
                && target.getBoundingBox().getCenter().subtract(p.getEyePosition()).dot(look)>0){
            float before=target.getHealth()+target.getAbsorptionAmount();
            p.attack(target);
            if(s.stage==4&&target.getHealth()+target.getAbsorptionAmount()<before)target.push(look.x*.55,.28,look.z*.55);
        }
        if(s.stage!=4||!isGlaive(p.getMainHandItem()))return;
        Vec3 flat=Vec3.directionFromRotation(0,p.getYRot());
        Vec3 right=new Vec3(-flat.z,0,flat.x);
        float damage=(float)(p.getAttributeValue(Attributes.ATTACK_DAMAGE)*1.25);
        for(LivingEntity target:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(4,1,4))){
            if(target==primary||!Scripture.target(p,target)||p.isAlliedTo(target)
                    ||!p.canInteractWithEntity(target,0)||!p.hasLineOfSight(target))continue;
            Vec3 delta=target.position().subtract(p.position());
            double forward=delta.dot(flat);
            if(forward<.25||forward>4.1||Math.abs(delta.dot(right))>1.65)continue;
            if(target.hurt(p.damageSources().playerAttack(p),damage))target.push(flat.x*.55,.28,flat.z*.55);
        }
    }
    private static void send(ServerPlayer p,int stage){
        CompoundTag tag=new CompoundTag();
        tag.putInt("glaiveCombo",p.getId());tag.putInt("stage",stage);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(tag));
    }
    static boolean busy(ServerPlayer p){return ACTIVE.containsKey(p.getUUID());}
    static void clear(ServerPlayer p){ACTIVE.remove(p.getUUID());}
}

