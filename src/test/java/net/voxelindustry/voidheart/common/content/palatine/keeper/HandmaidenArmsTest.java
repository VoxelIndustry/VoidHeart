package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance.*;
import static org.junit.jupiter.api.Assertions.*;

class HandmaidenArmsTest
{
    private static final HallGround WALL = (x, y, z) -> y < 0 || z < 0;

    @Test
    void anArmsTwoBonesMeetAtItsElbowHoweverFarItReaches()
    {
        for (int hand = 0; hand < HANDS; hand++)
        {
            for (double bared = 0; bared <= 1; bared += 0.5)
            {
                var shoulder = HandmaidenArms.shoulder(hand, bared);
                for (double right = -14; right <= 14; right += 3.5)
                {
                    for (double up = -4; up <= 8; up += 3)
                    {
                        for (double out = 0.35; out <= 15; out += 3)
                        {
                            var at = new Vec3(right, up, out);
                            if (at.length() > REACH)
                                continue;
                            var elbow = HandmaidenArms.elbow(shoulder, at, HandmaidenArms.pole(hand, at));
                            double bone = HandmaidenArms.bone(shoulder.distanceTo(at));
                            assertEquals(bone, elbow.distanceTo(shoulder), 1e-6, at + "");
                            assertEquals(bone, elbow.distanceTo(at), 1e-6, at + "");
                            assertTrue(bone <= Math.max(BONE, shoulder.distanceTo(at) / 2 + 1e-9), "a bone of " + bone + " to " + at);
                        }
                    }
                }
            }
        }
    }

    @Test
    void atRestItsHandsLieApartOnTheStoneAndItsElbowsStandOffIt()
    {
        var seat = HandmaidenSeat.inWall(new BlockPos(0, 6, -1), Direction.SOUTH);
        for (int hand = 0; hand < HANDS; hand++)
        {
            var rest = HandmaidenArms.rest(WALL, seat, hand);
            assertTrue(seat.faced(WALL, rest.x, rest.y));
            assertEquals(HandmaidenArms.side(hand), Math.signum(rest.x));
            var elbow = HandmaidenArms.elbow(HandmaidenArms.shoulder(hand, 0), rest, HandmaidenArms.pole(hand, rest));
            assertTrue(elbow.z > 1, "hand " + hand + "'s elbow is in the stone at " + elbow);
            for (int other = 0; other < hand; other++)
                assertTrue(rest.distanceTo(HandmaidenArms.rest(WALL, seat, other)) > HAND, "hands " + other + " and " + hand + " lie over one another");
        }
        // A narrow pier has them drawn in onto it
        HallGround pier = (x, y, z) -> z < 0 && Math.abs(x) <= 3;
        for (int hand = 0; hand < HANDS; hand++)
        {
            var rest = HandmaidenArms.rest(pier, seat, hand);
            assertTrue(Math.abs(rest.x) < 4, "hand " + hand + " lies off its pier at " + rest);
        }
    }

    @Test
    void aHandComesToWhereItGoesAndNoFasterThanItMay()
    {
        var at = Vec3.ZERO;
        var to = new Vec3(5, 4, 3);
        int ticks = 0;
        while (!at.equals(to))
        {
            var next = HandmaidenArms.toward(at, to, 0.8);
            assertTrue(next.distanceTo(at) <= 0.8 + 1e-9);
            assertTrue(next.distanceTo(to) < at.distanceTo(to));
            at = next;
            assertTrue(++ticks < 60);
        }
    }

    @Test
    void itsHandsCloseOnWhoeverIsStillThereAlone()
    {
        var closed = new Vec3(10, 2, 10);
        assertTrue(HandmaidenArms.closes(closed, closed.add(CLOSE_WIDE * 0.9, 0, 0)));
        assertFalse(HandmaidenArms.closes(closed, closed.add(CLOSE_WIDE + 0.1, 0, 0)), "a step aside");
        assertFalse(HandmaidenArms.closes(closed, closed.add(0, CLOSE_HIGH + 0.1, 0)));
    }
}
