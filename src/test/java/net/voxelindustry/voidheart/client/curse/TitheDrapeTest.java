package net.voxelindustry.voidheart.client.curse;

import org.junit.jupiter.api.Test;

import java.util.function.IntBinaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TitheDrapeTest
{
    private static final int FLOOR = 64;

    private static final double BEARER = 0.5;

    // Light from the east at 45 degrees, so the shadow falls west a block for every block of height
    private static final TitheGround WEST = TitheGround.fromLight(1, 1, 0, 0, FLOOR);

    @Test
    void flatGroundLiesWhereTheLightLaysIt()
    {
        var drape = walk((x, z) -> FLOOR);

        for (int x = -8; x <= 0; x++)
        {
            assertThat(drape.surface(x, 0)).isEqualTo(FLOOR);
            assertThat(drape.ascent(x, 0)).isZero();
            assertThat(drape.groundX(x, 0, x + 0.5, 0)).isCloseTo(x + 0.5, within(1.0E-9));
        }
    }

    @Test
    void groundAStepDownTakesTheMaskWithoutAGap()
    {
        var drape = walk((x, z) -> x <= -3 ? FLOOR - 1 : FLOOR);

        assertThat(drape.surface(-3, 0)).isEqualTo(FLOOR - 1);
        assertThat(drape.ascent(-3, 0)).isZero();
        assertThat(drape.groundX(-3, 0, -2.0, 0)).isCloseTo(drape.groundX(-2, 0, -2.0, 0), within(1.0E-9));
    }

    @Test
    void aStepUpIsClimbedByTheLightsSlope()
    {
        var drape = walk((x, z) -> x <= -3 ? FLOOR + 1 : FLOOR);

        assertThat(drape.surface(-3, 0)).isEqualTo(FLOOR + 1);
        assertThat(drape.ascent(-3, 0)).isEqualTo(1);
        // The riser's top edge, climbed from its foot, meets the top it carries on along
        double riserTop = drape.groundX(-2, 0, -2.0, 1);
        assertThat(drape.groundX(-3, 0, -2.0, 0)).isCloseTo(riserTop, within(1.0E-9));
        assertThat(riserTop).isCloseTo(-3, within(1.0E-9));
    }

    @Test
    void aHollowNeitherHangsTheMaskNorLosesIt()
    {
        var drape = walk((x, z) -> x == -4 ? FLOOR - 2 : FLOOR);

        assertThat(drape.surface(-4, 0)).isEqualTo(FLOOR - 2);
        assertThat(drape.ascent(-4, 0)).isZero();
        // Its far wall climbs back the two blocks, and the ground past it carries on from there
        assertThat(drape.ascent(-5, 0)).isEqualTo(2);
        assertThat(drape.surface(-5, 0)).isEqualTo(FLOOR);
    }

    @Test
    void aRidgeKeepsWhatItClimbed()
    {
        var drape = walk((x, z) -> x == -3 ? FLOOR + 1 : FLOOR);

        assertThat(drape.ascent(-3, 0)).isEqualTo(1);
        assertThat(drape.surface(-4, 0)).isEqualTo(FLOOR);
        assertThat(drape.ascent(-4, 0)).isEqualTo(1);
    }

    @Test
    void aWallTallerThanTheClimbStopsIt()
    {
        var drape = walk((x, z) -> x <= -3 ? FLOOR + TitheDrape.CLIMB + 3 : FLOOR);

        assertThat(drape.surface(-3, 0)).isEqualTo(FLOOR + TitheDrape.CLIMB);
        assertThat(drape.open(-3, 0)).isFalse();
        assertThat(drape.open(-2, 0)).isTrue();
    }

    @Test
    void aDropTooDeepLosesTheGround()
    {
        var drape = walk((x, z) -> x <= -3 ? FLOOR - TitheDrape.DROP - 2 : FLOOR);

        assertThat(drape.surface(-3, 0)).isNaN();
        assertThat(drape.surface(-6, 0)).isNaN();
    }

    @Test
    void aWallBehindTheBearerLeavesTheirFloorBe()
    {
        // A room's east wall and roof, the bearer standing inside it
        TitheDrape.Tops tops = (x, y, z) -> y < FLOOR || x == 3 || y == FLOOR + 4 ? y + 1 : Double.NaN;
        var drape = TitheDrape.walk(WEST.withFloor(FLOOR), BEARER, 0.5, -4, -1, 3, 1, tops);

        for (int x = -4; x <= 0; x++)
        {
            assertThat(drape.surface(x, 0)).isEqualTo(FLOOR);
            assertThat(drape.ascent(x, 0)).isZero();
        }
    }

    @Test
    void aSlabIsLainOnAtItsTop()
    {
        TitheDrape.Tops tops = (x, y, z) -> y < FLOOR ? y + 1 : x <= -3 && y == FLOOR ? y + 0.5 : Double.NaN;
        var drape = TitheDrape.walk(WEST.withFloor(FLOOR), BEARER, 0.5, -8, -1, 1, 1, tops);

        assertThat(drape.surface(-3, 0)).isEqualTo(FLOOR + 0.5);
        assertThat(drape.ascent(-3, 0)).isEqualTo(0.5);
    }

    @Test
    void theFloorUnderAJumpIsTheGroundBelow()
    {
        TitheDrape.Tops tops = (x, y, z) -> y < FLOOR ? y + 1 : Double.NaN;

        var found = TitheDrape.surfaceFrom(tops, 0, 0, FLOOR + 1.2, FLOOR + 1.2);

        assertThat(found).isNotNull();
        assertThat(found.top()).isEqualTo(FLOOR);
    }

    private static TitheDrape walk(IntBinaryOperator height)
    {
        TitheDrape.Tops tops = (x, y, z) -> y < height.applyAsInt(x, z) ? y + 1 : Double.NaN;
        return TitheDrape.walk(WEST.withFloor(FLOOR), BEARER, 0.5, -8, -1, 1, 1, tops);
    }
}
