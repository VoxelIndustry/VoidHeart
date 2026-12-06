package net.voxelindustry.voidheart.client.render.rune;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.voxelindustry.voidheart.client.screen.FaceRuneImage;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.screen.KernacianCarvings;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.complex.PieceOutline;
import org.jspecify.annotations.Nullable;

import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape.Cell;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a rune engraved in block faces needs to be drawn: its painting and what of it lights up when it fires, kept for the most recently drawn runes and released when pushed out, the pixels of its
 * strokes where sparkles catch, and the loop of each glyph's rim for its glint.
 */
public final class FaceRuneTextures
{
    private static final int KEPT = 48;
    /** Cells between the glyphs and the border round the whole rune: a pixel of the rune's sixteen a cell, and half the border's own. */
    private static final double OUTLINE_GAP = 1.25 / 16;
    /** The colour of the border round a rune with no element. */
    private static final int OUTLINE_RGB = 0x8A5CFF;

    /**
     * @param rims each glyph's rim, in cells from the slate's grid, with the colour of its glyph
     */
    /**
     * @param outline the border round the whole rune, a loop round each group of touching glyphs a little clear of them, in cells, with the rune's colour
     */
    public record Graved(Identifier texture, Identifier lit, List<FaceRuneImage.Stroke> strokes, List<Rim> rims, List<List<PieceOutline.Point>> outline,
                         int outlineRgb)
    {
    }

    public record Rim(List<PieceOutline.Point> loop, double length, int rgb, int seed)
    {
    }

    private record Key(Rune rune, int span)
    {
    }

    /** How lately a rune drawn is still taken to be on screen, so its textures are not released under a frame drawing it. */
    private static final long IN_USE_NS = 1_000_000_000L;

    private static final Map<Key, Graved> PAINTED = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<Key, Long>   DRAWN   = new HashMap<>();
    private static int next;
    private static @Nullable Identifier white;
    private static @Nullable Identifier softLine;
    /** Share of a soft line's width, from its middle, drawn fully opaque. */
    public static final double SOFT_CORE = 0.5;

    private FaceRuneTextures()
    {
    }

    public static Graved of(Rune rune, int span)
    {
        long now = Util.getNanos();
        var key = new Key(rune, span);
        var graved = PAINTED.get(key);
        if (graved != null)
        {
            DRAWN.put(key, now);
            return graved;
        }
        var minecraft = Minecraft.getInstance();
        var painted = FaceRuneImage.paint(rune, span, KernacianCarvings.get(minecraft));
        var rims = new ArrayList<Rim>();
        for (var placement : rune.placements())
        {
            var loop = PieceOutline.loop(placement.cells(), PieceOutline.RIM_INSET);
            rims.add(new Rim(loop, PieceOutline.length(loop), GravingScreen.rgb(placement.glyph()), placement.glyph().ordinal() * 397 + placement.x() * 31 + placement.y() * 17));
        }
        int id = next++;
        graved = new Graved(upload(minecraft, "dynamic/face_rune/" + id, painted.image()), upload(minecraft, "dynamic/face_rune/" + id + "_lit", painted.lit()),
                painted.strokes(), rims, outline(rune), rune.single(GlyphRole.ELEMENT).map(GravingScreen::rgb).orElse(OUTLINE_RGB));
        PAINTED.put(key, graved);
        DRAWN.put(key, now);
        // Oldest drawn first: once one was drawn lately, all the rest were, so more runes than kept are on screen and the cache grows instead
        var eldest = PAINTED.entrySet().iterator();
        while (PAINTED.size() > KEPT && eldest.hasNext())
        {
            var entry = eldest.next();
            if (now - DRAWN.get(entry.getKey()) < IN_USE_NS)
                break;
            minecraft.getTextureManager().release(entry.getValue().texture());
            minecraft.getTextureManager().release(entry.getValue().lit());
            DRAWN.remove(entry.getKey());
            eldest.remove();
        }
        return graved;
    }

    /** The loops round each group of the rune's glyphs touching edge to edge, {@link #OUTLINE_GAP} outside them. */
    private static List<List<PieceOutline.Point>> outline(Rune rune)
    {
        var left = new HashSet<Cell>();
        rune.placements().forEach(placement -> left.addAll(placement.cells()));
        var loops = new ArrayList<List<PieceOutline.Point>>();
        while (!left.isEmpty())
        {
            var group = new HashSet<Cell>();
            var queue = new ArrayDeque<Cell>();
            queue.add(left.iterator().next());
            while (!queue.isEmpty())
            {
                var cell = queue.poll();
                if (!left.remove(cell))
                    continue;
                group.add(cell);
                queue.add(new Cell(cell.x() + 1, cell.y()));
                queue.add(new Cell(cell.x() - 1, cell.y()));
                queue.add(new Cell(cell.x(), cell.y() + 1));
                queue.add(new Cell(cell.x(), cell.y() - 1));
            }
            loops.add(PieceOutline.loop(group, -OUTLINE_GAP));
        }
        return loops;
    }

    /**
     * A soft line across: opaque in its middle half, fading to nothing at its edges over a quarter each side, sampled smoothly, so a line drawn with it
     * shades its edges instead of stepping from pixel to pixel.
     */
    public static Identifier softLine()
    {
        if (softLine == null)
        {
            int width = 32;
            var image = new NativeImage(width, 1, true);
            for (int x = 0; x < width; x++)
            {
                double across = Math.abs((x + 0.5) / width - 0.5) * 2;
                double alpha = across <= SOFT_CORE ? 1 : Math.max(0, 1 - (across - SOFT_CORE) / (1 - SOFT_CORE));
                image.setPixel(x, 0, ((int) Math.round(alpha * alpha * (3 - 2 * alpha) * 255) << 24) | 0xFFFFFF);
            }
            var id = Identifier.fromNamespaceAndPath(MODID, "dynamic/face_rune/soft_line");
            var texture = new DynamicTexture(() -> "Soft line", image)
            {
                {
                    sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
                }
            };
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(id, texture);
            softLine = id;
        }
        return softLine;
    }

    /** A plain white texture, for what takes its colour from its vertices alone. */
    public static Identifier white()
    {
        if (white == null)
        {
            var image = new NativeImage(4, 4, true);
            image.fillRect(0, 0, 4, 4, 0xFFFFFFFF);
            white = upload(Minecraft.getInstance(), "dynamic/face_rune/white", image);
        }
        return white;
    }

    private static Identifier upload(Minecraft minecraft, String path, NativeImage image)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, path);
        var texture = new DynamicTexture(() -> "Face rune", image);
        texture.upload();
        minecraft.getTextureManager().register(id, texture);
        return id;
    }
}
