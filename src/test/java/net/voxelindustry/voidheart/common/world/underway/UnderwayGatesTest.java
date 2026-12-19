package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UnderwayGatesTest
{
    private static final long[] SEEDS = { 1L, 1234L, -77L };

    @Test
    void everyStationsLeversReachAGateEachWayAlongItsLines()
    {
        int checked = 0;
        for (long seed : SEEDS)
        {
            for (int x = -10; x <= 10; x++)
            {
                for (int z = -10; z <= 10; z++)
                {
                    var pos = new DistrictPos(x, z);
                    var node = UnderwayNetwork.nodeAt(seed, pos);
                    var gates = UnderwayGates.ofLevers(seed, pos);
                    int expected = switch (node)
                    {
                        case POST -> 0;
                        case STATION -> 2;
                        case HUB -> 4;
                    };
                    assertThat(gates).as("the gates %s's levers reach", pos).hasSize(expected).doesNotHaveDuplicates();
                    for (var gate : gates)
                    {
                        boolean alongX = gate.alongX();
                        int direction = alongX ? net.voxelindustry.voidheart.common.world.daedalus.Compass.EAST : net.voxelindustry.voidheart.common.world.daedalus.Compass.SOUTH;
                        assertThat(UnderwayNetwork.linkFrom(seed, gate.from(), direction)).isEqualTo(UnderwayLink.GATED);
                        assertThat(UnderwayGates.Gate.of(gate.pack())).isEqualTo(gate);
                    }
                    checked += gates.size();
                }
            }
        }
        assertThat(checked).isGreaterThan(500);
    }

    @Test
    void theGatesBoxHoldsExactlyItsBlastGate()
    {
        for (long seed : SEEDS)
        {
            for (int region = -1; region <= 1; region++)
            {
                for (var gate : UnderwayGates.ofLevers(seed, net.voxelindustry.voidheart.common.world.atelier.AtelierSite.ofRegion(seed, region, 0).hub()))
                {
                    var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
                    canvas.reset(gate.from().originX(), gate.from().originZ());
                    UnderwayPlans.paint(seed, canvas);
                    int gateCells = 0;
                    for (int bx = gate.minX() - 1; bx <= gate.maxX() + 1; bx++)
                    {
                        for (int bz = gate.minZ() - 1; bz <= gate.maxZ() + 1; bz++)
                        {
                            for (int by = UnderwayGates.Gate.minY() - 1; by <= UnderwayGates.Gate.maxY() + 1; by++)
                            {
                                boolean inside = bx >= gate.minX() && bx <= gate.maxX() && bz >= gate.minZ() && bz <= gate.maxZ() && by >= UnderwayGates.Gate.minY()
                                                 && by <= UnderwayGates.Gate.maxY();
                                boolean isGate = canvas.get(bx, by, bz) == UnderwayMaterial.GATE;
                                assertThat(isGate).as("whether %s %s %s is the gate %s", bx, by, bz, gate).isEqualTo(inside);
                                if (isGate)
                                    gateCells++;
                            }
                        }
                    }
                    assertThat(gateCells).isEqualTo(2 * 12 * UnderwayGates.ROWS);
                }
            }
        }
    }

    @Test
    void everySignalCabinAndControlRoomHoldsALeverFrame()
    {
        int checked = 0;
        for (long seed : SEEDS)
        {
            for (int x = -8; x <= 8; x++)
            {
                for (int z = -8; z <= 8; z++)
                {
                    var pos = new DistrictPos(x, z);
                    if (UnderwayNetwork.nodeAt(seed, pos) == UnderwayNode.POST || Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    boolean found = false;
                    for (var spot : fort.props())
                    {
                        if (spot.prop() == UnderwayProp.LEVER_FRAME
                            && UnderwayGates.isLeverRoom(fort, fort.frame().x(spot.along(), spot.across()), spot.y(), fort.frame().z(spot.along(), spot.across())))
                            found = true;
                    }
                    assertThat(found).as("whether %s's %s has its levers", pos, fort.node()).isTrue();
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThan(100);
    }

    @Test
    void aGateRisesARowAtATime()
    {
        assertThat(UnderwayGates.rowsRaised(100, 99)).isZero();
        assertThat(UnderwayGates.rowsRaised(100, 100)).isEqualTo(1);
        assertThat(UnderwayGates.rowsRaised(100, 100 + UnderwayGates.TICKS_PER_ROW)).isEqualTo(2);
        assertThat(UnderwayGates.isRisen(100, 100 + UnderwayGates.TICKS_PER_ROW * (UnderwayGates.ROWS - 1))).isTrue();
        assertThat(UnderwayGates.rowsRaised(100, 1_000_000)).isEqualTo(UnderwayGates.ROWS);
    }
}
