package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

/**
 * Turns the sealed dominion's camp's codes into blocks as the chunk writer lays them: dark oak for its decks and poles, field canvas for its tents, and
 * the atelier's and the Underway's props, its lamps and its fire long out.
 */
public final class ShoresCampBlocks
{
    private static final Direction[]     FACING   = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    private static final UnderwayProp[]  UNDERWAY = UnderwayProp.values();

    private ShoresCampBlocks()
    {
    }

    static void write(ChunkAccess chunk, ShoresCamp camp, int x, int y, int z)
    {
        var state = state(camp.code(x, y, z));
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
        var facing = FACING[CampBlock.facing(code)];
        boolean upper = CampBlock.upper(code);
        return switch (CampBlock.of(code))
        {
            case NONE -> Blocks.AIR.defaultBlockState();
            case DECK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case POLE -> Blocks.DARK_OAK_FENCE.defaultBlockState();
            case CANVAS -> ShoresContent.FIELD_CANVAS.defaultBlockState();
            case CANVAS_STAIRS -> ShoresContent.FIELD_CANVAS_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing)
                    .setValue(StairBlock.HALF, upper ? Half.TOP : Half.BOTTOM);
            case CANVAS_SLAB -> ShoresContent.FIELD_CANVAS_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, upper ? SlabType.TOP : SlabType.BOTTOM);
            case CAMPFIRE -> Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false).setValue(CampfireBlock.FACING, facing);
            case LOG -> Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, facing.getAxis());
            case ATELIER_PROP -> atelierProp(CampBlock.prop(code), CampBlock.piece(code), facing);
            case UNDERWAY_PROP -> underwayProp(CampBlock.prop(code), facing);
        };
    }

    static BlockState underwayProp(int prop, Direction facing)
    {
        return VoidHeartBlocks.underwayProp(UNDERWAY[prop]).defaultBlockState().setValue(UnderwayPropBlock.FACING, facing);
    }

    /** One of the atelier's props as it stands on the coast, a lamp unlit. */
    static BlockState atelierProp(int prop, int piece, Direction facing)
    {
        var block = (AtelierPropBlock) AtelierContent.prop(AtelierProp.of(prop));
        var state = block.defaultBlockState().setValue(AtelierPropBlock.FACING, facing);
        if (block.pieceProperty() != null)
            state = state.setValue(block.pieceProperty(), piece);
        if (state.hasProperty(AtelierPropBlock.LIT))
            state = state.setValue(AtelierPropBlock.LIT, false);
        return state;
    }
}
