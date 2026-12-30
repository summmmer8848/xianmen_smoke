package cn.xianmen.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;

/** A client may request one cardinal launch, or a normal dismount at the opposite bank.
 * The server chooses the inventory slot and verifies the boat, surface and landing. */
record AtlasFerry(int dx, int dz, boolean land) implements CustomPacketPayload {
    static final Type<AtlasFerry> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("xianmen", "ferry"));
    static final StreamCodec<FriendlyByteBuf, AtlasFerry> CODEC = StreamCodec.of(
        (out, m) -> out.writeByte(m.dx).writeByte(m.dz).writeBoolean(m.land),
        in -> new AtlasFerry(in.readByte(), in.readByte(), in.readBoolean()));
    private static final String OWNER = "xianmen:atlas_boater";

    public Type<AtlasFerry> type() { return TYPE; }

    static ItemStack find(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i);
            if (!(stack.getItem() instanceof BoatItem) || stack.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getNamespace().equals("minecraft") && !id.getPath().contains("chest")
                    && stack.getComponentsPatch().isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    static boolean clear(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var state = level.getBlockState(pos);
        return state.is(Blocks.WATER) && state.getFluidState().isSource()
            && level.getBlockState(pos.above()).isAir() && level.getBlockState(pos.above(2)).isAir()
            && level.getBlockState(pos.above(3)).isAir();
    }

    private static boolean emptyBank(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
            || state.is(Blocks.FERN) || state.is(BlockTags.SMALL_FLOWERS) && !state.is(Blocks.WITHER_ROSE);
    }

    static boolean dock(Level level, BlockPos bank) {
        if (!level.hasChunkAt(bank) || !level.getWorldBorder().isWithinBounds(bank)) return false;
        BlockState state = level.getBlockState(bank);
        return state.isFaceSturdy(level, bank, Direction.UP) && state.getFluidState().isEmpty()
            && !state.is(Blocks.MAGMA_BLOCK) && !state.is(BlockTags.CAMPFIRES) && !state.is(Blocks.CACTUS)
            && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.POINTED_DRIPSTONE)
            && emptyBank(level.getBlockState(bank.above())) && emptyBank(level.getBlockState(bank.above(2)));
    }

    void handle(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isSleeping() || Math.abs(dx) + Math.abs(dz) != 1) return;
        if (land) { disembark(p); return; }
        if (p.isPassenger() || !p.onGround() || p.isInWater() || p.getAbilities().flying || !p.mayBuild()) return;
        ItemStack stack = find(p);
        if (stack.isEmpty() || p.getCooldowns().isOnCooldown(stack.getItem())) return;
        var level = p.serverLevel();
        BlockPos edge = p.blockPosition().below().offset(dx, 0, dz);
        if (!clear(level, edge)) edge = edge.below();
        if (!level.mayInteract(p, edge)) return;
        for (int i = 0; i <= 1; i++) for (int j = -1; j <= 1; j++)
            if (!clear(level, edge.offset(dx * i + dz * j, 0, dz * i - dx * j))) return;

        var boat = new Boat(level, edge.getX() + .5 + dx * .45, edge.getY() + .92, edge.getZ() + .5 + dz * .45);
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        boat.setVariant(Boat.Type.byName(id.substring(0, id.lastIndexOf('_'))));
        if (!stack.is(boat.getDropItem()) || !level.noCollision(boat, boat.getBoundingBox())) return;
        boat.setYRot((float)Math.toDegrees(Math.atan2(-dx, dz)));
        boat.getPersistentData().putUUID(OWNER, p.getUUID());
        if (!level.addFreshEntity(boat)) return;
        if (!p.startRiding(boat)) { boat.discard(); return; }
        stack.shrink(1);
    }

    private void disembark(ServerPlayer p) {
        if (!(p.getVehicle() instanceof Boat boat) || boat.getControllingPassenger() != p
                || boat.getPassengers().size() != 1 || !boat.getPersistentData().hasUUID(OWNER)
                || !boat.getPersistentData().getUUID(OWNER).equals(p.getUUID())) return;
        // Vanilla boat dismount only tests the waterline and the block below.
        // Allow a one-block bank as well, strictly adjacent to our own floating boat.
        var level = p.serverLevel();
        if (!p.mayBuild()) return;
        var water = boat.blockPosition();
        if (!clear(level, water)) return;
        var bank = water.offset(dx, 0, dz);
        if (!level.hasChunkAt(bank) || !level.getWorldBorder().isWithinBounds(bank)) return;
        if (!emptyBank(level.getBlockState(bank.above()))) bank = bank.above();
        if (!dock(level, bank) || !level.mayInteract(p, bank)) return;
        double x = bank.getX() + .5, y = bank.getY() + 1, z = bank.getZ() + .5;
        if (Math.hypot(x - boat.getX(), z - boat.getZ()) > 1.55
                || !level.noCollision(p, net.minecraft.world.entity.EntityType.PLAYER.getDimensions().makeBoundingBox(x, y, z))) return;
        p.stopRiding();
        if (p.isPassenger() || boat.isRemoved() || boat.isVehicle()) return;
        p.teleportTo(x, y, z);
        var stack = new ItemStack(boat.getDropItem());
        boat.discard();
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }
}
