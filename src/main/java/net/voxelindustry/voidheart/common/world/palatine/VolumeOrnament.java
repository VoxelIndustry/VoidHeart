package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Kind;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * The halls' ornament on the volumes of a {@link VolumePlan}, on walls and floors that run either way and meet at any height.
 * <p>
 * A gallery is vaulted in corbels stepping in across it, and a hall, court or loft corbelled in over its ceiling, each step's edge lit. Every wall is
 * dressed band by band, a band from each level one stands on up to the next one's deck or to the spring: a glyph frieze at its foot, a cornice of a
 * green torus, a frieze and a reeded gorge at its top, and between them bay after bay on a world grid, a panel sunk between reeded pilasters, pierced
 * by a battered opening under a glyph lintel and a carved frame, some glazed, or carved blind as a false door, a narrow light above. A bay is dressed
 * only where its wall is whole: no other space's shell nor any cut lies in it, so walls two spaces share, and the stretches round where one cuts through
 * another, stay plain stone. Some four-storey galleries hold a sealed door with its wicket.
 * <p>
 * Floors take the mosaic, a slate border and a green line, and galleries their lozenges and two lit lines; every deck's side is lit one under its top,
 * as a bridge's is. A gallery coming out into a tall space has sockets up the wall either side of its mouth and a green threshold. Halls have lines of
 * light up their inner corners and lamps on chains from the ceiling where nothing passes; wells and shafts are lit up their corners inside and out,
 * shafts girdled by friezes at every crossing, and a well that has room holds the armillary. Between the spaces, where a column is clear from the abyss
 * to the top, the lattice stands: piers, some with fins wound round them, some lit, some socketed, bundles of conduits and girders between the piers.
 * <p>
 * Laying a cell, whatever depends on other spaces is worked out only where it meets the cell, from the spaces gathered round it.
 */
final class VolumeOrnament
{
    static final int BAY = 16;
    private static final int DADO = 5;
    private static final int RECESS = 2;
    private static final double LIT_FRAME_SHARE = 0.3;
    private static final double FALSE_DOOR_SHARE = 0.18;
    private static final double SOCKET_DOOR_SHARE = 0.06;
    private static final double GLAZED_SHARE = 0.25;
    private static final int CORBELS = 8;
    private static final int CORBEL_INSET = 3;
    private static final int SOCKET_STEP = 6;

    /** The lattice's sites, on one grid for the world. */
    static final int PIER_GRID = 64;
    private static final double PIER_ODDS = 0.55;
    private static final double CONDUIT_ODDS = 0.2;
    private static final int[] PIER_SIZES = { 8, 12, 12, 16 };
    /** A bundle's three conduit tubes, each at its least corner from the site, and their size. */
    static final int[][] CONDUIT_TUBES = { { -5, -5 }, { 1, -5 }, { -2, 1 } };
    static final int CONDUIT_TUBE = 4;
    private static final int[] GIRDER_LEVELS = { -224, -96, 32, 160, 288 };
    private static final double GIRDER_ODDS = 0.35;
    private static final double FIN_ODDS = 0.35;
    private static final int FIN_PERIOD = 112;
    private static final double LIT_PIER_ODDS = 0.35;
    private static final double SOCKET_PIER_ODDS = 0.1;

    private static final int LAMP_GRID = 48;
    private static final double LAMP_ODDS = 0.4;
    /** Lamps keep this far from a hall's walls, clear of its tiers and their flights. */
    private static final int LAMP_INSET = 20;
    private static final double LIT_DECK_PIER_ODDS = 0.4;

    private static final long ARCADE_SALT = 0x6172636164655F76L;
    private static final long DOOR_SALT = 0x646F6F725F766F6CL;
    private static final long FRAME_SALT = 0x6672616D655F766FL;
    private static final long FIN_SALT = 0x66696E5F766F6C75L;
    private static final long GIRDER_SALT = 0x6769726465725F76L;
    private static final long LAMP_SALT = 0x6C616D705F766F6CL;
    private static final long DECK_PIER_SALT = 0x646B706965725F76L;

    private final VolumePlan plan;
    private final long seed;
    /** Every volume but the tiers, by where their shells reach. */
    private final PalatineVolumes.Index shells;

    VolumeOrnament(VolumePlan plan)
    {
        this.plan = plan;
        this.seed = plan.seed;
        shells = new PalatineVolumes.Index(plan.volumes.stream().filter(v -> v.kind() != Kind.TIER).toList(), WALL);
    }

    static int longAxis(Volume v)
    {
        return v.x1() - v.x0() >= v.z1() - v.z0() ? X : Z;
    }

    private static boolean gallery(Volume v)
    {
        return v.kind() == Kind.GALLERY || v.kind() == Kind.SCALA || v.kind() == Kind.PROCESSIONAL;
    }

    private static boolean room(Volume v)
    {
        return v.kind() == Kind.HALL || v.kind() == Kind.COURT || v.kind() == Kind.LOFT;
    }

    /** A space galleries come out into: a hall, court, loft, well or shaft. */
    private static boolean tall(Volume v)
    {
        return room(v) || v.kind() == Kind.WELL || v.kind() == Kind.SHAFT;
    }

    /** Whether another volume's shell, or a cut, lies anywhere in the box. */
    private boolean taken(Volume self, int x0, int y0, int z0, int x1, int y1, int z1)
    {
        if (shells.any(x0, z0, x1, z1, v -> !v.equals(self) && v.shellBottom() <= y1 && v.roof() >= y0))
            return true;
        for (var cut : plan.cutsNear(x0, z0, x1, z1))
        {
            if (cut.bottom() <= y1 && cut.top() >= y0)
                return true;
        }
        return false;
    }

    /** {@link #taken} for a box given along a wall running along {@code axis} and across it. */
    private boolean takenAlong(Volume self, int axis, int u0, int u1, int y0, int y1, int c0, int c1)
    {
        return axis == X ? taken(self, u0, y0, c0, u1, y1, c1) : taken(self, c0, y0, u0, c1, y1, u1);
    }

    /** A box given along a wall or gallery running along {@code axis}, and across it. */
    private static PlanBox box(int axis, int u0, int u1, int y0, int y1, int c0, int c1, PalatineMaterial material, int mode)
    {
        return axis == X ? PlanBox.of(u0, y0, c0, u1, y1, c1, material, mode) : PlanBox.of(c0, y0, u0, c1, y1, u1, material, mode);
    }

    private static void add(List<PlanBox> out, int axis, int u0, int u1, int y0, int y1, int c0, int c1, PalatineMaterial material, int mode)
    {
        if (u0 > u1 || y0 > y1 || c0 > c1)
            return;
        out.add(box(axis, u0, u1, y0, y1, c0, c1, material, mode));
    }

