package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LamplighterPatternTest
{
    private static final double[][] ROW = { { 0, 0 }, { 10, 0 }, { 20, 0 } };

    @Test
    void itsLampsReachLessAndBurnLowerAsItsRunesBreak()
    {
        assertThat(LamplighterPattern.radius(0)).isEqualTo(LamplighterPattern.RADIUS);
        assertThat(LamplighterPattern.radius(PilgrimRunes.RUNES - 1)).isCloseTo(LamplighterPattern.RADIUS_LEAST, within(1.0E-9));
        assertThat(LamplighterPattern.snuffGap(0)).isEqualTo(LamplighterPattern.SNUFF_GAP);
        assertThat(LamplighterPattern.snuffGap(PilgrimRunes.RUNES - 1)).isEqualTo(LamplighterPattern.SNUFF_GAP_LEAST);
        for (int broken = 1; broken < PilgrimRunes.RUNES; broken++)
        {
            assertThat(LamplighterPattern.radius(broken)).isLessThan(LamplighterPattern.radius(broken - 1));
            assertThat(LamplighterPattern.snuffGap(broken)).isLessThanOrEqualTo(LamplighterPattern.snuffGap(broken - 1));
            assertThat(LamplighterPattern.flame(broken)).isLessThanOrEqualTo(LamplighterPattern.flame(broken - 1));
            // A lit lamp never burns as low as one guttering, so the two never look alike
            assertThat(LamplighterPattern.flame(broken)).isGreaterThan(LamplighterPattern.GUTTERING);
        }
        assertThat(LamplighterPattern.flame(0)).isEqualTo(LamplighterPattern.FULL);
        assertThat(LamplighterPattern.light(LamplighterPattern.OUT)).isZero();
        for (int flame = LamplighterPattern.GUTTERING; flame <= LamplighterPattern.FULL; flame++)
            assertThat(LamplighterPattern.light(flame)).isGreaterThan(LamplighterPattern.light(flame - 1));
    }

    @Test
    void theFloorIsLitOnlyWithinALitLampsReach()
    {
        boolean[] all = { true, true, true };
        double radius = LamplighterPattern.radius(0);
        assertThat(LamplighterPattern.lit(radius - 0.1, 0, ROW, all, 0)).isTrue();
        assertThat(LamplighterPattern.lit(0, radius + 0.1, ROW, all, 0)).isFalse();
        assertThat(LamplighterPattern.beyond(0, 0, ROW, all, 0)).isCloseTo(-radius, within(1.0E-9));
        // Snuff the middle one and the floor round it falls dark, while its neighbours' reach stays
        boolean[] middleOut = { true, false, true };
        assertThat(LamplighterPattern.lit(10, 0, ROW, middleOut, 0)).isFalse();
        assertThat(LamplighterPattern.lit(1, 0, ROW, middleOut, 0)).isTrue();
        // With every lamp out there is no light anywhere
        boolean[] none = { false, false, false };
        assertThat(LamplighterPattern.beyond(0, 0, ROW, none, 0)).isInfinite();
        assertThat(LamplighterPattern.lit(0, 0, ROW, none, 0)).isFalse();
        // Its last runes shrink the light: what was lit at the edge is lit no longer
        double edge = LamplighterPattern.RADIUS - 0.5;
        assertThat(LamplighterPattern.lit(edge, 0, ROW, all, 0)).isTrue();
        assertThat(LamplighterPattern.lit(edge, 0, ROW, all, PilgrimRunes.RUNES - 1)).isFalse();
    }

    @Test
    void itSnuffsTheLitLampNearestWhoeverItAims()
    {
        assertThat(LamplighterPattern.nearestLit(12, 1, ROW, new boolean[] { true, true, true })).isEqualTo(1);
        assertThat(LamplighterPattern.nearestLit(12, 1, ROW, new boolean[] { true, false, true })).isEqualTo(2);
        assertThat(LamplighterPattern.nearestLit(12, 1, ROW, new boolean[] { false, false, false })).isEqualTo(-1);
    }

    @Test
    void aBrokenRuneSnuffsTheLampLightingTheMostOfItsFighters()
    {
        boolean[] all = { true, true, true };
        double[][] fighters = { { 1, 0 }, { 19, 1 }, { 21, -1 } };
        assertThat(LamplighterPattern.mostStoodBy(fighters, ROW, all, 0)).isEqualTo(2);
        // Among lamps lighting as many, the one nearest a fighter
        double[][] two = { { 1, 0 }, { 17, 0 } };
        assertThat(LamplighterPattern.mostStoodBy(two, ROW, all, 0)).isEqualTo(0);
        // One already out is never picked, and with fighters in the dark it still snuffs a lit one
        assertThat(LamplighterPattern.mostStoodBy(fighters, ROW, new boolean[] { true, true, false }, 0)).isEqualTo(0);
        assertThat(LamplighterPattern.mostStoodBy(new double[][] { { 50, 50 } }, ROW, all, 0)).isNotEqualTo(-1);
        assertThat(LamplighterPattern.mostStoodBy(fighters, ROW, new boolean[3], 0)).isEqualTo(-1);
    }

    @Test
    void aLampIsKindledFromBesideItsStand()
    {
        assertThat(LamplighterPattern.atStand(1.2, 1.2, new double[] { 0, 0 })).isTrue();
        assertThat(LamplighterPattern.atStand(2, 0.5, new double[] { 0, 0 })).isFalse();
    }
}
