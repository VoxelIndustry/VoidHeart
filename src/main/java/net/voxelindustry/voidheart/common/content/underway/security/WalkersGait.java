package net.voxelindustry.voidheart.common.content.underway.security;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.UnderFrames;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Walker's gait: a frame closed over a full set of Chthonian plating, the Underway's own walkers' salvaged hide, passes for one of them. The fort's eyes,
 * searchlights, tripwires, turrets, guns, carts and walkers let its wearer by until they strike one of its units or one strikes them, and for
 * {@value ArmorBalance#GAIT_REVEALED_TICKS} ticks after the last such blow. Its head units are never fooled, and whoever a Marshal marks is seen for what
 * they are. Not saved: a restart fools them all again.
 */
public final class WalkersGait
{
    /** Until when each player is seen for what they are, by the game time. */
    private static final Map<UUID, Long> REVEALED = new HashMap<>();

    private WalkersGait()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) ->
        {
            if (entity instanceof Player player && isUnit(source.getEntity()))
                reveal(player);
        });
        // A killing blow skips AFTER_DAMAGE, and the respawned wearer would pass at once
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity instanceof Player player && isUnit(source.getEntity()))
                reveal(player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> REVEALED.remove(handler.getPlayer().getUUID()));
    }

    /** Whether an entity is one of the Underway's units, head units included. */
    public static boolean isUnit(@Nullable Entity entity)
    {
        return entity instanceof SecurityMob || entity instanceof MountedUnit;
    }

    /** Whether a unit takes this player for one of its own walkers: it is no head unit, and they pass for a walker now. */
    public static boolean fools(@Nullable Entity unit, Player player)
    {
        return !(unit instanceof PartyBoss) && hidden(player);
    }

    /** Whether the player passes for one of the Underway's walkers now: in their frame on a full Chthonian set, and not seen for what they are lately. */
    public static boolean hidden(Player player)
    {
        if (!UnderFrames.of(player).walkersGait())
            return false;
        var until = REVEALED.get(player.getUUID());
        return until == null || player.level().getGameTime() >= until;
    }

    /** The player struck or was struck by a unit, or was marked: the fort sees them for what they are a while. */
    public static void reveal(Player player)
    {
        if (player.level().isClientSide())
            return;
        REVEALED.put(player.getUUID(), player.level().getGameTime() + ArmorBalance.GAIT_REVEALED_TICKS);
    }

    /** Takes back what was seen of every player, for review. */
    public static void forget(Player player)
    {
        REVEALED.remove(player.getUUID());
    }
}
