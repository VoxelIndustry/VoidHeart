package net.voxelindustry.voidheart.common.curse;

import net.voxelindustry.voidheart.common.curse.StrainSense.Stage;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StrainSenseTest
{
    private static final int BEARS = 45;

    @Test
    void staysClearWellUnderWhatThePlayerBears()
    {
        assertThat(StrainSense.stage(0, BEARS)).isEqualTo(Stage.CLEAR);
        assertThat(StrainSense.stage(BEARS - CorruptionBalance.STRAIN_NEAR_MARGIN - 1, BEARS)).isEqualTo(Stage.CLEAR);
        assertThat(StrainSense.stage(0, 5)).isEqualTo(Stage.CLEAR);
    }

    @Test
    void nearsWithinTheMarginAndPassesOnlyBeyondWhatIsBorne()
    {
        assertThat(StrainSense.stage(BEARS - CorruptionBalance.STRAIN_NEAR_MARGIN, BEARS)).isEqualTo(Stage.NEAR);
        assertThat(StrainSense.stage(BEARS, BEARS)).isEqualTo(Stage.NEAR);
        assertThat(StrainSense.stage(BEARS + 1, BEARS)).isEqualTo(Stage.PAST);
    }

    @Test
    void aClimbThroughTheVoidWhispersNearThenPastOnce()
    {
        var heard = walk(0, BEARS + 20, 1);
        assertThat(heard).containsExactly(StrainSense.NEAR_KEY, StrainSense.PAST_KEY);
    }

    @Test
    void fadingBackUnderWhispersEasedOnceAndNothingMoreOnTheWayDown()
    {
        var heard = walk(BEARS + 20, 0, -1);
        assertThat(heard).containsExactly(StrainSense.EASED_KEY);
    }

    @Test
    void aGaugeWaveringOnTheLineWhispersOnlyOnce()
    {
        var stage = StrainSense.stage(BEARS, BEARS);
        var heard = new ArrayList<String>();
        for (int i = 0; i < 20; i++)
        {
            int level = i % 2 == 0 ? BEARS + 1 : BEARS;
            var next = StrainSense.settle(stage, level, BEARS);
            var key = StrainSense.whisper(stage, next);
            if (key != null)
                heard.add(key);
            stage = next;
        }
        assertThat(heard).containsExactly(StrainSense.PAST_KEY);
    }

    @Test
    void bearingMoreWhilePastEasesWithoutTheGaugeMoving()
    {
        var next = StrainSense.settle(Stage.PAST, 50, 65);
        assertThat(next).isEqualTo(Stage.CLEAR);
        assertThat(StrainSense.whisper(Stage.PAST, next)).isEqualTo(StrainSense.EASED_KEY);
    }

    @Test
    void aProxyGivingOutWhispersPastAtOnce()
    {
        var next = StrainSense.settle(Stage.CLEAR, 50, 45);
        assertThat(StrainSense.whisper(Stage.CLEAR, next)).isEqualTo(StrainSense.PAST_KEY);
    }

    @Test
    void nearEndsTwoPointsUnderWhereItBeganAndWarnsAgainOnReturn()
    {
        int nearFrom = BEARS - CorruptionBalance.STRAIN_NEAR_MARGIN;
        var stage = StrainSense.settle(Stage.CLEAR, nearFrom, BEARS);
        assertThat(stage).isEqualTo(Stage.NEAR);
        assertThat(StrainSense.settle(stage, nearFrom - CorruptionBalance.STRAIN_SLACK + 1, BEARS)).isEqualTo(Stage.NEAR);
        stage = StrainSense.settle(stage, nearFrom - CorruptionBalance.STRAIN_SLACK, BEARS);
        assertThat(stage).isEqualTo(Stage.CLEAR);
        assertThat(StrainSense.whisper(stage, StrainSense.settle(stage, nearFrom, BEARS))).isEqualTo(StrainSense.NEAR_KEY);
    }

    @Test
    void pastEndsTwoPointsUnderWhatIsBorne()
    {
        assertThat(StrainSense.settle(Stage.PAST, BEARS - CorruptionBalance.STRAIN_SLACK + 1, BEARS)).isEqualTo(Stage.PAST);
        assertThat(StrainSense.settle(Stage.PAST, BEARS - CorruptionBalance.STRAIN_SLACK, BEARS)).isEqualTo(Stage.NEAR);
    }

    @Test
    void smallCapacitiesSettleBackToClearOnceCorruptionIsGone()
    {
        for (int bears : new int[] { 0, 1, 10 })
        {
            var past = StrainSense.settle(Stage.CLEAR, bears + 1, bears);
            assertThat(past).as("bearing %s", bears).isEqualTo(Stage.PAST);
            var gone = StrainSense.settle(past, 0, bears);
            assertThat(gone).as("bearing %s", bears).isEqualTo(Stage.CLEAR);
            assertThat(StrainSense.whisper(past, gone)).isEqualTo(StrainSense.EASED_KEY);
            assertThat(StrainSense.whisper(gone, StrainSense.settle(gone, bears + 1, bears))).isEqualTo(StrainSense.PAST_KEY);
        }
        assertThat(StrainSense.settle(Stage.NEAR, 0, 10)).isEqualTo(Stage.CLEAR);
    }

    private static List<String> walk(int from, int to, int step)
    {
        var stage = StrainSense.stage(from, BEARS);
        var heard = new ArrayList<String>();
        for (int level = from; level != to + step; level += step)
        {
            var next = StrainSense.settle(stage, level, BEARS);
            var key = StrainSense.whisper(stage, next);
            if (key != null)
                heard.add(key);
            stage = next;
        }
        return heard;
    }
}
