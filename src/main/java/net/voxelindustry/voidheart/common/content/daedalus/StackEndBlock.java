package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The end of a rolling stack's carriage, facing out along its aisle: a panel of voidstone, at hand height the crank wheel that once rolled it and
 * over it a label holder, each split over the carriage's two blocks ({@link #PART}). Taken with silk touch, it is only a panel.
 */
public class StackEndBlock extends HorizontalDirectionalBlock
{
    public enum Part implements StringRepresentable
    {
        PLAIN,
        /** The half of the wheel on the left of whoever faces the panel. */
        WHEEL_LEFT,
        WHEEL_RIGHT,
        LABEL_LEFT,
        LABEL_RIGHT;

        public static Part of(boolean label, boolean right)
        {
            if (label)
                return right ? LABEL_RIGHT : LABEL_LEFT;
            return right ? WHEEL_RIGHT : WHEEL_LEFT;
        }

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public StackEndBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.PLAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PART);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
}