    /** The first and last block along a wall running along {@code axis} that the cell laid reaches, this far further out. */
    private int cellFrom(int axis, int reach)
    {
        return (axis == X ? plan.minX : plan.minZ) - reach;
    }

    private int cellTo(int axis, int reach)
    {
        return (axis == X ? plan.maxX : plan.maxZ) + reach;
    }

    // Vaults

    /** Where a volume's vault or corbelled ceiling springs, or just over its top if it has none. */
    int spring(Volume v)
    {
        return springOf(v);
    }

    static int springOf(Volume v)
    {
        int height = v.y1() - v.y0() + 1;
        if (gallery(v))
        {
            int axis = longAxis(v);
            int width = v.across1(axis) - v.across0(axis) + 1;
            int steps = Math.max(0, Math.min((width / 2 - 4) / 2, height / 8));
            return v.y0() + height - steps * 2;
        }
        if (room(v) && height > CORBELS * 2 + STOREY)
            return v.y1() + 1 - CORBELS * 2;
        return v.y1() + 1;
    }

    /**
     * The air a volume holds: a gallery's under a vault corbelled in across it two blocks a side every two rows, a hall's under a ceiling corbelled in
     * on all four sides, every step's edge lit.
     */
    void carve(Volume v, List<PlanBox> carving, List<PlanBox> detail)
    {
        int spring = spring(v);
        int foot = v.airBottom();
        if (spring > v.y1())
        {
            carving.add(PlanBox.of(v.x0(), foot, v.z0(), v.x1(), v.y1(), v.z1(), AIR));
        }
        else if (gallery(v))
        {
            carving.add(PlanBox.of(v.x0(), foot, v.z0(), v.x1(), spring - 1, v.z1(), AIR));
            int axis = longAxis(v);
            for (int step = 1; spring + (step - 1) * 2 <= v.y1(); step++)
            {
                int y = spring + (step - 1) * 2;
                add(carving, axis, v.along0(axis), v.along1(axis), y, Math.min(v.y1(), y + 1), v.across0(axis) + step * 2, v.across1(axis) - step * 2, AIR, PlanBox.SET);
            }
            int middle = (v.across0(axis) + v.across1(axis)) / 2;
            add(detail, axis, v.along0(axis), v.along1(axis), v.y1() + 1, v.y1() + 1, middle, middle + 1, LIGHT, PlanBox.INLAY);
        }
        else
        {
            carving.add(PlanBox.of(v.x0(), foot, v.z0(), v.x1(), spring - 1, v.z1(), AIR));
            for (int step = 1; step <= CORBELS; step++)
            {
                int inset = step * CORBEL_INSET;
                int y = spring + (step - 1) * 2;
                if (v.x0() + inset > v.x1() - inset || v.z0() + inset > v.z1() - inset)
                    break;
                carving.add(PlanBox.of(v.x0() + inset, y, v.z0() + inset, v.x1() - inset, y + 1, v.z1() - inset, AIR));
                VolumePlan.ring(detail, v.x0() + inset - 1, v.z0() + inset - 1, v.x1() - inset + 1, v.z1() - inset + 1, y, LIGHT, PlanBox.INLAY);
            }
        }
        if (v.kind() == Kind.WELL)
        {
            var shard = FallenShard.in(plan.seed, v);
            var confluence = shard == null ? Confluence.in(plan.seed, v) : null;
            if (shard != null)
            {
                shard.lay(carving, plan.minX, plan.minZ, plan.maxX, plan.maxZ);
                tierSpots(v, "shard", (int) Math.floor(shard.cy()));
            }
            else if (confluence != null)
            {
                confluence.lay(carving, detail, plan.minX, plan.minZ, plan.maxX, plan.maxZ);
                tierSpots(v, "confluence", confluence.cy());
            }
            else
                armillary(v, carving, detail);
        }
    }

    /**
     * A spot of a kind on each side of two of a well's tiers, to look across it from: its highest and its middle one, or the two nearest a height given
     * other than {@link Integer#MIN_VALUE}.
     */
    private void tierSpots(Volume v, String kind, int nearY)
    {
        var levels = plan.levelsOf(v);
        if (levels.isEmpty())
            return;
        var sorted = levels.stream().sorted().toList();
        int[] chosen = { sorted.get(sorted.size() - 1), sorted.get(sorted.size() / 2) };
        if (nearY != Integer.MIN_VALUE)
        {
            // The two tiers nearest the height it hangs at
            var nearest = levels.stream().sorted(Comparator.comparingInt(level -> Math.abs(level * STOREY - nearY))).toList();
            chosen = new int[] { nearest.get(0), nearest.get(Math.min(1, nearest.size() - 1)) };
        }
        int cx = (v.x0() + v.x1()) / 2;
        int cz = (v.z0() + v.z1()) / 2;
        int edge = VolumePlan.RIM / 2;
        for (int level : chosen)
        {
            int y = level * STOREY;
            int[][] sides = { { v.x0() + edge, cz }, { v.x1() - edge, cz }, { cx, v.z0() + edge }, { cx, v.z1() - edge } };
            for (int[] at : sides)
            {
                if (plan.near(at[0], at[1], at[0], at[1], 0))
                    plan.spots.add(new CellPlan.Spot(at[0], y, at[1], kind));
            }
        }
    }

    /**
     * Three rings of living metal in a well's middle, two standing across each other and one lying through them, a green line round each one's inside,
     * clear of its tiers. Every space carved after the well cuts its way through them, so only one no hall reaches holds them.
     */
    private void armillary(Volume v, List<PlanBox> carving, List<PlanBox> detail)
    {
        var levels = plan.levelsOf(v);
        int half = Math.min(v.x1() - v.x0() + 1, v.z1() - v.z0() + 1) / 2;
        double outer = half - VolumePlan.RIM - 2;
        double inner = outer - 5;
        if (levels.isEmpty() || inner < 8)
            return;
        int cx = (v.x0() + v.x1() + 1) / 2;
        int cz = (v.z0() + v.z1() + 1) / 2;
        int reach = (int) Math.ceil(outer) + 1;
        if (!plan.near(cx - reach, cz - reach, cx + reach, cz + reach, 0))
            return;
        int low = levels.stream().mapToInt(Integer::intValue).min().orElseThrow() * STOREY;
        int high = Math.min(v.y1() - 8, levels.stream().mapToInt(Integer::intValue).max().orElseThrow() * STOREY + STOREY);
        int cy = (low + high) / 2 + 8;
        for (var other : plan.shells.near(cx - reach, cz - reach, cx + reach, cz + reach))
        {
            boolean early = other.kind() == Kind.HALL || other.kind() == Kind.COURT || other.kind() == Kind.WELL;
            if (other != v && early && other.x0() <= cx + reach && other.x1() >= cx - reach && other.z0() <= cz + reach && other.z1() >= cz - reach
                    && other.bottom() <= cy + reach && other.y1() >= cy - reach)
                return;
        }
        for (var normal : PalatineForms.Normal.values())
        {
            PalatineForms.ring(carving, normal, cx, cy, cz, inner, outer, 5, METAL, PlanBox.SET);
            PalatineForms.ring(detail, normal, cx, cy, cz, inner, inner + 1, 1, LIGHT, PlanBox.INLAY);
        }
        plan.spots.add(new CellPlan.Spot(cx, cy, cz, "armillary"));
    }

