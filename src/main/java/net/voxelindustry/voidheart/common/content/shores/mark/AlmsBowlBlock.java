package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.AlmsGreed;

/**
 * A stone bowl on one of the Almoner's alms tables, heaped with coin. Flung from at someone greedy ({@link AlmsShrines}), it lies empty a while and heaps
 * again on a tick it schedules, so a bowl emptied before the world was saved heaps all the same. Nothing breaks it.
 */
public class AlmsBowlBlock extends Block
{
    public static final BooleanProperty HEAPED = BooleanProperty.create("heaped");

    /** Its boxes, in pixels: its foot, its body, and the heap of coin standing over its rim. */
    public static final double[] FOOT = { 5, 0, 5, 11, 1, 11 };
    public static final double[] BODY = { 3, 1, 3, 13, 5, 13 };
    public static final double[] HEAP = { 5, 5, 5, 11, 7, 11 };

    private static final VoxelShape EMPTY_SHAPE  = Shapes.or(box(FOOT), box(BODY));
    private static final VoxelShape HEAPED_SHAPE = Shapes.or(EMPTY_SHAPE, box(HEAP));
    /** Gold rising as it heaps again. */
    private static final int        HEAPS        = 6;

    public AlmsBowlBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any().setValue(HEAPED, true));
    }

    private static VoxelShape box(double[] box)
    {
        return Block.box(box[0], box[1], box[2], box[3], box[4], box[5]);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(HEAPED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(HEAPED) ? HEAPED_SHAPE : EMPTY_SHAPE;
    }

    /** Whether a bowl stands heaped at a block. */
    public static boolean heaped(BlockState state)
    {
        return state.getBlock() instanceof AlmsBowlBlock && state.getValue(HEAPED);
    }

    /** Empties a bowl flung from, to heap again in {@link AlmsGreed#REFILL}. */
    public static void spend(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!heaped(state))
            return;
        level.setBlockAndUpdate(pos, state.setValue(HEAPED, false));
        level.scheduleTick(pos, state.getBlock(), AlmsGreed.REFILL);
    }

    /** Heaps a bowl again at once, as its refill does. */
    public static void heap(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AlmsBowlBlock) || state.getValue(HEAPED))
            return;
        level.setBlockAndUpdate(pos, state.setValue(HEAPED, true));
        level.sendParticles(new DustParticleOptions(BitingCoin.GOLD, 0.6F), pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, HEAPS, 0.15, 0.05, 0.15, 0.01);
        level.playSound(null, pos, VoidHeartSounds.BITING_COIN_LAND, SoundSource.BLOCKS, 0.4F, 0.8F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        heap(level, pos);
    }
}
