package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

/**
 * The sea-fret, a bank of pale fog rolling in off the sea of nothing over one dominion at a time, on a clock of its own read from the Weeping's key and the
 * game time. Time is cut into fifteen-minute spells per dominion, and in each a fret begins within the first five minutes, unless it would meet that
 * dominion's Weeping, so one comes ten to twenty minutes after the last. A fret forms {@link #SEA_BACK} blocks out over the sea, drifts inland in tongues
 * until it laps the escarpment, holds a while, then lifts from the escarpment back toward the sea, so the strand clears last.
 * <p>
 * The bank's top lies a few blocks over the land's own rise, so it fills hollows and ravines and leaves ridges and dunes standing out of it. Whoever's
 * eyes stand in it thick enough is hidden from the thrones' light ({@link #HIDES}); thin patches drift through it where the light still finds them.
 * Pure, so the server and every client agree on where it lies.
 */
public final class ShoresFret
{
    public static final int MINUTE = ShoresTide.MINUTE;

    /** One fret comes in each spell, beginning within its first {@link #START_SPREAD}. */
    public static final int SPELL        = 15 * MINUTE;
    public static final int START_SPREAD = 5 * MINUTE;

    /** How long it takes to form over the sea, and how far inland its front stands meanwhile: over the sea, out from the strand. */
    public static final int    FORM     = 20 * 20;
    public static final double FORM_AT  = -60;
    /** How far seaward of where it forms the bank reaches. */
    public static final double SEA_BACK = 40;
    /** How fast its front drifts inland, in blocks a tick, and how far inland it stops. */
    public static final double DRIFT    = 0.2;
    public static final double REACH    = ShoresTerrain.ESCARP_TOP + 12;
    /** How long it holds once it laps the escarpment, and how fast it lifts from there back toward the sea, in blocks a tick. */
    public static final int    HOLD     = 30 * 20;
    public static final double LIFT     = 0.4;
    /** How long a fret stopped by review takes to thin away. */
    public static final int    FADE     = 10 * 20;

    public static final int DRIFTING = (int) Math.ceil((REACH - FORM_AT) / DRIFT);
    public static final int LIFTS_AT = FORM + DRIFTING + HOLD;
    public static final int LENGTH   = LIFTS_AT + (int) Math.ceil((REACH - (FORM_AT - SEA_BACK)) / LIFT);

    /** How thick the fog must stand round someone's eyes for the thrones' light to lose them. */
    public static final float HIDES = 0.5F;

    /** How far over the land's own rise the bank's top lies, how far that wanders, and over how many blocks under it the bank thickens. */
    static final double THICK      = 10;
    static final double TOP_WANDER = 2;
    static final double TOP_EDGE   = 3;
    /** Over how many blocks inside its front and its lifting edge the bank thickens, and how far its tongues reach ahead of or behind the line. */
    static final double EDGE        = 12;
    static final double TONGUE      = 28;
    static final double TONGUE_FINE = 8;
    /** Where on the escarpment it has thinned away. */
    static final float THINS_FROM = ShoresTerrain.ESCARP_FOOT - 24;
    static final float THINS_TO   = ShoresTerrain.ESCARP_TOP;
    /** The thin patches drifting through it: how wide, how thick at their thinnest and how quickly they thicken, and how fast they drift inland. */
    static final float  PATCH       = 26;
    static final float  PATCH_LOW   = 0.2F;
    static final float  PATCH_GAIN  = 1.3F;
    static final double PATCH_DRIFT = DRIFT * 0.5;
    /** How far either side of a border two dominions' banks blend into each other. */
    static final double BLEND = 32;

    private static final long SALT = 0x5EAF_4E7L;

    private ShoresFret()
    {
    }

    /** When the fret of a spell comes and goes, as game times, end exclusive, or null where it would meet the Weeping and stays away. */
    public static long @Nullable [] fret(long key, int dominion, long spell)
    {
        long hash = mix(key ^ SALT ^ (dominion * 0x9E3779B97F4A7C15L) ^ (spell * 0xC2B2AE3D27D4EB4FL));
        long start = spell * SPELL + Math.floorMod(hash, (long) START_SPREAD);
        long end = start + LENGTH;
        for (long weep = Math.floorDiv(start, ShoresWeeping.SPELL); weep <= Math.floorDiv(end, ShoresWeeping.SPELL); weep++)
        {
            var rain = ShoresWeeping.rain(key, dominion, weep);
            if (rain[0] - ShoresWeeping.EASE < end && rain[1] + ShoresWeeping.EASE > start)
                return null;
        }
        return new long[] { start, end };
    }

