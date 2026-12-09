package net.voxelindustry.voidheart.common.content.cathedral;

import net.voxelindustry.voidheart.common.content.cathedral.CantorChant.Stage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CantorChantTest
{
    @Test
    void aPhrase_callsHoldsAnswersAndRests_inThatOrder()
    {
        Stage last = null;
        var order = new java.util.ArrayList<Stage>();
        for (int tick = 0; tick < CantorChant.PHRASE_TICKS; tick++)
        {
            var stage = CantorChant.stageAt(tick);
            if (stage != last)
                order.add(stage);
            last = stage;
        }
        assertThat(order).containsExactly(Stage.CALL, Stage.HELD, Stage.ANSWER, Stage.REST);
        assertThat(CantorChant.stageAt(CantorChant.PHRASE_TICKS)).isEqualTo(Stage.CALL);
        assertThat(CantorChant.stageAt(-1)).isEqualTo(Stage.REST);
    }

    @Test
    void progress_runsFromNothingToNearlyAll_withinEachStage()
    {
        assertThat(CantorChant.progress(0)).isZero();
        assertThat(CantorChant.progress(CantorChant.CALL_TICKS - 1)).isCloseTo(1, within(0.05F));
        assertThat(CantorChant.progress(CantorChant.CALL_TICKS)).isZero();
        assertThat(CantorChant.progress(CantorChant.CALL_TICKS + CantorChant.HELD_TICKS / 2)).isCloseTo(0.5F, within(0.01F));
    }

    @Test
    void theAnswer_isGatheredOnce_aPhrase_asItBegins()
    {
        int gathers = 0;
        for (int tick = 0; tick < CantorChant.PHRASE_TICKS * 3; tick++)
        {
            if (CantorChant.gathersAt(tick))
            {
                gathers++;
                assertThat(CantorChant.stageAt(tick)).isEqualTo(Stage.ANSWER);
                assertThat(CantorChant.stageAt(tick - 1)).isEqualTo(Stage.HELD);
            }
        }
        assertThat(gathers).isEqualTo(3);
    }

    @Test
    void onlyABlowDuringTheHeldNote_breaksTheLine_andNotWhileItIsBroken()
    {
        for (int tick = 0; tick < CantorChant.PHRASE_TICKS; tick++)
            assertThat(CantorChant.breaks(tick, 0)).as("tick %d", tick).isEqualTo(CantorChant.stageAt(tick) == Stage.HELD);
        assertThat(CantorChant.breaks(CantorChant.CALL_TICKS, 30)).isFalse();
        assertThat(CantorChant.ties(30)).isFalse();
        assertThat(CantorChant.ties(0)).isTrue();
    }

    @Test
    void afterABreak_itRestsAndCallsBeforeItCanBeAnsweredAgain()
    {
        int tick = CantorChant.afterBreak();
        assertThat(CantorChant.stageAt(tick)).isEqualTo(Stage.REST);
        // The answer comes back a whole call and held note later, after the line has stayed broken for its while
        int untilAnswer = 0;
        while (!CantorChant.gathersAt(tick + untilAnswer))
            untilAnswer++;
        assertThat(untilAnswer).isGreaterThanOrEqualTo(CantorChant.BROKEN_TICKS);
    }

    @Test
    void aBlow_isSharedEvenly_theCantorTakingOnePartLikeEachAnswerer()
    {
        assertThat(CantorChant.share(12, 0)).isEqualTo(12);
        assertThat(CantorChant.share(12, 2)).isEqualTo(4);
        assertThat(CantorChant.share(12, 5)).isEqualTo(2);
        assertThat(CantorChant.share(12, -3)).isEqualTo(12);
    }

    @Test
    void aLitRack_carriesItsVoiceFarther()
    {
        assertThat(CantorChant.earshot(true)).isGreaterThan(CantorChant.earshot(false));
    }
}
