package net.voxelindustry.voidheart.common.content.altar.ring;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import org.jspecify.annotations.Nullable;

/**
 * A block of an Accretion Ring: a plain block until a Void Altar under it finds the whole ring standing, then its piece of the ring. The altar keeps the
 * ring, so its blocks need no tile.
 */
public class AccretionRingBlock extends Block
{
    /** Which piece of a formed ring it is, 0 while loose. */
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, RingLayout.PIECES);

    public AccretionRingBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(PIECE, 0).setValue(BlockStateProperties.LIT, false));
    }

    /**
     * @return the altar holding the formed ring this block belongs to, or null
     */
    public static @Nullable VoidAltarTile holder(Level level, BlockPos pos, BlockState state)
    {
        int piece = state.getValue(PIECE);
        if (piece == 0)
            return null;
        var middle = pos.subtract(RingLayout.offset(piece));
        for (int height = RingLayout.LOWEST; height <= RingLayout.HIGHEST; height++)
        {
            var below = middle.below(height);
            if (level.isLoaded(below) && level.getBlockEntity(below) instanceof VoidAltarTile altar && altar.getRingHeight() == height)
                return altar;
        }
        return null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PIECE, BlockStateProperties.LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int piece = state.getValue(PIECE);
        return piece == 0 ? Shapes.block() : RingGeometry.shape(piece);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        int piece = state.getValue(PIECE);
        return piece == 0 ? state : state.setValue(PIECE, RingLayout.pieceAt(RingLayout.offset(piece).rotate(rotation)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        int piece = state.getValue(PIECE);
        if (piece == 0 || mirror == Mirror.NONE)
            return state;
        var offset = RingLayout.offset(piece);
        return state.setValue(PIECE, RingLayout.pieceAt(mirror == Mirror.FRONT_BACK
                ? new BlockPos(-offset.getX(), 0, offset.getZ())
                : new BlockPos(offset.getX(), 0, -offset.getZ())));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        var altar = holder(level, pos, state);
        if (altar != null)
            altar.checkRing();
    }
}
