package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class SleeperTest
{
    private static final long SEED = 1234L;
    private static final int REACH = 3;

    @Test
    void itHoldsItsOwnCellsAlone()
    {
        int[][] ways = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (var way : ways)
        {
            var sleeper = new Sleeper(10, 5, -7, way[0], way[1], false);
            var cells = new HashSet<String>();
            sleeper.cells((x, y, z) -> cells.add(x + " " + y + " " + z));
            assertThat(cells).hasSize(3 * 2 * Sleeper.ROBE + 2 * (Sleeper.HEIGHT - Sleeper.ROBE));
            for (int x = 6; x <= 14; x++)
            {
                for (int y = 3; y <= 15; y++)
                {
                    for (int z = -11; z <= -3; z++)
                        assertThat(sleeper.holds(x, y, z)).as("%d %d %d facing %d %d", x, y, z, way[0], way[1]).isEqualTo(cells.contains(x + " " + y + " " + z));
                }
            }
            // The way it faces, as an entity's yaw turns
            double yaw = Math.toRadians(sleeper.yaw());
            assertThat(-Math.sin(yaw)).isCloseTo(way[0], org.assertj.core.data.Offset.offset(1e-6));
            assertThat(Math.cos(yaw)).isCloseTo(way[1], org.assertj.core.data.Offset.offset(1e-6));
            assertThat(sleeper.holds((int) Math.floor(sleeper.middleX() + way[0] * 0.5), 5, (int) Math.floor(sleeper.middleZ() + way[1] * 0.5))).isTrue();
        }
    }

    /** Every figure a cell names stands whole in its plan, with room to step out before it, and two stand by every sealed door's wicket. */
    @Test
    void everyOneStandsWhole()
    {
        var region = new PalatineRegion(SEED);
        int alcoves = 0, doors = 0, blocked = 0;
        for (int j = -REACH; j <= REACH; j++)
        {
            for (int i = -REACH; i <= REACH; i++)
            {
                var node = new NodePos(i, j);
                for (var sleeper : PalatinePlans.get(SEED, node).sleepers)
                {
                    assertThat(NodePos.containing(sleeper.x(), sleeper.z())).isEqualTo(node);
                    sleeper.cells((x, y, z) -> assertThat(region.get(x, y, z)).as("%s at %d %d %d", sleeper, x, y, z).isEqualTo(PalatineMaterial.METAL));
                    if (sleeper.door())
                        doors++;
                    else
                        alcoves++;
                    for (int up = 0; up < Sleeper.HEIGHT; up++)
                    {
                        if (!region.isAir(sleeper.x() + sleeper.dx() * 2, sleeper.y() + up, sleeper.z() + sleeper.dz() * 2))
                        {
                            blocked++;
                            break;
                        }
                    }
                }
                for (var door : PalatinePlans.get(SEED, node).doors)
                {
                    int u = door.wicketU();
                    if (!NodePos.containing(door.x(u, door.face()), door.z(u, door.face())).equals(node))
                        continue;
                    long beside = 0;
                    for (int cell = 0; cell < 9; cell++)
                    {
                        beside += PalatinePlans.get(SEED, new NodePos(i - 1 + cell % 3, j - 1 + cell / 3)).sleepers.stream()
                                .filter(sleeper -> sleeper.door() && sleeper.distance(door.x(u, door.face()), door.floor(), door.z(u, door.face())) < 8).count();
                    }
                    assertThat(beside).as("figures by the wicket of %s", door).isEqualTo(2);
                }
            }
        }
        System.out.printf("%d sleepers in alcoves, %d by doors, %d with something before them%n", alcoves, doors, blocked);
        assertThat(alcoves).isPositive();
        assertThat(doors).isPositive();
        assertThat(blocked).isLessThan((alcoves + doors) / 20 + 1);
    }
}
