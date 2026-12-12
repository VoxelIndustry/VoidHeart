package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Deletes an invasion for review: its breach and its infestations, every block they grew and every creature of theirs. The flesh doesn't remember the
 * land it took, so flesh lying in the ground turns to dirt under grass, and the rest, ribs, veins, clusters, tentacles, acid, the core and whatever it
 * turned that stood over the ground, is cleared to air, or to water under the water's top where the world was made with water. Land another invasion
 * still holds is left to it.
 */
public final class InvasionPurge
{
    // How far past a breach's reach and a nexus's radius the purge still looks, and how deep under the top of a column
    private static final int MARGIN = 8;
    private static final int DEPTH  = 48;
    // How deep under where the land lay it looks however tall what stands on a column, past the flesh's depth and the pools dug in it
    private static final int UNDER  = 16;
    // How far past those it follows flesh that runs on
    private static final int BOUND  = 48;

    private InvasionPurge()
    {
    }

    /**
     * What a purge took away.
     */
    public record Purged(int blocks, int creatures, int infestations)
    {
    }

    /**
     * Purges the invasion of a node: its breach if it still has one or what remains of one reset, and every infestation gathering for it.
     */
    public static Purged purge(ServerLevel level, long node)
    {
        var breach = BreachState.get(level).breach(node);
        // What a breach reset earlier grew still stands, even if the node broke again since
        var remains = BreachState.get(level).remainsOf(node);
        // Round the breach, then round each nexus it planted
        List<double[]> areas = new ArrayList<>();
        if (breach != null)
            areas.add(new double[] { breach.x() + 0.5, breach.z() + 0.5, BreachGrowth.reach(breach.ribs()) + MARGIN });
        if (remains != null)
            areas.add(new double[] { remains.x() + 0.5, remains.z() + 0.5, BreachGrowth.reach(remains.ribs()) + MARGIN });
        var infestations = InfestationState.get(level).all().stream().filter(infestation -> infestation.node() == node).toList();
        for (var infestation : infestations)
            areas.add(new double[] { infestation.nexus().getX() + 0.5, infestation.nexus().getZ() + 0.5, InvasionBalance.NEXUS_RADIUS + MARGIN });

        var visited = new LongOpenHashSet();
        var queue = new ArrayDeque<long[]>();
        // Every column its fronts took, as their lobes stretch well past the reach and their roughness leaves islands no neighbour leads to
        if (breach != null && breach.isFormed())
            seedFront(BreachShapes.front(breach), breach.front(), breach.x(), breach.z(), visited, queue);
        if (remains != null)
            seedFront(BreachShapes.front(remains), remains.front(), remains.x(), remains.z(), visited, queue);
        for (var infestation : infestations)
            seedFront(BreachShapes.nexusFront(infestation.nexus()), infestation.front(), infestation.nexus().getX(), infestation.nexus().getZ(), visited, queue);
        if (breach != null)
            Breaches.reset(level, node);
        var others = others(level, node);
        int creatures = creatures(level, node, areas, others);

        // Every column of the areas, then on out through any column next to one that held something of the invasion, as the flesh's ragged edge runs
        // past its reach, though never past a bound round the areas nor into land another invasion holds
        int blocks = 0;
        for (var area : areas)
        {
            int radius = (int) Math.ceil(area[2]);
            int cx = (int) Math.floor(area[0]), cz = (int) Math.floor(area[1]);
            for (int x = cx - radius; x <= cx + radius; x++)
                for (int z = cz - radius; z <= cz + radius; z++)
                {
                    double dx = x + 0.5 - area[0], dz = z + 0.5 - area[1];
                    if (dx * dx + dz * dz <= area[2] * area[2] && visited.add(BlockPos.asLong(x, 0, z)))
                        queue.add(new long[] { x, z });
                }
        }
        while (!queue.isEmpty())
        {
            var next = queue.poll();
            int x = (int) next[0], z = (int) next[1];
            if (within(others, x, z, 0))
                continue;
            int changed = column(level, x, z, false);
            blocks += changed;
            if (changed == 0)
                continue;
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int nx = x + step[0], nz = z + step[1];
                if (within(areas, nx, nz, BOUND) && visited.add(BlockPos.asLong(nx, 0, nz)))
                    queue.add(new long[] { nx, nz });
            }
        }
        // Its records of a reset breach and of its infestations go only once the land is cleared, so a purge cut short can be run again
        for (var infestation : infestations)
            InfestationState.get(level).remove(infestation.nexus());
        BreachState.get(level).forget(node);
        return new Purged(blocks, creatures, infestations.size());
    }

    private static void seedFront(FleshFront front, int taken, int originX, int originZ, LongOpenHashSet visited, ArrayDeque<long[]> queue)
    {
        for (int index = 0; index < Math.min(taken, front.size()); index++)
        {
            int x = originX + front.dx(index), z = originZ + front.dz(index);
            if (visited.add(BlockPos.asLong(x, 0, z)))
                queue.add(new long[] { x, z });
        }
    }

    /**
     * The land the invasions left standing hold: round each breach, each one reset whose flesh still stands, and each nexus.
     */
    private static List<double[]> others(ServerLevel level, long node)
    {
        return held(level, other -> other != node);
    }

    /**
     * The land every standing invasion holds, which a closed breach's flesh dying back leaves to them.
     */
    static List<double[]> held(ServerLevel level)
    {
        return held(level, other -> true);
    }

    private static List<double[]> held(ServerLevel level, java.util.function.LongPredicate counts)
    {
        List<double[]> held = new ArrayList<>();
        for (var breach : BreachState.get(level).all())
            held.add(new double[] { breach.x() + 0.5, breach.z() + 0.5, BreachGrowth.reach(breach.ribs()) });
        for (var breach : BreachState.get(level).remains())
            if (counts.test(breach.node()))
                held.add(new double[] { breach.x() + 0.5, breach.z() + 0.5, BreachGrowth.reach(breach.ribs()) });
        for (var infestation : InfestationState.get(level).all())
            if (counts.test(infestation.node()))
                held.add(new double[] { infestation.nexus().getX() + 0.5, infestation.nexus().getZ() + 0.5, InvasionBalance.NEXUS_RADIUS });
        return held;
    }

    static boolean within(List<double[]> areas, int x, int z, int past)
    {
        for (var area : areas)
        {
            double dx = x + 0.5 - area[0], dz = z + 0.5 - area[1], bound = area[2] + past;
            if (dx * dx + dz * dz <= bound * bound)
                return true;
        }
        return false;
    }

    /**
     * Clears one column from its top down: flesh in the ground to grass where it lies open, or coarse dirt where it died back and leaves the land barren,
     * and dirt under; under the sea, flesh in the sea floor to the floor its biome lays ({@link SeaFloor}), clay where it hangs over a hollow; everything else of the invasion to air, or to
     * water under the water's top.
     */
    static int column(ServerLevel level, int x, int z, boolean barren)
    {
        level.getChunk(x >> 4, z >> 4);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        var chunks = level.getChunkSource();
        // Where the land lay when the world was made, as the flesh reckons its depth
        int land = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState()) - 1;
        // Over water, what it laid under the water's top, raft and tethers, gives way to water rather than air
        int surface = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState());
        int waterTop = BreachWaters.wet(surface, land + 1) ? BreachWaters.waterTop(surface) : Integer.MIN_VALUE;
        int bottom = Math.max(level.getMinY(), Math.min(top - DEPTH, Math.min(land, top) - UNDER));
        var pos = new BlockPos.MutableBlockPos(x, top, z);
        boolean covered = false;
        int changed = 0;
        for (int y = top; y >= bottom; y--)
        {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (!invasion(state))
            {
                if (!state.isAir() && state.getFluidState().isEmpty())
                    covered = true;
                continue;
            }
            BlockState with;
            if (y <= land && ground(state) && waterTop != Integer.MIN_VALUE)
                // The sea floor rots back to the floor its biome lays, never to grass or dirt
                with = seaFloor(level, pos);
            else if (y <= land && ground(state))
            {
                with = covered ? Blocks.DIRT.defaultBlockState() : barren ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                covered = true;
            }
            else
                with = y <= waterTop ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
            // Bile is cleared telling its neighbours, so what flowed from it drains rather than standing stale
            level.setBlock(pos, with, state.is(InvasionContent.BREACH_ACID) ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS);
            changed++;
        }
        return changed;
    }

    private static BlockState seaFloor(ServerLevel level, BlockPos pos)
    {
        // Over a hollow, water or air under it, sand and gravel would fall in: such a floor rots to clay, which holds
        var under = level.getBlockState(pos.below());
        if (under.isAir() || !under.getFluidState().isEmpty())
            return Blocks.CLAY.defaultBlockState();
        String biome = level.getBiome(pos).unwrapKey().map(key -> key.identifier().getPath()).orElse("ocean");
        var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.withDefaultNamespace(SeaFloor.floor(biome, pos.getX(), pos.getZ())));
        return block == Blocks.AIR ? Blocks.SAND.defaultBlockState() : block.defaultBlockState();
    }

    private static boolean invasion(BlockState state)
    {
        return FleshBlocks.isFlesh(state) || state.is(InvasionContent.BREACH_ACID);
    }

    private static boolean ground(BlockState state)
    {
        return state.is(InvasionContent.BREACH_FLESH) || state.is(InvasionContent.BREACH_GRISTLE) || state.is(InvasionContent.BREACH_BONE)
                || state.is(InvasionContent.FLESH_NEXUS);
    }

    /**
     * Discards every creature of the invasion wherever it is loaded, its gorgers, lampreys, cocoons, roe, spreaders and bile tentacles, and the shoggoths
     * and skates about its land but not on land another invasion holds.
     */
    private static int creatures(ServerLevel level, long node, List<double[]> areas, List<double[]> others)
    {
        var gone = new ArrayList<Entity>();
        gone.addAll(level.getEntities(InvasionContent.GORGER, gorger -> gorger.node() == node));
        gone.addAll(level.getEntities(InvasionContent.LAMPREY, lamprey -> lamprey.node() == node));
        gone.addAll(level.getEntities(InvasionContent.COCOON, cocoon -> cocoon.node() == node));
        gone.addAll(level.getEntities(InvasionContent.ROE, roe -> roe.node() == node));
        gone.addAll(level.getEntities(InvasionContent.BILE_TENTACLE, tentacle -> tentacle.node() == node));
        gone.addAll(level.getEntities(InvasionContent.SPREADER, spreader -> spreader.node() == node));
        if (!areas.isEmpty())
        {
            double minX = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (var area : areas)
            {
                minX = Math.min(minX, area[0] - area[2]);
                maxX = Math.max(maxX, area[0] + area[2]);
                minZ = Math.min(minZ, area[1] - area[2]);
                maxZ = Math.max(maxZ, area[1] + area[2]);
            }
            // The box spans every area and the land between, so only those in one are taken
            for (var shoggoth : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(minX, level.getMinY(), minZ, maxX, level.getMaxY(), maxZ),
                    mob -> mob instanceof LesserShoggoth || mob instanceof Skate))
            {
                int x = shoggoth.getBlockX(), z = shoggoth.getBlockZ();
                if (within(areas, x, z, 0) && !within(others, x, z, 0))
                    gone.add(shoggoth);
            }
        }
        gone.forEach(Entity::discard);
        return gone.size();
    }
}
