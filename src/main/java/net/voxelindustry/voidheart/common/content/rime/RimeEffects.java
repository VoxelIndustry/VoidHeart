package net.voxelindustry.voidheart.common.content.rime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.rime.BreachCycle.Phase;
import org.jspecify.annotations.Nullable;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * What the Rime Bastion's hazards show and sound on the client: the trickle under a loosened icicle, a breach's gusts and the glints on void-ice.
 * Everything here runs on the client's level and spawns nothing on the server.
 */
public final class RimeEffects
{
    private static final double WATCH_RANGE = 32;

    private static final double TRICKLE_DROP_SPEED = -0.3;
    private static final double TRICKLE_SPREAD = 0.08;
    private static final int PUFF_INTERVAL = 3;
    private static final int PUFF_FLAKES = 3;
    private static final double PUFF_SPEED = 0.06;
    private static final double PUFF_RISE = 0.08;
    private static final int CRACKLE_INTERVAL = 3;
    private static final float CRACKLE_PITCH = 1.6F;
    private static final float CRACKLE_PITCH_SPREAD = 0.5F;
    private static final float CRACKLE_MIN_VOLUME = 0.25F;
    private static final float CRACKLE_MAX_VOLUME = 0.7F;

    private static final int CALM_FLAKE_INTERVAL = 30;
    private static final double CALM_FLAKE_SPEED = 0.04;
    private static final float WARNING_STREAK_CHANCE = 0.5F;
    private static final double WARNING_SPEED_FACTOR = 0.45;
    private static final int STREAKS_PER_TICK = 7;
    /** A streak's start speed for each block of the stream, so with its drag it runs about the stream's length. */
    private static final double STREAK_SPEED_PER_BLOCK = 0.074;
    private static final double STREAK_SPEED_SPREAD = 0.15;
    private static final double MOUTH_HALF = 0.45;
    private static final double FAN = 0.07;
    private static final double LIFT = 0.04;
    private static final float HAZE_PER_TICK = 0.9F;
    private static final double HAZE_SPEED = 0.12;
    private static final double HAZE_SIDE = 1.0;
    private static final double HAZE_HEIGHT = 0.8;
    private static final float WHISTLE_START_PITCH = 1.3F;
    private static final float WHISTLE_END_PITCH = 1.8F;
    private static final float WHISTLE_VOLUME = 0.7F;
    private static final float HOWL_PITCH = 0.55F;
    private static final float HOWL_PITCH_SPREAD = 0.15F;
    private static final float HOWL_VOLUME = 1.0F;
    private static final int HOWL_INTERVAL = 20;

    private static final double GLINT_RANGE = 16;
    private static final float GLINT_CHANCE = 0.05F;
    private static final double GLINT_LIFT = 0.03;

    private RimeEffects()
    {
    }

    /**
     * While a loosened icicle hangs: flakes fall from its tip to the floor it will strike and puff there, and it crackles.
     */
    static void icicleShaking(LooseIcicle icicle)
    {
        var level = icicle.level();
        var random = level.getRandom();
        double x = icicle.getX();
        double y = icicle.getY() + 0.2;
        double z = icicle.getZ();
        int age = icicle.tickCount;

        level.addParticle(RimeContent.FLAKE_PARTICLE,
                x + (random.nextDouble() - 0.5) * TRICKLE_SPREAD, y, z + (random.nextDouble() - 0.5) * TRICKLE_SPREAD,
                0, TRICKLE_DROP_SPEED, 0);

        if (age % PUFF_INTERVAL == 0)
        {
            var tip = icicle.blockPosition();
            double floor = tip.getY() - RimeIcicleTile.floorDrop(level, tip) + 0.05;
            for (int i = 0; i < PUFF_FLAKES; i++)
            {
                double angle = random.nextDouble() * Math.PI * 2;
                level.addParticle(RimeContent.FLAKE_PARTICLE, x, floor, z,
                        Math.cos(angle) * PUFF_SPEED, PUFF_RISE * (0.5 + random.nextDouble()), Math.sin(angle) * PUFF_SPEED);
            }
        }

        if (age % CRACKLE_INTERVAL == 0)
        {
            float progress = Math.min(1, age / (float) LooseIcicle.HOLD_TICKS);
            float volume = CRACKLE_MIN_VOLUME + (CRACKLE_MAX_VOLUME - CRACKLE_MIN_VOLUME) * progress;
            sound(level, x, icicle.getY() + 0.5, z, VoidHeartSounds.ICICLE_CRACKLE, volume, CRACKLE_PITCH + random.nextFloat() * CRACKLE_PITCH_SPREAD);
        }
    }

