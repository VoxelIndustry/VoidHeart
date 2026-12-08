package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A Foundry's belt, set flush in the floor and still running: it carries whatever stands on it toward its {@code facing}, players, mobs and items alike.
 * Walking against it is slow, and sneaking doesn't hold you.
 * <p>
 * It stands a pixel short of a full block, as honey does, so whatever stands on it is inside it and is carried every tick, moving or not. A player is
 * carried by their own client, which moves them; everything else by the server.
 */
public class ConveyorBlock extends HorizontalDirectionalBlock
{
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);
    /** One chance in this many a client tick that a belt rattles, so a long run murmurs without every block clattering at once. */
    private static final int RATTLE_CHANCE = 60;

    public ConveyorBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity)
    {
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise)
    {
        if (!carries(level, pos, entity))
            return;
        entity.setDeltaMovement(ConveyorMotion.carried(entity.getDeltaMovement(), state.getValue(FACING)));
    }

    /**
     * Whether this belt carries the creature this tick: only the belt under its middle does, so standing across two never carries it twice, and only
     * the side that moves it.
     */
    private static boolean carries(Level level, BlockPos pos, Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || !entity.blockPosition().equals(pos))
            return false;
        if (entity instanceof Player)
            return level.isClientSide() && entity.isLocalInstanceAuthoritative();
        return !level.isClientSide();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextInt(RATTLE_CHANCE) == 0)
            level.playLocalSound(pos, FoundrySounds.CONVEYOR_RUN, SoundSource.BLOCKS, 0.35F, 0.8F + random.nextFloat() * 0.3F, false);
    }
}
