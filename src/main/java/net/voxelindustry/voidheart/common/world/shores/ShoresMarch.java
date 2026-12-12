package net.voxelindustry.voidheart.common.world.shores;

/**
 * How a muster's wave marches: it forms in two files on the road just inside the drill yard's south edge, marches down the road, through the gatehouse and
 * on toward where someone was seen, its head stepping on only while its ranks keep up; where the road comes nearest the sighting it breaks up, each Taken
 * to its own place on a ring round it, and hunts there. Called by a herald to someone inside the camp, it marches down the road only as far as the depth
 * nearest them. It keeps clear of the tide of nothing throughout. Depths are counted inland, as the coast's plans
 * count them. Pure, so it can be tested without a world.
 */
public final class ShoresMarch
{
    /** Two files a block either side of the road's middle, two blocks between ranks. */
    public static final int FILES     = 2;
    static final int        FILE_U    = 1;
    public static final int RANK_GAP  = 2;
    /** How far past the top of the flight onto the drill yard the column's head forms. */
    static final int        FORM_IN   = 2;
    /** How far seaward the column's head steps each tick it may: about a walk. */
    public static final double STEP      = 0.11;
    /** How far a rank may fall behind its place before the column waits for it. */
    public static final double STRAGGLE  = 3;
    /** How far outside the gatehouse the column may stop, so it always comes out of the gate. */
    static final int        OUT_OF_GATE = 10;
    /** How far inside the gatehouse a column marching to someone inside the camp may stop, clear of the gate's passage. */
    static final int        IN_GATE   = 6;
    /** How far the army keeps from the tide's line while the tide is in. */
    public static final int KEEP_CLEAR = 3;
    /** The ring the wave spreads to round a sighting: its nearest and how much further out every third Taken stands. */
    static final double     SPREAD_NEAR = 3, SPREAD_STEP = 2.5;
    /** How far beyond a camp's walls a sighting still counts as at the camp, which its own army answers. */
    static final int        AT_CAMP   = 4;

    private ShoresMarch()
    {
    }

    /** Where a wave's column forms its head, a depth inland on the drill yard just past the flight that climbs onto it. */
    public static int formingHead(ShoresMuster muster)
    {
        var yard = muster.terraces().getLast();
        int inland = yard.south();
        while (inland < yard.north() && muster.floorAt(inland) != yard.level())
            inland++;
        return inland + FORM_IN;
    }

    public static int rank(int member)
    {
        return member / FILES;
    }

    /** Which side of the road's middle a member marches on, -1 west or 1 east. */
    public static int side(int member)
    {
        return member % FILES == 0 ? -1 : 1;
    }

    /** How far inland a member's place in the column lies with the head at a depth. */
    public static double placeInland(int member, double head)
    {
        return head + rank(member) * RANK_GAP;
    }

    /** A member's place in the column with the head at a depth, in world coordinates: x, feet y and z, on the road's floor. */
    public static double[] place(ShoresMuster muster, int member, double head)
    {
        double z = -placeInland(member, head);
        int floor = muster.floorAt(-(int) Math.floor(z));
        return new double[] { muster.axis() + side(member) * FILE_U + 0.5, floor, z };
    }

    /** A depth inland moved out of the tide: as it is if the tide is out, otherwise at least {@link #KEEP_CLEAR} inland of the tide's line. */
    public static double clearOfTide(double inland, double line)
    {
        return line <= 0 ? inland : Math.max(inland, line + KEEP_CLEAR);
    }

    /** Whether a depth inland lies too near the tide's line, or in it, with the tide this far in. */
    public static boolean nearTide(double inland, double line)
    {
        return line > 0 && inland < line + KEEP_CLEAR - 1;
    }

    /**
     * Where the column's head stops marching: on the road at the depth nearest the sighting, outside the gatehouse and no further seaward than the road's
     * end, nor into the tide.
     */
    public static double headStop(double sightingInland, double line)
    {
        double stop = Math.clamp(sightingInland, ShoresMuster.ROAD_START, ShoresMuster.CAMP_START - OUT_OF_GATE);
        return clearOfTide(stop, line);
    }

    /**
     * Where the column's head stops for a sighting at a place: outside the camp as {@link #headStop(double, double)} says, or inside it, where only a
     * herald's call sends a wave, on the road at the depth nearest the sighting between the gatehouse and where the column forms.
     */
    public static double headStop(ShoresMuster muster, double x, double sightingInland, double line)
    {
        if (!inCamp(muster, x, sightingInland))
            return headStop(sightingInland, line);
        return Math.clamp(sightingInland, ShoresMuster.CAMP_START + IN_GATE, formingHead(muster));
    }

    /** Whether a place lies inside a camp's walls. */
    public static boolean inCamp(ShoresMuster muster, double x, double inland)
    {
        return inCamp(muster.axis(), x, inland);
    }

    public static boolean inCamp(int axis, double x, double inland)
    {
        return inland >= ShoresMuster.CAMP_START && inland < ShoresMuster.CAMP_END && Math.abs(x - axis) <= ShoresMuster.CAMP_HALF;
    }

    /** The head's next depth: a step toward its stop, or where it is while a rank lags more than {@link #STRAGGLE} behind its place. */
    public static double advance(double head, double stop, double lag)
    {
        if (lag > STRAGGLE)
            return head;
        return head > stop ? Math.max(stop, head - STEP) : Math.min(stop, head + STEP);
    }

    /**
     * Where a member goes when the column breaks up: a place on a ring round the sighting, every third one further out, kept clear of the tide. Returns x
     * and the depth inland.
     */
    public static double[] spread(int member, int size, double x, double inland, double line)
    {
        double angle = 2 * Math.PI * member / Math.max(1, size);
        double radius = SPREAD_NEAR + member % 3 * SPREAD_STEP;
        return new double[] { x + Math.cos(angle) * radius, clearOfTide(inland + Math.sin(angle) * radius, line) };
    }

    /**
     * Whether a muster sends a wave to someone seen at a place: anywhere outside its camp's walls seaward of the camp's north end. Inside them, its own
     * army is already at hand, and north of the camp the way and the citadel are its pilgrim's.
     */
    public static boolean answers(ShoresMuster muster, double x, double inland)
    {
        if (inland >= ShoresMuster.CAMP_END)
            return false;
        boolean inCamp = inland >= ShoresMuster.CAMP_START - AT_CAMP && Math.abs(x - muster.axis()) <= ShoresMuster.CAMP_HALF + AT_CAMP;
        return !inCamp;
    }

    /** Whether a herald's call sends a wave to someone it saw at a place: anywhere seaward of the camp's north end, inside the camp or out. */
    public static boolean heeds(double inland)
    {
        return inland < ShoresMuster.CAMP_END;
    }
}
