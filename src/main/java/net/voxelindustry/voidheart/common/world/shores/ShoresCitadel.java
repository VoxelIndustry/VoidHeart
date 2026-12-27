package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.content.stainedglass.HungGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.world.shores.ShoresBuild.*;

/**
 * A dominion's processional way and headland citadel. The way runs straight inland from the musters, level terraces under pointed gates joined by flights of
 * stairs, then climbs the escarpment on a built causeway that cuts into the cliff near its top. The citadel stands on a plinth on the headland: a forecourt,
 * a gatehouse between two spired towers, and the throne hall with its dais and throne at the north end, a spire behind it. The Precentor's is taller. Pure.
 * <p>
 * Distances inland are {@code -z}; the citadel is laid out in its own frame, {@code u} across from its axis, {@code v} inland from the forecourt's south
 * edge and {@code h} up from its floor, which is the height feet stand at.
 */
public final class ShoresCitadel implements ShoresStructure
{
    // The processional way
    /** Where the way starts, at the musters' inland edge. */
    public static final int WAY_START     = ShoresTerrain.MUSTERS + 10;
    public static final int PAVED_HALF    = 3;
    public static final int KERB          = PAVED_HALF + 1;
    /** How far either side of its axis the land is levelled to the way. */
    static final int        SHOULDER      = 8;
    /** Over how many blocks past the shoulder the land goes back to its own height. */
    static final int        BLEND         = 8;
    /** Fill deeper than this is a causeway, walled in ashlar, with the land beside it left alone. */
    static final int        CAUSEWAY_FILL = 3;
    static final int        TERRACE_MIN   = 18;
    static final int        TERRACE_MAX   = 26;
    /** A long flight rests on a landing every this many steps. */
    static final int        LANDING_EVERY = 12;
    static final int        LANDING       = 3;
    static final int        GATE_DEPTH    = 2;
    /** Up to where a gate's opening is its full width; it closes a block each way per block up from there. */
    static final int        GATE_SPRING   = 9;
    static final int        GATE_TOP      = 13;
    static final int        STELE_EVERY   = 6;
    static final int        STELE_U       = 6;
    static final int        STELE_HEIGHT  = 6;
    static final int        RUNE_LOW      = 3;
    static final int        RUNE_HIGH     = 5;
    /** One rune in this many bleeds down the stone under it. */
    static final int        BLEED_ONE_IN  = 3;

    // The citadel
    public static final int HALF   = 24;
    public static final int LENGTH = 100;
    static final int        BELOW  = 24;
    static final int        ABOVE  = 88;
    static final int        PLINTH = 22;
    /** How far into the cliff's top the forecourt starts, so its edge stands on the crown. */
    static final int        CROWN_MARGIN = 2;
    /** How much higher the Precentor's walls, towers and spire stand. */
    static final int        GRAND_LIFT   = 6;

    // The citadel's parts, along v
    static final int FORECOURT_END = 13;
    static final int GATEHOUSE_V0  = 14, GATEHOUSE_V1 = 21, GATEHOUSE_HALF = 10, GATEHOUSE_TOP = 24;
    /** Where the Precentor's grille hangs across its gatehouse's passage, a block in from the arch's face. */
    static final int GRILLE_V      = GATEHOUSE_V0 + 1;
    static final int TOWER_V0      = 12, TOWER_V1 = 20, TOWER_U0 = 11, TOWER_U1 = 17, TOWER_TOP = 40;
    static final int HALL_V0       = 22, HALL_V1 = 85, HALL_HALF = 13, HALL_INNER = 11, WALL_TOP = 33;
    static final int FIRST_BAY     = 26, BAY = 8, LAST_BAY = 82;
    static final int LANCET_LOW    = 10, LANCET_HIGH = 21;
    static final int TURRET_TOP    = 44;
    /** Where the windows by the throne begin, out from the axis and over the hall's floor. */
    static final int WINDOW_U      = 6, WINDOW_LOW = 9;
    static final int DAIS_V0       = 73, DAIS_V1 = 82, DAIS_HALF = 8, DAIS_STAIR_HALF = 6;
    /** How high the dais stands over the hall's floor. */
    public static final int DAIS_RISE = 3;
    public static final int THRONE_V = 78;
    /** Over the hall's floor, on the throne's seat. */
    static final int        APPARATUS_H = DAIS_RISE + 3;
    static final int        LECTERN_U   = 5, LECTERN_V = THRONE_V - 2;
    /** How many blocks in from its hall's north end the throne's station stands, so a client that knows only the hall's corners finds it. */
    public static final int THRONE_IN = HALL_V1 - 2 - (THRONE_V - 3);
    static final int SPIRE_V0      = 86, SPIRE_V1 = 96, SPIRE_HALF = 6, SPIRE_TOP = 62;
    /** How far under the spire's cap throne sight looks out from. */
    static final int EYE_UNDER_TOP = 4;
    /** Where its pilgrim hovers in the nave: how far either side of the aisle, the rows along it and the one in the aisle itself. */
    static final int    STATION_U     = 6;
    static final int[]  STATION_ROWS  = { 36, 56 };
    static final int    STATION_AISLE = 46;
    /** How far over the floor its hem hangs. */
    static final double STATION_HOVER = 1;
    /**
     * Raised slabs standing a block out of the nave clear of its stations, which stay dry when the floor floods: each the u0, u1, v0, v1 of its top, climbed by
     * a stair along each end.
     */
    static final int[][] SLABS = { { -9, -7, 29, 31 }, { 7, 9, 29, 31 }, { -9, -7, 45, 47 }, { 7, 9, 45, 47 }, { -9, -7, 62, 64 }, { 7, 9, 62, 64 } };
    /**
     * The Lamplighter's lamps, only in its hall: each the u and v of its stand and the height the stand rises from, one on each raised slab's middle, a
     * pair against the side walls between the slabs' last rows and a pair flanking the dais's stairs. All stand clear of the way's lanes up the nave and
     * of every line its keeper drifts along between its stations, so the middle of the nave is left dark between them.
     */
    public static final int[][] LAMPS = { { -8, 30, 1 }, { 8, 30, 1 }, { -8, 46, 1 }, { 8, 46, 1 }, { -8, 63, 1 }, { 8, 63, 1 }, { -10, 54, 0 }, { 10, 54, 0 },
            { -9, 70, 0 }, { 9, 70, 0 } };
    /** How many blocks of ashlar a lamp stands on. */
    public static final int LAMP_STAND = 2;
    /**
     * The Tallyman's tally stones, only in its hall, laid as the lamps are: one on each raised slab's middle and a pair flanking the dais's stairs, so no
     * place on its floor lies far from one.
     */
    public static final int[][] TALLIES = { { -8, 30, 1 }, { 8, 30, 1 }, { -8, 46, 1 }, { 8, 46, 1 }, { -8, 63, 1 }, { 8, 63, 1 }, { -9, 70, 0 },
            { 9, 70, 0 } };
    /** How many blocks of ashlar a tally stone stands on. */
    public static final int TALLY_STAND = 1;

