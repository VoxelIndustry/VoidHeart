package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * The atelier's maker's survey from the sealed dominion's landing to his camp: a traverse of two or three straight legs, a cairn of piled shore stones at
 * each station with a ranging rod standing out of its top, its rag streaming toward the next, and two stakes between each pair. Each mark stands where
 * nothing else is built, a little off its line where it must, and a station with no room is left out. Where a wreck lying across a leg would leave too long
 * a way with no mark, the legs are drawn again. It levels nothing, and is laid after everything else on its dominion. Pure.
 * <p>
 * Inland is minus z, as everywhere on the coast.
 */
public final class ShoresSurvey implements ShoresStructure
{
    /** How far inland of the landing the first cairn stands, straight ahead of whoever arrives. */
    public static final int FIRST    = 9;
    /** The most two stations stand apart along a leg, which is cut into even stretches no longer. */
    public static final int STATION  = 24;
    /** Stakes in each stretch between two stations. */
    public static final int STAKES   = 2;
    /** How far a mark may stand off its place on the line to find bare ground. */
    public static final int NUDGE    = 3;
    /** How far a leg's turn may stand off the straight line from the landing to the camp. */
    static final int        BEND     = 18;
    static final int        LEGS_LEAST = 2;
    static final int        LEGS_MOST  = 3;
    /** How far past the blend round the camp's pad the last cairn stands, more than the nudge so it never stands in it. */
    static final int        SHORT    = 4;
    /** The most two marks may stand apart, as where at most two between them found no room. */
    static final double     LONGEST_GAP = 3 * STATION / (double) (STAKES + 1) + 2 * NUDGE + 2;
    private static final int  TRIES  = 32;
    private static final long SALT   = 0x5_0B7E_71L;

    /** What a mark puts at a block. */
    public enum Piece
    {
        CAIRN,
        CAIRN_TOP,
        STAKE
    }

    /**
     * One mark of the survey.
     *
     * @param y      where its foot stands, a block over the ground
     * @param facing the way its rag streams, toward the next station, as {@link Compass} counts
     */
    public record Mark(int x, int y, int z, boolean cairn, int facing)
    {
        public int height()
        {
            return cairn ? 2 : 1;
        }
    }

    private final int              startX;
    private final int              startZ;
    private final int[]            end;
    private final List<int[]>      stations;
    private final List<Mark>       marks;
    private final Map<Long, Mark>  byColumn = new HashMap<>();

    private ShoresSurvey(int startX, int startZ, int[] end, List<int[]> stations, List<Mark> marks)
    {
        this.startX = startX;
        this.startZ = startZ;
        this.end = end;
        this.stations = stations;
        this.marks = marks;
        for (var mark : marks)
            byColumn.put(column(mark.x, mark.z), mark);
    }

    /**
     * Lays the survey out over what stands already.
     *
     * @param clear what was laid before it, by dominion
     */
    static ShoresSurvey lay(ShoresClear clear, ShoresCamp camp)
    {
        var random = new SplittableRandom(clear.plan().seed() ^ SALT);
        ShoresSurvey best = null;
        for (int attempt = 0; attempt < TRIES; attempt++)
        {
            var survey = draw(clear, camp, random);
            if (best == null || survey.longestGap() < best.longestGap())
                best = survey;
            if (best.longestGap() <= LONGEST_GAP)
                break;
        }
        return best;
    }

