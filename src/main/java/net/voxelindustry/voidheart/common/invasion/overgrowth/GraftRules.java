package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;

import java.util.List;

/** What a Monstrance's stem takes a Barren graft of, how long that takes and what is sent at it meanwhile. Pure. */
public final class GraftRules
{
    /** How long a graft has to be held before it has taken, and how long it then stays on with nothing done to the flower, in ticks. */
    public static final int   TAKES = 3600, STAYS = 1200;
    /** How often more creatures are roused for it, the first time as it is made. */
    static final int          WAVES_EVERY = 1200;
    /** The founder's genes a scion has to show. */
    static final List<Locus>  SHOWS = List.of(Locus.HABIT, Locus.SPREAD, Locus.FEED);

    static final float HEALTH = 100;
    /** How much of a creature's blow it takes: they were made to fell people, and there are many of them. */
    static final float TAKES_OF_A_BLOW = 0.4F;
    /** How long after a blow it starts to mend, and how often it mends one health, in ticks. */
    static final int   MENDS_AFTER = 100, MENDS_EVERY = 40;

    /** How far a way in has to lead from it to count, in blocks. */
    static final int   OPEN_AT = 12;

    private GraftRules()
    {
    }

    /** Which of the founder's genes a scion doesn't show, none for one that takes. */
    static List<Locus> wrong(Genome founder, Genome scion)
    {
        return SHOWS.stream().filter(locus -> founder.expressed(locus) != scion.expressed(locus)).toList();
    }

    /** How far one held so long has taken, from 0 to 1. */
    static float share(int held)
    {
        return Math.clamp((float) held / TAKES, 0, 1);
    }

    /** Whether more creatures are roused as it is held one tick longer. */
    static boolean rouses(int held)
    {
        return held < TAKES && held % WAVES_EVERY == 0;
    }

    /** How many are at a time. */
    static int wave(OvergrowthStage stage)
    {
        return 2 + stage.ordinal();
    }
}
