package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import net.voxelindustry.voidheart.common.content.glebe.herbal.GeneSketch;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every strain and gene sketch shown so far, drawn once each into one texture that scions, the Herbal and the Grafting Bench share, so a page of them is a
 * blit apiece. Strains showing the same genes share a sketch. Full, it draws over the one longest unseen. Only touched by the render thread.
 */
public final class StrainAtlas
{
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "dynamic/strain_atlas");

    private static final int SKETCH  = StrainSketch.SIZE;
    private static final int COLUMNS = 32;
    private static final int SIZE    = COLUMNS * SKETCH;

    /**
     * One sketch in the texture.
     *
     * @param pixels its colours, row by row, 0 for none
     */
    public record Cell(int index, int[][] pixels)
    {
        private int left()
        {
            return index % COLUMNS * SKETCH;
        }

        private int top()
        {
            return index / COLUMNS * SKETCH;
        }

        /** The texture's u this many of the sketch's pixels in from its left. */
        public float u(float x)
        {
            return (left() + x) / SIZE;
        }

        /** The texture's v this many of the sketch's pixels down from its top. */
        public float v(float y)
        {
            return (top() + y) / SIZE;
        }

        /** Draws the sketch, each of its pixels this many units wide, its colours multiplied by the tint. */
        public void blit(GuiGraphicsExtractor graphics, int x, int y, int unit, int tint)
        {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, left(), top(), SKETCH * unit, SKETCH * unit, SKETCH, SKETCH, SIZE, SIZE, tint);
        }
    }

    private static final LinkedHashMap<Object, Cell> CELLS = new LinkedHashMap<>(64, 0.75F, true);
    private static @Nullable DynamicTexture          texture;

    private StrainAtlas()
    {
    }

    public static Cell strain(Genome strain)
    {
        return cell(strain.shown(), () -> StrainSketch.draw(strain));
    }

    /** A strain's sketch as its scion shows it, a low plant raised to the middle of its slot. */
    public static Cell scion(Genome strain)
    {
        return cell(new Scion(strain.shown()), () -> raised(StrainSketch.draw(strain)));
    }

    public static Cell gene(Allele gene)
    {
        return cell(gene, () -> GeneSketch.draw(gene));
    }

    /** The dark shape of a gene not met yet. */
    public static Cell veiled(Allele gene)
    {
        return cell(new Veiled(gene), () -> GeneSketch.veil(GeneSketch.draw(gene)));
    }

    private record Scion(Genome strain)
    {
    }

    private record Veiled(Allele gene)
    {
    }

    private static int[][] raised(int[][] sketch)
    {
        int empty = 0;
        while (empty < SKETCH - 1 && Arrays.stream(sketch[empty]).allMatch(pixel -> pixel == 0))
            empty++;
        var pixels = new int[SKETCH][SKETCH];
        System.arraycopy(sketch, empty, pixels, empty - empty / 2, SKETCH - empty);
        return pixels;
    }

    private static Cell cell(Object key, Supplier<int[][]> sketch)
    {
        var cell = CELLS.get(key);
        if (cell != null)
            return cell;
        if (texture == null)
        {
            texture = new DynamicTexture("Strain sketches", SIZE, SIZE, true);
            Minecraft.getInstance().getTextureManager().register(TEXTURE, texture);
        }
        int index = CELLS.size();
        if (index >= COLUMNS * COLUMNS)
            index = CELLS.pollFirstEntry().getValue().index();
        cell = new Cell(index, sketch.get());
        try (var image = new NativeImage(SKETCH, SKETCH, false))
        {
            for (int y = 0; y < SKETCH; y++)
                for (int x = 0; x < SKETCH; x++)
                    image.setPixel(x, y, cell.pixels[y][x]);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), image, 0, 0, cell.left(), cell.top());
        }
        CELLS.put(key, cell);
        return cell;
    }
}
