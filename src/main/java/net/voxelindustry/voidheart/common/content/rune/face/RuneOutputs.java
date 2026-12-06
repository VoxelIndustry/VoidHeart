package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The redstone signal output runes give: a rune at the end of a complex's edges, when it acts, powers the block in front of each of its faces for a moment,
 * as a button would, so complexes talk to the rest of the world. Read by every block asking its neighbours for power, through a mixin on block states.
 */
public final class RuneOutputs
{
    public static final int SIGNAL = 15;

    /** For each level, the faces giving a signal and the tick each stops. */
    private static final Map<ServerLevel, Map<RuneFace, Long>> PULSES = new IdentityHashMap<>();
    /** Whether any face gives a signal anywhere, so the many signal checks of a world without one cost a field read. */
    private static volatile boolean any;

    private RuneOutputs()
    {
    }

    /**
     * Whether the block at {@code pos} gives a signal to the neighbour asking from the {@code toward} side, through a rune graved on that face.
     *
     * @param toward the way from the asking block to this one, as block signals are asked
     */
    public static boolean emits(BlockGetter getter, BlockPos pos, Direction toward)
    {
        if (!any || !(getter instanceof ServerLevel level))
            return false;
        var pulses = PULSES.get(level);
        return pulses != null && pulses.containsKey(new RuneFace(pos, toward.getOpposite()));
    }

    /**
     * Gives a signal from these faces until {@code until}, telling their neighbours.
     */
    public static void pulse(ServerLevel level, List<RuneFace> faces, long until)
    {
        var pulses = PULSES.computeIfAbsent(level, key -> new HashMap<>());
        // Set before telling, so a neighbour reading its power as it is told already sees the signal
        any = true;
        for (var face : faces)
        {
            boolean fresh = pulses.put(face, until) == null;
            if (fresh)
                tell(level, face);
        }
    }

    /** Ends the pulses whose time is up. */
    public static void tick(ServerLevel level)
    {
        if (!any)
            return;
        var pulses = PULSES.get(level);
        if (pulses == null || pulses.isEmpty())
            return;
        long now = level.getGameTime();
        var ended = pulses.entrySet().stream().filter(entry -> entry.getValue() <= now).map(Map.Entry::getKey).toList();
        ended.forEach(pulses::remove);
        ended.forEach(face -> tell(level, face));
        any = PULSES.values().stream().anyMatch(map -> !map.isEmpty());
    }

    public static void clear()
    {
        PULSES.clear();
        any = false;
    }

    private static void tell(ServerLevel level, RuneFace face)
    {
        var front = face.block().relative(face.facing());
        level.updateNeighborsAt(face.block(), level.getBlockState(face.block()).getBlock());
        level.updateNeighborsAt(front, level.getBlockState(front).getBlock());
    }
}
