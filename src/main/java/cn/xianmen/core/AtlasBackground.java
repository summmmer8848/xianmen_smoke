package cn.xianmen.core;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** Local choice shared by both atlas views. Only the selected external PNG occupies GPU memory. */
final class AtlasBackground {
    private record Choice(String id, String name, ResourceLocation texture, Path file) {}
    private static final List<Choice> PRESETS = List.of(
        new Choice("dawn", "晓山", InkMap.Art.SCROLL.texture, null),
        new Choice("peaks", "松涧", InkMap.Art.MOUNTAINS.texture, null),
        new Choice("mist", "云岫", InkMap.Art.MIST.texture, null));
    private final List<Choice> choices = new ArrayList<>();
    private Path preference;
    private int index, generation;
    private ResourceLocation custom;
    private String note;
    private double customAspect;

    double aspect() {
        if (custom != null) return customAspect;
        return texture().equals(InkMap.Art.MIST.texture) ? 2048.0 / 1208 : 1672.0 / 941;
    }

    void open(Minecraft mc) {
        Path dir = mc.gameDirectory.toPath().resolve("xianmen/atlas/backgrounds");
        preference = dir.resolveSibling("background.txt");
        choices.clear();
        choices.addAll(PRESETS);
        String previous = "";
        try {
            Files.createDirectories(dir);
            try (var paths = Files.list(dir)) {
                paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted().limit(128).forEach(p -> {
                        String file = p.getFileName().toString();
                        choices.add(new Choice("png/" + file, file.substring(0, file.length() - 4), null, p));
                    });
            }
            if (Files.isRegularFile(preference) && Files.size(preference) <= 2048)
                previous = Files.readString(preference).strip();
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger("xianmen/atlas").warn("Background directory unavailable", e);
        }
        index = 0;
        for (int i = 0; i < choices.size(); i++) if (choices.get(i).id.equals(previous)) index = i;
        select(false);
    }

    void close() {
        generation++;
        if (custom != null) Minecraft.getInstance().getTextureManager().release(custom);
        custom = null;
    }

    String name() { return note == null ? choices.get(index).name : note; }

    ResourceLocation texture() {
        var builtIn = choices.get(index).texture;
        if (builtIn != null) return builtIn;
        return custom != null ? custom : PRESETS.getFirst().texture;
    }

    void cycle(int direction) {
        index = Math.floorMod(index + direction, choices.size());
        select(true);
    }

    private void select(boolean save) {
        close();
        var choice = choices.get(index);
        note = null;
        if (choice.file == null) {
            if (save) remember(choice.id);
            return;
        }
        note = "展画中";
        int request = generation;
        var client = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> read(choice.file)).thenAccept(image -> client.execute(() -> {
            if (request != generation) {
                if (image != null) image.close();
                return;
            }
            if (image == null) { note = "图片不可用"; return; }
            customAspect = image.getWidth() / (double)image.getHeight();
            var texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            custom = client.getTextureManager().register("xianmen_scroll", texture);
            note = null;
            if (save) remember(choice.id);
        }));
    }

    private static NativeImage read(Path file) {
        try (var input = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            if (Files.size(file) > 24L * 1024 * 1024) return null;
            input.mark(32);
            if (input.readLong() != 0x89504e470d0a1a0aL || input.readInt() != 13 || input.readInt() != 0x49484452)
                return null;
            int w = input.readInt(), h = input.readInt();
            if (w <= 0 || h <= 0 || w > 4096 || h > 4096 || (long)w * h > 9_000_000) return null;
            input.reset();
            return NativeImage.read(input);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private void remember(String id) {
        try {
            Files.writeString(preference, id);
        } catch (IOException e) {
            note = "本次生效";
        }
    }
}
