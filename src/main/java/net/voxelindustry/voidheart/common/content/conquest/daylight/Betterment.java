package net.voxelindustry.voidheart.common.content.conquest.daylight;

import java.util.Arrays;
import java.util.Locale;

/** What Firstlight does for a thing it is set in, and how much of it that asks for. Pure and unit tested. */
public enum Betterment
{
    DRUM(4),
    PERCH(2),
    CORE(4),
    LENS(8, 24);

    private final int[] asks;

    Betterment(int... asks)
    {
        this.asks = asks;
    }

    public int steps()
    {
        return asks.length;
    }

    /** What its first so many steps ask in all. */
    public int upTo(int step)
    {
        return step == 0 ? 0 : asks[step - 1];
    }

    public int whole()
    {
        return asks[asks.length - 1];
    }

    public int reached(int held)
    {
        return (int) Arrays.stream(asks).filter(ask -> held >= ask).count();
    }

    /** What the step being paid for asks in all from nothing, or the last one's once every step is paid. */
    public int next(int held)
    {
        return Arrays.stream(asks).filter(ask -> held < ask).findFirst().orElse(whole());
    }

    /** What the steps it has paid for asked in all. */
    public int paid(int held)
    {
        return upTo(reached(held));
    }

    /** What is missing to its next step, none once every step is paid. */
    public int lacks(int held)
    {
        return Math.max(0, next(held) - held);
    }

    public int clamp(int held)
    {
        return Math.clamp(held, 0, whole());
    }

    public String key()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
