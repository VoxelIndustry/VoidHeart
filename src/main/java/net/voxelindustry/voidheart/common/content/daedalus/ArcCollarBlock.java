package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import org.jspecify.annotations.Nullable;

/**
 * A copper collar banding a gallery's column at chest height. Two columns' collars make a pair, led by one block of the first ({@link #LEAD}), which keeps
 * the pair's clock ({@link ArcCycle}) and shows its phase on all eight: dark at rest, glinting as they charge, blazing while the arc crosses the aisle.
 * Taken with silk touch, a collar is only a band of copper.
 */
public class ArcCollarBlock extends Block implements EntityBlock
{
    public static final EnumProperty<ArcCycle.Phase> PHASE = EnumProperty.create("phase", ArcCycle.Phase.class);
    public static final BooleanProperty LEAD = BooleanProperty.create("lead");
    /** Which way the leading collar's partner stands from it. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public ArcCollarBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PHASE, ArcCycle.Phase.REST).setValue(LEAD, false).setValue(AXIS, Direction.Axis.X));
    }

    public static int light(BlockState state)
    {
        return switch (state.getValue(PHASE))
        {
            case REST -> 0;
            case CHARGE -> 4;
            case ARC -> 12;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PHASE, LEAD, AXIS);
    }

    /** A leading collar taken out leaves its pair dark. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (state.getValue(LEAD))
            ArcCollarTile.showPair(level, pos, state.getValue(AXIS) == Direction.Axis.X, ArcCycle.Phase.REST);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(LEAD) ? new ArcCollarTile(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != VoidHeartTiles.ARC_COLLAR || !state.getValue(LEAD))
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<ArcCollarTile>) (tickLevel, tickPos, tickState, collar) -> collar.tick(tickLevel, tickState);
    }
}
