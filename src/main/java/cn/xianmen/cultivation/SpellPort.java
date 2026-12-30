package cn.xianmen.cultivation;

import cn.xianmen.core.DaoCatalog;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** Original spell tables with Xianmen's stage, cost, equipment and targeting rules. */
final class SpellPort {
    static final int FIRST=16, COMMAND=1000;
    static final String[] ELEMENTS={"METAL","WOOD","WATER","FIRE","EARTH","WIND","ICE","LIGHTNING","NONE"};
    record Spell(int number,String path,String name,int tier,String element,String mode,String shape,
        int windup,int cooldown,int mana,double maintain,double spellDamage,double physical,int hits,
        int targets,int range,double radius,double lineWidth,int duration,int slow,int slowTicks,int rootTicks,
        double dash,double flight,double heal,int friendRange,int cleanse,double focus,double frontDefense,
        double swordAttack,String condition,Map<String,Double> stats){
        String hint(){
            if(FiveArts.handles(number-1))return tier+" 品 · "+FiveArts.hint(number-1);
            String label=switch(mode){
                case "DASH" -> "身法 · 突进 "+(int)dash+" 格";
                case "CONTROL" -> "控场 · "+range+" 格";
                case "CLEANSE" -> "净化 · 移除 "+cleanse+" 项负面状态";
                case "HEAL" -> "疗愈 · 范围 "+friendRange+" 格";
                case "BUFF" -> "护体 · "+duration/20+" 秒";
                case "HYBRID" -> "攻守兼备 · "+range+" 格";
                default -> "攻伐 · "+hits+" 段 · "+range+" 格";
            };
            return tier+" 品 · "+label;
        }
    }
    static final Spell[] ALL=DaoCatalog.load("spells",Spell[].class);
    static Scripture.Book[] books(Scripture.Book[] original){
        if(original.length!=FIRST)throw new IllegalStateException("Legacy spell numbering");
        var books=Arrays.copyOf(original,FIRST+ALL.length);
        for(int i=0;i<ALL.length;i++){
            var s=ALL[i];
            int element=Arrays.asList(ELEMENTS).indexOf(s.element);
            if(s.number!=i+1||element<0||s.cooldown%20!=0)throw new IllegalArgumentException(s.path);
            int stage=s.tier==1?1:10+(s.tier-2)*4;
            books[FIRST+i]=new Scripture.Book(s.name,s.hint(),stage,
                    Scripture.COST,Scripture.COOLDOWN_SECONDS,element);
        }
        return books;
    }
    static boolean valid(int code){return code>=COMMAND&&code<COMMAND+ALL.length*4;}
    static boolean canStart(ServerPlayer p,int id){
        if(id<FIRST)return true;
        var s=ALL[id-FIRST];
        if(s.condition.equals("GROUNDED")&&!p.onGround()){
            p.displayClientMessage(Component.literal("需落地施术"),true);return false;
        }
        return true;
    }
    private static void effect(LivingEntity p,net.minecraft.core.Holder<MobEffect> type,int duration,int amp){
        if(duration>0)p.addEffect(new MobEffectInstance(type,duration,amp,false,true));
    }
    private static void aid(LivingEntity target,Spell spell,int rank){
        if(spell.heal>0)target.heal((float)(spell.heal*(1+.12*rank)*target.getMaxHealth()*.25));
        if(spell.cleanse>0){
            int left=spell.cleanse;
            for(var fx:List.copyOf(target.getActiveEffects())){
                if(fx.getEffect().value().getCategory()!=MobEffectCategory.HARMFUL)continue;
                if(target.removeEffect(fx.getEffect())&&--left==0)break;
            }
            target.clearFire();
        }
        var stats=spell.stats;
        if(stats.containsKey("FIRE_RESISTANCE"))effect(target,MobEffects.FIRE_RESISTANCE,spell.duration,0);
        if(stats.containsKey("CONTROL_RESISTANCE"))effect(target,MobEffects.MOVEMENT_SPEED,spell.duration,0);
        if(stats.containsKey("PHYSICAL_DEFENSE")||stats.containsKey("SPELL_DEFENSE")||spell.frontDefense>0)
            effect(target,MobEffects.DAMAGE_RESISTANCE,spell.duration,Math.min(2,spell.tier/4));
        if(spell.swordAttack>0||stats.containsKey("CRIT_CHANCE"))effect(target,MobEffects.DAMAGE_BOOST,spell.duration,0);
        if(spell.focus>0||stats.containsKey("CRIT_RESISTANCE"))effect(target,MobEffects.ABSORPTION,spell.duration,0);
    }
    static void release(ServerPlayer p,int id,int rank,Vec3 hand){
        if(FiveArts.handles(id-FIRST)){FiveArts.release(p,id-FIRST,rank);return;}
        Spell s=ALL[id-FIRST];
        var w=p.serverLevel();
        Vec3 eye=p.getEyePosition(),dir=p.getLookAngle(),end=p.position().add(0,1,0);
        if(s.mode.equals("DASH")){
            p.setDeltaMovement(dir.scale(s.dash*.19).add(0,.22,0));p.hurtMarked=true;
            effect(p,MobEffects.SLOW_FALLING,(int)s.flight,0);
            end=hand.add(dir.scale(s.dash));
        }else if(s.mode.equals("HEAL")||s.mode.equals("CLEANSE")||s.mode.equals("BUFF")){
            aid(p,s,rank);
            if(s.friendRange>0)for(var ally:w.players())
                if(ally!=p&&p.isAlliedTo(ally)&&p.distanceToSqr(ally)<=s.friendRange*s.friendRange)aid(ally,s,rank);
        }else{
            if(s.mode.equals("HYBRID"))aid(p,s,rank);
            Vec3 stop=p.pick(Cultivation.aim(p,s.range),1,false).getLocation();
            double radius=Math.max(.6,s.radius),width=Math.max(.55,s.lineWidth);
            var candidates=w.getEntitiesOfClass(LivingEntity.class,new AABB(eye,stop).inflate(radius+1),
                e->Scripture.target(p,e)&&p.hasLineOfSight(e));
            candidates.sort(Comparator.comparingDouble(p::distanceToSqr));
            end=stop;
            for(var mob:candidates){
                var hit=mob.getBoundingBox().inflate(width).clip(eye,stop);
                if(hit.isPresent()){end=hit.get();break;}
            }
            int landed=0;
            for(var mob:candidates){
                var bounds=mob.getBoundingBox();
                if(s.radius>0?!bounds.inflate(radius).contains(end):bounds.inflate(width).clip(eye,stop).isEmpty())continue;
                double strength=Cultivation.values(Cultivation.data(p)).spell();
                // Combine multi-hit power so Minecraft's hurt cooldown does not discard later hits.
                float damage=(float)((s.spellDamage*strength+s.physical*p.getAttributeValue(Attributes.ATTACK_DAMAGE))
                        *s.hits*(1+.12*(rank-1)));
                if(damage<=0||mob.hurt(w.damageSources().indirectMagic(p,p),damage)){
                    if(s.element.equals("FIRE"))mob.igniteForSeconds(2+rank);
                    if(s.slowTicks>0)effect(mob,MobEffects.MOVEMENT_SLOWDOWN,s.slowTicks,Math.max(0,s.slow/20-1));
                    if(s.rootTicks>0)effect(mob,MobEffects.MOVEMENT_SLOWDOWN,s.rootTicks,8);
                }
                if(++landed>=(s.targets>0?s.targets:16))break;
            }
        }
        var data=new CompoundTag();
        data.putInt("castFx",id-FIRST);
        data.putInt("caster",p.getId());
        data.putDouble("x",hand.x);data.putDouble("y",hand.y);data.putDouble("z",hand.z);
        data.putDouble("tx",end.x);data.putDouble("ty",end.y);data.putDouble("tz",end.z);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Channel.View(data));
    }
}
