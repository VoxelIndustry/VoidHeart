package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * The warning the hall gives before the Kernacian Mess wakes: a count that runs up while someone treads the star chart and back down once no one
 * does, the grilles coming down with it. Pure, so it can be tested without a world.
 */
public final class MessAlarm
{
    private MessAlarm()
    {
    }

    /** @return the count a tick later: up by one while the chart is trodden, down quicker once it isn't */
    public static int next(int count, boolean trodden)
    {
        return trodden ? Math.min(ALARM_TICKS, count + 1) : Math.max(0, count - ALARM_EBB);
    }

    /** @return whether the count has run out, so the Mess wakes */
    public static boolean isOver(int count)
    {
        return count >= ALARM_TICKS;
    }

    /** @return how many of the grilles' steps are down at a count: the first at once, the last only as the Mess wakes */
    public static int grilleSteps(int count)
    {
        return count <= 0 ? 0 : 1 + Math.min(count, ALARM_TICKS) * (AtelierPlan.GRILLE_STEPS - 1) / ALARM_TICKS;
    }

    /** @return whether the bell tolls at a count, quicker towards its end */
    public static boolean tolls(int count)
    {
        int every = ALARM_TICKS - count <= ALARM_HURRIES ? ALARM_BELL_HURRIED : ALARM_BELL;
        return count > 0 && (count - 1) % every == 0;
    }
}
