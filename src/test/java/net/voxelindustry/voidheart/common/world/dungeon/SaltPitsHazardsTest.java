package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.world.dungeon.rooms.SaltPitsRooms;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;
import static org.assertj.core.api.Assertions.assertThat;

class SaltPitsHazardsTest
{
    private static final DungeonPlans PLANS = new DungeonPlans();

    @AfterAll
    static void forgetPlans()
    {
        PLANS.clear();
    }

    private static final int SEEDS = 3;
    /** As far down its line as a cart looks for its trip, {@code OreCartTile.TRIP_SEARCH} */
    private static final int TRIP_SEARCH = 24;

    static Stream<Arguments> pits()
    {
        var all = new ArrayList<Arguments>();
        for (var size : DungeonSize.values())
        {
            for (int seed = 0; seed < SEEDS; seed++)
            {
                int difficulty = DungeonAddress.MIN_DIFFICULTY + seed * 2;
                all.add(Arguments.of(new DungeonBlueprint(size, DungeonTheme.SALT_PITS, difficulty, DungeonLayout.BURIED, 7919L * (seed + 1) + size.ordinal() * 37L)));
            }
        }
        return all.stream();
    }

    @Test
    void pits_areAlwaysBuried()
    {
        for (var size : DungeonSize.values())
        {
            for (int difficulty = DungeonAddress.MIN_DIFFICULTY; difficulty <= DungeonAddress.MIN_DIFFICULTY + 4; difficulty++)
            {
                for (int index = 0; index < 20; index++)
                {
                    var blueprint = DungeonBlueprint.of(index * 977L, new DungeonAddress(size, DungeonTheme.SALT_PITS, difficulty, index));
                    assertThat(blueprint.layout()).isEqualTo(DungeonLayout.BURIED);
                }
            }
        }
    }

    @ParameterizedTest
    @MethodSource("pits")
    void firedamp_fillsOpenAirAroundItsSeep_awayFromTheEntryAndEachOther(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entry = plan.entry();
        var taken = new HashSet<Long>();
        for (var pocket : plan.firedamp())
        {
            assertThat(grid.material(pocket.x(), pocket.y(), pocket.z())).isEqualTo(FIREDAMP_SEEP);
            assertThat(Math.hypot(Math.hypot(pocket.x() - entry[0], pocket.y() - entry[1]), pocket.z() - entry[2]))
                    .as("seep %d %d %d from the entry of %s", pocket.x(), pocket.y(), pocket.z(), blueprint).isGreaterThanOrEqualTo(SaltPitsHazards.ENTRY_CLEARANCE);
            assertThat(pocket.cells()).hasSizeBetween(SaltPitsHazards.POCKET_MIN, SaltPitsHazards.POCKET_MAX);
            for (int[] cell : pocket.cells())
            {
                var material = grid.material(cell[0], cell[1], cell[2]);
                assertThat(material).as("gas at %d %d %d of %s", cell[0], cell[1], cell[2], blueprint).isEqualTo(AIR);
                assertThat(cell[1]).isBetween(pocket.y() + 1, pocket.y() + SaltPitsHazards.POCKET_HEIGHT);
                assertThat(Math.max(Math.abs(cell[0] - pocket.x()), Math.abs(cell[2] - pocket.z()))).isLessThanOrEqualTo(SaltPitsHazards.POCKET_REACH);
                assertThat(taken.add(((long) cell[0] << 40) ^ ((long) cell[1] << 20) ^ cell[2])).as("cell shared by two pockets").isTrue();
                for (var side : Direction.values())
                {
                    var beside = grid.material(cell[0] + side.getStepX(), cell[1] + side.getStepY(), cell[2] + side.getStepZ());
                    assertThat(beside).as("beside gas at %d %d %d", cell[0], cell[1], cell[2]).isNotEqualTo(CAMPFIRE);
                }
            }
            assertThat(plan.firedampAt(pocket.x(), pocket.y(), pocket.z())).isSameAs(pocket.cells());
        }
    }

