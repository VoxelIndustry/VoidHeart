package net.voxelindustry.voidheart.common.content.star.litany;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarTrait;

/**
 * What a star makes of one Furious Sun Mouth: how long it takes to open and stays open, how wide its beam is and what it does, by its traits and sins as they
 * stand when it is cast. Pure, so it is unit tested. All its numbers are guesses to tune from play.
 *
 * @param opensFor    ticks it takes to open
 * @param pours       ticks its beam pours
 * @param radius      half the beam's width, in blocks
 * @param damage      what the beam deals each time it burns, before the scale every staff's cast has
 * @param burnSeconds how long what it strikes burns
 * @param slowTicks   how long what it strikes is slowed, 0 for not at all
 * @param bleeds      whether it leaves a wound open
 * @param mends       health its caster gets back for each kill
 * @param draws       brilliance the cast draws
 * @param givesBack   brilliance the star gets back for each kill, never more in all than the cast drew
 * @param pride       how much harder it burns for a caster long unhurt, over 1. Any at all, and a blow shuts it
 * @param wrath       how much harder it burns for a caster near death, over 1
 */
public record MouthMaking(int opensFor, int pours, double radius, float damage, float burnSeconds, int slowTicks, boolean bleeds, float mends,
                          double draws, double givesBack, float pride, float wrath)
{
    /** No shorter than a creature's hurt cooldown. */
    public static final int    BURNS_EVERY   = 10;
    public static final double REACH         = 48;
    public static final int    RADIANT_TICKS = 80;
    /** How far it turns in a tick, in radians: as it opens, and pouring, half as fast as the Dragoon's Beam. */
    public static final double OPENING_TURN  = Math.toRadians(5);
    public static final double TURN          = Math.toRadians(1.25);
    /** How fast its caster still walks, against their usual pace. */
    public static final float  CREEP         = 0.25F;
    /** How far past the beam's edge the faces round where it lands are lit. */
    public static final double LIGHTS        = 2.25;

    static final int    OPENS          = 40;
    static final int    POURS          = 120;
    static final float  DAMAGE         = 15;
    static final double RADIUS         = 0.5;
    static final double DENSE_RADIUS   = 0.25;
    static final float  DENSE_DAMAGE   = 18;
    static final double SWOLLEN_RADIUS = 1;
    static final float  SWOLLEN_DAMAGE = 13;
    /** A sixth of what a small star holds. */
    static final double DRAWS          = 1_000 / 6D;

    static final double[] SLOTH_OPENS = { 1.25, 1.5, 1.75 };

    public static MouthMaking of(Star star)
    {
        int heat = star.way(StarTrait.HEAT), weight = star.way(StarTrait.WEIGHT), voice = star.way(StarTrait.VOICE);
        int pride = star.step(Sin.PRIDE), wrath = star.step(Sin.WRATH), gluttony = star.step(Sin.GLUTTONY), sloth = star.step(Sin.SLOTH);
        double draws = DRAWS * (gluttony == 0 ? 1 : FangMaking.GLUTTONY_DRAWS[gluttony - 1]);
        return new MouthMaking((int) Math.round(OPENS * (sloth == 0 ? 1 : SLOTH_OPENS[sloth - 1])),
                (int) Math.round(POURS * (sloth == 0 ? 1 : FangMaking.SLOTH_LIVES[sloth - 1])),
                weight > 0 ? DENSE_RADIUS : weight < 0 ? SWOLLEN_RADIUS : RADIUS, weight > 0 ? DENSE_DAMAGE : weight < 0 ? SWOLLEN_DAMAGE : DAMAGE,
                heat > 0 ? FangMaking.HOT_BURNS : FangMaking.BURN_SECONDS, heat < 0 ? FangMaking.COLD_SLOWS : 0, voice > 0, voice < 0 ? FangMaking.SERENE_MENDS : 0,
                draws, gluttony == 0 ? 0 : draws * FangMaking.GLUTTONY_RETURNS[gluttony - 1],
                pride == 0 ? 0 : FangMaking.PRIDE[pride - 1], wrath == 0 ? 0 : FangMaking.WRATH[wrath - 1]);
    }

    /**
     * What the beam deals as its caster stands now.
     *
     * @param health      their health as a share of the whole
     * @param unhurtTicks how long since they were last hurt
     */
    public float damageFor(double health, long unhurtTicks)
    {
        return damage * FangMaking.harder(pride, wrath, health, unhurtTicks);
    }

    /** One heading turned toward another by at most that many radians, as fast however far apart they are. */
    public static Vec3 turned(Vec3 from, Vec3 to, double most)
    {
        double apart = Math.acos(Math.clamp(from.dot(to), -1, 1));
        if (apart <= most)
            return to;
        // Straight behind, any way round is as short: level, or for one pointing straight up or down over to any side
        if (Math.PI - apart < 0.01)
        {
            var side = Math.abs(from.y) > 0.99 ? new Vec3(1, 0, 0).subtract(from.scale(from.x)) : new Vec3(0, 1, 0).cross(from);
            return from.scale(Math.cos(most)).add(side.normalize().scale(Math.sin(most))).normalize();
        }
        return from.scale(Math.sin(apart - most)).add(to.scale(Math.sin(most))).normalize();
    }
}
