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
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * One cell of a carpet glebe, lying on the ground, and the base of every other habit's cell. The glebe's saved data says whose it is; the block only
 * shows how ripe it is. Broken by any means, or left without what holds it, it tells its glebe, which forgets it and looks again round it. An offering,
 * a rune's or bone meal, brings an unripe cell on a stage.
 */
public class GlebeCellBlock extends Block implements BonemealableBlock
{
    public static final IntegerProperty STAGE   = IntegerProperty.create("stage", 0, 2);
    /** Set where a sport sprang: the one odd plant of its patch, drawn with a variegated shoot. */
    public static final BooleanProperty ODD     = BooleanProperty.create("odd");
    /** What {@link #YIELD} holds on a great plant's head, one past the yields: a value of its own rather than a state, which would double every cell's. */
    public static final int GREAT = (int) java.util.Arrays.stream(BuiltInAllele.values()).filter(allele -> allele.locus == Locus.YIELD).count();
    /** What {@link #YIELD} holds for any addon's yield: the states are fixed before addons register, so they share one and look alike. */
    public static final int BROUGHT = GREAT + 1;
    /** What {@link #YIELD} holds on the bloom a great clump of a Sessile Essence strain raises. */
    public static final int BLOOM = BROUGHT + 1;
    /** The strain's feed and yield, as their places in {@link Allele#of}, which tint its body and its glints and seeds. */
    public static final IntegerProperty FEED    = IntegerProperty.create("feed", 0, Allele.of(Locus.FEED).size() - 1);
    public static final IntegerProperty YIELD   = IntegerProperty.create("yield", 0, BLOOM);
    /**
     * Set on a stalk's foot, a trunk's foot or a creeper on the ground when a carpet borders it, as water logs a block: the carpet's growth is drawn round
     * it, so the habits overlap where they can. It is looks alone; nothing grows, yields or holds ground there.
     */
    public static final BooleanProperty UNDERGROWN = BooleanProperty.create("undergrown");

    /** A carpet's outline at each stage, as tall as its leaves stand. */
    private static final VoxelShape[] SHAPES = new VoxelShape[GlebeFoliage.CARPET_HEIGHT.length];

    static
    {
        for (int stage = 0; stage < SHAPES.length; stage++)
            SHAPES[stage] = Block.box(0, 0, 0, 16, GlebeFoliage.CARPET_HEIGHT[stage], 16);
    }

    public GlebeCellBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(ODD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE, ODD, FEED, YIELD);
    }

    /** What {@link #YIELD} holds for a strain of that yield. */
    public static int yieldValue(Allele yield)
    {
        return yield.kind() == null ? BROUGHT : Allele.of(Locus.YIELD).indexOf(yield);
    }

    /** What {@link #YIELD} holds for a strain of that yield, on a great plant's head or bloom or any other cell. */
    public static int yieldValue(Allele yield, boolean great)
    {
        return !great ? yieldValue(yield) : yield == Allele.ESSENCE ? BLOOM : GREAT;
    }

    /** What the cell yields, a great plant's head being Armed and a great bloom Essence. An addon's yield, which the state can't tell from another's, reads as none. */
    public static Allele yieldOf(BlockState state)
    {
        int yield = state.getValue(YIELD);
        if (yield == BROUGHT)
            return Allele.NOTHING;
        if (yield == BLOOM)
            return Allele.ESSENCE;
        return yield == GREAT ? Allele.ARMED : Allele.of(Locus.YIELD).get(yield);
    }

    /** Whether it is a ripe cell of a Glow strain, which lights the ground round it. */
    public static boolean glows(BlockState state)
    {
        return state.getValue(STAGE) == Glebe.Stage.RIPE.ordinal() && yieldOf(state) == Allele.GLOW;
    }

    /** Whether growth standing here is undergrown: on sturdy ground, with a carpet cell beside it. */
    public static boolean undergrown(BlockGetter level, BlockPos pos)
    {
        var below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
            return false;
        for (var side : Direction.Plane.HORIZONTAL)
        {
            if (level.getBlockState(pos.relative(side)).is(GlebeContent.GLEBE_CARPET))
                return true;
        }
        return false;
    }

    /** The state with its undergrowth looked at again, for the blocks that carry one. */
    public static BlockState withUndergrowth(BlockState state, BlockGetter level, BlockPos pos)
    {
        return state.hasProperty(UNDERGROWN) ? state.setValue(UNDERGROWN, undergrown(level, pos)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(STAGE)];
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

    /** A ripe Fruit cell gives its fruit to an empty hand, and an addon's yield what it likes. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (state.getValue(STAGE) != Glebe.Stage.RIPE.ordinal() || !player.getMainHandItem().isEmpty() || !(level instanceof ServerLevel server))
            return InteractionResult.PASS;
        return GlebeYields.pick(server, pos, player) || GlebeYields.gather(server, pos, player, InteractionHand.MAIN_HAND) ? InteractionResult.SUCCESS
                : InteractionResult.PASS;
    }

    /** A glass bottle takes a ripe Sap cell's sap, and black blood is poured out over a Blood-fed strain. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.is(VoidHeartItems.BLACK_BLOOD) && Allele.of(Locus.FEED).get(state.getValue(FEED)) == Allele.BLOOD)
        {
            if (!(level instanceof ServerLevel server))
                return InteractionResult.SUCCESS;
            return GlebeYields.pourBlood(server, pos, player, hand) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        if (state.getValue(YIELD) == BROUGHT && level instanceof ServerLevel server && !stack.isEmpty() && GlebeYields.gather(server, pos, player, hand))
            return InteractionResult.SUCCESS;
        // Where the sap of a whole planting comes up, a cell gives it without being ripe itself, which only the server knows
        boolean ripe = state.getValue(STAGE) == Glebe.Stage.RIPE.ordinal();
        if (!stack.is(Items.GLASS_BOTTLE) || !ripe && yieldOf(state) != Allele.SAP)
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel server))
            return ripe ? InteractionResult.SUCCESS : InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!GlebeYields.tap(server, pos, player, hand))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        return ripe ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        // A cell swapped for another habit's, as when a rival takes it, is still held
        if (!GlebeContent.isCell(level.getBlockState(pos)))
            GlebeState.get(level).lost(level, pos);
        if (state.is(GlebeContent.GLEBE_CANOPY) && !level.getBlockState(pos).is(GlebeContent.GLEBE_CANOPY))
            GlebeState.fellTrunk(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source)
    {
        if (state.getValue(STAGE) >= 2)
            return false;
        return !(level instanceof ServerLevel server) || GlebeState.get(server).quickens(server, pos);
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
