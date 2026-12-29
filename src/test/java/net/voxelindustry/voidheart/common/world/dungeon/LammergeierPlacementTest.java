package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class LammergeierPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> monasteries()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.MONASTERY.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.MONASTERY, difficulty, layout, 7919L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("monasteries")
    void lammergeiers_circleHighOverOpenTerraces_awayFromTheEntryAndEachOther(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        var birds = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.LAMMERGEIER).toList();
        for (var bird : birds)
        {
            // Its terrace is the floor under the open column it circles in
            int floorY = bird.y() - 1;
            while (floorY > bird.y() - MonasteryHazards.LAMMERGEIER_HOVER - 1 && grid.material(bird.x(), floorY, bird.z()).isOpen())
                floorY--;
            int hover = MonasteryHazards.openOver(grid, bird.x(), floorY, bird.z());
            assertThat(hover).as("open air over the terrace of the bird at %d %d %d in %s", bird.x(), bird.y(), bird.z(), blueprint)
                    .isGreaterThanOrEqualTo(MonasteryHazards.LAMMERGEIER_LEAST_HOVER);
            assertThat(bird.y()).as("bird near the top of its column in %s", blueprint).isEqualTo(floorY + hover - 1);
            for (int dx = -MonasteryHazards.LAMMERGEIER_BREADTH; dx <= MonasteryHazards.LAMMERGEIER_BREADTH; dx++)
                for (int dz = -MonasteryHazards.LAMMERGEIER_BREADTH; dz <= MonasteryHazards.LAMMERGEIER_BREADTH; dz++)
                    assertThat(grid.material(bird.x() + dx, bird.y(), bird.z() + dz).isOpen()).as("room for the wings in %s", blueprint).isTrue();

            double dx = bird.x() - entry[0], dy = floorY - entry[1], dz = bird.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("terrace from the entry of %s", blueprint)
                    .isGreaterThanOrEqualTo(MonasteryHazards.LAMMERGEIER_LEAST_FROM_ENTRY);
            for (var other : birds)
            {
                if (other == bird)
                    continue;
                double ox = other.x() - bird.x(), oz = other.z() - bird.z();
                assertThat(Math.sqrt(ox * ox + oz * oz)).as("birds apart in %s", blueprint).isGreaterThanOrEqualTo(MonasteryHazards.LAMMERGEIER_SPACING);
            }
        }
        int most = switch (blueprint.size())
        {
            case SMALL -> 1;
            case MEDIUM -> 2;
            default -> 3;
        };
        assertThat(birds.size()).as("birds in %s", blueprint).isLessThanOrEqualTo(most);
    }

    @Test
    void everyMonastery_hasALammergeier()
    {
        int monasteries = 0, total = 0;
        var without = new ArrayList<DungeonBlueprint>();
        for (var arguments : monasteries().toList())
        {
            var blueprint = (DungeonBlueprint) arguments.get()[0];
            var plan = PLANS.of(blueprint);
            monasteries++;
            long birds = plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.LAMMERGEIER).count();
            total += (int) birds;
            if (birds == 0)
                without.add(blueprint);
        }
        System.out.printf("Lammergeiers in %d of %d monasteries, %d in all%n", monasteries - without.size(), monasteries, total);
        assertThat(without).as("monasteries without a lammergeier").isEmpty();
    }

    @Test
    void otherThemes_haveNoLammergeier()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.MONASTERY)
                continue;
            var size = Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.LAMMERGEIER);
        }
        assertThat(DungeonMob.LAMMERGEIER.weight).isZero();
    }

    @Test
    void sameSeed_sameLammergeiers()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MONASTERY, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.LAMMERGEIER).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.LAMMERGEIER).toList();
        assertThat(second).isEqualTo(first);
    }
}
