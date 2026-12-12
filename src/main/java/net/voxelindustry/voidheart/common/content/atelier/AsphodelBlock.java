package net.voxelindustry.voidheart.common.content.atelier;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.VoidHeart;

/** The asphodel: a pale flower that now and then gives up a faint mote, rising slowly off its spike and fading. */
public class AsphodelBlock extends FlowerBlock
{
    /** One display tick in this many lets a mote go. */
    private static final int MOTE_ONE_IN = 4;
    private static final double SPIKE_BOTTOM = 0.45, SPIKE_HEIGHT = 0.5;
    private static final double SPREAD = 0.25;
    private static final double RISE = 0.012, RISE_SPREAD = 0.01;
    private static final double DRIFT = 0.004;

    public AsphodelBlock(Properties properties)
    {
        super(MobEffects.DARKNESS, 5.0F, properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextInt(MOTE_ONE_IN) != 0)
            return;
        var at = state.getOffset(pos).add(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        level.addParticle(VoidHeart.ASPHODEL_MOTE_PARTICLE,
                at.x + (random.nextDouble() - 0.5) * SPREAD, at.y + SPIKE_BOTTOM + random.nextDouble() * SPIKE_HEIGHT, at.z + (random.nextDouble() - 0.5) * SPREAD,
                (random.nextDouble() - 0.5) * DRIFT, RISE + random.nextDouble() * RISE_SPREAD, (random.nextDouble() - 0.5) * DRIFT);
    }
}
