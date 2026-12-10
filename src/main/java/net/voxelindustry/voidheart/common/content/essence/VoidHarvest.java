package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Void essence, drawn by collectors attuned to it with voidstone from where the void stands open: a fissure or wound trickles it by its size, and an
 * armillary holding a way open pours more the deeper the way goes, most of all into the Daedalus. Both pour once a second.
 */
public final class VoidHarvest
{
    /**
     * Ticks between pours.
     */
    public static final int EMIT_TICKS = 20;

    /**
     * How far from a fissure or an armillary a collector draws Void.
     */
    public static final int RANGE = 8;

    /**
     * Void a second per unit of a fissure's width, a trickle beside an armillary's. Guess.
     */
    public static final float FISSURE_PER_WIDTH = 4;

    /**
     * Void a second from an armillary holding a way into a bubble of depth 1 to 5. Guess.
     */
    static final int[] ARMILLARY_PER_DEPTH = { 10, 25, 45, 70, 100 };

    /**
     * Void a second from an armillary holding the way into the Daedalus, under the deepest bubbles. Guess.
     */
    public static final int ARMILLARY_DAEDALUS = 150;

    private VoidHarvest()
    {
    }

    /**
     * @return Void a fissure or wound of this size gives each second
     */
    public static int fromFissure(float size)
    {
        return size > 0 ? Math.max(1, Math.round(size * FISSURE_PER_WIDTH)) : 0;
    }

    /**
     * @param depth the bubble's depth, from 1 to 5, clamped
     * @return Void an armillary holding a way into a bubble this deep gives each second
     */
    public static int fromBubble(int depth)
    {
        return ARMILLARY_PER_DEPTH[Math.clamp(depth, 1, ARMILLARY_PER_DEPTH.length) - 1];
    }

    /**
     * Whether a source pours on this tick, spread across sources by their position so they don't all pour together.
     */
    public static boolean pours(long gameTime, BlockPos source)
    {
        return Math.floorMod(gameTime + source.hashCode(), EMIT_TICKS) == 0;
    }

    public static int emit(ServerLevel level, BlockPos source, int amount)
    {
        return CollectorDraw.emit(level, source, RANGE, EssenceRegistry.VOID, amount);
    }
}
