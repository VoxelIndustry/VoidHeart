package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * A garden some of whose strains show Teeming: every planting of one side near another, whatever it shows, so a plain bed between two joins them.
 *
 * @param plantings every planting in it
 * @param teeming   those that show Teeming
 * @param lineages  the lineages of those that have ripened, which is how far along the garden is
 */
public record TeemingGarden(List<Glebe.Planting> plantings, List<Glebe.Planting> teeming, TreeSet<Integer> lineages)
{
    /** The side of the cubes a planting is measured by, in blocks: its cells one by one would be too many to compare. */
    private static final int CUBE = 4;

    /** What the lids of its strains do. */
    Lids lids()
    {
        return lineages.isEmpty() ? Lids.NONE : lineages.size() == 1 ? Lids.SHUT : Lids.OPEN;
    }

    /** Whether a ripening or ripe strain of it that shows Teeming grows within so many blocks of a place. */
    public boolean near(Vec3 at, double within)
    {
        for (var planting : teeming)
            for (long cell : planting.cells())
                if (at.distanceToSqr(BlockPos.getX(cell) + 0.5, BlockPos.getY(cell) + 0.5, BlockPos.getZ(cell) + 0.5) <= within * within)
                    return true;
        return false;
    }

    /** The lids of every planting that has any, by its id. */
    static Int2ObjectMap<Lids> lidsOf(Glebe glebe, GlebeGround ground)
    {
        return lidsOf(in(glebe, ground));
    }

    static Int2ObjectMap<Lids> lidsOf(List<TeemingGarden> gardens)
    {
        if (gardens.isEmpty())
            return Int2ObjectMaps.emptyMap();
        var lids = new Int2ObjectOpenHashMap<Lids>();
        for (var garden : gardens)
            if (garden.lids() != Lids.NONE)
                garden.teeming.forEach(planting -> lids.put(planting.id(), garden.lids()));
        return lids;
    }

    /** Every such garden of a glebe. One with nothing showing Teeming is asked no more than that. */
    static List<TeemingGarden> in(Glebe glebe, GlebeGround ground)
    {
        var waiting = new ArrayList<Plot>();
        boolean any = false;
        for (var planting : glebe.standing())
        {
            if (planting.size() == 0)
                continue;
            boolean teems = glebe.teems(planting, ground);
            any |= teems;
            waiting.add(new Plot(planting, teems));
        }
        var gardens = new ArrayList<TeemingGarden>();
        while (any)
        {
            var first = waiting.stream().filter(plot -> plot.teems).findFirst().orElse(null);
            if (first == null)
                break;
            waiting.remove(first);
            var plantings = new ArrayList<Glebe.Planting>();
            var teeming = new ArrayList<Glebe.Planting>();
            var lineages = new TreeSet<Integer>();
            var reached = new ArrayDeque<>(List.of(first));
            while (!reached.isEmpty())
            {
                var plot = reached.poll();
                plantings.add(plot.planting);
                if (plot.teems)
                {
                    teeming.add(plot.planting);
                    if (glebe.ripe(plot.planting.id()).length > 0)
                        lineages.add(plot.planting.lineage());
                }
                waiting.removeIf(other ->
                {
                    if (!ground.sameSide(plot.planting.lineage(), other.planting.lineage()) || !plot.near(other))
                        return false;
                    reached.add(other);
                    return true;
                });
            }
            gardens.add(new TeemingGarden(plantings, teeming, lineages));
        }
        return gardens;
    }

    /** A planting and the cubes it stands in, worked out once it is measured. */
    private static final class Plot
    {
        private final Glebe.Planting planting;
        private final boolean        teems;
        private       int[][]        cubes;
        private final int[]          low  = { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE };
        private final int[]          high = { Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE };

        Plot(Glebe.Planting planting, boolean teems)
        {
            this.planting = planting;
            this.teems = teems;
        }

        private int[][] cubes()
        {
            if (cubes != null)
                return cubes;
            var found = new LongOpenHashSet();
            for (long cell : planting.cells())
                found.add(BlockPos.asLong(Math.floorDiv(BlockPos.getX(cell), CUBE), Math.floorDiv(BlockPos.getY(cell), CUBE), Math.floorDiv(BlockPos.getZ(cell), CUBE)));
            cubes = found.longStream().mapToObj(cube -> new int[] { BlockPos.getX(cube) * CUBE, BlockPos.getY(cube) * CUBE, BlockPos.getZ(cube) * CUBE })
                    .toArray(int[][]::new);
            for (var cube : cubes)
                for (int axis = 0; axis < 3; axis++)
                {
                    low[axis] = Math.min(low[axis], cube[axis]);
                    high[axis] = Math.max(high[axis], cube[axis]);
                }
            return cubes;
        }

        boolean near(Plot other)
        {
            var mine = cubes();
            var theirs = other.cubes();
            for (int axis = 0; axis < 3; axis++)
                if (low[axis] - other.high[axis] > GlebeBalance.GARDEN_RADIUS || other.low[axis] - high[axis] > GlebeBalance.GARDEN_RADIUS)
                    return false;
            for (var cube : mine)
                for (var at : theirs)
                {
                    int dx = cube[0] - at[0], dy = cube[1] - at[1], dz = cube[2] - at[2];
                    if (dx * dx + dy * dy + dz * dz <= GlebeBalance.GARDEN_RADIUS * GlebeBalance.GARDEN_RADIUS)
                        return true;
                }
            return false;
        }
    }
}
