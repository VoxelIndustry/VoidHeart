package net.voxelindustry.voidheart.common.content.saltpits;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * What the Salt Pits' hazards show and sound on the client: the shimmer of idle firedamp, the gas burning through a lit pocket, the sparks under a
 * runaway cart. Everything here runs on the client's level and spawns nothing on the server.
 */
public final class SaltPitsEffects
{
    private static final double WATCH_RANGE = 40;

    private static final float SHIMMER_CHANCE = 0.06F;
    /** Shimmer hangs in the lowest half block of the gas, drifting slowly sideways. */
    private static final double SHIMMER_HEIGHT = 0.5;
    private static final double SHIMMER_DRIFT = 0.012;
    private static final int HISS_INTERVAL = 90;

    /** Wisps per burning cell each tick: more where the gas has just caught, fewer as it burns down behind the front. */
    private static final int WISPS_CATCHING = 7;
    private static final int WISPS_BURNING = 3;
    /** How far behind the front, in blocks, the gas still counts as just caught. */
    private static final double CATCHING = 0.6;
    /** Wisps of the curl per cell along the top of the front, where the flame rolls over the gas's ceiling. */
    private static final int CURL_WISPS = 2;
    private static final double FLAME_DRIFT = 0.03;
    private static final double FLAME_RISE = 0.025;
    private static final double CURL_RISE = 0.06;

    private static final double SPARK_SPEED = 0.15;

    private SaltPitsEffects()
    {
    }

    private static boolean watched(Level level, Vec3 at)
    {
        for (var player : level.players())
        {
            if (player.position().closerThan(at, WATCH_RANGE))
                return true;
        }
        return false;
    }

    static void firedampIdle(Level level, FiredampTile tile)
    {
        var bounds = tile.bounds();
        if (!watched(level, bounds.getCenter()))
            return;
        var random = level.getRandom();
        var cells = tile.cells();
        for (var cell : cells)
        {
            // Only cells on the floor of the pocket shimmer
            if (tile.indexAt(cell.below()) >= 0 || random.nextFloat() > SHIMMER_CHANCE)
                continue;
            level.addParticle(SaltPitsContent.SHIMMER_PARTICLE, cell.getX() + random.nextDouble(), cell.getY() + 0.1 + random.nextDouble() * SHIMMER_HEIGHT,
                    cell.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * SHIMMER_DRIFT, 0, (random.nextDouble() - 0.5) * SHIMMER_DRIFT);
        }
        if ((level.getGameTime() + tile.getBlockPos().asLong()) % HISS_INTERVAL == 0)
        {
            var pos = tile.getBlockPos();
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, VoidHeartSounds.FIREDAMP_HISS, SoundSource.BLOCKS, 0.5F,
                    0.8F + random.nextFloat() * 0.3F, false);
        }
    }

    /**
     * The gas burning as a sheet of wisps through every cell the front is passing: pale where it has just caught, blue behind, and orange only in
     * the curl rolling along the top of the gas at the front.
     */
    static void firedampBurning(Level level, FiredampTile tile, double ticks)
    {
        if (!watched(level, tile.bounds().getCenter()))
            return;
        var random = level.getRandom();
        double front = FiredampWave.front(ticks);
        var cells = tile.cells();
        for (int i = 0; i < cells.size(); i++)
        {
            if (!tile.burning(i, ticks))
                continue;
            BlockPos cell = cells.get(i);
            boolean catching = front - tile.distanceOf(i) < CATCHING;
            int wisps = catching ? WISPS_CATCHING : WISPS_BURNING;
            for (int wisp = 0; wisp < wisps; wisp++)
            {
                level.addParticle(SaltPitsContent.FLAME_PARTICLE, cell.getX() + random.nextDouble(), cell.getY() + random.nextDouble(), cell.getZ() + random.nextDouble(),
                        (random.nextDouble() - 0.5) * FLAME_DRIFT, FLAME_RISE, (random.nextDouble() - 0.5) * FLAME_DRIFT);
            }
            // The top of the gas at the front, where the flame rolls over
            if (catching && tile.indexAt(cell.above()) < 0)
            {
                for (int wisp = 0; wisp < CURL_WISPS; wisp++)
                {
                    level.addParticle(SaltPitsContent.FLAME_PARTICLE, cell.getX() + random.nextDouble(), cell.getY() + 0.6 + random.nextDouble() * 0.4,
                            cell.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * FLAME_DRIFT, CURL_RISE, (random.nextDouble() - 0.5) * FLAME_DRIFT);
                }
            }
        }
    }

    public static void cartSparks(Level level, Vec3 at, Vec3 motion, double speed)
    {
        var random = level.getRandom();
        int sparks = (int) Math.ceil(speed / CartRun.MAX_SPEED * 3);
        for (int i = 0; i < sparks; i++)
        {
            double side = random.nextBoolean() ? 0.4 : -0.4;
            double x = at.x + (Math.abs(motion.z) > Math.abs(motion.x) ? side : 0);
            double z = at.z + (Math.abs(motion.x) >= Math.abs(motion.z) ? side : 0);
            level.addParticle(SaltPitsContent.SPARK_PARTICLE, x, at.y + 0.05, z, -motion.x * 0.3 + (random.nextDouble() - 0.5) * SPARK_SPEED,
                    random.nextDouble() * SPARK_SPEED, -motion.z * 0.3 + (random.nextDouble() - 0.5) * SPARK_SPEED);
        }
    }
}
