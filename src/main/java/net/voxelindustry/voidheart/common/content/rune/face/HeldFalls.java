package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Falling blocks a Stillness rune holds where they lie for a while: sand, gravel or concrete powder stays up with nothing under it until the hold runs out,
 * then falls as it would have. Read by a mixin on the falling block's tick.
 */
public final class HeldFalls
{
    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> HELD = new HashMap<>();

    private HeldFalls()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }

    public static void hold(ServerLevel level, BlockPos pos, int ticks)
    {
        var held = HELD.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        // Holds on blocks no one looks up again would otherwise stay for the whole session
        long now = level.getGameTime();
        held.values().removeIf(until -> until <= now);
        held.put(pos.immutable(), now + ticks);
    }

    /** Ticks left on the hold at this block, or 0 when it isn't held. */
    public static long left(ServerLevel level, BlockPos pos)
    {
        var held = HELD.get(level.dimension());
        if (held == null)
            return 0;
        var until = held.get(pos);
        if (until == null)
            return 0;
        long left = until - level.getGameTime();
        if (left <= 0)
            held.remove(pos);
        return Math.max(0, left);
    }

    public static boolean held(ServerLevel level, BlockPos pos)
    {
        return left(level, pos) > 0;
    }
}
