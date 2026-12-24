package net.voxelindustry.voidheart.common.content.palatine.forge;

import org.jspecify.annotations.Nullable;

/**
 * The forge master's four weapons, and what has become of each: whole, improved at his anvil with nobody to stop him, or broken on it. Kept in one number, two
 * bits a weapon. Pure and unit tested.
 */
public record Arsenal(int packed)
{
    public enum Weapon
    {
        NEEDLE, SCYTHE, PIKE, REPEATER
    }

    public enum State
    {
        WHOLE, WARP, BROKEN
    }

    public static final Arsenal FULL = new Arsenal(0);
    private static final Weapon[] WEAPONS = Weapon.values();
    private static final State[]  STATES  = State.values();

    public State state(Weapon weapon)
    {
        return STATES[Math.min(packed >> weapon.ordinal() * 2 & 3, 2)];
    }

    public Arsenal with(Weapon weapon, State state)
    {
        int at = weapon.ordinal() * 2;
        return new Arsenal(packed & ~(3 << at) | state.ordinal() << at);
    }

    /** What a weapon left to be tempered becomes: broken stays broken. */
    public Arsenal tempered(Weapon weapon)
    {
        return state(weapon) == State.BROKEN ? this : with(weapon, State.WARP);
    }

    /** How many aren't broken. */
    public int left()
    {
        int left = 0;
        for (var weapon : WEAPONS)
            left += state(weapon) == State.BROKEN ? 0 : 1;
        return left;
    }

    /** The one he takes up next, or null with all of them broken. */
    public @Nullable Weapon next()
    {
        for (var weapon : WEAPONS)
        {
            if (state(weapon) != State.BROKEN)
                return weapon;
        }
        return null;
    }

    /** The least share of his health a blow may leave him now. */
    public float floor()
    {
        return ForgeBalance.FLOORS[left()];
    }
}
