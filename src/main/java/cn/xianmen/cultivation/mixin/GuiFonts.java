package cn.xianmen.cultivation.mixin;

import cn.xianmen.core.Brush;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiFonts {
    @ModifyVariable(method="setTitle",at=@At("HEAD"),argsOnly=true,ordinal=0,remap=false)
    private Component xianmen$title(Component title){
        return Brush.title(title);
    }

    @ModifyVariable(method="setSubtitle",at=@At("HEAD"),argsOnly=true,ordinal=0,remap=false)
    private Component xianmen$subtitle(Component subtitle){
        return Brush.subtitle(subtitle);
    }
}
