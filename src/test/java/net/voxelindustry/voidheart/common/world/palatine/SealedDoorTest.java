package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SealedDoorTest
{
    private static final long[] SEEDS = { 1234L, 77L, -9001L };
    /** The regions searched round the middle, this many each way. */
    private static final int REGIONS = 2;
    /** Doors painted and walked to per seed; the rest are only checked against their rules. */
    private static final int PAINTED = 4;

    private static List<SealedDoor> doors(long seed)
    {
        var doors = new ArrayList<SealedDoor>();
        for (int rz = -REGIONS; rz < REGIONS; rz++)
        {
            for (int rx = -REGIONS; rx < REGIONS; rx++)
                doors.addAll(PalatineReach.of(seed, rx, rz).doors());
        }
        doors.sort(java.util.Comparator.comparingDouble(door -> Math.hypot(door.x(door.middle(), door.face()), door.z(door.middle(), door.face()))));
        return doors;
    }

    @Test
    void standOnlyWhereTheyFit()
    {
        for (long seed : SEEDS)
        {
            var doors = doors(seed);
            int cells = (2 * REGIONS * PalatineReach.REGION / Palatine.PITCH) * (2 * REGIONS * PalatineReach.REGION / Palatine.PITCH);
            System.out.printf("Seed %d: %d sealed doors over %d cells%n", seed, doors.size(), cells);
            assertThat(doors).as("sealed doors for seed %d", seed).isNotEmpty();
            for (var door : doors)
            {
                var gallery = door.gallery();
                assertThat(gallery.kind()).isEqualTo(PalatineVolumes.Kind.GALLERY);
                assertThat(gallery.storeys()).isGreaterThanOrEqualTo(SealedDoor.STOREYS);
                assertThat(VolumePlan.hasLoggia(seed, gallery)).isFalse();
                assertThat(PalatineReach.fate(seed, gallery)).isNotEqualTo(VolumePlan.Fate.LEFT_OUT);
                // Within the gallery's length, and under its vault, its frames included
                assertThat(door.middle() - SealedDoor.HALF_SPAN - 2).isGreaterThanOrEqualTo(gallery.along0(door.axis()));
                assertThat(door.middle() + SealedDoor.HALF_SPAN + 1).isLessThanOrEqualTo(gallery.along1(door.axis()));
                int height = gallery.y1() - gallery.y0() + 1;
                int width = gallery.across1(door.axis()) - gallery.across0(door.axis()) + 1;
                int spring = height - Math.max(0, Math.min((width / 2 - 4) / 2, height / 8)) * 2;
                assertThat(SealedDoor.HEIGHT + 8).isLessThanOrEqualTo(spring - 6);
                // Every cell it stands in lays it
                for (var node : cellsOf(door))
                    assertThat(PalatinePlans.get(seed, node).doors).as("the doors laid in %s", node).contains(door);
            }
        }
    }

    private static List<NodePos> cellsOf(SealedDoor door)
    {
        var nodes = new ArrayList<NodePos>();
        int x0 = Math.min(door.x(door.middle() - SealedDoor.HALF_SPAN, door.face()), door.x(door.middle() + SealedDoor.HALF_SPAN, door.face()));
        int x1 = Math.max(door.x(door.middle() - SealedDoor.HALF_SPAN, door.face()), door.x(door.middle() + SealedDoor.HALF_SPAN, door.face()));
        int z0 = Math.min(door.z(door.middle() - SealedDoor.HALF_SPAN, door.face()), door.z(door.middle() + SealedDoor.HALF_SPAN, door.face()));
        int z1 = Math.max(door.z(door.middle() - SealedDoor.HALF_SPAN, door.face()), door.z(door.middle() + SealedDoor.HALF_SPAN, door.face()));
        var low = NodePos.containing(x0, z0);
        var high = NodePos.containing(x1, z1);
        for (int j = low.j(); j <= high.j(); j++)
        {
            for (int i = low.i(); i <= high.i(); i++)
                nodes.add(new NodePos(i, j));
        }
        return nodes;
    }

    @Test
    void arePaintedWithTheirWicketBeforeAWalkableFloor()
    {
        for (long seed : SEEDS)
        {
            var region = new PalatineRegion(seed);
            var doors = doors(seed);
            for (var door : doors.subList(0, Math.min(PAINTED, doors.size())))
            {
                int m = door.middle();
                int f = door.floor();
                int face = door.face();
                int leaves = door.leaves();
                int behind = leaves + door.into();
                int outer = behind + door.into();
                int half = SealedDoor.HALF_LEAVES;
                String where = "the door at " + door.x(m, face) + " " + f + " " + door.z(m, face);

                for (int u = m - half - 1; u <= m + half; u++)
                {
                    for (int y = f; y <= f + SealedDoor.HEIGHT; y++)
                    {
                        // Nothing stands in it but the figures by its wicket
                        int x = door.x(u, face), z = door.z(u, face), up = y;
                        boolean figure = PalatinePlans.get(seed, NodePos.containing(x, z)).sleepers.stream().anyMatch(sleeper -> sleeper.door() && sleeper.holds(x, up, z));
                        assertThat(at(region, door, u, y, face)).as("the doorway's face at %d %d of %s", u, y, where).isEqualTo(figure ? PalatineMaterial.METAL : PalatineMaterial.AIR);
                    }
                }
                assertThat(at(region, door, m - half + 4, f + 40, leaves)).as("a leaf of " + where).isEqualTo(PalatineMaterial.METAL);
                assertThat(at(region, door, m + half - 4, f + 90, leaves)).as("a leaf of " + where).isEqualTo(PalatineMaterial.METAL);
                for (int u : new int[] { m - 1, m, m - half - 1, m + half })
                    assertThat(at(region, door, u, f + 50, leaves)).as("a seam of " + where).isEqualTo(PalatineMaterial.LIGHT);
                assertThat(at(region, door, m, f + SealedDoor.HEIGHT, leaves)).as("the light over " + where).isEqualTo(PalatineMaterial.LIGHT);
                assertThat(at(region, door, m - half - 2, f + 10, face)).as("a jamb of " + where).isEqualTo(PalatineMaterial.METAL);
                assertThat(at(region, door, m, f + SealedDoor.HEIGHT + 1, face)).as("the lintel of " + where).isEqualTo(PalatineMaterial.METAL);
                assertThat(at(region, door, m, f + SealedDoor.HEIGHT + 3, face)).as("the socket over " + where).isEqualTo(PalatineMaterial.SOCKET);

                int w0 = door.wicketU();
                for (int u = w0; u < w0 + SealedDoor.WICKET_WIDE; u++)
                {
                    for (int y = f; y < f + SealedDoor.WICKET_HIGH; y++)
                    {
                        assertThat(at(region, door, u, y, leaves)).as("the wicket's opening in " + where).isEqualTo(PalatineMaterial.AIR);
                        assertThat(at(region, door, u, y, behind)).as("the wicket's leaf in " + where).matches(material -> material == PalatineMaterial.METAL || material.isWicket());
                    }
                }
                assertThat(at(region, door, w0 - 1, f, leaves)).as("the wicket's frame in " + where).isEqualTo(PalatineMaterial.CARVED);
                assertThat(at(region, door, w0 + SealedDoor.WICKET_WIDE, f + SealedDoor.WICKET_HIGH, leaves)).as("the wicket's frame in " + where)
                        .isEqualTo(PalatineMaterial.CARVED);

                // Someone can stand on the gallery's floor at the wicket's foot
                int before = face - door.into();
                assertThat(region.canStand(door.x(w0, before), f, door.z(w0, before))).as("standing before the wicket of " + where).isTrue();

                // The wall's outer layer is whole behind the door: nothing pierced it from the void but the narrow way behind its wicket
                boolean way = NarrowWay.of(seed, door) != null;
                for (int u = m - SealedDoor.HALF_SPAN - 2; u < m + SealedDoor.HALF_SPAN + 2; u++)
                {
                    for (int y = f; y <= f + SealedDoor.HEIGHT + 8; y++)
                    {
                        if (way && u >= w0 && u < w0 + NarrowWay.WIDE && y < f + NarrowWay.HIGH)
                        {
                            assertThat(at(region, door, u, y, outer)).as("the narrow way at %d %d behind %s", u, y, where).isEqualTo(PalatineMaterial.AIR);
                            continue;
                        }
                        assertThat(at(region, door, u, y, outer)).as("the outer layer at %d %d behind %s", u, y, where).isNotEqualTo(PalatineMaterial.AIR);
                    }
                }
            }
        }
    }

    private static PalatineMaterial at(PalatineRegion region, SealedDoor door, int u, int y, int v)
    {
        return region.get(door.x(u, v), y, door.z(u, v));
    }
}
