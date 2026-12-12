package net.voxelindustry.voidheart.common.content.abomination;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReincarnationRulesTest
{
    private static ReincarnationRules.Candidate<String> body(String id, FrameSize size, double distance, boolean answers)
    {
        return new ReincarnationRules.Candidate<>(id, size, distance, answers);
    }

    @Test
    void pick_takesTheNearestMediumOrLargeBodyOfTheirs()
    {
        var picked = ReincarnationRules.pick(List.of(
                body("far large", FrameSize.LARGE, 15, true),
                body("near medium", FrameSize.MEDIUM, 6, true),
                body("nearer small", FrameSize.SMALL, 2, true),
                body("nearest stranger", FrameSize.LARGE, 1, false)));
        assertThat(picked).contains("near medium");
    }

    @Test
    void pick_reachesTwentyBlocksAndNoFurther()
    {
        assertThat(ReincarnationRules.pick(List.of(body("edge", FrameSize.LARGE, 20, true)))).contains("edge");
        assertThat(ReincarnationRules.pick(List.of(body("past", FrameSize.LARGE, 20.01, true)))).isEmpty();
    }

    @Test
    void pick_findsNothingWithOnlySmallBodies()
    {
        assertThat(ReincarnationRules.pick(List.of(body("small", FrameSize.SMALL, 1, true)))).isEmpty();
        assertThat(ReincarnationRules.pick(List.<ReincarnationRules.Candidate<String>>of())).isEmpty();
    }
}
