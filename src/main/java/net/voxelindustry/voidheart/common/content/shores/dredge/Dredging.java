package net.voxelindustry.voidheart.common.content.shores.dredge;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who has a grapnel out, and which stretches of the drift gave up their catch on which tide. Never saved: a stretch dredged before a restart gives again.
 */
public final class Dredging
{
    private static final Map<UUID, Grapnel> OUT    = new HashMap<>();
    /** Each stretch on each tide it gave up its catch, kept from the tide before the newest on, as no grapnel stays out much longer. */
    private static final Set<Stretch>       TAKEN  = new HashSet<>();
    private static long                     newest = Long.MIN_VALUE;

    /** One stretch of the drift on one tide. */
    private record Stretch(long spot, long tide)
    {
    }

    private Dredging()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
    }

    public static void reset()
    {
        OUT.clear();
        forget();
    }

    /** The grapnel a player has out, or null. */
    public static @Nullable Grapnel out(Player player)
    {
        var grapnel = OUT.get(player.getUUID());
        if (grapnel != null && grapnel.isRemoved())
        {
            OUT.remove(player.getUUID());
            return null;
        }
        return grapnel;
    }

    static void cast(Player player, Grapnel grapnel)
    {
        var before = OUT.put(player.getUUID(), grapnel);
        if (before != null && before != grapnel)
            before.discard();
    }

    static void drop(Grapnel grapnel)
    {
        OUT.values().remove(grapnel);
    }

    /** Which tide of the coast's clock it is now. */
    public static long tide(MinecraftServer server, long gameTime)
    {
        return ShoresFlotsam.tide(gameTime + ShoresClocks.get(server).tideShift());
    }

    public static boolean taken(long spot, long tide)
    {
        return TAKEN.contains(new Stretch(spot, tide));
    }

    /** Marks a stretch as having given up its catch on a tide, whichever tide it is, so a grapnel reeled in late never frees a later one's. */
    public static void take(long spot, long tide)
    {
        if (tide > newest)
        {
            newest = tide;
            TAKEN.removeIf(stretch -> stretch.tide() < tide - 1);
        }
        TAKEN.add(new Stretch(spot, tide));
    }

    /** Lets every stretch give again, for review. */
    public static void forget()
    {
        TAKEN.clear();
        newest = Long.MIN_VALUE;
    }
}
