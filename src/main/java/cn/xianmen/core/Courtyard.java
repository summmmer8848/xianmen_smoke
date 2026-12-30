package cn.xianmen.core;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

final class Courtyard {
    // Avoid expensive whole-map searches. Test the flattest nearby candidate once.
    static BlockPos nearby(ServerLevel w,BlockPos origin,Register ledger){
        BlockPos best=null;
        int spread=Integer.MAX_VALUE;
        for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++){
            if(dx==0 && dz==0) continue;
            BlockPos at=origin.offset(16*dx,0,16*dz);
            if (!w.getWorldBorder().isWithinBounds(at)) continue;
            int min=w.getMaxBuildHeight(),max=w.getMinBuildHeight();
            for(int i=-39;i<=39;i+=13) for(int j=-35;j<=35;j+=10){
                int y=w.getHeight(Heightmap.Types.WORLD_SURFACE,at.getX()+i,at.getZ()+j);
                min=Math.min(min,y);max=Math.max(max,y);
            }
            if(max-min<spread && max+47<w.getMaxBuildHeight()){best=at;spread=max-min;}
        }
        if(best==null) return null;
        return buildAt(w,best,ledger,60);
    }
    // The full compound is surveyed before any blocks are placed.
    static BlockPos build(ServerLevel w, BlockPos at, Register ledger) {
        return buildAt(w,at,ledger,ledger.homes.isEmpty() && w.getGameTime()<1200?30:32);
    }
    private static BlockPos buildAt(ServerLevel w, BlockPos at, Register ledger,int maxSpread) {
        for (var h : ledger.homes.values())
            if (Math.abs(h.center().getX()-at.getX())<=h.radius()+Register.RADIUS && Math.abs(h.center().getZ()-at.getZ())<=h.radius()+Register.RADIUS) return null;
        return cn.xianmen.sect.Blueprint.found(w,at,maxSpread);
    }
    static void sendBoard(ServerPlayer viewer,Register.Home h){
        if(h.school().getBoolean("palace")&&!h.family().name().isEmpty())
            Wire.send(viewer,"BOARD|"+h.center().offset(0,8,8).asLong()+"|"+h.family().name()+"|"+h.radius());
    }
    static void plaque(ServerPlayer owner,Register.Home h){
        var w=owner.server.overworld();
        if(!h.school().getBoolean("palace"))return;
        var pos=h.center().offset(0,4,5);
        if(w.hasChunkAt(pos)&&w.getBlockEntity(pos) instanceof SignBlockEntity sign&&sign.isWaxed()
            &&sign.getBlockState().is(net.minecraft.world.level.block.Blocks.DARK_OAK_WALL_SIGN)){
            var text=sign.getText(true);
            if((text.getMessage(1,false).getString()+text.getMessage(2,false).getString()).equals(h.family().name()))
                w.removeBlock(pos,false);
        }
        for(var player:owner.server.getPlayerList().getPlayers())sendBoard(player,h);
    }
}
