package cn.xianmen.cultivation;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** Long weapons share vanilla tool durability and enchanting, with main-hand-only entity reach. */
final class PolearmItem extends SwordItem {
    private static final ResourceLocation REACH=ResourceLocation.fromNamespaceAndPath("xianmen_cultivation","polearm_reach");
    private PolearmItem(Tier tier,int damage,float speed,double reach){
        super(tier,new Item.Properties().attributes(createAttributes(tier,damage,speed-4)
            .withModifierAdded(Attributes.ENTITY_INTERACTION_RANGE,
                new AttributeModifier(REACH,reach,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.MAINHAND)));
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flag){
        super.appendHoverText(stack,context,lines,flag);
        if(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this).getPath().equals("moon_glaive"))
            lines.add(net.minecraft.network.chat.Component.translatable("tip.xianmen.glaive_combo")
                .withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    static void register(IEventBus bus){
        var spear=Relics.ITEMS.register("tide_spear",()->new PolearmItem(Tiers.IRON,3,1.5f,1.5));
        var halberd=Relics.ITEMS.register("sky_halberd",()->new PolearmItem(Tiers.IRON,5,1.15f,1.15));
        var blade=Relics.ITEMS.register("moon_glaive",()->new PolearmItem(Tiers.DIAMOND,5,1.1f,.95));
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.COMBAT){
                event.accept(spear.get());event.accept(halberd.get());event.accept(blade.get());
            }
        });
    }
}
