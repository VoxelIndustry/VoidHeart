package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PrecentorGateTest
{
    private static int bit(ShoresPilgrim kind)
    {
        return 1 << kind.ordinal();
    }

    @Test
    void theSixFallenLetThrough()
    {
        assertThat(PrecentorGate.passes(PrecentorGate.SIX)).isTrue();
        assertThat(PrecentorGate.passes(PrecentorGate.SIX | bit(ShoresPilgrim.PRECENTOR) | bit(ShoresPilgrim.SEALED))).isTrue();
        assertThat(PrecentorGate.passes(0)).isFalse();
    }

    @Test
    void anyOneOfTheSixUnseenKeepsItDown()
    {
        for (var kind : ShoresPilgrim.SIX)
            assertThat(PrecentorGate.passes(PrecentorGate.SIX & ~bit(kind))).as("without the %s", kind).isFalse();
        assertThat(PrecentorGate.passes(bit(ShoresPilgrim.PRECENTOR) | bit(ShoresPilgrim.SEALED))).isFalse();
    }

    @Test
    void theSealedGrilleLiftsOnceThePrecentorHasFallen()
    {
        var sealed = PrecentorGate.Grille.SEALED;
        assertThat(sealed.passes(bit(ShoresPilgrim.PRECENTOR))).isTrue();
        assertThat(sealed.passes(PrecentorGate.SIX)).isFalse();
        assertThat(sealed.passes(PrecentorGate.SIX | bit(ShoresPilgrim.PRECENTOR))).isTrue();
        assertThat(PrecentorGate.Grille.PRECENTOR.passes(bit(ShoresPilgrim.PRECENTOR))).isFalse();
    }

    @Test
    void aCovenantsFallsCountBetweenThem()
    {
        int first = bit(ShoresPilgrim.WEEPER) | bit(ShoresPilgrim.FERRYMAN) | bit(ShoresPilgrim.LAMPLIGHTER);
        int second = bit(ShoresPilgrim.TALLYMAN) | bit(ShoresPilgrim.ALMONER) | bit(ShoresPilgrim.THURIFER);
        assertThat(PrecentorGate.passes(first)).isFalse();
        assertThat(PrecentorGate.passes(second)).isFalse();
        assertThat(PrecentorGate.passes(first | second)).isTrue();
    }
}
