package net.voxelindustry.voidheart.common.ley.anchor;

import net.voxelindustry.voidheart.common.ley.anchor.AnchorPlaza.Paving;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AnchorPlazaTest
{
    private static final int NODES = 500;

    @Test
    void sameNodeLaysTheSamePlaza()
    {
        assertThat(AnchorPlaza.plan(1234L)).isEqualTo(AnchorPlaza.plan(1234L));
        assertThat(AnchorPlaza.plan(1234L)).isNotEqualTo(AnchorPlaza.plan(1235L));
    }

    @Test
    void anchorStandsOnPolishedStoneAndNothingStandsBesideIt()
    {
        for (long node = 0; node < NODES; node++)
        {
            for (var cell : AnchorPlaza.plan(node))
            {
                assertThat(cell.dx() * cell.dx() + cell.dz() * cell.dz()).isLessThanOrEqualTo((AnchorPlaza.RADIUS + 1) * (AnchorPlaza.RADIUS + 1));
                if (Math.abs(cell.dx()) <= 1 && Math.abs(cell.dz()) <= 1)
                    assertThat(cell.paving()).as("round the foot of node " + node).isEqualTo(Paving.POLISHED);
                if (cell.stump() > 0)
                {
                    assertThat(Math.abs(cell.dx())).isEqualTo(AnchorPlaza.STUMP_OFFSET);
                    assertThat(Math.abs(cell.dz())).isEqualTo(AnchorPlaza.STUMP_OFFSET);
                    assertThat(cell.stump()).isBetween(1, AnchorPlaza.MAX_STUMP);
                }
            }
            assertThat(AnchorPlaza.plan(node)).filteredOn(cell -> cell.dx() == 0 && cell.dz() == 0).hasSize(1);
        }
    }

    @Test
    void pavingThinsTowardTheRim()
    {
        int inner = 0;
        int rim = 0;
        for (long node = 0; node < NODES; node++)
        {
            for (var cell : AnchorPlaza.plan(node))
            {
                double distance = Math.sqrt(cell.dx() * cell.dx() + cell.dz() * cell.dz());
                if (cell.stump() > 0)
                    continue;
                if (distance > 1.5 && distance <= 2.5)
                    inner++;
                else if (distance > 3.5)
                    rim++;
            }
        }
        // The inner ring is kept at 90%, the rim at 30%, stump spots aside
        assertThat(inner / (double) NODES / ring(1.5, 2.5)).isBetween(0.85, 0.95);
        assertThat(rim / (double) NODES / ring(3.5, AnchorPlaza.RADIUS + 0.5)).isBetween(0.2, 0.4);
    }

    private static int ring(double from, double to)
    {
        int cells = 0;
        for (int dx = -AnchorPlaza.RADIUS; dx <= AnchorPlaza.RADIUS; dx++)
        {
            for (int dz = -AnchorPlaza.RADIUS; dz <= AnchorPlaza.RADIUS; dz++)
            {
                double distance = Math.sqrt(dx * dx + dz * dz);
                boolean stumpSpot = Math.abs(dx) == AnchorPlaza.STUMP_OFFSET && Math.abs(dz) == AnchorPlaza.STUMP_OFFSET;
                if (distance > from && distance <= to && !stumpSpot)
                    cells++;
            }
        }
        return cells;
    }
}
