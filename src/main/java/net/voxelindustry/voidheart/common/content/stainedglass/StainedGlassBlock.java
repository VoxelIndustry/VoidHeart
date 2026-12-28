package net.voxelindustry.voidheart.common.content.stainedglass;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * A stained glass window, each of its blocks one tile of its picture. It is set in and comes out whole: a tile goes as soon as one beside it does, and only
 * the first drops the window. Its picture reads right from the way it faces and reversed from behind.
 */
public class StainedGlassBlock extends HorizontalDirectionalBlock implements EntityBlock
{
    private static final VoxelShape ACROSS_X = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape ACROSS_Z = Block.box(7, 0, 0, 9, 16, 16);

    private final StainedGlass    glass;
    private final IntegerProperty tile;

    public StainedGlassBlock(StainedGlass glass, Properties properties)
    {
        // Set before the superclass asks for the block's states
        this.glass = glass;
        this.tile = IntegerProperty.create("tile", 0, glass.tiles() - 1);
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(tile, 0));
    }

    public StainedGlass glass()
    {
        return glass;
    }

    public IntegerProperty tileProperty()
    {
        return tile;
    }

    public int tileOf(BlockState state)
    {
        return state.getValue(tile);
    }

    public BlockState state(Direction facing, int tileIndex)
    {
        return defaultBlockState().setValue(FACING, facing).setValue(tile, tileIndex);
    }

    /** The way to the right of whoever looks at a front facing this way. */
    public static Direction right(Direction facing)
    {
        return facing.getCounterClockWise();
    }

    /** Whether a side of a window's block is one of its edges to the left and right, which a wall joins, rather than its front or back. */
    public static boolean joinsWall(BlockState state, Direction side)
    {
        return side.getAxis().isHorizontal() && side.getAxis() != state.getValue(FACING).getAxis();
    }

    /** The window's lower left block. */
    public BlockPos corner(BlockPos pos, BlockState state)
    {
        int index = tileOf(state);
        return pos.relative(right(state.getValue(FACING)), -glass.column(index)).below(glass.row(index));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, tile);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context)
    {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var facing = context.getHorizontalDirection().getOpposite();
        var right = right(facing);
        var fit = GlassFitting.of(glass, (across, up) ->
        {
            var at = pos.relative(right, across).above(up);
            return !level.isOutsideBuildHeight(at) && level.getWorldBorder().isWithinBounds(at) && level.getBlockState(at).canBeReplaced(context);
        }, context.getClickedFace() == Direction.DOWN);
        if (fit == null)
            return null;
        var state = state(facing, glass.tile(fit.column(), fit.row()));
        var corner = corner(pos, state);
        for (int index = 0; index < glass.tiles(); index++)
            if (!level.isUnobstructed(state, at(corner, right, index), CollisionContext.placementContext(context.getPlayer())))
                return null;
        return state;
    }

    /** Where a tile of a window lies from its lower left block. */
    public BlockPos at(BlockPos corner, Direction right, int index)
    {
        return corner.relative(right, glass.column(index)).above(glass.row(index));
    }

    /**
     * Empties a window's whole place before its first block stands, as vanilla does for a door: tall grass or a vine losing its other part while the window is
     * set in would otherwise leave air beside a tile, which would take the window down.
     */
    void clearFor(Level level, BlockPos pos, BlockState state)
    {
        var right = right(state.getValue(FACING));
        var corner = corner(pos, state);
        for (int index = 0; index < glass.tiles(); index++)
        {
            var at = at(corner, right, index);
            if (!level.getBlockState(at).isAir())
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide())
            return;
        var facing = state.getValue(FACING);
        var corner = corner(pos, state);
        for (int index = 0; index < glass.tiles(); index++)
        {
            var at = at(corner, right(facing), index);
            if (!at.equals(pos))
                level.setBlock(at, state.setValue(tile, index), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction toNeighbour, BlockPos neighbourPos,
                                     BlockState neighbour, RandomSource random)
    {
        var right = right(state.getValue(FACING));
        int across = toNeighbour == right ? 1 : toNeighbour == right.getOpposite() ? -1 : 0;
        int up = toNeighbour.getStepY();
        int index = tileOf(state);
        if ((across != 0 || up != 0) && glass.holds(index, across, up)
            && neighbour != state.setValue(tile, glass.tile(glass.column(index) + across, glass.row(index) + up)))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, toNeighbour, neighbourPos, neighbour, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide())
            takeDown(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * Takes down the rest of a window as a player breaks one of its blocks, dropping it unless their digging gives nothing. Left to go one by one, as they do
     * from anything else, every block of it would sound at once, so here only some shatter aloud.
     */
    private void takeDown(Level level, BlockPos pos, BlockState state, Player player)
    {
        var right = right(state.getValue(FACING));
        var corner = corner(pos, state);
        var gone = new ArrayList<BlockPos>();
        for (int index = 0; index < glass.tiles(); index++)
        {
            var at = at(corner, right, index);
            if (at.equals(pos) || level.getBlockState(at) != state.setValue(tile, index))
                continue;
            if (index == 0 && !player.preventsBlockDrops())
                dropResources(state.setValue(tile, 0), level, at, null, player, player.getMainHandItem());
            // Told to the player breaking it too, whose client only shatters the block they struck
            if (glass.column(index) % 2 == 0 && glass.row(index) % 2 == 0)
                level.levelEvent(null, LevelEvent.PARTICLES_DESTROY_BLOCK, at, Block.getId(state));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            gone.add(at);
        }
        // Whatever joined the window lets go of it, now that no block of its own is left to
        for (var at : gone)
            for (var side : Direction.values())
                if (!level.getBlockState(at.relative(side)).is(this))
                    level.neighborShapeChanged(side.getOpposite(), at.relative(side), at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL, 512);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        if (mirror == Mirror.NONE)
            return state;
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(tile, glass.mirrored(tileOf(state)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ACROSS_X : ACROSS_Z;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos)
    {
        return 1;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state)
    {
        return true;
    }

    /** Only the first tile has one, which draws the light of the whole window. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return tileOf(state) == 0 ? new StainedGlassTile(pos, state) : null;
    }
}
