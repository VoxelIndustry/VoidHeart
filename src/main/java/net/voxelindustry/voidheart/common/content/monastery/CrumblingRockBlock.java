package net.voxelindustry.voidheart.common.content.monastery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * Pillar rock at a ledge's edge, loose under its pebbles. Whatever steps on it sets it trickling, and half a second later it falls away into the drop
 * as debris. The rock beside it along the edge goes after it a quarter second apart, so a lingering foot narrows the ledge by a few blocks. It never
 * comes back, and what falls leaves nothing.
 */
public class CrumblingRockBlock extends Block
{
    public static final BooleanProperty CRUMBLING = BooleanProperty.create("crumbling");
    /** How many more blocks along the edge give way after this one, on each side. */
    public static final IntegerProperty SPREAD = IntegerProperty.create("spread", 0, 2);
    public static final int MAX_SPREAD = 2;
    /** The trickle of pebbles before the first block falls. */
    public static final int CRUMBLE_TICKS = 10;
    /** How long each neighbour trickles before it follows. */
    public static final int SPREAD_TICKS = 5;

    public CrumblingRockBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRUMBLING, false).setValue(SPREAD, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CRUMBLING, SPREAD);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity)
    {
        super.stepOn(level, pos, state, entity);
        if (level instanceof ServerLevel server && !state.getValue(CRUMBLING) && startsIt(entity))
            start(server, pos, state, MAX_SPREAD, CRUMBLE_TICKS);
    }

    private static boolean startsIt(Entity entity)
    {
        if (!(entity instanceof LivingEntity) || !entity.isAlive() || entity.isSpectator())
            return false;
        return !(entity instanceof Player player) || !player.isCreative();
    }

    public static void start(ServerLevel level, BlockPos pos, BlockState state, int spread, int delay)
    {
        level.setBlock(pos, state.setValue(CRUMBLING, true).setValue(SPREAD, spread), UPDATE_CLIENTS);
        level.scheduleTick(pos, state.getBlock(), delay);
        level.playSound(null, pos, VoidHeartSounds.CRUMBLE_TRICKLE, SoundSource.BLOCKS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.3F);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(CRUMBLING))
            return;

        int spread = state.getValue(SPREAD);
        if (spread > 0)
        {
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var next = pos.relative(side);
                var neighbour = level.getBlockState(next);
                if (neighbour.getBlock() instanceof CrumblingRockBlock && !neighbour.getValue(CRUMBLING))
                    start(level, next, neighbour, spread - 1, SPREAD_TICKS);
            }
        }

        level.playSound(null, pos, VoidHeartSounds.CRUMBLE_FALL, SoundSource.BLOCKS, 1.0F, 0.8F + random.nextFloat() * 0.3F);
        var debris = FallingBlockEntity.fall(level, pos, MonasteryContent.PILLAR_ROCK.defaultBlockState());
        debris.disableDrop();
        debris.dropItem = false;
    }

    /**
     * Pebbles running off the loosening rock's sides and dust falling from under it.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(CRUMBLING))
            return;
        var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, MonasteryContent.PILLAR_ROCK.defaultBlockState());
        var pebble = new BlockParticleOption(ParticleTypes.BLOCK, MonasteryContent.PILLAR_ROCK.defaultBlockState());
        for (int i = 0; i < 3; i++)
        {
            level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0, 0, 0);
            var side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            double x = pos.getX() + 0.5 + side.getStepX() * 0.52 + (side.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
            double z = pos.getZ() + 0.5 + side.getStepZ() * 0.52 + (side.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
            level.addParticle(pebble, x, pos.getY() + 0.6 + random.nextDouble() * 0.4, z, side.getStepX() * 0.05, 0, side.getStepZ() * 0.05);
        }
    }
}
