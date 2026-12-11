package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Where a fort's cell cases stand, which cook off: every station and hub keeps racks in its magazines, so the rail level always has its hazard, and the cases stand close enough along them for a
 * chain to run.
 */
class UnderwayCellCasesTest
{
    private static final long[] SEEDS = { 1L, 1234L, -987654321L };
    private static final int RANGE = 3;

    @Test
    void everyStationAndHubKeepsCasesInItsMagazines()
    {
        var cases = new EnumMap<UnderwayNode, int[]>(UnderwayNode.class);
        for (long seed : SEEDS)
        {
            for (int dz = -RANGE; dz <= RANGE; dz++)
            {
                for (int dx = -RANGE; dx <= RANGE; dx++)
                {
                    var pos = new DistrictPos(dx, dz);
                    if (Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(fort.pos().originX(), fort.pos().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    int inMagazines = 0;
                    int all = 0;
                    for (var room : fort.rooms())
                    {
                        int here = countIn(canvas, fort, room);
                        all += here;
                        if (room.kind() == UnderwayRoomKind.MAGAZINE)
                            inMagazines += here;
                    }
                    var tally = cases.computeIfAbsent(fort.node(), node -> new int[3]);
                    tally[0]++;
                    tally[1] += all;
                    tally[2] += inMagazines;
                    if (fort.node() != UnderwayNode.POST && fort.rooms().stream().anyMatch(room -> room.kind() == UnderwayRoomKind.MAGAZINE))
                        assertThat(inMagazines).as("cases in the magazines of the %s under %s", fort.node(), pos).isPositive();
                }
            }
        }
        for (Map.Entry<UnderwayNode, int[]> entry : cases.entrySet())
            System.out.printf("%s: %d forts, %.1f cell cases and racks each, %.1f in magazines%n", entry.getKey(), entry.getValue()[0], entry.getValue()[1] / (double) entry.getValue()[0],
                    entry.getValue()[2] / (double) entry.getValue()[0]);
        assertThat(cases).containsKeys(UnderwayNode.STATION, UnderwayNode.HUB);
    }

    private static int countIn(UnderwayCanvas canvas, UnderwayFort fort, UnderwayRoom room)
    {
        int count = 0;
        var frame = fort.frame();
        for (int along = room.a0(); along <= room.a1(); along++)
        {
            for (int across = room.c0(); across <= room.c1(); across++)
            {
                int x = frame.x(along, across);
                int z = frame.z(along, across);
                for (int y = room.floorY() + 1; y <= room.floorY() + room.height(); y++)
                {
                    var prop = canvas.propAt(x, y, z);
                    if (prop == UnderwayProp.CELL_CASES || prop == UnderwayProp.CELL_RACK)
                        count++;
                }
            }
        }
        return count;
    }
}
