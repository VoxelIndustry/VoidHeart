package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

/**
 * The crucible on a muster kiln's hearth, where the captives are made Taken: squat dark rock under a pale rim, a bed of green embers in it. It fires, its
 * smoke pouring up the kiln's flue, while its muster forms a wave. It is tough but breakable, and breaking it thins its muster's waves by a third; the
 * kiln it stands in is only stone.
 */
public class KilnCrucibleBlock extends Block
{
    public static final BooleanProperty FIRING = BooleanProperty.create("firing");

    /** How long it fires once its muster forms a wave. */
    public static final int FIRE_TICKS = 30 * 20;
    public static final int LIGHT      = 13;

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);
    private static final double     TOP   = 11 / 16.0;

    public KilnCrucibleBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FIRING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FIRING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    /** Sets it firing for a while, its smoke pouring up the flue. */
    public static void fire(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof KilnCrucibleBlock block))
            return;
        level.setBlock(pos, state.setValue(FIRING, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, block, FIRE_TICKS);
        level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 1.5F, 0.5F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(FIRING))
            level.setBlock(pos, state.setValue(FIRING, false), Block.UPDATE_ALL);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + TOP;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0)
            level.addParticle(ParticleTypes.GLOW, x + (random.nextDouble() - 0.5) * 0.6, y + 0.05, z + (random.nextDouble() - 0.5) * 0.6, 0, 0.02, 0);
        if (random.nextInt(4) == 0)
            level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.5, y + 0.1, z + (random.nextDouble() - 0.5) * 0.5, 0, 0.03, 0);
        if (random.nextInt(60) == 0)
            level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F, 0.6F + random.nextFloat() * 0.2F, false);
        if (state.getValue(FIRING))
        {
            // Smoke as a lit campfire's signal, risen out of the kiln's chimney
            for (int i = 0; i < 2; i++)
                level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, x + (random.nextDouble() - 0.5) * 0.8, y + random.nextDouble() * 0.4,
                        z + (random.nextDouble() - 0.5) * 0.8, 0, 0.09, 0);
            if (random.nextInt(2) == 0)
                level.addParticle(ParticleTypes.GLOW, x + (random.nextDouble() - 0.5) * 0.8, y + 0.2, z + (random.nextDouble() - 0.5) * 0.8, 0, 0.12, 0);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston)
    {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (level.dimension() != VoidShores.WORLD_KEY)
            return;
        int kiln = kilnAt(level.getSeed(), pos);
        if (kiln < 0)
            return;
        MusterState.get(level.getServer()).breakKiln(VoidShores.dominionAt(pos.getX()), kiln);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2F, 0.6F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.02);
    }

    /** Which of its muster's kilns a crucible at a place stands in, or -1 if none does. */
    public static int kilnAt(long seed, BlockPos pos)
    {
        int dominion = VoidShores.dominionAt(pos.getX());
        if (dominion < 0)
            return -1;
        var muster = ShoresPlan.of(seed).muster(dominion);
        if (muster == null)
            return -1;
        var kilns = muster.kilns();
        for (int index = 0; index < kilns.size(); index++)
        {
            int[] kiln = kilns.get(index);
            if (kiln[0] == pos.getX() && kiln[1] == pos.getY() && kiln[2] == pos.getZ())
                return index;
        }
        return -1;
    }
}
