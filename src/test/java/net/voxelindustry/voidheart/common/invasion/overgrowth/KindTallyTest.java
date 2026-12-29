package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally.Kind;
import net.voxelindustry.voidheart.common.invasion.overgrowth.KindTally.Petal;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** What an overgrowth's kinds count for, the petals they make and the stages they bring it to. */
class KindTallyTest
{
    private static Kind creature(String id)
    {
        return new Kind(id, false);
    }

    private static Kind plant(String id)
    {
        return new Kind(id, true);
    }

    private static KindTally of(int creatures)
    {
        var tally = new KindTally(List.of());
        for (int i = 0; i < creatures; i++)
            tally.take(creature("beast_" + i));
        return tally;
    }

    @Test
    void aCreatureCountsOneAPlantAThirdAndNoneTwice()
    {
        var tally = of(0);
        assertThat(tally.take(creature("cow"))).isTrue();
        assertThat(tally.take(creature("cow"))).isFalse();
        assertThat(tally.kinds()).isEqualTo(1);
        tally.take(plant("poppy"));
        tally.take(plant("poppy"));
        tally.take(plant("fern"));
        assertThat(tally.kinds()).as("two plants are no kind yet").isEqualTo(1);
        tally.take(plant("oak_leaves"));
        assertThat(tally.kinds()).isEqualTo(2);
        assertThat(tally.has(plant("fern"))).isTrue();
    }

    @Test
    void petalsKeepTheOrderTheyWereMadeWholeIn()
    {
        var tally = of(0);
        for (var kind : List.of(plant("poppy"), creature("cow"), plant("fern"), creature("pig"), plant("vine"), creature("bee"), plant("cactus")))
            tally.take(kind);
        assertThat(tally.petals()).containsExactly(new Petal(List.of("cow"), false), new Petal(List.of("pig"), false), new Petal(List.of("poppy", "fern", "vine"), true),
                new Petal(List.of("bee"), false));
        assertThat(KindTally.read(KindTally.write(tally.petals()))).isEqualTo(tally.petals());
        assertThat(KindTally.read(KindTally.write(List.of()))).isEmpty();
        assertThat(new KindTally(tally.taken()).petals()).isEqualTo(tally.petals());
    }

    @Test
    void itsWheelHoldsTwelveThoughItGoesOnTaking()
    {
        var tally = of(20);
        assertThat(tally.petals()).hasSize(KindTally.PETALS);
        assertThat(tally.kinds()).isEqualTo(20);
        assertThat(tally.stage()).isEqualTo(OvergrowthStage.EDEN);
    }

    @Test
    void stagesComeEveryThreeKindsAndReachFurther()
    {
        var before = OvergrowthStage.BLOOM;
        for (int kinds = 0; kinds <= 12; kinds++)
        {
            var stage = of(kinds).stage();
            assertThat(stage.ordinal()).isEqualTo(kinds / 3);
            assertThat(stage.reach).isGreaterThanOrEqualTo(before.reach);
            before = stage;
        }
    }

    @Test
    void leftAloneItComesToTheChoirAndStops()
    {
        assertThat(of(0).unwatched(KindTally.UNWATCHED - 1)).isZero();
        assertThat(of(0).unwatched(KindTally.UNWATCHED * 2L)).isEqualTo(2);
        assertThat(of(4).unwatched(Long.MAX_VALUE)).isEqualTo(5);
        assertThat(of(9).unwatched(Long.MAX_VALUE)).isZero();
        assertThat(of(12).unwatched(Long.MAX_VALUE)).isZero();
        assertThat(of(0).unwatched(-5)).as("a clock set back").isZero();
    }
}
