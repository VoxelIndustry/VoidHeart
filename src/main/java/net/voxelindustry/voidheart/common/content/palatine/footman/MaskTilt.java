package net.voxelindustry.voidheart.common.content.palatine.footman;

/**
 * How a Footman's mask cocks itself at somebody, holds there too long and springs back, swinging past straight and back again in ever shorter bounces. The
 * whole of it is drawn from one number, which the server sends, so that no two of a rank move alike and every client sees the same. Pure and unit tested.
 */
public final class MaskTilt
{
    public enum Kind
    {
        /** Seeing whoever it is about to come for. */
        LOOK,
        /** Looking at somebody far off, whom it lets be. */
        GLANCE,
        /** Raising its glaive: the mask is let go as the blade comes down. */
        BLOW,
        /** Knocked aside by a blow, and springing back at once. */
        LOOSE;

        private static final Kind[] ALL = values();
    }

    /** From one turn of a swing to the next, in ticks, how much of a swing the next one keeps, and how many turns there are before it hangs straight. */
    static final int   SWING   = 4;
    static final float KEEPS   = 0.62F;
    static final int   BOUNCES = 5;
    /** It passes straight half way through a swing, and there it stops. */
    static final int   SETTLES = SWING * BOUNCES + SWING / 2;
    /** How long a blow's mask is held before it is let go, a beat ahead of the blade. */
    static final int   BLOW_GOES = FootmanBalance.LAND_TICKS - 2;

    /**
     * One cock of the mask.
     *
     * @param side the way it tilts, -1 or 1
     * @param roll how far, in degrees
     * @param delay how long before it starts, how long it takes over it, and how long it then holds, in ticks
     */
    public record Cock(Kind kind, int side, float roll, int delay, int rise, int hold)
    {
        /** When it is let go. */
        public int goes()
        {
            return delay + rise + hold;
        }

        /** When it hangs straight again. */
        public int settled()
        {
            return goes() + SETTLES;
        }

        /** How far over it is at an age, 1 wholly, 0 straight and below 0 swung past it. */
        public float amount(float age)
        {
            if (age <= delay)
                return 0;
            if (age < delay + rise)
            {
                float t = (age - delay) / rise;
                return t * t * (3 - 2 * t);
            }
            float swung = age - goes();
            if (swung <= 0)
                return 1;
            if (swung >= SETTLES)
                return 0;
            return (float) (Math.cos(Math.PI * swung / SWING) * Math.pow(KEEPS, swung / SWING));
        }

        /** How far it is rolled at an age, in degrees. */
        public float rolled(float age)
        {
            return side * roll * amount(age);
        }

        /** Which bounce it turns back from on a tick, 1 the widest to {@link #BOUNCES}, or 0 for none. */
        public int bounce(int age)
        {
            int swung = age - goes();
            return swung > 0 && swung % SWING == 0 && swung / SWING <= BOUNCES ? swung / SWING : 0;
        }
    }

    private MaskTilt()
    {
    }

    /** The number a cock of a kind is drawn from, given any at random; never 0, which stands for none. */
    public static int seed(Kind kind, int random)
    {
        return (random & 0x0FFFFFFF) << 3 | 4 | kind.ordinal();
    }

    public static Cock of(int seed)
    {
        var kind = Kind.ALL[seed & 3];
        int bits = mix(seed >>> 3);
        int side = (bits & 1) == 0 ? -1 : 1;
        float over = (bits >>> 1 & 63) / 63F;
        int late = bits >>> 7 & 31, held = bits >>> 12 & 31;
        return switch (kind)
        {
            case LOOK -> new Cock(kind, side, 42 + 30 * over, late * 14 / 31, 7, 18 + held * 16 / 31);
            case GLANCE -> new Cock(kind, side, 30 + 35 * over, 0, 11, 30 + held);
            case BLOW -> new Cock(kind, side, 24 + 14 * over, 0, 4, BLOW_GOES - 4);
            case LOOSE -> new Cock(kind, side, 35 + 20 * over, 0, 2, 0);
        };
    }

    private static int mix(int bits)
    {
        bits *= 0x9E3779B1;
        bits ^= bits >>> 15;
        bits *= 0x85EBCA6B;
        return bits ^ bits >>> 13;
    }
}
