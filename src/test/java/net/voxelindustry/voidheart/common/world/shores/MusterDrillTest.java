package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class MusterDrillTest
{
    /** How long a pace of the drill must leave to be walked before the next order, at the army's pace back to its post. */
    private static final int WALK = 30;
    /** The most any of the drill may stand off its post, as the ruling asks. */
    private static final int AWAY = 3;

    @Test
    void noneStandsMoreThanThreeBlocksOffItsPost()
    {
        for (int age = -1; age <= MusterDrill.LENGTH; age++)
            assertThat(Math.abs(MusterDrill.at(age).forward())).isLessThanOrEqualTo(AWAY);
    }

    @Test
    void theDrillEndsOnItsPostFacingItsWayAtEase()
    {
        assertThat(MusterDrill.at(MusterDrill.LENGTH - 1)).isEqualTo(MusterDrill.AT_EASE);
        assertThat(MusterDrill.at(-1)).isEqualTo(MusterDrill.AT_EASE);
        assertThat(MusterDrill.at(0)).isEqualTo(MusterDrill.AT_EASE);
    }

    @Test
    void armsArePresentedOnlyOnThePostFacingItsWay()
    {
        boolean presented = false;
        for (int age = 0; age < MusterDrill.LENGTH; age++)
        {
            var step = MusterDrill.at(age);
            if (!step.present())
                continue;
            presented = true;
            assertThat(step.forward()).isZero();
            assertThat(step.about()).isFalse();
        }
        assertThat(presented).isTrue();
    }

    @Test
    void everyPaceAndTurnHasTimeToBeWalkedBeforeTheNextOrder()
    {
        int last = -WALK;
        var previous = MusterDrill.at(0);
        for (int age = 1; age < MusterDrill.LENGTH; age++)
        {
            var step = MusterDrill.at(age);
            boolean moved = step.forward() != previous.forward() || step.about() != previous.about() || step.present() != previous.present();
            if (moved)
            {
                assertThat(age - last).as("order at %d after one at %d", age, last).isGreaterThanOrEqualTo(WALK);
                last = age;
            }
            previous = step;
        }
    }

    @Test
    void itPacesForwardTurnsAboutPacesBackAndTurnsAgain()
    {
        var seen = new java.util.ArrayList<String>();
        var previous = MusterDrill.at(0);
        for (int age = 1; age < MusterDrill.LENGTH; age++)
        {
            var step = MusterDrill.at(age);
            if (step.forward() != previous.forward())
                seen.add(step.forward() > 0 ? "forward" : "back");
            if (step.about() != previous.about())
                seen.add("about");
            if (step.present() && !previous.present())
                seen.add("present");
            previous = step;
        }
        assertThat(seen).containsExactly("forward", "about", "back", "about", "present");
    }

    @Test
    void feetComeDownOnlyWhenHalted()
    {
        int stamps = 0;
        for (int age = 0; age < MusterDrill.LENGTH; age++)
        {
            if (!MusterDrill.stamped(age))
                continue;
            stamps++;
            // The raised foot comes down as the stamp ends, the company standing where it stood a pace's walk before
            assertThat(MusterDrill.at(age - 1).stamp()).isTrue();
            assertThat(MusterDrill.at(age).stamp()).isFalse();
            assertThat(MusterDrill.at(age - WALK / 2).forward()).isEqualTo(MusterDrill.at(age).forward());
        }
        assertThat(stamps).isEqualTo(3);
    }

    @Test
    void theDrumsBeatOnlyThroughTheDrill()
    {
        int beats = 0;
        for (int age = -5; age < MusterDrill.LENGTH + 5; age++)
        {
            if (!MusterDrill.beat(age))
                continue;
            beats++;
            assertThat(age).isBetween(0, MusterDrill.LENGTH - 1);
        }
        assertThat(beats).isGreaterThan(10);
    }

    @Test
    void eachDominionDrillsOnceAClockAtItsOwnTime()
    {
        var starts = new HashSet<Long>();
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            int begun = 0;
            long first = -1;
            for (long time = 0; time < MusterDrill.EVERY; time++)
            {
                if (MusterDrill.age(time, dominion, 0) == 0)
                {
                    begun++;
                    first = time;
                }
            }
            assertThat(begun).isEqualTo(1);
            assertThat(starts.add(first)).isTrue();
        }
    }

    @Test
    void aReviewShiftStartsTheDrillNow()
    {
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            for (long now : new long[] { 0, 17, 123_456_789L })
            {
                long shift = MusterDrill.startingAt(now, dominion);
                assertThat(MusterDrill.age(now, dominion, shift)).isZero();
                assertThat(MusterDrill.age(now + MusterDrill.LENGTH, dominion, shift)).isEqualTo(-1);
            }
        }
    }
}
