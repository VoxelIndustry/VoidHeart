package net.voxelindustry.voidheart.common.invasion;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * Refits a breach saved before breaches knew of water, once, in place, the first time all it covers is loaded. Such a breach over the sea already
 * stands where one formed today would: its core in the first air over the water and its mounds at the water's top. What it lacks is laid, and what it
 * did wrong is undone:
 * <ul>
 * <li>a tether under its core and under each rib standing, and its raft heart;</li>
 * <li>its front walked again from the start, laying raft over the water it took;</li>
 * <li>each pool whose acid touches water drained back to water, its tentacle's body taken down, and planned anew, as a cyst over water, keeping its
 * index for its bile tentacles;</li>
 * <li>any other acid of it touching water turned back to water;</li>
 * <li>each nexus it planted on the water tethered and walked again as a buoy, laying its islet.</li>
 * </ul>
 * Its mass, ribs, siege and creatures are kept, and every step can be done again harmlessly, so a server stopped part way refits again. Only once it is
 * done is its wet share saved, which marks it refitted.
 */
public final class BreachRefit
{
    private static final Logger LOGGER = LogUtils.getLogger();

    // How far below and above the core stray acid is looked for, round the pools' reach
    private static final int SWEEP_BELOW = 12;
    private static final int SWEEP_ABOVE = 6;

    // Held for review and tests, a breach waiting on its refit keeps waiting, so one laid back as before can be saved and loaded unfitted
    private static volatile boolean held;

    private BreachRefit()
    {
    }

    /**
     * Holds every refit off, or lets them run again, for review and tests.
     */
    public static void hold(boolean hold)
    {
        held = hold;
    }

    public static boolean isHeld()
    {
        return held;
    }

    /**
     * What a refit did.
     *
     * @param wetShare the share of its land under water, now saved
     * @param tethers  blocks of tether and raft heart laid
     * @param pools    pools drained and planned anew
     * @param acid     blocks of acid turned back to water or air, the pools' included
     * @param nexuses  nexuses planted on the water, tethered and walked again as buoys
     */
    public record Refit(float wetShare, int tethers, int pools, int acid, int nexuses)
    {
    }

    /**
     * Refits a breach not yet fitted, if all it covers is loaded.
     *
     * @return what it did, or null while it waits on something unloaded
     */
    public static @Nullable Refit refit(ServerLevel level, Breach breach)
    {
        if (!breach.isFormed() || !loaded(level, breach.core()))
            return null;
        float share = Breaches.wetShare(level, breach.x(), breach.z());
        var core = breach.core();
        // Over dry land nothing is laid, but a pool dug beside a pond is still drained
        int tethers = BreachTethers.layAll(level, breach);
        // The front takes its columns again from the start, laying the raft as it goes; ground already flesh is left as it is
        if (share > 0 && !breach.isFitted())
            breach.setFront(0);

        int pools = 0, acid = 0;
        var tentacles = breach.tentacles();
        for (int index = 0; index < tentacles.size(); index++)
        {
            var tentacle = tentacles.get(index);
            // Only the acid it has laid, so a cyst still being raised round its fill isn't taken for a pool in the water
            var laid = tentacle.fill().stream().filter(pos -> level.getBlockState(pos).is(InvasionContent.BREACH_ACID)).toList();
            if (laid.isEmpty() || !PoolContainment.touchesWater(laid, (x, y, z) -> water(level, x, y, z)))
                continue;
            acid += drain(level, tentacle.fill());
            for (var bile : level.getEntitiesOfClass(BileTentacle.class, new net.minecraft.world.phys.AABB(core).inflate(InvasionBalance.POOL_REACH + 4, 32,
                    InvasionBalance.POOL_REACH + 4), found -> found.heldBy(breach)))
                if (bile.pool() == index)
                    bile.discard();
            breach.regrowAt().remove(index);
            // Its old body, reaching for the pool in the sea, gives way too, so the new one grows alone toward its cyst
            for (var pos : tentacle.body())
                if (level.getBlockState(pos).is(InvasionContent.BREACH_TENTACLE))
                    level.setBlock(pos, drained(level, pos), Block.UPDATE_ALL);
            var planned = BreachTentacles.plan(level, core, breach, tentacle.rib(), index);
            if (planned != null)
                breach.replaceTentacle(index, planned);
            pools++;
        }
        acid += sweep(level, core);

        // Its nexuses planted on the water, each floating on a single block, become buoys: tethered, and walked again to lay their islets
        int nexuses = 0;
        for (var infestation : InfestationState.get(level).all())
        {
            var nexus = infestation.nexus();
            if (infestation.node() != breach.node() || !level.isLoaded(nexus) || !BreachTethers.isWater(level.getBlockState(nexus.below())))
                continue;
            tethers += BreachTethers.layUnder(level, nexus);
            infestation.setFront(0);
            InfestationState.get(level).changed();
            nexuses++;
        }

        breach.fit(share);
        BreachState.get(level).changed();
        LOGGER.info("Refitted the breach at {} for water: {}% of its land wet, {} blocks of tether laid, {} pools drained and planned anew, {} blocks of acid "
                + "cleared, {} nexuses on the water made buoys", core.toShortString(), Math.round(share * 100), tethers, pools, acid, nexuses);
        return new Refit(share, tethers, pools, acid, nexuses);
    }

