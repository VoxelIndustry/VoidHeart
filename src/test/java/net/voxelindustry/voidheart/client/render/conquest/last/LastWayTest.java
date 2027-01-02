package net.voxelindustry.voidheart.client.render.conquest.last;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LastWayTest
{
    @Test
    void comesFromAfarAndGlidesForwardAlwaysToRestWithoutAJolt()
    {
        double was = 0;
        for (int tick = -LastWay.FALLS + 1; tick <= LastWay.GLIDES + 20; tick++)
        {
            double pace = LastWay.eye(tick).z() - LastWay.eye(tick - 1).z();
            assertThat(pace).as("pace at " + tick).isGreaterThanOrEqualTo(0);
            if (tick > 40)
                assertThat(Math.abs(pace - was)).as("jolt at " + tick).isLessThan(0.02);
            else if (tick > 1)
                assertThat(pace).as("the fall slows at " + tick).isLessThan(was + 0.05);
            was = pace;
        }
        assertThat(was).isZero();
        assertThat(LastWay.eye(-LastWay.FALLS).z()).isLessThan(-1000);
    }

    @Test
    void theSeatIsThereBeforeItsHall()
    {
        assertThat(LastWay.seat(-LastWay.FALLS)).isEqualTo(1);
        assertThat(LastWay.hall(0)).isZero();
        assertThat(LastWay.eye(0).z()).isLessThan(-5);
        assertThat(LastWay.hall(40)).isEqualTo(1);
        assertThat(LastWay.eye(-20).pitch()).as("it lies straight ahead from afar").isBetween(-0.5, 1.5);
    }

    @Test
    void writesItsLineALetterAtATime()
    {
        assertThat(LastWay.letter(0, LastWay.SAYS, LastWay.SAYS)).isZero();
        assertThat(LastWay.letter(0, LastWay.SAYS, LastWay.SAYS + 10)).isEqualTo(1);
        assertThat(LastWay.letter(20, LastWay.SAYS, LastWay.SAYS + 10)).isZero();
        assertThat(LastWay.letter(45, LastWay.SAYS_MORE, LastWay.SAID)).as("all of it is there by the time it counts as said").isEqualTo(1);
        assertThat(LastWay.letter(0, LastWay.SAYS, LastWay.ENDS)).isZero();
    }

    @Test
    void stopsShortOfTheStepsUnderTheSeatItLooksUpAt()
    {
        var stopped = LastWay.eye(LastWay.GLIDES);
        assertThat(stopped.z()).isLessThan(HallPlan.SEAT_Z - 20);
        assertThat(stopped.y()).isBetween(1.5, (double) HallPlan.DAIS_TOP);
        assertThat(stopped.pitch()).isPositive();
    }

    @Test
    void windowsGoOutOneByOneTheMiddleOneLastAndTheSeatAfterThem()
    {
        for (int pane = 0; pane < 5; pane++)
        {
            assertThat(LastWay.pane(pane, 0)).isZero();
            assertThat(LastWay.pane(pane, LastWay.DARKENS)).isEqualTo(1);
            assertThat(LastWay.pane(pane, LastWay.ENDS)).isZero();
            assertThat(LastWay.pane(2, LastWay.DARKENS + 24)).isEqualTo(1);
        }
        int out = LastWay.DARKENS;
        while (LastWay.pane(2, out) > 0)
            out++;
        assertThat(LastWay.seat(out)).isGreaterThan(0.5F);
        assertThat(LastWay.seat(LastWay.ENDS)).isZero();
    }

    @Test
    void saysAllOfItBeforeItDarkens()
    {
        assertThat(LastWay.GLIDES).isLessThan(LastWay.SAYS);
        assertThat(LastWay.SAYS).isLessThan(LastWay.SAYS_MORE);
        assertThat(LastWay.SAYS_MORE).isLessThan(LastWay.SAID);
        assertThat(LastWay.SAID).isLessThan(LastWay.DARKENS);
    }
}