    /**
     * The automatons felled in the sealed throne's citadel, each the u, v and {@link Compass} facing of the block that draws it. Those on the hall's floor
     * lie clear of the way's lanes, the slabs and the stations; the forecourt's lie either side of the way to the gate.
     */
    private static final Felled[] FELLED_ON_FLOOR = {
            new Felled(FelledMess.Pose.KNEELING, -7, 25, Compass.NORTH), new Felled(FelledMess.Pose.TORSO, 8, 26, Compass.WEST),
            new Felled(FelledMess.Pose.SUPINE, -7, 40, Compass.EAST), new Felled(FelledMess.Pose.KNEELING, 7, 51, Compass.NORTH),
            new Felled(FelledMess.Pose.TORSO, -8, 50, Compass.EAST), new Felled(FelledMess.Pose.SUPINE, 8, 59, Compass.WEST),
            new Felled(FelledMess.Pose.PRONE, -5, 67, Compass.NORTH),
            new Felled(FelledMess.Pose.PRONE, 8, 6, Compass.NORTH), new Felled(FelledMess.Pose.TORSO, -7, 4, Compass.NORTH) };
    /** The hulks driven into the hall's side walls between its pilasters, and into the west tower's face over the forecourt, the height of each one's feet last. */
    private static final int[][] HULKS = { { HALL_INNER + 1, 38, Compass.WEST, 1 }, { -HALL_INNER - 1, 54, Compass.EAST, 1 },
            { -(TOWER_U0 + TOWER_U1) / 2, TOWER_V0, Compass.SOUTH, 10 } };
    /** Stone broken out of a hulk's wall, lying under it: how far out from the wall and across each block is. */
    private static final int[][] RUBBLE = { { 1, -2 }, { 1, 2 }, { 2, 1 } };
    /** How many lie along the way up to the citadel, between its stelae, and how they fell, the lowest first. */
    static final int FELLED_ON_WAY = 4;
    private static final FelledMess.Pose[] WAY_POSES = { FelledMess.Pose.SUPINE, FelledMess.Pose.TORSO, FelledMess.Pose.PRONE, FelledMess.Pose.KNEELING };

    private record Felled(FelledMess.Pose pose, int u, int v, int facing)
    {
    }

    private record Spot(int x, int y, int z)
    {
    }

    private static final long WAY_SALT = 0x3A7_5E1L;

    private final ShoresPlan plan;
    private final int        dominion;
    private final int        axis;
    private final boolean    grand;
    private final boolean    bound;
    /** Inland of the forecourt's south edge. */
    private final int        forecourt;
    /** The height feet stand at on the forecourt and the hall's floor. */
    private final int        level;
    /** Feet height along the way, from {@link #WAY_START} to the forecourt. */
    private final int[]      floor;
    private final List<Integer> gates   = new ArrayList<>();
    private final List<Integer> stelae  = new ArrayList<>();
    private final List<ShoresRelief> friezes = new ArrayList<>();
    private final boolean[]  steleAt;
    private final byte[]     grid;
    private final List<HungGlass> windows = new ArrayList<>();
    private final List<FelledMess>            felled      = new ArrayList<>();
    private final Map<Spot, FelledMess.Cell>  felledCells = new HashMap<>();
    private final Map<Spot, MessImpact.Crack> cracks      = new HashMap<>();

    ShoresCitadel(ShoresPlan plan, int dominion)
    {
        this.plan = plan;
        this.dominion = dominion;
        this.axis = plan.citadelX(dominion);
        this.grand = plan.pilgrim(dominion) == ShoresPilgrim.PRECENTOR;
        this.bound = plan.pilgrim(dominion) == ShoresPilgrim.SEALED;

        forecourt = findForecourt();
        level = findLevel();
        floor = new int[forecourt - WAY_START];
        layWay();
        friezes.add(frieze(gates.getFirst(), false));
        if (gates.size() > 1)
            friezes.add(frieze(gates.getLast(), true));
        steleAt = new boolean[floor.length];
        for (int stele : stelae)
            steleAt[stele - WAY_START] = true;
        grid = new byte[(2 * HALF + 1) * LENGTH * (BELOW + ABOVE)];
        paintCitadel();
        if (bound)
        {
            fellInCitadel();
            fellAlongWay();
        }
    }

    public int dominion()
    {
        return dominion;
    }

    /** The x the way and the citadel stand on. */
    public int axis()
    {
        return axis;
    }

    public int forecourt()
    {
        return forecourt;
    }

    public int level()
    {
        return level;
    }

    public boolean grand()
    {
        return grand;
    }

    /** Whether its throne is the sealed one, barred by a grille and its pilgrim bound in the apparatus on its seat. */
    public boolean bound()
    {
        return bound;
    }

    /** Where the foot of the sealed pilgrim's apparatus stands on its throne's seat, in world coordinates x, y, z; null on any other throne. */
    public int[] apparatus()
    {
        if (!bound)
            return null;
        return new int[] { axis, level + APPARATUS_H, -(forecourt + THRONE_V) };
    }

