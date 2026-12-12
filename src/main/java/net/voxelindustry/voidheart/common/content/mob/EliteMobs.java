package net.voxelindustry.voidheart.common.content.mob;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import net.voxelindustry.voidheart.common.world.dungeon.EliteWard;
import net.voxelindustry.voidheart.mixin.LivingEntityLastHurtAccessor;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Elites: dungeon mobs with twice the health, harder blows, one trait ({@link EliteAffix}) and richer drops. The trait is kept on the
 * mob and sent to every client tracking it, so it can be drawn.
 */
public final class EliteMobs
{
    public static final AttachmentType<EliteAffix> AFFIX = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "elite"),
            builder -> builder.persistent(EliteAffix.CODEC).syncWith(EliteAffix.STREAM_CODEC, AttachmentSyncPredicate.all()));

    public static final AttachmentType<EliteWard> WARD = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "elite_ward"),
            builder -> builder.persistent(EliteWard.CODEC).syncWith(EliteWard.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private static final Identifier HEALTH_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "elite_health");
    private static final Identifier SPEED_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "elite_haste");
    private static final Identifier SPLIT_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "elite_split");
    /** Vanilla only lets a hit through within this many ticks of the last if it is harder, so a ward must not spend a charge on it. */
    private static final int INVULNERABLE_THRESHOLD = 10;
    private static final int WARD_INVULNERABLE_TICKS = 20;
    private static final double SPLIT_SPREAD = 0.6;

    private EliteMobs()
    {
    }

    public static void register()
    {
        WardGlancePayload.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(EliteMobs::beforeDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> afterDamage(entity, source, damage));
        ServerLivingEntityEvents.AFTER_DEATH.register(EliteMobs::onDeath);
    }

    public static @Nullable EliteAffix affix(Entity entity)
    {
        return entity.getAttached(AFFIX);
    }

    public static boolean isElite(Entity entity)
    {
        return entity.hasAttached(AFFIX);
    }

    /**
     * Raises a freshly made mob to an elite, before it is added to the world.
     */
    public static void make(Mob mob, EliteAffix affix)
    {
        mob.setAttached(AFFIX, affix);
        addModifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER, DungeonBalance.ELITE_HEALTH - 1);
        if (affix.hastens())
        {
            // A mob already quick at its own pace is hastened less, or it can't be hit at all
            double haste = mob instanceof net.voxelindustry.voidheart.common.content.marionette.MarionetteDancer ? DungeonBalance.HASTENED_SPEED_QUICK : DungeonBalance.HASTENED_SPEED;
            addModifier(mob, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, haste);
            addModifier(mob, Attributes.FLYING_SPEED, SPEED_MODIFIER, haste);
        }
        if (affix.wards())
            mob.setAttached(WARD, EliteWard.FULL);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void addModifier(Mob mob, Holder<Attribute> attribute, Identifier id, double amount)
    {
        var instance = mob.getAttribute(attribute);
        if (instance != null && !instance.hasModifier(id))
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /**
     * An elite's blows and shots, however the mob deals them, all land harder.
     */
    public static float modifyOutgoing(DamageSource source, float amount)
    {
        var attacker = source.getEntity();
        return attacker != null && isElite(attacker) ? (float) (amount * DungeonBalance.ELITE_DAMAGE) : amount;
    }

    private static boolean beforeDamage(LivingEntity entity, DamageSource source, float amount)
    {
        var affix = affix(entity);
        if (affix == null || !affix.wards() || amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return true;
        if (entity.damageCooldownTime > INVULNERABLE_THRESHOLD)
            return true;

        if (!wardTurnsAside(entity, null, struckFrom(source)))
            return true;

        // As though the hit had landed: until the cooldown passes, only a harder blow gets through, and only by what it adds
        entity.damageCooldownTime = WARD_INVULNERABLE_TICKS;
        ((LivingEntityLastHurtAccessor) entity).voidheart$setLastHurt(amount);
        return false;
    }

    /**
     * Strikes a warded elite's ward, by a blow on it or on something it guards, such as a Marionette's strings.
     *
     * @param at   where the blow landed, or null for where a line from {@code from} meets the body
     * @param from where the blow came from, or null if unknown
     * @return whether a charge turned the blow aside
     */
    public static boolean wardTurnsAside(LivingEntity entity, @Nullable Vec3 at, @Nullable Vec3 from)
    {
        var affix = affix(entity);
        if (affix == null || !affix.wards())
            return false;
        long now = entity.level().getGameTime();
        var ward = entity.getAttachedOrElse(WARD, EliteWard.FULL);
        var struck = ward.struck(now);
        entity.setAttached(WARD, struck);
        if (!ward.turnsAside(now))
            return false;
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1, 0.6F);
        glance(entity, at, from, struck.charges() == 0);
        return true;
    }

    /** Where a blow came from: the eyes of whoever swung it, or the projectile, or the source's own position. */
    private static @Nullable Vec3 struckFrom(DamageSource source)
    {
        if (source.getDirectEntity() instanceof LivingEntity swinger)
            return swinger.getEyePosition();
        if (source.getDirectEntity() != null)
            return source.getDirectEntity().position();
        return source.getSourcePosition();
    }

    /**
     * Tells everyone who sees the elite where the blow glanced off its ward: where a line from the blow's origin to the middle of its body meets
     * the body's box, or failing an origin, the front of its chest.
     */
    private static void glance(LivingEntity entity, @Nullable Vec3 at, @Nullable Vec3 from, boolean broken)
    {
        var box = entity.getBoundingBox();
        var middle = box.getCenter();
        if (at == null)
        {
            if (from != null && !box.contains(from))
                at = box.clip(from, middle).orElse(middle);
            else
                at = middle.add(entity.getLookAngle().multiply(1, 0, 1).normalize().scale(entity.getBbWidth() / 2));
        }
        var outward = from != null ? from.subtract(at) : at.subtract(middle);
        if (outward.lengthSqr() < 1.0E-6)
            outward = entity.getLookAngle();
        var payload = new WardGlancePayload(entity.getId(), at, outward.normalize(), broken, entity.getRandom().nextInt());
        PlayerLookup.tracking(entity).forEach(viewer -> ServerPlayNetworking.send(viewer, payload));
    }

    private static void afterDamage(LivingEntity entity, DamageSource source, float damage)
    {
        if (damage <= 0 || !(source.getEntity() instanceof LivingEntity attacker))
            return;

        var affix = affix(attacker);
        if (affix == EliteAffix.VAMPIRIC && attacker.isAlive())
            attacker.heal((float) (damage * DungeonBalance.VAMPIRIC_SHARE));
        else if (affix == EliteAffix.VOID_TOUCHED)
            entity.addEffect(new MobEffectInstance((Holder<MobEffect>) MobEffects.WITHER, DungeonBalance.VOID_TOUCHED_WITHER_TICKS,
                    DungeonBalance.VOID_TOUCHED_WITHER_AMPLIFIER), attacker);
        else if (affix == EliteAffix.SEARING)
            entity.igniteForSeconds(net.voxelindustry.voidheart.common.world.underway.UnderwayBalance.SEARING_SECONDS);
    }

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        var affix = affix(entity);
        if (affix == EliteAffix.SPLITTING && entity instanceof Mob mob && entity.level() instanceof ServerLevel level)
            split(level, mob);
        else if (affix != null && affix.isRefit() && entity.level() instanceof ServerLevel level)
            net.voxelindustry.voidheart.common.content.underway.security.MachineRefits.wrecked(level, entity);
    }

    /**
     * An elite rolls its loot table again on top of its own drops, when and as the game rolls them: only if mobs drop loot at all, with the
     * same credit to a player who had hurt it.
     */
    public static void dropExtraLoot(LivingEntity entity, ServerLevel level, DamageSource source, boolean playerKilled)
    {
        if (!isElite(entity))
            return;
        entity.getLootTable().ifPresent(table ->
        {
            for (int roll = 0; roll < DungeonBalance.ELITE_EXTRA_LOOT_ROLLS; roll++)
                entity.dropFromLootTable(level, source, playerKilled, table);
        });
    }

    /**
     * Lesser, common copies: they are no part of what the dungeon counts, and they do not split again.
     */
    private static void split(ServerLevel level, Mob elite)
    {
        for (int copy = 0; copy < DungeonBalance.SPLITTING_COPIES; copy++)
        {
            var mob = elite.getType().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (!(mob instanceof Mob split))
                continue;

            double angle = Math.PI * 2 * copy / DungeonBalance.SPLITTING_COPIES + elite.getYRot();
            split.snapTo(elite.getX() + Math.cos(angle) * SPLIT_SPREAD, elite.getY(), elite.getZ() + Math.sin(angle) * SPLIT_SPREAD, elite.getYRot(), 0);
            split.finalizeSpawn(level, level.getCurrentDifficultyAt(elite.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
            var health = split.getAttribute(Attributes.MAX_HEALTH);
            if (health != null)
                health.addPermanentModifier(new AttributeModifier(SPLIT_MODIFIER, DungeonBalance.SPLITTING_HEALTH - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            split.setHealth(split.getMaxHealth());
            split.setPersistenceRequired();
            if (elite.getTarget() != null)
                split.setTarget(elite.getTarget());
            level.addFreshEntityWithPassengers(split);
        }
    }
}
