package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Ember-veined mycelium laid over a Mycosis floor. A player stepping on it, or anything burning crossing it, or a spore cloud's flash wakes it: it smoulders
 * for {@link EmberCreep#SMOULDER_TICKS}, then burns, setting alight whatever stands on it and waking the cells beside it, so the burning creeps through the
 * patch slower than a player walks. Burnt out, it lies as ash until it grows back. It never places fire, so the village's wood stands.
 */
public class EmberMyceliumBlock extends Block
{
    public enum Phase implements StringRepresentable
    {
        DORMANT, SMOULDERING, BURNING, ASH;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);

    public EmberMyceliumBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PHASE, Phase.DORMANT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PHASE);
    }

    static int light(BlockState state)
    {
        return switch (state.getValue(PHASE))
        {
            case DORMANT -> 3;
            case SMOULDERING -> 7;
            case BURNING -> 12;
            case ASH -> 0;
        };
    }

    public static boolean isBurning(BlockState state)
    {
        return state.is(MycosisContent.EMBER_MYCELIUM) && state.getValue(PHASE) == Phase.BURNING;
    }

    /** Whether a creature crossing a dormant cell wakes it: a player who can be hurt, or anything already burning. */
    static boolean wakes(Entity entity)
    {
        if (entity.isSpectator())
            return false;
        if (entity instanceof Player player)
            return !player.isCreative() || entity.isOnFire();
        return entity.isOnFire();
    }

    /**
     * Wakes a dormant cell to smoulder and then catch. Cells already awake, burnt or of another block are left as they are.
     *
     * @return whether it woke
     */
    public static boolean wake(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.is(MycosisContent.EMBER_MYCELIUM) || state.getValue(PHASE) != Phase.DORMANT)
            return false;
        level.setBlock(pos, state.setValue(PHASE, Phase.SMOULDERING), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), EmberCreep.SMOULDER_TICKS);
        level.playSound(null, pos, MycosisSounds.EMBER_SMOULDER, SoundSource.BLOCKS, 0.7F, 0.8F + level.getRandom().nextFloat() * 0.3F);
        return true;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        if (level instanceof ServerLevel server)
        {
            switch (state.getValue(PHASE))
            {
                case DORMANT ->
                {
                    if (wakes(entity))
                        wake(server, pos);
                }
                case BURNING ->
                {
                    if (!entity.isSpectator() && !entity.fireImmune())
                        entity.igniteForSeconds(EmberCreep.FIRE_SECONDS);
                }
                default -> { }
            }
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        switch (state.getValue(PHASE))
        {
            case SMOULDERING ->
            {
                level.setBlock(pos, state.setValue(PHASE, Phase.BURNING), Block.UPDATE_ALL);
                level.scheduleTick(pos, this, EmberCreep.BURN_TICKS);
                level.playSound(null, pos, MycosisSounds.EMBER_CATCH, SoundSource.BLOCKS, 0.8F, 0.8F + random.nextFloat() * 0.3F);
                for (var step : EmberCreep.NEIGHBOURS)
                    wake(level, pos.offset(step[0], step[1], step[2]));
            }
            case BURNING ->
            {
                level.setBlock(pos, state.setValue(PHASE, Phase.ASH), Block.UPDATE_ALL);
                level.scheduleTick(pos, this, EmberCreep.regrowTicks(pos.asLong(), level.getGameTime()));
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.4F + random.nextFloat() * 0.3F);
            }
            case ASH -> level.setBlock(pos, state.setValue(PHASE, Phase.DORMANT), Block.UPDATE_ALL);
            default -> { }
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        double x = pos.getX() + random.nextDouble(), y = pos.getY() + 1.02, z = pos.getZ() + random.nextDouble();
        switch (state.getValue(PHASE))
        {
            case DORMANT ->
            {
                if (random.nextInt(12) == 0)
                    level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.005, 0);
            }
            case SMOULDERING ->
            {
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0.03, 0);
                if (random.nextInt(2) == 0)
                    level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.01, 0);
            }
            case BURNING ->
            {
                level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0.04, 0);
                level.addParticle(ParticleTypes.FLAME, pos.getX() + random.nextDouble(), y, pos.getZ() + random.nextDouble(), 0, 0.06, 0);
                if (random.nextInt(3) == 0)
                    level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.3, z, 0, 0.03, 0);
                if (random.nextInt(6) == 0)
                    level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6F, 0.8F + random.nextFloat() * 0.4F, false);
            }
            case ASH ->
            {
                if (random.nextInt(8) == 0)
                    level.addParticle(ParticleTypes.WHITE_ASH, x, y, z, 0, 0.01, 0);
            }
        }
    }
}
