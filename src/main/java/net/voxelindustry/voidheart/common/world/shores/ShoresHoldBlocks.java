package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;

/**
 * Writes a border hold's own pieces into a chunk: the toll box in its gate's seaward post, facing into the passage, and the upturned stairs at the arch's
 * shoulders, each hanging against its post.
 */
final class ShoresHoldBlocks
{
    private ShoresHoldBlocks()
    {
    }

    static void write(ChunkAccess chunk, ShoresHold hold, int x, int y, int z)
    {
        var state = switch (hold.pieceAt(x, y, z))
        {
            case TOLL_BOX -> ShoresContent.TOLL_BOX.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
            case SHOULDER_SEAWARD -> ShoresContent.PALE_ASHLAR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH)
                    .setValue(StairBlock.HALF, Half.TOP);
            case SHOULDER_INLAND -> ShoresContent.PALE_ASHLAR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
                    .setValue(StairBlock.HALF, Half.TOP);
        };
        chunk.getSections()[chunk.getSectionIndex(y)].setBlockState(x & 15, y & 15, z & 15, state, false);
    }
}
