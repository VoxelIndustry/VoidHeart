package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The trunk a canopy strain stands up from where it was planted, holding its roof over the ground. It is no cell: the glebe never counts, contests or
 * spreads it, it is laid with the canopy's first cell and taken up when that cell goes, and broken it gives nothing. Tinted by its strain's feed. Its top
 * segment's post reaches on into the canopy's block, up to the slab hung at its top. What a canopy bearing fruit or sap gathers in it is taken out of any
 * of its segments ({@link TrunkLarder}), and spills once the one right under the canopy goes.
 */
public class GlebeTrunkBlock extends Block
{
    /** Whether this is the segment right under the canopy, whose post reaches on up to it. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    /** Whether the segment right under the canopy holds enough of what it bears to swell. */
    public static final BooleanProperty SWOLLEN = BooleanProperty.create("swollen");

    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public GlebeTrunkBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GlebeCellBlock.FEED, 0).setValue(TOP, false).setValue(GlebeCellBlock.UNDERGROWN, false).setValue(SWOLLEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(GlebeCellBlock.FEED, TOP, GlebeCellBlock.UNDERGROWN, SWOLLEN);
    }

    /** An empty hand takes out the fruit gathered in it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!player.getMainHandItem().isEmpty() || !(level instanceof ServerLevel server))
            return InteractionResult.PASS;
        return GlebeHarmonies.pick(server, pos, player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    /** A glass bottle draws off the sap gathered in it. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(Items.GLASS_BOTTLE) || !(level instanceof ServerLevel server))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        return GlebeHarmonies.tap(server, pos, player, hand) ? InteractionResult.SUCCESS_SERVER : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        if (state.getValue(TOP) && !level.getBlockState(pos).is(this))
            GlebeHarmonies.spill(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }

    /** A trunk's foot standing in a carpet is undergrown by it. */
    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks,
                                     BlockPos pos, net.minecraft.core.Direction direction, BlockPos neighborPos, BlockState neighbor,
                                     net.minecraft.util.RandomSource random)
    {
        return direction == net.minecraft.core.Direction.UP ? state : GlebeCellBlock.withUndergrowth(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }
}