    /** Where the sealed throne's lecterns stand, west then east, in world coordinates x, y, z; none on any other throne. */
    public List<int[]> folios()
    {
        if (!bound)
            return List.of();
        int y = level + DAIS_RISE;
        int z = -(forecourt + LECTERN_V);
        return List.of(new int[] { axis - LECTERN_U, y, z }, new int[] { axis + LECTERN_U, y, z });
    }

    /** The automatons felled about the sealed throne, the hulks in its walls first and those along its way last; none on any other. */
    public List<FelledMess> felled()
    {
        return Collections.unmodifiableList(felled);
    }

    /** The windows either side of its throne that show its pilgrim, none by the sealed one, in world coordinates. */
    public List<HungGlass> windows()
    {
        return Collections.unmodifiableList(windows);
    }

    /** The part of a felled automaton at a block {@link #at} calls {@link ShoresBuild#FELLED}. */
    public FelledMess.Cell felledAt(int x, int y, int z)
    {
        return felledCells.get(new Spot(x, y, z));
    }

    /** The place in a hulk's cracks of a block {@link #at} calls {@link ShoresBuild#CRACKED}. */
    public MessImpact.Crack crackAt(int x, int y, int z)
    {
        return cracks.get(new Spot(x, y, z));
    }

    /** The height feet stand at on the way's axis at a depth inland, from {@link #WAY_START} to the forecourt, and the forecourt's past it. */
    public int floorAt(int inland)
    {
        if (inland >= forecourt)
            return level;
        return floor[Math.max(0, inland - WAY_START)];
    }

    /** Whether the way climbs a step onto this depth inland from the one south of it. */
    public boolean rises(int inland)
    {
        return inland > WAY_START && inland <= forecourt && floorAt(inland) > floorAt(inland - 1);
    }

    public List<ShoresRelief> friezes()
    {
        return Collections.unmodifiableList(friezes);
    }

    public ShoresRelief reliefAt(int x, int y, int z)
    {
        for (var frieze : friezes)
        {
            if (frieze.tile(x, y, z) >= 0)
                return frieze;
        }
        return null;
    }

    private ShoresRelief frieze(int gate, boolean fromLast)
    {
        return new ShoresRelief(axis - KERB - 1, floorAt(gate) + GATE_TOP - ShoresRelief.ROWS + 1, -gate, plan.pilgrim(dominion), fromLast);
    }

    /** The depths inland where gates stand over the way, each {@link #GATE_DEPTH} deep from there. */
    public List<Integer> gates()
    {
        return Collections.unmodifiableList(gates);
    }

    /** Where throne sight looks out from, in world coordinates x, y, z: the block just seaward of the spire's face, a little under its cap. */
    public int[] eye()
    {
        int lift = grand ? GRAND_LIFT : 0;
        return new int[] { axis, level + SPIRE_TOP + 2 * lift - EYE_UNDER_TOP, -(forecourt + SPIRE_V0) + 1 };
    }

    /** Where a player stands before the throne, in world coordinates: x, feet y, z. */
    public int[] beforeThrone()
    {
        return new int[] { axis, level + DAIS_RISE, -(forecourt + THRONE_V - 3) };
    }

    /** The throne hall's open inside in world coordinates, x0, y0, z0, x1, y1, z1 inclusive, its floor under y0. */
    public int[] hall()
    {
        int lift = grand ? GRAND_LIFT : 0;
        return new int[] { axis - HALL_INNER, level, -(forecourt + HALL_V1 - 2), axis + HALL_INNER, level + WALL_TOP + lift, -(forecourt + HALL_V0 + 2) };
    }

    /** Whether a place lies in the throne hall's open inside. */
    public boolean inHall(double x, double y, double z)
    {
        int[] hall = hall();
        return x >= hall[0] && x < hall[3] + 1 && y >= hall[1] && y < hall[4] + 1 && z >= hall[2] && z < hall[5] + 1;
    }

    /**
     * Where its pilgrim hovers in the hall, in world coordinates x, the height its hem hangs at and z, each the middle of a block: its throne first, over
     * the dais before the seat, then the nave's, two rows either side of the aisle and one in it.
     */
    public List<double[]> stations()
    {
        var stations = new ArrayList<double[]>();
        stations.add(station(0, THRONE_V - 3, DAIS_RISE));
        for (int v : STATION_ROWS)
        {
            stations.add(station(-STATION_U, v, 0));
            stations.add(station(STATION_U, v, 0));
        }
        stations.add(station(0, STATION_AISLE, 0));
        return stations;
    }

    private double[] station(int u, int v, int floor)
    {
        return new double[] { axis + u + 0.5, level + floor + STATION_HOVER, -(forecourt + v) + 0.5 };
    }

    /** The raised slabs' tops in world coordinates x0, z0, x1, z1 inclusive, a block over the hall's floor. */
    public List<int[]> slabs()
    {
        var slabs = new ArrayList<int[]>();
        for (int[] slab : SLABS)
            slabs.add(new int[] { axis + slab[0], -(forecourt + slab[3]), axis + slab[1], -(forecourt + slab[2]) });
        return slabs;
    }

    /** Whether its hall is the Lamplighter's, lit by lamps on stands. */
    public boolean lamplit()
    {
        return plan.pilgrim(dominion) == ShoresPilgrim.LAMPLIGHTER;
    }

    /** Whether its hall is the Tallyman's, with tally stones on stands. */
    public boolean tallied()
    {
        return plan.pilgrim(dominion) == ShoresPilgrim.TALLYMAN;
    }

    /** The Tallyman's tally stones in world coordinates x, y, z, each the stone itself on top of its stand; none in any other hall. */
    public List<int[]> tallies()
    {
        var tallies = new ArrayList<int[]>();
        if (!tallied())
            return tallies;
        for (int[] tally : TALLIES)
            tallies.add(new int[] { axis + tally[0], level + tally[2] + TALLY_STAND, -(forecourt + tally[1]) });
        return tallies;
    }

    /** The Lamplighter's lamps in world coordinates x, y, z, each the lamp itself on top of its stand; none in any other hall. */
    public List<int[]> lamps()
    {
        var lamps = new ArrayList<int[]>();
        if (!lamplit())
            return lamps;
        for (int[] lamp : LAMPS)
            lamps.add(new int[] { axis + lamp[0], level + lamp[2] + LAMP_STAND, -(forecourt + lamp[1]) });
        return lamps;
    }

