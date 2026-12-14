package net.voxelindustry.voidheart.common.world.daedalus;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WallKnitTest
{
    @Test
    void onlyTheStoneOfTheMazeKnits()
    {
        assertThat(WallKnit.knits(DaedalusMaterial.WALL)).isTrue();
        assertThat(WallKnit.knits(DaedalusMaterial.FLOOR)).isTrue();
        assertThat(WallKnit.knits(DaedalusMaterial.CEILING)).isTrue();
        for (var kept : new DaedalusMaterial[] { DaedalusMaterial.AIR, DaedalusMaterial.BOUND, DaedalusMaterial.CACHE, DaedalusMaterial.HATCH,
                DaedalusMaterial.SHROUD, DaedalusMaterial.SHELF, DaedalusMaterial.WATER, DaedalusMaterial.RAIL_X, DaedalusMaterial.SLAB,
                DaedalusMaterial.STAIRS_NORTH, DaedalusMaterial.PROP, DaedalusMaterial.ALTAR, DaedalusMaterial.PILLAR })
            assertThat(WallKnit.knits(kept)).as(kept.name()).isFalse();
    }

    @Test
    void floorAndCeilingLayersAreLeftAlone()
    {
        assertThat(WallKnit.withinBounds(0)).isFalse();
        assertThat(WallKnit.withinBounds(DistrictPos.TOP_Y)).isFalse();
        assertThat(WallKnit.withinBounds(1)).isTrue();
        assertThat(WallKnit.withinBounds(DistrictPos.TOP_Y - 1)).isTrue();
    }

    @Test
    void aFewDigsOnlyGroan()
    {
        var alarm = new WallKnit.DigAlarm();
        float strain = 0;
        for (int dig = 1; dig < WallKnit.DigAlarm.ROUSE_AT; dig++)
        {
            var heard = alarm.dig(dig * 10L);
            assertThat(heard.rouse()).isFalse();
            assertThat(heard.strain()).isGreaterThan(strain);
            strain = heard.strain();
        }
    }

    @Test
    void aShortTunnelRousesAGarrison()
    {
        var alarm = new WallKnit.DigAlarm();
        boolean roused = false;
        // A block a second, about what a good pick takes through the maze's stone, for a tunnel ten blocks long
        for (int dig = 0; dig < 10; dig++)
            roused |= alarm.dig(dig * 20L).rouse();
        assertThat(roused).isTrue();
    }

    @Test
    void slowDiggingFadesBeforeRousing()
    {
        var alarm = new WallKnit.DigAlarm();
        for (int dig = 0; dig < 50; dig++)
            assertThat(alarm.dig(dig * (long) WallKnit.DigAlarm.FADE_TICKS).rouse()).isFalse();
    }

    @Test
    void theStoneKeepsQuietAfterRousing()
    {
        var alarm = new WallKnit.DigAlarm();
        long time = 0;
        int rousings = 0;
        // Digging without pause through the quiet rouses again only once it ends
        for (; time < WallKnit.DigAlarm.QUIET_TICKS; time += 5)
            rousings += alarm.dig(time).rouse() ? 1 : 0;
        assertThat(rousings).isEqualTo(1);
        for (int dig = 0; dig < WallKnit.DigAlarm.ROUSE_AT * 2; dig++, time += 5)
            rousings += alarm.dig(time).rouse() ? 1 : 0;
        assertThat(rousings).isEqualTo(2);
    }

    @Test
    void stonesOfASwingingFlightAreItsOwn()
    {
        var flight = new DaedalusFlights.Flight(10, 20, 8, 40, 48, Compass.NORTH, Compass.NORTH);
        assertThat(WallKnit.swungBy(flight, 12, 48, 22)).isTrue();
        assertThat(WallKnit.swungBy(flight, 9, 48, 22)).isFalse();
        assertThat(WallKnit.swungBy(flight, 12, 40, 22)).isFalse();
    }

    /** Walks a mob through solid stone by its steps, opening what each step opens, and checks it arrives climbing as a stair. */
    private static void tunnel(int x, int y, int z, int tx, int ty, int tz, int height)
    {
        Set<Long> open = new HashSet<>();
        for (int up = 0; up < height; up++)
            open.add(key(x, y + up, z));
        int steps = 0;
        int limit = Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(tz - z) + 4;
        while (true)
        {
            var step = WallPassage.next(x, y, z, tx, ty, tz);
            if (step == null)
                break;
            // The last block of height may step onto the quarry's own floor, which stands under it whatever was opened
            boolean closing = Math.abs(ty - y) <= 1;
            assertThat(Math.abs(step.dx()) + Math.abs(step.dz())).as("one level block at a time").isEqualTo(1);
            assertThat(Math.abs(step.dy())).isLessThanOrEqualTo(1);
            int[] range = WallPassage.opened(step, height);
            for (int up = range[0]; up <= range[1]; up++)
                open.add(key(x + step.dx(), y + up, z + step.dz()));
            if (WallPassage.opensHeadroom(step))
                open.add(key(x, y + height, z));
            // It moves into the new column at its old height, or a block higher when it jumps, before it settles
            int enter = Math.max(step.dy(), 0);
            for (int up = enter; up < enter + height; up++)
            {
                assertThat(open).as("its body fits as it leaves").contains(key(x, y + up, z));
                assertThat(open).as("its body fits as it steps in").contains(key(x + step.dx(), y + up, z + step.dz()));
            }
            x += step.dx();
            y += step.dy();
            z += step.dz();
            if (!closing)
                assertThat(open).as("never opens the ground under its new feet").doesNotContain(key(x, y - 1, z));
            for (int up = 0; up < height; up++)
                assertThat(open).as("its body fits where it stands").contains(key(x, y + up, z));
            assertThat(++steps).as("it heads for its quarry").isLessThanOrEqualTo(limit);
        }
        assertThat(new int[] { x, y, z }).containsExactly(tx, ty, tz);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | ((long) z & 0xFFFFF);
    }

    @Test
    void partsALevelPassage()
    {
        tunnel(0, 10, 0, 7, 10, -3, 2);
    }

    @Test
    void partsAStairUpAndDown()
    {
        tunnel(0, 10, 0, 6, 14, 2, 2);
        tunnel(0, 10, 0, -2, 5, 6, 3);
    }

    @Test
    void climbsToAQuarryStraightOverhead()
    {
        tunnel(0, 10, 0, 0, 16, 0, 2);
        tunnel(0, 10, 0, 0, 4, 0, 1);
    }
}
