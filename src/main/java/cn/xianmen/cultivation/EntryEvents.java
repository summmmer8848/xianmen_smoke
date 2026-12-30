package cn.xianmen.cultivation;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import static cn.xianmen.cultivation.Entries.has;
import static cn.xianmen.cultivation.Cultivation.data;

final class EntryEvents {
    private EntryEvents(){}
    static void install(IEventBus mod,IEventBus game){
        ChestFortune.register(mod);
        game.addListener(EntryEvents::animal);
        game.addListener(EntryEvents::damage);
        game.addListener(EntryTriggers::dealt);
        game.addListener(EventPriority.LOW,EntryTriggers::collect);
        game.addListener(EventPriority.LOW,EntryEvents::loot);
        game.addListener(EventPriority.LOW,EntryEvents::harvest);
    }
    private static void animal(LivingChangeTargetEvent e){
        if(e.getEntity() instanceof Animal&&e.getNewAboutToBeSetTarget() instanceof ServerPlayer p
                &&e.getEntity().getLastHurtByMob()!=p&&has(data(p),"friend"))
            e.setNewAboutToBeSetTarget(null);
        else if(e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy&&e.getNewAboutToBeSetTarget() instanceof ServerPlayer p)
            EntryTriggers.targeted(p);
    }
    static void defeat(ServerPlayer p,DamageSource source){
        var d=data(p);
        if(Entries.pending(d))return;
        var hand=p.getMainHandItem();
        String key=source.is(DamageTypes.TRIDENT)?"polearm":source.is(DamageTypeTags.IS_PROJECTILE)?"archery":
            source.is(DamageTypes.INDIRECT_MAGIC)||source.is(DamageTypes.MAGIC)?"strange":
            hand.isEmpty()?"fist":(hand.getItem() instanceof TridentItem||hand.getItem() instanceof PolearmItem)?"polearm":
            hand.is(ItemTags.SWORDS)?"sword":hand.is(ItemTags.AXES)?"axe":"strange";
        d.putInt(key,d.getInt(key)+1);EntryBonuses.earn(d,5);
    }
    private static void damage(LivingDamageEvent.Pre event){
        DamageSource source=event.getSource();
        if(!(source.getEntity() instanceof ServerPlayer p)||event.getEntity()==p||event.getNewDamage()<=0
                ||source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        var d=data(p);
        if(Entries.pending(d))return;
        var target=event.getEntity();
        var hand=p.getMainHandItem();
        boolean melee=source.is(DamageTypes.PLAYER_ATTACK);
        boolean spell=source.is(DamageTypes.INDIRECT_MAGIC)||source.is(DamageTypes.MAGIC);
        boolean solo=melee&&(has(d,"lonely")||has(d,"lone"))&&p.serverLevel().players().stream().noneMatch(
            q->q!=p&&q!=target&&q.isAlive()&&!q.isSpectator()&&q.distanceToSqr(p)<256);
        int bonus=EntryBonuses.damage(d,melee,spell,melee&&hand.is(ItemTags.SWORDS),
                p.level().getGameTime()<d.getLong("battleUntil"),solo,target instanceof Raider);
        double power=event.getNewDamage()*(1+bonus/100.);
        var world=p.serverLevel();
        long now=world.getGameTime();
        // Proc damage belongs to the same hit, without recursively triggering damage or secondary loot.
        int chance=spell?EntryBonuses.resonance(d):0;
        if(chance>0&&now>=d.getLong("resonanceReady")&&p.getRandom().nextInt(100)<chance){
            power+=(has(d,"resonance")?.30:.20)*event.getNewDamage();
            d.putLong("resonanceReady",now+400);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK,target.getX(),target.getY(.5),target.getZ(),22,.45,.65,.45,.08);
        }
        if(has(d,"swordspirit")){
            int hits=d.getInt("entryHits");
            if(spell&&hits>=100&&now>=d.getLong("spiritUntil")){
                d.putLong("spiritUntil",now+200);d.putInt("entryHits",0);
            }else if(now>=d.getLong("spiritUntil"))d.putInt("entryHits",Math.min(100,hits+1));
            if(spell&&now<d.getLong("spiritUntil")){
                power+=.10*event.getNewDamage();
                world.sendParticles(ParticleTypes.SWEEP_ATTACK,target.getX(),target.getY(.6),target.getZ(),2,.2,.5,.2,0);
            }
        }
        event.setNewDamage((float)power);
        if(melee&&!p.isCreative()&&has(d,"slip")&&hand.isDamageableItem()&&p.getRandom().nextInt(20)==0)
            hand.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
    }
    static boolean survive(ServerPlayer p,CompoundTag d,LivingDeathEvent e){
        if(Entries.pending(d)||e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                ||e.getSource().is(DamageTypes.GENERIC_KILL))return false;
        long now=p.level().getGameTime();
        boolean once=has(d,"immortal")&&!d.getBoolean("entrySaved")&&now>=d.getLong("immortalReady");
        if(!once&&(!has(d,"flower")||now<d.getLong("flowerReady")))return false;
        e.setCanceled(true);
        if(once){d.putBoolean("entrySaved",true);d.putLong("immortalReady",now+12000);}
        else d.putLong("flowerReady",now+36000);
        p.setHealth(once?1:Math.max(1,p.getMaxHealth()*.3f));
        p.invulnerableTime=20;
        p.serverLevel().sendParticles(ParticleTypes.TOTEM_OF_UNDYING,p.getX(),p.getY(.5),p.getZ(),38,.3,.7,.3,.12);
        p.displayClientMessage(Component.literal(once?"不死小强 · 余寿一息":"青帝遗录 · 绝处逢生"),true);
        return true;
    }
    private static void adjust(ItemEntity drop,ServerPlayer p,int percent){
        var stack=drop.getItem();
        if(!stack.isStackable()||percent==0)return;
        int total=EntryBonuses.adjustDrop(stack.getCount(),stack.getMaxStackSize(),percent,p.getRandom().nextInt(100));
        if(total!=stack.getCount())drop.setItem(stack.copyWithCount(total));
    }
    private static void loot(LivingDropsEvent e){
        if(!(e.getEntity() instanceof Mob)||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        var d=data(p);
        if(Entries.pending(d))return;
        int percent=EntryBonuses.drops(d,e.getEntity() instanceof Animal,e.getEntity() instanceof Raider);
        for(var drop:e.getDrops()){
            var s=drop.getItem();
            boolean tax=has(d,"poor")&&(s.is(Relics.ALL.get(5).get())||s.is(Relics.ALL.get(6).get())||s.is(Relics.ALL.get(7).get()));
            boolean rare=has(d,"recoil")&&s.getRarity()!=net.minecraft.world.item.Rarity.COMMON;
            int loss=(tax||rare)&&!has(d,"badluck")?10:0;
            adjust(drop,p,percent-loss);
        }
        EntryTriggers.soul(e,p,d);
    }
    private static void harvest(BlockDropsEvent e){
        if(!(e.getBreaker() instanceof ServerPlayer p)||p.isCreative()||e.getBlockEntity()!=null)return;
        var state=e.getState();
        boolean harvest=state.getBlock() instanceof CropBlock crop?crop.isMaxAge(state):state.is(BlockTags.CROPS);
        if(!(harvest||state.is(Tags.Blocks.ORES))||!has(data(p),"slip"))return;
        for(var drop:e.getDrops()){
            // Never multiply a silk-touched ore or an intact block that can just be placed again.
            if(!drop.getItem().is(state.getBlock().asItem())&&!drop.getItem().is(Tags.Items.ORES))adjust(drop,p,10);
        }
    }
}
