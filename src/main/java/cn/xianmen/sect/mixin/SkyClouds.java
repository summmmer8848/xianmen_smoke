package cn.xianmen.sect.mixin;

import cn.xianmen.sect.Book;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Render through the cloud layer only for the survey camera. Never mutate video options.
@Mixin(Options.class)
abstract class SkyClouds {
    @Inject(method="getCloudsType",at=@At("HEAD"),cancellable=true)
    private void xianmen$clouds(CallbackInfoReturnable<CloudStatus> result){
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(mc!=null&&mc.screen!=null&&Book.flying())result.setReturnValue(CloudStatus.OFF);
    }
}
