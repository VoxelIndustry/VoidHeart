package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The lids on what a Teeming strain bears, as its cells' own models hold them: shut ones, for good. {@link LidRender} draws those that open. A strain bearing
 * nothing an eye would fit has it in a small husk among its leaves instead.
 */
final class GlebeLids
{
    static final int   PIXELS = 16;
    /** How far a lid lies off what it is on, in pixels. */
    static final float OFF    = 0.06F;

    private static final float HUSK        = 4;
    /** How far a husk's middle stands from its plant's, in pixels, for a bare strain, one of crystals, a head's and a great plant's. */
    private static final float BARE        = 1.5F, CRYSTALS = 4.5F, HEAD = 5, GREAT = 8;
    private static final float ON_STALK    = 3, ON_ROOT = 5.5F;
    /** How high it stands in a bed, off a cane, over a root's soil and under a canopy's roof or what a creeper hangs from. */
    private static final float IN_BED      = 5, UP_CANE = 11, OVER_SOIL = 17.8F, UNDER_ROOF = 11.5F;
    /** How far out of its wall a creeper holds it. */
    private static final float OFF_WALL    = 3;
    private static final int   HUSK_LINING = 0xFFB4505C;
    /** A hooded pod is too dark for its lid's marks to be any darker. */
    private static final int   POD_FOLD    = 0xFF8C6CA4;

    private static volatile @Nullable TextureAtlasSprite sprite;

    private GlebeLids()
    {
    }

    static void loadSprites(MaterialBaker materials)
    {
        sprite = materials.get(new Material(Identifier.fromNamespaceAndPath(MODID, "block/glebe_lids")), () -> "voidheart:GlebeLids").sprite();
    }

    /** Whether a cell has anything to look out of. */
    static boolean ripe(BlockState state)
    {
        return state.hasProperty(GlebeCellBlock.STAGE) && state.hasProperty(GlebeCellBlock.YIELD) && state.getValue(GlebeCellBlock.STAGE) == Glebe.Stage.RIPE.ordinal();
    }

    /** Whether what a cell bears is itself soft enough to hold an eye. */
    static boolean fleshy(BlockState state)
    {
        int yield = state.getValue(GlebeCellBlock.YIELD);
        if (yield == GlebeCellBlock.BROUGHT)
            return true;
        return switch (GlebeCellBlock.yieldOf(state).kind())
        {
            case GLOW, FRUIT, SAP, SHADE, SPORES -> true;
            case null, default -> false;
        };
    }

    /** Where a ripe cell has its eye: on the largest piece of its harvest, given its faces, or in a husk; null if this one of its shapes bears nothing. */
    static @Nullable LidSeat seat(BlockState state, BlockPos pos, List<Vector3f[]> harvest)
    {
        return fleshy(state) ? LidSeat.among(harvest) : husk(state, pos);
    }

    private static LidSeat husk(BlockState state, BlockPos pos)
    {
        var random = new SplittableRandom(Mth.getSeed(pos));
        double heading = random.nextDouble() * Math.PI * 2;
        int yield = state.getValue(GlebeCellBlock.YIELD);
        float out = yield == GlebeCellBlock.GREAT || yield == GlebeCellBlock.BLOOM ? GREAT : switch (GlebeCellBlock.yieldOf(state).kind())
        {
            case ARMED -> HEAD;
            case ESSENCE -> CRYSTALS;
            case null, default -> BARE;
        };
        float high = IN_BED + random.nextInt(2);
        if (state.is(GlebeContent.GLEBE_CREEPER))
            return clinging(state, heading, Math.min(Math.max(out, 3), 6), random);
        if (state.is(GlebeContent.GLEBE_STALK))
        {
            out = Math.max(out, ON_STALK);
            high = UP_CANE;
        }
        else if (state.is(GlebeContent.GLEBE_ROOT))
        {
            out = Math.max(out, ON_ROOT);
            high = OVER_SOIL;
        }
        else if (state.is(GlebeContent.GLEBE_CANOPY))
            high = UNDER_ROOF;
        float yaw = offAxis((float) heading);
        return LidSeat.box(new Vector3f(8 + (float) Math.cos(heading) * out, high, 8 + (float) Math.sin(heading) * out), yaw, HUSK);
    }

