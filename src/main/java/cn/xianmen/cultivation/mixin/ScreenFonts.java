package cn.xianmen.cultivation.mixin;

import cn.xianmen.core.Brush;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Style once before widgets measure the caption, including screens that draw the field directly.
@Mixin(Screen.class)
abstract class ScreenFonts {
    @Shadow(remap=false) @Final @Mutable protected Component title;

    @Inject(method="<init>",at=@At("RETURN"),remap=false)
    private void xianmen$screenTitle(CallbackInfo ci){
        title=Brush.title(title);
    }
}

@Mixin(AbstractContainerScreen.class)
abstract class ContainerFonts {
    @Shadow(remap=false) @Final @Mutable protected Component playerInventoryTitle;

    @Inject(method="<init>",at=@At("RETURN"),remap=false)
    private void xianmen$inventoryTitle(CallbackInfo ci){
        playerInventoryTitle=Brush.subtitle(playerInventoryTitle);
    }
}
