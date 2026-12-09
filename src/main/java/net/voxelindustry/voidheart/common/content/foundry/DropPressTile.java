package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.foundry.PressCycle.Phase;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Follows {@link PressCycle}: as the hammer lands the server crushes whatever stands between it and the die, players and mobs alike, and the client hisses
 * and sparks. How far the hammer falls is read from the world below, on both sides alike, and read again each time it comes to rest, so a block set in
 * its way shortens the stroke.
 */
public class DropPressTile extends TileBase
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "drop_press"));
    /** Five hearts: a press is dodged by timing, and one caught flat is a lesson rather than a death. */
    public static final float DAMAGE_AMOUNT = 10;
    /** How hard a creature caught is thrown off the die, so it is never struck twice in a row. */
    public static final double THROW = 0.7;
    /** The longest fall a hammer has, in blocks between its rest and the die. */
    public static final int MOST_TRAVEL = 5;
    /** How far inside its cell the hammer's footprint keeps, so a creature merely brushing the edge is spared. */
    private static final double FOOTPRINT_INSET = 0.12;
    private static final int STEAM_EVERY_TICKS = 3;
    /** Closer than this to the die's centre, a creature leans no way worth throwing it along. */
    private static final double CENTRED = 0.05;

    private final long seed;
    private int travel = -1;
    private @Nullable Phase lastPhase;

    public DropPressTile(BlockPos pos, BlockState state)
    {
        super(FoundryContent.DROP_PRESS_TILE, pos, state);
        seed = PressCycle.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    /**
     * How many blocks the hammer falls from its rest, right under the housing, to land on what lies below: zero if something stands right under it.
     */
    public int travel()
    {
        if (travel < 0 && level != null)
            travel = travel(level, getBlockPos());
        return Math.max(0, travel);
    }

    public static int travel(BlockGetter level, BlockPos housing)
    {
        var cursor = housing.mutable();
        for (int fall = 0; fall <= MOST_TRAVEL + 1; fall++)
        {
            cursor.move(0, -1, 0);
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty())
                return Math.max(0, fall - 1);
        }
        return MOST_TRAVEL;
    }

    /**
     * The column the hammer sweeps, from what it lands on up to its rest.
     */
    public static AABB sweep(BlockPos housing, int travel)
    {
        double bottom = housing.getY() - 1 - travel;
        return new AABB(housing.getX() + FOOTPRINT_INSET, bottom, housing.getZ() + FOOTPRINT_INSET,
                housing.getX() + 1 - FOOTPRINT_INSET, housing.getY(), housing.getZ() + 1 - FOOTPRINT_INSET);
    }

    void tick(Level level)
    {
        long time = level.getGameTime();
        var phase = PressCycle.phase(seed, time);
        if (phase == Phase.REST && lastPhase != Phase.REST)
            travel = travel(level, getBlockPos());

        if (level instanceof ServerLevel server)
        {
            if (PressCycle.isImpact(seed, time) && travel() > 0)
                crush(server);
        }
        else
            effects(level, phase, time);
        lastPhase = phase;
    }

    private void crush(ServerLevel level)
    {
        var pos = getBlockPos();
        var source = level.damageSources().source(DAMAGE);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, sweep(pos, travel()), entity -> entity.isAlive() && !entity.isSpectator()))
        {
            entity.hurtServer(level, source, DAMAGE_AMOUNT);
            // Thrown off the die the way it already leant
            double dx = entity.getX() - (pos.getX() + 0.5);
            double dz = entity.getZ() - (pos.getZ() + 0.5);
            if (dx * dx + dz * dz < CENTRED * CENTRED)
            {
                // Dead centre leans no way at all: throw it any way rather than leave it under the next blow
                double angle = level.getRandom().nextDouble() * Math.PI * 2;
                dx = Math.cos(angle);
                dz = Math.sin(angle);
            }
            entity.knockback(THROW, -dx, -dz, source, DAMAGE_AMOUNT);
        }
    }

    private void effects(Level level, Phase phase, long time)
    {
        var pos = getBlockPos();
        var random = level.getRandom();
        if (phase == Phase.WARNING && lastPhase != Phase.WARNING)
            level.playLocalSound(pos, FoundrySounds.PRESS_WARN, SoundSource.BLOCKS, 1, 0.9F + random.nextFloat() * 0.2F, false);
        if (phase == Phase.WARNING && time % STEAM_EVERY_TICKS == 0)
        {
            // Steam bleeding from the housing's sides as it draws the hammer up
            for (int i = 0; i < 2; i++)
            {
                double side = random.nextBoolean() ? -0.05 : 1.05;
                boolean alongX = random.nextBoolean();
                double x = pos.getX() + (alongX ? random.nextDouble() : side);
                double z = pos.getZ() + (alongX ? side : random.nextDouble());
                level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 0.1, z, (x - pos.getX() - 0.5) * 0.06, -0.01, (z - pos.getZ() - 0.5) * 0.06);
            }
        }
        if (PressCycle.isImpact(seed, time) && travel() > 0)
        {
            double floor = pos.getY() - 1 - travel();
            level.playLocalSound(pos.getX() + 0.5, floor, pos.getZ() + 0.5, FoundrySounds.PRESS_SLAM, SoundSource.BLOCKS, 1.2F, 0.8F + random.nextFloat() * 0.15F, false);
            var under = BlockPos.containing(pos.getX(), floor - 1, pos.getZ());
            var dust = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(under));
            for (int i = 0; i < 10; i++)
            {
                double angle = random.nextDouble() * Math.PI * 2;
                level.addParticle(dust, pos.getX() + 0.5 + Math.cos(angle) * 0.55, floor + 0.05, pos.getZ() + 0.5 + Math.sin(angle) * 0.55,
                        Math.cos(angle) * 0.12, 0.05, Math.sin(angle) * 0.12);
            }
            for (int i = 0; i < 6; i++)
                level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, floor + 0.1, pos.getZ() + 0.5, 0, 0, 0);
        }
        if (phase == Phase.LIFTING && lastPhase == Phase.DOWN)
            level.playLocalSound(pos, FoundrySounds.PRESS_LIFT, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F, false);
    }
}
