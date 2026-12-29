package net.voxelindustry.voidheart.client.render.overgrowth;

import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.glebe.GlebeSheets;
import net.voxelindustry.voidheart.client.glebe.GlebeTints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.StrainSketch;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth.Piece;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureGrowth.Sprite;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureSite;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureSown;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Verdures;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The Verdure as {@link VerdureGrowth} has it grow, painted on the sheet of its founder's feed, which `glebe_leaves.lua` draws. */
public class VerdureModel extends WrapperBlockStateModel
{
    private static final float LEAVES = 64, BORNE_WIDE = 64, BORNE_HIGH = 16, BLOCK = 16;

    /** How brightly the trim of a strain feeding on ley or void lights itself, and how far it is laid off its leaf, in pixels. */
    private static final int   TRIM_GLOW = 9;
    private static final float TRIM_OFF  = 0.08F;
    /** How many of the things it bears by the Monstrance look, and how many at a distance in blocks and past it. */
    private static final float LOOK_NEAR = 0.6F, LOOK_FAR = 0.06F, LOOKS_TO = 90;

    private static final ModelDebugName DEBUG_NAME = () -> "voidheart:VerdureModel";

    /** What each colour the Verdure turns is called on its sheets, in order. */
    private static final String[] TURNS = { "gold", "copper", "brown" };
    /** How many of its pieces are a colour behind the rest, and how many have fallen by each. */
    private static final float    BEHIND = 0.34F;
    private static final float[]  FALLEN = { 0, 0, 0.16F, 0.5F, 0 };
    /** What it bore, browned. */
    private static final int      WITHERED = 0xFF7A5A40;

    /** By feed, and last the grey one for a chunk that hasn't told its strain. */
    private static volatile Material.Baked @Nullable [] leaves;
    /** The same by the colour turned to first. */
    private static volatile TextureAtlasSprite @Nullable [][] turned;
    private static volatile @Nullable TextureAtlasSprite @Nullable [] lit;
    private static volatile @Nullable TextureAtlasSprite borne;

    public VerdureModel(BlockStateModel wrapped)
    {
        super(wrapped);
    }

    public static void loadSprites(MaterialBaker materials)
    {
        var feeds = Allele.of(Locus.FEED);
        var own = new Material.Baked[feeds.size() + 1];
        var trims = new TextureAtlasSprite[feeds.size() + 1];
        for (int feed = 0; feed < feeds.size(); feed++)
        {
            var name = "verdure_" + feeds.get(feed).name().toLowerCase(Locale.ROOT);
            own[feed] = material(materials, name);
            if (GlebeSheets.lights(feeds.get(feed)))
                trims[feed] = material(materials, name + "_lit").sprite();
        }
        own[feeds.size()] = material(materials, "verdure");
        var turns = new TextureAtlasSprite[TURNS.length][feeds.size() + 1];
        for (int turn = 0; turn < TURNS.length; turn++)
            for (int feed = 0; feed <= feeds.size(); feed++)
                turns[turn][feed] = material(materials, "verdure_" + (feed == feeds.size() ? "" : feeds.get(feed).name().toLowerCase(Locale.ROOT) + "_") + TURNS[turn]).sprite();
        turned = turns;
        leaves = own;
        lit = trims;
        borne = material(materials, "verdure_yields").sprite();
    }

    private static Material.Baked material(MaterialBaker materials, String name)
    {
        return materials.get(new Material(Identifier.fromNamespaceAndPath(MODID, "block/" + name)), DEBUG_NAME);
    }

    private static int feed(@Nullable VerdureSown sown)
    {
        int feed = sown == null ? -1 : Allele.of(Locus.FEED).indexOf(sown.strain().expressed(Locus.FEED));
        return feed < 0 ? Allele.of(Locus.FEED).size() : feed;
    }

