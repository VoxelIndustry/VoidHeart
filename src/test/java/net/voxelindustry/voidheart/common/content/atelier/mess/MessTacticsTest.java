package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Situation;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static org.assertj.core.api.Assertions.assertThat;

class MessTacticsTest
{
    private static Situation at(double distance)
    {
        return new Situation(distance, true, 0, LEAP_INTERVAL_MIN, 0, true, true, true, false);
    }

    @Test
    void itCutsCloseHammersAtArmsLengthAndShootsFar()
    {
        assertThat(MessTactics.choose(at(1))).isEqualTo(Action.TWIN_CUT);
        assertThat(MessTactics.choose(new Situation(3, true, 0, LEAP_INTERVAL_MIN, 0, true, true, true, true))).isEqualTo(Action.HAMMER);
        assertThat(MessTactics.choose(new Situation(3, true, 0, LEAP_INTERVAL_MIN, 0, false, true, true, false))).isEqualTo(Action.HAMMER);
        assertThat(MessTactics.choose(at(15))).isEqualTo(Action.ARBALEST);
        assertThat(MessTactics.choose(new Situation(15, true, 0, LEAP_INTERVAL_MIN, 0, true, true, false, false))).isEqualTo(Action.STALKING);
        assertThat(MessTactics.choose(at(6))).isEqualTo(Action.STALKING);
    }

    /** It leaps when its time comes or when its target has kept out of reach, but only onto the star chart; off it the target gets the arbalest. */
    @Test
    void itLeapsOnlyOntoTheChart()
    {
        assertThat(MessTactics.choose(new Situation(6, true, LEAP_INTERVAL_MIN, LEAP_INTERVAL_MIN, 0, true, true, true, false))).isEqualTo(Action.CROUCH);
        assertThat(MessTactics.choose(new Situation(20, true, 0, LEAP_INTERVAL_MIN, LEAP_OUT_OF_REACH, true, true, true, false))).isEqualTo(Action.CROUCH);
        assertThat(MessTactics.choose(new Situation(6, false, LEAP_INTERVAL_MIN, LEAP_INTERVAL_MIN, LEAP_OUT_OF_REACH, true, true, true, false))).isEqualTo(Action.ARBALEST);
        assertThat(MessTactics.choose(new Situation(2, false, 0, LEAP_INTERVAL_MIN, 0, true, true, true, false))).isEqualTo(Action.STALKING);
    }

    @Test
    void itWalksOutFromUnderItsGantryBeforeItLeaps()
    {
        var due = new Situation(10, true, LEAP_INTERVAL_MIN, LEAP_INTERVAL_MIN, LEAP_OUT_OF_REACH, true, true, false, false, false, false, false, true);
        assertThat(MessTactics.choose(due)).isEqualTo(Action.STALKING);
        var near = new Situation(3, true, LEAP_INTERVAL_MIN, LEAP_INTERVAL_MIN, 0, true, true, true, false, false, false, false, true);
        assertThat(MessTactics.choose(near)).as("it steps out rather than cut while a leap is due").isEqualTo(Action.STALKING);
        var out = new Situation(10, true, LEAP_INTERVAL_MIN, LEAP_INTERVAL_MIN, LEAP_OUT_OF_REACH, true, true, false, false, false, false, false, false);
        assertThat(MessTactics.choose(out)).isEqualTo(Action.CROUCH);
    }

    /** Built round, it cuts its way out wherever its target stands, and what it can't cut it leaps out of, its gantry's beam or not. */
    @Test
    void whatIsBuiltInItsWayFallsToItsWeapons()
    {
        assertThat(MessTactics.choose(built(20, true, true, true, 0, false))).as("off the chart").isEqualTo(Action.TWIN_CUT);
        assertThat(MessTactics.choose(built(20, true, false, true, 0, false))).isEqualTo(Action.HAMMER);
        assertThat(MessTactics.choose(built(20, true, false, false, 0, false))).as("while its blades and hammer cool").isEqualTo(Action.ARBALEST);
        assertThat(MessTactics.choose(built(20, true, true, true, LEAP_INTERVAL_MIN, false))).as("under its gantry with a leap due").isEqualTo(Action.TWIN_CUT);
        assertThat(MessTactics.choose(built(20, false, true, true, 0, true))).as("shut in by what doesn't break").isEqualTo(Action.CROUCH);
        assertThat(MessTactics.choose(built(20, true, false, false, 0, true))).as("shut in by what does").isEqualTo(Action.ARBALEST);
    }

