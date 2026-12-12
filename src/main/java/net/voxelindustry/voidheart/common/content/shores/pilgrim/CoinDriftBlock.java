package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A drift of gold coins heaped on the Almoner's hall's floor, one to three layers deep. Wading through it slows whoever does and it clinks underfoot,
 * and the Almoner's coins that land in it lie hidden until they open ({@link BitingCoin}). It glints now and then, as they would. Nothing breaks it; it
 * goes when the fight is over.
 */
public class CoinDriftBlock extends Block
{
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 1, AlmonerDrifts.DEPTHS);
    /** How high each depth heaps, in pixels. */
    private static final int[]         HEIGHTS = { 2, 3, 4 };
    private static final VoxelShape[]  SHAPES  = new VoxelShape[AlmonerDrifts.DEPTHS];
    /** How much slower whoever wades through it goes. */
    public static final float          SLOWING = 0.55F;
    /** Coins clinking underfoot. */
    public static final SoundType      CLINKING = new SoundType(0.8F, 1.6F, SoundEvents.CHAIN_BREAK, SoundEvents.CHAIN_STEP, SoundEvents.CHAIN_PLACE,
            SoundEvents.CHAIN_HIT, SoundEvents.CHAIN_FALL);
    /** One in how many of its animate ticks it glints. */
    private static final int           GLINT_ONE_IN = 14;

    static
    {
        for (int depth = 1; depth <= AlmonerDrifts.DEPTHS; depth++)
            SHAPES[depth - 1] = Block.box(0, 0, 0, 16, HEIGHTS[depth - 1], 16);
    }

    public CoinDriftBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(DEPTH, 1));
    }

    /** How high a drift of that depth heaps, in pixels. */
    public static int height(int depth)
    {
        return HEIGHTS[Math.clamp(depth, 1, AlmonerDrifts.DEPTHS) - 1];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(DEPTH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(DEPTH) - 1];
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextInt(GLINT_ONE_IN) != 0)
            return;
        double top = height(state.getValue(DEPTH)) / 16.0;
        level.addParticle(ParticleTypes.WAX_ON, pos.getX() + 0.15 + random.nextDouble() * 0.7, pos.getY() + top + 0.02,
                pos.getZ() + 0.15 + random.nextDouble() * 0.7, 0, 0, 0);
    }
}
