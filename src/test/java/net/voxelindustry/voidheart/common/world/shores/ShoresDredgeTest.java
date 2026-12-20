package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class ShoresDredgeTest
{
    @Test
    void aGrapnelIsInTheDriftOnlyPastTheLandAndUnderTheStrand()
    {
        assertThat(ShoresDredge.inDrift(ShoresTerrain.NONE, ShoresTerrain.STRAND_TOP - ShoresDredge.SINK_BELOW - 0.5)).isTrue();
        assertThat(ShoresDredge.inDrift(ShoresTerrain.NONE, ShoresTerrain.STRAND_TOP)).isFalse();
        assertThat(ShoresDredge.inDrift(ShoresTerrain.STRAND_TOP, ShoresTerrain.STRAND_TOP - 20)).isFalse();
    }

    @Test
    void aStretchOfTheDriftSpansItsWidthEachWay()
    {
        assertThat(ShoresDredge.spot(0, 0)).isEqualTo(ShoresDredge.spot(ShoresDredge.SPOT - 1, ShoresDredge.SPOT - 1));
        assertThat(ShoresDredge.spot(-1, 0)).isNotEqualTo(ShoresDredge.spot(0, 0));
        assertThat(ShoresDredge.spot(0, -1)).isNotEqualTo(ShoresDredge.spot(0, 0));
        assertThat(ShoresDredge.spot(-1, -1)).isEqualTo(ShoresDredge.spot(-ShoresDredge.SPOT, -ShoresDredge.SPOT));
    }

    @Test
    void itCatchesAFewSecondsAfterSinkingInFromEveryKindOfWorld()
    {
        var origins = EnumSet.noneOf(TakenOrigin.class);
        for (long tide = 0; tide < 400; tide++)
        {
            long hash = ShoresDredge.hash(42, tide, ShoresDredge.spot((int) tide * 7, 0));
            assertThat(ShoresDredge.biteAfter(hash)).isBetween(ShoresDredge.BITE_LEAST, ShoresDredge.BITE_MOST);
            assertThat(ShoresDredge.keep(hash, 5)).isBetween(1, ShoresDredge.KEEP_MOST);
            assertThat(ShoresDredge.keep(hash, 0)).isZero();
            origins.add(ShoresDredge.origin(hash));
        }
        assertThat(origins.size()).isGreaterThan(TakenOrigin.values().length / 2);
    }

    @Test
    void theSameStretchOnTheSameTideCatchesTheSame()
    {
        long hash = ShoresDredge.hash(7, 12, ShoresDredge.spot(100, 20));
        assertThat(hash).isEqualTo(ShoresDredge.hash(7, 12, ShoresDredge.spot(101, 21)));
        assertThat(hash).isNotEqualTo(ShoresDredge.hash(7, 13, ShoresDredge.spot(100, 20)));
    }
}
