package net.voxelindustry.voidheart.common.content.hoard.shelf;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardPlacing;
import org.jspecify.annotations.Nullable;

import java.util.Map;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * Four places on two boards, standing against whatever is behind it. Used with something it can hold, it sets one down at the place aimed at. Used with
 * anything else it gives one of what stands there, and on an empty place, its wood or while sneaking it opens the screen that says what it shows.
 */
public class HoardShelfBlock extends Block implements EntityBlock
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** One box, so that a place is aimed at on its front whatever stands in it. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(box(0, 0, 16 - ShelfLayout.DEPTH, 16, 16, 16));

    public HoardShelfBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(CovenantLook.COVENANT, false).setValue(CovenantLook.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, CovenantLook.COVENANT, CovenantLook.LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        if (!HoardPlacing.mayPlace(context))
            return null;
        // Set on a wall it faces away from it, and on a floor toward its placer
        var side = context.getClickedFace();
        return defaultBlockState().setValue(FACING, side.getAxis().isHorizontal() ? side : context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof HoardShelfTile shelf)
            shelf.setOwner(player.getUUID());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES.get(state.getValue(FACING));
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

    /** @return the place aimed at, or {@link ShelfLayout#NONE} */
    public static int placeAt(BlockState state, BlockHitResult hit)
    {
        var facing = state.getValue(FACING);
        if (hit.getDirection() != facing)
            return ShelfLayout.NONE;
        var at = hit.getLocation();
        var pos = hit.getBlockPos();
        return ShelfLayout.placeAt(ShelfLayout.acrossOf(facing, at.x - pos.getX(), at.z - pos.getZ()), at.y - pos.getY());
    }

    /**
     * Sets one of a held stack down where the player aims, sneaking or not. The server says why when it can't.
     *
     * @return pass when it is nothing a shelf holds, or no place is aimed at
     */
    public static InteractionResult setDown(ItemStack stack, BlockState state, Level level, Player player, BlockHitResult hit)
    {
        int place = placeAt(state, hit);
        if (place == ShelfLayout.NONE || !ShelfCategory.holds(ItemVariant.of(stack)))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(hit.getBlockPos()) instanceof HoardShelfTile shelf)
            shelf.put(serverPlayer, stack, place);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        var set = setDown(stack, state, level, player, hit);
        return set == InteractionResult.PASS ? InteractionResult.TRY_WITH_EMPTY_HAND : set;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof HoardShelfTile shelf))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer)
        {
            int place = placeAt(state, hit);
            if (place != ShelfLayout.NONE && shelf.shown(place) != null && !player.isShiftKeyDown())
                shelf.take(serverPlayer, place);
            else
                shelf.tell(serverPlayer, true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new HoardShelfTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() ? null : createTickerHelper(type, HoardContent.HOARD_SHELF_TILE, HoardShelfTile::tick);
    }
}
