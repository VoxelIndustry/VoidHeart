package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusStacks;
import net.voxelindustry.voidheart.common.world.daedalus.StackCycle;
import org.jspecify.annotations.Nullable;

/**
 * A floor tile of an archive's rolling stacks with a rail set in it, running the way the carriages roll ({@link #AXIS}). One rail of each bay, under
 * its lowest corner, leads it ({@link #LEAD}) and keeps its clock in {@link RollingStacksTile}. Set into the floor for good, like the stacks' own works.
 */
public class StackRailBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty LEAD = BooleanProperty.create("lead");

    /** The block event that rolls a bay's carriages a block, on the server and on every client near enough to see it. */
    static final int ROLL_EVENT = 1;
    /** A block event's parameters travel as bytes, so a roll's two aisles share one: the aisle closing, and how far off the one opening lies. */
    private static final int SPAN_BITS = 3;

    static int encode(int from, int to)
    {
        return from << SPAN_BITS | to - from + StackCycle.MAX_ROLL;
    }

    public StackRailBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(LEAD, false));
    }

    /** A rail for a bay: its rails run across the bay, the way its carriages roll. */
    public static BlockState rail(Block block, DaedalusStacks.Bay bay, boolean lead)
    {
        return block.defaultBlockState().setValue(AXIS, bay.alongX() ? Direction.Axis.Z : Direction.Axis.X).setValue(LEAD, lead);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(AXIS, LEAD);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(LEAD) ? new RollingStacksTile(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != VoidHeartTiles.ROLLING_STACKS || !state.getValue(LEAD))
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<RollingStacksTile>) (tickLevel, tickPos, tickState, stacks) -> stacks.tick(tickLevel);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int param)
    {
        if (event < ROLL_EVENT || !(level.getBlockEntity(pos) instanceof RollingStacksTile stacks))
            return super.triggerEvent(state, level, pos, event, param);
        int from = param >> SPAN_BITS;
        return stacks.rollEvent(level, event - ROLL_EVENT, from, from + (param & (1 << SPAN_BITS) - 1) - StackCycle.MAX_ROLL);
    }
}
