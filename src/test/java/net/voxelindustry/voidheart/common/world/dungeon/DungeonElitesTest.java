package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class DungeonElitesTest
{
    private static final long SEED = 9137L;

    @Test
    void shallowestDungeons_holdNoElites()
    {
        for (var size : DungeonSize.values())
        {
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, DungeonTheme.FOUNDRY, 1, DungeonLayout.values()[0], SEED));
            assertThat(plan.mobs()).allMatch(placement -> placement.elite() == null);
        }
    }

    @Test
    void eliteShare_growsWithDepth()
    {
        int previous = -1;
        for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty <= DungeonAddress.MAX_DIFFICULTY; difficulty++)
        {
            int elites = 0;
            int mobs = 0;
            for (int seed = 0; seed < 6; seed++)
            {
                var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.LARGE, DungeonTheme.CATHEDRAL, difficulty, DungeonLayout.values()[0], SEED + seed));
                mobs += plan.mobs().size();
                elites += (int) plan.mobs().stream().filter(placement -> placement.elite() != null).count();
            }
            double share = (double) elites / mobs;
            assertThat(share).as("depth %d", difficulty).isCloseTo(DungeonBalance.ELITE_SHARE[difficulty - 1], org.assertj.core.data.Offset.offset(0.03));
            assertThat(elites).as("depth %d", difficulty).isGreaterThan(previous);
            previous = elites;
        }
    }

    @Test
    void largeDeepestDungeon_holdsAboutTwentyFourElites()
    {
        var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.LARGE, DungeonTheme.PALACE, 5, DungeonLayout.values()[0], SEED));
        assertThat(plan.mobs().stream().filter(placement -> placement.elite() != null).count()).isBetween(20L, 28L);
    }

    @Test
    void flocksAndGrowths_neverLead()
    {
        var placements = new ArrayList<DungeonMobTable.Placement>();
        for (int i = 0; i < 50; i++)
        {
            placements.add(new DungeonMobTable.Placement(DungeonMob.EYE_MAW, i, 0, 0, Direction.UP, 0));
            placements.add(new DungeonMobTable.Placement(DungeonMob.BARNACLE, i, 1, 0, Direction.UP, 0));
            placements.add(new DungeonMobTable.Placement(DungeonMob.CRAB_SMALL, i, 2, 0, Direction.UP, 0));
            placements.add(new DungeonMobTable.Placement(DungeonMob.ARCANE_EYE, i, 3, 0, Direction.UP, 0));
        }
        DungeonElites.assign(placements, 5, RandomSource.create(1));

        assertThat(placements).filteredOn(placement -> placement.elite() != null).isNotEmpty()
                .allMatch(placement -> placement.mob() == DungeonMob.ARCANE_EYE);
    }

    @Test
    void largeEyeMaw_getsNoTraitThatNeedsBlows()
    {
        assertThat(DungeonElites.affixes(DungeonMob.LARGE_EYE_MAW)).noneMatch(EliteAffix::needsBlows).isNotEmpty();
        assertThat(DungeonElites.affixes(DungeonMob.VOID_GHOUL)).containsExactlyElementsOf(EliteAffix.GIFTS);
    }

    @Test
    void elites_coverEveryTrait()
    {
        var plan = DungeonPlan.generate(new DungeonBlueprint(DungeonSize.LARGE, DungeonTheme.TEMPLE, 5, DungeonLayout.values()[0], SEED));
        var seen = new java.util.HashSet<EliteAffix>();
        for (int wave = 0; wave < 4; wave++)
            plan.reinforcements(wave).stream().map(DungeonMobTable.Placement::elite).filter(Objects::nonNull).forEach(seen::add);
        plan.mobs().stream().map(DungeonMobTable.Placement::elite).filter(Objects::nonNull).forEach(seen::add);
        assertThat(seen).containsExactlyInAnyOrderElementsOf(EliteAffix.GIFTS);
    }
}
