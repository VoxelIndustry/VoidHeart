package net.voxelindustry.voidheart.common.util;

import org.jspecify.annotations.Nullable;

/**
 * One player's hotbar as the void sees it: an urgent message holds its lines back until a given tick, the latest held line waits, and a line spoken
 * once the hold is over goes out at once and replaces any that waited, so an older line never covers a newer one.
 */
public final class VoiceQueue<T>
{
    private long        heldUntil = Long.MIN_VALUE;
    private @Nullable T pending;

    public void hold(long now, int ticks)
    {
        heldUntil = Math.max(heldUntil, now + ticks);
    }

    /**
     * @return the line to show now, or null when it waits for the hold to end
     */
    public @Nullable T offer(T line, long now)
    {
        if (now < heldUntil)
        {
            pending = line;
            return null;
        }
        pending = null;
        return line;
    }

    /**
     * @return the held line, once the hold is over, or null
     */
    public @Nullable T flush(long now)
    {
        if (pending == null || now < heldUntil)
            return null;
        var line = pending;
        pending = null;
        return line;
    }

    public boolean isIdle(long now)
    {
        return pending == null && now >= heldUntil;
    }
}
