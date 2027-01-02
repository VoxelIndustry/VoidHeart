package net.voxelindustry.voidheart.common.content.conquest.haul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight.Stage;

/**
 * How far along the haul of one world is: the Contravoid kept for it, whether it was called, and then the seconds its chains have pulled. Nothing calls one
 * back, though it stands still while its portal's ring is broken. Pure and unit tested.
 */
public final class Haul
{
    public static final int NOT_BEGUN = -1;

    public static final Codec<Haul> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("held", 0).forGetter(Haul::held),
            Codec.BOOL.optionalFieldOf("called", false).forGetter(Haul::called),
            Codec.INT.optionalFieldOf("pulled", NOT_BEGUN).forGetter(Haul::pulled),
            Codec.BOOL.optionalFieldOf("snagged", false).forGetter(haul -> haul.snagged),
            Codec.BOOL.optionalFieldOf("given", false).forGetter(Haul::given)
    ).apply(instance, Haul::new));

    private int     held;
    private boolean called;
    private int     pulled;
    private boolean snagged;
    private boolean given;
    /** Whether the hold has no room for what its land pays first. */
    private boolean stuck;

    public Haul()
    {
        this(0, false, NOT_BEGUN, false, false);
    }

    private Haul(int held, boolean called, int pulled, boolean snagged, boolean given)
    {
        this.held = held;
        this.called = called;
        this.pulled = pulled;
        this.snagged = snagged;
        this.given = given;
    }

    public int held()
    {
        return held;
    }

    public int space(int asks)
    {
        return called ? 0 : Math.max(0, asks - held);
    }

    public int take(int amount, int asks)
    {
        int taken = Math.clamp(amount, 0, space(asks));
        held += taken;
        return taken;
    }

    public boolean called()
    {
        return called;
    }

    /** @return whether that called it, which takes all it asks and is done once */
    public boolean call(int asks)
    {
        if (called || held < asks)
            return false;
        called = true;
        return true;
    }

    public void stick(boolean stuck)
    {
        this.stuck = stuck;
    }

    /** @param won whether the world is taken whole, without which it may be fed but not called */
    public HaulSight sight(int asks, boolean won)
    {
        var stage = pulled >= HaulBalance.SECONDS ? Stage.GONE : begun() ? snagged ? Stage.SNAGGED : Stage.PULLS
                : called ? stuck ? Stage.FULL : Stage.PAYS : won && held >= asks ? Stage.READY : Stage.ASKS;
        return new HaulSight(held, asks, stage, pulled);
    }

    public boolean begun()
    {
        return pulled != NOT_BEGUN;
    }

    public void begin()
    {
        if (called && !begun())
            pulled = 0;
    }

    /** Seconds the chains have pulled, past {@link HaulBalance#SECONDS} once the world is gone, or {@link #NOT_BEGUN}. */
    public int pulled()
    {
        return pulled;
    }

    /** Has its chains hold what they have and pull no more, or pull again. */
    public void snag(boolean snagged)
    {
        this.snagged = snagged;
    }

    public void step()
    {
        if (begun() && (!snagged || pulled >= HaulBalance.SECONDS))
            pulled++;
    }

    /** Whether the world has given in and nobody was handed what it leaves yet. */
    public boolean owes()
    {
        return pulled >= HaulBalance.SECONDS && !given;
    }

    public void give()
    {
        given = true;
    }

    public boolean given()
    {
        return given;
    }

    public boolean over()
    {
        return pulled >= HaulBalance.SECONDS + HaulBalance.AFTER_SECONDS;
    }

    /** Brings it on to a second it has come to, for review. */
    public void skipTo(int second)
    {
        if (begun())
            pulled = Math.max(pulled, second);
    }
}