    /** The throne hall's open floor in world coordinates x and z, each a block of air over the floor: not the dais, its stairs, the pilasters or the slabs. */
    public List<int[]> hallFloor()
    {
        var cells = new ArrayList<int[]>();
        for (int v = HALL_V0 + 2; v <= HALL_V1 - 2; v++)
            for (int u = -HALL_INNER; u <= HALL_INNER; u++)
                if (citadelAt(u, v, 0) == AIR && citadelAt(u, v, -1).solid())
                    cells.add(new int[] { axis + u, -(forecourt + v) });
        return cells;
    }

    /** The blocks of the hall's way in, in world coordinates x, y, z: the passage through its south wall at its inner face, which a veil closes. */
    public List<int[]> wayIn()
    {
        return passageAt(HALL_V0 + 1);
    }

    /**
     * The blocks of the grille barring the Precentor's gatehouse or the sealed throne's, in world coordinates x, y, z, across the passage a block in from
     * the arch's face, bottom course first; none for the other citadels.
     */
    public List<int[]> grille()
    {
        if (!grand && !bound)
            return List.of();
        var cells = passageAt(GRILLE_V);
        cells.sort(Comparator.comparingInt(cell -> cell[1]));
        return cells;
    }

    /** The blocks of the pointed passage through the gatehouse and the hall's south wall, across it at a depth into the citadel. */
    private List<int[]> passageAt(int v)
    {
        var cells = new ArrayList<int[]>();
        for (int u = -PAVED_HALF; u <= PAVED_HALF; u++)
            for (int h = 0; h < GATE_SPRING + PAVED_HALF - Math.abs(u); h++)
                cells.add(new int[] { axis + u, level + h, -(forecourt + v) });
        return cells;
    }

    // ---- The land under them

    /**
     * The top block of a column once the way and the citadel have levelled it, given the land's own top there.
     */
    @Override
    public int groundTop(int x, int z, int land)
    {
        int u = x - axis;
        int inland = -z;
        if (Math.abs(u) <= PLINTH && inland >= forecourt && inland < forecourt + LENGTH - 1)
            return level - 1;
        if (inland < WAY_START || inland >= forecourt)
            return land;
        int across = Math.abs(u);
        if (across > SHOULDER + BLEND)
            return land;
        int top = floorAt(inland) - 1;
        if (across <= KERB)
            return top;
        if (land == ShoresTerrain.NONE || top - land > CAUSEWAY_FILL)
            return land;
        if (across <= SHOULDER)
            return top;
        float share = (across - SHOULDER) / (float) (BLEND + 1);
        return Math.round(top + (land - top) * share);
    }

