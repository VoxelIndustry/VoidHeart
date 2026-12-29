package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.util.Mth;

/**
 * How a garden's bud stands at a moment of its twenty minutes: a knuckle of stem breaking the ground, a head swelling on it with its face to the soil, the
 * stem straightening as its time runs out, and in the last minute the face turned on whoever is near, its husk parting. Its posture is the only clock there
 * is. Pure, so what is struck and what is drawn agree.
 *
 * @param length how long its stem is, in blocks
 * @param bend   how far over the end of the stem is, in degrees from upright: half a turn has its face to the soil
 * @param radius half as wide as its head is, in pixels
 * @param sunk   how far its foot still is under the ground, in blocks
 * @param parted how far its husk has parted, from 0 to 1
 */
public record BudPosture(float length, float bend, float radius, float sunk, float parted)
{
    /** How long it takes from breaking the ground to opening, and how long before that it faces somebody, in ticks. */
    public static final int GROWS = 24000, FACES = 1200;
    /** By which share of its time its knuckle is out, its head has all its size, and its stem is as straight as it gets. */
    private static final float OUT = 0.1F, SWOLLEN = 0.5F, LIFTED = 0.95F;
    /** Its stem and its head at first and full grown. */
    private static final float SHORTEST = 1.5F, LONGEST = 4.7F, SMALLEST = 3.5F, LARGEST = 16;
    /** How far over its head hangs at first and once lifted, in degrees, and how far it goes either way to face somebody. */
    private static final float HANGS = 178, LIFTS = 75, FACES_UP = 60, FACES_DOWN = 140;
    /** How much of the stem bends, the end of it: the rest stands straight. */
    private static final float CROOK = 0.45F;
    /** How much longer its head is than half its width. */
    public static final float LONG = 2.5F;
    private static final int TURNS = 160;

    /** @param gaze how far up from level it has to look to face whoever it does in the end, in degrees */
    public static BudPosture at(float grown, float gaze)
    {
        float share = Math.clamp(grown / GROWS, 0, 1);
        float size = eased(share / SWOLLEN);
        float length = Mth.lerp(size, SHORTEST, LONGEST);
        float bend = Mth.lerp(eased((share - SWOLLEN) / (LIFTED - SWOLLEN)), HANGS, LIFTS);
        float facing = eased((grown - (GROWS - FACES)) / TURNS);
        bend = Mth.lerp(facing, bend, Math.clamp(90 - gaze, FACES_UP, FACES_DOWN));
        // Quick to break the ground, slower to come all the way out of it
        float under = 1 - Math.min(1, share / OUT);
        return new BudPosture(length, bend, Mth.lerp(size, SMALLEST, LARGEST), under * under * (top(length) + 0.15F),
                Math.clamp((grown - (GROWS - FACES) - TURNS) / (FACES - TURNS * 2F), 0, 1));
    }

    private static float eased(float share)
    {
        return Mth.smoothstep(Math.clamp(share, 0, 1));
    }

    /** How high the crook of a stem hung all the way over is. */
    private static float top(float length)
    {
        return length * (1 - CROOK) + length * CROOK / Mth.PI;
    }

    public BudPosture bent(float to)
    {
        return new BudPosture(length, to, radius, sunk, parted);
    }

    public GreatStem stem()
    {
        return new GreatStem(length * (1 - CROOK), length * CROOK, bend, sunk);
    }

    public float over(float along)
    {
        return stem().over(along);
    }

    public float out(float along)
    {
        return stem().out(along);
    }

    public float up(float along)
    {
        return stem().up(along);
    }

    /** How long its head is, in blocks. */
    public float head()
    {
        return radius * LONG / 16;
    }

    /** How far out ahead of its foot, and how high, the middle of its head is, in blocks. */
    public float headOut()
    {
        return out(1) + Mth.sin(over(1)) * head() / 2;
    }

    public float headUp()
    {
        return up(1) + Mth.cos(over(1)) * head() / 2;
    }

    /** How high what is struck as its head reaches from its lowest to its highest, in blocks. */
    public float headTall()
    {
        return Math.abs(Mth.cos(over(1))) * head() + Math.abs(Mth.sin(over(1))) * radius / 8;
    }

    /** How high the straight of its stem and the start of its crook stand over the ground, in blocks. */
    public float stemTall()
    {
        return Math.max(0.2F, up(1 - CROOK / 2));
    }

    // Its swelling

    /** Until which share of its time it swells how often, in ticks, and how long one swell takes. */
    private static final float[] UNTIL  = { 0.35F, 0.65F, 0.95F, 1.01F };
    private static final int[]   PACES  = { 110, 80, 56, 34 };
    private static final int     SWELLS = 26;

    /** How often it swells by now, in ticks. */
    public static int pace(float grown)
    {
        int at = 0;
        while (at < UNTIL.length - 1 && grown / GROWS >= UNTIL[at])
            at++;
        return PACES[at];
    }

    /** How far swollen it is, from 0 to 1, at a moment of its beat: a slow rise and a slower fall, then nothing until the next. */
    public static float swell(float grown, float beat)
    {
        float at = Mth.positiveModulo(beat, pace(grown)) / SWELLS;
        return at >= 1 ? 0 : Mth.sin(Mth.PI * (float) Math.pow(at, 0.7));
    }

    /** Every so many swells something rolls over under its husk. */
    private static final int ROLLS_EVERY = 4, ROLL = 30;

    /** How far round something under its husk has rolled, from 0 to 1, or below 0 while nothing does. */
    public static float rolling(float grown, float beat)
    {
        int every = pace(grown) * ROLLS_EVERY;
        float at = Mth.positiveModulo(beat, every) - pace(grown) * 2.4F;
        return at < 0 || at >= ROLL ? -1 : at / ROLL;
    }
}
