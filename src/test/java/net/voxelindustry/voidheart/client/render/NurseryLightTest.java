package net.voxelindustry.voidheart.client.render;

import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.client.render.star.NurseryLight;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NurseryLightTest
{
    @Test
    void itFallsOnlyOnWhatLooksTowardTheMouth()
    {
        assertThat(NurseryLight.all()).hasSizeBetween(40, 600).allSatisfy(strip ->
        {
            var at = strip.corners();
            assertThat(strip.level()).isBetween(0.1F, 1F);
            var normal = strip.face().getUnitVec3i();
            // Wound counter-clockwise seen from outside
            float[] a = { at[3] - at[0], at[4] - at[1], at[5] - at[2] }, b = { at[6] - at[3], at[7] - at[4], at[8] - at[5] };
            float out = (a[1] * b[2] - a[2] * b[1]) * normal.getX() + (a[2] * b[0] - a[0] * b[2]) * normal.getY() + (a[0] * b[1] - a[1] * b[0]) * normal.getZ();
            assertThat(out).isPositive();
            float toward = 0;
            for (int corner = 0; corner < 4; corner++)
                toward -= at[corner * 3] * normal.getX() + at[corner * 3 + 1] * normal.getY() + at[corner * 3 + 2] * normal.getZ();
            assertThat(toward).isPositive();
        });
    }

    @Test
    void itReachesTheLanceAndFallsAlikeOnEverySide()
    {
        assertThat(NurseryLight.all()).anyMatch(strip -> strip.face() == Direction.DOWN && strip.height() > 4.4F);
        for (var side : Direction.Plane.HORIZONTAL)
            assertThat(NurseryLight.all().stream().filter(strip -> strip.face() == side).count())
                    .isEqualTo(NurseryLight.all().stream().filter(strip -> strip.face() == Direction.NORTH).count());
    }
}
