package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * What the Geode Reliquary's crystal shows and sounds on the client between hazards: sparkles drifting off the clusters' facets, and the faint ring of
 * a resonant point when someone stands near. Nothing here runs on the server.
 */
final class GeodeEffects
{
    private static final float SPARKLE_CHANCE = 0.12F;
    private static final double SPARKLE_DRIFT = 0.012;
    private static final double RING_RANGE = 5;
    private static final float RING_CHANCE = 0.04F;
    private static final float RING_VOLUME = 0.25F;
    private static final float RING_PITCH = 1.6F;
    private static final float RING_PITCH_SPREAD = 0.3F;

    private GeodeEffects()
    {
    }

    static void sparkle(Level level, BlockPos pos, GeodeCrystal crystal, RandomSource random)
    {
        if (random.nextFloat() >= SPARKLE_CHANCE)
            return;
        level.addParticle(GeodeContent.sparkleParticle(crystal),
                pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.2 + random.nextDouble() * 0.6, pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                (random.nextDouble() - 0.5) * SPARKLE_DRIFT, SPARKLE_DRIFT, (random.nextDouble() - 0.5) * SPARKLE_DRIFT);
    }

    /**
     * A resonant point catches the light and, now and then, rings to whoever is close: the warning that it is not like the clusters around it.
     */
    static void ring(Level level, BlockPos pos, GeodeCrystal crystal, RandomSource random)
    {
        sparkle(level, pos, crystal, random);
        if (random.nextFloat() >= RING_CHANCE)
            return;
        var player = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, RING_RANGE, false);
        if (player == null)
            return;
        level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, GeodeContent.RESONANT_RING, SoundSource.BLOCKS, RING_VOLUME,
                RING_PITCH + random.nextFloat() * RING_PITCH_SPREAD, false);
    }
}
