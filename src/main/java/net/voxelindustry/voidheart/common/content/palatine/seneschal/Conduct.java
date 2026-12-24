package net.voxelindustry.voidheart.common.content.palatine.seneschal;

/** How one player bears themselves while a rule is kept: whether they broke it, and when. Pure and unit tested. */
public final class Conduct
{
    /**
     * What a player does at a tick.
     *
     * @param far     how far from whoever holds court
     * @param kneels  whether they crouch
     * @param walks   whether they moved along the ground
     * @param strikes whether they swing their arm
     */
    public record Seen(double far, boolean kneels, boolean walks, boolean strikes)
    {
    }

    /** How long before and after the light passes one may bow or straighten up. */
    static final int AROUND = 4;
    /** How long in a stretch one may be out of step before it is noticed. */
    static final int NOTICED = 8;

    private final CourtRule rule;
    private final LightWave wave;
    /** How far out they stood when the light was last due, so that walking along with it is no way round it. */
    private int passed;
    private boolean bore;
    private int astray;
    private boolean broke;

    public Conduct(CourtRule rule, LightWave wave)
    {
        this.rule = rule;
        this.wave = wave;
    }

    public boolean broke()
    {
        return broke;
    }

    /** Whether the light passed them both ways and they kept the rule each time. */
    public boolean completed()
    {
        return !broke && passed > 1;
    }

    /** @return whether they broke the rule at this very tick */
    public boolean tick(int tick, Seen seen)
    {
        if (broke)
            return false;
        broke = switch (rule)
        {
            case KNEEL -> light(tick, seen);
            case MEASURE -> measure(tick, seen);
            case KNOCK -> tick >= CourtRule.RAISED && seen.strikes();
        };
        return broke;
    }

    private boolean light(int tick, Seen seen)
    {
        // Out first, then back
        boolean returning = passed == 1;
        if (passed > 1 || seen.far() > wave.reach())
            return false;
        int due = wave.passes(seen.far(), returning);
        if (tick < due - AROUND)
        {
            bore = false;
            return false;
        }
        bore |= seen.kneels() != returning;
        if (tick < due + AROUND)
            return false;
        passed++;
        boolean kept = bore;
        bore = false;
        return !kept;
    }

    private boolean measure(int tick, Seen seen)
    {
        if (CourtRule.into(tick) < CourtRule.LATE)
        {
            astray = 0;
            return false;
        }
        astray = seen.walks() == CourtRule.beats(tick) ? 0 : astray + 1;
        return astray >= NOTICED;
    }
}
