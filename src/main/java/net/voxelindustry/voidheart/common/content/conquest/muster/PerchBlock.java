package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.block.TwoHighBlock;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import org.jspecify.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The stand a squad's skull is cast on, its soldiers falling in before it on the side of whoever set it down. */
public class PerchBlock extends TwoHighBlock<DoubleBlockHalf> implements WorldlyContainerHolder
{
    /** The side its ranks stand on. */
    public static final EnumProperty<Direction>       FRONT = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF  = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public PerchBlock(Properties properties)
    {
        super(properties, DoubleBlockHalf.LOWER, DoubleBlockHalf.UPPER);
        registerDefaultState(defaultBlockState().setValue(FRONT, Direction.SOUTH));
    }

    @Override
    protected EnumProperty<DoubleBlockHalf> partProperty()
    {
        return HALF;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(FRONT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(FRONT, context.getHorizontalDirection().getOpposite());
    }

    /** Stands a whole one here, as setting it down does. */
    public void build(Level level, BlockPos foot, Direction front)
    {
        var state = defaultBlockState().setValue(FRONT, front);
        level.setBlockAndUpdate(foot, state);
        level.setBlockAndUpdate(foot.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
        placed(level, foot, state, ItemStack.EMPTY);
    }

    @Override
    protected void placed(Level level, BlockPos pos, BlockState state, ItemStack stack)
    {
        if (level instanceof ServerLevel server)
            Musters.perch(server, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (isLower(state))
            Musters.remove(level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FRONT, rotation.rotate(state.getValue(FRONT)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FRONT)));
    }

    @Override
    protected VoxelShape halfShape(BlockState state, boolean upper)
    {
        return PerchGeometry.shape(upper, state.getValue(FRONT));
    }

    @Override
    protected VoxelShape outline(BlockState state, boolean upper)
    {
        return PerchGeometry.outline(upper, state.getValue(FRONT));
    }

    // Worked ----------------------------------------------------------------------------------------------------------

    public BlockPos foot(BlockPos pos, BlockState state)
    {
        return isUpper(state) ? pos.below() : pos;
    }

    public @Nullable PerchTile tile(BlockGetter level, BlockPos pos, BlockState state)
    {
        return level.getBlockEntity(foot(pos, state)) instanceof PerchTile tile ? tile : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player && level.getBlockEntity(pos) instanceof PerchTile perch)
            perch.setSetter(player.getUUID());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.getItem() instanceof WaymarkItem)
            return InteractionResult.PASS;
        if (Daylight.is(stack) && tile(level, pos, state) instanceof PerchTile tile)
            return Daylight.set(stack, tile, level, tile.getBlockPos(), player);
        if (tile(level, pos, state) instanceof PerchTile tile && tile.takes(stack))
        {
            if (!level.isClientSide())
                tile.give(stack, player);
            return InteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var foot = foot(pos, state);
        if (tile(level, pos, state) == null)
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer viewer)
            viewer.openMenu(new ExtendedMenuProvider<BlockPos>()
            {
                @Override
                public BlockPos getScreenOpeningData(ServerPlayer player)
                {
                    return foot;
                }

                @Override
                public Component getDisplayName()
                {
                    return Component.translatable(MODID + ".muster");
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player)
                {
                    return new PerchMenu(containerId, inventory, foot);
                }
            });
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos)
    {
        return tile(level, pos, state);
    }

    @Override
    protected BlockEntity newLowerEntity(BlockPos pos, BlockState state)
    {
        return new PerchTile(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() || !isLower(state) ? null : createTickerHelper(type, MusterContent.PERCH_TILE, PerchTile::tick);
    }
}
