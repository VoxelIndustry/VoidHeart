package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Where the Verdure creeps to from a patch before a house: over all of it, and into it only by what stands open. */
class VerdureCreepTest
{
    private static final int EDGE = 12, WALL = 3, EAVES = 4;
    private static final BlockPos DOORSTEP = new BlockPos(0, 1, WALL + 2), DOOR = new BlockPos(0, 1, WALL);

    /** Flat ground under a hollow house of walls, a floor and a roof, with salt or an open door where asked. */
    private static final class Yard implements VerdureCreep.Ground
    {
        final Set<BlockPos> walls = new HashSet<>(), barred = new HashSet<>(), lies = new HashSet<>();

        Yard()
        {
            for (int x = -WALL; x <= WALL; x++)
                for (int z = -WALL; z <= WALL; z++)
                    for (int y = 1; y <= EAVES; y++)
                        if (y == EAVES || Math.abs(x) == WALL || Math.abs(z) == WALL)
                            walls.add(new BlockPos(x, y, z));
        }

        boolean solid(BlockPos at)
        {
            return at.getY() <= 0 || walls.contains(at);
        }

        @Override
        public boolean open(long at)
        {
            return !solid(BlockPos.of(at));
        }

        @Override
        public boolean takes(long at)
        {
            var pos = BlockPos.of(at);
            if (lies.contains(pos) || barred.contains(pos) || Math.abs(pos.getX()) > EDGE || Math.abs(pos.getZ()) > EDGE)
                return false;
            for (var on : Direction.values())
                if (solid(pos.relative(on)))
                    return true;
            return false;
        }

        Yard overgrown()
        {
            var from = new ArrayDeque<BlockPos>();
            from.add(DOORSTEP);
            while (!from.isEmpty())
                for (long at : VerdureCreep.around(this, from.remove().asLong(), 2))
                    if (lies.add(BlockPos.of(at)))
                        from.add(BlockPos.of(at));
            return this;
        }
    }

    private static boolean indoors(BlockPos at)
    {
        return Math.abs(at.getX()) < WALL && Math.abs(at.getZ()) < WALL && at.getY() < EAVES;
    }

    @Test
    void coversTheGroundTheWallsAndTheRoof()
    {
        var yard = new Yard().overgrown();
        for (int x = -EDGE; x <= EDGE; x++)
            for (int z = -EDGE; z <= EDGE; z++)
                if (Math.abs(x) > WALL || Math.abs(z) > WALL)
                    assertThat(yard.lies).contains(new BlockPos(x, 1, z));
                else
                    assertThat(yard.lies).contains(new BlockPos(x, EAVES + 1, z));
        for (int y = 1; y <= EAVES; y++)
            assertThat(yard.lies).contains(new BlockPos(WALL + 1, y, 0), new BlockPos(-WALL - 1, y, 0), new BlockPos(0, y, -WALL - 1));
    }

    @Test
    void leavesAShutHouseClean()
    {
        assertThat(new Yard().overgrown().lies).noneMatch(VerdureCreepTest::indoors);
    }

    @Test
    void comesInByWhatStandsOpen()
    {
        var yard = new Yard();
        yard.walls.remove(DOOR);
        yard.walls.remove(DOOR.above());
        assertThat(yard.overgrown().lies).contains(new BlockPos(0, 1, 0), new BlockPos(2, 3, -2));
    }

    @Test
    void neverFloats()
    {
        assertThat(new Yard().overgrown().lies).doesNotContain(new BlockPos(8, 2, 8)).noneMatch(at -> at.getY() > EAVES + 1);
    }

    @Test
    void doesntCrossARingOfSalt()
    {
        var yard = new Yard();
        // A ring three wide, as salt keeps what lies beside it bare too
        for (int x = -EDGE; x <= EDGE; x++)
            for (int z = -EDGE; z <= EDGE; z++)
                if (Math.max(Math.abs(x), Math.abs(z)) > WALL + 2 && Math.max(Math.abs(x), Math.abs(z)) <= WALL + 2 + 3)
                    yard.barred.add(new BlockPos(x, 1, z));
        assertThat(yard.overgrown().lies).noneMatch(at -> Math.max(Math.abs(at.getX()), Math.abs(at.getZ())) > WALL + 5);
    }
}
