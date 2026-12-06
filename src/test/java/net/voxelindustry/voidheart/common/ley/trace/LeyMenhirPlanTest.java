package net.voxelindustry.voidheart.common.ley.trace;

import net.voxelindustry.voidheart.common.ley.LeyEdge;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LeyMenhirPlanTest
{
    private static final LeyEdge LONG = new LeyEdge(11, 12, -300, 40, 420, 260);
    private static final LeyEdge DIAGONAL = new LeyEdge(21, 22, 100, 100, 500, 520);

    @Test
    void sameEdgeRaisesTheSameStones()
    {
        assertThat(LeyMenhirPlan.along(LONG)).isEqualTo(LeyMenhirPlan.along(LONG));
    }

    @Test
    void stonesFollowTheLineClearOfItsNodes()
    {
        for (var edge : new LeyEdge[] { LONG, DIAGONAL })
        {
            var menhirs = LeyMenhirPlan.along(edge);
            assertThat(menhirs).hasSizeBetween((int) (edge.length() / LeyMenhirPlan.MAX_SPACING) - 2, (int) (edge.length() / LeyMenhirPlan.MIN_SPACING));
            for (var menhir : menhirs)
            {
                // Settled into their chunk, a few blocks off the line at most
                assertThat(edge.distanceSq(menhir.x(), menhir.z())).isLessThanOrEqualTo(6 * 6 * 2);
                assertThat(Math.hypot(menhir.x() - edge.fromX(), menhir.z() - edge.fromZ())).isGreaterThanOrEqualTo((double) LeyMenhirPlan.NODE_CLEARANCE);
                assertThat(Math.hypot(menhir.x() - edge.toX(), menhir.z() - edge.toZ())).isGreaterThanOrEqualTo((double) LeyMenhirPlan.NODE_CLEARANCE);
            }
            for (int i = 1; i < menhirs.size(); i++)
            {
                double gap = Math.hypot(menhirs.get(i).x() - menhirs.get(i - 1).x(), menhirs.get(i).z() - menhirs.get(i - 1).z());
                assertThat(gap).isBetween(LeyMenhirPlan.MIN_SPACING - 12.0, LeyMenhirPlan.MAX_SPACING + 12.0);
            }
        }
    }

    @Test
    void stoneAndAllItLaysStayInItsChunk()
    {
        for (var menhir : LeyMenhirPlan.along(DIAGONAL))
        {
            int chunkX = menhir.x() >> 4;
            int chunkZ = menhir.z() >> 4;
            for (var cell : LeyMenhirPlan.searedPatch(menhir))
            {
                assertThat(cell[0] >> 4).isEqualTo(chunkX);
                assertThat(cell[1] >> 4).isEqualTo(chunkZ);
            }
            if (menhir.fall() != null)
            {
                int tipX = menhir.x() + menhir.fall().getStepX() * menhir.fallen();
                int tipZ = menhir.z() + menhir.fall().getStepZ() * menhir.fallen();
                assertThat(tipX >> 4).isEqualTo(chunkX);
                assertThat(tipZ >> 4).isEqualTo(chunkZ);
                assertThat(menhir.height()).isEqualTo(1);
            }
            else
                assertThat(menhir.height()).isBetween(1, LeyMenhirPlan.MAX_HEIGHT);
        }
    }

    @Test
    void settlingNeverPullsAStoneIntoANodesClearance()
    {
        // Lines leaving nodes at every offset within a chunk and in many directions, the settling pulling stones toward them
        for (int offset = 0; offset < 16; offset++)
        {
            for (int angle = 0; angle < 24; angle++)
            {
                double radians = Math.toRadians(angle * 15);
                var edge = new LeyEdge(offset, angle + 100, offset, offset, offset + (int) (400 * Math.cos(radians)), offset + (int) (400 * Math.sin(radians)));
                for (var menhir : LeyMenhirPlan.along(edge))
                {
                    assertThat(Math.hypot(menhir.x() - edge.fromX(), menhir.z() - edge.fromZ())).isGreaterThanOrEqualTo((double) LeyMenhirPlan.NODE_CLEARANCE);
                    assertThat(Math.hypot(menhir.x() - edge.toX(), menhir.z() - edge.toZ())).isGreaterThanOrEqualTo((double) LeyMenhirPlan.NODE_CLEARANCE);
                }
            }
        }
    }

    @Test
    void shortLinesStayBare()
    {
        assertThat(LeyMenhirPlan.along(new LeyEdge(1, 2, 0, 0, 100, 0))).isEmpty();
    }
}
