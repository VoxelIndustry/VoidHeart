package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What grows round a Trellis, seen as the storeys of a bower: a floor of carpet with canopy over it, the canopy over that floor, stalks, and creepers on
 * those stalks, all of strains the Trellis serves. Ripe it forms a bower, and from grown on it holds one that stands, so reaping never breaks one. Where the
 * storey is of several genes, the one most of its cells show speaks for it. Pure, and unit tested.
 */
public record BowerSite(Storey floor, Storey roof, Storey stalks, Storey creepers, boolean carpeted, boolean leafed)
{
    /** What a garden still lacks to be a bower that works. */
    public enum Lack
    {
        /** Carpet with leaves over it, enough to rest on. */
        FLOOR,
        /** Stalks. */
        STALKS,
        /** All of it stands, but isn't ripe. */
        RIPENESS,
        /** Leaves and stalks whose genes do something together. */
        MATCH
    }

    /**
     * One storey's cells past sprouting.
     *
     * @param ripe how many of them are as ripe as they come
     * @param gene the gene that speaks for them, or null with none standing
     */
    public record Storey(LongList cells, int ripe, @Nullable Allele gene)
    {
        /** Whether there is enough of it: of its ripe cells to form, of all of them to go on standing. */
        boolean enough(int least, boolean stood)
        {
            return (stood ? cells.size() : ripe) >= least;
        }
    }

    /** Counts a storey's cells as they are found. */
    private static final class Count
    {
        private final LongArrayList                    cells = new LongArrayList();
        private final Reference2IntOpenHashMap<Allele> genes = new Reference2IntOpenHashMap<>();
        private       int                              ripe;

        void add(long position, boolean isRipe, Allele gene)
        {
            cells.add(position);
            genes.addTo(gene, 1);
            if (isRipe)
                ripe++;
        }

        Storey storey()
        {
            Allele speaks = null;
            for (var entry : genes.reference2IntEntrySet())
            {
                int most = speaks == null ? 0 : genes.getInt(speaks);
                if (entry.getIntValue() > most || entry.getIntValue() == most && entry.getKey().index() < speaks.index())
                    speaks = entry.getKey();
            }
            return new Storey(cells, ripe, speaks);
        }
    }

