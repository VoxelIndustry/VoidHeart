package net.voxelindustry.voidheart.client.render.daedalus;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

class WrithingFoldShapeTest
{
    /** A player against the wall, its middle at its half width off the face. */
    private static final double HALF_WIDE = 0.3;
    private static final double HALF_TALL = 0.9;
    private static final double DEPTH     = 0.3;

    private static WrithingFoldShape.Params folded(int strikes, double settle)
    {
        return new WrithingFoldShape.Params(HALF_WIDE, HALF_TALL, DEPTH, 1, 1, settle, strikes, 0);
    }

    private static WrithingFoldShape.Params rippling(double ripple)
    {
        return new WrithingFoldShape.Params(HALF_WIDE, HALF_TALL, DEPTH, ripple, 0, 0, 0, 0);
    }

    private static final double LIP_ACROSS = HALF_WIDE + WrithingFoldShape.MARGIN + WrithingFoldShape.LIP * 0.75;

    @Test
    void theFoldStandsPastTheCreaturesMiddleAroundAFlatMouth()
    {
        var params = folded(0, 0);
        double lip = DEPTH * WrithingFoldShape.OVER;
        assertThat(lip).isGreaterThan(DEPTH);
        assertThat(WrithingFoldShape.height(0, 0, params)).isZero();
        assertThat(WrithingFoldShape.height(HALF_WIDE - 0.05, 0.5, params)).isZero();
        assertThat(WrithingFoldShape.height(LIP_ACROSS, 0, params)).isCloseTo(lip, offset(1e-9));
        assertThat(WrithingFoldShape.height(-LIP_ACROSS, 0, params)).isCloseTo(lip, offset(1e-9));
        assertThat(WrithingFoldShape.height(0, HALF_TALL + WrithingFoldShape.MARGIN + WrithingFoldShape.LIP * 0.75, params)).isCloseTo(lip, offset(1e-9));
    }

    @Test
    void itSinksBackIntoTheFaceAtItsReach()
    {
        var params = folded(0, 0);
        assertThat(WrithingFoldShape.height(WrithingFoldShape.reachAcross(HALF_WIDE), 0, params)).isZero();
        assertThat(WrithingFoldShape.height(0, WrithingFoldShape.reachUp(HALF_TALL), params)).isZero();
        assertThat(WrithingFoldShape.height(0, -WrithingFoldShape.reachUp(HALF_TALL), rippling(1))).isZero();
        assertThat(WrithingFoldShape.height(WrithingFoldShape.reachAcross(HALF_WIDE), 0, rippling(1))).isZero();
    }

    @Test
    void theRippleRisesWithTheContact()
    {
        double near = HALF_WIDE + WrithingFoldShape.MARGIN + 0.1;
        assertThat(WrithingFoldShape.height(near, 0, rippling(0))).isZero();
        double half = WrithingFoldShape.height(near, 0, rippling(0.5));
        double full = WrithingFoldShape.height(near, 0, rippling(1));
        assertThat(half).isPositive();
        assertThat(full).isCloseTo(half * 2, offset(1e-9));
        assertThat(full).isLessThanOrEqualTo(WrithingFoldShape.RIPPLE_HEIGHT);
    }

    @Test
    void blowsSlackenTheFoldAndLettingGoSinksIt()
    {
        double whole = WrithingFoldShape.height(LIP_ACROSS, 0, folded(0, 0));
        double struck = WrithingFoldShape.height(LIP_ACROSS, 0, folded(3, 0));
        assertThat(struck).isCloseTo(whole * (1 - 3 * WrithingFoldShape.LOOSEN), offset(1e-9));
        assertThat(WrithingFoldShape.height(LIP_ACROSS, 0, folded(0, 0.5))).isCloseTo(whole / 2, offset(1e-9));
        assertThat(WrithingFoldShape.height(LIP_ACROSS, 0, folded(0, 1))).isZero();
    }

    @Test
    void neverSinksIntoTheWall()
    {
        for (double across = -1.5; across <= 1.5; across += 1 / 16.0)
        {
            for (double up = -2; up <= 2; up += 1 / 16.0)
            {
                for (double time = 0; time < 60; time += 7)
                {
                    assertThat(WrithingFoldShape.height(across, up, new WrithingFoldShape.Params(HALF_WIDE, HALF_TALL, DEPTH, 1, 0.5, 0, 2, time)))
                            .isGreaterThanOrEqualTo(0);
                }
            }
        }
    }

    @Test
    void coversTheFaceWholeAndFadesAtItsEdge()
    {
        var params = folded(0, 0);
        assertThat(WrithingFoldShape.alpha(0, 0, params)).isEqualTo(1);
        assertThat(WrithingFoldShape.alpha(LIP_ACROSS, 0, params)).isEqualTo(1);
        double edge = HALF_WIDE + WrithingFoldShape.MARGIN + WrithingFoldShape.LIP + WrithingFoldShape.SKIRT;
        assertThat(WrithingFoldShape.alpha(edge, 0, params)).isZero();
        assertThat(WrithingFoldShape.alpha(edge - WrithingFoldShape.EDGE / 2, 0, params)).isCloseTo(0.5F, offset(1e-6F));
    }

    @Test
    void showsOnlyOnceItHasRisenOrFolded()
    {
        assertThat(WrithingFoldShape.alpha(LIP_ACROSS, 0, rippling(0))).isZero();
        assertThat(WrithingFoldShape.alpha(LIP_ACROSS, 0, rippling(WrithingFoldShape.PRESENCE))).isEqualTo(1);
        assertThat(WrithingFoldShape.alpha(LIP_ACROSS, 0, folded(0, 1))).isZero();
    }

    @Test
    void theRippleRunsTheTextureInRingsAndTheFoldDrawsItIn()
    {
        assertThat(WrithingFoldShape.flow(LIP_ACROSS, 0, rippling(0))).isZero();
        double most = 0;
        for (double time = 0; time < 30; time++)
            most = Math.max(most, Math.abs(WrithingFoldShape.flow(LIP_ACROSS, 0, new WrithingFoldShape.Params(HALF_WIDE, HALF_TALL, DEPTH, 1, 0, 0, 0, time))));
        assertThat(most).isGreaterThan(1).isLessThanOrEqualTo(WrithingFoldShape.FLOW_TEXELS);

        // Folded, the lip's texture is drawn toward the mouth, less after each blow and not at all once it lets go
        assertThat(WrithingFoldShape.flow(LIP_ACROSS, 0, folded(0, 0))).isCloseTo(-WrithingFoldShape.PULL_TEXELS, offset(1e-9));
        assertThat(WrithingFoldShape.flow(LIP_ACROSS, 0, folded(2, 0))).isCloseTo(-WrithingFoldShape.PULL_TEXELS * (1 - 2 * WrithingFoldShape.LOOSEN), offset(1e-9));
        assertThat(WrithingFoldShape.flow(LIP_ACROSS, 0, folded(0, 1))).isZero();
    }

    @Test
    void outOfTheMouthPointsAwayFromTheCreature()
    {
        var params = folded(0, 0);
        assertThat(WrithingFoldShape.outward(LIP_ACROSS, 0, params)).containsExactly(new double[]{1, 0}, offset(1e-6));
        assertThat(WrithingFoldShape.outward(-LIP_ACROSS, 0, params)).containsExactly(new double[]{-1, 0}, offset(1e-6));
        assertThat(WrithingFoldShape.outward(0, HALF_TALL + 0.3, params)).containsExactly(new double[]{0, 1}, offset(1e-6));
    }
}