    /** A ring of living metal round a loggia's gallery at its middle, clear of its walls and vault, a green circle on each face; every space cuts through it. None stands where it would rise through a threshold's road or before the Seat. */
    void threadRing(Volume v, int axis, List<PlanBox> frame)
    {
        int width = v.across1(axis) - v.across0(axis) + 1;
        int full = v.storeys() * STOREY + DECK;
        double inner = Math.hypot(width / 2.0 + WALL + 1, full / 2.0) + 3;
        double outer = inner + 5;
        int u = Math.floorDiv((v.along0(axis) + v.along1(axis)) / 2, BAY) * BAY + BAY / 2;
        int across = (v.across0(axis) + v.across1(axis) + 1) / 2;
        int cy = v.y0() - DECK + full / 2;
        var normal = axis == X ? PalatineForms.Normal.X : PalatineForms.Normal.Z;
        int cx = axis == X ? u : across;
        int cz = axis == X ? across : u;
        int reach = (int) Math.ceil(outer);
        var room = VolumePlan.slab(axis, u - 2, cy - reach, across - reach, u + 1, cy + reach, across + reach, METAL, PlanBox.SET);
        if (plan.beforeSeat(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ()))
            return;
        PalatineForms.ring(frame, normal, cx, cy, cz, inner, outer, 4, METAL, PlanBox.SET);
        for (int face : new int[] { -2, 1 })
            PalatineForms.ring(frame, normal, axis == X ? cx + face : cx, cy, axis == X ? cz : cz + face, inner + 2, inner + 3, 1, LIGHT, PlanBox.SET);
    }

    // Floors

    /**
     * A deck's mosaic and lines: a slate border and a green line inside it, along a gallery's sides only, round anything else; a gallery's lozenge every
     * third bay and its two lit lines; and every deck's sides lit one under its top, which shows where it hangs free.
     */
    void floor(Volume v, List<PlanBox> detail)
    {
        int y = v.y0() - 1;
        VolumePlan.ring(detail, v.x0(), v.z0(), v.x1(), v.z1(), y - 1, LIGHT, PlanBox.INLAY);
        if (gallery(v))
        {
            int axis = longAxis(v);
            int a0 = v.along0(axis);
            int a1 = v.along1(axis);
            int c0 = v.across0(axis);
            int c1 = v.across1(axis);
            add(detail, axis, a0, a1, y, y, c0, c0 + 1, MOSAIC_SLATE, PlanBox.DRESS_DECK);
            add(detail, axis, a0, a1, y, y, c0 + 2, c0 + 2, MOSAIC_GREEN, PlanBox.DRESS_DECK);
            add(detail, axis, a0, a1, y, y, c1 - 1, c1, MOSAIC_SLATE, PlanBox.DRESS_DECK);
            add(detail, axis, a0, a1, y, y, c1 - 2, c1 - 2, MOSAIC_GREEN, PlanBox.DRESS_DECK);
            int across = (c1 - c0 + 1) / 2 - 6;
            int middle = (c0 + c1) / 2;
            int first = Math.max(Math.ceilDiv(a0, BAY), Math.floorDiv(cellFrom(axis, BAY * 2), BAY));
            int last = Math.min(Math.floorDiv(a1, BAY), Math.floorDiv(cellTo(axis, BAY * 2), BAY));
            for (int bay = first; bay <= last && bay * BAY + BAY - 1 <= a1; bay++)
            {
                int centre = bay * BAY + BAY / 2;
                if (Math.floorMod(bay, 3) != 1 || centre - 14 < a0 || centre + 14 > a1)
                    continue;
                PalatineForms.lozenge(detail, axis, centre, middle, y, 13, across, MOSAIC_GREEN, PlanBox.DRESS_DECK);
                PalatineForms.lozenge(detail, axis, centre, middle, y, 11, across - 2, MOSAIC_SLATE, PlanBox.DRESS_DECK);
                PalatineForms.lozenge(detail, axis, centre, middle, y, 4, 3, MOSAIC_GREEN, PlanBox.DRESS_DECK);
            }
            add(detail, axis, a0, a1, y, y, c0 + 3, c0 + 3, LIGHT, PlanBox.INLAY);
            add(detail, axis, a0, a1, y, y, c1 - 3, c1 - 3, LIGHT, PlanBox.INLAY);
            add(detail, axis, a0, a1, y - 1, y - 1, c0 - WALL, c0 - WALL, LIGHT, PlanBox.INLAY);
            add(detail, axis, a0, a1, y - 1, y - 1, c1 + WALL, c1 + WALL, LIGHT, PlanBox.INLAY);
            return;
        }
        VolumePlan.ring(detail, v.x0(), v.z0(), v.x1(), v.z1(), y, MOSAIC_SLATE, PlanBox.DRESS_DECK);
        VolumePlan.ring(detail, v.x0() + 1, v.z0() + 1, v.x1() - 1, v.z1() - 1, y, MOSAIC_SLATE, PlanBox.DRESS_DECK);
        VolumePlan.ring(detail, v.x0() + 2, v.z0() + 2, v.x1() - 2, v.z1() - 2, y, MOSAIC_GREEN, PlanBox.DRESS_DECK);
    }

    /** A pier under a deck, its corners reeded, a band of glyphs under the deck and now and then a line of light up one face. */
    void deckPier(int x, int z, int bottom, int top, int half, List<PlanBox> detail)
    {
        if (top - bottom < 8)
            return;
        for (int sx : new int[] { -half, half - 2 })
        {
            for (int sz : new int[] { -half, half - 2 })
                detail.add(PlanBox.of(x + sx, bottom, z + sz, x + sx + 1, top - 4, z + sz + 1, REEDED, PlanBox.DRESS_STONE));
        }
        detail.add(PlanBox.of(x - half, top - 2, z - half, x + half - 1, top - 2, z + half - 1, GLYPH, PlanBox.DRESS_STONE));
        long hash = PalatineRandom.hash(seed, DECK_PIER_SALT, x, z);
        if (PalatineRandom.unit(hash) < LIT_DECK_PIER_ODDS)
        {
            int face = (int) Math.floorMod(hash >>> 8, 4L);
            int fx = face == 2 ? x - half : face == 3 ? x + half - 1 : x;
            int fz = face == 0 ? z - half : face == 1 ? z + half - 1 : z;
            detail.add(PlanBox.of(fx, bottom, fz, fx, top - 5, fz, LIGHT, PlanBox.INLAY));
        }
    }

