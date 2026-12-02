package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreadeableBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Veins the breach grows over what its flesh can't turn, chests and machines and bedrock, and that creep on over its flesh as a lace. They lie on a face
 * as vines do, but cling to any block whose body comes near that face, so a chest a sixteenth in from its edges is covered too. A click on a vein reaches
 * the block under it, so a covered chest still opens. They creep only within a breach's reach, a face at a time on random ticks, and now and then bud
 * a cluster of pus ({@link BreachPustuleBlock}). Each keeps where it
 * stands as its {@link #PIECE}, so its faces show their part of one network drawn across several blocks ({@link SheetTiling}).
 */
public class BreachVeinBlock extends MultifaceSpreadeableBlock
{
    public static final IntegerProperty PIECE = BreachFleshBlock.PIECE;

    // How near the face of its block a body must come for a vein to lie on it
    private static final double CLING      = 3 / 16D;
    // And how much of that face it must fill
    private static final double CLING_AREA = 0.5;

    private final MultifaceSpreader creep = new MultifaceSpreader(new Creep(this));

    public BreachVeinBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MultifaceSpreader getSpreader()
    {
        return creep;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(PIECE);
    }

    /**
     * A vein as it stands at a spot, showing that spot's part of the network.
     */
    public static BlockState at(BlockState state, BlockPos pos)
    {
        return BreachFleshBlock.at(state, pos);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockState oldState, BlockGetter level, BlockPos placementPos, Direction placementDirection)
    {
        var state = super.getStateForPlacement(oldState, level, placementPos, placementDirection);
        return state == null ? null : at(state, placementPos);
    }

    /**
     * Whether a vein at a spot can lie on the face of its neighbour toward it.
     */
    public static boolean clingsTo(BlockGetter level, Direction towardNeighbour, BlockPos neighbourPos, BlockState neighbour)
    {
        if (neighbour.isAir() || neighbour.getBlock() instanceof MultifaceBlock || neighbour.getBlock() instanceof LiquidBlock
                || neighbour.is(InvasionContent.BREACH_CORE))
            return false;
        if (MultifaceBlock.canAttachTo(level, towardNeighbour, neighbourPos, neighbour))
            return true;
        var shape = neighbour.getCollisionShape(level, neighbourPos);
        if (shape.isEmpty())
            return false;
        var face = towardNeighbour.getOpposite();
        var axis = face.getAxis();
        boolean near = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(axis) >= 1 - CLING : shape.min(axis) <= CLING;
        if (!near)
            return false;
        var bounds = shape.bounds();
        double area = switch (axis)
        {
            case X -> bounds.getYsize() * bounds.getZsize();
            case Y -> bounds.getXsize() * bounds.getZsize();
            case Z -> bounds.getXsize() * bounds.getYsize();
        };
        return area >= CLING_AREA;
    }

    /**
     * Grows veins over every open face of the block at a spot, as the flesh does to what it can't turn.
     *
     * @return how many faces it covered
     */
    public static int cover(ServerLevel level, BlockPos pos)
    {
        var covered = level.getBlockState(pos);
        int grown = 0;
        for (var toward : DIRECTIONS)
        {
            var spot = pos.relative(toward);
            if (level.isOutsideBuildHeight(spot))
                continue;
            var there = level.getBlockState(spot);
            if (!there.isAir() && !there.is(InvasionContent.BREACH_VEIN))
                continue;
            var face = toward.getOpposite();
            if (!clingsTo(level, face, pos, covered))
                continue;
            var vein = there.is(InvasionContent.BREACH_VEIN) ? there : at(InvasionContent.BREACH_VEIN.defaultBlockState(), spot);
            if (hasFace(vein, face))
                continue;
            level.setBlock(spot, vein.setValue(getFaceProperty(face), true), Block.UPDATE_ALL);
            grown++;
        }
        return grown;
    }

    /**
     * Sprouts one vein lying on the top of a block of flesh, if open air stands over it.
     */
    public static boolean sprout(ServerLevel level, BlockPos on)
    {
        var above = on.above();
        if (level.isOutsideBuildHeight(above) || !level.getBlockState(above).isAir() || !growsOn(level.getBlockState(on)))
            return false;
        return level.setBlock(above, at(InvasionContent.BREACH_VEIN.defaultBlockState(), above).setValue(getFaceProperty(Direction.DOWN), true),
                Block.UPDATE_ALL);
    }

    /**
     * What veins creep onto: the breach's flesh, and whatever it covers rather than turns.
     */
    static boolean growsOn(BlockState state)
    {
        if (state.is(InvasionContent.BREACH_CORE) || state.is(InvasionContent.BREACH_VEIN) || state.is(InvasionContent.BREACH_ACID)
                || state.is(InvasionContent.BREACH_PUSTULE))
            return false;
        return FleshBlocks.isFlesh(state) || FleshBlocks.holdsEntity(state);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!Breaches.reaches(level, pos))
            return;
        if (random.nextFloat() < InvasionBalance.PUSTULE_BUD_CHANCE && BreachPustuleBlock.bud(level, pos, state, random))
            return;
        if (random.nextFloat() < InvasionBalance.VEIN_CREEP_CHANCE)
            creep.spreadFromRandomFaceTowardRandomDirection(state, level, pos, random);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random)
    {
        if (state.getValue(WATERLOGGED))
            ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (!hasAnyFace(state))
            return Blocks.AIR.defaultBlockState();
        if (!hasFace(state, directionToNeighbour) || clingsTo(level, directionToNeighbour, neighbourPos, neighbourState))
            return state;
        var without = state.setValue(getFaceProperty(directionToNeighbour), false);
        return hasAnyFace(without) ? without : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        boolean any = false;
        for (var direction : DIRECTIONS)
        {
            if (!hasFace(state, direction))
                continue;
            var neighbourPos = pos.relative(direction);
            if (!clingsTo(level, direction, neighbourPos, level.getBlockState(neighbourPos)))
                return false;
            any = true;
        }
        return any;
    }

    @Override
    public boolean isValidStateForPlacement(BlockGetter level, BlockState oldState, BlockPos placementPos, Direction placementDirection)
    {
        if (oldState.is(this) && hasFace(oldState, placementDirection))
            return false;
        var neighbourPos = placementPos.relative(placementDirection);
        return clingsTo(level, placementDirection, neighbourPos, level.getBlockState(neighbourPos));
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return state.getFluidState().isEmpty();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit)
    {
        var through = through(state, pos, hit);
        return through == null ? super.useItemOn(stack, state, level, pos, player, hand, hit)
                : level.getBlockState(through.getBlockPos()).useItemOn(stack, level, player, hand, through);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var through = through(state, pos, hit);
        return through == null ? super.useWithoutItem(state, level, pos, player, hit)
                : level.getBlockState(through.getBlockPos()).useWithoutItem(level, player, through);
    }

    /**
     * The click passed on to the block under the face it struck: the face nearest where it landed.
     */
    private static @Nullable BlockHitResult through(BlockState state, BlockPos pos, BlockHitResult hit)
    {
        var local = hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
        Direction nearest = null;
        double best = Double.MAX_VALUE;
        for (var face : DIRECTIONS)
        {
            if (!hasFace(state, face))
                continue;
            double along = face.getAxis().choose(local.x, local.y, local.z);
            double distance = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - along : along;
            if (distance < best)
            {
                best = distance;
                nearest = face;
            }
        }
        if (nearest == null)
            return null;
        return new BlockHitResult(hit.getLocation(), nearest.getOpposite(), pos.relative(nearest), false);
    }

    /**
     * Creeps into air beside it, onto flesh or what the flesh covers.
     */
    private static final class Creep extends MultifaceSpreader.DefaultSpreaderConfig
    {
        Creep(MultifaceBlock block)
        {
            super(block);
        }

        @Override
        protected boolean stateCanBeReplaced(BlockGetter level, BlockPos sourcePos, BlockPos placementPos, Direction placementDirection,
                BlockState existingState)
        {
            if (!existingState.isAir() && !existingState.is(block))
                return false;
            return growsOn(level.getBlockState(placementPos.relative(placementDirection)));
        }
    }
}
