package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WoundsTest
{
    @Test
    void woundsOpenAsAnIronGolemCracks()
    {
        assertThat(Wounds.stage(100, 100)).isZero();
        assertThat(Wounds.stage(75, 100)).isZero();
        assertThat(Wounds.stage(74, 100)).isEqualTo(1);
        assertThat(Wounds.stage(49, 100)).isEqualTo(2);
        assertThat(Wounds.stage(24, 100)).isEqualTo(3);
        assertThat(Wounds.stage(0, 100)).isEqualTo(Wounds.DEEPEST);
    }

    @Test
    void aBodyWithNoHealthToSpeakOfShowsNoWounds()
    {
        assertThat(Wounds.stage(0, 0)).isZero();
    }

    @Test
    void platesAreKeptOnceLaid()
    {
        int patched = Wounds.patchedAfter(0, 40, 100);
        assertThat(patched).isEqualTo(2);
        assertThat(Wounds.patchedAfter(patched, 90, 100)).isEqualTo(2);
        assertThat(Wounds.patchedAfter(patched, 10, 100)).isEqualTo(3);
    }
}
