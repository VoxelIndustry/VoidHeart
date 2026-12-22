package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HandmaidenSeatTest
{
    /** A floor whose feet's height is 0, a wall 20 high along z -1, and nothing else. */
    private static final HallGround WALL = (x, y, z) -> y < 0 || z < 0 && y < 20;
    private static final HallGround OPEN = (x, y, z) -> y < 0;

    @Test
    void aPlaceIsFoundAgainByWhatItIsRightUpAndOut()
    {
        for (var face : Direction.values())
        {
            var up = face.getAxis().isHorizontal() ? Direction.UP : Direction.EAST;
            var seat = new HandmaidenSeat(new BlockPos(4, 7, -9), face, up);
            assertEquals(0, seat.middle().distanceTo(Vec3.atCenterOf(seat.block()).add(face.getUnitVec3().scale(0.5))), 1e-9);
            var local = new Vec3(3, -2, 5);
            assertEquals(0, seat.local(seat.place(local)).distanceTo(local), 1e-9, face + "");
            // Right, up and out turn as x, y and z do
            assertEquals(0, seat.right().cross(seat.upward()).distanceTo(seat.out()), 1e-9, face + "");
        }
    }

    @Test
    void itComesOutOfAWallInReachOfWhoeverStandsBeforeIt()
    {
        var seat = HandmaidenSeat.near(WALL, new Vec3(0.5, 0, 6.5), 13);
        assertNotNull(seat);
        assertTrue(seat.isWall());
        assertEquals(Direction.SOUTH, seat.face());
        assertEquals(HandmaidenSeat.HIGH, seat.block().getY());
        assertEquals(-1, seat.block().getZ());
        assertTrue(seat.faced(WALL, 0, 0));
        assertEquals(1, seat.room(WALL));
        assertTrue(seat.inReach(WALL));
        double mask = seat.place(HandmaidenArms.mask(true, 1)).y;
        assertTrue(mask - HandmaidenBalance.MASK / 2 < 2.2 && mask > 1.5, "its mask should hang in reach, it hangs at " + mask);
    }

    @Test
    void withNoWallNearItComesOutOfTheFloorBesideThem()
    {
        var feet = new Vec3(0.5, 0, 0.5);
        var seat = HandmaidenSeat.near(OPEN, feet, 13);
        assertNotNull(seat);
        assertEquals(Direction.UP, seat.face());
        assertTrue(seat.up().getAxis().isHorizontal());
        double off = seat.middle().distanceTo(feet);
        assertTrue(off > 4 && off < 6, "it should come out beside them, not " + off + " off");
        // Away from them is up for it, so its mask stoops toward them
        assertTrue(seat.local(feet).y < 0);
        assertEquals(Direction.UP, HandmaidenSeat.near(WALL, new Vec3(0.5, 0, 30.5), 13).face(), "the wall is too far");
        assertNull(HandmaidenSeat.near((x, y, z) -> false, feet, 13), "there is no stone");
    }

    @Test
    void itSitsBesideTheHoleItMendsAndReachesIt()
    {
        for (int deep = 1; deep <= 3; deep++)
        {
            int depth = deep;
            var holes = new ArrayList<BlockPos>();
            for (int back = 1; back <= depth; back++)
            {
                holes.add(new BlockPos(0, 0, -back));
                holes.add(new BlockPos(0, 1, -back));
            }
            HallGround dug = (x, y, z) -> WALL.solid(x, y, z) && !holes.contains(new BlockPos(x, y, z));
            var seat = HandmaidenSeat.beside(dug, holes, new Vec3(0.5, 0, 5.5));
            assertNotNull(seat);
            assertEquals(Direction.SOUTH, seat.face());
            assertTrue(seat.faced(dug, 0, 0), "it should sit in the stone");
            assertTrue(seat.inReach(dug));
            var at = seat.local(Vec3.atCenterOf(holes.getFirst()));
            assertTrue(Math.abs(at.x) >= 3 && Math.hypot(at.x, at.y) < 9, "the hole is at " + at);
        }
        // One dug down into a floor
        var hole = new BlockPos(0, -1, 0);
        HallGround dug = (x, y, z) -> OPEN.solid(x, y, z) && !hole.equals(new BlockPos(x, y, z));
        var seat = HandmaidenSeat.beside(dug, List.of(hole), new Vec3(3.5, 0, 0.5));
        assertNotNull(seat);
        assertEquals(Direction.UP, seat.face());
        assertEquals(Direction.WEST, seat.up());
    }
}