    /** The fret of the clock's lying over a dominion at a time, or null for none. */
    public static long @Nullable [] current(long key, int dominion, long time)
    {
        var fret = fret(key, dominion, Math.floorDiv(time, SPELL));
        return fret != null && time >= fret[0] && time < fret[1] ? fret : null;
    }

    /**
     * The bank lying over a dominion at a time, or null for none. Review may have called one from {@code from} to {@code until}, its fade included, or
     * ended one there: within that window review's fret lies in place of the clock's, and a fret of the clock's that would overlap the window, or starts
     * as it ends, doesn't come at all, so a stopped fret stays stopped, even one calm hid as it was stopped. With {@code until} at or before {@code from}, the clock alone decides, held off until {@code calmUntil}.
     */
    public static @Nullable Bank bank(long key, int dominion, double time, long from, long until, long calmUntil)
    {
        boolean called = until > from;
        if (called && time >= from && time < until)
            return new Bank(time - from, salt(key, dominion, from), (float) Math.clamp((until - time) / FADE, 0, 1));
        if (time < calmUntil)
            return null;
        var fret = current(key, dominion, (long) Math.floor(time));
        if (fret == null || called && fret[0] <= until && fret[1] > from)
            return null;
        return new Bank(time - fret[0], salt(key, dominion, fret[0]), 1);
    }

    /** The window review sets to call a fret now, a share of the way through its course. */
    public static long[] call(long now, double share)
    {
        long from = now - Math.round(Math.clamp(share, 0, 1) * LENGTH);
        return new long[] { from, from + LENGTH + FADE };
    }

    /** The window review sets to stop the fret lying over a dominion now, thinning it from where it stands. */
    public static long[] stop(long key, int dominion, long now, long from, long until, long calmUntil)
    {
        var bank = bank(key, dominion, now, from, until, calmUntil);
        long start = bank == null ? now - 1 : now - (long) Math.floor(bank.elapsed());
        return new long[] { start, bank == null ? now : now + Math.round(FADE * bank.fade()) };
    }

    private static long salt(long key, int dominion, long start)
    {
        return mix(key ^ SALT * 31 ^ dominion * 0x632BE59BD9B4E019L ^ start);
    }

    /**
     * One fret's bank, {@code elapsed} ticks into its course, its tongues and patches drawn from {@code salt}, thinned by {@code fade} as review stops it.
     */
    public record Bank(double elapsed, long salt, float fade)
    {
        /** How far inland its front stands. */
        public double front()
        {
            return FORM_AT + Math.clamp(elapsed - FORM, 0, DRIFTING) * DRIFT;
        }

        /** How far inland the bank still lies as it lifts, or past the land while it has yet to. */
        public double lifted()
        {
            return elapsed < LIFTS_AT ? Double.MAX_VALUE : REACH - (elapsed - LIFTS_AT) * LIFT;
        }

        /** How thick the bank lies over a column, 0 to 1, before its top: where its front, lifting edge, seaward edge, the escarpment and patches leave it. */
        public float column(double x, double inland)
        {
            if (elapsed < 0 || elapsed >= LENGTH)
                return 0;
            double form = Math.clamp(elapsed / FORM, 0, 1);
            double ahead = (front() + tongue(x, salt) - inland) / EDGE;
            double behind = elapsed < LIFTS_AT ? 1 : (lifted() + tongue(x, salt + 7) - inland) / EDGE;
            double sea = (inland - (FORM_AT - SEA_BACK)) / EDGE;
            double share = form * Math.clamp(ahead, 0, 1) * Math.clamp(behind, 0, 1) * Math.clamp(sea, 0, 1);
            if (share <= 0)
                return 0;
            share *= 1 - ShoresNoise.ramp(THINS_FROM, THINS_TO, (float) inland);
            float patch = ShoresNoise.smooth((float) (x / PATCH), (float) ((inland - elapsed * PATCH_DRIFT) / PATCH), salt + 2);
            share *= Math.clamp(PATCH_LOW + PATCH_GAIN * patch, 0, 1);
            return (float) share * fade;
        }

