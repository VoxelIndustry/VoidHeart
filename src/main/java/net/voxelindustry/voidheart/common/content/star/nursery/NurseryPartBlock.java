package net.voxelindustry.voidheart.common.content.star.nursery;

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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block of a nursery: a plain block until a lance finds the whole nursery standing under it, then the piece of it that lies there. Used once formed, it
 * acts on the lance.
 */
public abstract class NurseryPartBlock extends Block
{
    /** The side of the nursery its quarter lies on. */
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    protected NurseryPartBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(spot(), 0).setValue(FACING, Direction.NORTH));
    }

    public abstract NurseryLayout.Kind kind();

    /** Which of its kind it is in its quarter, 0 while loose. Asked for while the block is still being made. */
    public abstract IntegerProperty spot();

    /** What it shows at its place in the quarter to a side. */
    BlockState formed(int spot, Direction side)
    {
        return defaultBlockState().setValue(spot(), spot).setValue(FACING, side);
    }

    /** The lance of the nursery a block is a piece of, or null while it is loose. */
    public static @Nullable KindlingLanceTile lanceOf(Level level, BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof NurseryPartBlock block) || state.getValue(block.spot()) == 0)
            return null;
        var lance = pos.subtract(NurseryLayout.part(block.kind(), state.getValue(block.spot())).offset(state.getValue(FACING)));
        return level.isLoaded(lance) && level.getBlockEntity(lance) instanceof KindlingLanceTile tile && tile.isFormed() ? tile : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(spot(), FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int spot = state.getValue(spot());
        return spot == 0 ? Shapes.block() : NurseryGeometry.shape(kind(), spot, state.getValue(FACING));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state)
    {
        return state.getValue(spot()) != 0;
    }

    /** One left as a piece by a lance that went while this was not loaded is loose again. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        int spot = state.getValue(spot());
        if (spot != 0 && level.isLoaded(pos.subtract(NurseryLayout.part(kind(), spot).offset(state.getValue(FACING)))) && lanceOf(level, pos, state) == null)
            level.setBlockAndUpdate(pos, defaultBlockState());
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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        var lance = lanceOf(level, pos, state);
        return lance == null ? super.useItemOn(stack, state, level, pos, player, hand, hit) : lance.useWith(player, stack);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        var lance = lanceOf(level, pos, state);
        return lance == null ? InteractionResult.PASS : lance.use(player, false);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        var lance = lanceOf(level, pos, state);
        if (lance != null)
            lance.requestCheck();
    }

    public static class Kerb extends NurseryPartBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, NurseryLayout.KERBS);

        public Kerb(Properties properties)
        {
            super(properties);
        }

        @Override
        public NurseryLayout.Kind kind()
        {
            return NurseryLayout.Kind.KERB;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }
    }

    public static class Rib extends NurseryPartBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, NurseryLayout.RIBS);

        public Rib(Properties properties)
        {
            super(properties);
        }

        @Override
        public NurseryLayout.Kind kind()
        {
            return NurseryLayout.Kind.RIB;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }
    }

    /** Where relays feed the star: its tile passes on what the star will take. */
    public static class Sluice extends NurseryPartBlock implements EntityBlock
    {
        public static final IntegerProperty SPOT = IntegerProperty.create("spot", 0, 1);

        public Sluice(Properties properties)
        {
            super(properties);
        }

        @Override
        public NurseryLayout.Kind kind()
        {
            return NurseryLayout.Kind.SLUICE;
        }

        @Override
        public IntegerProperty spot()
        {
            return SPOT;
        }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
        {
            return new NurserySluiceTile(pos, state);
        }
    }
}
