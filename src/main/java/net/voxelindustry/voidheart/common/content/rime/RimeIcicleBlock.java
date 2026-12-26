package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * An icicle of the Rime Bastion, one to three blocks hanging from a ceiling: a thick base, a middle, and a tip that watches the way below. It falls once,
 * as a {@link LooseIcicle}, and breaks to nothing.
 */
public class RimeIcicleBlock extends Block implements EntityBlock
{
    public enum Segment implements StringRepresentable
    {
        BASE,
        MIDDLE,
        TIP;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase();
        }
    }

    public static final EnumProperty<Segment> SEGMENT = EnumProperty.create("segment", Segment.class);
    public static final int MAX_LENGTH = 3;

    private static final VoxelShape BASE_SHAPE = Block.column(10, 0, 16);
    private static final VoxelShape MIDDLE_SHAPE = Block.column(6, 0, 16);
    private static final VoxelShape TIP_SHAPE = Shapes.or(Block.column(4, 10, 16), Block.column(2, 3, 10));
    private static final float LOOSEN_PITCH = 0.6F;

    public RimeIcicleBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SEGMENT, Segment.TIP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SEGMENT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return switch (state.getValue(SEGMENT))
        {
            case BASE -> BASE_SHAPE;
            case MIDDLE -> MIDDLE_SHAPE;
            case TIP -> TIP_SHAPE;
        };
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        var above = level.getBlockState(pos.above());
        if (above.getBlock() instanceof RimeIcicleBlock)
            return above.getValue(SEGMENT) != Segment.TIP;
        return above.isFaceSturdy(level, pos.above(), Direction.DOWN);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random)
    {
        if (direction == Direction.UP && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(SEGMENT) == Segment.TIP ? new RimeIcicleTile(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide() || type != RimeContent.ICICLE_TILE || state.getValue(SEGMENT) != Segment.TIP)
            return null;
        return (tickLevel, pos, tickState, tile) -> ((RimeIcicleTile) tile).tickServer((ServerLevel) tickLevel);
    }

    /**
     * Takes the column above a tip out of the ceiling and lets it hang loose, shaking, before it drops.
     */
    public static @Nullable LooseIcicle loosen(ServerLevel level, BlockPos tip)
    {
        int length = 0;
        while (length < MAX_LENGTH && level.getBlockState(tip.above(length)).getBlock() instanceof RimeIcicleBlock)
            length++;
        if (length == 0)
            return null;

        // From the tip up, so no segment is left hanging from nothing and broken with a sound of its own
        for (int up = 0; up < length; up++)
            level.setBlock(tip.above(up), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, tip, VoidHeartSounds.ICICLE_LOOSEN, SoundSource.BLOCKS, 1, LOOSEN_PITCH);
        return LooseIcicle.hang(level, tip, length);
    }

    /**
     * The block a column of that length has at each height, from its tip up.
     */
    public static Segment segmentAt(int fromTip, int length)
    {
        if (fromTip == 0)
            return Segment.TIP;
        return fromTip == length - 1 ? Segment.BASE : Segment.MIDDLE;
    }
}
