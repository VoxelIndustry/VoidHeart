package net.voxelindustry.voidheart.common.content.palatine.forge;

import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.State;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ForgeRulesTest
{
    private static final double PLAYER_STEP = 0.21;

    @Test
    void takesHisWeaponsUpInTurnUntilAllAreBroken()
    {
        var arsenal = Arsenal.FULL;
        float floor = 1;
        for (var weapon : Weapon.values())
        {
            assertEquals(weapon, arsenal.next());
            assertTrue(arsenal.floor() < floor, "the least health he keeps falls with each weapon broken");
            floor = arsenal.floor();
            arsenal = arsenal.tempered(weapon);
            assertEquals(State.WARP, arsenal.state(weapon));
            assertEquals(weapon, arsenal.next(), "an improved weapon is still the one he uses");
            arsenal = arsenal.with(weapon, State.BROKEN);
            assertEquals(State.BROKEN, arsenal.tempered(weapon).state(weapon), "nothing mends a broken weapon");
        }
        assertNull(arsenal.next());
        assertEquals(0, arsenal.left());
        assertEquals(0, arsenal.floor(), "with nothing left he may be slain");
        assertEquals(arsenal, new Arsenal(arsenal.packed()));
    }

    @Test
    void breakingAWeaponIsWithinReachOfTheNextFloor()
    {
        // What must be struck from him at the anvil can't be more than lies between two floors, or it would take more than one weapon's worth
        for (int n = 1; n < FLOORS.length; n++)
        {
            float above = n + 1 < FLOORS.length ? FLOORS[n + 1] : 1;
            assertTrue(above - FLOORS[n] > BREAKS_AT, "floor " + n);
        }
    }

    @Test
    void eachRingPassesASpotOnce()
    {
        for (var phase : new ForgePhase[] { ForgePhase.TEMPER, ForgePhase.STOMP, ForgePhase.SMITE })
        {
            var rings = StrokeRings.of(phase);
            int blows = 0, passes = 0;
            for (int tick = 0; tick < 400; tick++)
            {
                blows += rings.strikes(tick) ? 1 : 0;
                passes += rings.passes(tick, 9.3) ? 1 : 0;
                assertFalse(rings.passes(tick, RING_REACH + 1));
            }
            assertEquals(rings.count(), blows, phase + "'s blows");
            assertEquals(rings.count(), passes, phase + "'s rings over one spot");
        }
        assertEquals(0, StrokeRings.of(ForgePhase.STRIDE).count());
    }

    @Test
    void aJumpClearsARingAndOneMayLandBeforeTheNext()
    {
        // A player is over a slab's height for about nine ticks of a jump, and a ring's band is over them for one or two
        assertTrue(StrokeRings.of(ForgePhase.TEMPER).every() >= 14);
        assertTrue(StrokeRings.of(ForgePhase.STOMP).every() >= 14);
        assertTrue(RING_SPEED > PLAYER_STEP * 2, "a ring can't be ridden outward");
    }

    @Test
    void theScytheGoesOverEverybodyInItsWayOnceAndNoOneBehindHim()
    {
        for (int round = -120; round <= 120; round += 5)
            assertTrue(told(ForgePhase.REAP, round) >= 1, "the sweep misses at " + round);
        assertEquals(0, told(ForgePhase.REAP, 180), "behind him the sweep is safe");
        for (int round = -180; round < 180; round += 5)
            assertTrue(told(ForgePhase.GATHER, round) >= 1, "the full circle misses at " + round);
        for (int tick = 0; tick <= REAP_WINDUP; tick++)
            assertFalse(ForgeForms.reaps(ForgePhase.REAP, tick, 0), "nothing tells before it moves");
    }

    private static int told(ForgePhase phase, double round)
    {
        int told = 0;
        for (int tick = 0; tick < 120; tick++)
            told += ForgeForms.reaps(phase, tick, round) ? 1 : 0;
        return told;
    }

    @Test
    void whatHeHoldsNeverJumps()
    {
        check(ForgePhase.WORK, null, WORK_EVERY * 2);
        check(ForgePhase.TEMPER, null, TEMPER_TICKS);
        check(ForgePhase.TAKE, Weapon.NEEDLE, TAKE_TICKS);
        check(ForgePhase.LUNGE, Weapon.NEEDLE, LUNGE_EACH * LUNGES);
        check(ForgePhase.UNSEAM, Weapon.NEEDLE, UNSEAM_TICKS);
        check(ForgePhase.REAP, Weapon.SCYTHE, REAP_WINDUP + REAP_TICKS + REAP_REST);
        check(ForgePhase.GATHER, Weapon.SCYTHE, GATHER_WINDUP + GATHER_TICKS + GATHER_REST);
        check(ForgePhase.RAISE, Weapon.SCYTHE, RAISE_TICKS);
        check(ForgePhase.THROW, Weapon.PIKE, THROW_TICKS);
        check(ForgePhase.VOLLEY, Weapon.REPEATER, VOLLEY_WINDUP + VOLLEY_EVERY * VOLLEY_BOLTS);
        check(ForgePhase.CINCH, Weapon.REPEATER, CINCH_TICKS);
        check(ForgePhase.SMITE, null, SMITE_TICKS);
        check(ForgePhase.FLURRY, null, FLURRY_EACH * FLURRY_BLOWS + FLURRY_REST);
    }

    private static void check(ForgePhase phase, Weapon weapon, int ticks)
    {
        var last = ForgeForms.hold(phase, weapon, 0);
        for (double tick = 0.25; tick <= ticks; tick += 0.25)
        {
            var now = ForgeForms.hold(phase, weapon, tick);
            assertTrue(now.reach() > 0 && now.height() > 0, phase + " holds nothing below the floor");
            assertTrue(Math.abs(now.up() - last.up()) < 25 && Math.abs(now.round() - last.round()) < 25 && Math.abs(now.height() - last.height()) < 0.6,
                    phase + " jumps at " + tick + ": " + last + " to " + now);
            last = now;
        }
    }

    @Test
    void theUnfinishedArmGoesOutAndComesBack()
    {
        assertEquals(0, ForgeForms.grasp(GRASP_WINDUP - 1));
        assertEquals(1, ForgeForms.grasp(GRASP_WINDUP + GRASP_TICKS), 1e-6);
        assertEquals(0, ForgeForms.grasp(GRASP_WINDUP + GRASP_TICKS + GRASP_REST), 1e-6);
        assertEquals(0, ForgeForms.leap(0));
        assertEquals(LEAP_HIGH, ForgeForms.leap(0.5), 1e-6);
        assertEquals(0, ForgeForms.leap(1), 1e-6);
    }
}