    @ParameterizedTest
    @MethodSource("pits")
    void blueLamps_onlyHangNearGas(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != FIREDAMP_LAMP)
                return;
            // Within reach of the box the pocket fills, as the seep quenches them when it burns
            boolean near = plan.firedamp().stream().anyMatch(pocket ->
            {
                int r = SaltPitsHazards.LAMP_REACH;
                var cells = pocket.cells();
                return x >= cells.stream().mapToInt(c -> c[0]).min().orElseThrow() - r && x <= cells.stream().mapToInt(c -> c[0]).max().orElseThrow() + r
                       && y >= cells.stream().mapToInt(c -> c[1]).min().orElseThrow() - r && y <= cells.stream().mapToInt(c -> c[1]).max().orElseThrow() + r
                       && z >= cells.stream().mapToInt(c -> c[2]).min().orElseThrow() - r && z <= cells.stream().mapToInt(c -> c[2]).max().orElseThrow() + r;
            });
            assertThat(near).as("blue lamp at %d %d %d of %s", x, y, z, blueprint).isTrue();
        });
    }

    @ParameterizedTest
    @MethodSource("pits")
    void saltGlows_onlyAroundALampAndOnTheOpenSide(DungeonBlueprint blueprint)
    {
        var grid = PLANS.of(blueprint).grid();
        forEach(grid, (x, y, z) ->
        {
            if (grid.material(x, y, z) != SALT_GLOW)
                return;
            boolean lit = false;
            int r = SaltPitsHazards.GLOW_RADIUS;
            for (int dy = -r; dy <= r && !lit; dy++)
            {
                for (int dz = -r; dz <= r && !lit; dz++)
                {
                    for (int dx = -r; dx <= r && !lit; dx++)
                    {
                        var near = grid.material(x + dx, y + dy, z + dz);
                        lit = near == LANTERN || near == CHANDELIER || near == CANDLE || near == FIREDAMP_LAMP;
                    }
                }
            }
            assertThat(lit).as("glowing salt at %d %d %d of %s", x, y, z, blueprint).isTrue();
        });
    }

    @ParameterizedTest
    @MethodSource("pits")
    void carts_waitOnAPlatformAtTheTopOfASlope_andNoneInTheEntry(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var entryRoom = plan.entryRoom();
        forEach(grid, (x, y, z) ->
        {
            var material = grid.material(x, y, z);
            if (entryRoom != null && inside(entryRoom, x, y, z))
                assertThat(material).as("in the entry at %d %d %d of %s", x, y, z, blueprint).isNotIn(ORE_CART, TRIP_HOOK, TRIPWIRE);
            if (material != ORE_CART)
                return;
            var runs = DungeonCell.facing(grid.cell(x, y, z));
            assertThat(runs.getAxis().isHorizontal()).isTrue();
            assertThat(grid.material(x, y - 1, z).isCube()).as("platform under cart at %d %d %d of %s", x, y, z, blueprint).isTrue();
            assertThat(grid.material(x + runs.getStepX(), y - 1, z + runs.getStepZ())).as("slope ahead of cart at %d %d %d of %s", x, y, z, blueprint)
                    .isEqualTo(RAIL_SLOPE);
            boolean tripped = false;
            for (int step = 1; step <= TRIP_SEARCH && !tripped; step++)
            {
                int tx = x + runs.getStepX() * step, tz = z + runs.getStepZ() * step;
                tripped = grid.material(tx, y, tz) == TRIPWIRE || grid.material(tx, y - 1, tz) == TRIPWIRE;
            }
            assertThat(tripped).as("trip down the line of cart at %d %d %d of %s", x, y, z, blueprint).isTrue();
        });
    }

    @ParameterizedTest
    @MethodSource("pits")
    void stairHalls_keepTheirHeadroomInTheFinishedPlan(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        for (var room : plan.rooms())
        {
            if (!room.kind.name().equals(SaltPitsRooms.STAIR_HALL))
                continue;
            for (int y = room.minY(); y <= room.maxY(); y++)
            {
                for (int z = room.minZ(); z <= room.maxZ(); z++)
                {
                    for (int x = room.minX(); x <= room.maxX(); x++)
                    {
                        short cell = grid.cell(x, y, z);
                        if (DungeonCell.material(cell) != STAIRS)
                            continue;
                        var facing = DungeonCell.facing(cell);
                        boolean higher = grid.material(x + facing.getStepX(), y + 1, z + facing.getStepZ()) == STAIRS;
                        for (int up = 1; up <= (higher ? 3 : 2); up++)
                            assertThat(grid.material(x, y + up, z).isPassable()).as("%s over tread %d %d %d in %s", up, x, y, z, blueprint).isTrue();
                    }
                }
            }
        }
    }

    @Test
    void pits_haveEveryHazard()
    {
        int pockets = 0, carts = 0, rotten = 0, glow = 0, dungeons = 0, withGas = 0;
        for (var arguments : pits().toList())
        {
            var blueprint = (DungeonBlueprint) arguments.get()[0];
            var plan = PLANS.of(blueprint);
            dungeons++;
            pockets += plan.firedamp().size();
            if (!plan.firedamp().isEmpty())
                withGas++;
            var grid = plan.grid();
            int[] counts = new int[3];
            forEach(grid, (x, y, z) ->
            {
                var material = grid.material(x, y, z);
                if (material == ORE_CART)
                    counts[0]++;
                else if (material == ROTTEN_TIMBER)
                    counts[1]++;
                else if (material == SALT_GLOW)
                    counts[2]++;
            });
            carts += counts[0];
            rotten += counts[1];
            glow += counts[2];
        }
        System.out.printf("Salt pits: %d pockets (%d of %d dungeons), %d carts, %d rotten timbers, %d glowing salt%n", pockets, withGas, dungeons, carts, rotten, glow);
        assertThat(withGas).as("dungeons with firedamp").isGreaterThanOrEqualTo(dungeons * 2 / 3);
        assertThat(carts).isPositive();
        assertThat(rotten).isPositive();
        assertThat(glow).isPositive();
    }

    @ParameterizedTest
    @MethodSource("pits")
    void penitents_standOnTheFloorOfTheirOwnPocket(DungeonBlueprint blueprint)
    {
        var plan = PLANS.of(blueprint);
        var grid = plan.grid();
        var used = new HashSet<SaltPitsHazards.Pocket>();
        int penitents = 0;
        for (var mob : plan.mobs())
        {
            if (mob.mob() != DungeonMob.PENITENT)
                continue;
            penitents++;
            var pocket = plan.firedamp().stream()
                    .filter(candidate -> candidate.cells().stream().anyMatch(cell -> cell[0] == mob.x() && cell[1] == mob.y() && cell[2] == mob.z()))
                    .findFirst();
            assertThat(pocket).as("pocket holding the penitent at %d %d %d of %s", mob.x(), mob.y(), mob.z(), blueprint).isPresent();
            assertThat(used.add(pocket.get())).as("two penitents in one pocket of %s", blueprint).isTrue();
            var under = grid.material(mob.x(), mob.y() - 1, mob.z());
            assertThat(under.isCube() && !under.isOpen()).as("floor %s under the penitent of %s", under, blueprint).isTrue();
            for (int up = 0; up < SaltPitsHazards.PENITENT_HEADROOM; up++)
                assertThat(grid.material(mob.x(), mob.y() + up, mob.z()).isOpen()).as("headroom over the penitent of %s", blueprint).isTrue();
            for (var other : plan.mobs())
            {
                if (other == mob)
                    continue;
                int reach = other.mob().halfWidth + 1;
                boolean near = Math.abs(other.x() - mob.x()) <= reach && Math.abs(other.z() - mob.z()) <= reach && Math.abs(other.y() - mob.y()) <= other.mob().height;
                assertThat(near).as("%s beside the penitent of %s", other.mob(), blueprint).isFalse();
            }
        }
        assertThat(penitents).as("penitents of %s", blueprint)
                .isLessThanOrEqualTo(Math.min(plan.firedamp().size(), SaltPitsHazards.PENITENTS_PER_SIZE[blueprint.size().ordinal()]));
    }

    @Test
    void pitsWithGas_haveAPenitent()
    {
        int withGas = 0;
        int kept = 0;
        for (var arguments : pits().toList())
        {
            var plan = PLANS.of((DungeonBlueprint) arguments.get()[0]);
            if (plan.firedamp().isEmpty())
                continue;
            withGas++;
            if (plan.mobs().stream().anyMatch(mob -> mob.mob() == DungeonMob.PENITENT))
                kept++;
        }
        System.out.printf("Penitents in %d of %d pits with gas%n", kept, withGas);
        assertThat(kept).as("pits with gas and a penitent").isGreaterThanOrEqualTo(withGas * 3 / 4);
    }

    @Test
    void otherThemes_haveNoPenitent()
    {
        for (var theme : DungeonTheme.values())
        {
            if (theme == DungeonTheme.SALT_PITS)
                continue;
            var size = java.util.Arrays.stream(DungeonSize.values()).filter(theme::comesIn).reduce((a, b) -> b).orElseThrow();
            var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, DungeonAddress.MAX_DIFFICULTY, DungeonLayout.values()[0], 4243L));
            assertThat(plan.mobs()).as("mobs of %s", theme).noneMatch(mob -> mob.mob() == DungeonMob.PENITENT);
            assertThat(DungeonMobTable.roster(theme, DungeonAddress.MAX_DIFFICULTY)).doesNotContain(DungeonMob.PENITENT);
        }
    }

    private static boolean inside(DungeonRoom room, int x, int y, int z)
    {
        return x >= room.minX() && x <= room.maxX() && y >= room.minY() && y <= room.maxY() && z >= room.minZ() && z <= room.maxZ();
    }

    private interface CellVisitor
    {
        void visit(int x, int y, int z);
    }

    private static void forEach(DungeonGrid grid, CellVisitor visitor)
    {
        for (int y = 0; y < grid.height; y++)
        {
            for (int z = 0; z < grid.depth; z++)
            {
                for (int x = 0; x < grid.width; x++)
                    visitor.visit(x, y, z);
            }
        }
    }
}
