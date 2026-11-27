package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jetbrains.annotations.Nullable;

import static net.minecraft.world.level.block.BaseEntityBlock.createTickerHelper;

/**
 * One block of a door or gate woven of tubes. Every block of it bars the way, but only its master, in the corner at the lattice's origin, holds
 * the motion and draws the whole lattice, so the blocks themselves show nothing.
 */
public class TubeLatticeBlock extends Block implements EntityBlock
{
    /** The way the lattice's front looks. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty MASTER = BooleanProperty.create("master");

    private final TubeLattice lattice;

    public TubeLatticeBlock(Properties properties, TubeLattice lattice)
    {
        super(properties);
        this.lattice = lattice;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(MASTER, false));
    }

    public TubeLattice lattice()
    {
        return lattice;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, MASTER);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(MASTER) ? new TubeLatticeTile(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide() || !state.getValue(MASTER) ? null : createTickerHelper(type, AtelierContent.TUBE_LATTICE_TILE, TubeLatticeTile::tick);
    }
}
