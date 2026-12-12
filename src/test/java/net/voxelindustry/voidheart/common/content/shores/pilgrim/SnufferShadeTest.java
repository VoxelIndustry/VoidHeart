package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SnufferShadeTest
{
    @Test
    void onlyDarkAtBothFeetAndHeadShades()
    {
        assertThat(SnufferShade.shades(0, 0)).isTrue();
        assertThat(SnufferShade.shades(SnufferShade.DARKEST, SnufferShade.DARKEST)).isTrue();
        assertThat(SnufferShade.shades(SnufferShade.DARKEST + 1, 0)).isFalse();
        assertThat(SnufferShade.shades(0, SnufferShade.DARKEST + 1)).isFalse();
        assertThat(SnufferShade.shades(15, 15)).isFalse();
    }

    @Test
    void anyHunterSeesAShadedCarrierOnlyWithinTheSameFewBlocks()
    {
        // As the game's targeting does: a hunter looks as far as its follow range, scaled by how visible its target is
        for (double followRange : new double[] { 8, 16, 32, 35, 48, 64 })
            assertThat(followRange * SnufferShade.visibility(followRange)).isCloseTo(SnufferShade.SEEN_WITHIN, within(1e-9));
    }

    @Test
    void aHunterLookingNoFurtherThanTheShadeSeesAsUsual()
    {
        assertThat(SnufferShade.visibility(SnufferShade.SEEN_WITHIN)).isEqualTo(1);
        assertThat(SnufferShade.visibility(2)).isEqualTo(1);
        assertThat(SnufferShade.visibility(0)).isEqualTo(1);
    }

    @Test
    void huntersFurtherThanTheShadeLoseTheCarrier()
    {
        double near = SnufferShade.SEEN_WITHIN - 0.1;
        double far = SnufferShade.SEEN_WITHIN + 0.1;
        assertThat(SnufferShade.loses(near * near)).isFalse();
        assertThat(SnufferShade.loses(far * far)).isTrue();
        assertThat(SnufferShade.HUNTED_FROM).isGreaterThan(48);
    }
}
