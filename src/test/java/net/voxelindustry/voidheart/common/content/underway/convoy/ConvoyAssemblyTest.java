package net.voxelindustry.voidheart.common.content.underway.convoy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConvoyAssemblyTest
{
    @Test
    void everyPieceIsHomeBeforeTheLegsUnfold()
    {
        for (int segment = 0; segment < ConvoyBalance.SEGMENTS; segment++)
            for (int piece = 0; piece < ConvoyAssembly.PIECES; piece++)
            {
                assertThat(ConvoyAssembly.home(segment, piece, 0)).isZero();
                assertThat(ConvoyAssembly.home(segment, piece, ConvoyAssembly.LEGS_FROM)).isEqualTo(1);
            }
        assertThat(ConvoyAssembly.legs(ConvoyAssembly.LEGS_FROM)).isZero();
        assertThat(ConvoyAssembly.legs(ConvoyBalance.ASSEMBLING)).isEqualTo(1);
        assertThat(ConvoyAssembly.flesh(ConvoyBalance.ASSEMBLING)).isEqualTo(1);
    }

    @Test
    void theHeadFillsBeforeTheTail()
    {
        for (int segment = 1; segment < ConvoyBalance.SEGMENTS; segment++)
            assertThat(ConvoyAssembly.launch(segment, 0)).isGreaterThan(ConvoyAssembly.launch(segment - 1, 0));
    }

    @Test
    void comingApartPlaysTheAssemblyBackwards()
    {
        assertThat(ConvoyAssembly.apart(0)).isEqualTo(ConvoyBalance.ASSEMBLING);
        assertThat(ConvoyAssembly.apart(ConvoyBalance.COMING_APART)).isZero();
        assertThat(ConvoyAssembly.legs(ConvoyAssembly.apart(ConvoyBalance.COMING_APART / 2F))).isZero();
    }

    @Test
    void piecesComeOutOfBothWalls()
    {
        int left = 0;
        for (int segment = 0; segment < ConvoyBalance.SEGMENTS; segment++)
            for (int piece = 0; piece < ConvoyAssembly.PIECES; piece++)
                if (ConvoyAssembly.side(segment, piece) < 0)
                    left++;
        assertThat(left).isBetween(6, 22);
    }
}