    // Mouths

    /**
     * Where a gallery comes out through a tall space's wall: sockets up the wall's inner face either side of its mouth, two out from where its own walls
     * would stand, and a green threshold across the wall at its floor.
     *
     * @param slab which of the tall space's walls: 0 and 1 its low and high x, 2 and 3 its low and high z
     */
    void mouth(Volume a, Volume b, int slab, List<PlanBox> detail)
    {
        if (!tall(a) || !gallery(b))
            return;
        int axis = slab < 2 ? Z : X;
        int face = switch (slab)
        {
            case 0 -> a.x0() - 1;
            case 1 -> a.x1() + 1;
            case 2 -> a.z0() - 1;
            default -> a.z1() + 1;
        };
        int into = slab % 2 == 0 ? -1 : 1;
        int u0 = axis == Z ? b.z0() : b.x0();
        int u1 = axis == Z ? b.z1() : b.x1();
        int a0 = axis == Z ? a.z0() : a.x0();
        int a1 = axis == Z ? a.z1() : a.x1();
        int clear = b.y1() - b.y0() + 1;
        for (int u : new int[] { u0 - WALL - 2, u1 + WALL + 2 })
        {
            if (u < a0 || u > a1)
                continue;
            for (int y = b.y0() + 4; y < b.y0() + clear - 4; y += SOCKET_STEP)
            {
                if (y >= a.y0() && y <= a.y1())
                    add(detail, axis, u, u, y, y, face, face, SOCKET, PlanBox.INLAY);
            }
        }
        int outer = face + into * (WALL - 1);
        add(detail, axis, Math.max(u0, a0 - WALL), Math.min(u1, a1 + WALL), b.y0() - 1, b.y0() - 1, Math.min(face, outer), Math.max(face, outer), GREEN, PlanBox.INLAY);
    }

    // Walls

    /** The bands of a volume's walls, each from a level one stands on to under the next one's deck, or to its spring: {floor, top}. */
    private List<int[]> bands(Volume v)
    {
        var bands = new java.util.ArrayList<int[]>();
        int spring = spring(v);
        var levels = plan.levelsOf(v).stream().sorted().toList();
        if (levels.isEmpty())
        {
            if (v.floored())
                bands.add(new int[] { v.y0(), spring - 1 });
            return bands;
        }
        for (int k = 0; k < levels.size(); k++)
        {
            int floor = levels.get(k) * STOREY;
            int top = k + 1 < levels.size() ? levels.get(k + 1) * STOREY - DECK - 1 : spring - 1;
            if (top - floor >= 24)
                bands.add(new int[] { floor, top });
        }
        return bands;
    }

    /** Every wall of a space meeting the cell dressed, band by band; a gallery's long walls only, unless it opens as a loggia, and a shaft's none. */
    void walls(List<PlanBox> walls, List<PlanBox> detail)
    {
        for (var v : plan.volumes)
        {
            if (v.kind() == Kind.TIER || v.kind() == Kind.SHAFT || !plan.near(v, 0))
                continue;
            int[] sides;
            SealedDoor door = null;
            if (gallery(v))
            {
                if (plan.hasLoggia(v))
                    continue;
                sides = longAxis(v) == X ? new int[] { 2, 3 } : new int[] { 0, 1 };
                for (var placed : plan.doors)
                {
                    if (placed.gallery().equals(v))
                        door = placed;
                }
                if (door != null)
                    sealedDoor(door, walls, detail);
            }
            else
            {
                sides = new int[] { 0, 1, 2, 3 };
            }
            for (int[] band : bands(v))
            {
                for (int side : sides)
                    arcades(v, side, band[0], band[1], door, walls, detail);
            }
        }
    }

    /**
     * One band of one wall: the friezes and cornice along its whole face, and each bay where the wall is whole: a panel sunk between reeded pilasters,
     * pierced by a battered opening with a glyph lintel and a carved frame above it, some glazed, or carved as a false door; a narrow light above.
     *
     * @param side 0 and 1 the walls at the volume's low and high x, 2 and 3 at its low and high z
     */
    private void arcades(Volume v, int side, int floor, int top, SealedDoor door, List<PlanBox> walls, List<PlanBox> detail)
    {
        int axis = side < 2 ? Z : X;
        int u0 = axis == Z ? v.z0() : v.x0();
        int u1 = axis == Z ? v.z1() : v.x1();
        int face = switch (side)
        {
            case 0 -> v.x0() - 1;
            case 1 -> v.x1() + 1;
            case 2 -> v.z0() - 1;
            default -> v.z1() + 1;
        };
        int into = side % 2 == 0 ? -1 : 1;
        int outer = face + into * (WALL - 1);
        int wall0 = Math.min(face, outer);
        int wall1 = Math.max(face, outer);
        if (!plan.near(axis == X ? u0 : wall0, axis == X ? wall0 : u0, axis == X ? u1 : wall1, axis == X ? wall1 : u1, 0))
            return;
        int spring = top + 1;
        int rect = Math.clamp(Math.round((spring - floor) * 0.42F), 12, 40);
        int panelTop = spring - 6;
        add(detail, axis, u0, u1, floor + 3, floor + 3, face, face, GLYPH, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u1, spring - 4, spring - 4, face, face, GREEN, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u1, spring - 3, spring - 3, face, face, GLYPH, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u1, spring - 2, spring - 1, face, face, REEDED, PlanBox.DRESS_STONE);
        if (panelTop - floor < 20)
            return;
        int back = face + into * RECESS;
        // Behind the bay's recess, which is cut out of the wall's inner layers
        int pane = into > 0 ? wall1 - 1 : wall0 + 1;
        // What fills the space may cut into its own walls, as a sleepers' court's alcoves do, and the bays there give way to it
        var filling = plan.fillingOf(v);
        int first = Math.max(Math.ceilDiv(u0, BAY), Math.floorDiv(cellFrom(axis, BAY), BAY));
        int last = Math.min(Math.floorDiv(u1, BAY), Math.floorDiv(cellTo(axis, BAY), BAY));
        for (int bay = first; bay <= last && bay * BAY + BAY - 1 <= u1; bay++)
        {
            int b0 = bay * BAY;
            if (door != null && door.holdsBay(b0, side) || hidden(v, side, b0))
                continue;
            if (takenAlong(v, axis, b0 - 2, b0 + BAY + 1, floor - DECK, top, wall0, wall1))
                continue;
            if (filling != null && (axis == X ? filling.takes(b0 - 2, floor - DECK, wall0, b0 + BAY + 1, top, wall1)
                    : filling.takes(wall0, floor - DECK, b0 - 2, wall1, top, b0 + BAY + 1)))
                continue;
            add(walls, axis, b0 + 2, b0 + 13, floor + DADO, panelTop, Math.min(face, back - into), Math.max(face, back - into), AIR, PlanBox.SET);
            add(detail, axis, b0 - 2, b0 + 1, floor + DADO, panelTop, face, face, REEDED, PlanBox.DRESS_STONE);
            long hash = PalatineRandom.hash(seed, ARCADE_SALT, v.hash(), side, floor, bay);
            double roll = PalatineRandom.unit(hash);
            if (roll < FALSE_DOOR_SHARE)
            {
                falseDoor(axis, b0, floor, panelTop, back, roll < SOCKET_DOOR_SHARE, detail);
                continue;
            }
            boolean glazed = roll > 1 - GLAZED_SHARE;
            battered(walls, axis, b0 + 3, b0 + 12, floor + 1, floor + rect, wall0, wall1, glazed ? pane : null);
            if (!glazed && Math.floorMod(bay, 4) == 0)
                plan.spots.add(axis == X ? new CellPlan.Spot(b0 + 7, floor + 1, outer, "arcade") : new CellPlan.Spot(outer, floor + 1, b0 + 7, "arcade"));
            int lintel = floor + rect + 1;
            add(detail, axis, b0 + 3, b0 + 12, lintel, lintel, back, back, GLYPH, PlanBox.DRESS_STONE);
            boolean lit = PalatineRandom.unit(PalatineRandom.hash(hash, 1)) < LIT_FRAME_SHARE;
            frameAlong(detail, axis, b0 + 4, b0 + 11, lintel + 3, panelTop - 2, back, lit ? CARVED : CARVED_DARK);
            int lightBottom = spring - 10;
            if (lightBottom > floor + rect + 12)
                battered(walls, axis, b0 + 7, b0 + 8, lightBottom, spring - 3, wall0, wall1, pane);
        }
    }

