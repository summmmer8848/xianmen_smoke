package cn.xianmen.workshop;

import cn.xianmen.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import cn.xianmen.cultivation.Cultivation;
import cn.xianmen.farming.Farming;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import static cn.xianmen.workshop.Workshop.*;

final class Kiln extends Block implements EntityBlock {
    static final String[] FIRES={"炉火","青莲焰","金乌焰"}, NAMES={"玉露丹","归元丹","镇岳令","行云令","星辉丹","赤炎丹","月息丹","金刚丹","御风丹","玉骨丹","雷行丹","明心丹","雪隐丹","龙血丹","玄铁印","赤阳幡","碧霄佩","月华环","紫雷珠","引气散","筑基丹","凝金丹","化婴丹","悟道丹","回春丹","镇山印","离火珠","流光镜"};
    static final String[] LATE={"qi_powder","foundation_pill","core_pill","soul_pill","insight_pill","heal_pill","seal","orb","mirror"};
    static final String[] AUX={"low_stone","vein_crystal","metal","soul_crystal","wisdom_leaf","wood","earth","fire","water"};
    static final int[] MAIN={0,2,3,7,8,9,20,21,23};
    static final String[] GRADE={"下品","中品","上品","极品"};
    static final int[] RATE={100,150,200};
    static final String[] ID_LIST={"dew","spirit","mountain","cloud"};
    final boolean forge;
    Kiln(Properties prop,boolean forge){super(prop);this.forge=forge;}
    static DeferredBlock<Kiln> ALCHEMY,SMITH;
    private static DeferredBlock<Kiln> core(String id){
        var b=BLOCKS.registerBlock(id,prop->new Kiln(prop,id.startsWith("smith")),BlockBehaviour.Properties.of().strength(3).noOcclusion().lightLevel(s->8).pushReaction(PushReaction.BLOCK));
        ITEMS.registerSimpleBlockItem(b);
        return b;
    }
    @Override public VesselBody newBlockEntity(BlockPos pos,BlockState state){return new VesselBody(pos,state);}
    @Override protected boolean triggerEvent(BlockState state,Level level,BlockPos pos,int event,int value){
        return level.getBlockEntity(pos) instanceof VesselBody body && body.triggerEvent(event,value);
    }
    @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.INVISIBLE;}
    static void register(){
        ALCHEMY=core("alchemy_core");
        SMITH=core("smith_core");
        ITEMS.registerSimpleItem("azure_fire");ITEMS.registerSimpleItem("sun_fire");
        for(int k=0;k<4;k++)for(int t=0;t<3;t++){
            String id=ID_LIST[k]+"_"+t;
            var props=new Item.Properties();
            if(k>=2){
                var all=ItemAttributeModifiers.builder();
                all.add(k==2?Attributes.MAX_HEALTH:Attributes.MOVEMENT_SPEED,mod("seal",percent(k,t)),EquipmentSlotGroup.OFFHAND);
                if(t>0)all.add(t==1?Attributes.ARMOR:Attributes.LUCK,new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ID,"flame"),t==1?2:3,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.OFFHAND);
                props.stacksTo(1).attributes(all.build());
            }
            ITEMS.registerSimpleItem(id,props);
        }
    }
    static AttributeModifier mod(String id,int value){return new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ID,id),value/100.,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);}
    static int percent(int k,int t){return k<2?20+t*10:6+t*3;}
    static String effect(int k,int t){
        if(k>=19)return k==24?"渡劫时自动护命":k<24?"突破用 · 高品降低丹毒":"法宝 · 手持生效";
        if(k>=4){
            String base=k<14?Spirit.EFFECT[k-4]+" 60秒":new String[]{"手持·护甲 +4","手持·攻击 +5","佩戴·生命 +15%","佩戴·灵气 +20%","手持·移速 +15%"}[k-14];
            return base+(t==1?(k<14?" · 清毒再生":" · 护甲 +2"):t==2?(k<14?" · 抗火":" · 攻击 +3"):"");
        }
        String val=switch(k){case 0->"回复生命 ";case 1->"回复灵力 ";case 2->"副手生命 +";default->"副手移速 +";};
        return val+percent(k,t)+"%"+(t==0?"":k>=2?(t==1?" · 护甲 +2":" · 幸运 +3"):(t==1?" · 净化中毒":" · 抗火 30 秒"));
    }
    static int time(int k,int t){return ((k%2==0?12:18)*100)/RATE[t];}
    static Item[] materials(int k,int t){
        var herb=Farming.herb();
        Item fire=t==0?Items.AIR:item(t==1?"workshop:azure_fire":"workshop:sun_fire");
        if(k>=19){
            var herbOrOre=Spirit.item(MAIN[k-19]);
            return new Item[]{herbOrOre,herbOrOre,item("cultivation:"+AUX[k-19]),fire};
        }
        if(k>=4){
            Item main=Spirit.item(k<14?k-4:k+6);
            return new Item[]{main,main,k<14?Items.SUGAR:Items.GOLD_INGOT,fire};
        }
        return switch(k){
            case 0->new Item[]{herb,herb,Items.SUGAR,fire};
            case 1->new Item[]{herb,herb,Items.LAPIS_LAZULI,fire};
            case 2->new Item[]{Items.COPPER_INGOT,Items.COPPER_INGOT,Items.IRON_INGOT,fire};
            default->new Item[]{Items.COPPER_INGOT,Items.COPPER_INGOT,Items.FEATHER,fire};
        };
    }
    static Item result(int k,int t){if(k>=19)return item("cultivation:"+LATE[k-19]);if(k>=4)return Spirit.item(k<14?k+6:k+11);return item("workshop:"+ID_LIST[k]+"_"+t);}
    static int chance(int k,int rank,int t){
        int difficulty=k<4?0:k<14?(k-4)/2:k<19?k-12:k==24?2:Math.min(8,k-18);
        return Math.clamp(100+4*(rank-1)+t*5-4*difficulty,65,100);
    }
    static int grade(ItemStack stack){
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("xianmen_grade"),1,4);
    }
    static ItemStack product(CompoundTag job){
        int k=job.getInt("kind"),t=job.getInt("tier"),grade=job.getInt("grade");
        if(job.getBoolean("failed"))return new ItemStack(ASH.get());
        ItemStack stack=new ItemStack(result(k,t));
        if(grade>0){
            CustomData.update(DataComponents.CUSTOM_DATA,stack,d->d.putInt("xianmen_grade",grade));
            if(k==2||k==3){
                stack.set(DataComponents.ATTRIBUTE_MODIFIERS,stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY)
                    .withModifierAdded(Attributes.ARMOR,new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ID,"temper"),grade-1,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.OFFHAND));
            }
        }
        if(k>=4&&t>0)CustomData.update(DataComponents.CUSTOM_DATA,stack,d->d.putInt("xianmen_fire",t));
        return stack;
    }
    public static int fire(ItemStack stack){
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("xianmen_fire"),0,2);
    }
    static void drink(PlayerInteractEvent.RightClickItem e){
        var stack=e.getItemStack();
        int index=Spirit.index(stack);
        if(index>=10&&index<20){
            e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
            if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||Cultivation.locked(p)||p.getCooldowns().isOnCooldown(stack.getItem()))return;
            var effect=List.of(MobEffects.NIGHT_VISION,MobEffects.DAMAGE_BOOST,MobEffects.WATER_BREATHING,MobEffects.DAMAGE_RESISTANCE,MobEffects.MOVEMENT_SPEED,MobEffects.REGENERATION,MobEffects.DIG_SPEED,MobEffects.LUCK,MobEffects.INVISIBILITY,MobEffects.ABSORPTION).get(index-10);
            p.addEffect(new MobEffectInstance(effect,1200+200*(grade(stack)-1)));
            Cultivation.pill(p,grade(stack),fire(stack));
            if(fire(stack)==1){p.removeEffect(MobEffects.POISON);p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,120,1));}
            if(fire(stack)==2)p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,600));
            cooldown(p);p.getCooldowns().addCooldown(stack.getItem(),200);stack.consume(1,p);return;
        }
        for(int k=0;k<2;k++)for(int t=0;t<3;t++){
            if(!stack.is(result(k,t)))continue;
            e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
            if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||Cultivation.locked(p)||p.getCooldowns().isOnCooldown(stack.getItem()))return;
            if(k==0){
                if(p.getHealth()>=p.getMaxHealth())return;
                p.heal(p.getMaxHealth()*(percent(k,t)+5*(grade(stack)-1))*Cultivation.medicine(p)/100f);
            }else if(!Cultivation.refill(p,percent(k,t)+5*(grade(stack)-1)))return;
            Cultivation.pill(p,grade(stack),t);
            if(t==1)p.removeEffect(MobEffects.POISON);
            if(t==2)p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE,600));
            cooldown(p);
            stack.consume(1,p);return;
        }
    }
    static void cooldown(ServerPlayer p){
        for(int j=10;j<20;j++)p.getCooldowns().addCooldown(Spirit.item(j),200);
        for(int j=0;j<2;j++)for(int n=0;n<3;n++)p.getCooldowns().addCooldown(result(j,n),200);
        for(int i=10;i<20;i++)p.getCooldowns().addCooldown(Spirit.item(i),200);
    }
    static String job(BlockPos at){return "kiln"+at.asLong();}
    int foundation(ServerLevel w,Register.Home h,BlockPos at){
        int mask=0;
        for(int i=0;i<9;i++){
            int x=i%3-1,z=i/3-1;var q=at.offset(x,-1,z);
            Block b=i==4?(forge?Blocks.SMITHING_TABLE:Blocks.FURNACE):i%2==0?Blocks.STONE_BRICKS:Blocks.COBBLESTONE;
            if(h.contains(q)&&w.hasChunkAt(q)&&w.getBlockState(q).is(b))mask|=1<<i;
        }
        return mask;
    }
    static void use(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof Kiln)||e.getEntity().isShiftKeyDown()&&!e.getItemStack().isEmpty())return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(e.getEntity() instanceof ServerPlayer p){
            var h=Xianmen.home(p);var at=e.getPos();
            if(h==null||p.isSpectator()||!p.mayBuild()||p.level()!=p.server.overworld()||!h.contains(at)||!p.canInteractWithBlock(at,0)||!p.level().mayInteract(p,at)){
                Xianmen.hint(p,"核心仅限本宗领地");return;
            }
            if(p.isShiftKeyDown()&&p.level().getBlockEntity(at) instanceof VesselBody body){
                body.next();Xianmen.hint(p,"器型 · "+body.skin().name());return;
            }
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id,inv,owner)->new Vessel(id,inv,at),Component.literal("百工")));
        }
    }
    @Override protected void tick(BlockState s,ServerLevel w,BlockPos at,net.minecraft.util.RandomSource rng){
        var book=Register.world(w);var h=book.at(at);if(h==null)return;
        var j=h.school().getCompound(job(at));int n=j.getInt("left");if(n<=0)return;
        if(foundation(w,h,at)==511){
            w.blockEvent(at,this,1,0);
            j.putInt("left",--n);book.setDirty();
            w.sendParticles(j.getInt("tier")==1?ParticleTypes.SOUL_FIRE_FLAME:ParticleTypes.FLAME,at.getX()+.5,at.getY()+1.12,at.getZ()+.5,5,.18,.11,.18,.015);
        }
        if(n>0)w.scheduleTick(at,this,20);
    }
    @Override protected void onRemove(BlockState s,Level level,BlockPos at,BlockState next,boolean moving){
        if(!next.is(this)&&level instanceof ServerLevel w&&w.dimension()==Level.OVERWORLD){
            var book=Register.world(w);var h=book.at(at);
            if(h!=null&&h.school().contains(job(at))){
                var j=h.school().getCompound(job(at));int k=j.getInt("kind"),t=j.getInt("tier");
                h.school().remove(job(at));book.setDirty();
                if(j.getInt("left")==0)popResource(w,at,product(j));
                else for(var it:materials(k,t))if(it!=Items.AIR)popResource(w,at,new ItemStack(it));
            }
        }
        super.onRemove(s,level,at,next,moving);
    }
}
