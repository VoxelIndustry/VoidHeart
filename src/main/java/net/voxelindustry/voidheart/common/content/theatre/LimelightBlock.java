package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import java.util.Map;

/**
 * A limelight on a gallery or a box front, its lamp head sweeping the stage ({@link LimelightSweep}) and drawn by its renderer, the block itself only its
 * stand and yoke. Broken, by hand or by an arrow, its sweep ends for good.
 * <p>
 * {@code head} is never placed: it names the lamp head's model, which the renderer draws turned.
 */
public class LimelightBlock extends HorizontalDirectionalBlock implements EntityBlock
{
    public static final BooleanProperty HEAD = BooleanProperty.create("head");

    /** The stand and its yoke, with room for the lamp head its renderer turns in them. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(4, 0, 4, 12, 1, 12), Block.box(7, 1, 7, 9, 7, 9), Block.box(3, 7, 7, 13, 11, 9), Block.box(4, 7, 4, 12, 14, 12)));
    private static final float HISS_CHANCE = 0.08F;

    public LimelightBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, HEAD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextFloat() < HISS_CHANCE)
            level.playLocalSound(pos, TheatreSounds.LIMELIGHT_HISS, SoundSource.BLOCKS, 0.35F, 0.9F + random.nextFloat() * 0.2F, false);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        // The house's own shots miss it: only a player's, or a trap's, puts it out
        if (level instanceof ServerLevel server && !(projectile.getOwner() instanceof Mob))
            shatter(server, hit.getBlockPos());
    }

    /** Puts the lamp out for good, as breaking it by hand does. */
    public static void shatter(ServerLevel level, BlockPos pos)
    {
        level.playSound(null, pos, TheatreSounds.LIMELIGHT_BREAK, SoundSource.BLOCKS, 1, 1);
        level.destroyBlock(pos, false);
    }

    @Override
    public void playerDestroy(ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity,
                              net.minecraft.world.item.ItemStack tool)
    {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        level.playSound(null, pos, TheatreSounds.LIMELIGHT_BREAK, SoundSource.BLOCKS, 1, 1);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new LimelightTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != TheatreContent.LIMELIGHT_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((LimelightTile) tile).tickServer((ServerLevel) tickLevel, tickState);
    }
}
