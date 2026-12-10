package net.voxelindustry.voidheart.client.curse;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Every player this client sees carrying the rider, its own player included. It is drawn on the player's model by {@code StigmaLayer}, so the
 * bearer only sees it on themselves from outside their eyes: in third person and on their inventory's figure.
 */
public final class StigmaPresences
{
    private static final Map<Integer, StigmaPresence> RIDERS = new HashMap<>();

    private StigmaPresences()
    {
    }

    public static void register()
    {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(StigmaPresences::tick);
    }

    public static void begin(int entityId, long seed, int age)
    {
        RIDERS.put(entityId, new StigmaPresence(entityId, seed, age));
    }

    public static void end(int entityId)
    {
        RIDERS.remove(entityId);
    }

    public static void clear()
    {
        RIDERS.clear();
    }

    public static @Nullable StigmaPresence of(int entityId)
    {
        return RIDERS.get(entityId);
    }

    private static void tick(Minecraft minecraft)
    {
        if (RIDERS.isEmpty())
            return;
        if (minecraft.level == null)
        {
            clear();
            return;
        }
        if (minecraft.isPaused() || !minecraft.level.tickRateManager().runsNormally())
            return;

        var iterator = RIDERS.values().iterator();
        while (iterator.hasNext())
        {
            var rider = iterator.next();
            if (!(minecraft.level.getEntity(rider.entityId()) instanceof AbstractClientPlayer player) || rider.isFinished())
            {
                iterator.remove();
                continue;
            }
            rider.tick(minecraft, player);
        }
    }
}
