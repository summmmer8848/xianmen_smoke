package cn.xianmen.sect.mixin;

import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreateWorldScreen.class)
abstract class NewSummit {
    @Inject(method="<init>",at=@At("RETURN"))
    private void xianmen$seed(CallbackInfo ci){
        var settings=((CreateWorldScreen)(Object)this).getUiState();
        if(settings.getSeed().isEmpty())settings.setSeed("732916235");
    }
}