    @Override
    public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> cullTest)
    {
        if (leaves == null)
            return;
        var sown = ShownVerdure.at(pos);
        int feed = feed(sown);
        var yield = sown == null ? Allele.NOTHING : sown.strain().expressed(Locus.YIELD);
        var temper = sown == null ? Allele.INERT : sown.strain().expressed(Locus.TEMPER);
        int yields = yield == Allele.NOTHING ? 0xFF9AC070 : GlebeTints.yield(yield);
        int turn = state.getValue(VerdureBlock.TURN);
        if (turn > 0)
        {
            turns(emitter, turn == TURNS.length + 1 ? VerdureGrowth.litter(state.getSeed(pos)) : pieces(level, pos, state, sown, yield, temper), feed, turn, yields, pos);
            return;
        }
        for (var piece : pieces(level, pos, state, sown, yield, temper))
            draw(emitter, piece, feed, yields, yield == Allele.GLOW, piece.sprite() == Sprite.KNOB ? StrainSketch.temperColour(temper) : -1);
    }

    /** What has turned: a colour a piece, some behind the rest, and fewer leaves at each until what is left lies on the ground. */
    private static void turns(QuadEmitter emitter, List<Piece> pieces, int feed, int turn, int yields, BlockPos pos)
    {
        for (int i = 0; i < pieces.size(); i++)
        {
            var piece = pieces.get(i);
            // Both faces of a leaf, and all it is bent into, have one foot and go as one
            float rolled = VerdureSite.roll(pos.getX() * 31 + piece.of(), pos.getY(), pos.getZ()), falls = VerdureSite.roll(pos.getX(), pos.getY() * 17 + piece.of(), pos.getZ());
            boolean bed = piece.sprite() == Sprite.MAT || piece.sprite() == Sprite.OTHER_MAT || piece.sprite() == Sprite.BARK;
            if (!bed && falls < FALLEN[turn])
                continue;
            int shows = Math.min(turn, TURNS.length) - (rolled < BEHIND ? 1 : 0);
            if (!piece.sprite().leaf)
            {
                lay(emitter, piece, borne, turn == 1 ? ARGB.linearLerp(0.5F, piece.tints() ? yields : -1, WITHERED) : WITHERED, 0);
                emitter.emit();
                continue;
            }
            lay(emitter, piece, shows == 0 ? leaves[feed].sprite() : turned[shows - 1][feed], -1, 0);
            if (piece.sprite().trimmed())
                emitter.shadeDirectionOverride(Direction.UP);
            emitter.emit();
        }
    }

    private static List<Piece> pieces(BlockAndTintGetter level, BlockPos pos, BlockState state, @Nullable VerdureSown sown, Allele yield, Allele temper)
    {
        long seed = state.getSeed(pos);
        int stage = state.getValue(VerdureBlock.STAGE);
        boolean bears = stage == VerdureBlock.RIPE && (state.getValue(VerdureBlock.PART) == VerdureBlock.Part.CROWN || VerdureSite.bears(pos.getX(), pos.getY(), pos.getZ()));
        var borne = bears ? borne(yield) : null;
        boolean looks = bears && sown != null && looks(pos, sown.from());
        var site = VerdureSite.at(pos.getX(), pos.getZ());
        if (site != null && state.getValue(VerdureBlock.PART) == VerdureBlock.Part.CROWN)
            return VerdureGrowth.crown(seed, site, borne, looks);
        if (site != null && state.getValue(VerdureBlock.PART) == VerdureBlock.Part.STEM)
        {
            var pieces = new ArrayList<Piece>();
            VerdureGrowth.stem(pieces, seed, site, BLOCK, mark(temper));
            return pieces;
        }
        var clings = new ArrayList<VerdureGrowth.Lie>();
        for (var on : Direction.values())
            if (Verdures.clings(level, pos, on))
                clings.add(Verdures.lie(level, pos, on));
        var pieces = VerdureGrowth.patch(seed, stage, clings, borne, looks);
        var above = level.getBlockState(pos.above());
        if (site != null && above.getBlock() instanceof VerdureBlock && above.getValue(VerdureBlock.PART) != VerdureBlock.Part.PATCH)
            VerdureGrowth.stem(pieces, seed, site, BLOCK, null);
        return pieces;
    }

    private static boolean looks(BlockPos pos, BlockPos from)
    {
        float off = Math.min(1, (float) Math.sqrt(pos.distSqr(from)) / LOOKS_TO);
        return VerdureSite.roll(pos.getX(), pos.getY(), pos.getZ()) < LOOK_NEAR + (LOOK_FAR - LOOK_NEAR) * off;
    }

    private static Sprite borne(Allele yield)
    {
        return switch (yield.kind())
        {
            case GLOW -> Sprite.LANTERN;
            case ESSENCE -> Sprite.CRYSTAL;
            case SHADE -> Sprite.POD;
            case ARMED -> Sprite.BURR;
            case NOTHING -> Sprite.BUD;
            case null, default -> Sprite.SKIN;
        };
    }

    private static @Nullable Sprite mark(Allele temper)
    {
        return switch (temper.kind())
        {
            case THORNED -> Sprite.THORN;
            case SNARING -> Sprite.COIL;
            case SOPORIFIC -> Sprite.BELL;
            case NOURISHING -> Sprite.BLOSSOM;
            case HUNGRY -> Sprite.TRAP;
            case null -> Sprite.KNOB;
            default -> null;
        };
    }

    private static void draw(QuadEmitter emitter, Piece piece, int feed, int yields, boolean glows, int tint)
    {
        boolean leaf = piece.sprite().leaf;
        boolean trimmed = leaf && piece.sprite().trimmed();
        lay(emitter, piece, leaf ? leaves[feed].sprite() : borne, piece.tints() ? yields : tint, 0);
        // As bright whichever way it leans, so what carries the strain's colours stands out of the bed
        if (trimmed || !leaf)
            emitter.shadeDirectionOverride(Direction.UP);
        if (piece.tints() && glows)
            emitter.minLightmap(LightCoordsUtil.FULL_BRIGHT);
        emitter.emit();
        if (!trimmed || lit[feed] == null)
            return;
        lay(emitter, piece, lit[feed], -1, TRIM_OFF);
        emitter.shadeDirectionOverride(Direction.UP).minLightmap(LightCoordsUtil.pack(TRIM_GLOW, 0)).emit();
    }

    private static void lay(QuadEmitter emitter, Piece piece, TextureAtlasSprite sheet, int tint, float off)
    {
        var sprite = piece.sprite();
        float wide = sprite.leaf ? LEAVES : BORNE_WIDE, high = sprite.leaf ? LEAVES : BORNE_HIGH;
        var corners = piece.corners();
        var out = off == 0 ? new Vector3f() : new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[2]).sub(corners[1])).normalize(off);
        for (int i = 0; i < 4; i++)
        {
            boolean left = i < 2, foot = i == 1 || i == 2;
            var corner = corners[i];
            emitter.pos(i, (corner.x + out.x) / BLOCK, (corner.y + out.y) / BLOCK, (corner.z + out.z) / BLOCK);
            emitter.uv(i, sheet.getU((sprite.u + (left ? piece.u0() : piece.u1())) / wide), sheet.getV((sprite.v + (foot ? piece.v1() : piece.v0())) / high));
            emitter.color(i, ARGB.scaleRGB(tint, foot ? piece.foot() : piece.tip()));
        }
        emitter.tintIndex(-1).chunkLayer(ChunkSectionLayer.CUTOUT).ambientOcclusion(TriState.FALSE);
    }

    /** What it looks like hangs on what it lies on, so its faces are never kept. */
    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random)
    {
        return null;
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state)
    {
        return leaves == null ? super.particleMaterial(level, pos, state) : leaves[feed(ShownVerdure.at(pos))];
    }
}
