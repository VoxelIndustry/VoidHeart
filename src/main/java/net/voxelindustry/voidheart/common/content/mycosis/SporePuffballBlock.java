package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A pale puffball on a Mycosis floor. Ripe, it swells with a wheeze when a player comes near or anything strikes it, and bursts into a cloud of spores
 * that blinds and sickens whatever breathes it and flashes into fire if it reaches a flame; then it grows back. Its stage, swelling and cloud are block
 * states its tile sets, so every client draws and smokes the same; it never stands in anyone's way.
 */
public class SporePuffballBlock extends Block implements EntityBlock
{
    public static final IntegerProperty GROWTH   = IntegerProperty.create("growth", PuffballCycle.SPENT, PuffballCycle.RIPE);
    public static final BooleanProperty SWELLING = BooleanProperty.create("swelling");
    public static final BooleanProperty CLOUD    = BooleanProperty.create("cloud");

    // By growth, then swollen; match the boxes MycosisModels draws
    private static final VoxelShape[] SHAPES = {
            Block.box(5, 0, 5, 11, 2, 11),
            Block.box(6, 0, 6, 10, 4, 10),
            Block.box(5, 0, 5, 11, 7, 11),
            Block.box(4, 0, 4, 12, 9, 12) };
    private static final VoxelShape SWOLLEN = Block.box(3, 0, 3, 13, 10, 13);

    public SporePuffballBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GROWTH, PuffballCycle.RIPE).setValue(SWELLING, false).setValue(CLOUD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(GROWTH, SWELLING, CLOUD);
    }

    public static boolean isRipe(BlockState state)
    {
        return state.is(MycosisContent.SPORE_PUFFBALL) && state.getValue(GROWTH) == PuffballCycle.RIPE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(SWELLING) ? SWOLLEN : SHAPES[state.getValue(GROWTH)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random)
    {
        if (directionToNeighbour == Direction.DOWN && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        return state;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof SporePuffballTile tile)
            tile.swell(level, state);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel && level.getBlockEntity(hit.getBlockPos()) instanceof SporePuffballTile tile)
            tile.swell(level, state);
    }

    /** A puffball stops nothing, so an arrow or a thrown thing passes through it, and that sets it off as a blow would. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise)
    {
        if (entity instanceof Projectile && level instanceof ServerLevel && level.getBlockEntity(pos) instanceof SporePuffballTile tile)
            tile.swell(level, state);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        // Broken ripe, it puffs once in the face of whoever broke it; there is no puffball left to hold a cloud
        if (level instanceof ServerLevel server && isRipe(state))
            SporePuffballTile.puff(server, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SporePuffballTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (type != MycosisContent.SPORE_PUFFBALL_TILE)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((SporePuffballTile) tile).tick(tickLevel, tickState);
    }
}
