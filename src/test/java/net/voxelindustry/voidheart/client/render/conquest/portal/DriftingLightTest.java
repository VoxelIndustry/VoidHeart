package net.voxelindustry.voidheart.client.render.conquest.portal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DriftingLightTest
{
    private static final float[] CORE = { 2.5F, 2.5F };

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 5, 13 })
    void eachComesOutOfTheOpeningAndEndsInItsCore(int shard)
    {
        var out = DriftingLight.at(shard, 0, 2, 5, CORE);
        assertThat(Math.abs(out.x)).isLessThan(2);
        assertThat(out.y).isBetween(0.5F, 4.5F);
        assertThat(out.z).isZero();

        float farthest = 0;
        for (float along = 0.01F; along <= 1; along += 0.01F)
        {
            var at = DriftingLight.at(shard, along, 2, 5, CORE);
            assertThat(at.z).isPositive();
            farthest = Math.max(farthest, at.z);
        }
        assertThat(farthest).isBetween(1.5F, 3.2F);

        var in = DriftingLight.at(shard, 1, 2, 5, CORE);
        assertThat(in.x).isCloseTo(CORE[0], org.assertj.core.data.Offset.offset(0.01F));
        assertThat(DriftingLight.size(1)).isZero();
        assertThat(DriftingLight.size(0.5F)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = { 4, 8, 14 })
    void theyComeOneAfterAnotherAndAllAreDoneWhileTheTableStillShowsIt(int shards)
    {
        assertThat(DriftingLight.along(0, 1)).isNegative();
        assertThat(DriftingLight.over(shards, 5)).isFalse();
        assertThat(DriftingLight.over(shards, 23)).isTrue();
    }
}