    /** Whether a colossus or a reliquary stands before this bay of a wall, which then stays plain behind it. */
    private boolean hidden(Volume v, int side, int b0)
    {
        if (v.kind() == Kind.PROCESSIONAL)
        {
            for (var colossus : plan.colossi)
            {
                if (colossus.processional() == v && (colossus.axis() == X ? 2 : 0) + colossus.side() == side && colossus.hides(b0, BAY))
                    return true;
            }
        }
        else if (v.kind() == Kind.BAY)
        {
            for (var reliquary : plan.reliquaries)
            {
                if (reliquary.bay() == v && reliquary.backSide() == side && reliquary.hides(b0, BAY))
                    return true;
            }
        }
        return false;
    }

    // Reliquaries

    /**
     * The reliquary the key draws into a bay, at the middle of its back wall, or null: only a bay that runs long enough and reaches back far enough,
     * level with the gallery it opens off, where no other space's shell nor any cut takes its room, from its floor to the bay's roof.
     */
    Reliquary reliquary(Volume bay)
    {
        if (!Reliquary.drawn(seed, bay))
            return null;
        int axis = longAxis(bay);
        if (bay.along1(axis) - bay.along0(axis) + 1 < Reliquary.LEAST_LENGTH || bay.across1(axis) - bay.across0(axis) + 1 < Reliquary.LEAST_DEPTH + WALL)
            return null;
        // The gallery it opens off overlaps its mouth's edge, at its own floor
        int middle = Math.floorDiv(bay.along0(axis) + bay.along1(axis) + 1, 2);
        int open = 0;
        for (int side = -1; side <= 1; side += 2)
        {
            int across = side < 0 ? bay.across0(axis) : bay.across1(axis);
            int x = axis == X ? middle : across;
            int z = axis == X ? across : middle;
            if (shells.any(x, z, x, z, v -> v != bay && (v.kind() == Kind.GALLERY || v.kind() == Kind.SCALA) && v.holds(x, z) && v.y0() == bay.y0()))
                open = open == 0 ? side : 2;
        }
        if (open != -1 && open != 1)
            return null;
        int out = -open;
        int back = open < 0 ? bay.across1(axis) : bay.across0(axis);
        var reliquary = new Reliquary(bay, axis, back, out, middle);
        // No other space's air or deck in its room, from its floor to the bay's ceiling and out through the back wall, so nothing hangs over it nor any
        // pier stands in it; a space beyond the back wall shares the wall's outer layer, which the niche leaves whole, and leaves it undressed
        int[] room = reliquary.room();
        int y0 = bay.y0() - DECK;
        int y1 = bay.roof();
        if (shells.any(room[0], room[2], room[3], room[5], v -> !v.equals(bay) && v.x0() <= room[3] && v.x1() >= room[0] && v.z0() <= room[5] && v.z1() >= room[2]
                && v.bottom() <= y1 && v.y1() >= y0))
            return null;
        for (var cut : plan.cutsNear(room[0], room[2], room[3], room[5]))
        {
            if (cut.bottom() <= y1 && cut.top() >= y0)
                return null;
        }
        return reliquary;
    }

    /** A blind bay carved as a false door: nested frames, the outer dark and the inner lit, a column of glyphs down its middle and now and then a socket. */
    private static void falseDoor(int axis, int b0, int floor, int panelTop, int back, boolean socket, List<PlanBox> detail)
    {
        frameAlong(detail, axis, b0 + 3, b0 + 12, floor + DADO + 1, panelTop - 1, back, CARVED_DARK);
        frameAlong(detail, axis, b0 + 5, b0 + 10, floor + DADO + 4, panelTop - 4, back, CARVED);
        add(detail, axis, b0 + 7, b0 + 8, floor + DADO + 6, panelTop - 6, back, back, GLYPH, PlanBox.DRESS_STONE);
        if (socket)
        {
            int middle = (floor + DADO + panelTop) / 2;
            add(detail, axis, b0 + 7, b0 + 8, middle, middle + 1, back, back, SOCKET, PlanBox.DRESS_STONE);
        }
    }

    private static void frameAlong(List<PlanBox> detail, int axis, int u0, int u1, int y0, int y1, int c, PalatineMaterial band)
    {
        if (u1 - u0 < 2 || y1 - y0 < 2)
            return;
        add(detail, axis, u0, u1, y0, y0, c, c, band, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u1, y1, y1, c, c, band, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u0, y0, y1, c, c, band, PlanBox.DRESS_STONE);
        add(detail, axis, u1, u1, y0, y1, c, c, band, PlanBox.DRESS_STONE);
    }

    private static void frameOpen(List<PlanBox> detail, int axis, int u0, int u1, int y0, int y1, int c, PalatineMaterial band)
    {
        add(detail, axis, u0, u1, y1, y1, c, c, band, PlanBox.DRESS_STONE);
        add(detail, axis, u0, u0, y0, y1, c, c, band, PlanBox.DRESS_STONE);
        add(detail, axis, u1, u1, y0, y1, c, c, band, PlanBox.DRESS_STONE);
    }

