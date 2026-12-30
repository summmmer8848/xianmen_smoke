package cn.xianmen.cultivation;

import net.minecraft.core.particles.ParticleTypes;
import cn.xianmen.core.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static cn.xianmen.cultivation.Dao.*;
import static cn.xianmen.cultivation.Relics.*;

@Mod("xianmen_cultivation")
public final class Cultivation {
    private static final String KEY="xianmen_dao";
    private static final ResourceLocation MOD=ResourceLocation.fromNamespaceAndPath("xianmen_cultivation","permanent");
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("xianmen_cultivation");
    static final DeferredBlock<Block> STELE=BLOCKS.registerBlock("stele",Block::new,net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(3).noOcclusion().lightLevel(s->8));
    public Cultivation(IEventBus bus){
        ITEMS.registerSimpleBlockItem(STELE);BLOCKS.register(bus);
        NeoForge.EVENT_BUS.addListener(Cultivation::testRoot);
        PolearmItem.register(bus);
        ITEMS.register(bus);
        JiaolongBoss.register(bus);
        bus.addListener(Relics::tab);
        bus.addListener(Channel::init);
        var events=NeoForge.EVENT_BUS;
        DuelServer.init(events);
        events.addListener(Cultivation::login);
        events.addListener(Cultivation::logout);
        events.addListener(Cultivation::respawn);
        events.addListener(Cultivation::tick);
        events.addListener(Cultivation::dodge);
        events.addListener(Cultivation::hit);
        events.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Cultivation::death);
        events.addListener(ElementCast::leave);
        events.addListener(Cultivation::lockUse);
        events.addListener(BookReading::use);
        events.addListener(Cultivation::refillHeld);
        events.addListener(Cultivation::wear);
        events.addListener(Beasts::spawn);
        events.addListener(Beasts::join);
        events.addListener(Beasts::tick);
        events.addListener(Beasts::drops);
        EntryEvents.install(bus,events);
        events.addListener(Beasts::eat);
        events.addListener(Cultivation::attack);
    }
    // NeoForge copies the persisted player subtree on death and dimension recreation.
    static CompoundTag data(ServerPlayer p){
        var all=p.getPersistentData();
        if(!all.contains(Player.PERSISTED_NBT_TAG)) all.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        var saved=all.getCompound(Player.PERSISTED_NBT_TAG);
        if(!saved.contains(KEY)){
            var d=new CompoundTag();
            d.putIntArray("base",new int[]{10,10,10,10,10});
            saved.put(KEY,d);
        }
        var d=saved.getCompound(KEY);
        if(!d.contains("affinity")){
            int old=d.getInt("root");
            d.putInt("affinity",old>0&&old<=5?1<<(old-1):1+p.getRandom().nextInt(255));
            if(old>0)d.putBoolean("seen",true);
            d.remove("root");
        }
        if(!d.contains("body")){
            d.putInt("body",p.getRandom().nextInt(Lineage.Body.values().length));
            int roll=p.getRandom().nextInt(100);
            d.putInt("grade",roll<40?0:roll<70?1:roll<90?2:roll<98?3:4);
            d.putBoolean("demonic",p.getRandom().nextInt(4)==0);
        }
        Practice.migrate(d);
        if(!d.contains("wheelSlots")||!d.contains("manuals"))Loadout.normalize(d,Scripture.BOOKS.length);
        return d;
    }
    static int visible(CompoundTag d){return d.getBoolean("seen")?d.getInt("affinity"):0;}
    static float share(CompoundTag d,int bit){
        int mask=d.getInt("affinity");return (mask&bit)==0?0:1f/Integer.bitCount(mask);
    }
    static void milestone(ServerPlayer p,String key){
        var h=Xianmen.home(p);
        if(h!=null&&!h.school().getBoolean(key)){h.school().putBoolean(key,true);Xianmen.refresh(p);}
    }
    static void testRoot(PlayerInteractEvent.RightClickBlock e){
        if(!e.getLevel().getBlockState(e.getPos()).is(STELE.get()))return;
        e.setCanceled(true);e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||!p.canInteractWithBlock(e.getPos(),0)||!p.level().mayInteract(p,e.getPos()))return;
        var d=data(p);d.putBoolean("seen",true);apply(p,d);meter(p,d,true);milestone(p,"identified");
        int mask=visible(d);var at=e.getPos();
        int[] colors={0xffd249,0x49ec6c,0x359ffe,0xff4422,0xac713e,0x69e7cd,0x9aeaff,0xbb91ff};
        var line=Component.literal("测灵  ");
        int n=Integer.bitCount(mask),k=0;
        for(int j=0;j<ROOTS.length;j++)if((mask&(1<<j))!=0){
            int rgb=colors[j];
            line.append(Component.literal("◆ "+ROOTS[j]+"  ").withColor(rgb));
            var dust=new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f((rgb>>16)/255f,(rgb>>8&255)/255f,(rgb&255)/255f),.83f);
            double dx=p.getX()-at.getX()-.5,dz=p.getZ()-at.getZ()-.5,len=Math.max(.01,Math.hypot(dx,dz));
            double side=(k-(n-1)*.5)*.34;
            for(int y=0;y<7;y++)p.serverLevel().sendParticles(dust,at.getX()+.5+(dx*.42+side*dz)/len,at.getY()+1.08+y*.17,at.getZ()+.5+(dz*.42-side*dx)/len,2,.013,.018,.013,0);
            k++;
        }
        p.displayClientMessage(line,true);
    }
    static void meter(ServerPlayer p,CompoundTag d,boolean force){
        int n=(int)d.getDouble("mana"),max=values(d).mana();
        int level=d.getInt("stage");
        if(!force&&n==d.getInt("shown")&&max==d.getInt("limit")&&level==d.getInt("hudLevel"))return;
        d.putInt("hudLevel",level);
        var view=new CompoundTag();view.putInt("meter",n);view.putInt("limit",max);
        d.putInt("shown",n);d.putInt("limit",max);Channel.send(p,view);
    }
    public static void describe(ServerPlayer p,CompoundTag out){
        var d=data(p);
        out.putInt("body",d.getInt("body"));out.putInt("grade",d.getInt("grade"));out.putBoolean("demonic",d.getBoolean("demonic"));
        out.putInt("stage",d.getInt("stage"));out.putInt("root",visible(d));
        out.putInt("xp",d.getInt("xp"));out.putDouble("mana",d.getDouble("mana"));
        out.putInt("charm",d.getInt("charm"));out.putIntArray("base",d.getIntArray("base"));out.putIntArray("values",effective(d.getIntArray("base"),d.getInt("gear")|d.getInt("held")));
    }
    public static boolean refill(ServerPlayer p,int pct){
        var d=data(p);int limit=values(d).mana();
        if(pct<=0||limit<=d.getDouble("mana")||locked(p))return false;
        d.putDouble("mana",Math.min(limit,d.getDouble("mana")+limit*(pct/100.)));meter(p,d,true);return true;
    }
    static Stats values(CompoundTag d){
        var r=Practice.pair(d);
        var traits=new Lineage(d.getInt("body"),d.getInt("grade"),visible(d),d.getBoolean("demonic"),1,1);
        var gear=traits.boost(equippedStats(r.stage(),effective(d.getIntArray("base"),
                d.getInt("gear")|d.getInt("held")),d.getInt("charm")));
        double speed=gear.speed()+((d.getInt("treasure")&16)!=0?.15:0);
        if(Practice.breathing(d))speed*=.5;
        speed*=EntryBonuses.speed(d);
        var base=new Stats(r.body().power()-1,r.spell(),EntryBonuses.mana(d,r.magic().cap()),
                r.natural()*EntryBonuses.regen(d),EntryBonuses.life(d,r.life()),speed,gear.dodge());
        return Scripture.enhance(d,base);
    }
    public static float medicine(ServerPlayer p){return Entries.has(data(p),"sick")?1.1f:1f;}
    public static int discount(ServerPlayer p){return EntryBonuses.discount(data(p));}
    public static EntryBonuses.Quote tradePrice(ServerPlayer p,String item,int count){
        var d=data(p);var balance=d.getCompound("tradeCredit");
        return EntryBonuses.quote(count,EntryBonuses.discount(d),balance.getInt(item));
    }
    public static void recordTrade(ServerPlayer p,String item,EntryBonuses.Quote paid){
        var d=data(p);var balance=d.getCompound("tradeCredit");
        balance.putInt(item,paid.remainder());d.put("tradeCredit",balance);
    }
    public static int favor(ServerPlayer p,boolean gardener){return EntryBonuses.favor(data(p),gardener);}
    public static int pickedHerbs(ServerPlayer p,int count){
        int chance=EntryBonuses.herbs(data(p));
        return chance>0?EntryBonuses.adjustDrop(count,64,chance,p.getRandom().nextInt(100)):count;
    }
    public static int forgeCost(ServerPlayer p){
        return Entries.has(data(p),"smith")&&p.getRandom().nextInt(5)==0?1:2;
    }
    static double aim(ServerPlayer p,double range){return range*(Entries.has(data(p),"spellintro")?1.05:1);}
    public static void pill(ServerPlayer p,int grade,int flame){
        var d=data(p);
        int dose=flame==1?-12:14-3*grade;
        if(dose>0)dose=(int)Math.round(dose*(1-(Entries.has(d,"antidote")?.30:0)+(Entries.has(d,"pot")?.20:0)));
        int toxin=Math.clamp(d.getInt("toxin")+dose,0,100);
        d.putInt("toxin",toxin);
        p.displayClientMessage(Component.literal("丹毒 "+toxin+" / 100 · 静修效率 -"+(toxin/(Entries.has(d,"antidote")?4.:2.))+"%"),true);
    }
    private static int quality(ItemStack s){
        return Math.clamp(s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("xianmen_grade"),1,4);
    }
    private static void invoke(PlayerInteractEvent.RightClickItem e,int n){
        e.setCanceled(true);e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||locked(p))return;
        if(Practice.breathing(data(p)))return;
        if(n==25){
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,owner)->net.minecraft.world.inventory.ChestMenu.threeRows(id,inv,owner.getEnderChestInventory()),Component.literal("玄铁印 · 随身洞府")));
            return;
        }
        if(!cast(p,"artifact",1,Scripture.COST,Scripture.COOLDOWN_TICKS))return;
        var w=p.serverLevel();var dir=p.getLookAngle();
        if(n==29){
            p.setDeltaMovement(dir.scale(1.4).add(0,.56,0));p.hurtMarked=true;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING,110));
            w.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX(),p.getY(),p.getZ(),18,.4,.3,.4,.08);
        }else{
            var pos=p.getEyePosition().add(dir.scale(3));
            w.sendParticles(ParticleTypes.FLAME,pos.x,pos.y,pos.z,22,1,.35,1,.04);
            for(var m:w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(6),z->Scripture.target(p,z))){
                if(dir.dot(m.position().subtract(p.position()).normalize())<.6||!p.hasLineOfSight(m))continue;
                if(m.hurt(w.damageSources().indirectMagic(p,p),(float)((4+quality(e.getItemStack())*2)*values(data(p)).spell())))
                    m.igniteForSeconds(4);
            }
        }
    }


    private static void refillHeld(PlayerInteractEvent.RightClickItem e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator())return;
        var stack=e.getItemStack();
        var item=stack.getItem();
        int index=-1;
        for(int i=0;i<17;i++)if(item==ALL.get(i).get()){index=i;break;}
        if(index<0||Practice.breathing(data(p))||locked(p))return;
        var d=data(p);
        double cap=values(d).mana(),mana=d.getDouble("mana");
        if(cap<=mana)return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        double restored=Math.min(cap-mana,Math.max(1,cap*.25));
        d.putDouble("mana",mana+restored);
        stack.shrink(1);
        p.swing(e.getHand(),true);
        p.playSound(net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE,1f,1.15f);
        var w=p.serverLevel();
        w.sendParticles(ParticleTypes.ENCHANT,p.getX(),p.getY()+1,p.getZ(),18,.35,.55,.35,.08);
        meter(p,d,true);
        if(d.getBoolean("open"))sync(p,d,"右键材料补灵 +" + (int)restored);
    }

    private static void wear(PlayerInteractEvent.RightClickItem e){
        var stack=e.getItemStack();int n=Spirit.index(stack);
        if(n==25||n==26||n==29){invoke(e,n);return;}
        if(n!=27&&n!=28)return;
        e.setCanceled(true);e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||locked(p))return;
        var d=data(p);var previous=unwear(p,d);
        d.put("accessory",stack.copyWithCount(1).save(p.registryAccess()));
        d.putInt("charm",n);d.putInt("temper",fire(stack));d.putInt("jewel",quality(stack)-1);stack.shrink(1);
        if(!previous.isEmpty())Xianmen.give(p,previous);
        apply(p,d);meter(p,d,true);Xianmen.hint(p,"已佩戴"+Spirit.NAMES[n]+" · J 页卸下");
    }
    private static ItemStack unwear(ServerPlayer p,CompoundTag d){
        ItemStack worn=ItemStack.parseOptional(p.registryAccess(),d.getCompound("accessory"));
        d.remove("charm");d.remove("temper");d.remove("jewel");d.remove("accessory");return worn;
    }
    private static int fire(ItemStack s){
        return Math.clamp(s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("xianmen_fire"),0,2);
    }
    private static void held(ServerPlayer p,CompoundTag d){
        int mask=0,flags=0,polish=0;
        for(var stack:p.getHandSlots()){
            if(stack.isEmpty())continue;
            for(int j:new int[]{0,1,4})if(stack.is(ALL.get(17+j).get())){mask|=1<<j;polish+=quality(stack)-1;flags|=fire(stack)<<5;}
            int n=Spirit.index(stack);
            if(n==25||n==26||n==29){flags|=(1<<(n-25))|(fire(stack)<<5);polish+=quality(stack)-1;}
        }
        if(mask!=d.getInt("held")||flags!=d.getInt("treasure")||polish!=d.getInt("polish")){
            d.putInt("polish",polish);
            d.putInt("held",mask);d.putInt("treasure",flags);apply(p,d);
            if(d.getBoolean("open"))sync(p,d,"");
        }
    }
    private static void change(AttributeInstance attr,double n,boolean multiply){
        if(n==0)attr.removeModifier(MOD);
        else attr.addOrReplacePermanentModifier(new AttributeModifier(MOD,n,multiply?
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL:AttributeModifier.Operation.ADD_VALUE));
    }
    static void apply(ServerPlayer p,CompoundTag d){
        var s=values(d);
        float life=p.getHealth();boolean full=life>=p.getMaxHealth();
        // Clear the old permanent armor and flat damage bonuses on first login too.
        change(p.getAttribute(Attributes.ARMOR),0,false);
        change(p.getAttribute(Attributes.ATTACK_DAMAGE),0,false);
        change(p.getAttribute(Attributes.ATTACK_SPEED),Entries.has(d,"martialintro")?1/.95-1:0,true);
        change(p.getAttribute(Attributes.MAX_HEALTH),s.hp()-20,false);
        change(p.getAttribute(Attributes.MOVEMENT_SPEED),s.speed()-1,true);
        if(full||life>p.getMaxHealth())p.setHealth(p.getMaxHealth());
        d.putDouble("mana",Math.min(s.mana(),d.getDouble("mana")));
        d.putDouble("qi",Math.min(EntryBonuses.qi(d,Practice.pair(d)),d.getDouble("qi")));
        d.putDouble("dodge",s.dodge());
    }
    static void sync(ServerPlayer p,CompoundTag d,String message){
        var view=d.copy();
        view.putBoolean("choiceView",true);
        view.putIntArray("proficiency",Rebirth.proficiencies(d));
        int[] roots=new int[5];
        if(visible(d)>0)for(int i=0;i<5;i++)roots[i]=Math.round(share(d,1<<i)*100);
        view.putIntArray("rootPct",roots);
        // HP is the remaining lifespan. Damage, regeneration and shields all use the same value.
        view.putDouble("lifespan",p.getHealth());
        view.putDouble("lifeCap",p.getMaxHealth());
        // "sword" routes a View to the flying sword renderer. Keep mastery in the page snapshot.
        view.putInt("swordXp",d.getInt("sword"));
        view.remove("sword");
        view.remove("reserved");view.remove("reserveHeal");view.remove("draw");view.remove("affinity");view.putInt("root",visible(d));
        var h=Xianmen.home(p);
        if(h!=null){
            var school=h.school();
            for(var c:Craft.values())view.putInt(c.key,c.xp(school));
            view.putString("sectName",h.family().name());
            var disciples=new java.util.StringJoiner("、");
            if(school.getBoolean("joined"))disciples.add("春禾");
            if(school.hasUUID("clerk"))disciples.add("陆砚");
            view.putString("disciples",disciples.toString());
            for(var craft:new Craft[]{Craft.ALCHEMY,Craft.SMITH}){
                int points=craft.xp(school);
                if(points>0)view.putInt(craft==Craft.ALCHEMY?"alchemyRank":"smithRank",Lineage.rank(points));
            }
        }
        meter(p,d,false);
        int[] bag=counts(p);
        view.putIntArray("bag",bag);
        Practice.describe(p,d,view,bag);
        view.putDouble("attack",p.getAttributeValue(Attributes.ATTACK_DAMAGE));
        view.putInt("nextBook",BookReading.next(d));
        view.putString("message",message);
        Channel.send(p,view);
        if(!message.isEmpty())p.displayClientMessage(Component.literal(message),true);
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var d=data(p);
            Loadout.normalize(d,Scripture.BOOKS.length);
            Scripture.normalizeCooldowns(d);
            Rebirth.prepare(d,p.getRandom()::nextInt);
            d.putBoolean("entryNight",p.level().isNight());
            d.remove("chant");
            d.remove("open");d.remove("meditate");d.remove("training");
            for(int j:new int[]{0,1,4})if((d.getInt("gear")&(1<<j))!=0)give(p,17+j,1);
            d.putInt("gear",d.getInt("gear")&44);held(p,d);
            apply(p,d);meter(p,d,true);
            sync(p,d,"");
            if(visible(d)>0)milestone(p,"identified");
            if(d.getInt("stage")>0||d.getInt("martial")>0)milestone(p,"initiated");
            if(d.getBoolean("active")){
                int rank=realm(d.getInt("stage"));
                if(!validDraw(rank,d.getIntArray("draw")))d.putIntArray("draw",roll(rank,p.getRandom()::nextInt));
                d.putFloat("cap",Math.min(d.getFloat("cap"),p.getMaxHealth()));
                var dest=p.server.getAllLevels();
                for(var world:dest)if(world.dimension().location().toString().equals(d.getString("dim"))){
                    p.teleportTo(world,d.getDouble("x"),d.getDouble("y"),d.getDouble("z"),p.getYRot(),p.getXRot());
                    d.putBoolean("resume",true);break;
                }
            }
        }
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            GlaiveCombo.clear(p);
            var d=data(p);
            Scripture.cancel(p,d,d.getInt("chant"));
            d.remove("open");d.remove("meditate");d.remove("training");
        }
    }
    private static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var d=data(p);
            Rebirth.prepare(d,p.getRandom()::nextInt);
            apply(p,d);meter(p,d,true);sync(p,d,"");
        }
    }
    public static boolean inDuel(ServerPlayer p){return DuelServer.playing(p);}
    public static boolean locked(ServerPlayer p){
        var d=data(p);return d.getBoolean("active")||Entries.pending(d);
    }
    private static void lockUse(PlayerInteractEvent.RightClickItem e){
        if(e.getEntity() instanceof ServerPlayer p&&inDuel(p)){e.setCanceled(true);return;}
        if(e.getEntity() instanceof ServerPlayer p&&(locked(p)||Practice.breathing(data(p))&&
                (e.getItemStack().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem
                ||e.getItemStack().getItem() instanceof net.minecraft.world.item.TridentItem)))e.setCanceled(true);
    }
    public static int rank(ServerPlayer p){return realm(data(p).getInt("stage"));}
    private static void attack(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var d=data(p);
            if(inDuel(p)||Practice.breathing(d)||locked(p)||d.getInt("martial")>0&&d.getDouble("qi")<1)e.setCanceled(true);
        }
    }
    private static void dodge(LivingIncomingDamageEvent e){
        var s=e.getSource();
        if(s.getEntity() instanceof ServerPlayer a&&s.is(DamageTypes.PLAYER_ATTACK)){
            var d=data(a);
            if(Practice.breathing(d)||locked(a)){e.setCanceled(true);return;}
            if(d.getInt("martial")>0){
                if(d.getDouble("qi")<1){e.setCanceled(true);return;}
                e.setAmount((float)(e.getAmount()*Practice.pair(d).body().power()));
                d.putDouble("qi",d.getDouble("qi")-1);
            }
        }
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        if(!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)){
            var d=data(p);
            if(Entries.pending(d)){e.setCanceled(true);return;}
            double amount=e.getAmount();
            if(s.getEntity() instanceof LivingEntity foe&&foe!=p)
                amount*=1-EntryBonuses.resist(d,Practice.pair(d))/100;
            if(Entries.has(d,"ironhead")&&(s.is(DamageTypes.FALL)||s.is(DamageTypes.FLY_INTO_WALL)))amount*=.9;
            if(Entries.has(d,"star")||Entries.has(d,"disaster")||Entries.has(d,"omen"))amount*=1.03;
            if(Entries.has(d,"hot")&&s.getSourcePosition()!=null&&
                    p.getLookAngle().dot(s.getSourcePosition().subtract(p.position()))<0)amount*=1.05;
            if(Entries.has(d,"unity")&&p.level().getGameTime()<d.getLong("unityUntil"))amount*=.9;
            e.setAmount((float)amount);
        }
        if(!(s.getEntity() instanceof LivingEntity attacker)||attacker==p||s.is(DamageTypeTags.IS_FIRE)
            ||s.is(DamageTypes.LIGHTNING_BOLT)||s.is(DamageTypes.GENERIC_KILL))return;
        if(s.is(DamageTypes.PLAYER_ATTACK)||s.is(DamageTypes.MOB_ATTACK)||s.is(DamageTypes.MOB_ATTACK_NO_AGGRO)||s.is(DamageTypes.STING)||
            s.is(DamageTypeTags.IS_PROJECTILE)||s.is(DamageTypes.INDIRECT_MAGIC)||s.is(DamageTypes.MAGIC)){
            if(p.getRandom().nextDouble()<data(p).getDouble("dodge")){
                e.setCanceled(true);p.displayClientMessage(Component.literal("§b闪避"),true);
            }else if(data(p).getInt("ward")>0&&!locked(p)){
                data(p).remove("ward");e.setCanceled(true);p.displayClientMessage(Component.literal("护体生效"),true);
            }
        }
    }
    private static void hit(LivingDamageEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p && e.getNewDamage()>0){
            DuelServer.stop(p);
            var d=data(p);
            d.putInt("combat",200);Practice.interrupt(p,d);
            EntryTriggers.hurt(p,d,e);
            if(locked(p))settle(p,d,false);
        }
    }
    private static void death(LivingDeathEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer a&&e.getEntity() instanceof Mob)
            EntryEvents.defeat(a,e.getSource());
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var d=data(p);
        if(EntryEvents.survive(p,d,e))return;
        if(e.getSource().getEntity() instanceof ServerPlayer winner&&winner!=p&&Entries.has(data(winner),"spar"))
            data(winner).putBoolean("entryVictory",true);
        Scripture.cancel(p,d,d.getInt("chant"));
        if(d.getBoolean("active"))settle(p,d,false);
        Rebirth.die(d,Scripture.BOOKS.length,p.level().dimension().location().getPath()+" · "+p.blockPosition().toShortString());
        d.remove("combat");d.remove("rest");d.remove("entryCrouch");
        d.putDouble("mana",0);d.remove("source");d.remove("training");d.remove("breathTicks");d.remove("ward");d.remove("meditate");d.remove("open");
        if(!p.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)){
            for(int i=0;i<BONUS.length;i++)if((d.getInt("gear")&(1<<i))!=0)p.drop(ALL.get(17+i).toStack(),true);
            d.putInt("gear",0);var worn=unwear(p,d);if(!worn.isEmpty())p.drop(worn,true);
        }
    }
    static void anchor(ServerPlayer p,CompoundTag d){
        d.putDouble("x",p.getX());d.putDouble("y",p.getY());d.putDouble("z",p.getZ());
        d.putString("dim",p.level().dimension().location().toString());
    }
    static boolean moved(ServerPlayer p,CompoundTag d){
        return !p.level().dimension().location().toString().equals(d.getString("dim")) ||
            p.distanceToSqr(d.getDouble("x"),d.getDouble("y"),d.getDouble("z"))>.25;
    }
    public static java.util.function.Consumer<ServerPlayer> meditation=p->{};
    public static boolean water(ServerPlayer p){return cast(p,"water",1,5,100);}
    static boolean cast(ServerPlayer p,String key,int min,int cost,int ticks){
        var d=data(p);
        if(inDuel(p)||locked(p)||Practice.breathing(d)||!p.isAlive()||p.isSpectator())return false;
        double price=cost>0?Math.max(1,Math.ceil(cost*(1-.08*Loadout.active(d,2)))):0;
        if(Entries.has(d,"spell"))price=Realms.round(price*1.05);
        double mana=d.getDouble("mana"),blood=Realms.round(Math.max(0,price-mana)*2);
        long time=p.level().getGameTime();
        boolean canPay=Entries.has(d,"blood")&&time>=d.getLong("bloodReady")&&p.getHealth()>(float)blood;
        String reason=d.getInt("stage")<Math.max(0,min)?stage(min)+"解锁":d.getInt(key)>0?"冷却 "+((d.getInt(key)+19)/20)+" 秒":
            blood>0&&!canPay?"需要 "+price+" 点灵力":"";
        if(!reason.isEmpty()){p.displayClientMessage(Component.literal(reason),true);return false;}
        if(blood>0){
            p.setHealth(p.getHealth()-(float)blood);d.putLong("bloodReady",time+600);
            p.displayClientMessage(Component.literal("血灵秘法 · 寿元 -"+blood),true);
        }
        d.remove("training");d.remove("meditate");d.putDouble("mana",Math.max(0,Realms.round(mana-price)));d.putInt(key,ticks);return true;
    }
    static void action(ServerPlayer p,int code,int stage){
        if(inDuel(p))return;
        if(!p.isAlive()||p.isSpectator())return;
        var d=data(p);
        if(code==Channel.GLAIVE){GlaiveCombo.input(p,stage);return;}
        if(code>=Channel.CHOOSE&&code<=Channel.INHERIT+2){
            boolean changed=code>=Channel.INHERIT?Rebirth.inherit(d,code,stage,p.getRandom()::nextInt)
                    :Entries.choose(d,code,stage,p.getRandom()::nextInt);
            if(changed){apply(p,d);meter(p,d,true);}
            sync(p,d,changed&&!Entries.pending(d)?"本世命格 · "+String.join(" · ",java.util.Arrays.stream(Entries.SLOTS).map(slot->Entries.get(d.getString(slot)).name()).toList()):"");
            return;
        }
        if(Entries.pending(d)){sync(p,d,"");return;}
        if(code>=400&&code<=402)return; // Retired hotbar requests.
        if(code==Channel.WHEEL){
            var reply=new CompoundTag();
            reply.putInt("wheel",stage);
            reply.putInt("wheelPage",d.getInt("wheelPage"));
            reply.putIntArray("learned",Loadout.current(d));
            Channel.send(p,reply);
            return;
        }
        if(code==Channel.CAST){Scripture.cast(p,d,stage);return;}
        if(code==201||code==202){
            if(code==201&&cast(p,"shield",4,Scripture.COST,Scripture.COOLDOWN_TICKS)){
                d.putInt("ward",200);
                Scripture.wardFx(p,false);
                p.displayClientMessage(Component.literal("护体 · 十秒内抵御一次攻击"),true);
            }else if(code==202&&p.onGround()&&!p.isPassenger()&&cast(p,"wind",7,Scripture.COST,Scripture.COOLDOWN_TICKS)){
                double angle=Math.toRadians(p.getYRot());
                p.setDeltaMovement(-.68*Math.sin(angle),.54,.68*Math.cos(angle));p.hurtMarked=true;
                Scripture.windFx(p,false);
                p.displayClientMessage(Component.literal("踏风"),true);
            }
            return;
        }
        if(code==-1){d.remove("open");return;}
        if(code==0){d.putBoolean("open",true);sync(p,d,"");return;}
        int i=d.getInt("stage");
        if(!d.getBoolean("open")||i!=stage)return;
        if(locked(p)){
            if(code==3)settle(p,d,false);
            return;
        }
        if(code>=Loadout.PAGE&&code<100000){
            boolean changed=Loadout.edit(d,code,Scripture.BOOKS.length);
            if(changed&&code>=Loadout.TOGGLE){apply(p,d);meter(p,d,true);}
            if(changed&&d.contains("chant")&&!Loadout.equippedSpell(d,d.getInt("chant")))
                Scripture.cancel(p,d,d.getInt("chant"));
            sync(p,d,changed?"":code>=Loadout.TOGGLE?"尚未参悟或功法栏已满":"请在当前页配置已学招式");
            return;
        }
        if(code>=300&&code<300+SpellPort.FIRST||code>=380&&code<=389||SpellPort.valid(code)){Scripture.act(p,d,code);return;}
        if(code==16){
            var stack=unwear(p,d);if(!stack.isEmpty())Xianmen.give(p,stack);
            apply(p,d);meter(p,d,true);sync(p,d,"");return;
        }
        if(code==10||code==11||code==14){sync(p,d,"法宝需主手或副手持有");return;}
        if(code>=10 && code<10+BONUS.length){
            int bit=1<<(code-10), slot=code+7;
            if((d.getInt("gear")&bit)!=0)give(p,slot,1);
            else if(counts(p)[slot]>0)take(p,slot,1);
            else {sync(p,d,"行囊中缺少"+NAMES[slot]);return;}
            d.putInt("gear",d.getInt("gear")^bit);
            apply(p,d);sync(p,d,"");return;
        }
        int chant=d.getInt("chant");
        if(Practice.act(p,d,code)){
            if(chant!=0&&!d.contains("chant"))Scripture.cancel(p,d,chant);
            return;
        }
        int r=realm(i);
        int[] req=Relics.NEED[r];
        // An interrupted pre-migration initiation can leave a rank-zero draw behind.
        if(!validDraw(r,d.getIntArray("draw")))d.putIntArray("draw",roll(r,p.getRandom()::nextInt));
        var reserved=new net.minecraft.nbt.ListTag();
        int left=req[1];
        for(var stack:p.getInventory().items)if(stack.is(ALL.get(req[0]).get())){
            var part=stack.split(Math.min(left,stack.getCount()));left-=part.getCount();
            reserved.add(part.save(p.registryAccess()));if(left==0)break;
        }
        d.put("reserved",reserved);
        for(int j=2;j<req.length;j+=2)take(p,req[j],req[j+1]);
        d.remove("pill");
        p.stopUsingItem();
        d.putBoolean("active",true);d.remove("meditate");
        d.putInt("elapsed",0);d.putFloat("cap",p.getMaxHealth());
        d.putInt("reserve",d.getInt("xp"));d.putInt("xp",0);
        d.putDouble("mana",Math.max(0,d.getDouble("mana")-COST[r]));
        anchor(p,d);sync(p,d,"仪式已开始，请勿移动");
    }

    private static void settle(ServerPlayer p,CompoundTag d,boolean success){
        if(!d.getBoolean("active"))return;
        d.remove("active");d.remove("resume");
        int i=d.getInt("stage"),r=realm(i);
        if(d.getBoolean("pill")){
            if(d.contains("reserveHeal"))Xianmen.give(p,ItemStack.parseOptional(p.registryAccess(),d.getCompound("reserveHeal")));
            else give(p,16,1);
        }
        d.remove("reserveHeal");
        if(d.contains("reserved")){
            for(var tag:d.getList("reserved",10)){
                var stack=ItemStack.parseOptional(p.registryAccess(),(CompoundTag)tag);
                if(success)for(int k=0;k<stack.getCount();k++)pill(p,quality(stack),fire(stack));
                else Xianmen.give(p,stack);
            }
        }
        d.remove("pill");
        if(success){
            int[] draw=d.getIntArray("draw");
            d.putIntArray("base",ascend(d.getIntArray("base"),r,draw));
            d.putIntArray("last",draw);d.remove("draw");
            if(r==2)d.putInt("coreGrade",1+(d.getInt("toxin")<20?1:0)+(Loadout.hearts(d)>0?1:0));
            d.putInt("stage",i+1);d.putDouble("xpFraction",0);apply(p,d);milestone(p,"initiated");
        } else {
            int[] req=Relics.NEED[r];
            for(int j=d.contains("reserved")?2:0;j<req.length;j+=2)give(p,req[j],req[j+1]);
            d.putInt("xp",retained(d.getInt("reserve")));d.putInt("cool",6000);
        }
        d.remove("reserved");d.remove("reserve");d.remove("cap");
        sync(p,d,success?"突破成功 · "+stage(i+1):"突破中断 · 五分钟后可重试");
    }
    private static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        GlaiveCombo.tick(p);
        if(!p.isAlive())return;
        var d=data(p);
        if(!d.getBoolean("active")&&d.getString("entryMain").isEmpty()&&!Entries.pending(d)){
            Rebirth.prepare(d,p.getRandom()::nextInt);sync(p,d,"");
        }
        if(Entries.pending(d)){
            // A respawn packet can precede the terrain or player on the client.
            if(p.tickCount%100==0)sync(p,d,"");
            return;
        }
        EntryTriggers.tick(p,d);
        if(d.getBoolean("entryNight")!=p.level().isNight()||
                (Entries.has(d,"shadow")||Entries.has(d,"shy")||Entries.has(d,"cold"))&&d.getBoolean("entryCrouch")!=p.isShiftKeyDown()
                ||d.getBoolean("entryAngry")!=(p.level().getGameTime()<d.getLong("angerUntil"))){
            d.putBoolean("entryAngry",p.level().getGameTime()<d.getLong("angerUntil"));
            d.putBoolean("entryNight",p.level().isNight());d.putBoolean("entryCrouch",p.isShiftKeyDown());
            change(p.getAttribute(Attributes.MOVEMENT_SPEED),values(d).speed()-1,true);
        }
        held(p,d);
        Scripture.tick(p,d);
        if(p.tickCount%10==0)meter(p,d,false);
        for(String k:TIMERS)if(d.getInt(k)>0)d.putInt(k,d.getInt(k)-1);
        int i=d.getInt("stage");
        if(d.getBoolean("active")){
            if(d.getBoolean("resume")){
                if(!p.serverLevel().isPositionEntityTicking(p.blockPosition()))return;
                d.remove("resume");
            }
            if(p.getHealth()>d.getFloat("cap"))p.setHealth(d.getFloat("cap"));
            if(moved(p,d)){settle(p,d,false);return;}
            int r=realm(i), t=d.getInt("elapsed");
            int next=nextStrike(r,t);
            if(next>0 && next<=40 && next%5==0){
                var w=p.serverLevel();
                for(int k=0;k<12;k++)w.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    p.getX()+Math.cos(k*Math.PI/6),p.getY()+.06,p.getZ()+Math.sin(k*Math.PI/6),1,0,0,0,0);
                p.displayClientMessage(Component.literal("§6雷劫将至  "+((next+19)/20)+" 秒"),true);
            }
            if(next==1){
                float earth=1-.1f*share(d,16);
                float hp=p.getHealth()-d.getFloat("cap")*PCT[r]/100f*earth;
                if(hp<=0){settle(p,d,false);p.kill();return;}
                p.setHealth(hp);
                if(d.getBoolean("pill") && hp<=d.getFloat("cap")*.5f){
                    var heal=ItemStack.parseOptional(p.registryAccess(),d.getCompound("reserveHeal"));
                    p.setHealth(Math.min(d.getFloat("cap"),hp+(12+2.4f*share(d,2))+(quality(heal)-1)*4));d.remove("pill");
                }
            }
            d.putInt("elapsed",++t);
            if(t>=TIME[r]*20){settle(p,d,true);return;}
            if(t%20==0){
                if(next<0||next>40)p.displayClientMessage(Component.literal(RITUAL[r]+"  "+(TIME[r]-t/20)+" 秒"),true);
                if(d.getBoolean("open"))sync(p,d,"");
            }
            return;
        }
        int chant=d.getInt("chant");
        Practice.tick(p,d);
        if(chant!=0&&!d.contains("chant"))Scripture.cancel(p,d,chant);
    }
    private static final String[] TIMERS={"artifact","combat","cool","shield","wind","water","ward","rest"};
}



