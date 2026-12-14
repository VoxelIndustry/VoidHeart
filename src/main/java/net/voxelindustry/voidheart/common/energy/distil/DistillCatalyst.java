package net.voxelindustry.voidheart.common.energy.distil;

import org.jspecify.annotations.Nullable;

/**
 * Ruled: what a Pit Head burns to cut every band's void energy per unit for a while, the bigger the saving the longer it lasts. Their own cost isn't
 * counted, so the best stops at a 40% saving, which still leaves every band at least 1.2 times its rung's return. Pure; the items are matched by name.
 */
public enum DistillCatalyst
{
    SALT(0.10, 5),
    QUICKSILVER(0.20, 15),
    BLACK_BLOOD(0.30, 40),
    FRACTAL_SEED(0.40, 120);

    private final double saving;
    private final int    minutes;

    DistillCatalyst(double saving, int minutes)
    {
        this.saving = saving;
        this.minutes = minutes;
    }

    /**
     * Share of the void energy per unit it saves.
     */
    public double saving()
    {
        return saving;
    }

    /**
     * Multiplies every band's void energy per unit while it works.
     */
    public double costFactor()
    {
        return 1 - saving;
    }

    /**
     * Ticks it works, counted only while the pit draws.
     */
    public int ticks()
    {
        return minutes * 60 * 20;
    }

    /**
     * @param catalyst the one working, or null for none
     */
    public static double costFactorOf(@Nullable DistillCatalyst catalyst)
    {
        return catalyst == null ? 1 : catalyst.costFactor();
    }
}
