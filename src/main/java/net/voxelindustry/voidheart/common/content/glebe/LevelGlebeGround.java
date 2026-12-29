package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissures;
import net.voxelindustry.voidheart.common.energy.ley.LeyGrowers;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthState;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A level answering what its glebes ask of it, for one tick. A cell holds on to ground: a sturdy face of a block in the {@code glebe_ground} tag, or of
 * any block near a Trellis its planter set or a covenant mate widened to them. A carpet lies on it, a stalk stands on it or on the stalk below, up to {@link #STALK_HEIGHT} high, a creeper
 * clings to it on a wall or ceiling or climbs a stalk of its side, and a canopy hangs over it with two blocks open between. A root grows through natural soil with open air no more than {@link #ROOT_DEPTH} blocks of soil over it. Salt
 * stands in the way of all but the root. What feeds a cell is looked up once per tick, from the cell or the block over it, so roots see the sky: Void
 * where its draw on the fields round it, or on its pocket's reserve, was met ({@link GlebeVoidDraw}), Seep where a fissure leaks or a standing breach's flesh lies near, Carrion where a creature died lately, Blood where black blood
 * lies pooled or was poured lately.
 */
final class LevelGlebeGround implements GlebeGround
{
    /** Light a Light-fed cell needs, as crops do. */
    static final int LIGHT_FEED = 9;
    /** The most light a Dark-fed cell bears. */
    static final int DARK_FEED  = 6;
    /** How far a Water-fed cell finds water, as farmland does. */
    static final int WATER_REACH = 4;
    /** The tallest a stalk grows. */
    static final int STALK_HEIGHT = 4;
    /** How high a canopy hangs over its ground. */
    static final int CANOPY_HEIGHT = 3;
    /** How deep under open air a root grows. */
    static final int ROOT_DEPTH = 3;

    private final ServerLevel           level;
    private final GlebeState            state;
    private final Long2ByteOpenHashMap  fedCache = new Long2ByteOpenHashMap();
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    LevelGlebeGround(ServerLevel level, GlebeState state)
    {
        this.level = level;
        this.state = state;
    }

    @Override
    public boolean holds(long position, Allele habit, int lineage)
    {
        return holds(level, state, position, habit, state.ownerOf(lineage));
    }

    /** Whether a cell of the habit could stand here for the owner, also asked when a scion is planted. */
    static boolean holds(ServerLevel level, GlebeState state, long position, Allele habit, @Nullable UUID owner)
    {
        var pos = BlockPos.of(position);
        if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos))
            return false;
        var here = level.getBlockState(pos);
        if (!GlebeContent.roomFor(habit, here) || !GlebeContent.isCell(here) && habit != Allele.ROOT && SaltWard.isSalt(level, pos))
            return false;
        return switch (habit.kind())
        {
            case CARPET -> anchors(level, state, pos, Direction.DOWN, owner);
            case STALK -> anchors(level, state, pos, Direction.DOWN, owner) || stalkBelow(level, pos) < STALK_HEIGHT && stalkBelow(level, pos) > 0;
            case CREEPER -> walled(level, state, pos, owner) || staked(level, state, pos, owner);
            case CANOPY -> open(level, pos.below()) && open(level, pos.below(2)) && anchors(level, state, pos.below(CANOPY_HEIGHT - 1), Direction.DOWN, owner);
            case ROOT -> surfaceOver(level, pos) != null;
            default -> false;
        };
    }

    private static boolean walled(ServerLevel level, GlebeState state, BlockPos pos, @Nullable UUID owner)
    {
        for (var face : GlebeCreeperBlock.CLINGS)
        {
            if (anchors(level, state, pos, face, owner))
                return true;
        }
        return false;
    }

    /** Whether a stalk past sprouting, planted by the owner or a covenant mate, stands beside the spot for a creeper to climb. */
    private static boolean staked(ServerLevel level, GlebeState state, BlockPos pos, @Nullable UUID owner)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var at = pos.relative(side);
            var stalk = level.getBlockState(at);
            if (stalk.getBlock() instanceof GlebeStalkBlock && stalk.getValue(GlebeCellBlock.STAGE) > 0
                && state.sides(level, owner, state.ownerOf(state.glebe().lineageAt(at.asLong()))))
                return true;
        }
        return false;
    }

    @Override
    public boolean walled(long position, int lineage)
    {
        var pos = BlockPos.of(position);
        return level.isLoaded(pos) && walled(level, state, pos, state.ownerOf(lineage));
    }

    /** Whether the block on that side of the spot is ground with a sturdy face toward it. */
    private static boolean anchors(ServerLevel level, GlebeState state, BlockPos pos, Direction side, @Nullable UUID owner)
    {
        var at = pos.relative(side);
        var ground = level.getBlockState(at);
        if (!ground.isFaceSturdy(level, at, side.getOpposite()))
            return false;
        return ground.is(GlebeContent.GLEBE_GROUND) || state.trellisNear(level, pos.asLong(), owner);
    }

    private static int stalkBelow(ServerLevel level, BlockPos pos)
    {
        int count = 0;
        while (count < STALK_HEIGHT && level.getBlockState(pos.below(count + 1)).getBlock() instanceof GlebeStalkBlock)
            count++;
        return count;
    }

    /** Whether nothing solid stands there, a thicket gone in seconds aside. */
    private static boolean open(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return state.is(GlebeContent.GLEBE_THICKET) || state.getCollisionShape(level, pos).isEmpty();
    }

    /** The open air over a root, through no more than so much soil, or null when it lies too deep or under a floor. */
    static @Nullable BlockPos surfaceOver(ServerLevel level, BlockPos pos)
    {
        // Only through soil: a root never creeps under a floor laid over it
        for (int up = 1; up <= ROOT_DEPTH; up++)
        {
            var above = pos.above(up);
            if (open(level, above))
                return above;
            if (!GlebeContent.roomFor(Allele.ROOT, level.getBlockState(above)))
                return null;
        }
        return null;
    }

    @Override
    public boolean barred(long from, long to)
    {
        int x0 = BlockPos.getX(from), y0 = BlockPos.getY(from), z0 = BlockPos.getZ(from);
        int x1 = BlockPos.getX(to), y1 = BlockPos.getY(to), z1 = BlockPos.getZ(to);
        int samples = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)) * 2;
        for (int i = 1; i < samples; i++)
        {
            double t = (double) i / samples;
            int x = (int) Math.floor(x0 + 0.5 + (x1 - x0) * t);
            int z = (int) Math.floor(z0 + 0.5 + (z1 - z0) * t);
            int y = (int) Math.round(y0 + (y1 - y0) * t);
            for (int dy = -1; dy <= 1; dy++)
            {
                if (SaltWard.isSalt(level, probe.set(x, y + dy, z)))
                    return true;
            }
        }
        return false;
    }

    @Override
    public boolean fed(long position, Allele feed)
    {
        long key = position * 31 + feed.index();
        byte cached = fedCache.getOrDefault(key, (byte) -1);
        if (cached >= 0)
            return cached == 1;
        boolean fed = feeds(position, feed);
        fedCache.put(key, (byte) (fed ? 1 : 0));
        return fed;
    }

    private boolean feeds(long position, Allele feed)
    {
        var pos = BlockPos.of(position);
        if (!level.isLoaded(pos))
            return false;
        return switch (feed.kind())
        {
            case LIGHT -> light(pos) >= LIGHT_FEED;
            case DARK -> light(pos) <= DARK_FEED;
            case WATER -> nearWater(pos);
            case LEY -> LeyTopology.get(level).map(topology -> !topology.attachment(pos.getX(), pos.getZ()).isNone()).orElse(false)
                        || net.voxelindustry.voidheart.common.energy.grid.VoidGrid.inVerdantField(level, pos)
                        || LeyGrowers.supplyAt(level, pos) > 0;
            case VOID -> state.voidDraw().met(level, position);
            case SEEP -> VoidFissures.strengthAt(level, pos) > 0 || GlebeFeeds.fleshNear(level, pos);
            case CARRION -> state.carrionNear(pos, level.getGameTime());
            case BLOOD -> state.pouredNear(pos, level.getGameTime()) || GlebeFeeds.poolNear(level, pos);
            default -> false;
        };
    }

    @Override
    public boolean opens(long root, long position)
    {
        int x = BlockPos.getX(root);
        int z = BlockPos.getZ(root);
        for (int y = BlockPos.getY(root) + 1; y < BlockPos.getY(position); y++)
        {
            var between = new BlockPos(x, y, z);
            var state = level.getBlockState(between);
            // A canopy's own trunk stands in the way of nothing
            if (!open(level, between) && !state.is(GlebeContent.GLEBE_TRUNK) && !GlebeContent.roomFor(Allele.ROOT, state))
                return false;
        }
        return true;
    }

    @Override
    public boolean carries(long source, long position, Allele feed)
    {
        return feed != Allele.VOID || state.voidDraw().metFrom(level, position, source);
    }

    @Override
    public boolean sameSide(int lineage, int other)
    {
        return lineage == other || state.sides(level, state.ownerOf(lineage), state.ownerOf(other));
    }

    @Override
    public boolean mates(int lineage, int other)
    {
        if (lineage == other)
            return false;
        var owner = state.ownerOf(lineage);
        var with = state.ownerOf(other);
        return owner != null && with != null && !owner.equals(with) && Covenants.allied(level.getServer(), owner, with);
    }

    @Override
    public long[] trellises()
    {
        return state.trellises();
    }

    @Override
    public boolean trains(long trellis, int lineage)
    {
        return state.trellisServes(level, trellis, state.ownerOf(lineage));
    }

    @Override
    public boolean sprouts(long position)
    {
        var pos = BlockPos.of(position);
        if (!level.isLoaded(pos))
            return false;
        var here = level.getBlockState(pos);
        return GlebeContent.isCell(here) && !here.is(GlebeContent.GLEBE_ROOT) && !(level.getBlockState(pos.above()).getBlock() instanceof GlebeStalkBlock)
               && GlebeContent.HEDGE_CROSS.defaultBlockState().canSurvive(level, pos);
    }

    @Override
    public double quickening(long position, Allele feed)
    {
        return switch (feed.kind())
        {
            case VOID -> fed(position, feed) ? GlebeBalance.VOID_QUICKENING : 0;
            case BLOOD -> fed(position, feed) ? GlebeBalance.BLOOD_QUICKENING : 0;
            case LEY -> GlebeBalance.GROWER_QUICKENING * LeyGrowers.supplyAt(level, BlockPos.of(position));
            default -> 0;
        };
    }

    @Override
    public boolean marked(long position, Pressure pressure)
    {
        return state.marked(position, pressure, level.getGameTime());
    }

    /** Only once whoever planted it has studied Sport; what nobody planted is shaped by its place as it always was. */
    @Override
    public boolean shapes(int lineage)
    {
        var owner = state.ownerOf(lineage);
        return owner == null || Knowledge.of(level.getServer(), owner).getCompleted().contains(GlebeStudies.SPORT);
    }

    @Override
    public boolean dormant(long position)
    {
        return dormant(level, BlockPos.of(position));
    }

    /** Teeming lies dormant in a pocket, so none is a safe farm for it, and for good round where an overgrowth was closed. */
    static boolean dormant(ServerLevel level, BlockPos at)
    {
        return level.dimension() == VoidHeart.VOID_WORLD_KEY || OvergrowthState.get(level).scarred(at);
    }

    /** Only in a garden somebody who has studied Sport planted. */
    @Override
    public boolean conceives(int lineage, long position)
    {
        return !dormant(position) && state.ownerOf(lineage) != null && shapes(lineage);
    }

    private int light(BlockPos pos)
    {
        return Math.max(level.getRawBrightness(pos, 0), level.getRawBrightness(pos.above(), 0));
    }

    private boolean nearWater(BlockPos pos)
    {
        for (int dx = -WATER_REACH; dx <= WATER_REACH; dx++)
        {
            for (int dz = -WATER_REACH; dz <= WATER_REACH; dz++)
            {
                for (int dy = -1; dy <= 0; dy++)
                {
                    if (level.getFluidState(probe.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz)).is(FluidTags.WATER))
                        return true;
                }
            }
        }
        return false;
    }
}
