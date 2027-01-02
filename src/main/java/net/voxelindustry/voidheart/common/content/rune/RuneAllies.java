package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.UUID;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Blessing;

/**
 * Who a rune counts as standing with whoever let it go or laid it: themselves, their covenant's members, and the pets of either and what a blessing lent them. A player in no covenant
 * stands alone with their pets.
 */
public final class RuneAllies
{
    private RuneAllies()
    {
    }

    /**
     * Whether what a player left in the world may harm another player: always themselves, by the game's own rule while they are online, and with them away
     * whether the world lets players harm each other at all.
     */
    public static boolean mayHarm(ServerLevel level, UUID user, Player struck)
    {
        if (user.equals(struck.getUUID()))
            return true;
        var player = level.getServer().getPlayerList().getPlayer(user);
        return player != null ? player.canHarmPlayer(struck) : level.isPvpAllowed();
    }

    /** Whether a blow of a player's may land: on no ally, nor on a player the world has them spare. */
    public static boolean mayStrike(ServerLevel level, Player user, LivingEntity struck)
    {
        return struck != user && struck.isAlive() && !allied(level, user.getUUID(), struck)
                && !(struck instanceof Player player && (player.isCreative() || player.isSpectator() || !user.canHarmPlayer(player)));
    }

    public static boolean allied(ServerLevel level, UUID user, LivingEntity entity)
    {
        if (user.equals(entity.getUUID()))
            return true;
        // What got up for a player out of a creature they had blessed, first, as a horse or a cat among them has an owner of its own to have
        var lent = Blessing.lentTo(entity);
        if (lent != null)
            return Covenants.allied(level.getServer(), user, lent);
        if (entity instanceof OwnableEntity pet)
        {
            // By the owner's id, so a pet stays allied while its owner is offline or elsewhere
            var keeper = pet.getOwnerReference();
            return keeper != null && Covenants.allied(level.getServer(), user, keeper.getUUID());
        }
        return entity instanceof Player && Covenants.allied(level.getServer(), user, entity.getUUID());
    }
}