    private static Situation built(double distance, boolean barred, boolean cutReady, boolean hammerReady, int sinceLeap, boolean shutIn)
    {
        return new Situation(distance, false, sinceLeap, LEAP_INTERVAL_MIN, 0, cutReady, hammerReady, true, false, false, false, false, true, barred, shutIn);
    }

    @Test
    void itsBladesSweepAnArcInFront()
    {
        // Facing south, yaw 0, so its front is +z
        assertThat(MessTactics.inCut(0, 0, 3)).isTrue();
        assertThat(MessTactics.inCut(0, 3, 1)).isTrue();
        assertThat(MessTactics.inCut(0, 0, -3)).isFalse();
        assertThat(MessTactics.inCut(0, 0, TWIN_CUT_REACH + 0.5)).isFalse();
    }

    /** Two blades over a whole turn: whoever stands in reach is passed twice, half a turn apart, wherever it faces, and no one out of reach. */
    @Test
    void itsSpinPassesEveryoneInReachTwice()
    {
        for (double yaw : new double[] { 0, 73, -160, 540 })
            for (int degrees = 1; degrees < 360; degrees += 7)
            {
                double dx = Math.cos(Math.toRadians(degrees)) * 3, dz = Math.sin(Math.toRadians(degrees)) * 3;
                var passed = new java.util.ArrayList<Integer>();
                for (int tick = 0; tick <= SPIN_TICKS + 2; tick++)
                {
                    if (MessTactics.passedBySpin(yaw, dx, dz, tick))
                        passed.add(tick);
                    assertThat(MessTactics.passedBySpin(yaw, dx * 2, dz * 2, tick)).isFalse();
                }
                assertThat(passed).as("at %d facing %s", degrees, yaw).hasSize(2);
                assertThat(passed.get(1) - passed.get(0)).isEqualTo(SPIN_TICKS / 2);
            }
        // Facing south its right is west, and the right blade goes on from there to its back
        assertThat(MessTactics.passedBySpin(0, -3, -0.5, 1)).isTrue();
        assertThat(MessTactics.passedBySpin(0, -3, 0.5, 1)).isFalse();
    }

    /** Its arbalest hangs on its left, east of it as it faces south, and doesn't reach across to its far right. */
    @Test
    void itsArbalestTurnsOutToItsOwnSide()
    {
        assertThat(MessTactics.inArbalestArc(0, 5, 0)).isTrue();
        assertThat(MessTactics.inArbalestArc(0, 5, -5)).isTrue();
        assertThat(MessTactics.inArbalestArc(0, 0, 5)).isTrue();
        assertThat(MessTactics.inArbalestArc(0, -5, 0)).isFalse();
        assertThat(MessTactics.inArbalestArc(0, -5, -5)).isFalse();
        assertThat(MessTactics.inArbalestArc(90, 0, 5)).as("facing west its left is south").isTrue();
    }

    /** The shot aside is over before the shortest blow it goes with. */
    @Test
    void aShotAsideFitsInsideABlow()
    {
        for (var action : new Action[] { Action.TWIN_CUT, Action.HAMMER })
            assertThat(MessTactics.duration(action, true)).as("%s", action).isGreaterThanOrEqualTo(ARBALEST_AIM + ARBALEST_RECOVER);
    }

