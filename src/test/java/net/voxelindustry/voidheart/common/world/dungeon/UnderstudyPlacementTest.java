package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class UnderstudyPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> theatres()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.THEATRE.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.THEATRE, difficulty, layout, 6151L * (seed + 1) + size.ordinal() * 37L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("theatres")
    void understudies_standOnFirmFloor_withTheirHeightOverThem_awayFromTheEntryAndMobs(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.UNDERSTUDY)
                continue;
            assertThat(TheatreHazards.standsUnderstudy(grid, mob.x(), mob.y(), mob.z())).as("firm floor and room over the understudy of %s", blueprint).isTrue();
            double dx = mob.x() - entry[0];
            double dy = mob.y() - entry[1];
            double dz = mob.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("understudy from the entry of %s", blueprint).isGreaterThanOrEqualTo(TheatreHazards.UNDERSTUDY_FROM_ENTRY);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + 1 + 2;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, TheatreHazards.UNDERSTUDY_HEADROOM);
                assertThat(near).as("%s beside the understudy of %s", other.mob(), blueprint).isFalse();
            }
        }
    }

    @Test
    void everyTheatre_hasAnUnderstudy_mostInTheirOwnRooms()
    {
        int theatres = 0, kept = 0, own = 0, total = 0;
        var where = new java.util.TreeMap<String, Integer>();
        for (var arguments : theatres().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            theatres++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.UNDERSTUDY)
                    continue;
                any = true;
                total++;
                var room = plan.rooms().stream()
                        .filter(r -> mob.x() >= r.minX() && mob.x() <= r.maxX() && mob.z() >= r.minZ() && mob.z() <= r.maxZ() && mob.y() >= r.minY() - 2 && mob.y() <= r.maxY())
                        .findFirst().map(r -> r.kind.name()).orElse("?");
                where.merge(room, 1, Integer::sum);
                if (TheatreHazards.UNDERSTUDY_ROOMS.contains(room))
                    own++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Understudies in %d of %d theatres, %d of %d in their own rooms: %s%n", kept, theatres, own, total, where);
        assertThat(kept).as("theatres with an understudy").isEqualTo(theatres);
        assertThat(own).as("understudies in the wardrobe, dressing rooms or on a stage").isGreaterThanOrEqualTo(total / 2);
    }

    @Test
    void otherThemes_haveNoUnderstudy()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.THEATRE)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.UNDERSTUDY);
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.UNDERSTUDY);
        }
    }

    @Test
    void sameSeed_sameUnderstudies()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.THEATRE, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.UNDERSTUDY).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.UNDERSTUDY).toList();
        assertThat(second).isEqualTo(first);
    }
}
