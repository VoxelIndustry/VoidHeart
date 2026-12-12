package net.voxelindustry.voidheart.common.content.underway.convoy;

import net.voxelindustry.voidheart.common.content.underway.convoy.HauntClock.Event;
import net.voxelindustry.voidheart.common.content.underway.convoy.HauntClock.Phase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.ASSEMBLING;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.COMING_APART;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.DARKENING;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.FORM_AT;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.LEAVE_GRACE;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.MEMORY;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.REENTRY_START;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_CLOSE;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_FAR;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WHISTLE_NEAR;
import static org.assertj.core.api.Assertions.assertThat;

class HauntClockTest
{
    private final HauntClock clock = new HauntClock();
    private long now;

    @Test
    void whistlesThenDarkensAMinuteAfterThePlayerComesIn()
    {
        var heard = run(FORM_AT, true, true);
        assertThat(heard).containsExactly(at(WHISTLE_FAR, Event.WHISTLE_FAR), at(WHISTLE_NEAR, Event.WHISTLE_NEAR), at(WHISTLE_CLOSE, Event.WHISTLE_CLOSE), at(FORM_AT, Event.DARKEN));
        assertThat(clock.phase()).isEqualTo(Phase.DARKENING);
    }

    @Test
    void assemblesThenHunts()
    {
        run(FORM_AT, true, true);
        var heard = run(DARKENING + ASSEMBLING, true, true);
        assertThat(heard).containsExactly(at(DARKENING, Event.ASSEMBLE), at(DARKENING + ASSEMBLING, Event.HUNT));
        assertThat(clock.phase()).isEqualTo(Phase.HUNTING);
    }

    @Test
    void holdsOffWhileNoPlaceIsFreeAndWhistlesNowAndThen()
    {
        var heard = run(FORM_AT * 3, true, false);
        assertThat(clock.phase()).isEqualTo(Phase.QUIET);
        assertThat(heard.stream().filter(e -> e.endsWith(Event.WHISTLE_CLOSE.name())).count()).isGreaterThan(2);
        assertThat(heard).noneMatch(e -> e.endsWith(Event.DARKEN.name()));

        assertThat(run(FORM_AT, true, true)).anyMatch(e -> e.endsWith(Event.DARKEN.name()));
    }

    @Test
    void comesApartOnceTheHauntHasBeenEmptyAWhile()
    {
        run(FORM_AT + DARKENING + ASSEMBLING, true, true);
        assertThat(run(LEAVE_GRACE - 1, false, true)).isEmpty();
        run(1, true, true);
        assertThat(clock.phase()).isEqualTo(Phase.HUNTING);

        var heard = run(LEAVE_GRACE + COMING_APART, false, true);
        assertThat(heard).containsExactly(at(LEAVE_GRACE, Event.COME_APART), at(LEAVE_GRACE + COMING_APART, Event.GONE));
        assertThat(clock.phase()).isEqualTo(Phase.QUIET);
    }

    @Test
    void aHauntItJustLeftStartsHalfwayAndOneLeftLongAgoStartsOver()
    {
        run(FORM_AT + DARKENING + ASSEMBLING, true, true);
        run(LEAVE_GRACE + COMING_APART, false, true);

        run(MEMORY / 2, false, true);
        run(1, true, true);
        assertThat(clock.elapsed()).isEqualTo(REENTRY_START + 1);

        run(MEMORY * 2, false, true);
        run(1, true, true);
        assertThat(clock.elapsed()).isEqualTo(1);
    }

    @Test
    void steppingOutDoesNotStartTheMinuteOver()
    {
        run(WHISTLE_NEAR, true, true);
        run(100, false, true);
        run(1, true, true);
        assertThat(clock.elapsed()).isEqualTo(WHISTLE_NEAR + 1);

        run(MEMORY + 1, false, true);
        run(1, true, true);
        assertThat(clock.elapsed()).isEqualTo(1);
    }

    @Test
    void aFieldBanishesItAndTheClockStartsOver()
    {
        run(FORM_AT + DARKENING + ASSEMBLING + 40, true, true);
        assertThat(clock.banish()).isEqualTo(Event.COME_APART);
        var heard = run(COMING_APART, true, true);
        assertThat(heard).containsExactly(at(COMING_APART, Event.GONE));
        assertThat(clock.elapsed()).isZero();
        assertThat(run(WHISTLE_FAR, true, true)).containsExactly(at(WHISTLE_FAR, Event.WHISTLE_FAR));
    }

    @Test
    void aFieldCanBanishItWhileItAssembles()
    {
        run(FORM_AT + DARKENING + 3, true, true);
        assertThat(clock.phase()).isEqualTo(Phase.ASSEMBLING);
        assertThat(clock.banish()).isEqualTo(Event.COME_APART);
        assertThat(clock.banish()).isEqualTo(Event.NONE);
        assertThat(clock.phase()).isEqualTo(Phase.COMING_APART);
    }

    @Test
    void banishedQuietTheClockStartsOverAndForgetsTheEmptiedHaunt()
    {
        run(WHISTLE_NEAR, true, true);
        run(100, false, true);
        assertThat(clock.banish()).isEqualTo(Event.NONE);
        assertThat(clock.elapsed()).isZero();
        run(1, true, true);
        assertThat(clock.elapsed()).isEqualTo(1);
    }

    /** @return what the clock said over that many ticks, each as the tick it came on, counted from 1, and its name */
    private List<String> run(int ticks, boolean inside, boolean canForm)
    {
        var heard = new ArrayList<String>();
        for (int tick = 1; tick <= ticks; tick++)
        {
            var event = clock.tick(inside, canForm, now++);
            if (event != Event.NONE)
                heard.add(at(tick, event));
        }
        return heard;
    }

    private static String at(int tick, Event event)
    {
        return tick + " " + event.name();
    }
}
