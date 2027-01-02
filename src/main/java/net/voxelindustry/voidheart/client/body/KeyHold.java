package net.voxelindustry.voidheart.client.body;

/** Tells a key tapped from one held down, a tick at a time. */
public final class KeyHold
{
    public static final int HELD_AFTER = 5;

    public enum Press
    {
        NONE, TAPPED, HELD
    }

    private int     down;
    private boolean spent;

    /** {@code pressed} is whether the key went down since the last tick, however briefly. */
    public Press tick(boolean pressed, boolean isDown)
    {
        if (!isDown)
        {
            boolean tapped = !spent && (pressed || down > 0);
            down = 0;
            spent = false;
            return tapped ? Press.TAPPED : Press.NONE;
        }
        down++;
        if (spent || down < HELD_AFTER)
            return Press.NONE;
        spent = true;
        return Press.HELD;
    }

    /** Forgets a press, as when something else took the key, which does nothing more until it is let go. */
    public void forget()
    {
        down = 0;
        spent = true;
    }
}
