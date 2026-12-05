package net.voxelindustry.voidheart.common.content.rune;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuneHeftTest
{
    @Test
    void againstItsHolderARuneIsBorneEasilyWeighsOnThemOrIsBeyondThem()
    {
        assertThat(RuneText.heft(5, 45)).isEqualTo("bear_easily");
        assertThat(RuneText.heft(35, 45)).isEqualTo("bear_on_you");
        assertThat(RuneText.heft(45, 45)).isEqualTo("bear_on_you");
        assertThat(RuneText.heft(46, 45)).isEqualTo("bear_beyond");
    }

    @Test
    void withNoHolderKnownItReadsByItsOwnWeight()
    {
        assertThat(RuneText.heft(0, 0)).isEqualTo("none");
        assertThat(RuneText.heft(RuneBalance.HEFT_LIGHT, 0)).isEqualTo("light");
        assertThat(RuneText.heft(RuneBalance.HEFT_HEAVY, 0)).isEqualTo("heavy");
        assertThat(RuneText.heft(RuneBalance.HEFT_HEAVY + 1, 0)).isEqualTo("grave");
    }
}
