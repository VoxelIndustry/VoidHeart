package net.voxelindustry.voidheart.common.content.shores.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.AvenueLight;

/**
 * The lamp atop one of the Lamplighter's avenue posts, a cage of pale stone sooted black by its flame. Cold until someone stands at its post a moment
 * ({@link AvenueLamps}), then burning, guttering and out again on its own clock ({@link AvenueLight}), giving light while it burns; the army keeps out of
 * that light. Nothing breaks it.
 */
public class AvenueLampBlock extends Block
{
    public static final IntegerProperty FLAME = IntegerProperty.create("flame", AvenueLight.OUT, AvenueLight.LIT);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 10, 13), Block.box(2.5, 10, 2.5, 13.5, 12, 13.5), Block.box(5, 12, 5, 11, 14, 11), Block.box(7, 14, 7, 9, 16, 9));
    /** Where its wick stands in the block, for embers and smoke. */
    public static final double      WICK  = 3 / 16.0;
    /** The embers kindling it, the hall's lamps' colour. */
    private static final int        EMBER = 0xFFB060;

    public AvenueLampBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLAME, AvenueLight.OUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FLAME);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    public static int light(BlockState state)
    {
        return AvenueLight.light(state.getValue(FLAME));
    }

    /** Kindles a cold lamp, which burns until it gutters and goes out. */
    public static void kindle(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AvenueLampBlock) || state.getValue(FLAME) != AvenueLight.OUT)
            return;
        level.setBlock(pos, state.setValue(FLAME, AvenueLight.LIT), UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), AvenueLight.BURN);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, VoidHeartSounds.LAMPLIGHTER_KINDLE, SoundSource.BLOCKS, 1.5F, 1.1F);
        level.sendParticles(new DustParticleOptions(EMBER, 0.8F), pos.getX() + 0.5, pos.getY() + WICK + 0.2, pos.getZ() + 0.5, 8, 0.12, 0.1, 0.12, 0.02);
    }

    /** Sparks at the wick of a lamp being kindled, more as it comes. */
    public static void spark(ServerLevel level, BlockPos pos, double share)
    {
        int sparks = 1 + (int) (share * 3);
        level.sendParticles(new DustParticleOptions(EMBER, 0.6F), pos.getX() + 0.5, pos.getY() + WICK + 0.1, pos.getZ() + 0.5, sparks, 0.06, 0.04, 0.06, 0.01);
    }

    /** Puts a lamp out at once, as review does. */
    public static void snuff(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof AvenueLampBlock && state.getValue(FLAME) != AvenueLight.OUT)
            goOut(level, pos, state);
    }

    /** A burning lamp gutters, and a guttering one goes out. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        int flame = state.getValue(FLAME);
        if (flame == AvenueLight.LIT)
        {
            level.setBlock(pos, state.setValue(FLAME, AvenueLight.GUTTERING), UPDATE_ALL);
            level.scheduleTick(pos, this, AvenueLight.GUTTER);
        }
        else if (flame == AvenueLight.GUTTERING)
            goOut(level, pos, state);
    }

    private static void goOut(ServerLevel level, BlockPos pos, BlockState state)
    {
        level.setBlock(pos, state.setValue(FLAME, AvenueLight.OUT), UPDATE_ALL);
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + WICK + 0.4, pos.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.01);
    }

    /** A guttering flame smokes. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(FLAME) == AvenueLight.GUTTERING && random.nextInt(2) == 0)
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.2, pos.getY() + WICK + 0.35,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.2, 0, 0.02, 0);
    }
}
