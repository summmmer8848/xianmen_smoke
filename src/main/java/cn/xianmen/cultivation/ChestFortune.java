package cn.xianmen.cultivation;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Runs at loot generation, never on reopening a container or moving stored player items. */
final class ChestFortune extends LootModifier {
    private static final MapCodec<ChestFortune> CODEC=RecordCodecBuilder.mapCodec(
            instance->codecStart(instance).apply(instance,ChestFortune::new));
    static void register(IEventBus bus){
        var serializers=DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,"xianmen_cultivation");
        serializers.register("chest_fortune",()->CODEC);
        serializers.register(bus);
    }
    private ChestFortune(LootItemCondition[] conditions){super(conditions);}
    @Override public MapCodec<? extends IGlobalLootModifier> codec(){return CODEC;}
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> drops,LootContext context){
        var id=context.getQueriedLootTableId();
        if(id==null||!id.getPath().startsWith("chests/")||
                !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player))return drops;
        int percent=EntryBonuses.chest(Cultivation.data(player));
        if(percent==0)return drops;
        for(var stack:drops)if(stack.isStackable()){
            stack.setCount(EntryBonuses.adjustDrop(stack.getCount(),stack.getMaxStackSize(),percent,context.getRandom().nextInt(100)));
        }
        return drops;
    }
}
