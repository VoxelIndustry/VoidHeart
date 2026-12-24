package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The sheets each feed's leaves are painted on, its own green, cut and trim, which `.claude/tools/glebe_leaves.lua` draws. The cells' models name one grey
 * copy of them; a face of one is moved onto its strain's as it is drawn, so no feed needs models of its own.
 */
public final class GlebeSheets
{
    /** The tint layer a painted face takes: none of its own, but what browns a wilted plant. */
    public static final int PAINTED = 3;

    /** How brightly the trimmed leaves of a strain feeding on ley or void light themselves. */
    private static final int TRIM_GLOW = 5;

    private static final ModelDebugName DEBUG_NAME = () -> "voidheart:GlebeSheets";

    /** One grey sheet, and the painted ones it stands for, by feed. */
    private record Sheet(TextureAtlasSprite grey, TextureAtlasSprite[] painted, boolean trimmed)
    {
        boolean holds(float u, float v)
        {
            return u > grey.getU0() && u < grey.getU1() && v > grey.getV0() && v < grey.getV1();
        }
    }

    private static volatile Sheet[] sheets = {};

    private GlebeSheets()
    {
    }

    public static void loadSprites(MaterialBaker materials)
    {
        var feeds = Allele.of(Locus.FEED);
        var loaded = new Sheet[GlebeFoliage.PAINTED.size()];
        for (int i = 0; i < loaded.length; i++)
        {
            var name = GlebeFoliage.PAINTED.get(i);
            var painted = new TextureAtlasSprite[feeds.size()];
            for (int feed = 0; feed < painted.length; feed++)
                painted[feed] = sprite(materials, name + "_" + feeds.get(feed).name().toLowerCase(Locale.ROOT));
            loaded[i] = new Sheet(sprite(materials, name), painted, GlebeFoliage.TRIMMED.contains(name));
        }
        sheets = loaded;
    }

    private static TextureAtlasSprite sprite(MaterialBaker materials, String name)
    {
        return materials.get(new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name)), DEBUG_NAME).sprite();
    }

    /** Whether strains of a feed light their own trim. */
    private static boolean glows(int feed)
    {
        var allele = Allele.of(Locus.FEED).get(feed);
        return allele == Allele.LEY || allele == Allele.VOID;
    }

    /** Moves a face of a grey sheet onto a feed's painted one, if it is one of those; any other keeps its sheet, and its tint. */
    static void paint(MutableQuadView quad, int feed)
    {
        float u = (quad.u(0) + quad.u(2)) / 2, v = (quad.v(0) + quad.v(2)) / 2;
        for (var sheet : sheets)
        {
            if (!sheet.holds(u, v))
                continue;
            var painted = sheet.painted[feed];
            float du = painted.getU0() - sheet.grey.getU0(), dv = painted.getV0() - sheet.grey.getV0();
            for (int i = 0; i < 4; i++)
                quad.uv(i, quad.u(i) + du, quad.v(i) + dv);
            quad.tintIndex(PAINTED);
            // Its cut leaves gaps where the grey sheet's may have none
            quad.chunkLayer(ChunkSectionLayer.CUTOUT);
            if (sheet.trimmed)
            {
                // As bright whichever way it leans, so a strain's own leaf stands out of its bed
                quad.shadeDirectionOverride(Direction.UP);
                if (glows(feed))
                    quad.minLightmap(LightCoordsUtil.pack(TRIM_GLOW, 0));
            }
            return;
        }
    }
}
