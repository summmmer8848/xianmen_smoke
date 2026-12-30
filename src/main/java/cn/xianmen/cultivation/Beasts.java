package cn.xianmen.cultivation;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class Beasts {
    enum Form { ANTLERS, CARAPACE, FINS, PLUMES, HALO }
    record Spirit(String name,int tier,int element,Form form){}
    static final int[] COLOR={0xffdb85,0x80e6ad,0x6bcdec,0xff875d,0xe4b87a,0x85ebd3,0xb2e4ff,0xd5a5ff};
    static final Map<EntityType<?>,Spirit> KIN=Map.ofEntries(
        Map.entry(EntityType.ZOMBIE,new Spirit("青木山魈",1,1,Form.ANTLERS)),
        Map.entry(EntityType.HUSK,new Spirit("黄沙魃",2,4,Form.HALO)),
        Map.entry(EntityType.SKELETON,new Spirit("白骨巡狩",1,0,Form.ANTLERS)),
        Map.entry(EntityType.STRAY,new Spirit("寒川巫骨",2,6,Form.PLUMES)),
        Map.entry(EntityType.BOGGED,new Spirit("泽中药傀",2,1,Form.HALO)),
        Map.entry(EntityType.SPIDER,new Spirit("赤背蛛妖",1,3,Form.CARAPACE)),
        Map.entry(EntityType.CAVE_SPIDER,new Spirit("寒玉蛛母",3,6,Form.CARAPACE)),
        Map.entry(EntityType.CREEPER,new Spirit("紫霄雷貘",2,7,Form.ANTLERS)),
        Map.entry(EntityType.SLIME,new Spirit("玄泥精",1,4,Form.CARAPACE)),
        Map.entry(EntityType.ENDERMAN,new Spirit("太虚夜行",5,7,Form.HALO)),
        Map.entry(EntityType.PHANTOM,new Spirit("青岚翼蛇",3,5,Form.PLUMES)),
        Map.entry(EntityType.DROWNED,new Spirit("沧江水鬼",2,2,Form.FINS)),
        Map.entry(EntityType.GUARDIAN,new Spirit("镇海鳞蛟",4,2,Form.FINS)),
        Map.entry(EntityType.BLAZE,new Spirit("焚天离鸦",5,3,Form.PLUMES)),
        Map.entry(EntityType.GHAST,new Spirit("浮空蜃灵",5,5,Form.FINS)),
        Map.entry(EntityType.HOGLIN,new Spirit("金鬃狌",4,0,Form.ANTLERS)),
        Map.entry(EntityType.MAGMA_CUBE,new Spirit("熔岩兽",4,3,Form.CARAPACE)),
        Map.entry(EntityType.WITHER_SKELETON,new Spirit("冥火战将",6,3,Form.HALO)),
        Map.entry(EntityType.PIGLIN,new Spirit("玄金獠妖",3,0,Form.ANTLERS)),
        Map.entry(EntityType.PILLAGER,new Spirit("逐风妖弩",3,5,Form.PLUMES))
    );
    static cn.xianmen.core.DaoCatalog.Appearance skin(LivingEntity mob){
        String movement=switch(KIN.get(mob.getType()).form){
            case PLUMES -> "fly";
            case FINS -> mob.getType()==EntityType.GUARDIAN?"swim":"amphibious";
            default -> "ground";
        };
        var all=cn.xianmen.core.DaoCatalog.BEASTS;
        int key=Math.floorMod(mob.getUUID().hashCode(),all.size());
        for(int i=0;i<all.size();i++){
            var v=all.get((key+i)%all.size());
            if(v.motion().equals(movement)||v.motion().equals("fly_swim")&&!movement.equals("ground"))return v;
        }
        return all.get(key);
    }
    static void spawn(FinalizeSpawnEvent event){
        var mob=event.getEntity();
        if(event.getSpawnType()!=MobSpawnType.NATURAL&&event.getSpawnType()!=MobSpawnType.CHUNK_GENERATION
            &&event.getSpawnType()!=MobSpawnType.PATROL&&event.getSpawnType()!=MobSpawnType.SPAWNER)return;
        if(!mob.hasCustomName()&&KIN.containsKey(mob.getType())&&mob.getRandom().nextInt(10)==0)mob.addTag("xianmen_spirit");
    }
    static void join(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide||!(event.getEntity() instanceof Mob mob)||!mob.getTags().contains("xianmen_spirit"))return;
        var s=KIN.get(mob.getType());
        if(s==null||mob.getPersistentData().contains("spiritTier"))return;
        mob.getPersistentData().putInt("spiritTier",s.tier);
        mob.setCustomName(Component.literal(skin(mob).name()+" · "+Dao.REALMS[s.tier]).withColor(COLOR[s.element]));
        var health=mob.getAttribute(Attributes.MAX_HEALTH);
        if(health!=null){health.setBaseValue(health.getBaseValue()*(1.35+.25*s.tier));mob.setHealth(mob.getMaxHealth());}
        var damage=mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if(damage!=null)damage.setBaseValue(damage.getBaseValue()+s.tier);
    }
    static void tick(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Mob mob)||(mob.tickCount+mob.getId())%100!=0||
            !(mob.level() instanceof ServerLevel w)||!mob.getTags().contains("xianmen_spirit")||!mob.isAlive()||mob.isNoAi())return;
        var s=KIN.get(mob.getType());var victim=mob.getTarget();
        if(s==null||victim==null||!victim.isAlive()||mob.distanceToSqr(victim)>81||!mob.hasLineOfSight(victim))return;
        switch(s.element){
            case 0 -> mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,55,0));
            case 1 -> mob.heal(s.tier+1);
            case 2 -> victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN,60,0));
            case 3 -> victim.igniteForSeconds(2);
            case 4 -> mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,50,0));
            case 5 -> mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,70,1));
            case 6 -> victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,45,0));
            case 7 -> victim.hurt(w.damageSources().indirectMagic(mob,mob),2);
        }
        w.sendParticles(s.element==3?ParticleTypes.FLAME:s.element==6?ParticleTypes.SNOWFLAKE:ParticleTypes.ENCHANTED_HIT,
                        mob.getX(),mob.getY(.75),mob.getZ(),8,.34,.25,.34,.035);
    }
    static void drops(LivingDropsEvent event){
        var mob=event.getEntity();var s=KIN.get(mob.getType());
        if(s==null||!mob.getTags().contains("xianmen_spirit")||!(event.getSource().getEntity() instanceof ServerPlayer p))return;
        int item=switch(s.element){case 5->15;case 6->14;case 7->8;default->9+s.element;};
        for(int id:new int[]{item,5})event.getDrops().add(new ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),
            new ItemStack(Relics.ALL.get(id).get(),id==5?1+s.tier:1)));
        var meat=new ItemStack(Items.COOKED_BEEF);
        meat.set(DataComponents.CUSTOM_NAME,Component.literal("妖兽精肉 · 引灵 "+s.tier*10));
        CustomData.update(DataComponents.CUSTOM_DATA,meat,t->t.putInt("xianmen_beast_tier",s.tier));
        event.getDrops().add(new ItemEntity(mob.level(),mob.getX(),mob.getY(),mob.getZ(),meat));
    }
    static void eat(LivingEntityUseItemEvent.Finish event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator()
                ||p.hasInfiniteMaterials()||Cultivation.locked(p))return;
        var food=event.getItem();
        if(!food.is(Items.COOKED_BEEF))return;
        int tier=food.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("xianmen_beast_tier");
        if(tier<1||tier>6)return;
        var d=Cultivation.data(p);
        Practice.external(d,Practice.pair(d),tier*10);
        String message="妖兽精肉 · 引灵 "+tier*10;
        if(d.getBoolean("open"))Cultivation.sync(p,d,message);
        else p.displayClientMessage(Component.literal(message),true);
    }
}
