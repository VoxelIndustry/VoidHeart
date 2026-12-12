package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMob.Family.EYE;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMob.Family.FALLEN;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMob.Family.GENERIC;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMob.Family.MARIONETTE;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMob.Family.PEST;
import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.RIME_CRUST;
import static org.assertj.core.api.Assertions.assertThat;

class DungeonMobPlanTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 3;
    private static final int MIX_DUNGEONS = 20;

    static Stream<Arguments> blueprints()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (var theme : DungeonTheme.values())
            {
                if (!theme.comesIn(size))
                    continue;

                // Layouts take turns over the difficulties and themes, as every pairing costs too many plans
                for (int seed = 0; seed < SEEDS; seed++)
                {
                    int difficulty = DungeonAddress.MIN_DIFFICULTY + seed * 2;
                    var layout = DungeonLayout.values()[(seed + theme.ordinal()) % DungeonLayout.values().length];
                    all.add(Arguments.of(new DungeonBlueprint(size, theme, difficulty, layout, 4242L * (seed + 1) + theme.ordinal())));
                }
            }
        }
        return all.stream();
    }

    static Stream<Arguments> oneOfEachKind()
    {
        return blueprints().filter(arguments -> ((DungeonBlueprint) arguments.get()[0]).difficulty() == 3);
    }

    @Test
    void budget_doublesFromEasiestToHardest()
    {
        assertThat(DungeonMobTable.budget(DungeonSize.SMALL, 1)).isEqualTo(8);
        assertThat(DungeonMobTable.budget(DungeonSize.MEDIUM, 1)).isEqualTo(23);
        assertThat(DungeonMobTable.budget(DungeonSize.LARGE, 1)).isEqualTo(68);
        assertThat(DungeonMobTable.budget(DungeonSize.SMALL, 5)).isEqualTo(15);
        assertThat(DungeonMobTable.budget(DungeonSize.MEDIUM, 5)).isEqualTo(45);
        assertThat(DungeonMobTable.budget(DungeonSize.LARGE, 5)).isEqualTo(135);
    }

    @Test
    void roster_keepsFamiliesToTheirThemes()
    {
        for (var theme : DungeonTheme.values())
        {
            var mobs = DungeonMobTable.roster(theme, 5);
            boolean depths = theme == DungeonTheme.DEPTHS;
            assertThat(mobs.stream().anyMatch(mob -> mob.family == GENERIC)).as("generic in %s", theme).isEqualTo(!depths);
            assertThat(mobs.stream().anyMatch(mob -> mob.family == EYE)).as("eyes in %s", theme).isEqualTo(depths || theme == DungeonTheme.SALT_PITS || theme == DungeonTheme.GEODE);

            boolean pests = theme == DungeonTheme.FOREST || theme == DungeonTheme.MYCOSIS || theme == DungeonTheme.GLASSED || depths;
            boolean fallen = theme == DungeonTheme.TEMPLE || theme == DungeonTheme.CATHEDRAL || theme == DungeonTheme.RIME || theme == DungeonTheme.MONASTERY;
            assertThat(mobs.stream().anyMatch(mob -> mob.family == PEST)).as("pests in %s", theme).isEqualTo(pests);
            assertThat(mobs.stream().anyMatch(mob -> mob.family == FALLEN)).as("fallen in %s", theme).isEqualTo(fallen);
            assertThat(mobs.stream().anyMatch(mob -> mob.family == MARIONETTE)).as("marionettes in %s", theme).isEqualTo(theme == DungeonTheme.THEATRE);
        }
    }

    @Test
    void roster_unlocksMarionettesWithDifficulty()
    {
        assertThat(DungeonMobTable.roster(DungeonTheme.THEATRE, 1)).contains(DungeonMob.MARIONETTE_SOLDIER, DungeonMob.VOID_SKELETON)
                .doesNotContain(DungeonMob.MARIONETTE_DANCER, DungeonMob.MARIONETTE_JESTER);
        assertThat(DungeonMobTable.roster(DungeonTheme.THEATRE, 2)).contains(DungeonMob.MARIONETTE_DANCER).doesNotContain(DungeonMob.MARIONETTE_JESTER);
        assertThat(DungeonMobTable.roster(DungeonTheme.THEATRE, 3)).contains(DungeonMob.MARIONETTE_SOLDIER, DungeonMob.MARIONETTE_DANCER, DungeonMob.MARIONETTE_JESTER);
    }

    /**
     * Marionettes fill about half a Grand Theatre at every difficulty, counting each mob a pick places.
     */
    @Test
    void roster_marionettesMakeAboutHalfOfTheTheatre()
    {
        for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty <= DungeonAddress.MAX_DIFFICULTY; difficulty++)
        {
            int marionettes = 0;
            int all = 0;
            for (var mob : DungeonMobTable.roster(DungeonTheme.THEATRE, difficulty))
            {
                all += mob.weight * mob.groupSize;
                if (mob.family == MARIONETTE)
                    marionettes += mob.weight * mob.groupSize;
            }
            assertThat(marionettes / (double) all).as("difficulty %d", difficulty).isBetween(0.4, 0.6);
        }
    }

    @Test
    void roster_unlocksTougherTypesWithDifficulty()
    {
        assertThat(DungeonMobTable.roster(DungeonTheme.TEMPLE, 1)).doesNotContain(DungeonMob.WRAITH, DungeonMob.FALLEN_ADEPT, DungeonMob.FALLEN_ELDER).contains(DungeonMob.FALLEN_NOVICE);
        assertThat(DungeonMobTable.roster(DungeonTheme.TEMPLE, 2)).contains(DungeonMob.WRAITH).doesNotContain(DungeonMob.FALLEN_ADEPT);
        assertThat(DungeonMobTable.roster(DungeonTheme.TEMPLE, 3)).contains(DungeonMob.FALLEN_ADEPT).doesNotContain(DungeonMob.FALLEN_ELDER);
        assertThat(DungeonMobTable.roster(DungeonTheme.TEMPLE, 4)).contains(DungeonMob.FALLEN_ELDER);
        assertThat(DungeonMobTable.roster(DungeonTheme.FOREST, 1)).contains(DungeonMob.CRAB_SMALL, DungeonMob.CRAB_MEDIUM, DungeonMob.CRAB_LARGE, DungeonMob.BARNACLE);
        assertThat(DungeonMobTable.roster(DungeonTheme.DEPTHS, 1)).contains(DungeonMob.EYE_MAW, DungeonMob.CRAB_SMALL, DungeonMob.BARNACLE).doesNotContain(DungeonMob.ARCANE_EYE, DungeonMob.LARGE_EYE_MAW);
        assertThat(DungeonMobTable.roster(DungeonTheme.DEPTHS, 2)).contains(DungeonMob.ARCANE_EYE).doesNotContain(DungeonMob.LARGE_EYE_MAW);
        assertThat(DungeonMobTable.roster(DungeonTheme.DEPTHS, 3)).contains(DungeonMob.ARCANE_EYE, DungeonMob.LARGE_EYE_MAW);
    }

    @Test
    void nests_onlyGrowWherePestsLive()
    {
        for (var theme : DungeonTheme.values())
        {
            boolean pests = theme == DungeonTheme.FOREST || theme == DungeonTheme.MYCOSIS || theme == DungeonTheme.GLASSED || theme == DungeonTheme.DEPTHS;
            assertThat(DungeonMobTable.nests(theme, DungeonSize.MEDIUM, 3) > 0).as("nests in %s", theme).isEqualTo(pests);
        }
    }

    @ParameterizedTest
    @MethodSource("blueprints")
    void mobs_fillTheBudgetAndBelongToTheTheme(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        int budget = DungeonMobTable.budget(blueprint.size(), blueprint.difficulty());
        var roster = DungeonMobTable.roster(blueprint.theme(), blueprint.difficulty());

        // Crabs burrowed into the Glassed Wastes' sand wait as mounds, out of the placements but still spent from the budget
        int burrowed = burrowedCrabs(plan.grid(), blueprint);
        // A Palace's sentinels are its hazards, set against its walls on top of the budget as a forest's treants are, and a Foundry's Foremen by its presses
        int drawn = (int) plan.mobs().stream().filter(placement -> placement.mob() != DungeonMob.SENTINEL_STATUE && placement.mob() != DungeonMob.FOREMAN && placement.mob() != DungeonMob.SENESCHAL
                && placement.mob() != DungeonMob.AUROCHS && placement.mob() != DungeonMob.PENITENT
                && placement.mob() != DungeonMob.SANDCLAD && placement.mob() != DungeonMob.PEACOCK
                && placement.mob() != DungeonMob.UNDERSTUDY && placement.mob() != DungeonMob.CANTOR
                && placement.mob() != DungeonMob.UNDERTOW && placement.mob() != DungeonMob.CAP_MOTHER
                && placement.mob() != DungeonMob.COLONY && placement.mob() != DungeonMob.LAMMERGEIER).count();
        assertThat(drawn + burrowed).as("%s", blueprint).isLessThanOrEqualTo(budget);
        assertThat(drawn + burrowed).as("%s", blueprint).isGreaterThanOrEqualTo(budget / 2);
        assertThat(plan.mobs()).allSatisfy(placement -> assertThat(roster).contains(placement.mob()));
    }

    private static int burrowedCrabs(DungeonGrid grid, DungeonBlueprint blueprint)
    {
        int found = 0;
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < blueprint.size().edge(); z++)
            {
                for (int x = 0; x < blueprint.size().edge(); x++)
                {
                    var material = grid.material(x, y, z);
                    if (material == DungeonMaterial.CRAB_MOUND_SMALL || material == DungeonMaterial.CRAB_MOUND_MEDIUM)
                        found++;
                }
            }
        }
        return found;
    }

    @ParameterizedTest
    @MethodSource("blueprints")
    void mobs_standOnGroundOrHoldASurface(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var placement : plan.mobs())
        {
            if (placement.scanHeight() > 0)
                continue;

            int x = placement.x();
            int y = placement.y();
            int z = placement.z();
            var feet = grid.material(x, y, z);
            assertThat(feet.isOpen() || feet == RIME_CRUST).as("%s in %s stands in %s", placement, blueprint, feet).isTrue();

            if (placement.mob().flies)
                continue;

            var surface = placement.surface();
            var held = grid.material(x - surface.getStepX(), y - surface.getStepY(), z - surface.getStepZ());
            assertThat(held.isOpen()).as("%s in %s holds %s", placement, blueprint, held).isFalse();
        }
    }

    @ParameterizedTest
    @MethodSource("blueprints")
    void nests_alwaysHoldOnToSomething(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        boolean pests = blueprint.theme() == DungeonTheme.FOREST || blueprint.theme() == DungeonTheme.MYCOSIS || blueprint.theme() == DungeonTheme.GLASSED
                || blueprint.theme() == DungeonTheme.DEPTHS;
        int found = 0;
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < blueprint.size().edge(); z++)
            {
                for (int x = 0; x < blueprint.size().edge(); x++)
                {
                    short cell = grid.cell(x, y, z);
                    if (DungeonCell.material(cell) != DungeonMaterial.NEST)
                        continue;

                    found++;
                    var facing = DungeonCell.facing(cell);
                    assertThat(grid.material(x - facing.getStepX(), y - facing.getStepY(), z - facing.getStepZ()).isAnchor()).as("nest at %d %d %d", x, y, z).isTrue();
                }
            }
        }
        if (!pests)
            assertThat(found).isZero();
    }

    @ParameterizedTest
    @MethodSource("blueprints")
    void flyers_hangInTheAirWithRoomForThemselves(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var placement : plan.mobs())
        {
            var mob = placement.mob();
            if (!mob.flies)
                continue;

            for (int up = 0; up < mob.height; up++)
            {
                for (int dz = -mob.halfWidth; dz <= mob.halfWidth; dz++)
                {
                    for (int dx = -mob.halfWidth; dx <= mob.halfWidth; dx++)
                        assertThat(grid.material(placement.x() + dx, placement.y() + up, placement.z() + dz).isOpen()).as("%s in %s", placement, blueprint).isTrue();
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("blueprints")
    void eyeMaws_comeInFlocks(DungeonBlueprint blueprint)
    {
        var maws = PLANS.of(blueprint).mobs().stream().filter(placement -> placement.mob() == DungeonMob.EYE_MAW).toList();
        if (maws.size() < 2)
            return;

        long withMates = maws.stream().filter(one -> maws.stream().anyMatch(other -> other != one
                && Math.abs(other.x() - one.x()) <= 6 && Math.abs(other.y() - one.y()) <= 6 && Math.abs(other.z() - one.z()) <= 6)).count();
        assertThat(withMates).as("%s", blueprint).isGreaterThanOrEqualTo(maws.size() * 3L / 4);
    }

    @Test
    void depths_holdAllTheirMobsOverManyDungeons()
    {
        for (int difficulty : new int[] { 1, 3, 5 })
        {
            var counts = new java.util.EnumMap<DungeonMob, Integer>(DungeonMob.class);
            int total = 0;
            for (int seed = 0; seed < MIX_DUNGEONS; seed++)
            {
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.DEPTHS, difficulty, layout, 97L * seed + 13);
                for (var placement : DungeonPlan.generate(blueprint).mobs())
                {
                    counts.merge(placement.mob(), 1, Integer::sum);
                    total++;
                }
            }
            System.out.println("[DepthsMix] difficulty " + difficulty + " average " + total / MIX_DUNGEONS + ": " + counts);

            double maws = counts.getOrDefault(DungeonMob.EYE_MAW, 0) / (double) total;
            assertThat(maws).as("maw share at difficulty %d", difficulty).isBetween(0.15, 0.6);
            if (difficulty >= 2)
                assertThat(counts.getOrDefault(DungeonMob.ARCANE_EYE, 0) / (double) total).as("arcane share at difficulty %d", difficulty).isGreaterThan(0.06);
            if (difficulty >= 3)
                assertThat(counts.getOrDefault(DungeonMob.LARGE_EYE_MAW, 0)).as("large maws at difficulty %d", difficulty).isGreaterThan(0);
        }
    }

    @ParameterizedTest
    @MethodSource("oneOfEachKind")
    void mobs_areDeterministic(DungeonBlueprint blueprint)
    {
        assertThat(PLANS.of(blueprint).mobs()).isEqualTo(DungeonPlan.generate(blueprint).mobs());
    }
}
