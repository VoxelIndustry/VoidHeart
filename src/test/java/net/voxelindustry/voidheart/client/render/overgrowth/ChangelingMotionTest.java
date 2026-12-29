package net.voxelindustry.voidheart.client.render.overgrowth;

import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingRules;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ChangelingMotionTest
{
    @Test
    void theBudIsDrawnBackBeforeTheBlowAndThrustOutAfter()
    {
        var walking = ChangelingMotion.of(Mood.WALKING, Mood.WALKING, 100);
        var drawn = ChangelingMotion.of(Mood.WALKING, Mood.ROUSED, ChangelingRules.WIND_UP_TICKS);
        assertThat(drawn.drawn()).isPositive();
        assertThat(drawn.petals()).isGreaterThan(walking.petals() * 2);
        assertThat(ChangelingMotion.of(Mood.ROUSED, Mood.WALKING, 2).drawn()).isNegative();
        assertThat(ChangelingMotion.of(Mood.ROUSED, Mood.WALKING, 40)).isEqualTo(walking);
    }

    @Test
    void noMoodStartsWithAJump()
    {
        for (var from : Mood.values())
            for (var mood : Mood.values())
            {
                // Only a kneeling one is ever cut, and nothing follows that
                if (from == Mood.CUT || mood == Mood.CUT && from != Mood.KNEELING)
                    continue;
                var before = ChangelingMotion.of(from, from, 1000);
                var after = ChangelingMotion.of(from, mood, 0);
                assertThat(after.lid()).as(from + " to " + mood).isCloseTo(before.lid(), within(0.01F));
                assertThat(after.drawn()).isCloseTo(before.drawn(), within(0.01F));
                assertThat(after.leans()).isCloseTo(before.leans(), within(0.01F));
                assertThat(after.slump()).isCloseTo(before.slump(), within(0.01F));
                assertThat(after.kneels()).isCloseTo(before.kneels(), within(0.01F));
                assertThat(after.lies()).isCloseTo(before.lies(), within(0.01F));
            }
    }

    @Test
    void whoeverATreeBearsLiesDownWithItsBudShutAndGetsUpOnceCut()
    {
        var borne = ChangelingMotion.of(Mood.WALKING, Mood.BORNE, 100);
        assertThat(borne.lies()).isEqualTo(1);
        assertThat(borne.lid()).isZero();
        assertThat(ChangelingMotion.of(Mood.BORNE, Mood.DROOPING, 100).slump()).isEqualTo(1);
        var cut = ChangelingMotion.of(Mood.DROOPING, Mood.CUT, 0);
        assertThat(cut.lies()).isEqualTo(1);
        assertThat(cut.kneels()).isZero();
        assertThat(ChangelingMotion.of(Mood.DROOPING, Mood.CUT, ChangelingRules.FALL_TICKS).lies()).isZero();
    }

    @Test
    void aCutPlantIsGoneAndItsHostAwakeByTheEnd()
    {
        var end = ChangelingMotion.of(Mood.KNEELING, Mood.CUT, ChangelingRules.FALL_TICKS);
        assertThat(end.kneels()).isZero();
        assertThat(end.fall().dropped()).isEqualTo(1);
        assertThat(end.fall().rooted()).isZero();
        assertThat(end.fall().woken()).isEqualTo(1);
        assertThat(end.fall().shut()).isFalse();
        // Its eyes open, blink once and stay open
        int turns = 0;
        for (int ticks = 1; ticks <= ChangelingRules.FALL_TICKS; ticks++)
            if (ChangelingMotion.Fall.at(ticks).shut() != ChangelingMotion.Fall.at(ticks - 1).shut())
                turns++;
        assertThat(turns).isEqualTo(3);
    }
}
