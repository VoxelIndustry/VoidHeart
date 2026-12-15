package net.voxelindustry.voidheart.common.invasion.keep;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.block.state.properties.Half;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;

/**
 * Turns a keep's codes into blocks: the Daedalus's voidstone for its masonry, worn here and there, the Underway's iron for its bands and grating, and the
 * atelier's wall lamps, written dark. Which of a material's variants a place takes follows from the place alone, so the server's blocks and the risen
 * piece drawn before them agree.
 */
public final class KeepBlocks
{
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    private KeepBlocks()
    {
    }

    public static BlockState state(int code)
    {
        var facing = FACING[KeepBlock.facing(code)];
        return switch (KeepBlock.of(code))
        {
            case NONE, AIR -> Blocks.AIR.defaultBlockState();
            case FOUNDATION -> VoidHeartBlocks.VOIDSTONE.defaultBlockState();
            // Worn and fused at random by the block's own weighted models
            case MASONRY -> InvasionContent.KEEP_MASONRY.defaultBlockState();
            case TRIM -> VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
            case BAND -> VoidHeartBlocks.IRON_INLAID_VOIDSTONE.defaultBlockState();
            case FLOOR -> VoidHeartBlocks.VOIDSTONE_TILE.defaultBlockState();
            case PAVING -> InvasionContent.KEEP_PAVING.defaultBlockState();
            case PILLAR -> VoidHeartBlocks.VOIDSTONE_PILLAR.defaultBlockState();
            case STAIRS -> VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, Half.BOTTOM);
            case SLAB -> VoidHeartBlocks.VOIDSTONE_BRICKS_SLAB.defaultBlockState();
            case RAIL -> VoidHeartBlocks.VOIDSTONE_BRICKS_WALL.defaultBlockState();
            case BARS -> Blocks.IRON_BARS.defaultBlockState();
            case ROOF -> VoidHeartBlocks.VOIDSTONE_TILE_SMALL.defaultBlockState();
            case GRATING -> VoidHeartBlocks.UNDERWAY_GRATING.defaultBlockState();
            case LAMP -> lamp(facing, false);
            case SPIKE -> Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP)
                    .setValue(PointedDripstoneBlock.THICKNESS, SpeleothemThickness.TIP);
            case BEACON -> InvasionContent.OUTPOST_BEACON.defaultBlockState();
        };
    }

    public static BlockState lamp(Direction facing, boolean lit)
    {
        var block = AtelierContent.prop(AtelierProp.WALL_LAMP);
        return block.defaultBlockState().setValue(AtelierPropBlock.FACING, facing).setValue(AtelierPropBlock.LIT, lit);
    }

    /** Whether a block's shape follows its neighbours, so it is shaped again once its piece has landed. */
    public static boolean joins(Block block)
    {
        return block == VoidHeartBlocks.VOIDSTONE_BRICKS_WALL || block == Blocks.IRON_BARS || block == VoidHeartBlocks.VOIDSTONE_BRICKS_STAIRS;
    }

}
