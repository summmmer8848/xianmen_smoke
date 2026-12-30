package xianmen.hanart;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

@Mod(value="hanart_compat",dist=Dist.CLIENT)
public final class HanArt {
    public static volatile boolean enabled;
    public HanArt(IEventBus bus) { bus.addListener(HanArt::register); }
    private static void register(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((ResourceManagerReloadListener) manager -> {
            enabled=manager.getResource(ResourceLocation.withDefaultNamespace("hanart_compat.json")).isPresent();
            if(enabled) System.out.println("[HanArt] 1.21.1 compatibility active");
        });
    }
    // Integer noise for matching the original 1.20.1 material variation at fixed world positions.
    private static int blend(int n) {
        n=(61^n)^(n>>16);
        n*=9;
        n=(n^(n>>4))*0x27d4eb2d;
        return n^(n>>15);
    }
    public static int index(int x,int y,int z,int face) {
        return blend(y+blend(z+blend(x+blend(37+face)))) & Integer.MAX_VALUE;
    }
}
