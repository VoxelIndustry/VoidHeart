package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.glassed.SandfallCycle.Phase;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A crack under a fused island that pours sand on {@link SandfallCycle}'s clock. The server buries whatever stands in the sheet, crabs aside, slowing it
 * and pressing it down; the client sounds the pour and sprays dust where it lands. The drop is measured to the first solid block below, every second.
 */
public class SandfallSourceTile extends TileBase
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "sandfall"));

    /** Half the width of the sheet, which is two blocks across. */
    public static final double SHEET_HALF = 1;
    private static final float DAMAGE_AMOUNT = 1;
    private static final int DAMAGE_INTERVAL_TICKS = 10;
    private static final int SLOW_TICKS = 30;
    private static final int SLOW_AMPLIFIER = 2;
    private static final double PRESS_DOWN = 0.08;
    private static final int MEASURE_INTERVAL_TICKS = 20;

    private static final double EFFECT_RANGE = 64;
    private static final int TRICKLE_THREADS_ONE_IN = 2;
    private static final int FOOT_PUFFS_PER_TICK = 3;
    private static final int HISS_INTERVAL_TICKS = 10;
    private static final double FOOT_SPREAD = 0.9;
    private static final double PUFF_RISE = 0.12;
    private static final float POUR_PITCH = 0.5F;
    private static final float HISS_PITCH = 0.7F;

    /** The client's game time at which the local player's eyes were last in a sheet, read by the overlay. */
    public static long eyesBuriedAt = Long.MIN_VALUE;

    private final long seed;
    private float length = -1;
    private @Nullable Phase lastPhase;

    public SandfallSourceTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.SANDFALL_SOURCE, pos, state);
        seed = SandfallCycle.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    /** How many blocks the sand falls before it lands, or 0 under a block. */
    public float length()
    {
        if (length < 0 && level != null)
            measure(level);
        return Math.max(0, length);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SandfallSourceTile source)
    {
        long time = level.getGameTime();
        if (source.length < 0 || (time + pos.asLong()) % MEASURE_INTERVAL_TICKS == 0)
            source.measure(level);

        var sheet = source.sheetBox(time, 0);
        if (level instanceof ServerLevel server)
        {
            if (sheet != null && time % DAMAGE_INTERVAL_TICKS == 0)
                bury(server, sheet);
            return;
        }
        source.playEffects(level, pos, time, sheet);
    }

    private void measure(Level level)
    {
        var cursor = getBlockPos().mutable();
        int drop = 0;
        while (drop < SandfallCycle.MAX_LENGTH && level.getBlockState(cursor.move(0, -1, 0)).getCollisionShape(level, cursor).isEmpty())
            drop++;
        length = drop;
    }

    /** Where the sheet hangs at this moment, or null while dry. */
    public @Nullable AABB sheetBox(long gameTime, float partialTick)
    {
        float[] sheet = SandfallCycle.sheet(seed, gameTime, partialTick, length());
        if (sheet == null || sheet[1] <= sheet[0])
            return null;
        var pos = getBlockPos();
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        return new AABB(x - SHEET_HALF, pos.getY() - sheet[1], z - SHEET_HALF, x + SHEET_HALF, pos.getY() - sheet[0], z + SHEET_HALF);
    }

    private static void bury(ServerLevel level, AABB sheet)
    {
        var buried = level.getEntitiesOfClass(LivingEntity.class, sheet, entity -> !SinkingSandBlock.isImmune(entity));
        if (buried.isEmpty())
            return;
        var source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE));
        for (var entity : buried)
        {
            entity.hurtServer(level, source, DAMAGE_AMOUNT);
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, SLOW_AMPLIFIER, false, false, true));
            entity.setDeltaMovement(entity.getDeltaMovement().add(0, -PRESS_DOWN, 0));
        }
    }

    private void playEffects(Level level, BlockPos pos, long time, @Nullable AABB sheet)
    {
        var phase = SandfallCycle.phase(seed, time);
        double x = pos.getX() + 0.5;
        double z = pos.getZ() + 0.5;
        double foot = pos.getY() - length();
        if (phase != lastPhase)
        {
            if (lastPhase != null && phase == Phase.POURING)
            {
                sound(level, x, pos.getY(), z, SoundEvents.GRAVEL_BREAK, POUR_PITCH);
                sound(level, x, foot, z, SoundEvents.SAND_BREAK, POUR_PITCH);
            }
            lastPhase = phase;
        }

        boolean watched = false;
        for (var player : level.players())
        {
            if (player.distanceToSqr(x, pos.getY(), z) < EFFECT_RANGE * EFFECT_RANGE)
                watched = true;
            if (sheet != null && player.isLocalPlayer() && sheet.contains(player.getX(), player.getEyeY(), player.getZ()))
                eyesBuriedAt = time;
        }
        if (!watched || length() <= 0)
            return;

        var sand = new BlockParticleOption(ParticleTypes.FALLING_DUST, VoidHeartBlocks.VOID_SAND.defaultBlockState());
        var random = level.getRandom();
        if (phase == Phase.TRICKLE && random.nextInt(TRICKLE_THREADS_ONE_IN) == 0)
            level.addParticle(sand, x + (random.nextDouble() - 0.5) * 0.4, pos.getY() - 0.05, z + (random.nextDouble() - 0.5) * 0.4, 0, 0, 0);

        // Dust where the sheet lands, while its foot reaches the ground
        if (sheet != null && sheet.minY <= foot + 0.01)
        {
            var dust = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOID_SAND.defaultBlockState());
            for (int i = 0; i < FOOT_PUFFS_PER_TICK; i++)
            {
                double angle = random.nextDouble() * Math.PI * 2;
                level.addParticle(dust, x + Math.cos(angle) * FOOT_SPREAD * random.nextDouble(), foot + 0.1, z + Math.sin(angle) * FOOT_SPREAD * random.nextDouble(),
                        Math.cos(angle) * 0.1, PUFF_RISE * random.nextDouble(), Math.sin(angle) * 0.1);
            }
            if (time % HISS_INTERVAL_TICKS == 0)
                sound(level, x, foot, z, SoundEvents.SAND_STEP, HISS_PITCH);
        }
    }

    private static void sound(Level level, double x, double y, double z, SoundEvent event, float pitch)
    {
        level.playLocalSound(x, y, z, event, SoundSource.BLOCKS, 1, pitch, false);
    }
}
