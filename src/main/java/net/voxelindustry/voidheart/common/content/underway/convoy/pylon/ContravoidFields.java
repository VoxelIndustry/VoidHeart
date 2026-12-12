package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Contravoid fields standing in each level, filed by their pylons as they rise, fall and are unloaded, on the server and, from what pylons sync,
 * on each client.
 */
public final class ContravoidFields
{
    private static final Map<Level, Map<BlockPos, ContravoidField>> LEVELS = Collections.synchronizedMap(new WeakHashMap<>());

    private ContravoidFields()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LEVELS.clear());
    }

    static void file(Level level, BlockPos pylon, double radius)
    {
        if (radius <= 0)
        {
            drop(level, pylon);
            return;
        }
        LEVELS.computeIfAbsent(level, key -> new HashMap<>())
                .put(pylon.immutable(), new ContravoidField(pylon.getX() + 0.5, pylon.getY() + 0.5, pylon.getZ() + 0.5, radius));
    }

    static void drop(Level level, BlockPos pylon)
    {
        var fields = LEVELS.get(level);
        if (fields != null)
            fields.remove(pylon);
    }

    public static List<ContravoidField> in(Level level)
    {
        var fields = LEVELS.get(level);
        return fields == null ? List.of() : List.copyOf(fields.values());
    }
}