    private static ShoresSurvey draw(ShoresClear clear, ShoresCamp camp, SplittableRandom random)
    {
        var landing = VoidShores.landing(ShoresLanding.SEALED);
        int startX = landing.getX();
        int startZ = landing.getZ() - FIRST;
        // The last station stands just past the blend off the pad's east edge, on the line in to the cold fire
        var fire = camp.fire();
        int[] end = { camp.west() + ShoresCamp.WIDTH - 1 + ShoresCamp.BLEND + SHORT, fire[2] };

        // The turns stand off the straight line, each a share of the way along it
        int legs = random.nextInt(LEGS_LEAST, LEGS_MOST + 1);
        double lineX = end[0] - startX;
        double lineZ = end[1] - startZ;
        double length = Math.hypot(lineX, lineZ);
        double sideX = -lineZ / length;
        double sideZ = lineX / length;
        var turns = new ArrayList<double[]>();
        turns.add(new double[] { startX, startZ });
        for (int turn = 1; turn < legs; turn++)
        {
            double along = (turn + random.nextDouble() * 0.4 - 0.2) / legs;
            double off = random.nextDouble(-BEND, BEND);
            turns.add(new double[] { startX + lineX * along + sideX * off, startZ + lineZ * along + sideZ * off });
        }
        turns.add(new double[] { end[0], end[1] });

        // Each leg cut into even stretches, a station at each end and stakes between
        var places = new ArrayList<double[]>();
        var cairns = new ArrayList<Boolean>();
        var stationPlaces = new ArrayList<double[]>();
        for (int leg = 0; leg + 1 < turns.size(); leg++)
        {
            double[] from = turns.get(leg);
            double[] to = turns.get(leg + 1);
            int stretches = Math.max(1, (int) Math.ceil(Math.hypot(to[0] - from[0], to[1] - from[1]) / STATION));
            for (int stretch = 0; stretch < stretches; stretch++)
            {
                for (int step = 0; step <= STAKES; step++)
                {
                    double t = (stretch + step / (double) (STAKES + 1)) / stretches;
                    double[] place = { from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t };
                    places.add(place);
                    cairns.add(step == 0);
                    if (step == 0)
                        stationPlaces.add(place);
                }
            }
        }
        places.add(turns.getLast());
        cairns.add(true);
        stationPlaces.add(turns.getLast());

        var marks = new ArrayList<Mark>();
        var taken = new HashMap<Long, Boolean>();
        int station = 0;
        for (int index = 0; index < places.size(); index++)
        {
            boolean cairn = cairns.get(index);
            if (cairn)
                station++;
            double[] place = places.get(index);
            // The rag streams toward the next station, the last one's in toward the camp
            double[] next = station < stationPlaces.size() ? stationPlaces.get(station) : new double[] { fire[0], fire[2] };
            int[] site = site(clear, place, taken);
            if (site == null)
                continue;
            int facing = facing(next[0] - site[0], next[1] - site[2]);
            marks.add(new Mark(site[0], site[1], site[2], cairn, facing));
            taken.put(column(site[0], site[2]), true);
        }
        var stationSites = new ArrayList<int[]>();
        for (double[] place : stationPlaces)
            stationSites.add(new int[] { (int) Math.round(place[0]), (int) Math.round(place[1]) });
        return new ShoresSurvey(startX, startZ, end, Collections.unmodifiableList(stationSites), Collections.unmodifiableList(marks));
    }

    /** The furthest two marks following each other stand apart. */
    double longestGap()
    {
        double longest = 0;
        for (int index = 1; index < marks.size(); index++)
        {
            var before = marks.get(index - 1);
            var mark = marks.get(index);
            longest = Math.max(longest, Math.hypot(mark.x - before.x, mark.z - before.z));
        }
        return longest;
    }

    /** The nearest bare column to a place, no further off it than the nudge and not beside another mark, with where its foot stands; or null. */
    private static int @Nullable [] site(ShoresClear clear, double[] place, Map<Long, Boolean> taken)
    {
        int px = (int) Math.round(place[0]);
        int pz = (int) Math.round(place[1]);
        int[] best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (int dx = -NUDGE; dx <= NUDGE; dx++)
        {
            for (int dz = -NUDGE; dz <= NUDGE; dz++)
            {
                int distance = dx * dx + dz * dz;
                if (distance >= bestDistance || distance > NUDGE * NUDGE)
                    continue;
                int x = px + dx;
                int z = pz + dz;
                if (besideTaken(x, z, taken) || !clear.unbuilt(x, z))
                    continue;
                int ground = clear.ground(x, z);
                if (ground == ShoresTerrain.NONE)
                    continue;
                best = new int[] { x, ground + 1, z };
                bestDistance = distance;
            }
        }
        return best;
    }

    private static boolean besideTaken(int x, int z, Map<Long, Boolean> taken)
    {
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                if (taken.containsKey(column(x + dx, z + dz)))
                    return true;
            }
        }
        return false;
    }

    /** The way of the four nearest a heading. */
    static int facing(double dx, double dz)
    {
        if (Math.abs(dx) > Math.abs(dz))
            return dx > 0 ? Compass.EAST : Compass.WEST;
        return dz < 0 ? Compass.NORTH : Compass.SOUTH;
    }

    private static long column(int x, int z)
    {
        return (long) x << 32 | z & 0xFFFF_FFFFL;
    }

    /** Where the first cairn was meant to stand, straight inland of the landing. */
    public int[] start()
    {
        return new int[] { startX, startZ };
    }

    /** Where the last was meant to stand, off the camp's pad. */
    public int[] end()
    {
        return end.clone();
    }

    /** Where each station was meant to stand, the turns among them, in order from the landing. */
    public List<int[]> stations()
    {
        return stations;
    }

    /** Every mark that found room, in order from the landing. */
    public List<Mark> marks()
    {
        return marks;
    }

    /** The mark standing on a column, or null. */
    public @Nullable Mark markAt(int x, int z)
    {
        return byColumn.get(column(x, z));
    }

    /** What a mark puts at a block, or null. */
    public @Nullable Piece pieceAt(int x, int y, int z)
    {
        var mark = markAt(x, z);
        if (mark == null || y < mark.y || y >= mark.y + mark.height())
            return null;
        if (!mark.cairn)
            return Piece.STAKE;
        return y == mark.y ? Piece.CAIRN : Piece.CAIRN_TOP;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        return top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        return pieceAt(x, y, z) == null ? ShoresBuild.EMPTY : ShoresBuild.SURVEY;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        var mark = markAt(x, z);
        return mark == null ? null : new int[] { mark.y, mark.y + mark.height() - 1 };
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }
}
