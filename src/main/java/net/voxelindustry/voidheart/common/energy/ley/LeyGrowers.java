package net.voxelindustry.voidheart.common.energy.ley;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.common.energy.ley.LeyStoneBalance.GROWER_GLEBE_HEIGHT;
import static net.voxelindustry.voidheart.common.energy.ley.LeyStoneBalance.GROWER_RADIUS;

/**
 * The growers loaded in each level and how well each is supplied, for the Ley-fed glebe round them, which grows on a clock of its own rather than by
 * random ticks. Growers don't stack there: a cell is fed by the best supplied one it stands near.
 */
public final class LeyGrowers
{
    private static final Map<ServerLevel, Map<BlockPos, Float>> BY_LEVEL = new WeakHashMap<>();

    private LeyGrowers()
    {
    }

    public static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BY_LEVEL.clear());
    }

    /** Files a grower's supply, having the glebe round it look again once it starts feeding it. */
    static void update(ServerLevel level, BlockPos grower, float supply)
    {
        if (!(supply > 0))
        {
            remove(level, grower);
            return;
        }
        var before = BY_LEVEL.computeIfAbsent(level, key -> new HashMap<>()).put(grower.immutable(), supply);
        if (before != null || !GlebeState.growsIn(level))
            return;
        var glebe = GlebeState.get(level);
        for (var pos : BlockPos.betweenClosed(grower.offset(-GROWER_RADIUS, -GROWER_GLEBE_HEIGHT, -GROWER_RADIUS),
                grower.offset(GROWER_RADIUS, GROWER_GLEBE_HEIGHT, GROWER_RADIUS)))
            glebe.wake(pos);
    }

    static void remove(ServerLevel level, BlockPos grower)
    {
        var growers = BY_LEVEL.get(level);
        if (growers != null)
            growers.remove(grower);
    }

    /** The supply, from 0 to 1, of the best supplied grower the position stands near, or 0 where none reaches. */
    public static float supplyAt(ServerLevel level, BlockPos pos)
    {
        var growers = BY_LEVEL.get(level);
        if (growers == null || growers.isEmpty())
            return 0;
        float best = 0;
        for (var entry : growers.entrySet())
        {
            var at = entry.getKey();
            if (Math.abs(at.getX() - pos.getX()) <= GROWER_RADIUS && Math.abs(at.getZ() - pos.getZ()) <= GROWER_RADIUS
                && Math.abs(at.getY() - pos.getY()) <= GROWER_GLEBE_HEIGHT)
                best = Math.max(best, entry.getValue());
        }
        return best;
    }
}
