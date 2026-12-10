package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

/**
 * A brass horn mouth set into a warren's wall, joined to the others by tubes behind the stone. A loud noise near one runs to every horn nearby, and each
 * that sounds glows in its throat for a moment and calls the creatures near it to where the noise was made. Taken with silk touch, it keeps listening
 * wherever it is set.
 */
public class SpeakingHornBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SOUNDING = BooleanProperty.create("sounding");
    /** The block event that blows the dust out of its mouth on every client watching. */
    public static final int PUFF = 1;
    private static final int PUFFS = 8;

    public SpeakingHornBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SOUNDING, false));
    }

    public static int light(BlockState state)
    {
        return state.getValue(SOUNDING) ? 6 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, SOUNDING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SpeakingHornTile(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != VoidHeartTiles.SPEAKING_HORN)
            return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<SpeakingHornTile>) (tickLevel, tickPos, tickState, horn) -> horn.tick((ServerLevel) tickLevel, tickState);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int param)
    {
        if (event != PUFF)
            return super.triggerEvent(state, level, pos, event, param);
        if (!level.isClientSide())
            return true;
        var facing = state.getValue(FACING);
        var random = level.getRandom();
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.55;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55;
        for (int puff = 0; puff < PUFFS; puff++)
        {
            double speed = 0.08 + random.nextDouble() * 0.08;
            level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.4, y + (random.nextDouble() - 0.5) * 0.4, z + (random.nextDouble() - 0.5) * 0.4,
                    facing.getStepX() * speed + (random.nextDouble() - 0.5) * 0.03, 0.01, facing.getStepZ() * speed + (random.nextDouble() - 0.5) * 0.03);
        }
        return true;
    }
}
