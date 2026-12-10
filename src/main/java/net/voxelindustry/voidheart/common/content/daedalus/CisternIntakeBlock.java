package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle;
import org.jspecify.annotations.Nullable;

/**
 * A grated intake in the floor of a Daedalus cistern's pool. It keeps its own clock ({@link IntakeCycle}): at rest its grate is dark, it glows faintly
 * as it stirs, and while it draws it pulls whatever swims over it down against the grate. Taken with silk touch, it keeps its clock wherever it is set.
 */
public class CisternIntakeBlock extends Block implements EntityBlock
{
    public static final EnumProperty<IntakeCycle.Phase> PHASE = EnumProperty.create("phase", IntakeCycle.Phase.class);

    public CisternIntakeBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PHASE, IntakeCycle.Phase.REST));
    }

    public static int light(BlockState state)
    {
        return switch (state.getValue(PHASE))
        {
            case REST -> 0;
            case STIR -> 4;
            case DRAW -> 9;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PHASE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CisternIntakeTile(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != VoidHeartTiles.CISTERN_INTAKE)
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<CisternIntakeTile>) (tickLevel, tickPos, tickState, intake) -> intake.tick(tickLevel, tickState);
    }
}
