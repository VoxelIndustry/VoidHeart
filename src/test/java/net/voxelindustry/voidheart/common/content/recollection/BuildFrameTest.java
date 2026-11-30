package net.voxelindustry.voidheart.common.content.recollection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A projected building stands in front of its projector, its near row one block ahead and centred across, turned so that what lay ahead of its recorder
 * lies ahead of the projector.
 */
class BuildFrameTest
{
    private static BuildFrame.Box box(int sizeX, int sizeZ, Direction facing)
    {
        return new BuildFrame.Box(sizeX, sizeZ, facing);
    }

    @Test
    void theNearLeftCornerLandsAheadAndToTheLeftOfTheProjector()
    {
        // Recorded facing north, so its near row is its south one, and its left the west
        var recording = box(3, 2, Direction.NORTH);
        assertThat(BuildFrame.width(recording)).isEqualTo(3);
        assertThat(BuildFrame.depth(recording)).isEqualTo(2);
        assertThat(BuildFrame.local(recording, 0, 1)).containsExactly(0, 0);
        assertThat(BuildFrame.local(recording, 2, 0)).containsExactly(2, 1);

        assertThat(BuildFrame.worldOf(recording, BlockPos.ZERO, Direction.NORTH, 0, 0, 1)).isEqualTo(new BlockPos(-1, 0, -1));
        assertThat(BuildFrame.rotation(recording, Direction.NORTH)).isEqualTo(Rotation.NONE);

        // Facing east the near-left corner stands one ahead, to the north
        assertThat(BuildFrame.worldOf(recording, BlockPos.ZERO, Direction.EAST, 0, 0, 1)).isEqualTo(new BlockPos(1, 0, -1));
        assertThat(BuildFrame.rotation(recording, Direction.EAST)).isEqualTo(Rotation.CLOCKWISE_90);
        assertThat(BuildFrame.rotation(recording, Direction.WEST)).isEqualTo(Rotation.COUNTERCLOCKWISE_90);
    }

    @Test
    void everyCellLandsOnItsOwnBlock_inFrontOfTheProjector_whicheverWayEachFaces()
    {
        for (var recorded : Direction.Plane.HORIZONTAL)
            for (var facing : Direction.Plane.HORIZONTAL)
            {
                var recording = box(4, 3, recorded);
                var seen = new HashSet<BlockPos>();
                for (int x = 0; x < 4; x++)
                    for (int y = 0; y < 2; y++)
                        for (int z = 0; z < 3; z++)
                        {
                            var at = BuildFrame.worldOf(recording, BlockPos.ZERO, facing, x, y, z);
                            seen.add(at);
                            int ahead = at.getX() * facing.getStepX() + at.getZ() * facing.getStepZ();
                            assertThat(ahead).as("%s recorded, %s facing", recorded, facing).isBetween(1, BuildFrame.depth(recording));
                        }
                assertThat(seen).as("%s recorded, %s facing", recorded, facing).hasSize(4 * 2 * 3);
            }
    }
}
