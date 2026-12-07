package net.voxelindustry.voidheart.common.block;

import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathBlockingTest
{
    @Test
    void openAndLowBlocksLetMobsThrough()
    {
        assertFalse(PathBlocking.blocksWalking(Shapes.empty()));
        assertFalse(PathBlocking.blocksWalking(Shapes.box(0, 0, 0, 1, 1 / 16D, 1)));
        assertFalse(PathBlocking.blocksWalking(Shapes.box(0, 0, 0, 1, 6 / 16D, 1)));
    }

    @Test
    void postsSlabsAndHangingPartsBarTheWay()
    {
        var pillar = Shapes.or(Shapes.box(3 / 16D, 0, 3 / 16D, 13 / 16D, 4 / 16D, 13 / 16D),
                Shapes.box(4 / 16D, 4 / 16D, 4 / 16D, 12 / 16D, 12 / 16D, 12 / 16D),
                Shapes.box(3 / 16D, 12 / 16D, 3 / 16D, 13 / 16D, 1, 13 / 16D));
        assertTrue(PathBlocking.blocksWalking(pillar));
        assertTrue(PathBlocking.blocksWalking(Shapes.box(0, 0, 0, 1, 0.5, 1)));
        assertTrue(PathBlocking.blocksWalking(Shapes.box(0.25, 0.6, 0.25, 0.75, 1, 0.75)));
        assertTrue(PathBlocking.blocksWalking(Shapes.box(0, 0, 0, 1, 1.5, 1)));
    }
}