    /** An opening through a wall whose jambs lean in a block a side each third of its height; glazed, a pane in the wall's middle. */
    private static void battered(List<PlanBox> walls, int axis, int u0, int u1, int y0, int y1, int wall0, int wall1, @Nullable Integer pane)
    {
        int step = Math.max(1, Math.ceilDiv(y1 - y0 + 1, 3));
        for (int y = y0; y <= y1; y += step)
        {
            int inset = (y - y0) / step;
            int su0 = u0 + inset;
            int su1 = u1 - inset;
            int top = Math.min(y1, y + step - 1);
            if (su0 > su1)
                break;
            if (pane != null)
            {
                add(walls, axis, su0, su1, y, top, pane, pane, GLASS, PlanBox.INLAY);
                add(walls, axis, su0, su1, y, top, wall0, pane - 1, AIR, PlanBox.SET);
                add(walls, axis, su0, su1, y, top, pane + 1, wall1, AIR, PlanBox.SET);
            }
            else
            {
                add(walls, axis, su0, su1, y, top, wall0, wall1, AIR, PlanBox.SET);
            }
        }
    }

    // Sealed doors

    /** The sealed door a gallery four storeys high holds in a long wall, on the stretch of either wall nearest its middle that is whole, or null. */
    SealedDoor door(Volume v)
    {
        if (v.kind() != Kind.GALLERY || v.storeys() < SealedDoor.STOREYS || plan.hasLoggia(v))
            return null;
        var random = new PalatineRandom(seed, DOOR_SALT, v.hash());
        int axis = longAxis(v);
        int floor = v.y0();
        int top = floor + SealedDoor.HEIGHT + 8;
        if (top > spring(v) - 6)
            return null;
        int centre = Math.round((v.along0(axis) + v.along1(axis) + 1) / 2f / BAY) * BAY;
        int first = random.nextInt(2);
        // From the gallery's middle outward, bay by bay, the first stretch of either wall that is whole
        for (int step = 0; ; step++)
        {
            boolean inside = false;
            for (int sense : step == 0 ? new int[] { 1 } : new int[] { 1, -1 })
            {
                int middle = centre + sense * step * BAY;
                if (middle - SealedDoor.HALF_SPAN - 2 < v.along0(axis) || middle + SealedDoor.HALF_SPAN + 1 > v.along1(axis))
                    continue;
                inside = true;
                for (int k = 0; k < 2; k++)
                {
                    int low = (first + k) % 2;
                    var door = doorAt(v, axis, low, middle);
                    if (fits(door))
                        return door;
                }
            }
            if (!inside)
                return null;
        }
    }

    private static SealedDoor doorAt(Volume v, int axis, int low, int middle)
    {
        int face = low == 0 ? v.across0(axis) - 1 : v.across1(axis) + 1;
        int into = low == 0 ? -1 : 1;
        return new SealedDoor(v, axis, (axis == X ? 2 : 0) + low, face, into, middle, v.y0());
    }

    /** Whether a sealed door's stretch of wall is whole: no other space's shell nor any cut lies in it. */
    boolean fits(SealedDoor door)
    {
        var v = door.gallery();
        int outer = door.face() + door.into() * (WALL - 1);
        int top = door.floor() + SealedDoor.HEIGHT + 8;
        return !takenAlong(v, door.axis(), door.middle() - SealedDoor.HALF_SPAN - 2, door.middle() + SealedDoor.HALF_SPAN + 1, door.floor() - DECK, top,
                Math.min(door.face(), outer), Math.max(door.face(), outer));
    }

    /**
     * The sealed door: in the wall's face, jambs and a lintel of living metal, a glyph frieze over them round a socket, and two carved frames round all, a
     * green threshold at their foot; one layer back the leaves, light round them and down their seam, a column of glyphs on each; at the foot of the low
     * leaf a wicket of 2 by 3, set back one layer more in a lit frame.
     */
    private void sealedDoor(SealedDoor door, List<PlanBox> walls, List<PlanBox> detail)
    {
        int axis = door.axis();
        int m = door.middle();
        int f = door.floor();
        int face = door.face();
        int leaves = door.leaves();
        int half = SealedDoor.HALF_LEAVES;
        int top = f + SealedDoor.HEIGHT;
        int b0 = m - SealedDoor.HALF_SPAN;
        add(detail, axis, b0 - 2, b0 + 1, f + DADO, spring(door.gallery()) - 6, face, face, REEDED, PlanBox.DRESS_STONE);
        add(walls, axis, m - half - 1, m + half, f, top, face, face, AIR, PlanBox.SET);
        add(detail, axis, m - half - 1, m + half, f - 1, f - 1, face, face, GREEN, PlanBox.SET);
        add(detail, axis, m - half, m + half - 1, f, top - 1, leaves, leaves, METAL, PlanBox.SET);
        add(detail, axis, m - half - 1, m - half - 1, f, top, leaves, leaves, LIGHT, PlanBox.SET);
        add(detail, axis, m + half, m + half, f, top, leaves, leaves, LIGHT, PlanBox.SET);
        add(detail, axis, m - half - 1, m + half, top, top, leaves, leaves, LIGHT, PlanBox.SET);
        add(detail, axis, m - 1, m, f, top - 2, leaves, leaves, LIGHT, PlanBox.SET);
        add(detail, axis, m - half / 2 - 1, m - half / 2 - 1, f + 24, f + 79, leaves, leaves, GLYPH, PlanBox.SET);
        add(detail, axis, m + half / 2, m + half / 2, f + 24, f + 79, leaves, leaves, GLYPH, PlanBox.SET);
        int w0 = door.wicketU();
        int w1 = w0 + SealedDoor.WICKET_WIDE - 1;
        int wickTop = f + SealedDoor.WICKET_HIGH - 1;
        add(detail, axis, w0, w1, f, wickTop, leaves, leaves, AIR, PlanBox.SET);
        add(detail, axis, w0, w1, f, wickTop, leaves + door.into(), leaves + door.into(), METAL, PlanBox.SET);
        add(detail, axis, w0 - 1, w0 - 1, f, wickTop + 1, leaves, leaves, CARVED, PlanBox.SET);
        add(detail, axis, w1 + 1, w1 + 1, f, wickTop + 1, leaves, leaves, CARVED, PlanBox.SET);
        add(detail, axis, w0 - 1, w1 + 1, wickTop + 1, wickTop + 1, leaves, leaves, CARVED, PlanBox.SET);
        // Two attendants beside the wicket, their backs to the leaf it is cut in, three times its height
        for (int u : new int[] { w0 - 3, w1 + 3 })
        {
            var sleeper = axis == X ? new Sleeper(u, f, face - door.into(), 0, -door.into(), true) : new Sleeper(face - door.into(), f, u, -door.into(), 0, true);
            add(detail, axis, u - Sleeper.ASIDE, u + Sleeper.ASIDE, f, f + Sleeper.ROBE - 1, Math.min(face, face - door.into()), Math.max(face, face - door.into()), METAL, PlanBox.SET);
            add(detail, axis, u, u, f + Sleeper.ROBE, f + Sleeper.HEIGHT - 1, Math.min(face, face - door.into()), Math.max(face, face - door.into()), METAL, PlanBox.SET);
            plan.sleepers.add(sleeper);
        }
        add(detail, axis, m - half - 3, m - half - 2, f, top + 2, face, face, METAL, PlanBox.SET);
        add(detail, axis, m + half + 1, m + half + 2, f, top + 2, face, face, METAL, PlanBox.SET);
        add(detail, axis, m - half - 3, m + half + 2, top + 1, top + 2, face, face, METAL, PlanBox.SET);
        add(detail, axis, m - 1, m, top + 3, top + 4, face, face, SOCKET, PlanBox.DRESS_STONE);
        add(detail, axis, m - half, m + half - 1, top + 3, top + 4, face, face, GLYPH, PlanBox.DRESS_STONE);
        frameOpen(detail, axis, m - half - 4, m + half + 3, f, top + 6, face, CARVED);
        frameOpen(detail, axis, m - half - 6, m + half + 5, f, top + 8, face, CARVED_DARK);
        var g = door.gallery();
        int across = door.into() < 0 ? g.across1(axis) - 2 : g.across0(axis) + 2;
        plan.spots.add(axis == X ? new CellPlan.Spot(m, f, across, "door") : new CellPlan.Spot(across, f, m, "door"));
    }

