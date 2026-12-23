package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * Turns the wrecked transport's codes into blocks as the chunk writer lays them, its props long without power and its lamps out.
 */
public final class ShoresTransportBlocks
{
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private ShoresTransportBlocks()
    {
    }

    static void write(ChunkAccess chunk, ShoresTransport transport, int x, int y, int z)
    {
        var state = state(transport.code(x, y, z));
        chunk.getSections()[chunk.getSectionIndex(y)].setBlockState(x & 15, y & 15, z & 15, state, false);
        var pos = new BlockPos(x, y, z);
        if (state.getBlock() instanceof EntityBlock block)
        {
            var entity = block.newBlockEntity(pos, state);
            if (entity != null)
                chunk.setBlockEntity(entity);
        }
        if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof StairBlock)
            chunk.markPosForPostProcessing(pos);
    }

    public static BlockState state(int code)
    {
        var facing = FACING[TransportBlock.facing(code)];
        return switch (TransportBlock.of(code))
        {
            case NONE -> Blocks.AIR.defaultBlockState();
            case HULL -> ShoresContent.TRANSPORT_HULL.defaultBlockState();
            case SCORCHED -> ShoresContent.SCORCHED_TRANSPORT_HULL.defaultBlockState();
            case HULL_STAIRS -> ShoresContent.TRANSPORT_HULL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
            case DECK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case DECK_STAIRS -> Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
            case WINDOW -> Blocks.TINTED_GLASS.defaultBlockState();
            case SPAR -> Blocks.DARK_OAK_FENCE.defaultBlockState();
            case CANVAS -> ShoresContent.FIELD_CANVAS.defaultBlockState();
            case VAULT -> VoidHeartBlocks.ATELIER_PLATE.defaultBlockState();
            case VAULT_TRIM -> VoidHeartBlocks.ATELIER_BRASS.defaultBlockState();
            case SLAG -> ShoresContent.BLACK_GLASS.defaultBlockState();
            case ROCK -> ShoresContent.SHORE_ROCK.defaultBlockState();
            case ATELIER_PROP -> ShoresCampBlocks.atelierProp(TransportBlock.prop(code), TransportBlock.piece(code), facing);
            case UNDERWAY_PROP -> ShoresCampBlocks.underwayProp(TransportBlock.prop(code), facing);
        };
    }
}
