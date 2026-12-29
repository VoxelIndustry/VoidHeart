package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import org.jspecify.annotations.Nullable;

/**
 * The Verdure: what an overgrowth lays over the land and all that stands on it. A patch lies on every face round its block and never replaces what has a
 * body; here and there it climbs into a stem. A click on it reaches the block under it, so a covered chest still opens. How it creeps is {@link Verdures}'.
 */
public class VerdureBlock extends Block
{
    public enum Part implements StringRepresentable
    {
        PATCH, STEM, CROWN;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final int RIPE = 2;

    public static final IntegerProperty    STAGE = IntegerProperty.create("stage", 0, RIPE);
    public static final EnumProperty<Part> PART  = EnumProperty.create("part", Part.class);
    /** Whether what it bears gives light. */
    public static final BooleanProperty    LIT   = BooleanProperty.create("lit");

    /** How it has turned once its overgrowth is closed: see {@link AutumnRules}. */
    public static final IntegerProperty    TURN  = IntegerProperty.create("turn", AutumnRules.GREEN, AutumnRules.LITTER);

    static final int LIGHT = 11;
    /** One leaf in so many ticks lets go of a patch that has turned, and each colour's, darkest last. */
    private static final int   SHEDS  = 24;
    private static final int[] LEAVES = { 0xFFD9A62E, 0xFFB8662C, 0xFF7A5130 };

    private static final VoxelShape   STEM  = Block.column(6, 0, 16);
    /** How thick a patch is to aim at, on each face in turn. */
    private static final int          THICK = 4;
    private static final VoxelShape[] LIES  = new VoxelShape[Direction.values().length];

    static
    {
        for (var on : Direction.values())
        {
            double[] low = { 0, 0, 0 }, high = { 1, 1, 1 };
            int axis = on.getAxis().ordinal();
            if (on.getAxisDirection() == Direction.AxisDirection.POSITIVE)
                low[axis] = 1 - THICK / 16D;
            else
                high[axis] = THICK / 16D;
            LIES[on.ordinal()] = Shapes.box(low[0], low[1], low[2], high[0], high[1], high[2]);
        }
    }

    public VerdureBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STAGE, 0).setValue(PART, Part.PATCH).setValue(LIT, false).setValue(TURN, AutumnRules.GREEN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE, PART, LIT, TURN);
    }

    static boolean ripe(BlockState state)
    {
        return state.getValue(STAGE) == RIPE;
    }

    static boolean climbs(BlockState state)
    {
        return state.getBlock() instanceof VerdureBlock && state.getValue(PART) != Part.PATCH;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (climbs(state))
            return STEM;
        var shape = Shapes.empty();
        for (var on : Direction.values())
            if (Verdures.clings(level, pos, on))
                shape = Shapes.or(shape, LIES[on.ordinal()]);
        return shape.isEmpty() ? LIES[Direction.DOWN.ordinal()] : shape;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        if (climbs(state))
        {
            var under = level.getBlockState(pos.below());
            return under.is(this) && under.getValue(PART) != Part.CROWN;
        }
        return Verdures.clings(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighbor, RandomSource random)
    {
        if (!canSurvive(state, level, pos))
            return Blocks.AIR.defaultBlockState();
        // Cut through, what is left of a stem puts out a crown where it was cut
        if (direction == Direction.UP && state.getValue(PART) == Part.STEM && !climbs(neighbor))
            return state.setValue(PART, Part.CROWN);
        return state;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        Verdures.creep(level, pos, state, random);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        int turn = state.getValue(TURN);
        if (turn == AutumnRules.GREEN || turn == AutumnRules.LITTER || random.nextInt(climbs(state) ? SHEDS / 4 : SHEDS) != 0)
            return;
        level.addParticle(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, LEAVES[turn - 1]), pos.getX() + random.nextDouble(), pos.getY() + 0.3 + random.nextDouble() * 0.5,
                pos.getZ() + random.nextDouble(), 0, 0, 0);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects)
    {
        if (level instanceof ServerLevel server && entity instanceof LivingEntity living)
            Verdures.touch(server, pos, state, living);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer cutter)
            Verdures.cut(server, pos, cutter, player.getMainHandItem().is(GlebeContent.SICKLE));
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
        if (!level.getBlockState(pos).is(this))
            Verdures.uncovered(level, pos);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.is(GlebeContent.SICKLE))
            return InteractionResult.PASS;
        var through = through(state, level, pos, hit);
        return through == null ? super.useItemOn(stack, state, level, pos, player, hand, hit)
                : level.getBlockState(through.getBlockPos()).useItemOn(stack, level, player, hand, through);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var through = through(state, level, pos, hit);
        return through == null ? super.useWithoutItem(state, level, pos, player, hit)
                : level.getBlockState(through.getBlockPos()).useWithoutItem(level, player, through);
    }

    /** The click passed on to the block it lies on nearest where it landed. */
    private static @Nullable BlockHitResult through(BlockState state, BlockGetter level, BlockPos pos, BlockHitResult hit)
    {
        if (climbs(state))
            return null;
        var local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction nearest = null;
        double best = Double.MAX_VALUE;
        for (var on : Direction.values())
        {
            if (!Verdures.clings(level, pos, on))
                continue;
            double along = on.getAxis().choose(local.x, local.y, local.z);
            double distance = on.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - along : along;
            if (distance < best)
            {
                best = distance;
                nearest = on;
            }
        }
        return nearest == null ? null : new BlockHitResult(hit.getLocation(), nearest.getOpposite(), pos.relative(nearest), false);
    }
}
