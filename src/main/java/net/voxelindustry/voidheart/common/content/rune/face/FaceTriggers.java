package net.voxelindustry.voidheart.common.content.rune.face;

import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;

import java.util.Map;
import java.util.Set;

/**
 * When a rune on a block face answers, apart from the game.
 */
public final class FaceTriggers
{
    private FaceTriggers()
    {
    }

    public static int gazed(int before, boolean looking, int ticks)
    {
        return looking ? before + ticks : 0;
    }

    public static boolean gazeHeld(int gazed)
    {
        return gazed >= RuneBalance.GAZE_TICKS;
    }

    public static boolean signalRose(boolean before, boolean now)
    {
        return now && !before;
    }

    /**
     * @param onWorld whether the rune acts on blocks or items, so its owner's side may set it off too
     */
    public static boolean answers(boolean gives, boolean allied, boolean onWorld)
    {
        return onWorld && allied || gives == allied;
    }

    public static int rest(Rune rune)
    {
        return rune.has(Glyph.SEARING) ? Math.round(RuneBalance.FACE_REST_TICKS * RuneBalance.SEARING_REST) : RuneBalance.FACE_REST_TICKS;
    }

    public static boolean rested(long now, long readyAt)
    {
        return now >= readyAt;
    }

    /** Below this squared speed an item lying on the ground counts as come to rest, for Rest. */
    public static final double REST_SPEED_SQR = 1.0E-4;

    public static boolean atRest(boolean onGround, double speedSqr)
    {
        return onGround && speedSqr < REST_SPEED_SQR;
    }

    /**
     * Whether a Concord rune answers: every rune upstream of it acted within the window up to now.
     *
     * @param heard when each upstream rune last acted
     */
    public static boolean concord(Set<Integer> upstream, Map<Integer, Long> heard, long now, int window)
    {
        if (upstream.isEmpty())
            return false;
        for (int node : upstream)
        {
            var at = heard.get(node);
            if (at == null || now - at > window)
                return false;
        }
        return true;
    }
}
