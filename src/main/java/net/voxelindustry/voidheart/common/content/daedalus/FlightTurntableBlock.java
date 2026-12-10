package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

/**
 * A quarter of the bronze turntable a stairwell's swinging flight turns on, atop its column in the middle of the well. Each quarter is turned
 * ({@link #FACING}) so the four draw one ring between them; the north-west one leads ({@link #LEAD}) and swings the flight from
 * {@link SwingingFlightTile}. Set for good, like the stairwell's own works.
 */
public class FlightTurntableBlock extends HorizontalDirectionalBlock implements EntityBlock
{
    public static final BooleanProperty LEAD = BooleanProperty.create("lead");

    public FlightTurntableBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEAD, false));
    }

    /** The quarter of the turntable this far east and south of its north-west corner, which turns its ring's quarter clockwise round to its place. */
    public static BlockState quarter(Block block, int east, int south)
    {
        var facing = east == 0 ? (south == 0 ? Direction.NORTH : Direction.WEST) : south == 0 ? Direction.EAST : Direction.SOUTH;
        return block.defaultBlockState().setValue(FACING, facing).setValue(LEAD, east == 0 && south == 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LEAD);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(LEAD) ? new SwingingFlightTile(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != VoidHeartTiles.SWINGING_FLIGHT || !state.getValue(LEAD))
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<SwingingFlightTile>) (tickLevel, tickPos, tickState, flight) -> flight.tick(tickLevel);
    }
}