    /**
     * What the way or the citadel puts at a block, given its column's land top, or {@link ShoresBuild#EMPTY} where they leave the land as it is.
     */
    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        int u = x - axis;
        int inland = -z;
        if (inland >= forecourt)
            return citadelAt(u, inland - forecourt, y - level);
        if (inland >= WAY_START)
            return wayAt(u, inland, y, land);
        return EMPTY;
    }

    /** Whether a column is the citadel's, whose stone nothing breaks, rather than the way's. */
    @Override
    public boolean sealed(int x, int z)
    {
        return -z >= forecourt;
    }

    /** The height range a column may hold built blocks in, low and high inclusive, or null for none. */
    @Override
    public int[] builtSpan(int x, int z)
    {
        int u = Math.abs(x - axis);
        int inland = -z;
        if (inland >= forecourt && inland < forecourt + LENGTH && u <= HALF)
            return new int[] { level - BELOW, level + ABOVE - 1 };
        if (inland >= WAY_START && inland < forecourt && u <= STELE_U + 1)
        {
            int feet = floorAt(inland);
            return new int[] { feet - BELOW, feet + GATE_TOP };
        }
        return null;
    }

    // ---- Laying out

    private float landAt(int x, int inland)
    {
        return ShoresTerrain.height(plan, x, -inland);
    }

    /** Where feet would stand on the land along the axis, the highest across the paving. */
    private int feetOnAxis(int inland)
    {
        int best = Integer.MIN_VALUE;
        for (int u = -PAVED_HALF; u <= PAVED_HALF; u++)
        {
            float height = landAt(axis + u, inland);
            if (!Float.isNaN(height))
                best = Math.max(best, Math.round(height) + 1);
        }
        return best == Integer.MIN_VALUE ? ShoresTerrain.STRAND_TOP + 1 : best;
    }

    /** The forecourt starts just past where the climb up the escarpment ends on the axis. */
    private int findForecourt()
    {
        int crown = Integer.MIN_VALUE;
        for (int inland = ShoresTerrain.ESCARP_TOP + 16; inland <= ShoresTerrain.ESCARP_TOP + 56; inland++)
            crown = Math.max(crown, feetOnAxis(inland));
        for (int inland = ShoresTerrain.WAY; inland < ShoresTerrain.ESCARP_TOP + 40; inland++)
        {
            if (feetOnAxis(inland) >= crown - 3)
                return inland + CROWN_MARGIN;
        }
        return ShoresTerrain.ESCARP_TOP + CROWN_MARGIN;
    }

    /** The citadel stands proud on its plinth: its floor is over the highest land under it. */
    private int findLevel()
    {
        int best = Integer.MIN_VALUE;
        for (int v = 0; v < LENGTH - 1; v += 2)
        {
            for (int u = -PLINTH; u <= PLINTH; u += 2)
            {
                float height = landAt(axis + u, forecourt + v);
                if (!Float.isNaN(height))
                    best = Math.max(best, Math.round(height) + 1);
            }
        }
        return best;
    }

    /**
     * Walks the way back south from the forecourt: a flight steps down while it stands over the land, rests on a landing every {@link #LANDING_EVERY}
     * steps, and becomes a terrace once it is down to the land at the middle of the terrace it would make. A gate stands at each terrace's south end.
     */
    private void layWay()
    {
        var random = new SplittableRandom(plan.seed() ^ WAY_SALT ^ dominion * 0x9E37_79B9L);
        int feet = level;
        int steps = 0;
        int flat = 0;
        boolean terrace = false;
        int terraceNorth = 0;
        int next = random.nextInt(TERRACE_MIN, TERRACE_MAX + 1);
        int inland = forecourt - 1;
        while (inland >= WAY_START)
        {
            if (flat > 0)
            {
                floor[inland - WAY_START] = feet;
                flat--;
                if (flat == 0 && terrace)
                    endTerrace(inland, terraceNorth);
                inland--;
                continue;
            }
            if (feet <= feetOnAxis(inland - next / 2))
            {
                flat = next;
                terrace = true;
                terraceNorth = inland;
                next = random.nextInt(TERRACE_MIN, TERRACE_MAX + 1);
                steps = 0;
                continue;
            }
            if (steps >= LANDING_EVERY)
            {
                flat = LANDING;
                terrace = false;
                steps = 0;
                continue;
            }
            floor[inland - WAY_START] = feet;
            feet--;
            steps++;
            inland--;
        }
        if (terrace && flat > 0)
            endTerrace(WAY_START, terraceNorth);
        else if (gates.isEmpty() || gates.getLast() != WAY_START)
            gates.add(WAY_START);
        Collections.reverse(gates);
        Collections.sort(stelae);
    }

    private void endTerrace(int south, int north)
    {
        gates.add(south);
        for (int stele = south + GATE_DEPTH + 2; stele <= north - 2; stele += STELE_EVERY)
            stelae.add(stele);
    }

    // ---- The way

    private ShoresBuild wayAt(int u, int inland, int y, int land)
    {
        int across = Math.abs(u);
        int feet = floorAt(inland);
        int top = feet - 1;
        int h = y - feet;

        if (bound && felledCells.containsKey(new Spot(axis + u, y, -inland)))
            return FELLED;
        for (int gate : gates)
        {
            if (inland >= gate && inland < gate + GATE_DEPTH)
                return reliefAt(axis + u, y, -inland) != null ? RELIEF : gateAt(across, inland, y, h, top, land);
        }
        if (across <= PAVED_HALF)
            return y == top ? (rises(inland) ? STAIR : FLAGSTONE) : EMPTY;
        if (across == KERB)
        {
            if (y == top)
                return ASHLAR;
            boolean causeway = land != ShoresTerrain.NONE && top - land > CAUSEWAY_FILL;
            // A causeway is walled in ashlar down into the land, with a parapet along it
            if (causeway && y < top && y >= land - 1)
                return ASHLAR;
            if (causeway && h == 0)
                return ASHLAR;
            return EMPTY;
        }
        if ((across == STELE_U || across == STELE_U + 1) && steleAt[inland - WAY_START])
        {
            if (h < -1 || h >= STELE_HEIGHT)
                return EMPTY;
            if (across == STELE_U && h >= RUNE_LOW && h <= RUNE_HIGH)
                return RUNE;
            if (across == STELE_U && h >= 0 && h < RUNE_LOW)
                return bled(u, inland, h);
            return ASHLAR;
        }
        return EMPTY;
    }

    /** A pointed arch over the paving, on two piers standing on the kerbs, runes facing the way. */
    private ShoresBuild gateAt(int across, int inland, int y, int h, int top, int land)
    {
        if (across <= PAVED_HALF)
        {
            if (y == top)
                return rises(inland) ? STAIR : FLAGSTONE;
            if (h < 0 || h > GATE_TOP)
                return EMPTY;
            return h < GATE_SPRING + PAVED_HALF - across ? AIR : ASHLAR;
        }
        if (across > KERB + 1)
            return EMPTY;
        int foot = land == ShoresTerrain.NONE ? top : Math.min(top, land) - 1;
        if (y < foot || h > GATE_TOP)
            return EMPTY;
        if (across == KERB && h >= RUNE_LOW && h <= RUNE_HIGH)
            return RUNE;
        if (across == KERB && h >= 0 && h < RUNE_LOW)
            return bled(across, inland, h);
        return ASHLAR;
    }

    /** The stone under a rune, which black blood has run down a block or three from some runes. */
    private ShoresBuild bled(int u, int inland, int h)
    {
        float roll = ShoresNoise.hash(axis + u, inland, plan.seed() + 59);
        if (roll * BLEED_ONE_IN >= 1)
            return ASHLAR;
        int lowest = RUNE_LOW - 1 - (int) (roll * BLEED_ONE_IN * 3);
        return h > lowest ? BLED : h == lowest ? BLED_END : ASHLAR;
    }

    // ---- The citadel

    private ShoresBuild citadelAt(int u, int v, int h)
    {
        if (Math.abs(u) > HALF || v < 0 || v >= LENGTH || h < -BELOW || h >= ABOVE)
            return EMPTY;
        return ShoresBuild.of(grid[index(u, v, h)]);
    }

    private static int index(int u, int v, int h)
    {
        return (u + HALF) + (2 * HALF + 1) * (v + LENGTH * (h + BELOW));
    }

    private void set(int u, int v, int h, ShoresBuild build)
    {
        if (Math.abs(u) > HALF || v < 0 || v >= LENGTH || h < -BELOW || h >= ABOVE)
            return;
        grid[index(u, v, h)] = (byte) build.ordinal();
    }

    private void box(int u0, int u1, int v0, int v1, int h0, int h1, ShoresBuild build)
    {
        for (int h = h0; h <= h1; h++)
            for (int v = v0; v <= v1; v++)
                for (int u = u0; u <= u1; u++)
                    set(u, v, h, build);
    }

    /** A box on both sides of the axis, mirrored. */
    private void mirrored(int u0, int u1, int v0, int v1, int h0, int h1, ShoresBuild build)
    {
        box(u0, u1, v0, v1, h0, h1, build);
        box(-u1, -u0, v0, v1, h0, h1, build);
    }

    /** A cap over a square tower, stepping in a block every two up, to a point. */
    private void cap(int u0, int u1, int v0, int v1, int base)
    {
        for (int step = 0; ; step++)
        {
            int inset = step / 2 + 1;
            if (u0 + inset > u1 - inset || v0 + inset > v1 - inset)
            {
                // Rounded down either side of the middle, so towers west of the axis end in a point like those east of it
                int u = Math.floorDiv(u0 + u1, 2);
                int along = Math.floorDiv(v0 + v1, 2);
                box(u, Math.floorDiv(u0 + u1 + 1, 2), along, Math.floorDiv(v0 + v1 + 1, 2), base + step, base + step + 1, ASHLAR);
                return;
            }
            box(u0 + inset, u1 - inset, v0 + inset, v1 - inset, base + step, base + step, ASHLAR);
        }
    }

    private void niche(int u, int v, int h)
    {
        set(u, v, h, NICHE_BASE);
        set(u, v, h + 1, NICHE_SHAFT);
        set(u, v, h + 2, NICHE_ARCH);
    }

    /** A rune panel, and sometimes black blood run down the stone under it. */
    private void rune(int u0, int u1, int v0, int v1, int h0, int h1)
    {
        box(u0, u1, v0, v1, h0, h1, RUNE);
        float roll = ShoresNoise.hash(axis + u0 * 31 + u1, forecourt + v0 * 17 + h0, plan.seed() + 61);
        if (roll * BLEED_ONE_IN >= 1)
            return;
        int reach = 2 + (int) (roll * BLEED_ONE_IN * 3);
        int u = u0 + (int) (roll * 7919) % (u1 - u0 + 1);
        int v = v0 + (int) (roll * 104729) % (v1 - v0 + 1);
        int lowest = Math.max(0, h0 - reach);
        for (int h = h0 - 1; h >= lowest; h--)
            set(u, v, h, h == lowest ? BLED_END : BLED);
    }

    private void paintCitadel()
    {
        int lift = grand ? GRAND_LIFT : 0;
        paintPlinth();

        // The gatehouse and its towers
        box(-GATEHOUSE_HALF, GATEHOUSE_HALF, GATEHOUSE_V0, GATEHOUSE_V1, 0, GATEHOUSE_TOP + lift, ASHLAR);
        for (int u = -GATEHOUSE_HALF; u <= GATEHOUSE_HALF; u += 2)
            box(u, u, GATEHOUSE_V0, GATEHOUSE_V1, GATEHOUSE_TOP + lift + 1, GATEHOUSE_TOP + lift + 1, ASHLAR);
        mirrored(TOWER_U0, TOWER_U1, TOWER_V0, TOWER_V1, 0, TOWER_TOP + lift, ASHLAR);
        cap(TOWER_U0, TOWER_U1, TOWER_V0, TOWER_V1, TOWER_TOP + lift + 1);
        cap(-TOWER_U1, -TOWER_U0, TOWER_V0, TOWER_V1, TOWER_TOP + lift + 1);
        int towerMiddle = (TOWER_U0 + TOWER_U1) / 2;
        for (int sign = -1; sign <= 1; sign += 2)
        {
            niche(sign * towerMiddle, TOWER_V0, 6);
            niche(sign * towerMiddle, TOWER_V0, 22);
            box(sign * towerMiddle, sign * towerMiddle, TOWER_V0, TOWER_V0, 30 + lift, 33 + lift, AIR);
        }
        rune(-6, -5, GATEHOUSE_V0, GATEHOUSE_V0, 3, 8);
        rune(5, 6, GATEHOUSE_V0, GATEHOUSE_V0, 3, 8);

        // The throne hall
        int wallTop = WALL_TOP + lift;
        box(-HALL_HALF, HALL_HALF, HALL_V0, HALL_V1, 0, wallTop, ASHLAR);
        for (int step = 0; HALL_HALF - 2 * step >= 1; step++)
            box(-(HALL_HALF - 2 * step), HALL_HALF - 2 * step, HALL_V0, HALL_V1, wallTop + 1 + step, wallTop + 1 + step, ASHLAR);
        box(-HALL_INNER, HALL_INNER, HALL_V0 + 2, HALL_V1 - 2, 0, wallTop, AIR);
        mirrored(HALL_HALF, HALL_HALF + 3, HALL_V0, HALL_V0 + 3, 0, TURRET_TOP + lift, ASHLAR);
        mirrored(HALL_HALF, HALL_HALF + 3, HALL_V1 - 3, HALL_V1, 0, TURRET_TOP + lift, ASHLAR);
        for (int sign = -1; sign <= 1; sign += 2)
        {
            int u0 = sign < 0 ? -(HALL_HALF + 3) : HALL_HALF;
            cap(u0, u0 + 3, HALL_V0, HALL_V0 + 3, TURRET_TOP + lift + 1);
            cap(u0, u0 + 3, HALL_V1 - 3, HALL_V1, TURRET_TOP + lift + 1);
        }
        for (int bay = FIRST_BAY; bay <= LAST_BAY; bay += BAY)
        {
            // Pilasters inside carrying the runes, buttresses outside
            mirrored(HALL_INNER, HALL_INNER, bay, bay + 1, 0, wallTop, ASHLAR);
            rune(HALL_INNER, HALL_INNER, bay, bay + 1, 5, 8);
            rune(-HALL_INNER, -HALL_INNER, bay, bay + 1, 5, 8);
            mirrored(HALL_HALF + 1, HALL_HALF + 1, bay, bay + 1, 0, wallTop - 5, ASHLAR);
            mirrored(HALL_HALF + 2, HALL_HALF + 2, bay, bay + 1, 0, wallTop - 13, ASHLAR);
            int lancet = bay + BAY / 2;
            if (lancet > HALL_V1 - 3)
                continue;
            mirrored(HALL_INNER + 1, HALL_HALF, lancet - 1, lancet + 1, LANCET_LOW + lift, LANCET_HIGH + lift, AIR);
            mirrored(HALL_INNER + 1, HALL_HALF, lancet, lancet, LANCET_HIGH + lift + 1, LANCET_HIGH + lift + 2, AIR);
            // Glazed flush with the wall inside, so nobody climbs in by them and they keep their depth outside
            mirrored(HALL_INNER + 1, HALL_INNER + 1, lancet - 1, lancet + 1, LANCET_LOW + lift, LANCET_HIGH + lift, GLASS);
            mirrored(HALL_INNER + 1, HALL_INNER + 1, lancet, lancet, LANCET_HIGH + lift + 1, LANCET_HIGH + lift + 2, GLASS);
            niche(HALL_HALF, lancet, 2);
            niche(-HALL_HALF, lancet, 2);
        }

        // The way in: a pointed passage through the gatehouse and the hall's south wall
        for (int h = 0; h <= GATE_TOP; h++)
            for (int u = -PAVED_HALF; u <= PAVED_HALF; u++)
                if (h < GATE_SPRING + PAVED_HALF - Math.abs(u))
                {
                    box(u, u, GATEHOUSE_V0, HALL_V0 + 1, h, h, AIR);
                    // The Precentor's and the sealed throne's are barred by a grille, down until someone who may pass comes to it
                    if (grand || bound)
                        set(u, GRILLE_V, h, GRILLE);
                }

        // Raised slabs in the nave, a stair up at each end
        for (int[] slab : SLABS)
        {
            box(slab[0], slab[1], slab[2], slab[3], 0, 0, FLAGSTONE);
            box(slab[0], slab[1], slab[2] - 1, slab[2] - 1, 0, 0, STAIR);
            box(slab[0], slab[1], slab[3] + 1, slab[3] + 1, 0, 0, STAIR_SOUTH);
        }

        // The Lamplighter's lamps, each on a short stand of ashlar
        if (lamplit())
        {
            for (int[] lamp : LAMPS)
            {
                box(lamp[0], lamp[0], lamp[1], lamp[1], lamp[2], lamp[2] + LAMP_STAND - 1, ASHLAR);
                box(lamp[0], lamp[0], lamp[1], lamp[1], lamp[2] + LAMP_STAND, lamp[2] + LAMP_STAND, LAMP);
            }
        }

        // The Tallyman's tally stones, each on a block of ashlar
        if (tallied())
        {
            for (int[] tally : TALLIES)
            {
                box(tally[0], tally[0], tally[1], tally[1], tally[2], tally[2] + TALLY_STAND - 1, ASHLAR);
                box(tally[0], tally[0], tally[1], tally[1], tally[2] + TALLY_STAND, tally[2] + TALLY_STAND, TALLY);
            }
        }

        // The dais, climbed by three stairs, and the throne on it
        box(-DAIS_HALF, DAIS_HALF, DAIS_V0, DAIS_V1, 0, DAIS_RISE - 2, ASHLAR);
        box(-DAIS_HALF, DAIS_HALF, DAIS_V0, DAIS_V1, DAIS_RISE - 1, DAIS_RISE - 1, FLAGSTONE);
        for (int step = 0; step < DAIS_RISE; step++)
        {
            int v = DAIS_V0 - DAIS_RISE + step;
            box(-DAIS_STAIR_HALF, DAIS_STAIR_HALF, v, v, 0, step - 1, ASHLAR);
            box(-DAIS_STAIR_HALF, DAIS_STAIR_HALF, v, v, step, step, STAIR);
            mirrored(DAIS_STAIR_HALF + 1, DAIS_HALF, v, v, 0, DAIS_RISE - 1, ASHLAR);
        }
        int seat = DAIS_RISE;
        box(-2, 2, THRONE_V - 1, THRONE_V + 1, seat, seat + 2, ASHLAR);
        mirrored(3, 3, THRONE_V - 1, THRONE_V + 1, seat, seat + 4, ASHLAR);
        box(-3, 3, THRONE_V + 2, THRONE_V + 3, seat, seat + 13, ASHLAR);
        box(-2, 2, THRONE_V + 2, THRONE_V + 3, seat + 14, seat + 14, ASHLAR);
        box(-1, 1, THRONE_V + 2, THRONE_V + 3, seat + 15, seat + 15, ASHLAR);
        box(0, 0, THRONE_V + 2, THRONE_V + 3, seat + 16, seat + 16, ASHLAR);
        box(-1, 1, THRONE_V + 2, THRONE_V + 2, seat + 5, seat + 10, RUNE);
        box(0, 0, THRONE_V + 2, THRONE_V + 2, seat + 4, seat + 4, BLED);
        box(0, 0, THRONE_V + 2, THRONE_V + 2, seat + 3, seat + 3, BLED_END);
        if (bound)
        {
            set(0, THRONE_V, APPARATUS_H, APPARATUS);
            set(-LECTERN_U, LECTERN_V, DAIS_RISE, LECTERN);
            set(LECTERN_U, LECTERN_V, DAIS_RISE, LECTERN);
        }

        glaze();

        int spireTop = SPIRE_TOP + 2 * lift;
        box(-SPIRE_HALF, SPIRE_HALF, SPIRE_V0, SPIRE_V1, 0, spireTop, ASHLAR);
        cap(-SPIRE_HALF, SPIRE_HALF, SPIRE_V0, SPIRE_V1, spireTop + 1);
        for (int h = 8; h <= spireTop - 12; h += 16)
        {
            niche(SPIRE_HALF, SPIRE_V0 + 3, h);
            niche(SPIRE_HALF, SPIRE_V1 - 3, h);
            niche(-SPIRE_HALF, SPIRE_V0 + 3, h);
            niche(-SPIRE_HALF, SPIRE_V1 - 3, h);
            niche(0, SPIRE_V1, h);
        }
    }

    /** Sets a window of the throne's pilgrim into the hall's far wall on either side of it, the wall's outer stone left whole behind. */
    private void glaze()
    {
        var glass = StainedGlass.of(plan.pilgrim(dominion));
        if (glass == null)
            return;
        for (int u : new int[] { -WINDOW_U - glass.width() + 1, WINDOW_U })
        {
            box(u, u + glass.width() - 1, HALL_V1 - 1, HALL_V1 - 1, WINDOW_LOW, WINDOW_LOW + glass.height() - 1, WINDOW);
            windows.add(new HungGlass(glass, axis + u, level + WINDOW_LOW, -(forecourt + HALL_V1 - 1), Compass.SOUTH));
        }
    }

    // ---- The automatons felled here

    private void fellInCitadel()
    {
        for (int i = 0; i < HULKS.length; i++)
            drive(i % 2 == 0 ? FelledMess.Pose.HUNG : FelledMess.Pose.WRENCHED, HULKS[i][0], HULKS[i][1], HULKS[i][2], HULKS[i][3]);
        for (var fallen : FELLED_ON_FLOOR)
            fell(new FelledMess(axis + fallen.u, level, -(forecourt + fallen.v), fallen.pose, fallen.facing));
    }

    private void fell(FelledMess mess)
    {
        felled.add(mess);
        for (var cell : mess.cells())
        {
            felledCells.put(new Spot(cell.x(), cell.y(), cell.z()), cell);
            if (-cell.z() >= forecourt)
                set(cell.x() - axis, -cell.z() - forecourt, cell.y() - level, FELLED);
        }
    }

    /** Drives a hulk back into the wall whose face is at {@code u} and {@code v}, breaking a hollow round it and cracking the stone about it. */
    private void drive(FelledMess.Pose pose, int u, int v, int facing, int feet)
    {
        // The cracks are drawn on ashlar laid from an even height
        int foot = feet + (level + feet & 1);
        int outU = Compass.dx(facing), outV = -Compass.dz(facing);
        int right = Compass.opposite(facing) + 1 & 3;
        int rightU = Compass.dx(right), rightV = -Compass.dz(right);
        for (int depth = -1; depth < MessImpact.DEPTH; depth++)
            for (int across = -MessImpact.MIDDLE; across <= MessImpact.MIDDLE; across++)
                for (int up = -MessImpact.FOOT_ROW; up < MessImpact.ROWS - MessImpact.FOOT_ROW; up++)
                {
                    int cu = u - outU * depth + rightU * across, cv = v - outV * depth + rightV * across, h = foot + up;
                    var build = citadelAt(cu, cv, h);
                    // A niche cut in the wall's far face goes with the stone behind the hollow
                    boolean behind = depth == 1 && MessImpact.reach(across, up) < 1 && (build == NICHE_BASE || build == NICHE_SHAFT || build == NICHE_ARCH);
                    if (build != ASHLAR && !behind)
                        continue;
                    float roll = ShoresNoise.hash(cu * 31 + h, cv * 17 + depth, plan.seed() + 67);
                    if (depth == 0 && h >= 0 && MessImpact.hollow(across, up, roll))
                        set(cu, cv, h, AIR);
                    else if (behind || MessImpact.cracked(across, up, depth, roll))
                        crack(cu, cv, h, MessImpact.crack(across, up, facing));
                }
        for (int[] block : RUBBLE)
            crack(u + outU * block[0] + rightU * block[1], v + outV * block[0] + rightV * block[1], 0, MessImpact.crack(block[1], MessImpact.FOOT_ROW, facing));
        fell(new FelledMess(axis + u, level + foot, -(forecourt + v), pose, facing));
    }

    private void crack(int u, int v, int h, MessImpact.Crack crack)
    {
        set(u, v, h, CRACKED);
        cracks.put(new Spot(axis + u, level + h, -(forecourt + v)), crack);
    }

    /** Leaves the first to fall along the way, spread up it from side to side, each on a terrace's levelled shoulder between two stelae. */
    private void fellAlongWay()
    {
        var gaps = new ArrayList<int[]>();
        for (int i = 0; i + 1 < stelae.size(); i++)
        {
            int middle = stelae.get(i) + STELE_EVERY / 2;
            if (stelae.get(i + 1) - stelae.get(i) != STELE_EVERY)
                continue;
            for (int side = -1; side <= 1; side += 2)
                if (levelBeside(side * STELE_U, middle))
                    gaps.add(new int[] { side * STELE_U, middle });
        }
        int count = Math.min(FELLED_ON_WAY, gaps.size());
        if (count == 0)
            return;
        int lowest = gaps.getFirst()[1];
        int spread = gaps.getLast()[1] - lowest;
        // How much further along the way one lies to keep to its side of it
        int astray = spread / (2 * count);
        for (int i = 0; i < count; i++)
        {
            int side = i % 2 == 0 ? -1 : 1;
            int middle = lowest + i * spread / Math.max(1, count - 1);
            int[] gap = Collections.min(gaps, Comparator.comparingInt(each -> Math.abs(each[1] - middle) + (each[0] * side > 0 ? 0 : astray)));
            gaps.remove(gap);
            // One on its side lies along the shoulder, facing the way
            int facing = WAY_POSES[i] != FelledMess.Pose.TORSO ? Compass.NORTH : gap[0] < 0 ? Compass.EAST : Compass.WEST;
            fell(new FelledMess(axis + gap[0], floorAt(gap[1]), -gap[1], WAY_POSES[i], facing));
        }
    }

    private boolean levelBeside(int u, int middle)
    {
        for (int inland = middle - FelledMess.LENGTH; inland <= middle + FelledMess.LENGTH; inland++)
        {
            int land = ShoresTerrain.top(plan, axis + u, -inland);
            if (floorAt(inland) != floorAt(middle) || land == ShoresTerrain.NONE || floorAt(inland) - 1 - land > CAUSEWAY_FILL)
                return false;
            for (int gate : gates)
                if (inland >= gate && inland < gate + GATE_DEPTH)
                    return false;
        }
        return true;
    }

    /** The plinth: rock filled up to the floor, faced in ashlar down into the land, flagstones over it and a low parapet round its edge. */
    private void paintPlinth()
    {
        int last = LENGTH - 2;
        for (int v = 0; v <= last; v++)
        {
            for (int u = -PLINTH; u <= PLINTH; u++)
            {
                boolean edge = Math.abs(u) == PLINTH || v == 0 || v == last;
                float height = landAt(axis + u, forecourt + v);
                int land = Float.isNaN(height) ? -BELOW : Math.round(height) - level;
                for (int h = Math.max(-BELOW, Math.min(land - 2, -2)); h <= -2; h++)
                    set(u, v, h, edge ? ASHLAR : FILL);
                set(u, v, -1, edge ? ASHLAR : FLAGSTONE);
                boolean opening = v == 0 && Math.abs(u) <= PAVED_HALF;
                if (edge && !opening)
                    set(u, v, 0, ASHLAR);
            }
        }
    }
}
