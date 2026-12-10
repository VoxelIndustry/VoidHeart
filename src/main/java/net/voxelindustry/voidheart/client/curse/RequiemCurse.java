package net.voxelindustry.voidheart.client.curse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * The player's hearts empty one by one, each with the blink of a blow, though nothing strikes them, until the row shows none at all. For a while it shows
 * nothing whatever happens to them, real blows included, then it fills again from the left as on waking from death. Only the health bar is touched, and
 * nothing is heard: their real health never changes for it.
 */
public final class RequiemCurse extends ClientCurse
{
    /** A heart lost every so many ticks. */
    public static final int HEART_EVERY = 30;
    /** When the hearts come back, and how quickly, a half heart a tick, as on respawning. */
    public static final int REFILL_AT   = 760;

    private float shown = -1;
    private float lastShown = -1;

    public RequiemCurse(long seed, int duration)
    {
        super(seed, duration);
    }

    /**
     * The health the bar shows at this age, for a player starting the curse with {@code start} and now holding {@code real}: the start less a heart a
     * step, then nothing, then refilling up to what they really hold. Never more than what they hold, so real blows show while it drains.
     */
    public static float shownHealth(int age, float start, float real)
    {
        if (age >= REFILL_AT)
            return Math.min(real, (age - REFILL_AT) * 1F);
        float drained = start - 2 * (age / HEART_EVERY);
        return Math.min(real, Math.max(0, drained));
    }

    @Override
    protected void tick(Minecraft minecraft, LocalPlayer player)
    {
        float real = player.getHealth();
        if (shown < 0)
            shown = Mth.ceil(real);
        lastShown = shownHealthNow(real);
    }

    private float shownHealthNow(float real)
    {
        return shownHealth(age, shown, real);
    }

    /**
     * Whether the bar shows less than the player holds, which is when the curse speaks for their health.
     */
    public boolean hiding()
    {
        var player = Minecraft.getInstance().player;
        return player != null && shown >= 0 && lastShown < player.getHealth();
    }

    @Override
    public float shownHealth(float real)
    {
        return shown < 0 ? real : shownHealthNow(real);
    }

    @Override
    public float shownAbsorption(float real)
    {
        return age >= REFILL_AT ? real : 0;
    }

    @Override
    public boolean blinksHealth()
    {
        return shown >= 0 && age < REFILL_AT;
    }
}
