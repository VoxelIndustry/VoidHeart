package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.GlebeField.at;
import static org.assertj.core.api.Assertions.assertThat;

/** Whose strains contest whose: strangers' and a planter's own do, covenant mates' never do. */
class GlebeMatesTest
{
    private static final Genome PARASITE = Genome.pure(CARPET, SESSILE, VOID, NOTHING, INERT, PARASITIC, FIXED);
    private static final Genome HOST     = Genome.pure(CARPET, SESSILE, LIGHT, FRUIT, INERT, YIELDS, FIXED);

    /** A field whose lineages have planters, all of them in one covenant or none. */
    private static class Shared extends GlebeField
    {
        final Map<Integer, String> planters = new HashMap<>();
        boolean                    covenant;

        Shared(int width, int depth, boolean covenant)
        {
            super(width, depth);
            this.covenant = covenant;
        }

        @Override
        public boolean sameSide(int lineage, int other)
        {
            return covenant || planters.get(lineage).equals(planters.get(other));
        }

        @Override
        public boolean mates(int lineage, int other)
        {
            return covenant && !planters.get(lineage).equals(planters.get(other));
        }
    }

    private static Glebe.Planting plant(Glebe glebe, Shared field, Genome genome, int x, int z, String planter)
    {
        var planting = glebe.plant(genome, at(x, z));
        field.planters.put(planting.lineage(), planter);
        return planting;
    }

    /** How many cells a strain that yields keeps of a 20 by 10 field after an overgrower has met it, a while after both settled. */
    private static int kept(Shared field, String planter, String other)
    {
        var glebe = new Glebe();
        var weak = plant(glebe, field, GlebeTest.YIELDING, 2, 5, planter);
        plant(glebe, field, GlebeTest.OVERGROWER, 17, 5, other);
        return run(glebe, field, weak, 1500);
    }

    private static int run(Glebe glebe, Shared field, Glebe.Planting planting, int steps)
    {
        var random = new SplittableRandom(6);
        for (int step = 0; step < steps; step++)
            GlebeTest.round(glebe, field, random);
        var lineage = glebe.lineage(planting.lineage());
        return lineage == null ? 0 : lineage.count();
    }

    @Test
    void anOvergrowerLeavesAMatesStrainItsGroundButNotAStrangersOrItsPlantersOwn()
    {
        assertThat(kept(new Shared(20, 10, true), "one", "two")).as("beside a mate's overgrower").isGreaterThan(60);
        assertThat(kept(new Shared(20, 10, false), "one", "two")).as("beside a stranger's").isLessThan(50);
        assertThat(kept(new Shared(20, 10, true), "one", "one")).as("beside its own planter's").isLessThan(50);
    }

    @Test
    void theBorderIsContestedAgainOnceOneLeavesTheCovenant()
    {
        var field = new Shared(20, 10, true);
        var glebe = new Glebe();
        var weak = plant(glebe, field, GlebeTest.YIELDING, 2, 5, "one");
        plant(glebe, field, GlebeTest.OVERGROWER, 17, 5, "two");
        int held = run(glebe, field, weak, 1500);
        assertThat(glebe.plantings()).as("both rest along their border").allMatch(planting -> glebe.step(planting.id(), field, new SplittableRandom(1)).isEmpty());

        field.covenant = false;
        assertThat(run(glebe, field, weak, 1500)).as("nothing looks again at a border at rest by itself").isEqualTo(held);
        glebe.wakeLineage(weak.lineage());
        assertThat(run(glebe, field, weak, 1500)).isLessThan(held);
    }

    @Test
    void aParasiteNeitherFeedsOnNorDrainsAMatesStrain()
    {
        for (boolean covenant : new boolean[] { true, false })
        {
            var field = new Shared(2, 1, covenant);
            // Nothing but a host feeds the parasite
            field.feed = (position, allele) -> allele != VOID;
            var glebe = new Glebe();
            plant(glebe, field, HOST, 0, 0, "one");
            for (int i = 0; i < GlebeBalance.RIPE_STEPS; i++)
                glebe.quicken(at(0, 0), field);
            plant(glebe, field, PARASITE, 1, 0, "two");
            for (int i = 0; i < GlebeBalance.GROWN_STEPS; i++)
                glebe.quicken(at(1, 0), field);

            assertThat(glebe.hasHost(at(1, 0), field)).isEqualTo(!covenant);
            var random = new SplittableRandom(2);
            boolean drained = false;
            for (int step = 0; step < 600; step++)
            {
                GlebeTest.round(glebe, field, random);
                drained |= glebe.cell(at(0, 0)) == null || glebe.cell(at(0, 0)).stage() != Glebe.Stage.RIPE;
            }
            assertThat(drained).as(covenant ? "a mate's cell" : "a stranger's cell").isEqualTo(!covenant);
        }
    }
}
