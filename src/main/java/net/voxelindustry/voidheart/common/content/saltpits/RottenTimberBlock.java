package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * Mine timber gone soft. A foot on it sets it creaking: it splits in two steps over {@link #CREAK_TICKS} with sawdust trickling from under it, then gives
 * way and falls, bursting into splinters where it lands. Rotten timber beside it goes after it, one block every {@link #SPREAD_TICKS}, so a walkway
 * comes apart outward from the first step. It is gone for good, and drops nothing.
 */
public class RottenTimberBlock extends Block
{
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    public static final int SPLIT_STEPS = 2;
    public static final int CREAK_STEP_TICKS = 8;
    public static final int CREAK_TICKS = CREAK_STEP_TICKS * SPLIT_STEPS;
    public static final int SPREAD_TICKS = 4;

    private static final int DUST_PER_STEP = 6;
    private static final float[] CREAK_PITCH = { 0.9F, 0.7F };
    private static final BlockParticleOption SAWDUST = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.BIRCH_PLANKS.defaultBlockState());

    public RottenTimberBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE);
    }

    /**
     * Anything with weight sets it going, apart from a player in creative or spectator mode, who walks over it as over any floor.
     */
    public static boolean bears(Entity entity)
    {
        if (!(entity instanceof LivingEntity) || entity.isSpectator())
            return false;
        return !(entity instanceof Player player) || !player.isCreative();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        super.stepOn(level, pos, state, entity);
        if (level instanceof ServerLevel server && state.getValue(STAGE) == 0 && bears(entity) && !server.getBlockTicks().hasScheduledTick(pos, this))
            split(server, pos, state, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        int stage = state.getValue(STAGE);
        // A whole block only ticks once its neighbour gave way
        if (stage == 0 || stage == SPLIT_STEPS)
            giveWay(level, pos, state);
        else
            split(level, pos, state, stage + 1);
    }

    private void split(ServerLevel level, BlockPos pos, BlockState state, int stage)
    {
        level.setBlock(pos, state.setValue(STAGE, stage), Block.UPDATE_ALL);
        level.playSound(null, pos, VoidHeartSounds.ROTTEN_TIMBER_CREAK, SoundSource.BLOCKS, 0.9F, CREAK_PITCH[stage - 1] + level.getRandom().nextFloat() * 0.15F);
        level.sendParticles(SAWDUST, pos.getX() + 0.5, pos.getY() - 0.05, pos.getZ() + 0.5, DUST_PER_STEP * stage, 0.35, 0, 0.35, 0);
        level.scheduleTick(pos, this, CREAK_STEP_TICKS);
    }

    private void giveWay(ServerLevel level, BlockPos pos, BlockState state)
    {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        FallingTimber.drop(level, pos, state.setValue(STAGE, SPLIT_STEPS));
        level.playSound(null, pos, VoidHeartSounds.ROTTEN_TIMBER_GIVE, SoundSource.BLOCKS, 1, 0.8F + level.getRandom().nextFloat() * 0.2F);
        for (var direction : Direction.values())
        {
            var side = pos.relative(direction);
            var neighbour = level.getBlockState(side);
            if (neighbour.is(this) && neighbour.getValue(STAGE) == 0 && !level.getBlockTicks().hasScheduledTick(side, this))
                level.scheduleTick(side, this, SPREAD_TICKS);
        }
    }
}
