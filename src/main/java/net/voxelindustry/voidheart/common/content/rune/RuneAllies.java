package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.UUID;

/**
 * Who a rune counts as standing with whoever let it go or laid it: themselves, their covenant's members, and the pets of either. A player in no covenant
 * stands alone with their pets.
 */
public final class RuneAllies
{
    private RuneAllies()
    {
    }

    public static boolean allied(ServerLevel level, UUID user, LivingEntity entity)
    {
        if (user.equals(entity.getUUID()))
            return true;
        if (entity instanceof OwnableEntity pet)
        {
            // By the owner's id, so a pet stays allied while its owner is offline or elsewhere
            var keeper = pet.getOwnerReference();
            return keeper != null && Covenants.allied(level.getServer(), user, keeper.getUUID());
        }
        return entity instanceof Player && Covenants.allied(level.getServer(), user, entity.getUUID());
    }
}
