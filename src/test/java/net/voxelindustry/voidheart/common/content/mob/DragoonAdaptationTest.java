package net.voxelindustry.voidheart.common.content.mob;

import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation.Kind;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class DragoonAdaptationTest
{
    @Test
    void multiplier_dropsEightPercentPerHit()
    {
        int packed = 0;
        assertThat(DragoonAdaptation.multiplier(packed, Kind.BLADE)).isEqualTo(1);

        packed = DragoonAdaptation.adapt(packed, Kind.BLADE);
        assertThat(DragoonAdaptation.multiplier(packed, Kind.BLADE)).isCloseTo(0.92F, within(1e-6F));

        for (int i = 0; i < 4; i++)
            packed = DragoonAdaptation.adapt(packed, Kind.BLADE);
        assertThat(DragoonAdaptation.multiplier(packed, Kind.BLADE)).isCloseTo(0.6F, within(1e-6F));
    }

    @Test
    void multiplier_stopsAtEightyPercent()
    {
        int packed = 0;
        for (int i = 0; i < 25; i++)
            packed = DragoonAdaptation.adapt(packed, Kind.FIRE);

        assertThat(DragoonAdaptation.count(packed, Kind.FIRE)).isEqualTo(DragoonAdaptation.MAX_HITS);
        assertThat(DragoonAdaptation.multiplier(packed, Kind.FIRE)).isCloseTo(0.2F, within(1e-6F));
    }

    @Test
    void adapt_leavesTheOtherKindsAlone()
    {
        int packed = 0;
        for (int i = 0; i < 10; i++)
            packed = DragoonAdaptation.adapt(packed, Kind.MAGIC);
        packed = DragoonAdaptation.adapt(packed, Kind.BLADE);

        for (var kind : Kind.values())
        {
            int expected = kind == Kind.MAGIC ? 10 : kind == Kind.BLADE ? 1 : 0;
            assertThat(DragoonAdaptation.count(packed, kind)).as(kind.name()).isEqualTo(expected);
        }
    }

    @Test
    void packedCounts_fitEveryKindAtItsCap()
    {
        int packed = 0;
        for (var kind : Kind.values())
            for (int i = 0; i < DragoonAdaptation.MAX_HITS; i++)
                packed = DragoonAdaptation.adapt(packed, kind);

        for (var kind : Kind.values())
            assertThat(DragoonAdaptation.count(packed, kind)).isEqualTo(DragoonAdaptation.MAX_HITS);
    }

    @Test
    void tier_growsAtTheFirstFourthAndEighthHit()
    {
        assertThat(DragoonAdaptation.tier(0)).isZero();
        assertThat(DragoonAdaptation.tier(1)).isEqualTo(1);
        assertThat(DragoonAdaptation.tier(3)).isEqualTo(1);
        assertThat(DragoonAdaptation.tier(4)).isEqualTo(2);
        assertThat(DragoonAdaptation.tier(8)).isEqualTo(3);
        assertThat(DragoonAdaptation.tier(10)).isEqualTo(3);
        assertThat(DragoonAdaptation.grewTier(3, 4)).isTrue();
        assertThat(DragoonAdaptation.grewTier(4, 5)).isFalse();
    }

    @Test
    void itAdaptsByDamageTakenNotByHits()
    {
        float step = DragoonAdaptation.DAMAGE_PER_STEP;
        var small = DragoonAdaptation.absorb(0, Kind.BLADE, 0, step / 4, step);
        assertThat(DragoonAdaptation.count(small.packed(), Kind.BLADE)).as("a sliver of a hit doesn't adapt it").isZero();
        assertThat(small.left()).isCloseTo(step / 4, within(1e-6F));

        var more = DragoonAdaptation.absorb(small.packed(), Kind.BLADE, small.left(), step, step);
        assertThat(DragoonAdaptation.count(more.packed(), Kind.BLADE)).isEqualTo(1);
        assertThat(more.left()).as("the rest carries to the next step").isCloseTo(step / 4, within(1e-6F));

        var heavy = DragoonAdaptation.absorb(0, Kind.EXPLOSION, 0, step * 3, step);
        assertThat(DragoonAdaptation.count(heavy.packed(), Kind.EXPLOSION)).as("a heavy blow counts for what it took").isEqualTo(3);
        assertThat(DragoonAdaptation.count(heavy.packed(), Kind.BLADE)).isZero();
    }

    @Test
    void absorbingStopsAtTheCap()
    {
        var full = DragoonAdaptation.absorb(0, Kind.FIRE, 0, DragoonAdaptation.DAMAGE_PER_STEP * 100, DragoonAdaptation.DAMAGE_PER_STEP);
        assertThat(DragoonAdaptation.count(full.packed(), Kind.FIRE)).isEqualTo(DragoonAdaptation.MAX_HITS);
        assertThat(full.left()).isZero();
    }
}