    /** The ring rolls out and catches a body on the ground once, as its front passes, and can be jumped. */
    @Test
    void theRingRollsOutToItsRadius()
    {
        assertThat(MessTactics.ringRadius(0)).isZero();
        assertThat(MessTactics.ringRadius(100)).isEqualTo(SHOCKWAVE_RADIUS);
        int caught = 0;
        for (int tick = 0; tick < 20; tick++)
            if (MessTactics.caughtByRing(3, tick))
                caught++;
        assertThat(caught).isBetween(1, 3);
        assertThat(MessTactics.caughtByRing(SHOCKWAVE_RADIUS + 2, 30)).isFalse();
    }

    /** Once the ring has run out and is no longer drawn, landing where it stopped is safe. */
    @Test
    void theRingCatchesNoOneOnceItIsGone()
    {
        int gone = (int) Math.ceil(SHOCKWAVE_RADIUS / SHOCKWAVE_SPEED);
        assertThat(MessTactics.ringShows(gone)).isFalse();
        for (int tick = gone; tick < gone + 10; tick++)
            assertThat(MessTactics.caughtByRing(SHOCKWAVE_RADIUS, tick)).as("%d ticks after the slam", tick).isFalse();
        assertThat(MessTactics.caughtByRing(MessTactics.ringRadius(gone - 1), gone - 1)).isTrue();
    }

    /** Once its core is bare the beam takes the arbalest's place, and while the core vents it neither beams nor leaps. */
    @Test
    void withItsCoreBareItBeamsInsteadOfShooting()
    {
        assertThat(MessTactics.choose(phaseTwo(15, true, 0, true, false))).isEqualTo(Action.BEAM);
        assertThat(MessTactics.choose(phaseTwo(15, true, 0, false, false))).isEqualTo(Action.STALKING);
        assertThat(MessTactics.choose(phaseTwo(15, true, 0, true, true))).isEqualTo(Action.STALKING);
        assertThat(MessTactics.choose(phaseTwo(6, false, 0, true, false))).isEqualTo(Action.BEAM);
        assertThat(MessTactics.choose(phaseTwo(1, true, 0, true, false))).isEqualTo(Action.TWIN_CUT);
        assertThat(MessTactics.choose(phaseTwo(6, true, LEAP_INTERVAL_MIN, true, false))).isEqualTo(Action.CROUCH);
        assertThat(MessTactics.choose(phaseTwo(6, true, LEAP_INTERVAL_MIN, true, true))).isEqualTo(Action.STALKING);
    }

    @Test
    void withItsCoreBareEveryWindupIsAFifthShorter()
    {
        for (var action : new Action[] { Action.TWIN_CUT, Action.SPIN_CUT, Action.HAMMER, Action.CROUCH })
        {
            int full = MessTactics.windup(action, false);
            assertThat(MessTactics.windup(action, true)).as("%s", action).isEqualTo(Math.round(full * PHASE_TWO_WINDUP)).isLessThan(full);
            assertThat(MessTactics.duration(action, true)).as("%s", action).isEqualTo(MessTactics.duration(action) - full + MessTactics.windup(action, true));
        }
    }

    @Test
    void theChestOpensWithinTheOpening()
    {
        assertThat(MessTactics.chestOpen(0)).isZero();
        assertThat(MessTactics.chestOpen(CHEST_OPENS_FROM + CHEST_OPEN_TICKS)).isEqualTo(1);
        assertThat(CHEST_OPENS_FROM + CHEST_OPEN_TICKS).isLessThanOrEqualTo(OPENING_TICKS);
    }

    private static Situation phaseTwo(double distance, boolean onFloor, int sinceLeap, boolean beamReady, boolean venting)
    {
        return new Situation(distance, onFloor, sinceLeap, LEAP_INTERVAL_MIN, 0, true, true, true, false, true, beamReady, venting);
    }

    @Test
    void aLeapArcsUpAndBackDown()
    {
        assertThat(MessTactics.leapHeight(0)).isZero();
        assertThat(MessTactics.leapHeight(1)).isZero();
        assertThat(MessTactics.leapHeight(0.5)).isEqualTo(LEAP_APEX);
    }