        /** The height of the bank's top over a column. */
        public double top(double x, double inland)
        {
            return ShoresTerrain.baseline((float) inland) + THICK
                   + (ShoresNoise.smooth((float) (x / 20), (float) (inland / 20), salt + 3) - 0.5) * 2 * TOP_WANDER;
        }

        /** How thick the bank lies at a point, its top thinning over the blocks under it. */
        public float at(double x, double y, double inland)
        {
            float column = column(x, inland);
            return column <= 0 ? 0 : column * (float) Math.clamp((top(x, inland) - y) / TOP_EDGE, 0, 1);
        }
    }

    private static double tongue(double x, long salt)
    {
        return (ShoresNoise.smooth((float) (x / 44), salt) - 0.5) * 2 * TONGUE + (ShoresNoise.smooth((float) (x / 13), salt + 1) - 0.5) * 2 * TONGUE_FINE;
    }

    /**
     * Every dominion's bank at one time, read once and asked of many points, each dominion's blending into its neighbour's over {@link #BLEND} either
     * side of their border so no wall of fog stands on it.
     */
    public static final class Field
    {
        private final @Nullable Bank[] banks;

        public Field(@Nullable Bank[] banks)
        {
            this.banks = banks;
        }

        /** Whether any dominion has a bank lying over it. */
        public boolean any()
        {
            for (var bank : banks)
                if (bank != null)
                    return true;
            return false;
        }

        public @Nullable Bank bank(int dominion)
        {
            return dominion < 0 || dominion >= banks.length ? null : banks[dominion];
        }

        /** How thick the fog lies over a column, 0 to 1, before its top. */
        public float column(double x, double z)
        {
            return blend(x, (bank, inland) -> bank.column(x, inland), -z);
        }

        /** How thick the fog lies at a point. */
        public float at(double x, double y, double z)
        {
            return blend(x, (bank, inland) -> bank.at(x, y, inland), -z);
        }

        /** The height of the fog's top over a column, from whichever bank lies thicker there, or NaN where none lies. */
        public double top(double x, double z)
        {
            int dominion = ShoresTerrain.dominionNear((int) Math.floor(x));
            var own = bank(dominion);
            if (own != null && own.column(x, -z) > 0)
                return own.top(x, -z);
            var other = bank(neighbour(x, dominion));
            return other != null ? other.top(x, -z) : own != null ? own.top(x, -z) : Double.NaN;
        }

        /** Whether the fog lies thick enough at someone's eyes to hide them from the thrones' light. */
        public boolean hides(double x, double eyeY, double z)
        {
            return at(x, eyeY, z) >= HIDES;
        }

        private float blend(double x, Shape shape, double inland)
        {
            int dominion = ShoresTerrain.dominionNear((int) Math.floor(x));
            var own = bank(dominion);
            double west = VoidShores.dominionWest(dominion);
            double fromEdge = Math.min(x - west, west + VoidShores.DOMINION_WIDTH - x);
            float mine = own == null ? 0 : shape.at(own, inland);
            int next = neighbour(x, dominion);
            if (fromEdge >= BLEND || next < 0 || next >= banks.length)
                return mine;
            var other = bank(next);
            float theirs = other == null ? 0 : shape.at(other, inland);
            double weight = 0.5 * (1 - Math.max(0, fromEdge) / BLEND);
            return (float) (mine * (1 - weight) + theirs * weight);
        }

        private static int neighbour(double x, int dominion)
        {
            double west = VoidShores.dominionWest(dominion);
            return x - west < VoidShores.DOMINION_WIDTH / 2.0 ? dominion - 1 : dominion + 1;
        }

        private interface Shape
        {
            float at(Bank bank, double inland);
        }
    }

    private static long mix(long value)
    {
        value = (value ^ (value >>> 33)) * 0xFF51AFD7ED558CCDL;
        value = (value ^ (value >>> 33)) * 0xC4CEB9FE1A85EC53L;
        return value ^ (value >>> 33);
    }
}
