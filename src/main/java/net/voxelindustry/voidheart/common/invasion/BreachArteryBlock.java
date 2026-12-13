package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * A length of artery, the thick cord a gathering breach runs over the land from each infestation's nexus back to its flesh, along which the infestation's
 * mass flows home. It lies on the ground as a carpet does, a low cord coming in from the side its mass comes {@link #FROM} and leaving by the side it flows
 * {@link #FLOW} to, a face or a corner, so the whole cord can be followed from block to block and runs aslant corner to corner. Where the next length lies
 * higher, the arm toward it climbs the face of the step ({@link #CLIMBS_FROM}, {@link #CLIMBS_FLOW}), and {@link BreachArteryDrapeBlock}s carry it on up
 * a taller one to the ledge. Under water it lies on the bottom of the top water block, waterlogged. Cut, the
 * infestation's mass stops reaching the breach until the cord grows back ({@link Arteries}); left without a live infestation to carry for, it dries away.
 */
public class BreachArteryBlock extends Block implements SimpleWaterloggedBlock
{
    public static final EnumProperty<ArterySide> FLOW        = EnumProperty.create("flow", ArterySide.class);
    public static final EnumProperty<ArterySide> FROM        = EnumProperty.create("from", ArterySide.class);
    public static final BooleanProperty         WATERLOGGED = BlockStateProperties.WATERLOGGED;
    // Whether the arm to the side its mass comes from, or the one it flows to, climbs the face of a step up to a length lying higher
    public static final BooleanProperty         CLIMBS_FROM = BooleanProperty.create("climbs_from");
    public static final BooleanProperty         CLIMBS_FLOW = BooleanProperty.create("climbs_flow");

    // The cord's thickness, and the knot where its two arms meet, in sixteenths
    public static final int HEIGHT = 5;
    public static final int HALF   = 3;
    // The knot swells a little over the cord, so its top never lies in the arms' plane
    public static final int KNOT_HEIGHT = 6;

    private static final VoxelShape                  KNOT   = Block.box(8 - HALF - 1, 0, 8 - HALF - 1, 8 + HALF + 1, KNOT_HEIGHT, 8 + HALF + 1);
    private static final Map<ArterySide, VoxelShape> ARMS   = new EnumMap<>(ArterySide.class);
    private static final Map<ArterySide, VoxelShape> CLIMBS = new EnumMap<>(ArterySide.class);
    // Each pair of arms with the knot and their climbs, made once on first asking
    private static final VoxelShape[]                SHAPES = new VoxelShape[ArterySide.values().length * ArterySide.values().length * 4];

    static
    {
        for (var side : ArterySide.values())
        {
            if (!side.isCorner())
            {
                // From the middle out to the face, as wide as the cord
                double x0 = side.dx() < 0 ? 0 : side.dx() > 0 ? 8 : 8 - HALF, x1 = side.dx() < 0 ? 8 : side.dx() > 0 ? 16 : 8 + HALF;
                double z0 = side.dz() < 0 ? 0 : side.dz() > 0 ? 8 : 8 - HALF, z1 = side.dz() < 0 ? 8 : side.dz() > 0 ? 16 : 8 + HALF;
                ARMS.put(side, Block.box(x0, 0, z0, x1, HEIGHT, z1));
                continue;
            }
            // Out to the corner in two steps of square, near enough the slanting cord to stand on
            var shape = Shapes.empty();
            for (double along : new double[] { 4.5, 7.5 })
            {
                double cx = 8 + side.dx() * along, cz = 8 + side.dz() * along;
                shape = Shapes.or(shape, Block.box(Math.max(0, cx - HALF), 0, Math.max(0, cz - HALF), Math.min(16, cx + HALF), HEIGHT, Math.min(16, cz + HALF)));
            }
            ARMS.put(side, shape);
        }
        for (var side : ArterySide.values())
            CLIMBS.put(side, climb(side, HEIGHT, 16));
    }

    /**
     * Where a cord climbing the face or corner on a side stands in its block, between two heights.
     */
    static VoxelShape climb(ArterySide side, double from, double to)
    {
        int depth = HEIGHT;
        double x0 = side.dx() < 0 ? 0 : side.dx() > 0 ? 16 - depth : 8 - HALF, x1 = side.dx() < 0 ? depth : side.dx() > 0 ? 16 : 8 + HALF;
        double z0 = side.dz() < 0 ? 0 : side.dz() > 0 ? 16 - depth : 8 - HALF, z1 = side.dz() < 0 ? depth : side.dz() > 0 ? 16 : 8 + HALF;
        return Block.box(x0, from, z0, x1, to, z1);
    }

    public BreachArteryBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLOW, ArterySide.NORTH).setValue(FROM, ArterySide.SOUTH).setValue(WATERLOGGED, false)
                .setValue(CLIMBS_FROM, false).setValue(CLIMBS_FLOW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FLOW, FROM, WATERLOGGED, CLIMBS_FROM, CLIMBS_FLOW);
    }

    /**
     * A length coming in from one side and flowing out by another, waterlogged if it is laid in water.
     */
    public BlockState laid(ArterySide from, ArterySide flow, boolean water)
    {
        return defaultBlockState().setValue(FROM, from).setValue(FLOW, flow).setValue(WATERLOGGED, water);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        boolean climbsFrom = state.getValue(CLIMBS_FROM), climbsFlow = state.getValue(CLIMBS_FLOW);
        int key = ((state.getValue(FROM).ordinal() * ArterySide.values().length + state.getValue(FLOW).ordinal()) * 2 + (climbsFrom ? 1 : 0)) * 2
                  + (climbsFlow ? 1 : 0);
        var shape = SHAPES[key];
        if (shape == null)
        {
            shape = Shapes.or(KNOT, ARMS.get(state.getValue(FLOW)), ARMS.get(state.getValue(FROM)));
            if (climbsFrom)
                shape = Shapes.or(shape, CLIMBS.get(state.getValue(FROM)));
            if (climbsFlow)
                shape = Shapes.or(shape, CLIMBS.get(state.getValue(FLOW)));
            SHAPES[key] = shape;
        }
        return shape;
    }

    /**
     * Only the cord lying on the ground stands in the way: a climbing arm hangs against its step as a drape does, and never bars a corner.
     */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        if (!state.getValue(CLIMBS_FROM) && !state.getValue(CLIMBS_FLOW))
            return getShape(state, level, pos, context);
        return getShape(state.setValue(CLIMBS_FROM, false).setValue(CLIMBS_FLOW, false), level, pos, context);
    }

    @Override
    protected FluidState getFluidState(BlockState state)
    {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos,
            BlockState neighborState, RandomSource random)
    {
        if (state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        // It lies on what is under it, and goes with it
        if (direction == Direction.DOWN && !canSurvive(state, level, pos))
            return state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var below = level.getBlockState(pos.below());
        return below.isFaceSturdy(level, pos.below(), Direction.UP) || below.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return true;
    }

    /**
     * A length no live infestation carries for any more, its breach closed or its nexus broken and not replanted, dries away.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!Arteries.carried(level, pos))
            level.setBlockAndUpdate(pos, state.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    /**
     * Gone for whatever reason, a blade, a blast or the land under it, the cord is cut there.
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this))
            Arteries.cut(level, pos);
    }
}
