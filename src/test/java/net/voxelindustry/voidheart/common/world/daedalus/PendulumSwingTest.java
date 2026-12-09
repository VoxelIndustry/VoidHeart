package net.voxelindustry.voidheart.common.world.daedalus;

import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.Foe;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.Phase;
import net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.State;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.ALONG_X;
import static net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.ALONG_Z;
import static org.junit.jupiter.api.Assertions.*;

class PendulumSwingTest
{
    /** A well 14 across, as a three-cell atrium's, with six walkways over its floor. */
    private static final DaedalusPendulum.Well WELL = new DaedalusPendulum.Well(5, 5, 18, 18, 54, 1, List.of(9, 17, 25, 33, 41, 49), 4);
    /** A well 22 by 6, as a four by two atrium's. */
    private static final DaedalusPendulum.Well LONG = new DaedalusPendulum.Well(5, 5, 26, 10, 30, 1, List.of(9, 17, 25), 4);
    private static final int MAX_TICKS = 2000;

    /** Stands a foe on a walkway: past the well's edge toward a side along an axis, two blocks out from the rail. */
    private static Foe foeOn(DaedalusPendulum.Well well, int floor, int axis, int side)
    {
        double along = well.centre(axis) + side * (well.half(axis) + 1.5);
        double across = well.centre(1 - axis);
        double y = well.floors().get(floor) + 1;
        return axis == ALONG_X ? PendulumSwing.foeAt(well, along, y, across) : PendulumSwing.foeAt(well, across, y, along);
    }

    /** Steps until a phase begins, collecting the phases passed through. */
    private static State until(State state, DaedalusPendulum.Well well, Foe foe, Phase wanted, List<Phase> passed)
    {
        for (int tick = 0; tick < MAX_TICKS; tick++)
        {
            var next = PendulumSwing.step(state, well, foe);
            if (next.phase() != state.phase() || next.ticks() == 0 && state.ticks() > 0)
                passed.add(next.phase());
            state = next;
            if (state.phase() == wanted && state.ticks() == 0)
                return state;
        }
        throw new AssertionError("Never reached " + wanted + " through " + passed);
    }

    @Test
    void atEitherEndItsFeetHangJustOverTheWalkwayAndItsBodyStaysInTheWell()
    {
        for (var well : List.of(WELL, LONG))
        {
            for (int axis : new int[] { ALONG_X, ALONG_Z })
            {
                for (int floor = 0; floor < well.floors().size(); floor++)
                {
                    double length = PendulumSwing.chain(well, axis, floor);
                    for (int sample = -20; sample <= 20; sample++)
                    {
                        double[] at = PendulumSwing.at(well, axis, floor, sample / 20.0);
                        assertTrue(Math.abs(at[0]) + PendulumSwing.WIDTH / 2 <= well.half(axis), "Out of the well at " + sample + " over floor " + floor);
                        assertTrue(at[1] > well.groundY() + 1, "Under the atrium's floor at " + sample + " over floor " + floor);
                        double top = at[1] + PendulumSwing.HEIGHT;
                        assertEquals(length, Math.hypot(at[0], PendulumSwing.anchorY(well) - top), 1.0E-9, "Its chain stretched at " + sample);
                    }
                    for (int side : new int[] { -1, 1 })
                    {
                        double[] end = PendulumSwing.at(well, axis, floor, side);
                        assertEquals(PendulumSwing.endFeet(well, floor), end[1], 1.0E-9);
                        assertEquals(side * PendulumSwing.reach(well, axis), end[0], 1.0E-9);
                    }
                }
            }
        }
    }

    @Test
    void itDrawsBackFromItsFoeTellsSwingsAndLashesTheWalkwayItStandsOn()
    {
        var foe = foeOn(WELL, 2, ALONG_X, 1);
        assertTrue(foe.onWalkway());
        assertEquals(2, foe.floor());
        var passed = new ArrayList<Phase>();
        var state = until(State.resting(ALONG_X, 2), WELL, foe, Phase.LASH, passed);
        assertEquals(List.of(Phase.RISE, Phase.TELL, Phase.SWING, Phase.LASH), passed);
        assertEquals(1, state.side(), "It lashed the wrong end");

        double along = WELL.centreX() + WELL.halfX() + 1.5;
        double y = WELL.floors().get(2) + 1;
        var zone = PendulumSwing.lashZone(WELL, ALONG_X, 1, 2);
        assertTrue(PendulumSwing.inLash(zone, along - 0.3, y, WELL.centreZ() - 0.3, along + 0.3, y + 1.8, WELL.centreZ() + 0.3), "Its foe isn't swept");
        // Against the wall too, and to the side of its plane, but not beyond its arms nor on the walkway across the well or another floor
        double wall = WELL.maxX() + 1 + WELL.ring() - 0.3;
        assertTrue(PendulumSwing.inLash(zone, wall - 0.3, y, WELL.centreZ() + 2, wall + 0.29, y + 1.8, WELL.centreZ() + 2.6));
        assertFalse(PendulumSwing.inLash(zone, along - 0.3, y, WELL.centreZ() + 3, along + 0.3, y + 1.8, WELL.centreZ() + 3.6));
        double across = WELL.centreX() - WELL.halfX() - 1.5;
        assertFalse(PendulumSwing.inLash(zone, across - 0.3, y, WELL.centreZ() - 0.3, across + 0.3, y + 1.8, WELL.centreZ() + 0.3));
        assertFalse(PendulumSwing.inLash(zone, along - 0.3, y - 8, WELL.centreZ() - 0.3, along + 0.3, y - 6.2, WELL.centreZ() + 0.3));

        double[] shove = PendulumSwing.shove(ALONG_X, 1);
        assertTrue(shove[0] < 0 && shove[1] > 0 && shove[2] == 0, "Not shoved toward the well");
    }

