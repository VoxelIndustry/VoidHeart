package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a carpet glebe, lying on the ground, and the base of every other habit's cell. The glebe's saved data says whose it is; the block only
 * shows how ripe it is. Broken by any means, or left without what holds it, it tells its glebe, which forgets it and looks again round it. An offering,
 * a rune's or bone meal, brings an unripe cell on a stage.
 */
public class GlebeCellBlock extends Block implements BonemealableBlock
{
    public static final IntegerProperty STAGE   = IntegerProperty.create("stage", 0, 2);
    /** Set on a ripe cell of a Glow strain, which lights the ground round it. */
    public static final BooleanProperty GLOWING = BooleanProperty.create("glowing");
    /** The strain's feed and yield, as their places in {@link Allele#of}, which tint its body and its glints and seeds. */
    public static final IntegerProperty FEED    = IntegerProperty.create("feed", 0, Allele.of(Locus.FEED).size() - 1);
    public static final IntegerProperty YIELD   = IntegerProperty.create("yield", 0, Allele.of(Locus.YIELD).size() - 1);

    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public GlebeCellBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(GLOWING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE, GLOWING, FEED, YIELD);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random)
    {
        if (direction == Direction.DOWN && !canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        if (level instanceof ServerLevel server)
            GlebeState.get(server).wake(pos);
        return state;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects)
    {
        if (level instanceof ServerLevel server)
            GlebeTempers.touch(server, pos, entity);
    }

    /** A ripe Fruit cell gives its fruit to an empty hand. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (state.getValue(STAGE) != Glebe.Stage.RIPE.ordinal() || !player.getMainHandItem().isEmpty() || !(level instanceof ServerLevel server))
            return InteractionResult.PASS;
        return GlebeYields.pick(server, pos, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** A glass bottle takes a ripe Sap cell's sap. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(Items.GLASS_BOTTLE) || state.getValue(STAGE) != Glebe.Stage.RIPE.ordinal())
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;
        return GlebeYields.tap(server, pos, player, hand) ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        // A cell swapped for another habit's, as when a rival takes it, is still held
        if (!GlebeContent.isCell(level.getBlockState(pos)))
            GlebeState.get(level).lost(pos);
        if (state.is(GlebeContent.GLEBE_CANOPY) && !level.getBlockState(pos).is(GlebeContent.GLEBE_CANOPY))
            GlebeState.fellTrunk(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source)
    {
        if (state.getValue(STAGE) >= 2)
            return false;
        return !(level instanceof ServerLevel server) || GlebeState.get(server).glebe().cell(pos.asLong()) != null;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source)
    {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source)
    {
        GlebeState.get(level).quicken(level, pos);
    }
}
