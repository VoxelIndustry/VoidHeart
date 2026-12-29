package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CantorPlacementTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 12;

    static Stream<Arguments> cathedrals()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            if (!DungeonTheme.CATHEDRAL.comesIn(size))
                continue;
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed % 5;
                var layout = DungeonLayout.values()[seed % DungeonLayout.values().length];
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.CATHEDRAL, difficulty, layout, 6151L * (seed + 1) + size.ordinal() * 37L)));
            }
        }
        return all.stream();
    }

    @ParameterizedTest
    @MethodSource("cathedrals")
    void cantors_standOnFirmFloor_withTheirHeightOverThem_awayFromTheEntryAndMobs(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.CANTOR)
                continue;
            assertThat(CathedralHazards.standsCantor(grid, mob.x(), mob.y(), mob.z())).as("firm floor and room over the cantor of %s", blueprint).isTrue();
            double dx = mob.x() - entry[0];
            double dy = mob.y() - entry[1];
            double dz = mob.z() - entry[2];
            assertThat(Math.sqrt(dx * dx + dy * dy + dz * dz)).as("cantor from the entry of %s", blueprint).isGreaterThanOrEqualTo(CathedralHazards.CANTOR_FROM_ENTRY);
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + 1 + 1;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach
                               && Math.abs(other.y() - mob.y()) <= Math.max(other.mob().height, CathedralHazards.CANTOR_HEADROOM);
                assertThat(near).as("%s beside the cantor of %s", other.mob(), blueprint).isFalse();
            }
        }
    }

    @Test
    void everyCathedral_hasAnCantor_mostInTheirOwnRooms()
    {
        int cathedrals = 0, kept = 0, own = 0, total = 0, choired = 0;
        var where = new java.util.TreeMap<String, Integer>();
        for (var arguments : cathedrals().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            cathedrals++;
            boolean any = false;
            for (var mob : plan.mobs())
            {
                if (mob.mob() != DungeonMob.CANTOR)
                    continue;
                any = true;
                total++;
                var room = plan.rooms().stream()
                        .filter(r -> mob.x() >= r.minX() && mob.x() <= r.maxX() && mob.z() >= r.minZ() && mob.z() <= r.maxZ() && mob.y() >= r.minY() - 2 && mob.y() <= r.maxY())
                        .findFirst().map(r -> r.kind.name()).orElse("?");
                where.merge(room, 1, Integer::sum);
                if (CathedralHazards.choirAround(plan.mobs(), new int[] { mob.x(), mob.y(), mob.z() }) >= CathedralHazards.CANTOR_CHOIR)
                    choired++;
                if (CathedralHazards.CANTOR_ROOMS.contains(room))
                    own++;
            }
            if (any)
                kept++;
        }
        System.out.printf("Cantors in %d of %d cathedrals, %d of %d in their own rooms, %d with a choir in earshot: %s%n", kept, cathedrals, own, total, choired, where);
        assertThat(choired).as("cantors with a choir of Fallen in earshot").isGreaterThanOrEqualTo(total * 3 / 4);
        assertThat(kept).as("cathedrals with an cantor").isEqualTo(cathedrals);
        assertThat(own).as("cantors in a nave, chapel, cloister or crypt").isGreaterThanOrEqualTo(total / 2);
    }

    @Test
    void otherThemes_haveNoCantor()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.CATHEDRAL)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.CANTOR);
        }
        // A Fallen, it stands on every Fallen roster, but weighs nothing there, so no table ever draws one
        assertThat(DungeonMob.CANTOR.weight).isZero();
    }

    @Test
    void sameSeed_sameCantors()
    {
        var blueprint = new DungeonBlueprint(DungeonSize.MEDIUM, DungeonTheme.CATHEDRAL, 3, DungeonLayout.values()[0], 991L);
        var first = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.CANTOR).toList();
        var second = DungeonPlan.generate(blueprint).mobs().stream().filter(mob -> mob.mob() == DungeonMob.CANTOR).toList();
        assertThat(second).isEqualTo(first);
    }
}
