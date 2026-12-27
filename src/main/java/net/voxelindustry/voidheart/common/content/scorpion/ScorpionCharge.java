package net.voxelindustry.voidheart.common.content.scorpion;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * The one store that pays for everything a scorpion does and takes. A blow that catches it and both its riders is paid once, and as a creature's grace
 * would have it, a foe's next blows count for a while only by what they have over the hardest of them. Pure and unit tested.
 */
public final class ScorpionCharge
{
    private record Blow(long tick, float points) {}

    private final Map<Integer, Blow> blows = new HashMap<>();
    private int    charge;
    /** What is owed under a whole unit, so that a slow walk isn't free. */
    private double owed;

    public ScorpionCharge(int charge)
    {
        set(charge);
    }

    public int get()
    {
        return charge;
    }

    public void set(int charge)
    {
        this.charge = Math.clamp(charge, 0, CAPACITY);
    }

    public boolean empty()
    {
        return charge <= 0;
    }

    /** Takes in as much as it has room for, and says how much that was. */
    public int fill(long amount)
    {
        int taken = (int) Math.clamp(amount, 0, CAPACITY - charge);
        charge += taken;
        return taken;
    }

    /** Pays what it can of a cost; what it is short of is let go. */
    public void spend(double cost)
    {
        owed += Math.max(0, cost);
        int whole = (int) Math.min(owed, CAPACITY);
        owed -= Math.floor(owed);
        set(charge - whole);
    }

    public void went(double blocks, boolean climbing)
    {
        spend(blocks * (climbing ? CLIMB_COST : RUN_COST));
    }

    /** Pays a blow, and says how many of its points were new. One turned on the pincers costs no more than turning it does. */
    public float struck(long tick, int by, float points, boolean turned)
    {
        blows.values().removeIf(blow -> tick - blow.tick >= BLOW_GRACE);
        var last = blows.get(by);
        float fresh = last == null ? points : points - last.points;
        if (fresh <= 0)
            return 0;
        blows.put(by, new Blow(last == null ? tick : last.tick, points));
        double cost = (double) fresh * BLOW_COST;
        spend(turned ? Math.min(cost, PARRY_COST) : cost);
        return fresh;
    }

    public void fell(double blocks)
    {
        spend(Math.max(0, blocks - FREE_FALL) * FALL_COST);
    }
}
