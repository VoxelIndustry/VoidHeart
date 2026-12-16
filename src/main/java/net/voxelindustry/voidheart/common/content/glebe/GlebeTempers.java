package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * How a glebe treats what touches it, by its temper, once a cell is past sprouting. Snaring slows, Thorned pricks, Soporific dulls, all sparing the
 * planter's side as runes count allies: the planter, their covenant and the pets and creatures of either. Nourishing mends that side alone. Hungry eats
 * items left lying on it a while, which feeds it as a death would a Carrion strain, and the drops of a creature dying on it at once. A ripe Spores
 * cell now and then puffs its temper over the creatures round it.
 */
public final class GlebeTempers
{
    private GlebeTempers()
    {
    }

    /** Something stands in or on a cell. */
    static void touch(ServerLevel level, BlockPos pos, Entity entity)
    {
        var glebe = GlebeState.get(level);
        var cell = glebe.glebe().cell(pos.asLong());
        if (cell == null || cell.stage() == Glebe.Stage.SPROUT)
            return;
        var planting = glebe.glebe().planting(cell.planting());
        if (planting == null)
            return;
        var temper = planting.genome().expressed(Locus.TEMPER);
        if (temper == Allele.INERT)
            return;
        var owner = glebe.ownerOf(planting.lineage());
        if (entity instanceof ItemEntity item)
        {
            if (temper == Allele.HUNGRY && item.getAge() >= GlebeBalance.HUNGRY_ITEM_AGE && !item.isRemoved())
            {
                item.discard();
                level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.6F, 0.7F);
                glebe.died(level, pos);
            }
            return;
        }
        if (entity instanceof LivingEntity living)
            affect(level, owner, temper, living, true);
    }

    /** What already lay round a creature over a Hungry cell as it was about to die, so only what it drops is eaten. */
    private static final Map<LivingEntity, Set<UUID>> LYING = new WeakHashMap<>();

    /** Notes what lies round a creature about to die over a Hungry cell, before its drops fall. */
    static void beforeDeath(ServerLevel level, LivingEntity entity)
    {
        if (entity instanceof Player || hungryUnder(GlebeState.get(level), entity.blockPosition()) == null)
            return;
        var lying = new HashSet<UUID>();
        for (var item : level.getEntitiesOfClass(ItemEntity.class, corpseBox(entity), item -> !item.isRemoved()))
            lying.add(item.getUUID());
        LYING.put(entity, lying);
    }

    /**
     * A creature died over a Hungry cell past sprouting, in it or on it, or over a root under it: the cell eats what it dropped at once and comes on a
     * stage. Players' deaths are never eaten, nor anything that lay there before it died.
     */
    static void eatCorpse(ServerLevel level, LivingEntity entity)
    {
        var lying = LYING.remove(entity);
        if (lying == null)
            return;
        var state = GlebeState.get(level);
        var at = hungryUnder(state, entity.blockPosition());
        if (at == null)
            return;
        var drops = level.getEntitiesOfClass(ItemEntity.class, corpseBox(entity),
                item -> !item.isRemoved() && item.getAge() <= GlebeBalance.CORPSE_DROP_AGE && !lying.contains(item.getUUID()));
        if (drops.isEmpty())
            return;
        drops.forEach(Entity::discard);
        level.playSound(null, at, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.9F, 0.5F);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 6, 0.4, 0.1, 0.4, 0);
        state.quicken(level, at);
    }

    private static AABB corpseBox(LivingEntity entity)
    {
        return entity.getBoundingBox().inflate(1);
    }

    /** The Hungry cell past sprouting at a creature's feet or under them, or null. */
    private static @Nullable BlockPos hungryUnder(GlebeState state, BlockPos feet)
    {
        for (var pos : new BlockPos[] { feet, feet.below() })
        {
            var cell = state.glebe().cell(pos.asLong());
            if (cell == null || cell.stage() == Glebe.Stage.SPROUT)
                continue;
            var planting = state.glebe().planting(cell.planting());
            if (planting != null && planting.genome().expressed(Locus.TEMPER) == Allele.HUNGRY)
                return pos;
        }
        return null;
    }

    /** Lays a temper's touch on a creature, sparing or mending the planter's side. */
    public static void affect(ServerLevel level, @Nullable UUID owner, Allele temper, LivingEntity living, boolean pricks)
    {
        if (living instanceof Player player && (player.isCreative() || player.isSpectator()))
            return;
        boolean ally = owner != null && RuneAllies.allied(level, owner, living);
        switch (temper)
        {
            case SNARING ->
            {
                if (!ally)
                    renew(living, new MobEffectInstance(MobEffects.SLOWNESS, GlebeBalance.TEMPER_TICKS, 1));
            }
            case THORNED ->
            {
                if (!ally && pricks)
                    living.hurtServer(level, level.damageSources().sweetBerryBush(), GlebeBalance.THORN_DAMAGE);
            }
            case SOPORIFIC ->
            {
                if (!ally)
                {
                    renew(living, new MobEffectInstance(MobEffects.SLOWNESS, GlebeBalance.TEMPER_TICKS, 0));
                    renew(living, new MobEffectInstance(MobEffects.WEAKNESS, GlebeBalance.TEMPER_TICKS, 0));
                }
            }
            case NOURISHING ->
            {
                if (ally)
                    renew(living, new MobEffectInstance(MobEffects.REGENERATION, GlebeBalance.TEMPER_TICKS, 0));
            }
            case HUNGRY ->
            {
                if (!ally)
                    renew(living, new MobEffectInstance(MobEffects.HUNGER, GlebeBalance.TEMPER_TICKS, 0));
            }
            default ->
            {
            }
        }
    }

    /** Puffs the ripe Spores cells of a planting, each by chance, over whatever stands round it. */
    static void puff(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting)
    {
        if (planting == null || planting.genome().expressed(Locus.YIELD) != Allele.SPORES)
            return;
        var temper = planting.genome().expressed(Locus.TEMPER);
        var owner = state.ownerOf(planting.lineage());
        var random = level.getRandom();
        for (long position : planting.cells())
        {
            var cell = state.glebe().cell(position);
            if (cell == null || cell.stage() != Glebe.Stage.RIPE || random.nextDouble() >= GlebeBalance.SPORE_PUFF_ODDS)
                continue;
            var pos = BlockPos.of(position);
            if (!level.isLoaded(pos))
                continue;
            // The cloud takes its temper's colour, with a few of the spores drifting on
            level.sendParticles(new DustParticleOptions(StrainSketch.temperColour(temper), 1.6F), pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 30,
                    GlebeBalance.SPORE_CLOUD * 0.4, 0.5, GlebeBalance.SPORE_CLOUD * 0.4, 0.01);
            level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10, 1, 0.6, 1, 0.02);
            level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.BLOCKS, 0.4F, 1.4F);
            if (temper == Allele.INERT)
                continue;
            for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(GlebeBalance.SPORE_CLOUD)))
                affect(level, owner, temper, living, false);
        }
    }

    private static void renew(LivingEntity living, MobEffectInstance effect)
    {
        var held = living.getEffect(effect.getEffect());
        if (held == null || held.getDuration() < GlebeBalance.TEMPER_TICKS / 2 || held.getAmplifier() < effect.getAmplifier())
            living.addEffect(effect);
    }
}
