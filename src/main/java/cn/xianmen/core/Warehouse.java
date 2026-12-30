package cn.xianmen.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;

public final class Warehouse {
    private Warehouse(){}
    private static boolean allowed(ServerPlayer p,Register.Home h,BlockPos at){
        var w=p.server.overworld();
        return h.contains(at)&&w.hasChunkAt(at)&&w.mayInteract(p,at)
            &&w.getBlockEntity(at) instanceof ChestBlockEntity box&&box.getLootTable()==null&&box.canOpen(p);
    }
    public static Container inventory(ServerPlayer p,Register.Home h){
        if(!h.school().contains("chest"))return null;
        var w=p.server.overworld();var at=BlockPos.of(h.school().getLong("chest"));
        if(!allowed(p,h,at))return null;
        var state=w.getBlockState(at);
        if(!state.is(Blocks.CHEST))return null;
        if(state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE&&!allowed(p,h,at.relative(ChestBlock.getConnectedDirection(state))))return null;
        return ChestBlock.getContainer((ChestBlock)Blocks.CHEST,state,w,at,false);
    }
}
