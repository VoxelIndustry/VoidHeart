package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GustWindTest
{
    @Test
    void reaches_aSquatCylinderAroundTheYoke()
    {
        assertThat(GustWind.reaches(0, 0, 0)).isTrue();
        assertThat(GustWind.reaches(7.9, 0, 0)).isTrue();
        assertThat(GustWind.reaches(6, 1, 6)).isFalse();
        assertThat(GustWind.reaches(0, -GustWind.BELOW, 0)).isTrue();
        assertThat(GustWind.reaches(0, -GustWind.BELOW - 1, 0)).isFalse();
        assertThat(GustWind.reaches(0, GustWind.ABOVE, 0)).isTrue();
        assertThat(GustWind.reaches(0, GustWind.ABOVE + 1, 0)).isFalse();
    }

    @Test
    void push_carriesAboutSixTenthsOfABlockASecond()
    {
        assertThat(GustWind.DRIFT * 20).isCloseTo(0.6, within(0.001));
        double velocity = 0;
        for (int tick = 0; tick < 20; tick++)
            velocity += GustWind.push(velocity, 1, false);
        assertThat(velocity).isCloseTo(GustWind.DRIFT, within(1e-9));
    }

    @Test
    void push_buildsOverAFewTicks()
    {
        assertThat(GustWind.push(0, 1, false)).isLessThan(GustWind.DRIFT);
        assertThat(GustWind.push(GustWind.DRIFT, 1, false)).isZero();
        assertThat(GustWind.push(-0.2, 1, false)).isEqualTo(GustWind.ACCELERATION);
    }

    @Test
    void sneaking_halvesThePush()
    {
        double walking = 0;
        double sneaking = 0;
        for (int tick = 0; tick < 20; tick++)
        {
            walking += GustWind.push(walking, 1, false);
            sneaking += GustWind.push(sneaking, 1, true);
        }
        assertThat(sneaking).isCloseTo(walking / 2, within(1e-9));
    }

    @Test
    void weakWind_pushesLess()
    {
        assertThat(GustWind.push(0, 0, false)).isZero();
        assertThat(GustWind.push(0, 0.5F, false)).isLessThan(GustWind.push(0, 1, false));
    }

    @Test
    void projectiles_driftFurtherThanWalkers()
    {
        double arrow = 0;
        for (int tick = 0; tick < 20; tick++)
            arrow += GustWind.pushProjectile(arrow, 1);
        assertThat(arrow).isGreaterThan(GustWind.DRIFT);
    }

    @Test
    void wallUpwind_shelters_wallDownwindDoesNot()
    {
        var wind = Direction.EAST;
        GustWind.CellTest wallWest = (x, y, z) -> x == -2 && y == 0;
        GustWind.CellTest wallEast = (x, y, z) -> x == 2 && y == 0;
        GustWind.CellTest headHighWest = (x, y, z) -> x == -1 && y == 1;
        GustWind.CellTest farWest = (x, y, z) -> x == -GustWind.SHELTER_REACH - 1;
        assertThat(GustWind.sheltered(wallWest, 0, 0, 0, wind)).isTrue();
        assertThat(GustWind.sheltered(headHighWest, 0, 0, 0, wind)).isTrue();
        assertThat(GustWind.sheltered(wallEast, 0, 0, 0, wind)).isFalse();
        assertThat(GustWind.sheltered(farWest, 0, 0, 0, wind)).isFalse();
    }

    @Test
    void roofOverhead_shelters()
    {
        GustWind.CellTest roof = (x, y, z) -> x == 0 && z == 0 && y == 4;
        GustWind.CellTest high = (x, y, z) -> x == 0 && z == 0 && y == GustWind.ROOF_REACH + 2;
        assertThat(GustWind.sheltered(roof, 0, 0, 0, Direction.NORTH)).isTrue();
        assertThat(GustWind.sheltered(high, 0, 0, 0, Direction.NORTH)).isFalse();
    }
}
