package cn.xianmen.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** 1.21.1 decorative plant. The picked flower is managed by the item editor. */
final class CactusFlower extends Block {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("xianmen", "cactus_flower");
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 9, 14);

    private CactusFlower(Properties properties) { super(properties); }

    static void register() {
        var flower = Spirit.BLOCKS.registerBlock(ID.getPath(), CactusFlower::new,
            Properties.of().noCollission().noOcclusion().instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            var stack = event.getItemStack();
            if (event.getFace() != Direction.UP || !stack.is(flower.get().asItem())) return;
            var player = event.getEntity();
            var level = event.getLevel();
            var pos = event.getPos().above();
            var state = flower.get().defaultBlockState();
            if (!player.mayBuild() || player.isSpectator() || !player.canInteractWithBlock(event.getPos(), 1)
                    || !level.mayInteract(player, pos) || !level.isEmptyBlock(pos) || !state.canSurvive(level, pos)) return;
            // Consume the click before the trapdoor can swing open.
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            if (!level.isClientSide && level.setBlockAndUpdate(pos, state)) stack.consume(1, player);
        });
    }

    @Override public Item asItem() { return BuiltInRegistries.ITEM.get(ID); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        var base = pos.below();
        var support = level.getBlockState(base);
        return support.is(Blocks.CACTUS) || support.isFaceSturdy(level, base, Direction.UP);
    }
    @Override protected BlockState updateShape(BlockState s, Direction side, BlockState adjacent,
                                             LevelAccessor level, BlockPos pos, BlockPos other) {
        if (side == Direction.DOWN && !s.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(s, side, adjacent, level, pos, other);
    }
}
