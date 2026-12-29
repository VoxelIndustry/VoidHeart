package net.voxelindustry.voidheart.common.content.fight;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Keeps each {@link PartyBoss}'s party as blows land, and its health in step with the party: the health share it has left stays the same as it grows,
 * so thresholds kept as shares of health, such as the Dullahan's ninths or the Mess's half, still fall where they did.
 */
public final class FightParties
{
    /** The one modifier a boss's health carries for its party, replaced as the party changes, and saved with the boss. */
    public static final Identifier HEALTH_ID = Identifier.fromNamespaceAndPath(MODID, "fight_party_health");
    /**
     * How high any max health may go, past vanilla's 1024, so a party's share isn't cut off: the Kernacian Mess alone stands at 2400. Raised by
     * {@code MixinRangedAttributeMaxHealth}.
     */
    public static final double MAX_HEALTH = 16384;

    private FightParties()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(FightParties::beforeHurt);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(FightParties::onHurt);
        // A killing blow lands too, though the damage event skips it
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> onHurt(entity, source, 0, 0, false));
    }

    /**
     * Before a blow lands, while the boss's health is still what it was: a boss that rests skips its own ticks, so a fight that went quiet while it
     * rested is closed here, before the blow starts a new one.
     */
    private static boolean beforeHurt(LivingEntity entity, DamageSource source, float amount)
    {
        endIfOver(entity);
        // A player joining lands their first blow on a boss already sized for them, so a threshold it crosses counts them in
        if (entity instanceof PartyBoss && source.getEntity() instanceof ServerPlayer player && !player.isSpectator())
            engage(entity, player);
        return true;
    }

    /** A player hurting a boss, or hurt by one, joins its fight; projectiles count for whoever fired them. */
    private static void onHurt(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        var from = source.getEntity();
        if (entity instanceof PartyBoss boss && from instanceof ServerPlayer player && !player.isSpectator())
        {
            boss.fightParty().threat().add(player.getUUID(), damage, entity.level().getGameTime());
            engage(entity, player);
        }
        else if (entity instanceof ServerPlayer player && from instanceof PartyBoss && from instanceof LivingEntity boss && !player.isSpectator())
            engage(boss, player);
    }

    public static void engage(LivingEntity boss, ServerPlayer player)
    {
        endIfOver(boss);
        if (boss instanceof PartyBoss partyBoss && partyBoss.fightParty().engage(player.getUUID(), boss.level().getGameTime()))
            rescale(boss);
    }

    /**
     * Called every tick by a boss: a fight no one has kept up and the boss has healed from is over, so the next starts from one player again. A boss
     * that keeps its wounds keeps the party that dealt them.
     */
    public static void tick(LivingEntity boss)
    {
        endIfOver(boss);
    }

    private static void endIfOver(LivingEntity boss)
    {
        if (!(boss instanceof PartyBoss partyBoss) || !boss.isAlive())
            return;
        var party = partyBoss.fightParty();
        if (party.quietAt(boss.level().getGameTime()) && boss.getHealth() >= boss.getMaxHealth())
        {
            party.reset();
            rescale(boss);
        }
    }

    /**
     * Picks whom the boss goes after by {@link FightThreat}: the player whose blows hurt it most lately, held for a while, and the first candidate
     * while nobody's blows count.
     *
     * @param candidates the players it may go after, the one it would pick without threat first, such as the nearest
     */
    public static <T extends LivingEntity> @Nullable T target(LivingEntity boss, List<T> candidates)
    {
        if (!(boss instanceof PartyBoss partyBoss))
            return candidates.isEmpty() ? null : candidates.getFirst();
        var ids = new ArrayList<UUID>(candidates.size());
        for (var candidate : candidates)
            ids.add(candidate.getUUID());
        var chosen = partyBoss.fightParty().threat().choose(ids, boss.level().getGameTime());
        for (var candidate : candidates)
        {
            if (candidate.getUUID().equals(chosen))
                return candidate;
        }
        return null;
    }

    /** Sets the boss's health for its party, keeping the share it has left. */
    public static void rescale(LivingEntity boss)
    {
        if (!(boss instanceof PartyBoss partyBoss))
            return;
        var maxHealth = boss.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null)
            return;

        float share = boss.getMaxHealth() > 0 ? boss.getHealth() / boss.getMaxHealth() : 1;
        double extra = FightParty.healthMultiplier(partyBoss.fightParty().size(), partyBoss.healthPerMate()) - 1;
        maxHealth.removeModifier(HEALTH_ID);
        if (extra > 0)
            maxHealth.addPermanentModifier(new AttributeModifier(HEALTH_ID, extra, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        if (boss.isAlive())
            boss.setHealth(share * boss.getMaxHealth());
    }
}
