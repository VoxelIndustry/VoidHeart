package net.voxelindustry.voidheart.client.render.rune;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.screen.KernacianCarvings;
import net.voxelindustry.voidheart.client.screen.SlateImage;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The painted textures of slates lying on Graving Tables, one pair per rune, kept for the few most recently drawn and released when pushed out.
 */
public final class SlateTextures
{
    private static final int  KEPT       = 24;
    /** Only a pair not drawn for this long is freed, so one queued for the frame being drawn is never released under it. */
    private static final long IDLE_MILLIS = 1_000;

    public record Pair(Identifier stone, Identifier glow)
    {
    }

    private static final Map<Rune, Long> DRAWN_AT = new HashMap<>();

    private static final Map<Rune, Pair> PAINTED = new LinkedHashMap<>(16, 0.75F, true);
    private static int next;

    private SlateTextures()
    {
    }

    public static Pair of(Rune rune)
    {
        long now = Util.getMillis();
        DRAWN_AT.put(rune, now);
        var painted = PAINTED.get(rune);
        if (painted != null)
            return painted;
        var minecraft = Minecraft.getInstance();
        var images = SlateImage.paint(rune, KernacianCarvings.get(minecraft));
        int id = next++;
        painted = new Pair(upload(minecraft, "dynamic/slate/" + id + "_stone", images[0]), upload(minecraft, "dynamic/slate/" + id + "_glow", images[1]));
        PAINTED.put(rune, painted);
        // Past the limit, free the least recently drawn pairs, but only those idle a while: with more slates in view than the limit, the cache grows instead
        var eldest = PAINTED.entrySet().iterator();
        while (PAINTED.size() > KEPT && eldest.hasNext())
        {
            var entry = eldest.next();
            if (now - DRAWN_AT.getOrDefault(entry.getKey(), 0L) < IDLE_MILLIS)
                break;
            minecraft.getTextureManager().release(entry.getValue().stone());
            minecraft.getTextureManager().release(entry.getValue().glow());
            DRAWN_AT.remove(entry.getKey());
            eldest.remove();
        }
        return painted;
    }

    private static Identifier upload(Minecraft minecraft, String path, NativeImage image)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, path);
        var texture = new DynamicTexture(() -> "Graved slate", image);
        texture.upload();
        minecraft.getTextureManager().register(id, texture);
        return id;
    }
}
