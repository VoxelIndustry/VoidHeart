package net.voxelindustry.voidheart.common.world.overworld;

import net.minecraft.util.RandomSource;
import net.voxelindustry.voidheart.common.world.overworld.MonolithRuin.Climate;
import net.voxelindustry.voidheart.common.world.overworld.MonolithRuin.Kind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;

import static org.assertj.core.api.Assertions.assertThat;

class MonolithRuinTest
{
    private static final int MIN = 3;
    private static final int MAX = 6;
    private static final int SAMPLES = 4000;

    @ParameterizedTest
    @EnumSource(Climate.class)
    void everyRuinKeepsToItsBounds(Climate climate)
    {
        var random = RandomSource.create(climate.ordinal());
        for (int i = 0; i < SAMPLES; i++)
        {
            var ruin = MonolithRuin.plan(climate, random, MIN, MAX);
            assertThat(ruin.shown()).as("blocks above ground").isBetween(1, MAX - 1);
            assertThat(ruin.rubble()).isBetween(0, 4);
            switch (ruin.kind())
            {
                case STANDING -> assertThat(ruin.shown()).isBetween(MIN, MAX - 1);
                case BURIED ->
                {
                    assertThat(ruin.sunk()).isBetween(1, 2);
                    assertThat(ruin.shown() + ruin.sunk()).isLessThanOrEqualTo(MAX - 1);
                }
                case TOPPLED ->
                {
                    assertThat(ruin.sunk()).isZero();
                    assertThat(ruin.shown()).as("stump").isBetween(1, 2);
                    assertThat(ruin.fallen()).isBetween(2, MonolithRuin.MAX_FALLEN);
                    assertThat(ruin.fall().getAxis().isHorizontal()).isTrue();
                    assertThat(ruin.shown() + ruin.fallGap() + ruin.fallen()).as("reach").isLessThanOrEqualTo(7);
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Climate.class)
    void everyKindTurnsUpInEveryClimate(Climate climate)
    {
        var counts = count(climate);
        for (var kind : Kind.values())
            assertThat(counts.get(kind)).as(kind + " in " + climate).isGreaterThan(SAMPLES / 8);
    }

    @Test
    void sandBuriesAndWetLandTopples()
    {
        assertThat(count(Climate.SANDY).get(Kind.BURIED)).isGreaterThan(count(Climate.TEMPERATE).get(Kind.BURIED));
        assertThat(count(Climate.WET).get(Kind.TOPPLED)).isGreaterThan(count(Climate.TEMPERATE).get(Kind.TOPPLED));
    }

    private static EnumMap<Kind, Integer> count(Climate climate)
    {
        var counts = new EnumMap<Kind, Integer>(Kind.class);
        for (var kind : Kind.values())
            counts.put(kind, 0);
        var random = RandomSource.create(42);
        for (int i = 0; i < SAMPLES; i++)
            counts.merge(MonolithRuin.plan(climate, random, MIN, MAX).kind(), 1, Integer::sum);
        return counts;
    }
}
