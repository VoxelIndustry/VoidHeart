package net.voxelindustry.voidheart.common.content.shores;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.voxelindustry.voidheart.common.world.shores.MessImpact;

/** A citadel's ashlar cracked where a hulk was driven into its wall: one block of the picture {@link MessImpact} spreads over the wall. */
public class ImpactAshlarBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty         COLUMN = IntegerProperty.create("column", 0, MessImpact.COLUMNS - 1);
    public static final IntegerProperty         ROW    = IntegerProperty.create("row", 0, MessImpact.ROWS - 1);

    public ImpactAshlarBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(COLUMN, MessImpact.MIDDLE).setValue(ROW, MessImpact.FOOT_ROW));
    }

    public static BlockState of(MessImpact.Crack crack)
    {
        return ShoresContent.CITADEL_CRACKED_ASHLAR.defaultBlockState().setValue(FACING, FelledMessBlock.COMPASS[crack.facing()]).setValue(COLUMN, crack.column())
                .setValue(ROW, crack.row());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, COLUMN, ROW);
    }
}