    /** Its core is bare only while it beams, vents, is wedged after a leap or kneels to open its chest; the rest of the time its iris shuts. */
    @Test
    void baresItsCoreOnlyInItsWindows()
    {
        for (var action : Action.values())
        {
            boolean window = action == Action.BEAM || action == Action.WEDGED || action == Action.OPENING;
            assertThat(MessTactics.baresCore(action, false)).as("%s", action).isEqualTo(window);
            assertThat(MessTactics.baresCore(action, true)).as("%s venting", action).isTrue();
        }
        float iris = 0;
        for (int tick = 0; tick < AtelierBalance.IRIS_TICKS; tick++)
            iris = MessTactics.iris(iris, true);
        assertThat(iris).isCloseTo(1, org.assertj.core.api.Assertions.within(1E-4F));
        for (int tick = 0; tick <= AtelierBalance.IRIS_TICKS; tick++)
            iris = MessTactics.iris(iris, false);
        assertThat(iris).isZero();
    }

    /** An action is saved by its place in the list, so those already in saves keep theirs. */
    @Test
    void savedActionsKeepTheirPlaces()
    {
        assertThat(Action.DORMANT.ordinal()).isZero();
        assertThat(Action.RETURNING.ordinal()).isEqualTo(11);
        assertThat(Action.STIRRING.ordinal()).isEqualTo(12);
        assertThat(Action.SPIN_CUT.ordinal()).isEqualTo(13);
    }

    /** With its target kept near, it chains blow on blow: three, five once its core is bare, never the hammer twice running, the last a hammer. */
    @Test
    void itChainsItsBlowsWhileItsTargetKeepsNear()
    {
        assertThat(chain(3, false)).containsExactly(Action.TWIN_CUT, Action.TWIN_CUT, Action.HAMMER);
        assertThat(chain(3, true)).containsExactly(Action.TWIN_CUT, Action.TWIN_CUT, Action.HAMMER, Action.TWIN_CUT, Action.HAMMER);
        assertThat(chain(1, true)).as("too near for the hammer").containsOnly(Action.TWIN_CUT).hasSize(CHAIN_MOST_BARE);
        assertThat(chain(CHAIN_REACH + 1, true)).as("its target got away").hasSize(1);
    }

    private static java.util.List<Action> chain(double distance, boolean coreOpen)
    {
        var struck = new java.util.ArrayList<Action>();
        for (var next = Action.TWIN_CUT; next != Action.STALKING; next = MessTactics.follow(next, struck.size() - 1, distance, true, coreOpen, false))
            struck.add(next);
        return struck;
    }

    @Test
    void aChainEndsOffTheChartOrInASpin()
    {
        assertThat(MessTactics.follow(Action.TWIN_CUT, 0, 2, false, true, false)).isEqualTo(Action.STALKING);
        assertThat(MessTactics.follow(Action.TWIN_CUT, 0, 2, true, true, true)).isEqualTo(Action.SPIN_CUT);
        assertThat(MessTactics.follow(Action.SPIN_CUT, 1, 2, true, true, true)).isEqualTo(Action.STALKING);
        assertThat(MessTactics.isBackhand(0)).isFalse();
        assertThat(MessTactics.isBackhand(1)).isTrue();
    }

    /** A linked blow winds up quicker than a first, but both of a cut's blades are through before the next may start. */
    @Test
    void linkedBlowsComeQuickerAndNeverCutTheLastShort()
    {
        for (boolean bare : new boolean[] { false, true })
            for (var action : new Action[] { Action.TWIN_CUT, Action.HAMMER })
            {
                assertThat(MessTactics.windup(action, bare, true)).isLessThan(MessTactics.windup(action, bare, false));
                for (boolean linked : new boolean[] { false, true })
                {
                    int at = MessTactics.linksAt(action, bare, linked);
                    assertThat(at).isLessThanOrEqualTo(MessTactics.duration(action, bare, linked));
                    assertThat(at).isGreaterThan(MessTactics.windup(action, bare, linked) + (action == Action.TWIN_CUT ? TWIN_CUT_SECOND_BLADE : 0));
                }
            }
    }
}
