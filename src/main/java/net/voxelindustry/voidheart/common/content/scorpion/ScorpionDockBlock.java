package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * A Scorpion Dock, a low plate three blocks square that fills the scorpion standing on it and is where that one goes home. The middle one keeps the tile;
 * the plate is set down and broken whole. Used with an empty hand, twice, it calls its scorpion home.
 */
public class ScorpionDockBlock extends Block implements EntityBlock
{
    /** Where a piece is on the plate, from its northwest corner, however it is turned. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2), Z = IntegerProperty.create("z", 0, 2);
    /** The way a scorpion called here faces: toward whoever set the plate down. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Whether it is filling a scorpion. */
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public static final double HIGH = 3 / 16.0;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    public ScorpionDockBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X, 1).setValue(Z, 1).setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(X, Z, FACING, LIT);
    }

    // The plate -------------------------------------------------------------------------------------------------------

    public static boolean isMiddle(BlockState state)
    {
        return state.getValue(X) == 1 && state.getValue(Z) == 1;
    }

    public static BlockPos middle(BlockPos pos, BlockState state)
    {
        return pos.offset(1 - state.getValue(X), 0, 1 - state.getValue(Z));
    }

    public static Vec3 standAt(BlockPos middle)
    {
        return Vec3.atBottomCenterOf(middle).add(0, HIGH, 0);
    }

    public static float yaw(BlockState state)
    {
        return state.hasProperty(FACING) ? state.getValue(FACING).toYRot() : 0;
    }

    private static Iterable<BlockPos> plate(BlockPos middle)
    {
        return BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1));
    }

    private static BlockState piece(BlockState state, BlockPos middle, BlockPos pos)
    {
        return state.setValue(X, pos.getX() - middle.getX() + 1).setValue(Z, pos.getZ() - middle.getZ() + 1);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        for (var pos : plate(context.getClickedPos()))
            if (!context.getLevel().getBlockState(pos).canBeReplaced(context))
                return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        lay(level, pos, state);
        if (level instanceof ServerLevel server && placer instanceof Player player)
            Scorpions.docked(server, pos, player.getUUID());
    }

    private static void lay(Level level, BlockPos middle, BlockState state)
    {
        for (var pos : plate(middle))
            if (!pos.equals(middle))
                level.setBlock(pos, piece(state, middle, pos), Block.UPDATE_ALL);
    }

    /** Lays a whole dock with its middle here, as setting it down does. */
    public static void build(Level level, BlockPos middle, Direction facing)
    {
        var state = ScorpionContent.DOCK.defaultBlockState().setValue(FACING, facing);
        level.setBlockAndUpdate(middle, state);
        lay(level, middle, state);
    }

    static void light(Level level, BlockPos middle, boolean lit)
    {
        for (var pos : plate(middle))
        {
            var state = level.getBlockState(pos);
            if (state.is(ScorpionContent.DOCK) && state.getValue(LIT) != lit)
                level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /** The rest of the plate goes with its middle, however that went. */
    static void takeUp(Level level, BlockPos middle)
    {
        for (var pos : plate(middle))
        {
            var state = level.getBlockState(pos);
            if (!pos.equals(middle) && state.is(ScorpionContent.DOCK) && middle(pos, state).equals(middle))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide() && !isMiddle(state))
        {
            var middle = middle(pos, state);
            var middleState = level.getBlockState(middle);
            if (middleState.is(this))
                level.destroyBlock(middle, !player.preventsBlockDrops() && player.hasCorrectToolForDrops(middleState), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** A piece taken by anything but a player takes the plate with it too. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        var middle = middle(pos, state);
        if (!isMiddle(state) && level.isLoaded(middle) && level.getBlockState(middle).is(this))
            level.destroyBlock(middle, true);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder)
    {
        return isMiddle(state) ? super.getDrops(state, builder) : List.of();
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side)
    {
        return neighbour.is(this) && side.getAxis().isHorizontal() || super.skipRendering(state, neighbour, side);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    // Calling ---------------------------------------------------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer caller && level.getBlockEntity(middle(pos, state)) instanceof ScorpionDockTile dock)
            dock.call(caller);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return isMiddle(state) ? new ScorpionDockTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, ScorpionContent.DOCK_TILE, ScorpionDockTile::tick);
    }
}
