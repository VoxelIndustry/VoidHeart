package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CapMotherPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> hells()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.MYCOSIS.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.MYCOSIS, difficulty, layout, 7919L * (seed + 1) + size.ordinal() * 41L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("hells")
    void capMothers_standOnFloorWithRoom_awayFromTheEntryMobsAndEachOther(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.CAP_MOTHER).toList())
        {
            assertThat(MycosisHazards.fitsCapMother(grid, mob.x(), mob.y(), mob.z())).as("floor and room over the cap mother of %s", blueprint).isTrue();
            double dx = mob.x() - entry[0], dy = mob.y() - entry[1], dz = mob.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("cap mother from the entry of %s", blueprint)
                    .isGreaterThanOrEqualTo(MycosisHazards.CAP_MOTHER_FROM_ENTRY);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                if (other.mob() == DungeonMob.CAP_MOTHER)
                {
                    double ox = other.x() - mob.x(), oy = other.y() - mob.y(), oz = other.z() - mob.z();
                    assertThat(Math.sqrt(ox * ox + oy * oy + oz * oz)).as("cap mothers apart in %s", blueprint)
                            .isGreaterThanOrEqualTo(MycosisHazards.CAP_MOTHER_SPACING);
                    continue;
                }
                int reach = other.mob().halfWidth + 1 + 1;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, MycosisHazards.CAP_MOTHER_HEADROOM);
                assertThat(near).as("%s beside the cap mother of %s", other.mob(), blueprint).isFalse();
            }
        }
    }

    @Test
    void everyHell_hasACapMother_mostWithRoomToSow()
    {
        int hells = 0, kept = 0, total = 0, roomy = 0, wide = 0, byHazard = 0;
        for (var arguments : hells().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            hells++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.CAP_MOTHER)
                    continue;
                any = true;
                total++;
                var laid = plan.mycosisHazards();
                // A third of the floor within its reach open to sow on
                int open = MycosisHazards.sowingAround(plan.grid(), MycosisHazards.Laid.NONE, mob.x(), mob.y(), mob.z());
                if (open >= 36)
                    roomy++;
                if (MycosisHazards.standsCapMother(plan.grid(), mob.x(), mob.y(), mob.z()))
                    wide++;
                if (MycosisHazards.sowingAround(plan.grid(), laid, mob.x(), mob.y(), mob.z()) > open)
                    byHazard++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Cap Mothers in %d of %d hells, %d in all, %d with room round them, %d with room to sow, %d with puffballs or embers in reach%n",
                kept, hells, total, wide, roomy, byHazard);
        assertThat(kept).as("hells with a cap mother").isEqualTo(hells);
        assertThat(roomy).as("cap mothers with room to sow").isGreaterThanOrEqualTo(total * 3 / 4);
        assertThat(wide).as("cap mothers with room round them").isGreaterThanOrEqualTo(total * 3 / 4);
    }

    @Test
    void otherThemes_haveNoCapMother()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.MYCOSIS)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.CAP_MOTHER);
        }
        assertThat(DungeonMob.CAP_MOTHER.weight).isZero();
    }

    @Test
    void sameSeed_sameCapMothers()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.CAP_MOTHER).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.CAP_MOTHER).toList();
        assertThat(second).isEqualTo(first);
    }
}
