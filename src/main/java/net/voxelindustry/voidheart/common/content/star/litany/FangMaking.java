package net.voxelindustry.voidheart.common.content.star.litany;

import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarTrait;

/**
 * What a star makes of one cast of Stellar Fangs: how many, how heavy and how they fly, by its traits and sins as they stand when they are cast. Pure, so it
 * is unit tested. All its numbers are guesses to tune from play.
 *
 * @param fangs       how many rise
 * @param damage      what a strike deals, before the scale every staff's cast has
 * @param burnSeconds how long a strike burns
 * @param slowTicks   how long a strike slows, 0 for not at all
 * @param bleeds      whether a strike leaves a wound open
 * @param mends       health its caster gets back for each kill
 * @param riseEvery   ticks from one fang rising to the next
 * @param lifeTicks   how long a fang hunts once it has left
 * @param draws       brilliance the cast draws
 * @param givesBack   brilliance the star gets back for each kill, never more in all than the cast drew
 * @param pride       how much harder they strike for a caster long unhurt, over 1. Any at all, and a blow breaks those still hanging
 * @param wrath       how much harder they strike for a caster near death, over 1
 */
public record FangMaking(int fangs, float damage, float burnSeconds, int slowTicks, boolean bleeds, float mends, int riseEvery, int lifeTicks,
                         double draws, double givesBack, float pride, float wrath)
{
    public static final int   FANGS         = 7;
    /** Fewer from a dense star and more from a swollen one, each cast as strong in all: 42. */
    public static final int   DENSE_FANGS   = 4;
    public static final int   SWOLLEN_FANGS = 12;
    public static final float DAMAGE        = 2;
    public static final int   STRIKES       = 4;
    public static final int   RADIANT_TICKS = 80;

    static final float BURN_SECONDS = 4;
    static final float HOT_BURNS    = 8;
    static final int   COLD_SLOWS   = 60;
    static final float SERENE_MENDS = 2;
    static final int   RISE_EVERY   = 2;
    static final int   LIFE_TICKS   = 100;
    /** A fortieth of what a small star holds. */
    static final double DRAWS       = 25;

    // By each step of a sin
    static final float[]  PRIDE            = { 0.15F, 0.3F, 0.45F };
    static final float[]  WRATH            = { 0.2F, 0.4F, 0.6F };
    static final double[] GLUTTONY_DRAWS   = { 1.25, 1.5, 1.75 };
    static final double[] GLUTTONY_RETURNS = { 0.2, 0.3, 0.4 };
    static final double[] SLOTH_LIVES      = { 1.25, 1.5, 2 };
    static final int[]    SLOTH_RISES      = { 3, 4, 5 };
    /** How long a caster goes unhurt before Pride gives all it has. */
    static final int      PRIDE_TICKS      = 60 * 20;

    public static FangMaking of(Star star)
    {
        int heat = star.way(StarTrait.HEAT), weight = star.way(StarTrait.WEIGHT), voice = star.way(StarTrait.VOICE);
        int pride = star.step(Sin.PRIDE), wrath = star.step(Sin.WRATH), gluttony = star.step(Sin.GLUTTONY), sloth = star.step(Sin.SLOTH);
        int fangs = weight > 0 ? DENSE_FANGS : weight < 0 ? SWOLLEN_FANGS : FANGS;
        double draws = DRAWS * (gluttony == 0 ? 1 : GLUTTONY_DRAWS[gluttony - 1]);
        return new FangMaking(fangs, DAMAGE * FANGS / fangs, heat > 0 ? HOT_BURNS : BURN_SECONDS, heat < 0 ? COLD_SLOWS : 0, voice > 0, voice < 0 ? SERENE_MENDS : 0,
                sloth == 0 ? RISE_EVERY : SLOTH_RISES[sloth - 1], (int) Math.round(LIFE_TICKS * (sloth == 0 ? 1 : SLOTH_LIVES[sloth - 1])),
                draws, gluttony == 0 ? 0 : draws * GLUTTONY_RETURNS[gluttony - 1], pride == 0 ? 0 : PRIDE[pride - 1], wrath == 0 ? 0 : WRATH[wrath - 1]);
    }

    /**
     * What a strike deals as its caster stands now.
     *
     * @param health      their health as a share of the whole
     * @param unhurtTicks how long since they were last hurt
     */
    public float damageFor(double health, long unhurtTicks)
    {
        return damage * harder(pride, wrath, health, unhurtTicks);
    }

    /** How many times as hard a cast strikes for what its star's sins give its caster as they stand. */
    static float harder(float pride, float wrath, double health, long unhurtTicks)
    {
        double unhurt = Math.clamp((double) unhurtTicks / PRIDE_TICKS, 0, 1);
        return (float) (1 + pride * unhurt + wrath * (1 - Math.clamp(health, 0, 1)));
    }
}
