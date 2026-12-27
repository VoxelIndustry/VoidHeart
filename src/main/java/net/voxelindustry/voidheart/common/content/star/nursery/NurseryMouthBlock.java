package net.voxelindustry.voidheart.common.content.star.nursery;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block of a nursery's mouth, the way its star is reached by. Its lance lays it in the rim as the nursery forms and takes it out again as it comes
 * apart. Nothing passes through it, but what the star wants sinks in where it lies.
 */
public class NurseryMouthBlock extends Block
{
    public static final IntegerProperty SPOT = IntegerProperty.create("spot", 1, NurseryLayout.MOUTHS);
    /** What lies beyond it: nothing, a seed or a star alight. */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 2);

    public NurseryMouthBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(SPOT, 1).setValue(GLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SPOT, GLOW);
    }

    static @Nullable KindlingLanceTile lanceOf(Level level, BlockPos pos, BlockState state)
    {
        var lance = pos.subtract(NurseryLayout.mouth(state.getValue(SPOT)));
        return level.isLoaded(lance) && level.getBlockEntity(lance) instanceof KindlingLanceTile tile && tile.isFormed() ? tile : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return NurseryGeometry.mouthShape(state.getValue(SPOT));
    }

    /** One left behind by a lance that went while this was not loaded goes too. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (level.isLoaded(pos.subtract(NurseryLayout.mouth(state.getValue(SPOT)))) && lanceOf(level, pos, state) == null)
            level.removeBlock(pos, false);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        var lance = lanceOf(level, pos, state);
        return lance == null ? super.useItemOn(stack, state, level, pos, player, hand, hit) : lance.useWith(player, stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var lance = lanceOf(level, pos, state);
        return lance == null ? InteractionResult.PASS : lance.use(player, true);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData)
    {
        return ItemStack.EMPTY;
    }
}
