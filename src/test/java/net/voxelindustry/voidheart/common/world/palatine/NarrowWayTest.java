package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class NarrowWayTest
{
    private static final long[] SEEDS = { 1234L, 77L, 9001L };
    private static final int CELLS = 4;

    /**
     * Behind every sealed door whose way finds room, the way stands whole as the world is written, whichever cells it crosses: the wicket's leaf before
     * it, walkable from behind the wicket to its last landing, climbing its flights tread by tread, with headroom over every landing, a door of metal at
     * its end and the target's floor to stand on past it.
     */
    @Test
    void walksFromTheWicketToItsDoor()
    {
        int doors = 0;
        int found = 0;
        var lengths = new ArrayList<Integer>();
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            long key = seed;
            var seen = new HashSet<SealedDoor>();
            var ways = new ArrayList<NarrowWay>();
            for (int i = -CELLS; i <= CELLS; i++)
            {
                for (int j = -CELLS; j <= CELLS; j++)
                {
                    for (var door : PalatinePlans.get(seed, new NodePos(i, j)).doors)
                    {
                        if (!seen.add(door))
                            continue;
                        doors++;
                        var way = NarrowWay.of(key, door);
                        if (way == null)
                            continue;
                        found++;
                        for (var other : ways)
                            assertThat(apart(way, other)).as("the ways behind two doors of seed " + seed + " keep apart").isTrue();
                        ways.add(way);
                        lengths.add(way.length());
                        check(region, way, seed);
                    }
                }
            }
        }
        System.out.printf("%d of %d sealed doors have a narrow way, lengths %s%n", found, doors, lengths);
        assertThat(doors).isPositive();
        assertThat(found).as("doors with a way").isGreaterThanOrEqualTo(doors / 2);
    }

    /** Whether no landing of one stands within a sleeve's reach of the other's. */
    private static boolean apart(NarrowWay a, NarrowWay b)
    {
        int near = NarrowWay.PITCH + 2;
        for (int[] s : a.squares())
        {
            for (int[] t : b.squares())
            {
                if (Math.abs(s[0] - t[0]) <= near && Math.abs(s[2] - t[2]) <= near && Math.abs(s[1] - t[1]) <= NarrowWay.HIGH + NarrowWay.RISE + 2)
                    return false;
            }
        }
        return true;
    }

    private static void check(PalatineRegion region, NarrowWay way, long seed)
    {
        String name = "the way behind the door at " + way.entry()[0] + " " + way.entry()[1] + " " + way.entry()[2] + " of seed " + seed;
        int[] entry = way.entry();
        var door = way.door();
        // The wicket's leaf just before the way's first landing
        int leaf = door.face() + door.into() * 2;
        int u = door.wicketU();
        int wx = door.x(u, leaf);
        int wz = door.z(u, leaf);
        assertThat(region.get(wx, door.floor(), wz)).as("the wicket's leaf before " + name)
                .isEqualTo(PalatineMaterial.leaf(true, door.axis() == PalatineVolumes.X ? 0 : door.into(), door.axis() == PalatineVolumes.X ? door.into() : 0));
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] s : way.squares())
        {
            minX = Math.min(minX, s[0]);
            minZ = Math.min(minZ, s[2]);
            maxX = Math.max(maxX, s[0] + NarrowWay.WIDE - 1);
            maxZ = Math.max(maxZ, s[2] + NarrowWay.WIDE - 1);
            for (int dx = 0; dx < NarrowWay.WIDE; dx++)
            {
                for (int dz = 0; dz < NarrowWay.WIDE; dz++)
                {
                    for (int dy = 0; dy < NarrowWay.HIGH; dy++)
                        assertThat(region.isAir(s[0] + dx, s[1] + dy, s[2] + dz)).as("room over the landing at " + s[0] + " " + s[1] + " " + s[2] + " of " + name).isTrue();
                }
            }
        }
        var walker = new PalatineWalker(region, minX, minZ, maxX, maxZ).walkFrom(entry[0], entry[1], entry[2]);
        for (int[] s : way.squares())
            assertThat(walker.reached(s[0] + 1, s[1], s[2] + 1)).as("walking to the landing at " + s[0] + " " + s[1] + " " + s[2] + " of " + name).isTrue();
        // Back the other way, down every flight
        int[] last = way.squares().getLast();
        var back = new PalatineWalker(region, minX, minZ, maxX, maxZ).walkFrom(last[0] + 1, last[1], last[2] + 1);
        assertThat(back.reached(entry[0], entry[1], entry[2])).as("walking back down " + name).isTrue();
        int[] exit = way.exit();
        int doorX = exit[0] - (way.axis() == PalatineVolumes.X ? way.sense() : 0);
        int doorZ = exit[2] - (way.axis() == PalatineVolumes.Z ? way.sense() : 0);
        assertThat(region.get(doorX, exit[1], doorZ)).as("the door at the end of " + name).isEqualTo(PalatineMaterial.leaf(false,
                way.axis() == PalatineVolumes.X ? -way.sense() : 0, way.axis() == PalatineVolumes.Z ? -way.sense() : 0));
        assertThat(region.canStand(exit[0], exit[1], exit[2])).as("standing past the door at the end of " + name + " on " + region.get(exit[0], exit[1] - 1, exit[2]))
                .isTrue();
    }
}
