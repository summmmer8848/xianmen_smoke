package cn.xianmen.cultivation;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import static cn.xianmen.cultivation.Cultivation.data;
import static cn.xianmen.cultivation.Entries.has;

/** Server-only effects. World ticks count cooldowns across reconnects, including deaths. */
final class EntryTriggers {
    private EntryTriggers(){}
    static void tick(ServerPlayer p,CompoundTag d){
        if(p.isSpectator())return;
        var world=p.level();
        if(d.getBoolean("entryNight")&&!world.isNight()&&has(d,"dawn")&&world.isDay()){
            long day=world.getDayTime()/24000+1;
            if(d.getLong("entryDawn")!=day){
                p.heal(2);d.putLong("entryDawn",day);
                p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY(.6),p.getZ(),7,.3,.4,.3,.01);
            }
        }
        if(p.tickCount%60==0&&world.isNight()&&has(d,"night")){
            var active=p.getEffect(MobEffects.NIGHT_VISION);
            if(active==null||active.getDuration()<260)
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,340,0,true,false,false));
        }
    }
    static void targeted(ServerPlayer p){
        var d=data(p);
        long now=p.level().getGameTime();
        if(!has(d,"timid")||now<d.getLong("panicReady")||p.getRandom().nextInt(10)!=0)return;
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,60,0));
        d.putLong("panicReady",now+600);
    }
    static void hurt(ServerPlayer p,CompoundTag d,LivingDamageEvent.Post e){
        if(Entries.pending(d)||p.getHealth()<=0)return;
        var world=p.serverLevel();long now=world.getGameTime();
        if(has(d,"anger"))d.putLong("angerUntil",now+100);
        if(has(d,"unity")&&now>=d.getLong("unityReady")){
            int count=d.getInt("unityHits")+1;
            if(count>=20){
                count=0;
                d.putLong("unityUntil",now+100);d.putLong("unityReady",now+1200);
                p.displayClientMessage(Component.literal("归一诀 · 受击减伤一成"),true);
            }
            d.putInt("unityHits",count);
        }
        if(has(d,"disaster")&&e.getSource().getEntity() instanceof Mob enemy&&enemy instanceof Enemy
                &&enemy.distanceToSqr(p)<=64&&p.getRandom().nextInt(10)==0)
            enemy.hurt(p.damageSources().thorns(p),Math.min(8,Math.max(1,e.getNewDamage()*.3f)));
        if(p.getHealth()>=p.getMaxHealth()*.3)return;
        if(has(d,"battle")&&now>=d.getLong("battleReady")){
            d.putLong("battleUntil",now+200);d.putLong("battleReady",now+1200);
            p.displayClientMessage(Component.literal("残躯战意 · 伤害提升十秒"),true);
        }
        if(has(d,"swift")&&now>=d.getLong("swiftReady")){
            d.putLong("swiftReady",now+1200);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,100,1));
            for(var mob:world.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(12),m->m.getTarget()==p)){
                mob.setTarget(null);mob.getNavigation().stop();
            }
        }
    }
    private static void heal(ServerPlayer p,CompoundTag d,double wanted){
        if(wanted<=0||!p.isAlive()||p.getHealth()>=p.getMaxHealth())return;
        long now=p.level().getGameTime();
        if(now>=d.getLong("siphonNext")){
            d.putDouble("siphonPaid",0);d.putLong("siphonNext",now+20);
        }
        double paid=d.getDouble("siphonPaid");
        double amount=Math.min(1-paid,wanted);
        if(amount>0){p.heal((float)amount);d.putDouble("siphonPaid",paid+amount);}
    }
    static void dealt(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||e.getEntity().level().isClientSide())return;
        var target=e.getEntity();
        if(e.getSource().getEntity() instanceof ServerPlayer p&&p!=target&&p.isAlive()){
            var d=data(p);
            if(Entries.pending(d))return;
            long now=p.level().getGameTime();
            var hand=p.getMainHandItem();
            if(e.getSource().is(DamageTypes.PLAYER_ATTACK)&&hand.isDamaged()&&
                    (has(d,"smith")||has(d,"arsenal"))&&p.getRandom().nextInt(10)==0)
                hand.setDamageValue(hand.getDamageValue()-1);
            if(target instanceof Enemy){
                if(has(d,"drain"))d.putLong("drainUntil",now+100);
                else heal(p,d,EntryBonuses.vampire(d)*e.getNewDamage()/100.);
            }
            if((has(d,"bladeOne")||has(d,"bladeTwo"))&&now>=d.getLong("chaseReady")
                    &&FlyingSword.chase(p,target,(float)Math.max(1,Cultivation.values(d).spell()*2))){
                d.putLong("chaseReady",now+100);
                if(has(d,"bladeTwo")){
                    int max=Cultivation.values(d).mana();
                    d.putDouble("mana",Math.min(max,d.getDouble("mana")+.005*max));
                }
            }
            if(target instanceof ServerPlayer opponent&&p.canHarmPlayer(opponent)&&has(d,"insight")&&
                    now>=d.getLong("insightReady")&&p.getRandom().nextInt(20)==0){
                for(int id=6;id<Scripture.BOOKS.length;id++){
                    var book=Scripture.BOOKS[id];
                    if(book.stage()>Math.max(1,Math.min(3,d.getInt("stage")))||Scripture.rawLevel(d,id)>0)continue;
                    d.putInt("book"+id,1);d.putLong("insightReady",now+180L*24000);
                    Cultivation.sync(p,d,"通天之眼 · 领悟"+book.name());break;
                }
            }
        }
        if(target instanceof Enemy&&target.level() instanceof net.minecraft.server.level.ServerLevel level){
            for(var q:level.players()){
                if(!q.isAlive()||q.isSpectator()||q.distanceToSqr(target)>64)continue;
                var d=data(q);
                if(level.getGameTime()<d.getLong("drainUntil")&&has(d,"drain"))
                    heal(q,d,1);
            }
        }
    }
    static void soul(LivingDropsEvent e,ServerPlayer p,CompoundTag d){
        if(!(e.getEntity() instanceof Enemy)||!has(d,"hunter")||p.getRandom().nextInt(20)!=0)return;
        var mob=e.getEntity();
        var stack=Relics.ALL.get(14).toStack();
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("游离灵魄"));
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putBoolean("xianmen_hunted_soul",true));
        var orb=new ItemEntity(mob.level(),mob.getX(),mob.getY(.5),mob.getZ(),stack);
        orb.setDefaultPickUpDelay();e.getDrops().add(orb);
    }
    static void collect(ItemEntityPickupEvent.Pre event){
        var entity=event.getItemEntity();
        if(event.canPickup()==TriState.FALSE||entity.hasPickUpDelay()||!(event.getPlayer() instanceof ServerPlayer p)
                ||p.isSpectator()||!p.isAlive()||entity.getTarget()!=null&&!entity.getTarget().equals(p.getUUID()))return;
        var stack=entity.getItem();
        if(!stack.is(Relics.ALL.get(14).get())||!stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
                .copyTag().getBoolean("xianmen_hunted_soul"))return;
        event.setCanPickup(TriState.FALSE);
        var d=data(p);
        if(Entries.pending(d))return;
        int count=stack.getCount(),max=Cultivation.values(d).mana();
        d.putDouble("mana",Math.min(max,d.getDouble("mana")+count*.02*max));
        for(int id=6;id<Scripture.BOOKS.length;id++){
            String key="cd"+id;
            if(d.getInt(key)>0)d.putInt(key,Math.max(0,d.getInt(key)-20*count));
        }
        d.putInt("spellTime",Math.max(0,d.getInt("spellTime")-20*count));
        p.take(entity,count);entity.discard();Cultivation.meter(p,d,true);
        p.serverLevel().sendParticles(ParticleTypes.SOUL,p.getX(),p.getY(.5),p.getZ(),10,.25,.35,.25,.01);
        p.displayClientMessage(Component.literal("灵魄入体 · 回灵与调息"),true);
    }
}
