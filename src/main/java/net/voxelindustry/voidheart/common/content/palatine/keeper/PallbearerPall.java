package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * The pall hung from a Pallbearer's back: whoever stands under it is in the dark, and heals nothing from food until they are out from under it.
 */
public final class PallbearerPall
{
    static final int CHECK_TICKS = 10;
    private static final int DARK_TICKS = 50;

    /** Until when, in their level's game time, each player is smothered. */
    private static final Map<Player, Long> SMOTHERED = new WeakHashMap<>();

    private PallbearerPall()
    {
    }

    public static boolean withholdsHealing(Player player)
    {
        var until = SMOTHERED.get(player);
        return until != null && player.level().getGameTime() <= until;
    }

    static void hang(ServerLevel level, Pallbearer bearer)
    {
        double yaw = Math.toRadians(bearer.getYRot());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        for (var player : level.players())
        {
            double x = player.getX() - bearer.getX(), z = player.getZ() - bearer.getZ(), up = player.getY() - bearer.getY();
            double along = x * forwardX + z * forwardZ, aside = -x * forwardZ + z * forwardX;
            if (Math.abs(along) > PALL_ALONG || Math.abs(aside) > PALL_ASIDE || up < -2 || up > bearer.height() || player.isCreative() || player.isSpectator())
                continue;
            SMOTHERED.put(player, level.getGameTime() + CHECK_TICKS);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARK_TICKS, 0, true, false), bearer);
        }
    }
}
