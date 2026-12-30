package cn.xianmen.cultivation.mixin;

import cn.xianmen.cultivation.GlaiveComboFx;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** NeoForge posts the same event while mining. Only intercept the actual key press. */
@Mixin(Minecraft.class)
abstract class GlaivePress {
    @ModifyExpressionValue(method="startAttack",at=@At(value="INVOKE",
        target="Lnet/neoforged/neoforge/client/ClientHooks;onClickInput(ILnet/minecraft/client/KeyMapping;Lnet/minecraft/world/InteractionHand;)Lnet/neoforged/neoforge/client/event/InputEvent$InteractionKeyMappingTriggered;"),remap=false)
    private InputEvent.InteractionKeyMappingTriggered xianmen$press(InputEvent.InteractionKeyMappingTriggered e){
        GlaiveComboFx.press(e);
        return e;
    }
}
