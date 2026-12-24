package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class OpenedHallTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    private static final int REACH = 2048;
    private static final int HALLS = 6;
    /** How far apart the columns looked down are, and how far in from the walls, past their tiers. */
    private static final int STEP = 2;
    private static final int IN = 24;

    /** A hall whose floor the regions take out is open down to the abyss, but where something else hangs under it. */
    @Test
    void opensOntoTheAbyss()
    {
        int halls = 0;
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            var volumes = PalatineVolumes.scatter(seed, -REACH, -REACH, REACH, REACH).volumes();
            int here = 0;
            for (var hall : volumes)
            {
                if (here >= HALLS || !hall.floored() || hall.centreX() < -REACH || hall.centreX() > REACH || hall.centreZ() < -REACH || hall.centreZ() > REACH
                        || PalatineReach.fate(seed, hall) != Fate.OPENED)
                    continue;
                var opened = hall.opened();
                assertThat(opened.bottom()).isEqualTo(Palatine.MIN_Y);
                int columns = 0;
                int solid = 0;
                int over = 0;
                int decked = 0;
                for (int x = hall.x0() + IN; x <= hall.x1() - IN; x += STEP)
                {
                    for (int z = hall.z0() + IN; z <= hall.z1() - IN; z += STEP)
                    {
                        int px = x;
                        int pz = z;
                        if (volumes.stream().noneMatch(other -> other != hall && other.covers(px, pz) && other.shellBottom() < hall.y0() && other.roof() >= hall.y0() - Palatine.DECK))
                        {
                            over++;
                            boolean floor = false;
                            for (int y = hall.y0() - Palatine.DECK; y < hall.y0(); y++)
                                floor |= !region.isAir(x, y, z);
                            if (floor)
                                decked++;
                        }
                        if (volumes.stream().anyMatch(other -> other != hall && other.covers(px, pz) && other.shellBottom() < hall.y0()))
                            continue;
                        columns++;
                        int blocks = 0;
                        for (int y = Palatine.MIN_Y; y < hall.y0(); y++)
                        {
                            if (!region.isAir(x, y, z))
                                blocks++;
                        }
                        // A bridge or a pier's foot may still cross it
                        if (blocks > (hall.y0() - Palatine.MIN_Y) / 2)
                            solid++;
                    }
                }
                if (over < 4)
                    continue;
                here++;
                System.out.printf("Opened %s of seed %d at %d %d %d: %d of %d columns under it solid, %d of %d still floored%n", hall.kind(), seed, hall.centreX(), hall.y0(), hall.centreZ(), solid, columns, decked, over);
                if (columns >= 4)
                    assertThat(solid).as("columns left solid under the opened %s at %d %d %d of seed %d", hall.kind(), hall.centreX(), hall.y0(), hall.centreZ(), seed)
                            .isLessThanOrEqualTo(columns / 4);
                assertThat(decked).as("columns still floored in the opened %s at %d %d %d of seed %d", hall.kind(), hall.centreX(), hall.y0(), hall.centreZ(), seed)
                        .isLessThanOrEqualTo(over / 4);
            }
            halls += here;
        }
        assertThat(halls).as("opened halls looked under").isPositive();
    }

    /** A processional is found from any window its shell meets, the outermost blocks of its walls too. */
    @Test
    void findsProcessionalsFromTheirWalls()
    {
        int reach = 4 * PalatineVolumes.PROCESSIONAL_PITCH;
        for (long seed : SEEDS)
        {
            for (var v : PalatineVolumes.processionals(seed, -reach, -reach, reach, reach))
            {
                int wall = PalatineVolumes.WALL;
                int[][] edges = { { v.x0() - wall, v.centreZ() }, { v.x1() + wall, v.centreZ() }, { v.centreX(), v.z0() - wall }, { v.centreX(), v.z1() + wall } };
                for (int[] edge : edges)
                    assertThat(PalatineVolumes.processionals(seed, edge[0], edge[1], edge[0], edge[1])).as("from %d %d of seed %d", edge[0], edge[1], seed).contains(v);
            }
        }
    }

    /** A narrow way is found from every window its sleeve meets, however far off the region that settles its door. */
    @Test
    void findsWaysFromEveryCellTheyCross()
    {
        long seed = SEEDS[0];
        var ways = new HashSet<NarrowWay>(NarrowWay.near(seed, -REACH, -REACH, REACH, REACH));
        assertThat(ways).isNotEmpty();
        for (var way : ways)
        {
            for (var run : way.runs())
            {
                for (int[] square : run.squares())
                    assertThat(NarrowWay.near(seed, square[0], square[2], square[0], square[2])).as("the way through %d %d", square[0], square[2]).contains(way);
            }
        }
    }
}
