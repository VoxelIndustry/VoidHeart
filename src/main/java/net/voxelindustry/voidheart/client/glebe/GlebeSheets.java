package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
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
import org.jspecify.annotations.Nullable;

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

    /** How brightly the trim of a strain feeding on ley or void lights itself, and how far it is laid off its leaf, in blocks. */
    private static final int   TRIM_GLOW = 7;
    private static final float TRIM_OFF  = 0.004F;

    private static final ModelDebugName DEBUG_NAME = () -> "voidheart:GlebeSheets";

    /** One grey sheet, the painted ones it stands for, by feed, and the trim alone of those that light it, null for the others. */
    private record Sheet(TextureAtlasSprite grey, TextureAtlasSprite[] painted, @Nullable TextureAtlasSprite[] lit, boolean trimmed)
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
            boolean trimmed = GlebeFoliage.TRIMMED.contains(name);
            var painted = new TextureAtlasSprite[feeds.size()];
            var lit = new TextureAtlasSprite[feeds.size()];
            for (int feed = 0; feed < painted.length; feed++)
            {
                var own = name + "_" + feeds.get(feed).name().toLowerCase(Locale.ROOT);
                painted[feed] = sprite(materials, own);
                if (trimmed && lights(feeds.get(feed)))
                    lit[feed] = sprite(materials, own + "_lit");
            }
            loaded[i] = new Sheet(sprite(materials, name), painted, lit, trimmed);
        }
        sheets = loaded;
        GlebeLids.loadSprites(materials);
    }

    private static TextureAtlasSprite sprite(MaterialBaker materials, String name)
    {
        return materials.get(new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name)), DEBUG_NAME).sprite();
    }

    /** Whether strains of a feed light their own trim, which `glebe_leaves.lua` draws alone for them. */
    public static boolean lights(Allele feed)
    {
        return feed == Allele.LEY || feed == Allele.VOID;
    }

    /**
     * Moves a face of a grey sheet onto a feed's painted one, if it is one of those; any other keeps its sheet, and its tint. A leaf whose trim lights
     * itself has it laid over it, added to what is laid over the cell once it is drawn.
     */
    static void paint(MutableQuadView quad, int feed, MutableMesh over)
    {
        float u = (quad.u(0) + quad.u(2)) / 2, v = (quad.v(0) + quad.v(2)) / 2;
        for (var sheet : sheets)
        {
            if (!sheet.holds(u, v))
                continue;
            var lit = sheet.lit[feed];
            if (lit != null)
            {
                var trim = over.emitter();
                trim.copyFrom(quad);
                move(trim, sheet.grey, lit);
                var out = quad.faceNormal();
                trim.translate(out.x() * TRIM_OFF, out.y() * TRIM_OFF, out.z() * TRIM_OFF);
                trim.tintIndex(PAINTED).chunkLayer(ChunkSectionLayer.CUTOUT).shadeDirectionOverride(Direction.UP).minLightmap(LightCoordsUtil.pack(TRIM_GLOW, 0));
                trim.emit();
            }
            move(quad, sheet.grey, sheet.painted[feed]);
            quad.tintIndex(PAINTED);
            // Its cut leaves gaps where the grey sheet's may have none
            quad.chunkLayer(ChunkSectionLayer.CUTOUT);
            // As bright whichever way it leans, so a strain's own leaf stands out of its bed
            if (sheet.trimmed)
                quad.shadeDirectionOverride(Direction.UP);
            return;
        }
    }

    private static void move(MutableQuadView quad, TextureAtlasSprite from, TextureAtlasSprite to)
    {
        float du = to.getU0() - from.getU0(), dv = to.getV0() - from.getV0();
        for (int i = 0; i < 4; i++)
            quad.uv(i, quad.u(i) + du, quad.v(i) + dv);
    }
}
