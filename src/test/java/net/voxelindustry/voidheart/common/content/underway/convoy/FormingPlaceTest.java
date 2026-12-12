package net.voxelindustry.voidheart.common.content.underway.convoy;

import net.voxelindustry.voidheart.common.content.underway.convoy.FormingPlace.Walker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.BODY_LENGTH;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_FARTHEST;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_LEAST;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_NEAREST;
import static org.assertj.core.api.Assertions.assertThat;

class FormingPlaceTest
{
    private static final int LENGTH = 200;

    @Test
    void formsAheadOfThePlayerWithinTheBand()
    {
        int place = FormingPlace.pick(free(LENGTH), List.of(new Walker(100, 1))).orElseThrow();
        assertThat(place - 100).isBetween(FORM_NEAREST, FORM_FARTHEST);

        place = FormingPlace.pick(free(LENGTH), List.of(new Walker(100, -1))).orElseThrow();
        assertThat(100 - place).isBetween(FORM_NEAREST, FORM_FARTHEST);
    }

    @Test
    void neverFormsUnderAField()
    {
        var covered = free(LENGTH);
        for (int block = 110; block < LENGTH; block++)
            covered[block] = true;
        int place = FormingPlace.pick(covered, List.of(new Walker(100, 1))).orElseThrow();
        assertThat(place + BODY_LENGTH / 2).isLessThan(110);
        assertThat(100 - place).isBetween(FORM_NEAREST, FORM_FARTHEST);
    }

    @Test
    void inAShortHauntItFormsAsFarAsItCanButNeverTooNear()
    {
        int place = FormingPlace.pick(free(40), List.of(new Walker(2, 1))).orElseThrow();
        assertThat(place).isGreaterThanOrEqualTo(2 + FORM_LEAST);
        assertThat(place + BODY_LENGTH / 2).isLessThanOrEqualTo(40);

        assertThat(FormingPlace.pick(free(40), List.of(new Walker(20, 1)))).isEmpty();
    }

    @Test
    void needsRoomForItsWholeBody()
    {
        var covered = free(LENGTH);
        for (int block = 0; block < LENGTH; block += BODY_LENGTH - 1)
            covered[block] = true;
        assertThat(FormingPlace.pick(covered, List.of(new Walker(0, 1)))).isEmpty();
        assertThat(FormingPlace.pick(free(BODY_LENGTH - 1), List.of())).isEmpty();
    }

    @Test
    void keepsAwayFromEveryPlayer()
    {
        var walkers = List.of(new Walker(20, 1), new Walker(60, 1), new Walker(100, -1));
        int place = FormingPlace.pick(free(LENGTH), walkers).orElseThrow();
        for (var walker : walkers)
            assertThat(Math.abs(place - walker.along())).isGreaterThanOrEqualTo(FORM_NEAREST);
    }

    private static boolean[] free(int length)
    {
        return new boolean[length];
    }
}
