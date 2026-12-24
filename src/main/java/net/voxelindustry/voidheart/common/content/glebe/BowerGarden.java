package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Raises a bower whole for review: a Trellis, and the strains one asks for planted round it as a player would and grown until it stands. */
public final class BowerGarden
{
    /** How many steps it is grown at a time between two looks, and at most. */
    private static final int STEPS      = 20;
    private static final int MOST_STEPS = 600;
    /** How far up or down from the Trellis a strain is planted where the ground isn't flat. */
    private static final int UNEVEN = 3;

    private static final List<BlockPos> CARPETS = List.of(new BlockPos(-3, 0, 1), new BlockPos(-5, 0, -1));
    private static final BlockPos       CANOPY  = new BlockPos(-4, LevelGlebeGround.CANOPY_HEIGHT - 1, 0);
    private static final List<BlockPos> STALKS  = List.of(new BlockPos(3, 0, -1), new BlockPos(3, 0, 2));

    private BowerGarden()
    {
    }

    /**
     * Raises one round a Trellis, set there if none is.
     *
     * @param second what its creepers have it do besides, or null to grow none
     * @param feed   what its carpet lives on, which the place must give or its leaves' shade
     * @return whether it stands
     */
    public static boolean raise(ServerLevel level, UUID owner, BlockPos trellis, Bower first, @Nullable Bower second, Allele feed)
    {
        var state = GlebeState.get(level);
        if (!level.getBlockState(trellis).is(GlebeContent.TRELLIS))
            level.setBlock(trellis, GlebeContent.TRELLIS.defaultBlockState(), Block.UPDATE_ALL);
        state.setTrellis(trellis, owner);

        Set<Integer> mine = new HashSet<>();
        plant(level, state, owner, trellis.offset(CANOPY), strain(Allele.CANOPY, Allele.LIGHT, Allele.NOTHING, first.temper), mine);
        for (var at : CARPETS)
            plant(level, state, owner, trellis.offset(at), strain(Allele.CARPET, feed, Allele.NOTHING, Allele.INERT), mine);
        // In clumps, or they would grow over the Trellis and hide it
        for (var at : STALKS)
            plant(level, state, owner, trellis.offset(at), Genome.pure(Allele.STALK, Allele.SESSILE, Allele.LIGHT, first.yield, Allele.INERT, Allele.YIELDS, Allele.FIXED), mine);

        Glebe.Planting climber = null;
        for (int grown = 0; grown < MOST_STEPS; grown += STEPS)
        {
            state.grow(level, STEPS, planting -> mine.contains(planting) || ofLineage(state, planting, mine));
            // It wants a stalk to cling to, and may lose its one cell to the clump before it has climbed any
            if (second != null && (climber == null || state.glebe().planting(climber.id()) == null))
                climber = climb(level, state, owner, strain(Allele.CREEPER, Allele.LIGHT, Allele.NOTHING, second.temper), mine);
            state.bowers().step(level, state, trellis, 0);
            var told = state.bowers().told(trellis);
            if (told.does().contains(first) && (second == null || told.does().contains(second)))
                return true;
        }
        return false;
    }

    /** Whether a planting is a sport of one of those raised. */
    private static boolean ofLineage(GlebeState state, int planting, Set<Integer> raised)
    {
        var sport = state.glebe().planting(planting);
        return sport != null && raised.stream().map(state.glebe()::planting).anyMatch(one -> one != null && one.lineage() == sport.lineage());
    }

    /** Plants a creeper on the first stalk raised with room beside it, or nothing while none has any. */
    private static Glebe.@Nullable Planting climb(ServerLevel level, GlebeState state, UUID owner, Genome creeper, Set<Integer> raised)
    {
        for (int id : raised)
        {
            var stalks = state.glebe().planting(id);
            if (stalks == null || stalks.genome().expressed(Locus.HABIT) != Allele.STALK)
                continue;
            for (long stalk : stalks.cells())
            {
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    var at = BlockPos.of(stalk).relative(side);
                    if (state.glebe().cell(at.asLong()) != null || !state.holds(level, at, Allele.CREEPER, owner))
                        continue;
                    var planted = state.plant(level, creeper, at, owner);
                    raised.add(planted.id());
                    return planted;
                }
            }
        }
        return null;
    }

    private static Genome strain(Allele habit, Allele feed, Allele yield, Allele temper)
    {
        return Genome.pure(habit, Allele.RUNNER, feed, yield, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static boolean plant(ServerLevel level, GlebeState state, UUID owner, BlockPos about, Genome genome, Set<Integer> planted)
    {
        for (int step = 0; step <= 2 * UNEVEN; step++)
        {
            var at = about.above((step + 1) / 2 * (step % 2 == 0 ? -1 : 1));
            if (state.glebe().cell(at.asLong()) != null || !state.holds(level, at, genome.expressed(Locus.HABIT), owner))
                continue;
            planted.add(state.plant(level, genome, at, owner).id());
            return true;
        }
        return false;
    }
}
