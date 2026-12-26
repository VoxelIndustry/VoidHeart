package net.voxelindustry.voidheart.common.content.armor;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * What the ablative plating has let through over the last {@value ArmorBalance#PLATING_WINDOW} ticks. It lets its wearer lose only
 * {@value ArmorBalance#PLATING_THRESHOLD} health over any such stretch, so many small blows are held as one heavy one is.
 */
public final class PlatingWindow
{
    private record Loss(long at, float health)
    {
    }

    private final Deque<Loss> losses = new ArrayDeque<>();

    /**
     * How much health it may still let through at this time.
     */
    public float room(long now)
    {
        // A time later than now is from another level's clock, or from before it was set back
        losses.removeIf(loss -> now - loss.at() >= ArmorBalance.PLATING_WINDOW || loss.at() > now);
        float lost = 0;
        for (var loss : losses)
            lost += loss.health();
        return Math.max(0, ArmorBalance.PLATING_THRESHOLD - lost);
    }

    public void lose(long now, float health)
    {
        if (health > 0)
            losses.addLast(new Loss(now, health));
    }
}