    @Test
    void whileItsFoeStaysItStrikesEachEndInTurn()
    {
        var foe = foeOn(WELL, 0, ALONG_Z, -1);
        var passed = new ArrayList<Phase>();
        var state = until(State.resting(ALONG_Z, 0), WELL, foe, Phase.LASH, passed);
        assertEquals(-1, state.side());
        var sides = new ArrayList<Integer>();
        for (int strike = 0; strike < 4; strike++)
        {
            state = until(state, WELL, foe, Phase.BEAT, new ArrayList<>());
            var after = new ArrayList<Phase>();
            state = until(state, WELL, foe, Phase.LASH, after);
            assertEquals(List.of(Phase.TELL, Phase.SWING, Phase.LASH), after, "Not straight back across");
            sides.add(state.side());
        }
        assertEquals(List.of(1, -1, 1, -1), sides);
    }

    @Test
    void itWinchesToItsFoesWalkwayAndTurnsToItsPlaneFromTheMiddle()
    {
        var foe = foeOn(WELL, 4, ALONG_Z, 1);
        var passed = new ArrayList<Phase>();
        var state = State.resting(ALONG_X, 1);
        var winch = PendulumSwing.step(state, WELL, foe);
        assertEquals(Phase.WINCH, winch.phase());
        assertEquals(4, winch.toFloor());
        assertEquals(3 * PendulumSwing.WINCH_PER_FLOOR, PendulumSwing.duration(winch, WELL));
        state = until(winch, WELL, foe, Phase.TELL, passed);
        assertEquals(List.of(Phase.TURN, Phase.RISE, Phase.TELL), passed);
        assertEquals(ALONG_Z, state.axis());
        assertEquals(4, state.floor());
        assertEquals(-1, state.side(), "It should tell from the end across from its foe");
        assertEquals(Compass.SOUTH, PendulumSwing.facing(state), "Its eye isn't on its foe's walkway");
    }

    @Test
    void withNoFoeLeftItSettlesBackUnderItsWinch()
    {
        var foe = foeOn(WELL, 3, ALONG_X, -1);
        var state = until(State.resting(ALONG_X, 3), WELL, foe, Phase.BEAT, new ArrayList<>());
        var passed = new ArrayList<Phase>();
        for (int tick = 0; tick < MAX_TICKS && state.phase() != Phase.REST; tick++)
        {
            var next = PendulumSwing.step(state, WELL, null);
            if (next.phase() != state.phase())
                passed.add(next.phase());
            state = next;
        }
        assertEquals(List.of(Phase.SETTLE, Phase.REST), passed);
        var rest = PendulumSwing.pose(state, WELL, 0);
        assertEquals(WELL.centreX(), rest.x(), 1.0E-9);
        assertEquals(PendulumSwing.restFeet(WELL, ALONG_X, 3), rest.feetY(), 1.0E-9);
    }

    @Test
    void itNeverJumpsBetweenPhases()
    {
        for (var well : List.of(WELL, LONG))
        {
            Foe[] foes = { foeOn(well, 1, ALONG_X, 1), foeOn(well, 2, ALONG_Z, -1), foeOn(well, 0, ALONG_X, -1), null };
            var state = State.resting(ALONG_X, 0);
            for (var foe : foes)
            {
                for (int tick = 0; tick < 600; tick++)
                {
                    var before = PendulumSwing.pose(state, well, state.ticks());
                    var next = PendulumSwing.step(state, well, foe);
                    var after = PendulumSwing.pose(next, well, next.ticks());
                    double moved = Math.hypot(Math.hypot(after.x() - before.x(), after.z() - before.z()), after.feetY() - before.feetY());
                    assertTrue(moved < 2, "Jumped " + moved + " from " + state + " to " + next);
                    state = next;
                }
            }
        }
    }

    @Test
    void aFoeInTheWellOrOffItsFloorsStandsOnNoWalkway()
    {
        assertFalse(PendulumSwing.foeAt(WELL, WELL.centreX(), 26, WELL.centreZ()).onWalkway(), "The well is no walkway");
        assertFalse(PendulumSwing.foeAt(WELL, WELL.minX() - 2, 21.5, WELL.centreZ()).onWalkway(), "Between floors is no walkway");
        assertFalse(PendulumSwing.foeAt(WELL, WELL.minX() - 12, 18, WELL.centreZ()).onWalkway(), "Outside the atrium is no walkway");
        var corner = PendulumSwing.foeAt(WELL, WELL.minX() - 2, 18, WELL.maxZ() + 3);
        assertTrue(corner.onWalkway());
        assertEquals(-1, corner.sideX());
        assertEquals(1, corner.sideZ());
        assertEquals(1, corner.floor());
    }
}
