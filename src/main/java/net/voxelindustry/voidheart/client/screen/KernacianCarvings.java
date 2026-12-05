package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;

import java.io.IOException;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every character of the Kernacian script cut at every turn, read once from the script atlas and shared by the Graving Table's screen and the slate lying on
 * the table in the world, so both carve alike.
 */
public final class KernacianCarvings
{
    public static final Identifier SCRIPT = Identifier.fromNamespaceAndPath(MODID, "textures/gui/kernacian_script.png");

    private static byte[][][] carvings;

    private KernacianCarvings()
    {
    }

    public static byte[][][] get(Minecraft minecraft)
    {
        if (carvings == null)
            carvings = read(minecraft);
        return carvings;
    }

    private static byte[][][] read(Minecraft minecraft)
    {
        var read = new byte[RuneScript.CHARACTERS][4][];
        int cell = RuneCarving.SOURCE;
        try (var stream = minecraft.getResourceManager().getResourceOrThrow(SCRIPT).open(); var atlas = NativeImage.read(stream))
        {
            // A resource pack's smaller script leaves the glyphs blank rather than reading past its edge
            if (atlas.getWidth() < RuneScript.CHARACTERS * cell || atlas.getHeight() < cell)
                throw new IOException("Kernacian script atlas is " + atlas.getWidth() + "x" + atlas.getHeight() + ", too small for its characters");
            for (int character = 0; character < RuneScript.CHARACTERS; character++)
            {
                var source = new byte[cell * cell];
                for (int y = 0; y < cell; y++)
                    for (int x = 0; x < cell; x++)
                    {
                        int pixel = atlas.getPixel(character * cell + x, y);
                        if (ARGB.alpha(pixel) < 128)
                            continue;
                        source[y * cell + x] = ARGB.red(pixel) > 230 && ARGB.green(pixel) > 230 ? RuneCarving.BODY : RuneCarving.LESSER;
                    }
                for (int turn = 0; turn < 4; turn++)
                    read[character][turn] = RuneCarving.carve(source, turn);
            }
        }
        catch (IOException exception)
        {
            for (var character : read)
                for (int turn = 0; turn < 4; turn++)
                    character[turn] = new byte[RuneCarving.SIZE * RuneCarving.SIZE];
        }
        return read;
    }
}
