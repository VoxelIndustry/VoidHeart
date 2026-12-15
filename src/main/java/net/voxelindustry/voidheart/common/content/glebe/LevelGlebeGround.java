package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * A level answering what its glebes ask of it, for one tick. A carpet cell stands in air or anything replaceable over the sturdy top of ground in the
 * {@code glebe_ground} tag, or of any block near its planter's Trellis; salt stands in its way. What feeds a cell is looked up once per tick.
 */
final class LevelGlebeGround implements GlebeGround
{
    /** Light a Light-fed cell needs, as crops do. */
    static final int LIGHT_FEED = 9;
    /** The most light a Dark-fed cell bears. */
    static final int DARK_FEED  = 6;
    /** How far a Water-fed cell finds water, as farmland does. */
    static final int WATER_REACH = 4;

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
        if (habit != Allele.CARPET)
            return false;
        var pos = BlockPos.of(position);
        if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos))
            return false;
        var here = level.getBlockState(pos);
        if (!GlebeContent.isCell(here) && !(here.canBeReplaced() && here.getFluidState().isEmpty() && !SaltWard.isSalt(level, pos)))
            return false;
        var below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP))
            return false;
        return ground.is(GlebeContent.GLEBE_GROUND) || state.trellisNear(level, position, owner);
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
        long key = position * 31 + feed.ordinal();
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
        return switch (feed)
        {
            case LIGHT -> level.getRawBrightness(pos, 0) >= LIGHT_FEED;
            case DARK -> level.getRawBrightness(pos, 0) <= DARK_FEED;
            case WATER -> nearWater(pos);
            case LEY -> LeyTopology.get(level).map(topology -> !topology.attachment(pos.getX(), pos.getZ()).isNone()).orElse(false);
            // Void, seep and carrion feeds come with the yields and feeds they belong to
            default -> false;
        };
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
