package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** What counts as a way in for creatures that break nothing: two high, no step of more than a block up, no gap. */
class WayInTest
{
    private static final int           HIGH = 6, WALL = 4, OUT = 12;
    private final Set<BlockPos>        filled = new HashSet<>();
    private final WayIn.Ground         ground = new WayIn.Ground()
    {
        @Override
        public boolean clear(BlockPos at)
        {
            return !filled.contains(at);
        }

        @Override
        public boolean holds(BlockPos at)
        {
            return filled.contains(at);
        }
    };

    @BeforeEach
    void flat()
    {
        fill(-20, -1, -20, 20, -1, 20);
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1).forEach(at -> filled.add(at.immutable()));
    }

    private void clear(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1).forEach(filled::remove);
    }

    private void room()
    {
        fill(-WALL, 0, -WALL, WALL, HIGH, WALL);
        clear(-WALL + 1, 0, -WALL + 1, WALL - 1, HIGH, WALL - 1);
    }

    private boolean leads()
    {
        return WayIn.leads(BlockPos.ZERO, OUT, ground);
    }

    @Test
    void openGroundLeadsInAndARoomDoesOnlyByADoorwayTwoHigh()
    {
        assertThat(leads()).isTrue();
        room();
        assertThat(leads()).as("walled in").isFalse();
        clear(WALL, 0, 0, WALL, 0, 0);
        assertThat(leads()).as("a hole one block high").isFalse();
        clear(WALL, 1, 0, WALL, 1, 0);
        assertThat(leads()).as("a doorway").isTrue();
    }

    @Test
    void aWallTheyCanDropOffCountsButNotOneTheyCantClimb()
    {
        // A ring two high with nothing before it to climb
        room();
        clear(-WALL, 2, -WALL, WALL, HIGH, WALL);
        assertThat(leads()).as("a wall two high").isFalse();
        fill(WALL + 1, 0, 0, WALL + 1, 0, 0);
        assertThat(leads()).as("with a step before it").isTrue();
        fill(-WALL, 2, -WALL, WALL, 3, WALL);
        clear(-WALL + 1, 2, -WALL + 1, WALL - 1, 3, WALL - 1);
        fill(WALL + 1, 0, 0, WALL + 1, 2, 0);
        fill(WALL + 2, 0, 0, WALL + 2, 1, 0);
        fill(WALL + 3, 0, 0, WALL + 3, 0, 0);
        assertThat(leads()).as("too high to drop off inside").isFalse();
    }

    @Test
    void aTrenchTooDeepToClimbOutOfKeepsThemOut()
    {
        clear(-3, -1, -3, 3, -1, 3);
        fill(-3, -4, -3, 3, -4, 3);
        fill(-2, -1, -2, 2, -1, 2);
        assertThat(leads()).as("a moat three deep").isFalse();
        fill(3, -1, 0, 3, -1, 0);
        assertThat(leads()).as("bridged").isTrue();
    }
}
