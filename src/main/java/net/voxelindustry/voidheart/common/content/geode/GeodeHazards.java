package net.voxelindustry.voidheart.common.content.geode;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the Geode Reliquary's crystal does on the server: a resonant point or singing crystal struck, shot, blasted or sung at by a fight close by
 * shatters into a burst of shards that cuts whatever stands near and sets off its neighbours, as {@link ResonanceChain} lays out.
 */
public final class GeodeHazards
{
    private static final int SHARD_PARTICLES = 24;
    private static final double SHARD_SPEED = 0.35;
    private static final int SPARKLE_PARTICLES = 10;
    private static final float SHATTER_VOLUME = 1.2F;
    private static final float SHATTER_PITCH = 0.9F;
    private static final float SHATTER_PITCH_SPREAD = 0.3F;

    private GeodeHazards()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) ->
        {
            if (entity.level() instanceof ServerLevel level && isLoud(source))
                disturb(level, entity.position());
        });
    }

    /**
     * A blow landed or a blast, but not the crystal's own shards nor the spikes, which would otherwise set off every crystal around at once.
     */
    private static boolean isLoud(DamageSource source)
    {
        if (source.is(GeodeContent.SHATTER_DAMAGE) || source.is(GeodeContent.SPIKES_DAMAGE))
            return false;
        return source.getEntity() != null || source.getDirectEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION);
    }

    /**
     * Shatters every resonant crystal close enough to have heard a fight or a blast there.
     */
    public static void disturb(ServerLevel level, Vec3 at)
    {
        int reach = ResonanceChain.DISTURB_RADIUS;
        var center = BlockPos.containing(at);
        if (!mayHoldResonant(level, center, reach))
            return;
        for (var pos : BlockPos.betweenClosed(center.offset(-reach, -reach, -reach), center.offset(reach, reach, reach)))
        {
            if (!ResonanceChain.disturbs(pos.getX() + 0.5 - at.x, pos.getY() + 0.5 - at.y, pos.getZ() + 0.5 - at.z))
                continue;
            var state = level.getBlockState(pos);
            if (isResonant(state))
                shatter(level, pos.immutable(), state);
        }
    }

    /**
     * Whether any chunk section around holds a resonant crystal at all, read from the sections' palettes, so a hit far from any crystal costs a few
     * lookups instead of a block-by-block search. Hits land everywhere, crystal only stands in a few places.
     */
    private static boolean mayHoldResonant(ServerLevel level, BlockPos center, int reach)
    {
        for (int sy = SectionPos.blockToSectionCoord(center.getY() - reach); sy <= SectionPos.blockToSectionCoord(center.getY() + reach); sy++)
        {
            int index = level.getSectionIndexFromSectionY(sy);
            if (index < 0 || index >= level.getSectionsCount())
                continue;
            for (int sz = SectionPos.blockToSectionCoord(center.getZ() - reach); sz <= SectionPos.blockToSectionCoord(center.getZ() + reach); sz++)
            {
                for (int sx = SectionPos.blockToSectionCoord(center.getX() - reach); sx <= SectionPos.blockToSectionCoord(center.getX() + reach); sx++)
                {
                    if (!(level.getChunk(sx, sz, ChunkStatus.FULL, false) instanceof LevelChunk chunk))
                        continue;
                    var section = chunk.getSection(index);
                    if (!section.hasOnlyAir() && section.maybeHas(GeodeHazards::isResonant))
                        return true;
                }
            }
        }
        return false;
    }

    public static boolean isResonant(BlockState state)
    {
        return state.getBlock() instanceof ResonantCrystalBlock || state.getBlock() instanceof SingingCrystalBlock;
    }

    /**
     * Breaks a resonant crystal into nothing: a burst of shards that cuts whatever stands within {@link ResonanceChain#BURST_RADIUS}, and its
     * neighbours set to go off after {@link ResonanceChain#DELAY_TICKS}.
     */
    public static void shatter(ServerLevel level, BlockPos pos, BlockState state)
    {
        var crystal = state.getValue(ResonantCrystalBlock.CRYSTAL);
        if (state.getBlock() instanceof SingingCrystalBlock)
            SingingCrystalBlock.removeBoth(level, pos, state);
        else
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

        var center = Vec3.atCenterOf(pos);
        var random = level.getRandom();
        level.playSound(null, pos, GeodeContent.RESONANT_SHATTER, SoundSource.BLOCKS, SHATTER_VOLUME, SHATTER_PITCH + random.nextFloat() * SHATTER_PITCH_SPREAD);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), center.x, center.y, center.z, SHARD_PARTICLES, 0.2, 0.3, 0.2, SHARD_SPEED);
        level.sendParticles(GeodeContent.shardParticle(crystal), center.x, center.y, center.z, SPARKLE_PARTICLES, 0.3, 0.4, 0.3, SHARD_SPEED);

        burst(level, center);
        chain(level, pos);
    }

    private static void burst(ServerLevel level, Vec3 center)
    {
        var source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(GeodeContent.SHATTER_DAMAGE));
        double radius = ResonanceChain.BURST_RADIUS;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius)))
        {
            if (living.getBoundingBox().getCenter().distanceTo(center) <= radius + living.getBbWidth() / 2)
                living.hurtServer(level, source, ResonanceChain.BURST_DAMAGE);
        }
    }

    private static void chain(ServerLevel level, BlockPos pos)
    {
        int reach = ResonanceChain.REACH;
        for (var other : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach)))
        {
            if (!ResonanceChain.inReach(other.getX() - pos.getX(), other.getY() - pos.getY(), other.getZ() - pos.getZ()))
                continue;
            var state = level.getBlockState(other);
            if (isResonant(state))
                level.scheduleTick(other.immutable(), state.getBlock(), ResonanceChain.DELAY_TICKS);
        }
    }
}