    // Halls, wells and shafts

    /** Lines of light up the inner corners of halls, wells and shafts, and up a well's and a shaft's outer corners; friezes round a shaft at every crossing; lamps in halls. */
    void rooms(List<PlanBox> detail)
    {
        for (var v : plan.volumes)
        {
            if (!tall(v) || !plan.near(v, 0))
                continue;
            int spring = spring(v);
            boolean open = v.kind() == Kind.WELL || v.kind() == Kind.SHAFT;
            var levels = plan.levelsOf(v);
            int lowestFloor = open ? Palatine.MIN_Y : levels.isEmpty() ? v.y0() : Math.min(v.y0(), levels.stream().mapToInt(Integer::intValue).min().orElseThrow() * STOREY);
            int lowest = v.floored() ? lowestFloor : Palatine.MIN_Y;
            for (int sx = 0; sx < 2; sx++)
            {
                for (int sz = 0; sz < 2; sz++)
                {
                    int x = sx == 0 ? v.x0() : v.x1();
                    int z = sz == 0 ? v.z0() : v.z1();
                    int ox = sx == 0 ? -1 : 1;
                    int oz = sz == 0 ? -1 : 1;
                    detail.add(PlanBox.of(x + ox, lowest, z, x + ox, spring - 1, z, LIGHT, PlanBox.INLAY));
                    detail.add(PlanBox.of(x, lowest, z + oz, x, spring - 1, z + oz, LIGHT, PlanBox.INLAY));
                    if (open)
                        detail.add(PlanBox.of(x + ox * WALL, Palatine.MIN_Y, z + oz * WALL, x + ox * WALL, v.roof(), z + oz * WALL, LIGHT, PlanBox.INLAY));
                }
            }
            if (v.kind() == Kind.SHAFT)
            {
                for (int level : levels)
                    VolumePlan.ring(detail, v.x0() - 1, v.z0() - 1, v.x1() + 1, v.z1() + 1, level * STOREY + 3, GLYPH, PlanBox.DRESS_STONE);
            }
            if (room(v) && plan.interiorOf(v) == null)
                lamps(v, spring, lowestFloor, detail);
        }
    }

    /** In a hall, a lamp hung on a chain from the ceiling here and there where nothing passes: a cap of living metal over a cube of light. */
    private void lamps(Volume v, int spring, int lowest, List<PlanBox> detail)
    {
        int low = lowest + 40;
        int high = spring - 24;
        if (high < low)
            return;
        int offset = LAMP_GRID / 2;
        int fromX = Math.max(v.x0() + LAMP_INSET, plan.minX - 2);
        int fromZ = Math.max(v.z0() + LAMP_INSET, plan.minZ - 2);
        int toX = Math.min(v.x1() - LAMP_INSET, plan.maxX + 2);
        int toZ = Math.min(v.z1() - LAMP_INSET, plan.maxZ + 2);
        for (int x = Math.ceilDiv(fromX - offset, LAMP_GRID) * LAMP_GRID + offset; x <= toX; x += LAMP_GRID)
        {
            for (int z = Math.ceilDiv(fromZ - offset, LAMP_GRID) * LAMP_GRID + offset; z <= toZ; z += LAMP_GRID)
            {
                var random = new PalatineRandom(seed, LAMP_SALT, x, z);
                if (!random.chance(LAMP_ODDS))
                    continue;
                int lamp = random.between(low, high);
                if (taken(v, x - 1, lamp - 4, z - 1, x + 1, v.y1(), z + 1) || underFlight(x, z, lamp - 4))
                    continue;
                detail.add(PlanBox.of(x, lamp + 1, z, x, v.y1(), z, METAL));
                detail.add(PlanBox.of(x - 1, lamp, z - 1, x + 1, lamp, z + 1, METAL));
                detail.add(PlanBox.of(x - 1, lamp - 3, z - 1, x + 1, lamp - 1, z + 1, LIGHT));
                detail.add(PlanBox.of(x, lamp - 4, z, x, lamp - 4, z, METAL));
            }
        }
    }

    /** Whether a flight climbs anywhere near the column over this height. */
    private boolean underFlight(int x, int z, int y)
    {
        for (var flight : plan.flights)
        {
            int ex = flight.treadX(flight.rise() - 1, flight.width() - 1);
            int ez = flight.treadZ(flight.rise() - 1, flight.width() - 1);
            int x0 = Math.min(flight.x(), ex) - 3;
            int x1 = Math.max(flight.x(), ex) + 3;
            int z0 = Math.min(flight.z(), ez) - 3;
            int z1 = Math.max(flight.z(), ez) + 3;
            if (x >= x0 && x <= x1 && z >= z0 && z <= z1 && flight.y() + flight.rise() + 4 >= y)
                return true;
        }
        return false;
    }

    // The lattice

    /** Whether the lattice's sites this far east lie past the halls' end. */
    private static boolean pastHalls(int a)
    {
        return PalatineReserve.past((a + 1) * PIER_GRID);
    }

    /** Whether a lattice site rolls a bundle of conduits, which stands there unless a space or a cut takes its column. */
    static boolean conduitsDrawn(long key, int a, int b)
    {
        var random = new PalatineRandom(key, FRAME_SALT, a, b);
        if (pastHalls(a) || !random.chance(PIER_ODDS))
            return false;
        random.nextInt(PIER_SIZES.length);
        return random.chance(CONDUIT_ODDS);
    }

