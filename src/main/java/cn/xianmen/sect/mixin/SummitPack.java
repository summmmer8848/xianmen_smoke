package cn.xianmen.sect.mixin;

import java.nio.file.Path;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FolderRepositorySource.class)
abstract class SummitPack {
    @Shadow @Final private Path folder;
    @Inject(method="loadPacks",at=@At("HEAD"))
    private void xianmen$uplift(CallbackInfo ci){
        if(folder.getFileName()!=null && folder.getFileName().toString().startsWith("mcworld-"))
            cn.xianmen.sect.SummitPreset.prepare(folder);
    }
}