    /**
     * A breach's sounds as its clock turns, and its snow while anyone is near enough to see it.
     */
    static void breach(Level level, BlockPos pos, Direction facing, long seed, Phase phase, @Nullable Phase lastPhase)
    {
        double x = pos.getX() + 0.5 + facing.getStepX() * 0.55;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.55;
        long time = level.getGameTime();
        var random = level.getRandom();

        if (!isWatched(level, x, y, z))
            return;

        if (phase != lastPhase && lastPhase != null)
        {
            switch (phase)
            {
                case WARNING -> sound(level, x, y, z, VoidHeartSounds.BREACH_WHISTLE, WHISTLE_VOLUME, WHISTLE_START_PITCH);
                case BLOWING -> sound(level, x, y, z, VoidHeartSounds.BREACH_HOWL, HOWL_VOLUME, HOWL_PITCH);
                case CALM ->
                {
                }
            }
        }
        if (phase == Phase.WARNING && BreachCycle.ticksUntilBlowing(seed, time) == BreachCycle.WARNING_TICKS / 2)
            sound(level, x, y, z, VoidHeartSounds.BREACH_WHISTLE, WHISTLE_VOLUME, WHISTLE_END_PITCH);
        if (phase == Phase.BLOWING && lastPhase == Phase.BLOWING && BreachCycle.ticksIntoCycle(seed, time) % HOWL_INTERVAL == 0)
        {
            float strength = BreachCycle.strength(seed, time);
            sound(level, x, y, z, VoidHeartSounds.BREACH_HOWL, HOWL_VOLUME * strength, HOWL_PITCH + random.nextFloat() * HOWL_PITCH_SPREAD);
        }

        int reach = RimeBreachTile.reach(level, pos, facing);
        if (reach == 0)
            return;

        switch (phase)
        {
            case CALM ->
            {
                if (time % CALM_FLAKE_INTERVAL == 0)
                    streak(level, random, RimeContent.FLAKE_PARTICLE, x, y, z, facing, CALM_FLAKE_SPEED);
            }
            case WARNING ->
            {
                if (random.nextFloat() < WARNING_STREAK_CHANCE)
                    streak(level, random, RimeContent.GUST_PARTICLE, x, y, z, facing, speed(reach, random) * WARNING_SPEED_FACTOR);
            }
            case BLOWING ->
            {
                float strength = BreachCycle.strength(seed, time);
                int streaks = Math.round(STREAKS_PER_TICK * strength);
                for (int i = 0; i < streaks; i++)
                    streak(level, random, RimeContent.GUST_PARTICLE, x, y, z, facing, speed(reach, random));
                if (random.nextFloat() < HAZE_PER_TICK * strength)
                    haze(level, random, x, y, z, facing, reach);
            }
        }
    }

    /**
     * Now and then a glint on an edge of void-ice, on a face turned to the nearest player.
     */
    static void glint(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (random.nextFloat() >= GLINT_CHANCE)
            return;
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        // The one watching is this client's own player; spectators look on too, so no selector that leaves them out
        Player viewer = null;
        double nearest = GLINT_RANGE * GLINT_RANGE;
        for (var player : level.players())
        {
            double distance = player.distanceToSqr(cx, cy, cz);
            if (player.isLocalPlayer())
            {
                viewer = distance < GLINT_RANGE * GLINT_RANGE ? player : null;
                break;
            }
            if (distance < nearest)
            {
                nearest = distance;
                viewer = player;
            }
        }
        if (viewer == null)
            return;

        var eye = viewer.getEyePosition();
        var face = Direction.getApproximateNearest(eye.x - cx, eye.y - cy, eye.z - cz);
        var beside = pos.relative(face);
        if (level.getBlockState(beside).is(state.getBlock()) || level.getBlockState(beside).isSolidRender())
            return;

        // A point on one of the face's four edges, just off the face
        double along = random.nextDouble() - 0.5;
        double across = random.nextBoolean() ? 0.5 : -0.5;
        boolean swap = random.nextBoolean();
        double u = swap ? along : across;
        double v = swap ? across : along;
        double out = 0.5 + GLINT_LIFT;
        double gx = cx + face.getStepX() * out;
        double gy = cy + face.getStepY() * out;
        double gz = cz + face.getStepZ() * out;
        switch (face.getAxis())
        {
            case X ->
            {
                gy += u;
                gz += v;
            }
            case Y ->
            {
                gx += u;
                gz += v;
            }
            case Z ->
            {
                gx += u;
                gy += v;
            }
        }
        level.addParticle(RimeContent.GLINT_PARTICLE, gx, gy, gz, 0, 0, 0);
    }

    private static double speed(int reach, RandomSource random)
    {
        return reach * STREAK_SPEED_PER_BLOCK * (1 + (random.nextDouble() * 2 - 1) * STREAK_SPEED_SPREAD);
    }

    private static void streak(Level level, RandomSource random, net.minecraft.core.particles.SimpleParticleType type,
                               double x, double y, double z, Direction facing, double speed)
    {
        var side = facing.getClockWise();
        double offset = (random.nextDouble() * 2 - 1) * MOUTH_HALF;
        double height = (random.nextDouble() * 2 - 1) * MOUTH_HALF;
        double fan = (random.nextDouble() * 2 - 1) * FAN + offset * FAN;
        double lift = (random.nextDouble() * 2 - 1) * LIFT;
        level.addParticle(type,
                x + side.getStepX() * offset, y + height, z + side.getStepZ() * offset,
                facing.getStepX() * speed + side.getStepX() * fan,
                lift,
                facing.getStepZ() * speed + side.getStepZ() * fan);
    }

    private static void haze(Level level, RandomSource random, double x, double y, double z, Direction facing, int reach)
    {
        var side = facing.getClockWise();
        double along = random.nextDouble() * Math.max(1, reach - 1.5);
        double offset = (random.nextDouble() * 2 - 1) * HAZE_SIDE;
        double height = (random.nextDouble() * 2 - 1) * HAZE_HEIGHT;
        level.addParticle(RimeContent.HAZE_PARTICLE,
                x + facing.getStepX() * along + side.getStepX() * offset,
                y + height,
                z + facing.getStepZ() * along + side.getStepZ() * offset,
                facing.getStepX() * HAZE_SPEED, 0, facing.getStepZ() * HAZE_SPEED);
    }

    private static boolean isWatched(Level level, double x, double y, double z)
    {
        for (var player : level.players())
        {
            if (player.distanceToSqr(x, y, z) < WATCH_RANGE * WATCH_RANGE)
                return true;
        }
        return false;
    }

    private static void sound(Level level, double x, double y, double z, SoundEvent event, float volume, float pitch)
    {
        level.playLocalSound(x, y, z, event, SoundSource.BLOCKS, volume, pitch, false);
    }
}