    /**
     * Whether every chunk a refit touches is loaded: its pools' reach round the core, which holds its ribs too.
     */
    static boolean loaded(ServerLevel level, BlockPos core)
    {
        int reach = InvasionBalance.POOL_REACH + 4;
        for (int chunkX = (core.getX() - reach) >> 4; chunkX <= (core.getX() + reach) >> 4; chunkX++)
            for (int chunkZ = (core.getZ() - reach) >> 4; chunkZ <= (core.getZ() + reach) >> 4; chunkZ++)
                if (!level.isLoaded(new BlockPos(chunkX << 4, core.getY(), chunkZ << 4)))
                    return false;
        return true;
    }

    /**
     * What a block of acid in water becomes again: water up to the water's top as the world made it, air over it.
     */
    static BlockState drained(ServerLevel level, BlockPos pos)
    {
        var chunks = level.getChunkSource();
        int surface = chunks.getGenerator().getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState());
        int floor = chunks.getGenerator().getBaseHeight(pos.getX(), pos.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState());
        boolean underWater = BreachWaters.wet(surface, floor) && pos.getY() <= BreachWaters.waterTop(surface);
        // Or wherever water stands beside it, as in a hole dug at the water's edge
        if (!underWater)
            for (var side : new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP })
                if (level.getBlockState(pos.relative(side)).getFluidState().isSource()
                        && level.getBlockState(pos.relative(side)).getFluidState().is(net.minecraft.tags.FluidTags.WATER))
                {
                    underWater = true;
                    break;
                }
        return underWater ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    private static int drain(ServerLevel level, List<BlockPos> fill)
    {
        int drained = 0;
        // From the top down, so what was over a block is settled before it
        var order = new ArrayList<>(fill);
        order.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed());
        for (var pos : order)
        {
            if (!level.getBlockState(pos).is(InvasionContent.BREACH_ACID))
                continue;
            level.setBlock(pos, drained(level, pos), Block.UPDATE_ALL);
            drained++;
        }
        return drained;
    }

    /**
     * Turns back any acid within the pools' reach that touches water, and what it touches of the same acid in turn, so nothing that flowed out of a pool
     * dug into the sea stays in it.
     */
    private static int sweep(ServerLevel level, BlockPos core)
    {
        int reach = InvasionBalance.POOL_REACH + 2;
        var queue = new LongArrayFIFOQueue();
        var queued = new LongOpenHashSet();
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = core.getX() - reach; x <= core.getX() + reach; x++)
            for (int z = core.getZ() - reach; z <= core.getZ() + reach; z++)
                for (int y = core.getY() - SWEEP_BELOW; y <= core.getY() + SWEEP_ABOVE; y++)
                {
                    cursor.set(x, y, z);
                    if (level.getBlockState(cursor).is(InvasionContent.BREACH_ACID) && touchesWater(level, cursor) && queued.add(cursor.asLong()))
                        queue.enqueue(cursor.asLong());
                }
        int cleared = 0;
        while (!queue.isEmpty())
        {
            var pos = BlockPos.of(queue.dequeueLong());
            if (!level.getBlockState(pos).is(InvasionContent.BREACH_ACID))
                continue;
            level.setBlock(pos, drained(level, pos), Block.UPDATE_ALL);
            cleared++;
            for (var side : Direction.values())
            {
                var next = pos.relative(side);
                if (level.getBlockState(next).is(InvasionContent.BREACH_ACID) && touchesWater(level, next) && queued.add(next.asLong()))
                    queue.enqueue(next.asLong());
            }
        }
        return cleared;
    }

    private static boolean touchesWater(ServerLevel level, BlockPos pos)
    {
        for (var side : Direction.values())
        {
            var next = pos.relative(side);
            if (water(level, next.getX(), next.getY(), next.getZ()))
                return true;
        }
        return false;
    }

    private static boolean water(ServerLevel level, int x, int y, int z)
    {
        return level.getBlockState(new BlockPos(x, y, z)).getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    /**
     * Lays a breach back as one made before breaches knew of water, for review and tests: its tethers and raft go back to water, each cyst it raised is
     * taken down and its pool dug into the water instead, filled with acid there, its nexuses on the water lose their tethers, and its fitting is
     * forgotten, so the refit runs again on its next tick.
     *
     * @return how many pools were laid back into the water
     */
    public static int unfit(ServerLevel level, Breach breach)
    {
        var core = breach.core();
        int reach = BreachGrowth.reach(breach.ribs()) + 4;
        var cursor = new BlockPos.MutableBlockPos();
        // Tethers and raft back to water, from the water's top down
        for (int x = core.getX() - reach; x <= core.getX() + reach; x++)
            for (int z = core.getZ() - reach; z <= core.getZ() + reach; z++)
                for (int y = core.getY() - 1; y >= level.getMinY(); y--)
                {
                    cursor.set(x, y, z);
                    var state = level.getBlockState(cursor);
                    boolean tether = y <= core.getY() - 2 && state.is(InvasionContent.RIB_SINEW);
                    if (!tether && !state.is(InvasionContent.BREACH_BLOAT))
                    {
                        if (y < core.getY() - 2)
                            break;
                        continue;
                    }
                    level.setBlock(cursor, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                }

        int pools = 0;
        var tentacles = breach.tentacles();
        for (int index = 0; index < tentacles.size(); index++)
        {
            var tentacle = tentacles.get(index);
            if (tentacle.build().isEmpty())
                continue;
            for (var pos : tentacle.fill())
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (var pos : tentacle.build())
                level.setBlock(pos, tentacle.isFloor(pos) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            // As the old tentacles dug: the bowl's cells at the water's top and one under, filled with acid among the water
            var fill = new ArrayList<BlockPos>();
            for (var pos : tentacle.fill())
                if (pos.getY() == tentacle.fill().getFirst().getY())
                {
                    fill.add(pos.below());
                    fill.add(pos.below(2));
                }
            for (var pos : fill)
                level.setBlock(pos, InvasionContent.BREACH_ACID.defaultBlockState(), Block.UPDATE_ALL);
            // Its body lay on the water then, never climbing a rim
            var body = new ArrayList<BlockPos>();
            for (var pos : tentacle.body())
            {
                if (pos.getY() > tentacle.fill().getFirst().getY() - 1)
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                else
                    body.add(pos);
            }
            breach.replaceTentacle(index, new Tentacle(tentacle.rib(), Tentacle.Stage.DONE, 0, body, fill, fill));
            pools++;
        }
        // Its nexuses on the water float on a single block again, untethered
        for (var infestation : InfestationState.get(level).all())
        {
            if (infestation.node() != breach.node() || !level.isLoaded(infestation.nexus()))
                continue;
            var under = infestation.nexus().below().mutable();
            while (under.getY() >= level.getMinY() && level.getBlockState(under).is(InvasionContent.RIB_SINEW))
            {
                level.setBlock(under, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                under.move(0, -1, 0);
            }
        }
        breach.forgetFitting();
        BreachState.get(level).changed();
        return pools;
    }
}
