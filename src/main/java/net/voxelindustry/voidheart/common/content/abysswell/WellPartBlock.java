package net.voxelindustry.voidheart.common.content.abysswell;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block of an Abyss Well: a plain block until its heart finds the whole well standing round it, then the piece of it that lies there. Used once
 * formed, it acts on the heart.
 */
public abstract class WellPartBlock extends Block
{
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    protected WellPartBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(spot(), 0).setValue(FACING, Direction.NORTH));
    }

    public abstract WellLayout.Kind kind();

    /** Which of its kind it is in the formed well, 0 while loose. Asked for while the block is still being made. */
    public abstract IntegerProperty spot();

    public BlockState loose()
    {
        return defaultBlockState();
    }

    /** What it shows at its place in a well facing this way. */
    public BlockState formed(int spot, Direction facing, boolean open)
    {
        return defaultBlockState().setValue(spot(), spot).setValue(FACING, facing);
    }

    /** Whether this block is held by another formed well than the one whose heart stands here: two may stand side by side, but never share a block. */
    boolean isHeldByAnother(Level level, BlockPos pos, BlockState state, BlockPos heart)
    {
        int spot = state.getValue(spot());
        if (spot == 0)
            return false;
        var holder = pos.subtract(WellLayout.part(kind(), spot).offset(state.getValue(FACING)));
        return !holder.equals(heart) && level.isLoaded(holder) && level.getBlockEntity(holder) instanceof WellHeartTile well && well.isFormed();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(spot(), FACING);
    }

    protected boolean isOpen(BlockState state)
    {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int spot = state.getValue(spot());
        return spot == 0 ? Shapes.block() : WellGeometry.shape(kind(), spot, state.getValue(FACING), isOpen(state));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var heart = state.getValue(spot()) == 0 ? null : WellHeartTile.heartOf(level, pos, kind());
        return heart == null ? InteractionResult.PASS : heart.use(player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        var heart = state.getValue(spot()) == 0 ? null : WellHeartTile.heartOf(level, pos, kind());
        if (heart != null)
            heart.requestCheck();
    }

    /** The mirror: the well's whole front, which one walks into once its portal stands. */
    public static class Pane extends WellPartBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, WellLayout.PANES);
        public static final BooleanProperty OPEN = BooleanProperty.create("open");

        public Pane(Properties properties)
        {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(OPEN, false));
        }

        @Override
        public WellLayout.Kind kind()
        {
            return WellLayout.Kind.PANE;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }

        @Override
        public BlockState formed(int spot, Direction facing, boolean open)
        {
            return super.formed(spot, facing, open).setValue(OPEN, open);
        }

        @Override
        protected boolean isOpen(BlockState state)
        {
            return state.getValue(OPEN);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
        {
            super.createBlockStateDefinition(builder);
            builder.add(OPEN);
        }
    }

    public static class Stay extends WellPartBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, WellLayout.STAYS);

        public Stay(Properties properties)
        {
            super(properties);
        }

        @Override
        public WellLayout.Kind kind()
        {
            return WellLayout.Kind.STAY;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }
    }

    public static class Casing extends WellPartBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, WellLayout.CASINGS);

        public Casing(Properties properties)
        {
            super(properties);
        }

        @Override
        public WellLayout.Kind kind()
        {
            return WellLayout.Kind.CASING;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }
    }

    /** Where relays feed the well: its tile takes for the heart. */
    public static class Throat extends WellPartBlock implements EntityBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, 1);

        public Throat(Properties properties)
        {
            super(properties);
        }

        @Override
        public WellLayout.Kind kind()
        {
            return WellLayout.Kind.THROAT;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
        {
            return new WellThroatTile(pos, state);
        }
    }
}
