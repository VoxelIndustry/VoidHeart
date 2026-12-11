package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Almoner's Purse, carried in the relic slot ({@link PilgrimRelics}): each foe its carrier slays drops a coin ({@link PurseCoin}) that snaps shut on
 * the next foe to step on it, so they lay traps as they fight. A carrier has at most {@link PurseCoins#MOST} coins waiting; one more springs the oldest.
 */
public final class AlmonersPurse
{
    /** Each carrier's coins still waiting, oldest first. */
    private static final Map<UUID, ArrayDeque<PurseCoin>> WAITING = new HashMap<>();

    private AlmonersPurse()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DEATH.register(AlmonersPurse::onDeath);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> WAITING.clear());
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.ALMONERS_PURSE);
    }

    /** Whether a creature is a foe its coins bite and its slaying drops one: anything hostile, or hunting a player, that no player keeps. */
    public static boolean foe(LivingEntity living)
    {
        return !(living instanceof Player) && !(living instanceof ArmorStand) && !living.isSpectator()
               && !(living instanceof OwnableEntity ownable && ownable.getOwnerReference() != null)
               && (living instanceof Enemy || living instanceof Mob mob && mob.getTarget() instanceof Player);
    }

    private static void onDeath(LivingEntity slain, DamageSource source)
    {
        if (!(source.getEntity() instanceof ServerPlayer carrier) || !(slain.level() instanceof ServerLevel level) || carrier.level() != level || !foe(slain)
            || !carries(carrier))
            return;
        var coin = PurseCoin.drop(level, carrier, slain);
        if (coin == null)
            return;
        var waiting = WAITING.computeIfAbsent(carrier.getUUID(), uuid -> new ArrayDeque<>());
        waiting.removeIf(other -> other.isRemoved() || !other.waiting());
        while (waiting.size() >= PurseCoins.MOST)
            waiting.poll().springNow();
        waiting.add(coin);
    }
}
