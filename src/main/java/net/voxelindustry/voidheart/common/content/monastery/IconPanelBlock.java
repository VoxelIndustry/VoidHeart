package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A painted icon board set into a chapel's whitewash, faded and cracked. Its face looks into the room; which of the few icons it holds follows its
 * position, so no two walls repeat.
 */
public class IconPanelBlock extends HorizontalDirectionalBlock
{
    public static final int ICONS = 4;
    public static final IntegerProperty ICON = IntegerProperty.create("icon", 0, ICONS - 1);

    public IconPanelBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ICON, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, ICON);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var pos = context.getClickedPos();
        int icon = Math.floorMod(pos.getX() * 7 + pos.getY() * 13 + pos.getZ() * 5, ICONS);
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(ICON, icon);
    }
}