    /**
     * The lattice between the spaces round the cell: at each site of a world grid, by chance, a pier from the abyss to the top or a bundle of conduits,
     * wherever its whole column is clear of every space and cut; girders between neighbouring piers at a few heights, where nothing lies in their way.
     */
    /**
     * How far round the lattice's site at a grid square its pier or bundle of conduits would reach, were the column clear of every space, or 0 if the
     * site holds neither.
     */
    static int latticeReach(long seed, int a, int b)
    {
        var random = new PalatineRandom(seed, FRAME_SALT, a, b);
        if (pastHalls(a) || !random.chance(PIER_ODDS))
            return 0;
        int size = PIER_SIZES[random.nextInt(PIER_SIZES.length)];
        return random.chance(CONDUIT_ODDS) ? 7 : size / 2 + 6;
    }

    void lattice(List<PlanBox> frame)
    {
        // Sites a girder from the cell's own could reach are measured, the piers themselves only laid where they meet the cell
        var sizes = new Long2IntOpenHashMap();
        int a0 = Math.floorDiv(plan.minX, PIER_GRID) - 2;
        int a1 = Math.floorDiv(plan.maxX, PIER_GRID) + 2;
        int b0 = Math.floorDiv(plan.minZ, PIER_GRID) - 2;
        int b1 = Math.floorDiv(plan.maxZ, PIER_GRID) + 2;
        for (int b = b0; b <= b1; b++)
        {
            for (int a = a0; a <= a1; a++)
            {
                var random = new PalatineRandom(seed, FRAME_SALT, a, b);
                if (pastHalls(a) || !random.chance(PIER_ODDS))
                    continue;
                int size = PIER_SIZES[random.nextInt(PIER_SIZES.length)];
                boolean conduit = random.chance(CONDUIT_ODDS);
                int x = a * PIER_GRID + PIER_GRID / 2;
                int z = b * PIER_GRID + PIER_GRID / 2;
                int reach = conduit ? 7 : size / 2 + 6;
                if (taken(null, x - reach, Palatine.MIN_Y, z - reach, x + reach - 1, Palatine.MAX_Y, z + reach - 1) || plan.onBalcony(x - reach, z - reach, x + reach - 1, z + reach - 1, 0)
                        || plan.beforeSeat(x - reach, Palatine.MIN_Y, z - reach, x + reach - 1, Palatine.MAX_Y, z + reach - 1))
                    continue;
                sizes.put(key(a, b), conduit ? -1 : size);
                if (!plan.near(x - reach, z - reach, x + reach, z + reach, 0))
                    continue;
                if (conduit)
                    conduits(frame, x, z);
                else
                    pier(frame, x, z, size, random);
            }
        }
        for (int b = b0; b <= b1; b++)
        {
            for (int a = a0; a <= a1; a++)
            {
                int size = sizes.getOrDefault(key(a, b), 0);
                if (size <= 0)
                    continue;
                int x = a * PIER_GRID + PIER_GRID / 2;
                int z = b * PIER_GRID + PIER_GRID / 2;
                for (int along = 0; along < 2; along++)
                {
                    int other = sizes.getOrDefault(along == 0 ? key(a + 1, b) : key(a, b + 1), 0);
                    if (other <= 0)
                        continue;
                    for (int level : GIRDER_LEVELS)
                    {
                        if (PalatineRandom.unit(PalatineRandom.hash(seed, GIRDER_SALT, a, b, level, along)) >= GIRDER_ODDS)
                            continue;
                        var girder = along == 0
                                ? PlanBox.of(x + size / 2, level, z - 2, x + PIER_GRID - other / 2 - 1, level + 3, z + 1, STONE)
                                : PlanBox.of(x - 2, level, z + size / 2, x + 1, level + 3, z + PIER_GRID - other / 2 - 1, STONE);
                        if (plan.near(girder.minX(), girder.minZ(), girder.maxX(), girder.maxZ(), 0)
                                && !taken(null, girder.minX() - 1, girder.minY() - 1, girder.minZ() - 1, girder.maxX() + 1, girder.maxY() + 1, girder.maxZ() + 1)
                                && !plan.onBalcony(girder.minX(), girder.minZ(), girder.maxX(), girder.maxZ(), 1)
                                && !plan.beforeSeat(girder.minX(), girder.minY(), girder.minZ(), girder.maxX(), girder.maxY(), girder.maxZ()))
                            frame.add(girder);
                    }
                }
            }
        }
    }

    private static long key(int a, int b)
    {
        return ((long) a << 32) ^ (b & 0xFFFFFFFFL);
    }

    /** A pier: now and then two fins wound round it with lit edges, a line of light up a face, or sockets up one. */
    private void pier(List<PlanBox> frame, int x, int z, int size, PalatineRandom random)
    {
        int half = size / 2;
        frame.add(PlanBox.of(x - half, Palatine.MIN_Y, z - half, x + half - 1, Palatine.MAX_Y, z + half - 1, STONE));
        if (PalatineRandom.unit(PalatineRandom.hash(seed, FIN_SALT, x, z)) < FIN_ODDS)
        {
            double phase = PalatineRandom.unit(PalatineRandom.hash(seed, FIN_SALT, z, x));
            for (double turn : new double[] { phase, phase + 0.5 })
                PalatineForms.fin(frame, frame, x, z, half, 4, 3, FIN_PERIOD, turn, Palatine.MIN_Y, Palatine.MAX_Y, STONE, LIGHT, PlanBox.SET);
        }
        if (random.chance(LIT_PIER_ODDS))
        {
            int face = random.nextInt(4);
            int fx = face == 2 ? x - half : face == 3 ? x + half - 1 : x;
            int fz = face == 0 ? z - half : face == 1 ? z + half - 1 : z;
            frame.add(PlanBox.of(fx, Palatine.MIN_Y, fz, fx, Palatine.MAX_Y, fz, LIGHT));
        }
        if (random.chance(SOCKET_PIER_ODDS))
        {
            for (int y = -64; y <= 192; y += 8)
                frame.add(PlanBox.of(x - half, y, z, x - half, y, z, SOCKET));
        }
    }

    private static void conduits(List<PlanBox> frame, int x, int z)
    {
        for (int[] tube : CONDUIT_TUBES)
        {
            int tx = x + tube[0];
            int tz = z + tube[1];
            frame.add(PlanBox.of(tx, Palatine.MIN_Y, tz, tx + CONDUIT_TUBE - 1, Palatine.MAX_Y, tz + CONDUIT_TUBE - 1, CONDUIT));
            frame.add(PlanBox.of(tx + 1, Palatine.MIN_Y, tz + 1, tx + 2, Palatine.MAX_Y, tz + 2, LIGHT));
        }
    }
}