    private static LidSeat clinging(BlockState state, double heading, float out, SplittableRandom random)
    {
        var face = Direction.NORTH;
        for (var cling : GlebeCreeperBlock.CLINGS)
            if (state.getValue(GlebeCreeperBlock.FACES.get(cling)))
            {
                face = cling;
                break;
            }
        float across = (float) Math.cos(heading) * out, along = (float) Math.sin(heading) * out;
        float in = 8 - OFF_WALL;
        var at = new Vector3f(8, 8, 8).add(face.getStepX() * in, face.getStepY() * in, face.getStepZ() * in);
        switch (face.getAxis())
        {
            case X -> at.add(0, along, across);
            case Y -> at.add(across, 0, along);
            case Z -> at.add(across, along, 0);
        }
        return LidSeat.box(at, offAxis(random.nextFloat() * 0.5F - 0.25F), HUSK);
    }

    /** A turn kept off the block's axes, in radians, as {@link net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage#offAxis} has it. */
    private static float offAxis(float yaw)
    {
        return (float) Math.toRadians(net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.offAxis((float) Math.toDegrees(yaw)));
    }

    /** What colour the marks of a cell's lid take: that of what they are drawn on. */
    static int marks(BlockState state)
    {
        if (!fleshy(state))
            return HUSK_LINING;
        var yield = GlebeCellBlock.yieldOf(state);
        return yield == Allele.SHADE ? POD_FOLD : GlebeTints.yield(yield);
    }

    /** Which way a shut one faces: out from its plant, or into the room off a wall. */
    static Vector3f outward(BlockState state, LidSeat seat)
    {
        var way = new Vector3f(seat.middle().x - 8, 0, seat.middle().z - 8);
        if (state.is(GlebeContent.GLEBE_CREEPER))
            way.negate();
        else
            way.y = 0.5F;
        return way.lengthSquared() < 0.3F ? new Vector3f(1, 0.3F, 0) : way.normalize();
    }

    /** Adds a cell's husk, if that is where its eye is, and a lid over it if it is shut for good. */
    static void lay(BlockState state, LidSeat seat, boolean shut, MutableMesh over)
    {
        var on = sprite;
        if (on == null)
            return;
        if (!fleshy(state))
            for (int side = 0; side < LidSeat.SIDES; side++)
            {
                var out = seat.out(side);
                var spot = seat.spot(side, new Vector3f(out).negate());
                quad(over, on, spot, Math.abs(out.y) > 0.9F ? 12 : 8, 0, 0xFFFFFFFF, false);
            }
        if (!shut)
            return;
        var way = outward(state, seat);
        int side = seat.outward(way);
        if (side < 0)
            return;
        var spot = seat.spot(side, way.negate());
        quad(over, on, spot, spot.pixels() == 4 ? 0 : 4, OFF, marks(state), GlebeCellBlock.yieldOf(state) == Allele.GLOW);
    }

    private static void quad(MutableMesh over, TextureAtlasSprite on, LidSeat.Spot spot, int u, float off, int color, boolean lit)
    {
        var quad = over.emitter();
        for (int i = 0; i < 4; i++)
        {
            var corner = spot.corner(i, off).div(PIXELS);
            quad.pos(i, corner);
            quad.uv(i, on.getU((u + (i >= 2 ? spot.pixels() : 0)) / (float) PIXELS), on.getV((i == 1 || i == 2 ? spot.pixels() : 0) / (float) PIXELS));
            quad.color(i, ARGB.opaque(color));
        }
        quad.tintIndex(-1).chunkLayer(ChunkSectionLayer.CUTOUT);
        if (lit)
            quad.minLightmap(LightCoordsUtil.FULL_BRIGHT);
        quad.emit();
    }
}
