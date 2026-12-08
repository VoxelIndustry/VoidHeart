package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * A drop press's housing, hung from a Foundry's ceiling over a die in the floor. Its hammer beats on its own {@link PressCycle} and is drawn by the
 * press's renderer, never placed as a block, so it never blocks the way under it. The hammer and its ram are this block's other parts, models only.
 */
public class DropPressBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable
    {
        HOUSING,
        HAMMER,
        RAM;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public DropPressBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, Part.HOUSING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PART);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(PART) == Part.HOUSING ? new DropPressTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != FoundryContent.DROP_PRESS_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((DropPressTile) tile).tick(tickLevel);
    }
}