    /**
     * Looks over what grows within a Trellis's reach.
     *
     * @param others the other Trellises that could hold a bower: a cell in reach of one serving it, and nearer to it, is theirs
     */
    static BowerSite look(Glebe glebe, GlebeGround ground, long trellis, long[] others)
    {
        var floor = new Count();
        var roof = new Count();
        var stalks = new Count();
        var creepers = new Count();
        boolean carpeted = false;
        boolean leafed = false;
        var serves = new Int2BooleanOpenHashMap();
        int reach = GlebeBalance.TRELLIS_REACH;
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dy = -reach; dy <= reach; dy++)
                {
                    long position = BlockPos.offset(trellis, dx, dy, dz);
                    var planting = grown(glebe, ground, trellis, position, serves);
                    if (planting == null)
                        continue;
                    var habit = planting.genome().expressed(Locus.HABIT);
                    leafed |= habit == Allele.CANOPY;
                    if (habit != Allele.CARPET && habit != Allele.STALK || !nearest(ground, trellis, others, position, planting.lineage()))
                        continue;
                    if (habit == Allele.STALK)
                    {
                        stalks.add(position, glebe.matured(position), planting.genome().expressed(Locus.YIELD));
                        continue;
                    }
                    carpeted = true;
                    long over = BlockPos.offset(position, 0, LevelGlebeGround.CANOPY_HEIGHT - 1, 0);
                    var leaves = grown(glebe, ground, trellis, over, serves);
                    if (leaves == null || leaves.genome().expressed(Locus.HABIT) != Allele.CANOPY)
                        continue;
                    boolean ripe = glebe.matured(position) && glebe.matured(over);
                    floor.add(position, ripe, planting.genome().expressed(Locus.FEED));
                    roof.add(over, ripe, leaves.genome().expressed(Locus.TEMPER));
                }
            }
        }
        var climbed = new LongOpenHashSet();
        for (long stalk : stalks.cells)
        {
            for (int side = 0; side < 4; side++)
            {
                long beside = BlockPos.offset(stalk, Glebe.SIDES[side][0], 0, Glebe.SIDES[side][2]);
                // One past its reach is past any other's say too, and two Trellises would both count it
                if (!reaches(trellis, beside))
                    continue;
                var creeper = grown(glebe, ground, trellis, beside, serves);
                if (creeper != null && creeper.genome().expressed(Locus.HABIT) == Allele.CREEPER && climbed.add(beside)
                    && nearest(ground, trellis, others, beside, creeper.lineage()))
                    creepers.add(beside, glebe.matured(beside), creeper.genome().expressed(Locus.TEMPER));
            }
        }
        return new BowerSite(floor.storey(), roof.storey(), stalks.storey(), creepers.storey(), carpeted, leafed);
    }

    /** The strain of the cell there when it is past sprouting and the Trellis serves it, else null. */
    private static Glebe.@Nullable Planting grown(Glebe glebe, GlebeGround ground, long trellis, long position, Int2BooleanOpenHashMap serves)
    {
        var cell = glebe.cell(position);
        if (cell == null || cell.stage() == Glebe.Stage.SPROUT)
            return null;
        var planting = glebe.planting(cell.planting());
        return serves.computeIfAbsent(planting.lineage(), lineage -> ground.trains(trellis, lineage)) ? planting : null;
    }

    private static boolean nearest(GlebeGround ground, long trellis, long[] others, long position, int lineage)
    {
        long mine = distance(trellis, position);
        for (long other : others)
        {
            long theirs = distance(other, position);
            if ((theirs < mine || theirs == mine && other < trellis) && reaches(other, position) && ground.trains(other, lineage))
                return false;
        }
        return true;
    }

    /** Whether a Trellis looks as far as a cell. The nearer of two may not, since each looks over a cube. */
    private static boolean reaches(long trellis, long position)
    {
        int reach = GlebeBalance.TRELLIS_REACH;
        return Math.abs(BlockPos.getX(trellis) - BlockPos.getX(position)) <= reach && Math.abs(BlockPos.getY(trellis) - BlockPos.getY(position)) <= reach
            && Math.abs(BlockPos.getZ(trellis) - BlockPos.getZ(position)) <= reach;
    }

    private static long distance(long from, long to)
    {
        long x = BlockPos.getX(from) - BlockPos.getX(to);
        long y = BlockPos.getY(from) - BlockPos.getY(to);
        long z = BlockPos.getZ(from) - BlockPos.getZ(to);
        return x * x + y * y + z * z;
    }

    /**
     * The bower it makes, or null for none.
     *
     * @param stood whether one stood here already, which grown cells hold up
     */
    public @Nullable Bower bower(boolean stood)
    {
        return standing(stood) ? Bower.of(roof.gene, stalks.gene) : null;
    }

    private boolean standing(boolean stood)
    {
        return floor.enough(GlebeBalance.BOWER_FLOOR, stood) && stalks.enough(GlebeBalance.BOWER_STALKS, stood);
    }

    /**
     * What the creepers on its stalks have it do besides, or null for nothing more.
     *
     * @param spoke whether they already did
     */
    public @Nullable Bower second(@Nullable Bower first, boolean spoke)
    {
        var second = first != null && creepers.enough(GlebeBalance.BOWER_CREEPERS, spoke) ? Bower.of(creepers.gene, stalks.gene) : null;
        return second == first ? null : second;
    }

    /** Whether it looks like a bower being grown: two of its three storeys stand here. A Trellis with less round it is only a Trellis. */
    public boolean begun()
    {
        return (carpeted ? 1 : 0) + (leafed ? 1 : 0) + (stalks.cells.isEmpty() ? 0 : 1) >= 2;
    }

    /** What it still lacks to make a bower where none stands, nothing for one that would. */
    public List<Lack> lacks()
    {
        var lacks = new ArrayList<Lack>();
        if (!floor.enough(GlebeBalance.BOWER_FLOOR, true))
            lacks.add(Lack.FLOOR);
        if (!stalks.enough(GlebeBalance.BOWER_STALKS, true))
            lacks.add(Lack.STALKS);
        if (roof.gene != null && stalks.gene != null && Bower.of(roof.gene, stalks.gene) == null)
            lacks.add(Lack.MATCH);
        if (lacks.isEmpty() && !standing(false))
            lacks.add(Lack.RIPENESS);
        return lacks;
    }
}
