package cn.xianmen.cultivation.mixin;
import cn.xianmen.cultivation.Cultivation;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class RitualLock {
    @Inject(method={"handleContainerClick","handleSetCreativeModeSlot","handleSetCarriedItem"},at=@At("HEAD"),cancellable=true,remap=false)
    private void xianmen$slots(CallbackInfo ci){check(ci);}
    @Inject(method="handlePlayerAction",at=@At("HEAD"),cancellable=true,remap=false)
    private void xianmen$hands(ServerboundPlayerActionPacket packet,CallbackInfo ci){
        switch(packet.getAction()){
            case SWAP_ITEM_WITH_OFFHAND, DROP_ITEM, DROP_ALL_ITEMS -> check(ci);
            default -> {}
        }
    }
    private void check(CallbackInfo ci){
        ServerPlayer p=((ServerGamePacketListenerImpl)(Object)this).player;
        if(p.server.isSameThread() && (Cultivation.locked(p)||Cultivation.inDuel(p))){
            ci.cancel();
            p.containerMenu.sendAllDataToRemote();
            p.connection.send(new ClientboundSetCarriedItemPacket(p.getInventory().selected));
        }
    }
}
