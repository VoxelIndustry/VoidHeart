package net.voxelindustry.voidheart.common.world.palatine;

import it.unimi.dsi.fastutil.ints.IntRBTreeSet;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * Lays out one node's cell in passes, each written over the ones before: the frame, the galleries' shells, their interiors carved out, their openings, the well's void, then decks, terraces and flights laid back over what the carving took, and last the inlaid light and sockets. Carving lets galleries cross at any heights: whichever passes through another opens its walls and keeps its own floor as a bridge.
 */
final class CellPlanner
{
    private static final int FRAME = 0;
    private static final int SHELL = 1;
    private static final int INTERIOR = 2;
    private static final int OPENING = 3;
    private static final int VOID = 4;
    private static final int DECKS = 5;
    private static final int TERRACES = 6;
    private static final int FLIGHTS = 7;
    private static final int DETAIL = 8;
    private static final int PASSES = 9;

    private static final long BRIDGE_SALT = 0x6272696467654C6EL;
    private static final long BAY_SALT = 0x6261794B696E6453L;
    private static final long WELL_SALT = 0x77656C6C53686170L;
    private static final long PIER_SALT = 0x706965725369746EL;
    private static final long GIRDER_SALT = 0x6769726465724C76L;
    private static final long STAIR_SALT = 0x7374616972536964L;

    /** Arcade bays repeat on this pitch along every gallery, on one grid for the world, so facing walls line up. */
    private static final int BAY = 16;
    private static final int RING = 8;
    private static final int TERRACE = 12;
    private static final int STRIP = 4;
    private static final int BRIDGE_HALF = 4;
    private static final int LANDING = 8;
    private static final int GIANT_STEP = 4;
    private static final int SERVANTS_STAIR = 3;
    private static final int KEEL = 32;
    /** Piers stand on a lattice of this pitch for the world, one site in the middle of each square. */
    public static final int PIER_GRID = 64;
    /** A bundle's three conduit tubes, each four blocks square with a core of light two square, by their least corner from the site. */
    public static final int[][] CONDUIT_TUBES = { { -5, -5 }, { 1, -5 }, { -2, 1 } };
    public static final int CONDUIT_TUBE = 4;
    private static final int[] PIER_SIZES = { 8, 12, 12, 16 };
    private static final int[] GIRDER_LEVELS = { -224, -96, 32, 160, 288 };
    private static final int QUADRANT = Palatine.BAND + 8;
    private static final int SOCKET_STEP = 6;
    /** A wall's frieze runs at floor + 3; its panels and pilasters start above it. */
    private static final int DADO = 5;
    /** How deep a bay's panel is sunk into its wall. */
    private static final int RECESS = 2;
    /** Where a nave's pylon gates stand from its middle, along each lane. */
    private static final int GATE = 96;
    private static final int GATE_HALF = 6;
    private static final int TOWER = 16;
    /** How far a loggia reaches either side of its span's middle. */
    private static final int LOGGIA_HALF = 72;
    private static final double LOGGIA_SHARE = 0.5;
    private static final long LOGGIA_SALT = 0x6C6F67676961536EL;
    private static final long FIN_SALT = 0x66696E5370697261L;
    /** How many bays' frames carry the light; the rest are cut dark, waiting for it. */
    private static final double LIT_FRAME_SHARE = 0.3;
    private static final int FIN_PERIOD = 112;

    private final long seed;
    private final NodePos node;
    private final NodeKind kind;
    private final List<Lane> rows;
    private final List<Lane> columns;
    private final List<List<PlanBox>> passes = new ArrayList<>();
    private final List<CellPlan.Spot> spots = new ArrayList<>();
    private final List<CellPlan.Flight> flights = new ArrayList<>();
    private final PalatineRandom random;
    private CellPlan.WellShape well;
    /** The Carceri's lattice, or null at another kind of node. */
    private Carceri carceri;
    private Hypostyle hypostyle;
    private Audience audience;
    /** What is flown across the well, its lanes' bridges first, so nothing else is flown into them. */
    private final List<Walk> flown = new ArrayList<>();
    /** Bridges across the voids round this node, so no girder is set across them. */
    private final List<Walk> quadrantWalks = new ArrayList<>();

    private CellPlanner(long seed, NodePos node)
    {
        this.seed = seed;
        this.node = node;
        kind = NodeKind.at(node);
        rows = Lanes.of(seed, Lane.Axis.X, node.j());
        columns = Lanes.of(seed, Lane.Axis.Z, node.i());
        random = new PalatineRandom(seed, WELL_SALT, node.i(), node.j());
        for (int pass = 0; pass < PASSES; pass++)
            passes.add(new ArrayList<>());
    }

    static CellPlan plan(long seed, NodePos node)
    {
        return new CellPlanner(seed, node).build();
    }

    private CellPlan build()
    {
        if (kind == NodeKind.WELL)
            well();
        if (kind == NodeKind.CARCERI)
            carceri();
        if (kind == NodeKind.HYPOSTYLE)
            hypostyle();
        if (kind == NodeKind.AUDIENCE)
            audience();
        for (var lane : rows)
            gallery(lane);
        for (var lane : columns)
            gallery(lane);
        if (kind == NodeKind.NAVE)
        {
            for (var lane : rows)
                gates(lane, rows);
            for (var lane : columns)
                gates(lane, columns);
            ziggurats();
        }
        quadrants();
        frame();
        if (kind == NodeKind.NAVE)
            crossingSpots();

        var boxes = new ArrayList<PlanBox>();
        for (var pass : passes)
        {
            for (var box : pass)
            {
                var clipped = box.clip(node.minX(), node.minZ(), node.maxX(), node.maxZ());
                if (clipped != null)
                    boxes.add(clipped);
            }
        }
        var inside = spots.stream().filter(spot -> spot.x() >= node.minX() && spot.x() <= node.maxX() && spot.z() >= node.minZ() && spot.z() <= node.maxZ()).toList();
        return new CellPlan(node, kind, boxes, inside, flights, well);
    }

    private void add(int pass, PlanBox box)
    {
        passes.get(pass).add(box);
    }

    /** A box in a lane's own terms, u along it and v across it. */
    private void box(int pass, Lane.Axis axis, int u0, int u1, int y0, int y1, int v0, int v1, PalatineMaterial material, boolean inlay)
    {
        box(pass, axis, u0, u1, y0, y1, v0, v1, material, inlay ? PlanBox.INLAY : PlanBox.SET);
    }

    private void box(int pass, Lane.Axis axis, int u0, int u1, int y0, int y1, int v0, int v1, PalatineMaterial material, int mode)
    {
        if (u0 > u1 || v0 > v1 || y0 > y1)
            return;
        if (axis == Lane.Axis.X)
            add(pass, PlanBox.of(u0, y0, v0, u1, y1, v1, material, mode));
        else
            add(pass, PlanBox.of(v0, y0, u0, v1, y1, u1, material, mode));
    }

    private void box(int pass, Lane.Axis axis, int u0, int u1, int y0, int y1, int v0, int v1, PalatineMaterial material)
    {
        box(pass, axis, u0, u1, y0, y1, v0, v1, material, false);
    }

    private static int nodeAlong(Lane lane, NodePos node)
    {
        return lane.axis() == Lane.Axis.X ? node.i() : node.j();
    }

    private static int stairDx(Lane.Axis axis, int direction)
    {
        return axis == Lane.Axis.X ? direction : 0;
    }

    private static int stairDz(Lane.Axis axis, int direction)
    {
        return axis == Lane.Axis.Z ? direction : 0;
    }

    private PalatineMaterial stairMaterial(Lane.Axis axis, int direction)
    {
        return PalatineMaterial.stair(stairDx(axis, direction), stairDz(axis, direction));
    }

    private void addFlight(Lane.Axis axis, int u, int y, int v, int direction, int width, int rise)
    {
        if (axis == Lane.Axis.X)
            flights.add(new CellPlan.Flight(u, y, v, direction, 0, width, 0, 1, rise));
        else
            flights.add(new CellPlan.Flight(v, y, u, 0, direction, width, 1, 0, rise));
    }

    // Galleries

    private void gallery(Lane lane)
    {
        int at = nodeAlong(lane, node);
        for (int span = at - 1; span <= at; span++)
            span(lane, span, at);
    }

    /** The stretch of a lane between node {@code span} and the next, as far as it reaches this cell. */
    private void span(Lane lane, int span, int at)
    {
        int start = span * Palatine.PITCH;
        int end = start + Palatine.PITCH - 1;
        int middle = start + Palatine.HALF;
        int from = lane.floorAt(seed, span);
        int to = lane.floorAt(seed, span + 1);
        int rise = Math.abs(to - from);
        int hall = rise / 2 + LANDING;
        if (rise == 0)
        {
            boolean loggia = PalatineRandom.unit(PalatineRandom.hash(seed, LOGGIA_SALT, lane.axis().ordinal(), lane.line(), lane.index(), span)) < LOGGIA_SHARE;
            run(lane, start, end, from, at, loggia ? middle : Integer.MIN_VALUE);
        }
        else
        {
            run(lane, start, middle - hall - 1, from, at, Integer.MIN_VALUE);
            stairHall(lane, middle - hall, middle + hall - 1, from, to);
            run(lane, middle + hall, end, to, at, Integer.MIN_VALUE);
        }
        for (int keel : new int[] { middle - KEEL, middle + KEEL })
        {
            int floor = Math.abs(keel - middle) < hall && rise > 0 ? Math.min(from, to) : keel < middle ? from : to;
            box(FRAME, lane.axis(), keel - 3, keel + 2, Palatine.MIN_Y, floor - Palatine.DECK - 1, lane.outerMin(), lane.outerMax(), STONE);
        }
    }

    /**
     * A straight run of gallery on one floor, its walls dressed bay by bay: a glyph frieze along their foot, reeded pilasters, sunk panels pierced by battered openings or carved as false doors, and a cornice of a green torus, a frieze and a reeded gorge under the vault; its floor laid in mosaic. Round a loggia's middle its walls open into colonnades instead, and a ring threads the gallery.
     *
     * @param loggia the middle of the loggia this run holds, or {@code Integer.MIN_VALUE}
     */
    private void run(Lane lane, int u0, int u1, int floor, int at, int loggia)
    {
        var axis = lane.axis();
        int height = lane.clearHeight();
        int top = floor + lane.storeys() * Palatine.STOREY - 1;
        box(SHELL, axis, u0, u1, floor - Palatine.DECK, top, lane.outerMin(), lane.outerMax(), STONE);
        vault(lane, u0, u1, floor, height);

        int nodeU = at * Palatine.PITCH;
        int hollow = hollow();
        boolean atWell = hollow >= 0 && u0 <= nodeU + hollow && u1 >= nodeU - hollow;
        int voidMin = atWell ? nodeU - hollow : Integer.MAX_VALUE;
        int voidMax = atWell ? nodeU + hollow : Integer.MIN_VALUE;
        int keepClear = atWell ? hollow + RING + 4 : -1;
        arcades(lane, u0, u1, floor, height, nodeU, keepClear, loggia);
        if (loggia != Integer.MIN_VALUE)
            loggia(lane, u0, u1, floor, height, loggia, nodeU, keepClear);
        if (atWell)
        {
            dressWalls(lane, u0, voidMin - 1, floor, height);
            dressWalls(lane, voidMax + 1, u1, floor, height);
        }
        else
        {
            dressWalls(lane, u0, u1, floor, height);
        }

        if (!atWell)
        {
            deck(lane, u0, u1, floor);
        }
        else
        {
            deck(lane, u0, voidMin - 1, floor);
            deck(lane, voidMax + 1, u1, floor);
        }
        if (atWell && well != null && bridges(lane, at))
        {
            int middle = lane.middle();
            box(DECKS, axis, Math.max(u0, voidMin), Math.min(u1, voidMax), floor, floor + 4, middle - BRIDGE_HALF, middle + BRIDGE_HALF, AIR);
            box(DECKS, axis, Math.max(u0, voidMin), Math.min(u1, voidMax), floor - Palatine.DECK, floor - 1, middle - BRIDGE_HALF, middle + BRIDGE_HALF, DECK);
            box(DETAIL, axis, Math.max(u0, voidMin), Math.min(u1, voidMax), floor - 1, floor - 1, middle - BRIDGE_HALF, middle - BRIDGE_HALF, LIGHT, true);
            box(DETAIL, axis, Math.max(u0, voidMin), Math.min(u1, voidMax), floor - 1, floor - 1, middle + BRIDGE_HALF, middle + BRIDGE_HALF, LIGHT, true);
        }

        if (atWell)
        {
            mosaic(lane, u0, voidMin - 1, floor);
            mosaic(lane, voidMax + 1, u1, floor);
            lines(lane, u0, voidMin - 1, floor, height);
            lines(lane, voidMax + 1, u1, floor, height);
        }
        else
        {
            mosaic(lane, u0, u1, floor);
            lines(lane, u0, u1, floor, height);
        }

        for (int u = Math.ceilDiv(u0, 40) * 40; u <= u1; u += 40)
        {
            boolean nearWell = atWell && Math.abs(u - nodeU) <= hollow + RING + 2;
            if (!nearWell)
                spot(axis, u, floor, lane.middle(), "gallery");
        }
        if (atWell)
        {
            for (int side : new int[] { -1, 1 })
            {
                int mouth = nodeU + side * (hollow + RING + 3);
                if (mouth >= u0 && mouth <= u1)
                    spot(axis, mouth, floor, lane.middle(), "mouth");
            }
        }
    }

    /** Half the clear width of the well's shaft or the hall a Carceri, Hypostyle or Audience holds, which the galleries meeting it open into, or -1 at a nave. */
    private int hollow()
    {
        if (well != null)
            return well.radius();
        if (carceri != null)
            return Carceri.RADIUS;
        if (audience != null)
            return Audience.RADIUS;
        return hypostyle != null ? Hypostyle.RADIUS : -1;
    }

    /** Two lines down the floor, one along the vault's crown and one along each wall's foot outside, all inlaid. */
    private void lines(Lane lane, int u0, int u1, int floor, int height)
    {
        var axis = lane.axis();
        box(DETAIL, axis, u0, u1, floor - 1, floor - 1, lane.innerMin() + 3, lane.innerMin() + 3, LIGHT, true);
        box(DETAIL, axis, u0, u1, floor - 1, floor - 1, lane.innerMax() - 3, lane.innerMax() - 3, LIGHT, true);
        box(DETAIL, axis, u0, u1, floor + height, floor + height, lane.middle() - 1, lane.middle(), LIGHT, true);
        box(DETAIL, axis, u0, u1, floor - 2, floor - 2, lane.outerMin(), lane.outerMin(), LIGHT, true);
        box(DETAIL, axis, u0, u1, floor - 2, floor - 2, lane.outerMax(), lane.outerMax(), LIGHT, true);
    }

    private void deck(Lane lane, int u0, int u1, int floor)
    {
        box(DECKS, lane.axis(), u0, u1, floor - Palatine.DECK, floor - 1, lane.innerMin(), lane.innerMax(), DECK);
    }

    private boolean bridges(Lane lane, int at)
    {
        return PalatineRandom.unit(PalatineRandom.hash(seed, BRIDGE_SALT, lane.axis().ordinal(), lane.line(), lane.index(), at)) < 0.5;
    }

    /** The clear space of a gallery: a tall box, then a corbelled vault stepping in two blocks a side every two rows. */
    private void vault(Lane lane, int u0, int u1, int floor, int height)
    {
        int steps = Math.min((lane.width() / 2 - 4) / 2, height / 8);
        int spring = floor + height - steps * 2;
        box(INTERIOR, lane.axis(), u0, u1, floor, spring - 1, lane.innerMin(), lane.innerMax(), AIR);
        for (int step = 1; step <= steps; step++)
        {
            int y = spring + (step - 1) * 2;
            box(INTERIOR, lane.axis(), u0, u1, y, y + 1, lane.innerMin() + step * 2, lane.innerMax() - step * 2, AIR);
        }
    }

    private static int springOf(Lane lane, int height)
    {
        int steps = Math.min((lane.width() / 2 - 4) / 2, height / 8);
        return height - steps * 2;
    }

    private static int loggiaStart(int middle)
    {
        return Math.ceilDiv(middle - LOGGIA_HALF, BAY) * BAY;
    }

    private static int loggiaEnd(int middle)
    {
        return Math.floorDiv(middle + LOGGIA_HALF, BAY) * BAY - 1;
    }

    private static boolean inLoggia(int b0, int loggia)
    {
        return loggia != Integer.MIN_VALUE && b0 >= loggiaStart(loggia) && b0 + BAY - 1 <= loggiaEnd(loggia);
    }

    /** The layer of a wall facing into its gallery. */
    private static int faceOf(Lane lane, int side)
    {
        return side == 0 ? lane.innerMin() - 1 : lane.innerMax() + 1;
    }

    /** Which way is into the wall from its face, across the lane. */
    private static int intoOf(int side)
    {
        return side == 0 ? -1 : 1;
    }

    /**
     * Each bay of both walls: a panel sunk into the wall between reeded pilasters, pierced by a battered opening with a glyph lintel and a carved frame above it, some glazed, or left blind and carved as a false door of nested frames round a column of glyphs. A narrow glazed light above.
     */
    private void arcades(Lane lane, int u0, int u1, int floor, int height, int nodeU, int keepClear, int loggia)
    {
        var axis = lane.axis();
        int rect = Math.clamp(Math.round(height * 0.42F), 12, 40);
        int spring = springOf(lane, height);
        int panelTop = floor + spring - 6;
        for (int bay = Math.ceilDiv(u0, BAY); bay * BAY + BAY - 1 <= u1; bay++)
        {
            int b0 = bay * BAY;
            if (keepClear >= 0 && b0 + BAY - 1 >= nodeU - keepClear && b0 <= nodeU + keepClear)
                continue;
            if (inLoggia(b0, loggia))
                continue;
            for (int side = 0; side < 2; side++)
            {
                int wall0 = side == 0 ? lane.outerMin() : lane.innerMax() + 1;
                int wall1 = wall0 + Palatine.WALL - 1;
                int face = faceOf(lane, side);
                int into = intoOf(side);
                int back = face + into * RECESS;
                box(OPENING, axis, b0 + 2, b0 + 13, floor + DADO, panelTop, Math.min(face, back - into), Math.max(face, back - into), AIR);
                box(DETAIL, axis, b0 - 2, b0 + 1, floor + DADO, panelTop, face, face, REEDED, PlanBox.DRESS_STONE);
                double roll = PalatineRandom.unit(PalatineRandom.hash(seed, BAY_SALT, lane.axis().ordinal(), lane.line(), lane.index(), bay, side));
                if (roll < 0.18)
                {
                    falseDoor(axis, b0, floor, panelTop, back, roll < 0.06);
                    continue;
                }
                boolean glazed = roll > 0.75;
                battered(axis, b0 + 3, b0 + 12, floor + 1, floor + rect, wall0, wall1, glazed);
                boolean pastCrossing = Math.abs(b0 + BAY / 2 - nodeU) > Palatine.BAND + BAY;
                if (!glazed && pastCrossing && Math.floorMod(bay, 4) == 0)
                    spot(lane.axis(), b0 + 7, floor + 1, side == 0 ? wall0 : wall1, "arcade");
                int lintel = floor + rect + 1;
                box(DETAIL, axis, b0 + 3, b0 + 12, lintel, lintel, back, back, GLYPH, PlanBox.DRESS_STONE);
                boolean lit = PalatineRandom.unit(PalatineRandom.hash(seed, BAY_SALT, lane.axis().ordinal(), lane.line(), lane.index(), bay, side, 1)) < LIT_FRAME_SHARE;
                frameAlong(axis, b0 + 4, b0 + 11, lintel + 3, panelTop - 2, back, lit ? CARVED : CARVED_DARK);
                int lightBottom = floor + spring - 10;
                if (lightBottom > floor + rect + 12)
                    battered(axis, b0 + 7, b0 + 8, lightBottom, floor + spring - 3, wall0, wall1, true);
            }
        }
    }

    /**
     * A blind bay carved as a false door: nested frames, the outer one dark and the inner lit, as if the light had reached only the heart, a column
     * of glyphs down its middle and now and then an empty socket at its heart.
     */
    private void falseDoor(Lane.Axis axis, int b0, int floor, int panelTop, int back, boolean socket)
    {
        frameAlong(axis, b0 + 3, b0 + 12, floor + DADO + 1, panelTop - 1, back, CARVED_DARK);
        frameAlong(axis, b0 + 5, b0 + 10, floor + DADO + 4, panelTop - 4, back, CARVED);
        box(DETAIL, axis, b0 + 7, b0 + 8, floor + DADO + 6, panelTop - 6, back, back, GLYPH, PlanBox.DRESS_STONE);
        if (socket)
        {
            int middle = (floor + DADO + panelTop) / 2;
            box(DETAIL, axis, b0 + 7, b0 + 8, middle, middle + 1, back, back, SOCKET, PlanBox.DRESS_STONE);
        }
    }

    /** A carved band, lit or dark, round a rectangle on a wall's face, in the plane along the lane. */
    private void frameAlong(Lane.Axis axis, int u0, int u1, int y0, int y1, int v, PalatineMaterial band)
    {
        if (u1 - u0 < 2 || y1 - y0 < 2)
            return;
        box(DETAIL, axis, u0, u1, y0, y0, v, v, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u0, u1, y1, y1, v, v, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u0, u0, y0, y1, v, v, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u1, u1, y0, y1, v, v, band, PlanBox.DRESS_STONE);
    }

    /** A carved band, lit as every gate's are, round a rectangle on a face across the lane. */
    private void frameAcross(Lane.Axis axis, int u, int v0, int v1, int y0, int y1)
    {
        frameAcross(axis, u, v0, v1, y0, y1, CARVED);
    }

    private void frameAcross(Lane.Axis axis, int u, int v0, int v1, int y0, int y1, PalatineMaterial band)
    {
        if (v1 - v0 < 2 || y1 - y0 < 2)
            return;
        box(DETAIL, axis, u, u, y0, y0, v0, v1, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u, u, y1, y1, v0, v1, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u, u, y0, y1, v0, v0, band, PlanBox.DRESS_STONE);
        box(DETAIL, axis, u, u, y0, y1, v1, v1, band, PlanBox.DRESS_STONE);
    }

    /** An opening through a wall whose jambs lean in a block a side each third of its height, under a flat lintel. Glazed, a pane is inlaid in the wall's middle and the rest carved round it. */
    private void battered(Lane.Axis axis, int u0, int u1, int y0, int y1, int wall0, int wall1, boolean glazed)
    {
        int pane = wall0 + (wall1 - wall0) / 2;
        int step = Math.max(1, Math.ceilDiv(y1 - y0 + 1, 3));
        for (int y = y0; y <= y1; y += step)
        {
            int inset = (y - y0) / step;
            int su0 = u0 + inset;
            int su1 = u1 - inset;
            int top = Math.min(y1, y + step - 1);
            if (su0 > su1)
                break;
            if (glazed)
            {
                box(OPENING, axis, su0, su1, y, top, pane, pane, GLASS, true);
                box(OPENING, axis, su0, su1, y, top, wall0, pane - 1, AIR);
                box(OPENING, axis, su0, su1, y, top, pane + 1, wall1, AIR);
            }
            else
            {
                box(OPENING, axis, su0, su1, y, top, wall0, wall1, AIR);
            }
        }
    }

    /** The friezes and cornice running the length of both walls' faces, broken wherever an opening or another gallery takes the stone. */
    private void dressWalls(Lane lane, int u0, int u1, int floor, int height)
    {
        var axis = lane.axis();
        int spring = floor + springOf(lane, height);
        for (int side = 0; side < 2; side++)
        {
            int face = faceOf(lane, side);
            box(DETAIL, axis, u0, u1, floor + 3, floor + 3, face, face, GLYPH, PlanBox.DRESS_STONE);
            box(DETAIL, axis, u0, u1, spring - 4, spring - 4, face, face, GREEN, PlanBox.DRESS_STONE);
            box(DETAIL, axis, u0, u1, spring - 3, spring - 3, face, face, GLYPH, PlanBox.DRESS_STONE);
            box(DETAIL, axis, u0, u1, spring - 2, spring - 1, face, face, REEDED, PlanBox.DRESS_STONE);
        }
    }

    /** The floor's mosaic: a slate border and a green line along each wall, and a lozenge every third bay. */
    private void mosaic(Lane lane, int u0, int u1, int floor)
    {
        if (u0 > u1)
            return;
        var axis = lane.axis();
        int y = floor - 1;
        box(DETAIL, axis, u0, u1, y, y, lane.innerMin(), lane.innerMin() + 1, MOSAIC_SLATE, PlanBox.DRESS_DECK);
        box(DETAIL, axis, u0, u1, y, y, lane.innerMin() + 2, lane.innerMin() + 2, MOSAIC_GREEN, PlanBox.DRESS_DECK);
        box(DETAIL, axis, u0, u1, y, y, lane.innerMax() - 1, lane.innerMax(), MOSAIC_SLATE, PlanBox.DRESS_DECK);
        box(DETAIL, axis, u0, u1, y, y, lane.innerMax() - 2, lane.innerMax() - 2, MOSAIC_GREEN, PlanBox.DRESS_DECK);
        int across = lane.width() / 2 - 6;
        for (int bay = Math.ceilDiv(u0, BAY); bay * BAY + BAY - 1 <= u1; bay++)
        {
            int centre = bay * BAY + BAY / 2;
            if (Math.floorMod(bay, 3) != 1 || centre - 14 < u0 || centre + 14 > u1)
                continue;
            var list = passes.get(DETAIL);
            PalatineForms.lozenge(list, axis, centre, lane.middle(), y, 13, across, MOSAIC_GREEN, PlanBox.DRESS_DECK);
            PalatineForms.lozenge(list, axis, centre, lane.middle(), y, 11, across - 2, MOSAIC_SLATE, PlanBox.DRESS_DECK);
            PalatineForms.lozenge(list, axis, centre, lane.middle(), y, 4, 3, MOSAIC_GREEN, PlanBox.DRESS_DECK);
        }
    }

    /**
     * The middle of a span opened into a loggia: both walls cut away between columns from the floor to the cornice, leaving a stylobate the gallery's floor runs out onto and an architrave carrying the vault, so the gallery opens onto the void or into the gallery beside it. Each column is reeded over a ring of glyphs. A ring stands round the gallery at its middle.
     */
    private void loggia(Lane lane, int u0, int u1, int floor, int height, int middle, int nodeU, int keepClear)
    {
        var axis = lane.axis();
        int l0 = Math.max(u0, loggiaStart(middle));
        int l1 = Math.min(u1, loggiaEnd(middle));
        if (l0 > l1)
            return;
        int top = floor + springOf(lane, height) - 7;
        for (int b0 = Math.ceilDiv(l0, BAY) * BAY; b0 + BAY - 1 <= l1; b0 += BAY)
        {
            // Clear of the walls of a hall the gallery ends in, as its arcades are
            if (keepClear >= 0 && b0 + BAY - 1 >= nodeU - keepClear && b0 <= nodeU + keepClear)
                continue;
            for (int side = 0; side < 2; side++)
            {
                int wall0 = side == 0 ? lane.outerMin() : lane.innerMax() + 1;
                int wall1 = wall0 + Palatine.WALL - 1;
                box(OPENING, axis, b0 + 2, b0 + 13, floor, top, wall0, wall1, AIR);
                box(DETAIL, axis, b0 - 2, b0 + 1, floor + 2, floor + 3, wall0, wall1, GLYPH, PlanBox.DRESS_STONE);
                box(DETAIL, axis, b0 - 2, b0 + 1, floor, top, wall0, wall1, REEDED, PlanBox.DRESS_STONE);
                if (Math.floorMod(b0 / BAY, 2) == 0)
                    spot(axis, b0 + 7, floor, side == 0 ? wall0 : wall1, "arcade");
            }
        }
        int ringAt = Math.floorDiv(middle, BAY) * BAY + BAY / 2;
        if (ringAt >= u0 && ringAt <= u1)
            threadRing(lane, ringAt, floor);
    }

    /** A ring of living metal standing round a gallery, clear of its walls and vault, a green circle on each face. */
    private void threadRing(Lane lane, int u, int floor)
    {
        int full = lane.storeys() * Palatine.STOREY + Palatine.DECK;
        double inner = Math.hypot(lane.width() / 2.0 + Palatine.WALL + 1, full / 2.0) + 3;
        double outer = inner + 5;
        int cy = floor - Palatine.DECK + full / 2;
        var normal = lane.axis() == Lane.Axis.X ? PalatineForms.Normal.X : PalatineForms.Normal.Z;
        int cx = lane.axis() == Lane.Axis.X ? u : lane.middle();
        int cz = lane.axis() == Lane.Axis.X ? lane.middle() : u;
        PalatineForms.ring(passes.get(FRAME), normal, cx, cy, cz, inner, outer, 4, METAL, PlanBox.SET);
        for (int face : new int[] { -2, 1 })
        {
            int fx = lane.axis() == Lane.Axis.X ? cx + face : cx;
            int fz = lane.axis() == Lane.Axis.X ? cz : cz + face;
            PalatineForms.ring(passes.get(DETAIL), normal, fx, cy, fz, inner + 2, inner + 3, 1, LIGHT, PlanBox.INLAY);
        }
    }

    // Pylon gates

    /**
     * At a nave, a pylon gate across each lane either side of the crossing: a wall the gallery's whole height, pierced by a battered portal whose reveal steps out at both faces, glyph columns either side of it, a frieze and a socket over it and carved frames on its flanks; flanked outside by battered towers where the lane has room beside it.
     */
    private void gates(Lane lane, List<Lane> line)
    {
        int at = nodeAlong(lane, node);
        int nodeU = at * Palatine.PITCH;
        int floor = lane.floorAt(seed, at);
        for (int side : new int[] { -1, 1 })
            gate(lane, line, nodeU + side * GATE, floor);
    }

    private void gate(Lane lane, List<Lane> line, int g, int floor)
    {
        var axis = lane.axis();
        int top = floor + lane.storeys() * Palatine.STOREY - 1;
        int middle = lane.middle();
        int half = lane.width() / 2 - 4;
        int high = Math.round(lane.clearHeight() * 0.7F);
        box(OPENING, axis, g - GATE_HALF, g + GATE_HALF - 1, floor - Palatine.DECK, top, lane.outerMin(), lane.outerMax(), STONE);
        for (int r = 0; r < high; r += 4)
        {
            int inset = (half - 3) * r / high;
            int y1 = Math.min(floor + high - 1, floor + r + 3);
            box(OPENING, axis, g - GATE_HALF, g + GATE_HALF - 1, floor + r, y1, middle - half + inset, middle + half - 1 - inset, AIR);
            for (int faceU : new int[] { g - GATE_HALF, g + GATE_HALF - 2 })
                box(OPENING, axis, faceU, faceU + 1, floor + r, Math.min(y1 + 2, floor + high + 1), middle - half + inset - 2, middle + half + 1 - inset, AIR);
        }
        for (int faceU : new int[] { g - GATE_HALF, g + GATE_HALF - 1 })
        {
            box(DETAIL, axis, faceU, faceU, floor + 2, floor + high - 2, middle - half - 4, middle - half - 3, GLYPH, PlanBox.DRESS_STONE);
            box(DETAIL, axis, faceU, faceU, floor + 2, floor + high - 2, middle + half + 2, middle + half + 3, GLYPH, PlanBox.DRESS_STONE);
            box(DETAIL, axis, faceU, faceU, floor + high + 3, floor + high + 3, middle - half, middle + half - 1, GLYPH, PlanBox.DRESS_STONE);
            box(DETAIL, axis, faceU, faceU, floor + high + 6, floor + high + 7, middle - 1, middle, SOCKET, PlanBox.DRESS_STONE);
            frameAcross(axis, faceU, lane.innerMin() + 1, middle - half - 7, floor + 4, top - 8);
            frameAcross(axis, faceU, middle + half + 6, lane.innerMax() - 1, floor + 4, top - 8);
            box(DETAIL, axis, faceU, faceU, top - 5, top - 5, lane.outerMin(), lane.outerMax(), GREEN, PlanBox.DRESS_STONE);
            box(DETAIL, axis, faceU, faceU, top - 4, top - 3, lane.outerMin(), lane.outerMax(), REEDED, PlanBox.DRESS_STONE);
        }
        for (int side : new int[] { -1, 1 })
        {
            int v0 = side < 0 ? lane.outerMin() - TOWER : lane.outerMax() + 1;
            int v1 = side < 0 ? lane.outerMin() - 1 : lane.outerMax() + TOWER;
            if (towerFits(lane, line, v0, v1))
                tower(axis, g, v0, v1, side, floor - Palatine.STOREY, top + Palatine.STOREY / 2);
        }
    }

    private static boolean towerFits(Lane lane, List<Lane> line, int v0, int v1)
    {
        for (var other : line)
        {
            if (other == lane || other.offset() == lane.offset())
                continue;
            if (other.outerMax() + 2 >= v0 && other.outerMin() - 2 <= v1)
                return false;
        }
        return true;
    }

    /** A pylon tower, leaning in on its outer face and both ends a block every twelve rows, a green seam up its outer face and a crown of a reeded gorge under a slab. */
    private void tower(Lane.Axis axis, int g, int v0, int v1, int side, int y0, int y1)
    {
        int lastTop = y0;
        int crownU0 = g - 10;
        int crownU1 = g + 9;
        int crownV0 = v0;
        int crownV1 = v1;
        for (int y = y0; y <= y1; y += 12)
        {
            int inset = (y - y0) / 12;
            int u0 = g - 10 + inset;
            int u1 = g + 9 - inset;
            int a = side < 0 ? v0 + inset : v0;
            int b = side < 0 ? v1 : v1 - inset;
            if (u0 > u1 - 4 || a > b - 3)
                break;
            int top = Math.min(y1, y + 11);
            box(FRAME, axis, u0, u1, y, top, a, b, STONE);
            int outerFace = side < 0 ? a : b;
            box(DETAIL, axis, g - 1, g, y, top, outerFace, outerFace, LIGHT, true);
            lastTop = top;
            crownU0 = u0;
            crownU1 = u1;
            crownV0 = a;
            crownV1 = b;
        }
        box(FRAME, axis, crownU0 - 1, crownU1 + 1, lastTop + 1, lastTop + 2, crownV0 - 1, crownV1 + 1, STONE);
        box(DETAIL, axis, crownU0, crownU1, lastTop - 2, lastTop, crownV0, crownV1, REEDED, PlanBox.DRESS_STONE);
    }

    /**
     * Over a nave's crossing a stepped pyramid hangs point down from the dark above its highest gallery, each tier's lower edge lit and an empty socket at its point; under it in the abyss another rises point up.
     */
    private void ziggurats()
    {
        int high = Integer.MIN_VALUE;
        for (var lane : rows)
            high = Math.max(high, lane.floorAt(seed, node.i()) + lane.storeys() * Palatine.STOREY);
        for (var lane : columns)
            high = Math.max(high, lane.floorAt(seed, node.j()) + lane.storeys() * Palatine.STOREY);
        int cx = node.centreX();
        int cz = node.centreZ();
        int y = high + Palatine.STOREY + 24;
        for (int tier = 0; tier < 7; tier++)
        {
            int half = 44 - tier * 6;
            int y1 = y - tier * 6;
            int y0 = y1 - 5;
            add(FRAME, PlanBox.of(cx - half, y0, cz - half, cx + half - 1, y1, cz + half - 1, STONE));
            for (var edge : edges(cx, cz, half, y0))
                add(DETAIL, edge);
            if (tier == 6)
                add(DETAIL, PlanBox.of(cx - 1, y0, cz - 1, cx, y0, cz, SOCKET, true));
        }
        int base = Palatine.ABYSS_TOP - 24;
        for (int tier = 0; base - tier * 8 - 7 >= Palatine.MIN_Y; tier++)
        {
            int half = 8 + tier * 8;
            int y1 = base - tier * 8;
            add(FRAME, PlanBox.of(cx - half, y1 - 7, cz - half, cx + half - 1, y1, cz + half - 1, STONE));
            for (var edge : edges(cx, cz, half, y1))
                add(DETAIL, edge);
        }
    }

    /** The four edges of a square tier at one height, inlaid with light. */
    private static List<PlanBox> edges(int cx, int cz, int half, int y)
    {
        return List.of(
                PlanBox.of(cx - half, y, cz - half, cx + half - 1, y, cz - half, LIGHT, true),
                PlanBox.of(cx - half, y, cz + half - 1, cx + half - 1, y, cz + half - 1, LIGHT, true),
                PlanBox.of(cx - half, y, cz - half, cx - half, y, cz + half - 1, LIGHT, true),
                PlanBox.of(cx + half - 1, y, cz - half, cx + half - 1, y, cz + half - 1, LIGHT, true));
    }

    /**
     * Where a gallery's floor changes storey: a taller hall holding a stair of steps built for the court, four blocks high, with a narrow walkable flight cut along one wall.
     */
    private void stairHall(Lane lane, int u0, int u1, int from, int to)
    {
        var axis = lane.axis();
        int low = Math.min(from, to);
        int high = Math.max(from, to);
        int rise = high - low;
        int height = high - low + lane.clearHeight();
        int top = high + lane.storeys() * Palatine.STOREY - 1;
        box(SHELL, axis, u0, u1, low - Palatine.DECK, top, lane.outerMin(), lane.outerMax(), STONE);
        vault(lane, u0, u1, low, height);

        int direction = to > from ? 1 : -1;
        int middle = (u0 + u1 + 1) / 2;
        int first = direction > 0 ? middle - rise / 2 : middle + rise / 2 - 1;
        boolean servantsLeft = PalatineRandom.unit(PalatineRandom.hash(seed, STAIR_SALT, axis.ordinal(), lane.line(), lane.index(), middle)) < 0.5;
        int servants0 = servantsLeft ? lane.innerMin() : lane.innerMax() - SERVANTS_STAIR + 1;
        int servants1 = servants0 + SERVANTS_STAIR - 1;
        int giant0 = servantsLeft ? servants1 + 1 : lane.innerMin();
        int giant1 = servantsLeft ? lane.innerMax() : servants0 - 1;

        box(DECKS, axis, u0, u1, low - Palatine.DECK, low - 1, lane.innerMin(), lane.innerMax(), DECK);
        var stair = stairMaterial(axis, direction);
        for (int tread = 0; tread < rise; tread++)
        {
            int u = first + tread * direction;
            if (tread > 0)
                box(DECKS, axis, u, u, low, low + tread - 1, servants0, servants1, STONE);
            box(DECKS, axis, u, u, low + tread, low + tread, servants0, servants1, stair);
            int giant = tread / GIANT_STEP + 1;
            box(DECKS, axis, u, u, low, low + giant * GIANT_STEP - 2, giant0, giant1, STONE);
            box(DECKS, axis, u, u, low + giant * GIANT_STEP - 1, low + giant * GIANT_STEP - 1, giant0, giant1, DECK);
        }
        addFlight(axis, first, low, servants0, direction, SERVANTS_STAIR, rise);

        int landing0 = direction > 0 ? first + rise : u0;
        int landing1 = direction > 0 ? u1 : first - rise;
        box(DECKS, axis, landing0, landing1, low, high - Palatine.DECK - 1, lane.innerMin(), lane.innerMax(), STONE);
        box(DECKS, axis, landing0, landing1, high - Palatine.DECK, high - 1, lane.innerMin(), lane.innerMax(), DECK);
        box(DETAIL, axis, u0, u1, low + height, low + height, lane.middle() - 1, lane.middle(), LIGHT, true);
    }

    private void spot(Lane.Axis axis, int u, int y, int v, String what)
    {
        if (axis == Lane.Axis.X)
            spots.add(new CellPlan.Spot(u, y, v, what));
        else
            spots.add(new CellPlan.Spot(v, y, u, what));
    }

    private void crossingSpots()
    {
        for (var row : rows)
        {
            for (var column : columns)
            {
                if (row.storeyAt(seed, node.i()) == column.storeyAt(seed, node.j()))
                    spots.add(new CellPlan.Spot(column.middle(), row.floorAt(seed, node.i()), row.middle(), "crossing"));
            }
        }
    }

    // The well

    private record Mouth(int side, int min, int max, int bottom, int top)
    {
    }

    private record Climb(int side, int min, int max, int bottom, int top)
    {
    }

    private static final int NORTH = 0;
    private static final int SOUTH = 1;
    private static final int WEST = 2;
    private static final int EAST = 3;

    private void well()
    {
        int reach = Math.max(Lanes.reach(rows), Lanes.reach(columns));
        int radius = Math.clamp(Math.max(reach + TERRACE, random.between(80, 104)), 76, 104);
        int chamfer = Math.max(8, radius - 72);
        int cx = node.centreX();
        int cz = node.centreZ();

        var storeys = new IntRBTreeSet();
        var mouths = new ArrayList<Mouth>();
        for (var lane : rows)
        {
            int storey = lane.storeyAt(seed, node.i());
            storeys.add(storey);
            mouthsOf(mouths, lane, storey, cz, WEST, EAST);
        }
        for (var lane : columns)
        {
            int storey = lane.storeyAt(seed, node.j());
            storeys.add(storey);
            mouthsOf(mouths, lane, storey, cx, NORTH, SOUTH);
        }
        fillGaps(storeys);
        if (random.chance(0.5) && storeys.firstInt() - 2 >= Palatine.MIN_STOREY)
            storeys.add(storeys.firstInt() - 2);
        if (random.chance(0.3) && storeys.lastInt() + 2 <= Palatine.MAX_STOREY)
            storeys.add(storeys.lastInt() + 2);
        well = new CellPlan.WellShape(cx, cz, radius, chamfer, storeys.toIntArray());
        flown.addAll(wellBridges());

        var climbs = new ArrayList<Climb>();
        int[] planned = storeys.toIntArray();
        for (int index = 1; index < planned.length; index++)
        {
            int low = planned[index - 1];
            int high = planned[index];
            if (wallFlight(low, high, mouths, climbs))
                continue;
            if (high - low == 2)
            {
                storeys.add(low + 1);
                if (!wallFlight(low, low + 1, mouths, climbs))
                    forcedFlyingStair(low, low + 1);
                if (!wallFlight(low + 1, high, mouths, climbs))
                    forcedFlyingStair(low + 1, high);
            }
            else
            {
                forcedFlyingStair(low, high);
            }
        }
        int[] terraces = storeys.toIntArray();
        well = new CellPlan.WellShape(cx, cz, radius, chamfer, terraces);

        int outer = radius + RING;
        int outerChamfer = Octagon.chamferOut(chamfer, RING);
        for (var box : Octagon.solid(cx, cz, outer, outerChamfer, Palatine.MIN_Y, Palatine.MAX_Y, STONE))
            add(SHELL, box);
        for (var box : Octagon.solid(cx, cz, radius, chamfer, Palatine.MIN_Y, Palatine.MAX_Y, AIR))
            add(VOID, box);
        ringLights(cx, cz, radius, chamfer, outer, outerChamfer);
        armillary(cx, cz, radius, terraces);

        int innerRadius = radius - TERRACE;
        int innerChamfer = Math.max(0, chamfer - Octagon.chamferOut(0, TERRACE));
        for (int storey : terraces)
        {
            int floor = Palatine.floorY(storey);
            for (var box : Octagon.ring(cx, cz, radius, chamfer, innerRadius, innerChamfer, floor - Palatine.DECK, floor - 1, DECK, false))
                add(TERRACES, box);
            for (var box : Octagon.ring(cx, cz, innerRadius + 1, innerChamfer + 1, innerRadius, innerChamfer, floor - 1, floor - 1, LIGHT, true))
                add(DETAIL, box);
            for (int side = 0; side < 4; side++)
            {
                int depth = radius - 7;
                int dx = side == WEST ? -depth : side == EAST ? depth : 0;
                int dz = side == NORTH ? -depth : side == SOUTH ? depth : 0;
                spots.add(new CellPlan.Spot(cx + dx, floor, cz + dz, "terrace"));
            }
        }

        flyingStairs(terraces);
        mouthSockets();
    }

    /**
     * Three rings of living metal hung in the well's middle, two standing across each other and one lying through them, a green line round each one's inside. Nothing holds them. Every bridge and flight flown across the well cuts its way through them.
     */
    private void armillary(int cx, int cz, int radius, int[] terraces)
    {
        int low = Palatine.floorY(terraces[0]);
        int high = Palatine.floorY(terraces[terraces.length - 1]);
        int cy = (low + high) / 2 + 8;
        double outer = radius - 26;
        double inner = outer - 5;
        for (var normal : PalatineForms.Normal.values())
        {
            PalatineForms.ring(passes.get(VOID), normal, cx, cy, cz, inner, outer, 5, METAL, PlanBox.SET);
            PalatineForms.ring(passes.get(DETAIL), normal, cx, cy, cz, inner, inner + 1, 1, LIGHT, PlanBox.INLAY);
        }
    }

    /** Where no wall has room for a flight, one is flown across the well instead. */
    private void forcedFlyingStair(int lowStorey, int highStorey)
    {
        for (int attempt = 0; attempt < 64; attempt++)
        {
            if (tryFlyingStair(Palatine.floorY(lowStorey), Palatine.floorY(highStorey)))
                return;
        }
    }

    /** A lane's mouths on the two sides it crosses, measured along those sides from the well's middle. */
    private void mouthsOf(List<Mouth> mouths, Lane lane, int storey, int centre, int sideA, int sideB)
    {
        int floor = Palatine.floorY(storey);
        int bottom = floor - Palatine.DECK;
        int top = floor + lane.clearHeight() - 1;
        mouths.add(new Mouth(sideA, lane.outerMin() - 2 - centre, lane.outerMax() + 2 - centre, bottom, top));
        mouths.add(new Mouth(sideB, lane.outerMin() - 2 - centre, lane.outerMax() + 2 - centre, bottom, top));
    }

    /** Terraces never lie more than two storeys apart, so no flight climbs further. */
    private static void fillGaps(IntRBTreeSet storeys)
    {
        int[] sorted = storeys.toIntArray();
        for (int index = 1; index < sorted.length; index++)
        {
            for (int storey = sorted[index - 1] + 2; storey < sorted[index]; storey += 2)
                storeys.add(storey);
        }
    }

    /** Green lines up the ring's diagonal faces, inside and out, so a well reads as a tower of light from afar. */
    private void ringLights(int cx, int cz, int radius, int chamfer, int outer, int outerChamfer)
    {
        int inside = 0;
        while (Octagon.contains(radius, chamfer, inside, inside))
            inside++;
        int outside = inside;
        while (Octagon.contains(outer, outerChamfer, outside + 1, outside + 1))
            outside++;
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                add(DETAIL, PlanBox.of(cx + sx * inside, Palatine.MIN_Y, cz + sz * inside, cx + sx * inside, Palatine.MAX_Y, cz + sz * inside, LIGHT, true));
                add(DETAIL, PlanBox.of(cx + sx * outside, Palatine.MIN_Y, cz + sz * outside, cx + sx * outside, Palatine.MAX_Y, cz + sz * outside, LIGHT, true));
            }
        }
    }

    /** Sockets up the ring's face either side of every mouth, and a green threshold across it. */
    private void mouthSockets()
    {
        for (var lane : rows)
            mouthSockets(lane, lane.storeyAt(seed, node.i()), node.centreX());
        for (var lane : columns)
            mouthSockets(lane, lane.storeyAt(seed, node.j()), node.centreZ());
    }

    private void mouthSockets(Lane lane, int storey, int nodeU)
    {
        int floor = Palatine.floorY(storey);
        for (int side : new int[] { -1, 1 })
        {
            int face = nodeU + side * (hollow() + 1);
            for (int y = floor + 4; y < floor + lane.clearHeight() - 4; y += SOCKET_STEP)
            {
                box(DETAIL, lane.axis(), face, face, y, y, lane.outerMin() - 2, lane.outerMin() - 2, SOCKET, true);
                box(DETAIL, lane.axis(), face, face, y, y, lane.outerMax() + 2, lane.outerMax() + 2, SOCKET, true);
            }
            int threshold = nodeU + side * (hollow() + RING);
            box(DETAIL, lane.axis(), Math.min(face, threshold), Math.max(face, threshold), floor - 1, floor - 1, lane.innerMin(), lane.innerMax(), GREEN, true);
        }
    }

    /**
     * A flight climbing against the ring's wall from one terrace to the next, on a stretch of a straight side no mouth or other flight opens across. The terrace above is cut away over its last treads so they have their headroom.
     */
    private boolean wallFlight(int lowStorey, int highStorey, List<Mouth> mouths, List<Climb> climbs)
    {
        int low = Palatine.floorY(lowStorey);
        int high = Palatine.floorY(highStorey);
        int rise = high - low;
        int straight = well.radius() - well.chamfer();
        int bottom = low - Palatine.DECK;
        int top = high + 4;
        int[] sides = { NORTH, EAST, SOUTH, WEST };
        int turn = random.nextInt(4);
        int start = random.nextInt(4);
        for (int attempt = 0; attempt < sides.length; attempt++)
        {
            int side = sides[(turn + attempt) % 4];
            for (int direction : new int[] { 1, -1 })
            {
                for (int step = 0; step * 4 <= 2 * straight; step++)
                {
                    int offset = -straight + 1 + ((start + step) * 4) % (2 * straight - 1);
                    int min = direction > 0 ? offset - 1 : offset - rise;
                    int max = direction > 0 ? offset + rise : offset + 1;
                    if (min < -straight || max > straight)
                        continue;
                    if (blocked(side, min, max, bottom, top, mouths, climbs))
                        continue;
                    layWallFlight(side, offset, direction, low, rise);
                    climbs.add(new Climb(side, min - 1, max + 1, bottom, top));
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean blocked(int side, int min, int max, int bottom, int top, List<Mouth> mouths, List<Climb> climbs)
    {
        for (var mouth : mouths)
        {
            if (mouth.side() == side && mouth.max() >= min && mouth.min() <= max && mouth.top() >= bottom && mouth.bottom() <= top)
                return true;
        }
        for (var climb : climbs)
        {
            if (climb.side() == side && climb.max() >= min && climb.min() <= max && climb.top() >= bottom && climb.bottom() <= top)
                return true;
        }
        return false;
    }

    private void layWallFlight(int side, int offset, int direction, int low, int rise)
    {
        var axis = side == NORTH || side == SOUTH ? Lane.Axis.X : Lane.Axis.Z;
        int centreU = axis == Lane.Axis.X ? well.centreX() : well.centreZ();
        int centreV = axis == Lane.Axis.X ? well.centreZ() : well.centreX();
        int radius = well.radius();
        boolean far = side == SOUTH || side == EAST;
        int v0 = far ? centreV + radius - STRIP + 1 : centreV - radius;
        int v1 = v0 + STRIP - 1;
        int first = centreU + offset;
        int high = low + rise;
        for (int tread = 0; tread < rise; tread++)
        {
            int u = first + tread * direction;
            if (tread >= rise - 6)
                box(FLIGHTS, axis, u, u, high - Palatine.DECK, high - 1, v0, v1, AIR);
            if (tread > 0)
                box(FLIGHTS, axis, u, u, low, low + tread - 1, v0, v1, STONE);
            box(FLIGHTS, axis, u, u, low + tread, low + tread, v0, v1, stairMaterial(axis, direction));
        }
        addFlight(axis, first, low, v0, direction, STRIP, rise);
    }

    /**
     * A walkway flown straight along an axis from one end to the other, flat at both ends with a flight climbing between them.
     *
     * @param across    where its middle lies across its axis
     * @param half      how far its slab reaches either side of its middle
     * @param lowAtFrom whether its low end is at {@code from}
     */
    record Walk(Lane.Axis axis, int from, int to, int across, int half, int low, int high, boolean lowAtFrom)
    {
        int feetAt(int u)
        {
            int rise = high - low;
            int flat = (to - from + 1 - rise) / 2;
            int along = lowAtFrom ? u - from : to - u;
            int tread = along - flat;
            if (tread < 0)
                return low;
            if (tread >= rise)
                return high;
            return low + tread + 1;
        }

        /** Whether this walk and another would run into each other's slab or headroom. */
        boolean meets(Walk other)
        {
            if (other.axis == axis)
                return Math.abs(other.across - across) <= half + other.half + 2 && other.from <= to + 2 && other.to >= from - 2;
            int u = other.across;
            int otherU = across;
            if (u < from - other.half - 1 || u > to + other.half + 1 || otherU < other.from - half - 1 || otherU > other.to + half + 1)
                return false;
            for (int du = -other.half - 1; du <= other.half + 1; du++)
            {
                for (int dv = -half - 1; dv <= half + 1; dv++)
                {
                    if (overlaps(feetAt(u + du), other.feetAt(otherU + dv)))
                        return true;
                }
            }
            return false;
        }

        /** Whether a girder of this height crossing its line at {@code u} would hit it. */
        boolean meets(int u, int bottom, int top)
        {
            int feet = feetAt(u);
            return bottom <= feet + 3 && top >= feet - Palatine.DECK;
        }
    }

    private static boolean clearOf(Walk walk, List<Walk> walks)
    {
        for (var other : walks)
        {
            if (walk.meets(other))
                return false;
        }
        return true;
    }

    /** The bridges of lanes passing over the well, as walks, so nothing is flown into them. */
    private List<Walk> wellBridges()
    {
        var walks = new ArrayList<Walk>();
        for (var lane : rows)
            wellBridge(walks, lane, well.centreX());
        for (var lane : columns)
            wellBridge(walks, lane, well.centreZ());
        return walks;
    }

    private void wellBridge(List<Walk> walks, Lane lane, int centreU)
    {
        int at = nodeAlong(lane, node);
        if (!bridges(lane, at))
            return;
        int floor = lane.floorAt(seed, at);
        walks.add(new Walk(lane.axis(), centreU - well.radius(), centreU + well.radius(), lane.middle(), BRIDGE_HALF, floor, floor, true));
    }

    /**
     * One or two stairs flown straight across the well from a terrace on one side to a terrace a storey or two higher on the other, wherever they clear every bridge and each other.
     */
    private void flyingStairs(int[] terraces)
    {
        if (terraces.length < 2)
            return;
        int wanted = flown.size() + random.between(1, 2);
        for (int attempt = 0; attempt < 16 && flown.size() < wanted; attempt++)
        {
            int index = random.nextInt(terraces.length - 1);
            int span = terraces.length > index + 2 && random.chance(0.4) ? 2 : 1;
            int low = Palatine.floorY(terraces[index]);
            int high = Palatine.floorY(terraces[Math.min(index + span, terraces.length - 1)]);
            if (high - low > 2 * Palatine.STOREY)
                continue;
            tryFlyingStair(low, high);
        }
    }

    private boolean tryFlyingStair(int low, int high)
    {
        var axis = random.chance(0.5) ? Lane.Axis.X : Lane.Axis.Z;
        boolean lowAtFrom = random.chance(0.5);
        int reach = well.radius() - well.chamfer() - 9;
        int across = random.between(-reach, reach);
        int half = well.radius() - TERRACE;
        int centreU = axis == Lane.Axis.X ? well.centreX() : well.centreZ();
        int centreV = axis == Lane.Axis.X ? well.centreZ() : well.centreX();
        var walk = new Walk(axis, centreU - half, centreU + half, centreV + across, 2, low, high, lowAtFrom);
        if (!clearOf(walk, flown))
            return false;
        flown.add(walk);
        layWalk(walk);
        return true;
    }

    /** Whether two walkways at these feet heights would hit each other's slab or headroom. */
    private static boolean overlaps(int feetA, int feetB)
    {
        return feetA - Palatine.DECK <= feetB + 3 && feetB - Palatine.DECK <= feetA + 3;
    }

    /** Clears four blocks over a walk's whole length, so whatever hangs in the void it crosses, rings, fins or girders, is cut back for it. */
    private void headroom(Walk walk)
    {
        int v0 = walk.across() - walk.half();
        int v1 = walk.across() + walk.half();
        int runStart = walk.from();
        int runFeet = walk.feetAt(walk.from());
        for (int u = walk.from() + 1; u <= walk.to() + 1; u++)
        {
            int feet = u <= walk.to() ? walk.feetAt(u) : Integer.MIN_VALUE;
            if (feet == runFeet)
                continue;
            box(FLIGHTS, walk.axis(), runStart, u - 1, runFeet, runFeet + 3, v0, v1, AIR);
            runStart = u;
            runFeet = feet;
        }
    }

    private void layWalk(Walk walk)
    {
        var axis = walk.axis();
        int direction = walk.lowAtFrom() ? 1 : -1;
        int low = walk.low();
        int rise = walk.high() - low;
        int v0 = walk.across() - walk.half();
        int v1 = walk.across() + walk.half();
        int start = walk.lowAtFrom() ? walk.from() : walk.to();
        int end = walk.lowAtFrom() ? walk.to() : walk.from();
        int flat = (walk.to() - walk.from() + 1 - rise) / 2;
        int firstTread = start + flat * direction;
        int lastTread = firstTread + (rise - 1) * direction;
        headroom(walk);
        if (rise == 0)
        {
            box(FLIGHTS, axis, walk.from(), walk.to(), low - Palatine.DECK, low - 1, v0, v1, DECK);
            for (int edge : new int[] { v0, v1 })
                box(DETAIL, axis, walk.from(), walk.to(), low - 2, low - 2, edge, edge, LIGHT, true);
            return;
        }
        box(FLIGHTS, axis, Math.min(start, firstTread - direction), Math.max(start, firstTread - direction), low - Palatine.DECK, low - 1, v0, v1, DECK);
        box(FLIGHTS, axis, Math.min(lastTread + direction, end), Math.max(lastTread + direction, end), low + rise - Palatine.DECK, low + rise - 1, v0, v1, DECK);
        var material = stairMaterial(axis, direction);
        for (int tread = 0; tread < rise; tread++)
        {
            int u = firstTread + tread * direction;
            box(FLIGHTS, axis, u, u, low + tread - 2, low + tread - 1, v0, v1, STONE);
            box(FLIGHTS, axis, u, u, low + tread, low + tread, v0, v1, material);
            for (int edge : new int[] { v0, v1 })
                box(DETAIL, axis, u, u, low + tread - 1, low + tread - 1, edge, edge, LIGHT, true);
        }
        for (int edge : new int[] { v0, v1 })
        {
            box(DETAIL, axis, Math.min(start, firstTread - direction), Math.max(start, firstTread - direction), low - 2, low - 2, edge, edge, LIGHT, true);
            box(DETAIL, axis, Math.min(lastTread + direction, end), Math.max(lastTread + direction, end), low + rise - 2, low + rise - 2, edge, edge, LIGHT, true);
        }
        addFlight(axis, firstTread, low, v0, direction, v1 - v0 + 1, rise);
    }

    // The Carceri

    private static final long CARCERI_SALT = 0x6361726365726953L;
    /** Corbels stepping the vault's ceiling in, two rows each. */
    private static final int CORBELS = 8;
    private static final int CORBEL_INSET = 3;
    /** Solid stone under the vault's floor, before its underside steps down. */
    private static final int FOOTING = 8;
    private static final int ROOF = 8;
    /** How deep an arch under a bridge springs from its piers. */
    private static final int ARCH = 8;
    private static final int WINDOW_HALF = 5;
    private static final int WINDOW_HEIGHT = 40;
    private static final double WINDOW_CHANCE = 0.3;
    private static final double CHAIN_CHANCE = 0.6;
    private static final double LIT_PILASTER_SHARE = 0.5;

    /**
     * One vault the lanes end in, square and walled 8 thick, its floor a storey under the lowest mouth and its ceiling corbelled in over the tallest gallery: piers stand on its lattice from the floor into the ceiling, tied under it by arched beams, and between them bridges and flights cross at every height, as {@link Carceri} flies them. Lamps hang on chains in the bays between the lines, where nothing walks; its walls carry pilasters on the lines, friezes at the mouths and battered windows onto the void between them.
     */
    private void carceri()
    {
        carceri = new Carceri(seed, node, rows, columns, random);
        int cx = node.centreX();
        int cz = node.centreZ();
        int radius = Carceri.RADIUS;
        int outer = radius + RING;
        int floor = carceri.floor;
        int spring = carceri.spring;
        int crown = spring + CORBELS * 2;
        int base = floor - Palatine.DECK - FOOTING;
        int roof = crown + ROOF;

        for (var box : Octagon.solid(cx, cz, outer, 0, base, roof, STONE))
            add(SHELL, box);
        vaultSteps(cx, cz, outer, base, roof);
        vaultWindows(cx, cz, floor, spring);
        for (var box : Octagon.solid(cx, cz, radius, 0, floor, spring - 1, AIR))
            add(VOID, box);
        for (int step = 1; step <= CORBELS; step++)
        {
            for (var box : Octagon.solid(cx, cz, radius - step * CORBEL_INSET, 0, spring + (step - 1) * 2, spring + step * 2 - 1, AIR))
                add(VOID, box);
            for (var edge : squareEdges(cx, cz, radius - step * CORBEL_INSET + 1, spring + (step - 1) * 2))
                add(DETAIL, edge);
        }
        for (var box : Octagon.solid(cx, cz, radius, 0, floor - Palatine.DECK, floor - 1, DECK))
            add(TERRACES, box);

        piers(floor, spring, crown);
        beams(cx, cz, spring, crown);
        for (int pier = 0; pier < carceri.piers(); pier++)
        {
            for (int level = 1; level <= carceri.top; level++)
            {
                if (carceri.hasLedge(pier, level))
                    pierLedge(carceri.pierX(pier), carceri.levelY(level), carceri.pierZ(pier));
            }
        }
        for (var mouth : carceri.mouths)
        {
            var lane = mouth.lane();
            int nodeU = lane.axis() == Lane.Axis.X ? cx : cz;
            balcony(lane.axis(), nodeU, mouth.side(), carceri.levelY(mouth.level()), lane.innerMin(), lane.innerMax());
        }
        for (var spur : carceri.spurs)
            falseDoorSpur(spur, spur.axis() == Lane.Axis.X ? cx : cz);
        for (var flown : carceri.flown)
        {
            var walk = flown.walk();
            if (walk.low() == walk.high())
                arch(walk);
            layWalk(walk);
        }
        vaultFloor(cx, cz, floor);
        vaultWalls(cx, cz, floor, spring);
        chains(floor, spring, crown);
        mouthSockets();
    }

    /** Square rings of light round the four edges of one layer, at Chebyshev distance {@code reach} from the middle. */
    private static List<PlanBox> squareEdges(int cx, int cz, int reach, int y)
    {
        return List.of(
                PlanBox.of(cx - reach, y, cz - reach, cx + reach, y, cz - reach, LIGHT, true),
                PlanBox.of(cx - reach, y, cz + reach, cx + reach, y, cz + reach, LIGHT, true),
                PlanBox.of(cx - reach, y, cz - reach, cx - reach, y, cz + reach, LIGHT, true),
                PlanBox.of(cx + reach, y, cz - reach, cx + reach, y, cz + reach, LIGHT, true));
    }

    /** The vault's underside stepping down into the abyss to a point, its crown stepping up, every tier's edge lit, and a line of light up each corner. */
    private void vaultSteps(int cx, int cz, int outer, int base, int roof)
    {
        for (int tier = 0; ; tier++)
        {
            int reach = outer - 6 - tier * 10;
            int y1 = base - tier * 8 - 1;
            int y0 = y1 - 7;
            if (reach < 10 || y0 < Palatine.MIN_Y)
                break;
            add(SHELL, PlanBox.of(cx - reach, y0, cz - reach, cx + reach, y1, cz + reach, STONE));
            for (var edge : squareEdges(cx, cz, reach, y0))
                add(DETAIL, edge);
        }
        int crownTop = roof;
        for (int tier = 0; tier < 4; tier++)
        {
            int reach = outer - 8 - tier * 12;
            int y0 = roof + 1 + tier * 6;
            if (y0 + 5 > Palatine.MAX_Y)
                break;
            add(SHELL, PlanBox.of(cx - reach, y0, cz - reach, cx + reach, y0 + 5, cz + reach, STONE));
            for (var edge : squareEdges(cx, cz, reach, y0 + 5))
                add(DETAIL, edge);
            crownTop = y0 + 5;
        }
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
                add(DETAIL, PlanBox.of(cx + sx * outer, base, cz + sz * outer, cx + sx * outer, roof, cz + sz * outer, LIGHT, true));
        }
        add(DETAIL, PlanBox.of(cx - 1, crownTop, cz - 1, cx, crownTop, cz, SOCKET, true));
    }

    /**
     * Battered windows through the walls onto the void, between the lines and clear of every gallery meeting the wall, at some storeys.
     */
    private void vaultWindows(int cx, int cz, int floor, int spring)
    {
        int radius = Carceri.RADIUS;
        for (var axis : Lane.Axis.values())
        {
            int[] lines = axis == Lane.Axis.X ? carceri.zs : carceri.xs;
            var lanes = axis == Lane.Axis.X ? rows : columns;
            int nodeU = axis == Lane.Axis.X ? cx : cz;
            int nodeV = axis == Lane.Axis.X ? cz : cx;
            var sites = new ArrayList<Integer>();
            for (int index = 1; index < lines.length; index++)
                sites.add(Math.floorDiv(lines[index - 1] + lines[index], 2));
            sites.add(Math.floorDiv(nodeV - radius + lines[0], 2));
            sites.add(Math.floorDiv(lines[lines.length - 1] + nodeV + radius, 2));
            for (int side : new int[] { -1, 1 })
            {
                int wall0 = side < 0 ? nodeU - radius - RING : nodeU + radius + 1;
                int wall1 = wall0 + RING - 1;
                for (int site : sites)
                {
                    if (Math.abs(site - nodeV) > radius - WINDOW_HALF - 4 || nearLane(lanes, site))
                        continue;
                    for (int y = floor + Palatine.STOREY / 2; y + WINDOW_HEIGHT <= spring - 8; y += Palatine.STOREY)
                    {
                        if (PalatineRandom.unit(PalatineRandom.hash(seed, CARCERI_SALT, axis.ordinal(), side, site, y)) >= WINDOW_CHANCE)
                            continue;
                        var across = axis == Lane.Axis.X ? Lane.Axis.Z : Lane.Axis.X;
                        battered(across, site - WINDOW_HALF, site + WINDOW_HALF, y, y + WINDOW_HEIGHT - 1, wall0, wall1, false);
                    }
                }
            }
        }
    }

    private static boolean nearLane(List<Lane> lanes, int v)
    {
        for (var lane : lanes)
        {
            if (v + WINDOW_HALF + 6 >= lane.outerMin() && v - WINDOW_HALF - 6 <= lane.outerMax())
                return true;
        }
        return false;
    }

    /** Each pier from the floor into the ceiling, its corners reeded and now and then a line of light up a face. */
    private void piers(int floor, int spring, int crown)
    {
        int half = Carceri.PIER_HALF;
        for (int pier = 0; pier < carceri.piers(); pier++)
        {
            int x = carceri.pierX(pier);
            int z = carceri.pierZ(pier);
            add(DECKS, PlanBox.of(x - half, floor - Palatine.DECK, z - half, x + half - 1, crown + 1, z + half - 1, STONE));
            for (int sx : new int[] { -half, half - 2 })
            {
                for (int sz : new int[] { -half, half - 2 })
                    add(DETAIL, PlanBox.of(x + sx, floor, z + sz, x + sx + 1, spring - 1, z + sz + 1, REEDED, PlanBox.DRESS_STONE));
            }
            long hash = PalatineRandom.hash(seed, CARCERI_SALT, x, z);
            for (int face = 0; face < 4; face++)
            {
                if (PalatineRandom.unit(PalatineRandom.hash(hash, face)) >= 0.4)
                    continue;
                int fx = face == 2 ? x - half : face == 3 ? x + half - 1 : x;
                int fz = face == 0 ? z - half : face == 1 ? z + half - 1 : z;
                add(DETAIL, PlanBox.of(fx, floor, fz, fx, spring - 1, fz, LIGHT, true));
            }
            for (int level = 1; level <= carceri.top; level++)
            {
                if (!carceri.hasLedge(pier, level))
                    continue;
                int y = carceri.levelY(level) + 3;
                add(DETAIL, PlanBox.of(x - half, y, z - half, x + half - 1, y, z - half, GLYPH, PlanBox.DRESS_STONE));
                add(DETAIL, PlanBox.of(x - half, y, z + half - 1, x + half - 1, y, z + half - 1, GLYPH, PlanBox.DRESS_STONE));
                add(DETAIL, PlanBox.of(x - half, y, z - half, x - half, y, z + half - 1, GLYPH, PlanBox.DRESS_STONE));
                add(DETAIL, PlanBox.of(x + half - 1, y, z - half, x + half - 1, y, z + half - 1, GLYPH, PlanBox.DRESS_STONE));
            }
        }
    }

    /**
     * Beams along every line under the ceiling, from pier to pier and from the outermost piers to the walls, each arched from the piers it springs from, so the ceiling is a grid of coffers.
     */
    private void beams(int cx, int cz, int spring, int crown)
    {
        int half = Carceri.PIER_HALF;
        int radius = Carceri.RADIUS;
        for (var axis : Lane.Axis.values())
        {
            int[] along = axis == Lane.Axis.X ? carceri.xs : carceri.zs;
            int[] across = axis == Lane.Axis.X ? carceri.zs : carceri.xs;
            int nodeU = axis == Lane.Axis.X ? cx : cz;
            for (int line : across)
            {
                var stretches = new ArrayList<int[]>();
                stretches.add(new int[] { nodeU - radius, along[0] - half - 1 });
                for (int index = 1; index < along.length; index++)
                    stretches.add(new int[] { along[index - 1] + half, along[index] - half - 1 });
                stretches.add(new int[] { along[along.length - 1] + half, nodeU + radius });
                for (int[] stretch : stretches)
                    beam(axis, stretch[0], stretch[1], line, spring, crown);
            }
        }
    }

    private void beam(Lane.Axis axis, int u0, int u1, int line, int spring, int crown)
    {
        if (u0 > u1)
            return;
        int half = Carceri.PIER_HALF;
        double middle = (u0 + u1) / 2.0;
        double span = (u1 - u0 + 1) / 2.0;
        int runStart = u0;
        int runBottom = Integer.MIN_VALUE;
        for (int u = u0; u <= u1 + 1; u++)
        {
            int bottom = Integer.MAX_VALUE;
            if (u <= u1)
            {
                double d = Math.min(1, Math.abs(u - middle) / span);
                bottom = spring - Carceri.BEAM + (int) Math.round((Carceri.BEAM - 2) * Math.sqrt(1 - d * d));
            }
            if (u == u0)
            {
                runBottom = bottom;
                continue;
            }
            if (bottom == runBottom)
                continue;
            box(DECKS, axis, runStart, u - 1, runBottom, crown + 1, line - half, line + half - 1, STONE);
            runStart = u;
            runBottom = bottom;
        }
        box(DETAIL, axis, u0, u1, spring - Carceri.BEAM, crown, line - 1, line - 1, LIGHT, true);
    }

    /** A pier's ledge at one level, a slab round all four faces with its outer edge lit, and a spot on its corner. */
    private void pierLedge(int x, int y, int z)
    {
        int half = Carceri.PIER_HALF;
        int reach = half + Carceri.LEDGE;
        int y0 = y - Palatine.DECK;
        int y1 = y - 1;
        add(TERRACES, PlanBox.of(x - reach, y0, z - reach, x + reach - 1, y1, z - half - 1, DECK));
        add(TERRACES, PlanBox.of(x - reach, y0, z + half, x + reach - 1, y1, z + reach - 1, DECK));
        add(TERRACES, PlanBox.of(x - reach, y0, z - half, x - half - 1, y1, z + half - 1, DECK));
        add(TERRACES, PlanBox.of(x + half, y0, z - half, x + reach - 1, y1, z + half - 1, DECK));
        int edge = y - 2;
        add(DETAIL, PlanBox.of(x - reach, edge, z - reach, x + reach - 1, edge, z - reach, LIGHT, true));
        add(DETAIL, PlanBox.of(x - reach, edge, z + reach - 1, x + reach - 1, edge, z + reach - 1, LIGHT, true));
        add(DETAIL, PlanBox.of(x - reach, edge, z - reach, x - reach, edge, z + reach - 1, LIGHT, true));
        add(DETAIL, PlanBox.of(x + reach - 1, edge, z - reach, x + reach - 1, edge, z + reach - 1, LIGHT, true));
        spots.add(new CellPlan.Spot(x - reach, y, z - reach, "landing"));
    }

    /** A slab against a wall's inner face at a mouth or a false door, its front edge lit. */
    private void balcony(Lane.Axis axis, int nodeU, int side, int y, int v0, int v1)
    {
        int face = nodeU + side * Carceri.RADIUS;
        int front = face - side * (Carceri.BALCONY - 1);
        box(TERRACES, axis, Math.min(face, front), Math.max(face, front), y - Palatine.DECK, y - 1, v0, v1, DECK);
        box(DETAIL, axis, front, front, y - 2, y - 2, v0, v1, LIGHT, true);
    }

    /** The balcony a spur ends on, and over it a door carved blind into the wall: a dark frame round a lit one, a column of glyphs and now and then an empty socket. */
    private void falseDoorSpur(Carceri.Spur spur, int nodeU)
    {
        var axis = spur.axis();
        int v = spur.across();
        int y = spur.y();
        balcony(axis, nodeU, spur.side(), y, v - Carceri.SPUR_HALF, v + Carceri.SPUR_HALF);
        int wall = nodeU + spur.side() * (Carceri.RADIUS + 1);
        frameAcross(axis, wall, v - 7, v + 7, y, y + Carceri.DOOR, CARVED_DARK);
        frameAcross(axis, wall, v - 4, v + 4, y + 3, y + Carceri.DOOR - 3, CARVED);
        box(DETAIL, axis, wall, wall, y + 5, y + Carceri.DOOR - 5, v, v, GLYPH, PlanBox.DRESS_STONE);
        if (PalatineRandom.unit(PalatineRandom.hash(seed, CARCERI_SALT, axis.ordinal(), spur.side(), v, y)) < 0.3)
            box(DETAIL, axis, wall, wall, y + Carceri.DOOR / 2, y + Carceri.DOOR / 2 + 1, v, v, SOCKET, PlanBox.DRESS_STONE);
        spot(axis, nodeU + spur.side() * (Carceri.RADIUS - 2), y, v, "landing");
    }

    /** Stone under a bridge, arched from the piers at its ends to nothing at its middle. */
    private void arch(Walk walk)
    {
        double middle = (walk.from() + walk.to()) / 2.0;
        double span = (walk.to() - walk.from() + 1) / 2.0;
        int under = walk.low() - Palatine.DECK - 1;
        int runStart = walk.from();
        int runDepth = -1;
        for (int u = walk.from(); u <= walk.to() + 1; u++)
        {
            int depth = -1;
            if (u <= walk.to())
            {
                double d = Math.min(1, Math.abs(u - middle) / span);
                depth = (int) Math.round(ARCH * (1 - Math.sqrt(1 - d * d)));
            }
            if (u == walk.from())
            {
                runDepth = depth;
                continue;
            }
            if (depth == runDepth)
                continue;
            if (runDepth > 0)
                box(FLIGHTS, walk.axis(), runStart, u - 1, under - runDepth + 1, under, walk.across() - walk.half(), walk.across() + walk.half(), STONE);
            runStart = u;
            runDepth = depth;
        }
    }

    /** The vault floor's mosaic: a slate border, a green line along every line of the lattice between the piers' feet and a lozenge in every bay; a spot in each bay. */
    private void vaultFloor(int cx, int cz, int floor)
    {
        int radius = Carceri.RADIUS;
        int y = floor - 1;
        for (var box : Octagon.ring(cx, cz, radius, 0, radius - 2, 0, y, y, MOSAIC_SLATE, false))
            add(DETAIL, PlanBox.of(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ(), MOSAIC_SLATE, PlanBox.DRESS_DECK));
        for (int x : carceri.xs)
            add(DETAIL, PlanBox.of(x, y, cz - radius + 2, x, y, cz + radius - 2, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        for (int z : carceri.zs)
            add(DETAIL, PlanBox.of(cx - radius + 2, y, z, cx + radius - 2, y, z, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        var list = passes.get(DETAIL);
        for (int ix = 1; ix < carceri.xs.length; ix++)
        {
            for (int iz = 1; iz < carceri.zs.length; iz++)
            {
                int x = Math.floorDiv(carceri.xs[ix - 1] + carceri.xs[ix], 2);
                int z = Math.floorDiv(carceri.zs[iz - 1] + carceri.zs[iz], 2);
                int alongReach = (carceri.xs[ix] - carceri.xs[ix - 1]) / 2 - 8;
                int acrossReach = (carceri.zs[iz] - carceri.zs[iz - 1]) / 2 - 8;
                if (alongReach > 4 && acrossReach > 4)
                {
                    PalatineForms.lozenge(list, Lane.Axis.X, x, z, y, alongReach, acrossReach, MOSAIC_SLATE, PlanBox.DRESS_DECK);
                    PalatineForms.lozenge(list, Lane.Axis.X, x, z, y, Math.max(2, alongReach / 3), Math.max(2, acrossReach / 3), MOSAIC_GREEN, PlanBox.DRESS_DECK);
                }
                spots.add(new CellPlan.Spot(x, floor, z, "floor"));
            }
        }
    }

    /** Pilasters up the walls where the lines meet them, some with a line of light at their heart, a frieze of glyphs at every mouth's height and a line up each inner corner. */
    private void vaultWalls(int cx, int cz, int floor, int spring)
    {
        var heights = new IntRBTreeSet();
        for (var mouth : carceri.mouths)
            heights.add(carceri.levelY(mouth.level()) + 3);
        hallWalls(cx, cz, Carceri.RADIUS, floor, spring, carceri.xs, carceri.zs, heights, CARCERI_SALT);
    }

    /** A square hall's walls dressed: reeded pilasters where its lines meet them, half with light at their heart, glyph friezes at the heights given and a line of light up each inner corner. */
    private void hallWalls(int cx, int cz, int radius, int floor, int spring, int[] xs, int[] zs, IntRBTreeSet friezes, long salt)
    {
        for (var axis : Lane.Axis.values())
        {
            int[] lines = axis == Lane.Axis.X ? zs : xs;
            int nodeU = axis == Lane.Axis.X ? cx : cz;
            for (int side : new int[] { -1, 1 })
            {
                int face = nodeU + side * (radius + 1);
                for (int line : lines)
                {
                    box(DETAIL, axis, face, face, floor, spring - 1, line - 3, line + 2, REEDED, PlanBox.DRESS_STONE);
                    if (PalatineRandom.unit(PalatineRandom.hash(seed, salt, axis.ordinal(), side, line)) < LIT_PILASTER_SHARE)
                        box(DETAIL, axis, face, face, floor, spring - 1, line, line, LIGHT, true);
                }
            }
        }
        for (int y : friezes)
        {
            for (var edge : squareEdges(cx, cz, radius + 1, y))
                add(DETAIL, PlanBox.of(edge.minX(), y, edge.minZ(), edge.maxX(), y, edge.maxZ(), GLYPH, PlanBox.DRESS_STONE));
        }
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                add(DETAIL, PlanBox.of(cx + sx * (radius + 1), floor, cz + sz * radius, cx + sx * (radius + 1), spring - 1, cz + sz * radius, LIGHT, true));
                add(DETAIL, PlanBox.of(cx + sx * radius, floor, cz + sz * (radius + 1), cx + sx * radius, spring - 1, cz + sz * (radius + 1), LIGHT, true));
            }
        }
    }

    /** In some bays between the lines, where nothing is flown, a lamp hung on a chain from the ceiling: a cap of living metal over a cube of light. */
    private void chains(int floor, int spring, int crown)
    {
        for (int ix = 1; ix < carceri.xs.length; ix++)
        {
            for (int iz = 1; iz < carceri.zs.length; iz++)
            {
                int x = Math.floorDiv(carceri.xs[ix - 1] + carceri.xs[ix], 2);
                int z = Math.floorDiv(carceri.zs[iz - 1] + carceri.zs[iz], 2);
                var hash = new PalatineRandom(seed, CARCERI_SALT, x, z);
                if (!hash.chance(CHAIN_CHANCE))
                    continue;
                int lamp = hash.between(floor + 40, Math.max(floor + 40, spring - 24));
                add(DETAIL, PlanBox.of(x, lamp + 1, z, x, crown - 1, z, METAL));
                add(DETAIL, PlanBox.of(x - 1, lamp, z - 1, x + 1, lamp, z + 1, METAL));
                add(DETAIL, PlanBox.of(x - 1, lamp - 3, z - 1, x + 1, lamp - 1, z + 1, LIGHT));
                add(DETAIL, PlanBox.of(x, lamp - 4, z, x, lamp - 4, z, METAL));
            }
        }
    }

    // The Hypostyle

    private static final long HYPOSTYLE_SALT = 0x6879706F7374796CL;
    /** How deep the ceiling's beams hang under its coffers. */
    private static final int COFFER = 8;
    private static final int PLINTH = Hypostyle.COLUMN + 2;
    private static final double CLERESTORY_CHANCE = 0.45;

    /**
     * A square hall the lanes end in, walled 8 thick as the Carceri is, and filled with a forest of columns, one to each of its cells, from the floor to beams under a coffered ceiling, each on a plinth and under a flared capital wherever it meets a deck, banded with glyphs and lit at the neck. Its decks stand or hang in stacks over the cells as {@link Hypostyle} lays them, their open edges lit and green lines inlaid along the lines between the cells, where the flights climb between them. High in its walls clerestory windows open onto the void.
     */
    private void hypostyle()
    {
        hypostyle = new Hypostyle(seed, node, rows, columns, random);
        var hall = hypostyle;
        int cx = node.centreX();
        int cz = node.centreZ();
        int radius = Hypostyle.RADIUS;
        int outer = radius + RING;
        int floor = hall.levels[0];
        int spring = hall.spring;
        int crown = spring + COFFER;
        int base = floor - Palatine.DECK - FOOTING;
        int roof = crown + ROOF;

        for (var box : Octagon.solid(cx, cz, outer, 0, base, roof, STONE))
            add(SHELL, box);
        vaultSteps(cx, cz, outer, base, roof);
        cornice(cx, cz, outer, roof);
        for (int line = 1; line < Hypostyle.CELLS; line++)
        {
            int x = hall.lineAt(line, Lane.Axis.X);
            int z = hall.lineAt(line, Lane.Axis.Z);
            for (int side : new int[] { -1, 1 })
            {
                add(DETAIL, PlanBox.of(x, base, cz + side * outer, x, roof - 7, cz + side * outer, LIGHT, true));
                add(DETAIL, PlanBox.of(cx + side * outer, base, z, cx + side * outer, roof - 7, z, LIGHT, true));
            }
        }
        clerestory(cx, cz, spring);
        for (var box : Octagon.solid(cx, cz, radius, 0, floor, crown - 1, AIR))
            add(VOID, box);
        for (var box : Octagon.solid(cx, cz, radius, 0, floor - Palatine.DECK, floor - 1, DECK))
            add(TERRACES, box);

        coffers(cx, cz, spring, crown);
        hallDecks();
        for (int a = 0; a < Hypostyle.CELLS; a++)
        {
            for (int b = 0; b < Hypostyle.CELLS; b++)
            {
                if (hall.hasColumn(hall.cell(a, b)))
                    column(hall.cell(a, b), hall.columnX(a), hall.columnZ(b));
            }
        }
        for (var walk : hall.flights)
            layWalk(walk);

        var xs = new int[Hypostyle.CELLS - 1];
        var zs = new int[Hypostyle.CELLS - 1];
        for (int line = 1; line < Hypostyle.CELLS; line++)
        {
            xs[line - 1] = hall.lineAt(line, Lane.Axis.X);
            zs[line - 1] = hall.lineAt(line, Lane.Axis.Z);
        }
        var friezes = new IntRBTreeSet();
        for (var mouth : hall.mouths)
            friezes.add(hall.levels[mouth.level()] + 3);
        hallWalls(cx, cz, radius, floor, spring, xs, zs, friezes, HYPOSTYLE_SALT);
        deckSpots();
        mouthSockets();
    }

    /** A gorge flaring out round the top of the hall's walls, two steps of it, a line of light under the lip. */
    private void cornice(int cx, int cz, int outer, int roof)
    {
        for (int step = 1; step <= 2; step++)
        {
            int y0 = roof - 6 + step * 2;
            for (var box : Octagon.ring(cx, cz, outer + step, 0, outer + step - 1, 0, y0, y0 + 1, STONE, false))
                add(SHELL, box);
        }
        for (var edge : squareEdges(cx, cz, outer + 1, roof - 4))
            add(DETAIL, edge);
    }

    /** Battered windows high in the walls between the columns' lines, onto the void, clear of every gallery meeting the wall, over the highest deck. */
    private void clerestory(int cx, int cz, int spring)
    {
        var hall = hypostyle;
        int radius = Hypostyle.RADIUS;
        int y0 = hall.levels[hall.top] + Palatine.STOREY / 2;
        for (var axis : Lane.Axis.values())
        {
            var lanes = axis == Lane.Axis.X ? rows : columns;
            var across = axis == Lane.Axis.X ? Lane.Axis.Z : Lane.Axis.X;
            int nodeU = axis == Lane.Axis.X ? cx : cz;
            for (int side : new int[] { -1, 1 })
            {
                int wall0 = side < 0 ? nodeU - radius - RING : nodeU + radius + 1;
                int wall1 = wall0 + RING - 1;
                for (int index = 0; index < Hypostyle.CELLS; index++)
                {
                    int site = across == Lane.Axis.X ? hall.columnX(index) : hall.columnZ(index);
                    if (nearLane(lanes, site))
                        continue;
                    for (int y = y0; y + WINDOW_HEIGHT <= spring - 4; y += Palatine.STOREY)
                    {
                        if (PalatineRandom.unit(PalatineRandom.hash(seed, HYPOSTYLE_SALT, axis.ordinal(), side, site, y)) >= CLERESTORY_CHANCE)
                            continue;
                        battered(across, site - WINDOW_HALF, site + WINDOW_HALF, y, y + WINDOW_HEIGHT - 1, wall0, wall1, false);
                    }
                }
            }
        }
    }

    /** Beams along every row of columns under the ceiling, so its coffers lie over the lines between, each with a lamp of light set in its top. */
    private void coffers(int cx, int cz, int spring, int crown)
    {
        var hall = hypostyle;
        int radius = Hypostyle.RADIUS;
        for (int index = 0; index < Hypostyle.CELLS; index++)
        {
            int x = hall.columnX(index);
            int z = hall.columnZ(index);
            add(DECKS, PlanBox.of(x - 3, spring, cz - radius, x + 2, crown, cz + radius, STONE));
            add(DECKS, PlanBox.of(cx - radius, spring, z - 3, cx + radius, crown, z + 2, STONE));
            add(DETAIL, PlanBox.of(x - 1, spring, cz - radius, x, spring, cz + radius, LIGHT, true));
            add(DETAIL, PlanBox.of(cx - radius, spring, z - 1, cx + radius, spring, z, LIGHT, true));
        }
        for (int a = 1; a < Hypostyle.CELLS; a++)
        {
            for (int b = 1; b < Hypostyle.CELLS; b++)
            {
                int x = hall.lineAt(a, Lane.Axis.X);
                int z = hall.lineAt(b, Lane.Axis.Z);
                add(DETAIL, PlanBox.of(x - 1, crown, z - 1, x, crown, z, LIGHT, true));
            }
        }
    }

    /** Every deck over the cells, merged along rows, its open edges lit and green lines inlaid along the lines between the cells. */
    private void hallDecks()
    {
        var hall = hypostyle;
        int cells = Hypostyle.CELLS;
        for (int level = 1; level <= hall.top; level++)
        {
            int y = hall.levels[level];
            for (int b = 0; b < cells; b++)
            {
                int z0 = hall.minZ + hall.cellStart(b);
                int z1 = hall.minZ + hall.cellEnd(b);
                for (int a = 0; a < cells; )
                {
                    if (!hall.deck(hall.cell(a, b), level))
                    {
                        a++;
                        continue;
                    }
                    int end = a;
                    while (end + 1 < cells && hall.deck(hall.cell(end + 1, b), level))
                        end++;
                    add(TERRACES, PlanBox.of(hall.minX + hall.cellStart(a), y - Palatine.DECK, z0, hall.minX + hall.cellEnd(end), y - 1, z1, DECK));
                    a = end + 1;
                }
            }
            for (int a = 0; a < cells; a++)
            {
                for (int b = 0; b < cells; b++)
                {
                    if (hall.deck(hall.cell(a, b), level))
                        deckEdges(a, b, level, y - 2);
                }
            }
        }
        for (int level = 0; level <= hall.top; level++)
        {
            int y = hall.levels[level] - 1;
            for (int line = 1; line < cells; line++)
            {
                int x = hall.lineAt(line, Lane.Axis.X);
                int z = hall.lineAt(line, Lane.Axis.Z);
                add(DETAIL, PlanBox.of(x, y, hall.minZ, x, y, hall.minZ + 2 * Hypostyle.RADIUS, MOSAIC_GREEN, PlanBox.DRESS_DECK));
                add(DETAIL, PlanBox.of(hall.minX, y, z, hall.minX + 2 * Hypostyle.RADIUS, y, z, MOSAIC_GREEN, PlanBox.DRESS_DECK));
            }
        }
    }

    /** A line of light along each side of a deck's cell that no deck of its level meets, wall sides aside. */
    private void deckEdges(int a, int b, int level, int y)
    {
        var hall = hypostyle;
        int cells = Hypostyle.CELLS;
        int x0 = hall.minX + hall.cellStart(a);
        int x1 = hall.minX + hall.cellEnd(a);
        int z0 = hall.minZ + hall.cellStart(b);
        int z1 = hall.minZ + hall.cellEnd(b);
        if (a > 0 && !hall.deck(hall.cell(a - 1, b), level))
            add(DETAIL, PlanBox.of(x0, y, z0, x0, y, z1, LIGHT, true));
        if (a < cells - 1 && !hall.deck(hall.cell(a + 1, b), level))
            add(DETAIL, PlanBox.of(x1, y, z0, x1, y, z1, LIGHT, true));
        if (b > 0 && !hall.deck(hall.cell(a, b - 1), level))
            add(DETAIL, PlanBox.of(x0, y, z0, x1, y, z0, LIGHT, true));
        if (b < cells - 1 && !hall.deck(hall.cell(a, b + 1), level))
            add(DETAIL, PlanBox.of(x0, y, z1, x1, y, z1, LIGHT, true));
    }

    /**
     * One column from the floor into the ceiling's beams: a plinth on every deck it stands through, a band of glyphs over it at every level, a flared capital under every deck it holds and under the ceiling, and a ring of light at the neck below each.
     */
    private void column(int cell, int x, int z)
    {
        var hall = hypostyle;
        int shaft = Hypostyle.COLUMN;
        int floor = hall.levels[0];
        for (var box : Octagon.solid(x, z, shaft, 1, floor, hall.spring - 1, STONE))
            add(FLIGHTS, box);
        for (int level = 0; level <= hall.top; level++)
        {
            int y = hall.levels[level];
            if (hall.deck(cell, level))
            {
                for (var box : Octagon.solid(x, z, PLINTH, 2, y, y, STONE))
                    add(FLIGHTS, box);
                for (var box : Octagon.solid(x, z, PLINTH - 1, 2, y + 1, y + 1, STONE))
                    add(FLIGHTS, box);
            }
            shaftFaces(x, z, y + 5, y + 5, GLYPH, PlanBox.DRESS_STONE);
            if (level > 0 && hall.deck(cell, level))
                capital(x, z, y - Palatine.DECK - 1);
        }
        capital(x, z, hall.spring - 1);
    }

    /** A capital flaring to its widest at {@code top}, with a ring of light round the neck under it. */
    private void capital(int x, int z, int top)
    {
        for (var box : Octagon.solid(x, z, PLINTH, 2, top, top, STONE))
            add(FLIGHTS, box);
        for (var box : Octagon.solid(x, z, PLINTH - 1, 2, top - 2, top - 1, STONE))
            add(FLIGHTS, box);
        shaftFaces(x, z, top - 4, top - 4, LIGHT, PlanBox.INLAY);
    }

    /** The four straight faces of a column's shaft, between two heights. */
    private void shaftFaces(int x, int z, int y0, int y1, PalatineMaterial material, int mode)
    {
        int shaft = Hypostyle.COLUMN;
        add(DETAIL, PlanBox.of(x - shaft, y0, z - shaft + 1, x - shaft, y1, z + shaft - 1, material, mode));
        add(DETAIL, PlanBox.of(x + shaft, y0, z - shaft + 1, x + shaft, y1, z + shaft - 1, material, mode));
        add(DETAIL, PlanBox.of(x - shaft + 1, y0, z - shaft, x + shaft - 1, y1, z - shaft, material, mode));
        add(DETAIL, PlanBox.of(x - shaft + 1, y0, z + shaft, x + shaft - 1, y1, z + shaft, material, mode));
    }

    /** A spot on every deck joined as one, on its cell nearest the hall's middle, in that cell's corner toward it, clear of the column and of the flights along the lines. */
    private void deckSpots()
    {
        var hall = hypostyle;
        int cells = Hypostyle.CELLS;
        int middle = cells - 1;
        for (int level = 0; level <= hall.top; level++)
        {
            var nearest = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
            for (int a = 0; a < cells; a++)
            {
                for (int b = 0; b < cells; b++)
                {
                    int id = hall.componentOf(hall.cell(a, b), level);
                    if (id < 0)
                        continue;
                    int cell = hall.cell(a, b);
                    int best = nearest.getOrDefault(id, -1);
                    if (best < 0 || offCentre(cell, middle) < offCentre(best, middle))
                        nearest.put(id, cell);
                }
            }
            var ids = nearest.keySet().toIntArray();
            java.util.Arrays.sort(ids);
            for (int id : ids)
            {
                int cell = nearest.get(id);
                int a = cell / cells;
                int b = cell % cells;
                int x = 2 * a < middle ? hall.cellEnd(a) - 3 : hall.cellStart(a) + 3;
                int z = 2 * b < middle ? hall.cellEnd(b) - 3 : hall.cellStart(b) + 3;
                spots.add(new CellPlan.Spot(hall.minX + x, hall.levels[level], hall.minZ + z, "deck"));
            }
        }
    }

    /** How far a cell lies from the hall's middle, twice over, as the sum of its steps along each axis. */
    private static int offCentre(int cell, int middle)
    {
        return Math.abs(2 * (cell / Hypostyle.CELLS) - middle) + Math.abs(2 * (cell % Hypostyle.CELLS) - middle);
    }

    // The Audience

    private static final long AUDIENCE_SALT = 0x61756469656E6365L;
    /** Between the columns along a tier's front. */
    private static final int COLONNADE = 18;
    private static final int TIER_COLUMN = 2;
    /** The local height of the far Seat's dais foot and the middle of its depth, which the empty seat stands on and about. */
    private static final int DAIS_FOOT = -70;
    private static final int SEAT_MIDDLE = 67;
    /** The local depth of the front of the dais's top step. */
    private static final int DAIS_TOP_FRONT = 8;
    private static final int DAIS_TOP = -20;
    private static final double AUDIENCE_WINDOW_CHANCE = 0.35;
    /** How far each quarter's lozenge and lamp lie from the middle along both axes. */
    private static final int COURT_QUARTER = 66;

    /**
     * The largest single volume of the halls, walled 8 thick and empty but for the seat at its middle, from a court on the abyss's top to a vault corbelled in under the world's top. Tiers ring its walls where {@link Audience} lays them, each colonnaded along its lit front under the one above and banded with glyphs on the wall behind, and flights hang along the walls before them. The seat repeats the far Seat in small, turned the same way, on a dais climbed by one flight up its front; sockets line its piers, its dais and the walls between the tiers, for the shards that sat in them. Windows open onto the void over the highest tier, and lamps hang over the court on chains from the vault.
     */
    private void audience()
    {
        audience = new Audience(seed, node, rows, columns, random);
        var hall = audience;
        int cx = node.centreX();
        int cz = node.centreZ();
        int radius = Audience.RADIUS;
        int outer = radius + RING;
        int floor = Audience.FLOOR;
        int spring = Audience.SPRING;
        int crown = spring + CORBELS * 2;
        int base = floor - Palatine.DECK - FOOTING;
        int roof = crown + ROOF;

        for (var box : Octagon.solid(cx, cz, outer, 0, base, roof, STONE))
            add(SHELL, box);
        vaultSteps(cx, cz, outer, base, roof);
        cornice(cx, cz, outer, roof);
        for (int offset = -4 * COLONNADE; offset <= 4 * COLONNADE; offset += 2 * COLONNADE)
        {
            for (int side : new int[] { -1, 1 })
            {
                add(DETAIL, PlanBox.of(cx + offset, base, cz + side * outer, cx + offset, roof - 7, cz + side * outer, LIGHT, true));
                add(DETAIL, PlanBox.of(cx + side * outer, base, cz + offset, cx + side * outer, roof - 7, cz + offset, LIGHT, true));
            }
        }
        audienceWindows(cx, cz, spring);
        for (var box : Octagon.solid(cx, cz, radius, 0, floor, spring - 1, AIR))
            add(VOID, box);
        for (int step = 1; step <= CORBELS; step++)
        {
            for (var box : Octagon.solid(cx, cz, radius - step * CORBEL_INSET, 0, spring + (step - 1) * 2, spring + step * 2 - 1, AIR))
                add(VOID, box);
            for (var edge : squareEdges(cx, cz, radius - step * CORBEL_INSET + 1, spring + (step - 1) * 2))
                add(DETAIL, edge);
        }
        add(DETAIL, PlanBox.of(cx - 6, crown - 1, cz - 6, cx + 5, crown - 1, cz + 5, LIGHT, true));
        for (var box : Octagon.solid(cx, cz, radius, 0, floor - Palatine.DECK, floor - 1, DECK))
            add(TERRACES, box);

        tiers();
        colonnades();
        seat(cx, cz, floor);
        for (var walk : hall.flights)
            layWalk(walk);
        court(cx, cz, floor);
        var lines = new int[5];
        for (int index = 0; index < lines.length; index++)
            lines[index] = (index - 2) * 2 * COLONNADE;
        var xs = java.util.Arrays.stream(lines).map(offset -> cx + offset).toArray();
        var zs = java.util.Arrays.stream(lines).map(offset -> cz + offset).toArray();
        var friezes = new IntRBTreeSet();
        for (int level = 1; level <= hall.top; level++)
            friezes.add(hall.levels[level] + 3);
        hallWalls(cx, cz, radius, floor, spring, xs, zs, friezes, AUDIENCE_SALT);
        wallSockets();
        audienceLamps(cx, cz, floor, crown);
        mouthSockets();
    }

    /** Every stretch of every tier against its wall, its front and cut ends lit, and a spot in a corner of each tier joined to the court. */
    private void tiers()
    {
        var hall = audience;
        for (int index = 0; index < hall.stretches.size(); index++)
        {
            var stretch = hall.stretches.get(index);
            var wall = stretch.wall();
            int y = hall.levels[stretch.level()];
            int face = hall.face(wall);
            int front = hall.front(wall);
            var along = wall.along();
            box(TERRACES, along, stretch.u0(), stretch.u1(), y - Palatine.DECK, y - 1, Math.min(face, front), Math.max(face, front), DECK);
            box(DETAIL, along, stretch.u0(), stretch.u1(), y - 2, y - 2, front, front, LIGHT, true);
            int min = hall.alongMiddle(wall) - Audience.RADIUS;
            int max = hall.alongMiddle(wall) + Audience.RADIUS;
            for (int end : new int[] { stretch.u0(), stretch.u1() })
            {
                if (end != min && end != max)
                    box(DETAIL, along, end, end, y - 2, y - 2, Math.min(face, front), Math.max(face, front), LIGHT, true);
            }
        }
        for (int level = 1; level <= hall.top; level++)
            tierSpot(level);
    }

    /** A spot at a tier's lit front, between two columns, on the first wall from one turned by the level where a stretch joined to the court holds one. */
    private void tierSpot(int level)
    {
        var hall = audience;
        int reach = Audience.RADIUS - Audience.TIER - 4;
        for (int turn = 0; turn < Audience.WALLS.size(); turn++)
        {
            var wall = Audience.WALLS.get((level + turn) % Audience.WALLS.size());
            int middle = hall.alongMiddle(wall);
            for (int offset = COLONNADE / 2; offset <= reach; offset += COLONNADE)
            {
                for (int sign : new int[] { -1, 1 })
                {
                    int u = middle + sign * offset;
                    for (int index = 0; index < hall.stretches.size(); index++)
                    {
                        var stretch = hall.stretches.get(index);
                        if (stretch.level() == level && stretch.wall().equals(wall) && hall.reached[index] && stretch.u0() + 3 <= u && stretch.u1() - 3 >= u)
                        {
                            spot(wall.along(), u, hall.levels[level], hall.front(wall), "tier");
                            return;
                        }
                    }
                }
            }
        }
    }

    /** Columns along each tier's front, holding up the tier over it, from the court for the lowest; none where a tier is cut or a flight lands. */
    private void colonnades()
    {
        var hall = audience;
        int reach = Audience.RADIUS - Audience.TIER - 4;
        for (int level = 0; level < hall.top; level++)
        {
            int y0 = hall.levels[level];
            int y1 = hall.levels[level + 1] - Palatine.DECK - 1;
            for (var wall : Audience.WALLS)
            {
                int middle = hall.alongMiddle(wall);
                int v = hall.front(wall) + wall.side() * (TIER_COLUMN + 1);
                for (int offset = -(reach / COLONNADE) * COLONNADE; offset <= reach; offset += COLONNADE)
                {
                    int u = middle + offset;
                    int u0 = u - TIER_COLUMN - 3;
                    int u1 = u + TIER_COLUMN + 3;
                    if (hall.cutAt(level, wall, u0, u1) || hall.cutAt(level + 1, wall, u0, u1) || hall.landsAt(level, wall, u0, u1) || hall.landsAt(level + 1, wall, u0, u1))
                        continue;
                    int x = wall.normal() == Lane.Axis.X ? v : u;
                    int z = wall.normal() == Lane.Axis.X ? u : v;
                    for (var box : Octagon.solid(x, z, TIER_COLUMN, 1, y0, y1, STONE))
                        add(FLIGHTS, box);
                    for (var box : Octagon.solid(x, z, TIER_COLUMN + 1, 1, y1 - 1, y1, STONE))
                        add(FLIGHTS, box);
                    for (var box : Octagon.solid(x, z, TIER_COLUMN + 1, 1, y0, y0, STONE))
                        add(FLIGHTS, box);
                    add(DETAIL, PlanBox.of(x - TIER_COLUMN, y1 - 3, z - TIER_COLUMN, x + TIER_COLUMN, y1 - 3, z + TIER_COLUMN, LIGHT, PlanBox.INLAY));
                    add(DETAIL, PlanBox.of(x - TIER_COLUMN, y0 + 4, z - TIER_COLUMN, x + TIER_COLUMN, y0 + 4, z + TIER_COLUMN, GLYPH, PlanBox.DRESS_STONE));
                }
            }
        }
    }

    /**
     * The far Seat's shape in small at the hall's middle, from its dais up, its back toward the far Seat's bearing; its light as lines, its socket ringed with sockets, and one flight cut up the dais's front to its top, with a spot there before the seat.
     */
    private void seat(int cx, int cz, int floor)
    {
        var hall = audience;
        double scale = Audience.SEAT_SCALE;
        for (int[] box : PalatineSeat.shape())
        {
            if (box[4] <= DAIS_FOOT)
                continue;
            int y0 = floor + (int) Math.round((Math.max(box[1], DAIS_FOOT) - DAIS_FOOT) * scale);
            int y1 = Math.max(y0, floor + (int) Math.round((box[4] - DAIS_FOOT) * scale) - 1);
            int p0 = (int) Math.round(box[0] * scale);
            int p1 = Math.max(p0, (int) Math.round(box[3] * scale) - 1);
            int f0 = (int) Math.round((box[2] - SEAT_MIDDLE) * scale);
            int f1 = Math.max(f0, (int) Math.round((box[5] - SEAT_MIDDLE) * scale) - 1);
            boolean lit = box[6] > 0;
            seatBox(lit ? DETAIL : DECKS, f0, f1, y0, y1, p0, p1, lit ? LIGHT : STONE, PlanBox.SET);
        }
        // Sockets up the faces of the back's piers and along the dais's steps
        int pier = (int) Math.round(69 * scale);
        int back = (int) Math.round((100 - SEAT_MIDDLE) * scale);
        for (int y = floor + 24; y < floor + (int) Math.round((215 - DAIS_FOOT) * scale) - 4; y += SOCKET_STEP)
        {
            seatBox(DETAIL, back, back, y, y, -pier, -pier, SOCKET, PlanBox.DRESS_STONE);
            seatBox(DETAIL, back, back, y, y, pier, pier, SOCKET, PlanBox.DRESS_STONE);
        }
        int[][] steps = { { -16, -70, -50, 112 }, { -4, -50, -34, 96 }, { 8, -34, -20, 82 } };
        for (int[] step : steps)
        {
            int f = (int) Math.round((step[0] - SEAT_MIDDLE) * scale);
            int y = floor + (int) Math.round(((step[1] + step[2]) / 2.0 - DAIS_FOOT) * scale);
            int reach = (int) Math.round(step[3] * scale) - 2;
            for (int p = -reach; p <= reach; p += SOCKET_STEP)
            {
                if (Math.abs(p) > Audience.WALK_HALF + 1)
                    seatBox(DETAIL, f, f, y, y, p, p, SOCKET, PlanBox.DRESS_STONE);
            }
        }

        int rise = (int) Math.round((DAIS_TOP - DAIS_FOOT) * scale);
        int frontTop = (int) Math.round((DAIS_TOP_FRONT - SEAT_MIDDLE) * scale);
        int high = frontTop + Audience.FLAT - 1;
        int low = high - (rise + 2 * Audience.FLAT) + 1;
        int middle = hall.facing == Lane.Axis.X ? cx : cz;
        int across = hall.facing == Lane.Axis.X ? cz : cx;
        int u0 = middle + hall.facingSide * low;
        int u1 = middle + hall.facingSide * high;
        var stair = new Walk(hall.facing, Math.min(u0, u1), Math.max(u0, u1), across, Audience.WALK_HALF, floor, floor + rise, hall.facingSide > 0);
        // Stone under the treads down to the court, so the flight is cut into the dais rather than laid over it
        for (int tread = 0; tread < rise; tread++)
        {
            int f = low + Audience.FLAT + tread;
            seatBox(DECKS, f, f, floor, floor + tread - 1, -Audience.WALK_HALF, Audience.WALK_HALF, STONE, PlanBox.SET);
        }
        layWalk(stair);
        int spotF = frontTop + Audience.FLAT + 1;
        int spotU = middle + hall.facingSide * spotF;
        spot(hall.facing, spotU, floor + rise, across, "seat");
    }

    /** A box of the seat in its own terms: {@code f} along its facing toward its back, {@code p} across it. */
    private void seatBox(int pass, int f0, int f1, int y0, int y1, int p0, int p1, PalatineMaterial material, int mode)
    {
        var hall = audience;
        int middle = hall.facing == Lane.Axis.X ? node.centreX() : node.centreZ();
        int across = hall.facing == Lane.Axis.X ? node.centreZ() : node.centreX();
        int a = middle + hall.facingSide * f0;
        int b = middle + hall.facingSide * f1;
        box(pass, hall.facing, Math.min(a, b), Math.max(a, b), y0, y1, across + p0, across + p1, material, mode);
    }

    /** The court's mosaic: a slate border inside the lowest columns, green lines from the dais to each wall's middle and a lozenge in each quarter round the seat; a spot in each quarter. */
    private void court(int cx, int cz, int floor)
    {
        int y = floor - 1;
        int border = Audience.RADIUS - Audience.TIER - 6;
        for (var box : Octagon.ring(cx, cz, border, 0, border - 2, 0, y, y, MOSAIC_SLATE, false))
            add(DETAIL, PlanBox.of(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ(), MOSAIC_SLATE, PlanBox.DRESS_DECK));
        add(DETAIL, PlanBox.of(cx - border, y, cz, cx + border, y, cz, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        add(DETAIL, PlanBox.of(cx, y, cz - border, cx, y, cz + border, MOSAIC_GREEN, PlanBox.DRESS_DECK));
        var list = passes.get(DETAIL);
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                int x = cx + sx * COURT_QUARTER;
                int z = cz + sz * COURT_QUARTER;
                PalatineForms.lozenge(list, Lane.Axis.X, x, z, y, 18, 18, MOSAIC_SLATE, PlanBox.DRESS_DECK);
                PalatineForms.lozenge(list, Lane.Axis.X, x, z, y, 6, 6, MOSAIC_GREEN, PlanBox.DRESS_DECK);
                spots.add(new CellPlan.Spot(x + sx * 8, floor, z, "floor"));
            }
        }
    }

    /** Battered windows onto the void over the highest tier, between the pilasters and clear of every gallery meeting the wall. */
    private void audienceWindows(int cx, int cz, int spring)
    {
        var hall = audience;
        int radius = Audience.RADIUS;
        int y0 = Math.max(hall.levels[hall.top], hall.laneTop) + Palatine.STOREY / 2;
        for (var wall : Audience.WALLS)
        {
            var lanes = wall.normal() == Lane.Axis.X ? rows : columns;
            int nodeU = hall.acrossMiddle(wall);
            int middle = hall.alongMiddle(wall);
            int wall0 = wall.side() < 0 ? nodeU - radius - RING : nodeU + radius + 1;
            int wall1 = wall0 + RING - 1;
            for (int offset = -3 * COLONNADE; offset <= 3 * COLONNADE; offset += 2 * COLONNADE)
            {
                int site = middle + offset;
                if (nearLane(lanes, site))
                    continue;
                for (int y = y0; y + WINDOW_HEIGHT <= spring - 8; y += Palatine.STOREY)
                {
                    if (PalatineRandom.unit(PalatineRandom.hash(seed, AUDIENCE_SALT, wall.normal().ordinal(), wall.side(), site, y)) >= AUDIENCE_WINDOW_CHANCE)
                        continue;
                    battered(wall.along(), site - WINDOW_HALF, site + WINDOW_HALF, y, y + WINDOW_HEIGHT - 1, wall0, wall1, false);
                }
            }
        }
    }

    /** A course of sockets on the walls halfway between every two tiers, between the columns. */
    private void wallSockets()
    {
        var hall = audience;
        for (int level = 0; level < hall.top; level++)
        {
            int y = (hall.levels[level] + hall.levels[level + 1]) / 2;
            for (var wall : Audience.WALLS)
            {
                int face = hall.face(wall) + wall.side();
                int middle = hall.alongMiddle(wall);
                for (int offset = -Audience.RADIUS + COLONNADE / 2; offset <= Audience.RADIUS - COLONNADE / 2; offset += COLONNADE)
                    box(DETAIL, wall.along(), middle + offset, middle + offset, y, y, face, face, SOCKET, PlanBox.DRESS_STONE);
            }
        }
    }

    /** A lamp over each quarter of the court, hung on a chain from the vault above the seat's head. */
    private void audienceLamps(int cx, int cz, int floor, int crown)
    {
        int seatTop = floor + (int) Math.round((330 - DAIS_FOOT) * Audience.SEAT_SCALE);
        for (int sx : new int[] { -1, 1 })
        {
            for (int sz : new int[] { -1, 1 })
            {
                int x = cx + sx * COURT_QUARTER;
                int z = cz + sz * COURT_QUARTER;
                var hash = new PalatineRandom(seed, AUDIENCE_SALT, x, z);
                int lamp = hash.between(seatTop + 16, seatTop + 64);
                add(DETAIL, PlanBox.of(x, lamp + 1, z, x, crown - 1, z, METAL));
                add(DETAIL, PlanBox.of(x - 2, lamp, z - 2, x + 2, lamp, z + 2, METAL));
                add(DETAIL, PlanBox.of(x - 2, lamp - 5, z - 2, x + 2, lamp - 1, z + 2, LIGHT));
                add(DETAIL, PlanBox.of(x - 1, lamp - 6, z - 1, x + 1, lamp - 6, z + 1, METAL));
            }
        }
    }

    // The voids between the bands

    private static final long QUADRANT_SALT = 0x7175616442726467L;
    private static final int[] BRIDGE_PLACES = { 116, 140, 180, 204 };
    private static final int MAX_BRIDGE_RISE = 3 * Palatine.STOREY;

    /**
     * The bridges flown across the void between two rows of galleries, or two columns, at their two places between the piers: each leaves a door in the nearest gallery on one side at its floor and climbs or falls to a door in the nearest on the other. The quadrant between nodes (qi, qj) and (qi + 1, qj + 1) is worked out the same by each cell it reaches.
     */
    private List<Walk> quadrantBridges(int qi, int qj, List<int[]> doors)
    {
        var random = new PalatineRandom(seed, QUADRANT_SALT, qi, qj);
        var walks = new ArrayList<Walk>();
        for (var axis : new Lane.Axis[] { Lane.Axis.Z, Lane.Axis.X })
        {
            var laneAxis = axis == Lane.Axis.Z ? Lane.Axis.X : Lane.Axis.Z;
            int nearLine = axis == Lane.Axis.Z ? qj : qi;
            int along = axis == Lane.Axis.Z ? qi : qj;
            var near = Lanes.of(seed, laneAxis, nearLine);
            var far = Lanes.of(seed, laneAxis, nearLine + 1);
            for (int place : BRIDGE_PLACES)
            {
                boolean wanted = random.chance(0.45);
                var a = outermost(near, true, random);
                var b = outermost(far, false, random);
                if (!wanted)
                    continue;
                int u = along * Palatine.PITCH + place;
                int node = place < Palatine.HALF ? along : along + 1;
                if (inStairHall(a, along, u) || inStairHall(b, along, u) || besideAudience(axis, node, nearLine, place))
                    continue;
                int floorA = a.floorAt(seed, node);
                int floorB = b.floorAt(seed, node);
                if (Math.abs(floorA - floorB) > MAX_BRIDGE_RISE)
                    continue;
                var walk = new Walk(axis, a.outerMax() + 1, b.outerMin() - 1, u, 2, Math.min(floorA, floorB), Math.max(floorA, floorB), floorA <= floorB);
                if (!clearOf(walk, walks))
                    continue;
                walks.add(walk);
                doors.add(new int[] { laneAxis.ordinal(), u, floorA, a.innerMax() + 1, a.outerMax() });
                doors.add(new int[] { laneAxis.ordinal(), u, floorB, b.outerMin(), b.innerMin() - 1 });
            }
        }
        return walks;
    }

    /** The gallery of a line nearest the void on one side of it, any one of a stack. */
    private static Lane outermost(List<Lane> lanes, boolean highSide, PalatineRandom random)
    {
        int best = highSide ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (var lane : lanes)
            best = highSide ? Math.max(best, lane.outerMax()) : Math.min(best, lane.outerMin());
        var nearest = new ArrayList<Lane>();
        for (var lane : lanes)
        {
            if ((highSide ? lane.outerMax() : lane.outerMin()) == best)
                nearest.add(lane);
        }
        return nearest.get(random.nextInt(nearest.size()));
    }

    /** Whether a bridge at this place would run into the walls of an Audience at either end of its span, which stand further out than any other hall's. */
    private static boolean besideAudience(Lane.Axis axis, int node, int nearLine, int place)
    {
        int fromNode = Math.min(place, Palatine.PITCH - place);
        if (fromNode > Audience.RADIUS + RING + 4)
            return false;
        for (int line : new int[] { nearLine, nearLine + 1 })
        {
            var pos = axis == Lane.Axis.Z ? new NodePos(node, line) : new NodePos(line, node);
            if (NodeKind.at(pos) == NodeKind.AUDIENCE)
                return true;
        }
        return false;
    }

    private boolean inStairHall(Lane lane, int span, int u)
    {
        int rise = Math.abs(lane.floorAt(seed, span + 1) - lane.floorAt(seed, span));
        if (rise == 0)
            return false;
        int middle = span * Palatine.PITCH + Palatine.HALF;
        return Math.abs(u - middle) <= rise / 2 + LANDING + 3;
    }

    private void quadrants()
    {
        for (int qi = node.i() - 1; qi <= node.i(); qi++)
        {
            for (int qj = node.j() - 1; qj <= node.j(); qj++)
            {
                var doors = new ArrayList<int[]>();
                for (var walk : quadrantBridges(qi, qj, doors))
                {
                    quadrantWalks.add(walk);
                    layWalk(walk);
                    int middle = (walk.from() + walk.to()) / 2;
                    spot(walk.axis(), middle, walk.feetAt(middle), walk.across(), "bridge");
                }
                for (int[] door : doors)
                    box(OPENING, Lane.Axis.values()[door[0]], door[1] - 2, door[1] + 2, door[2], door[2] + 4, door[3], door[4], AIR);
            }
        }
    }

    // The frame

    /**
     * Colossal piers on one lattice for the world, in the voids between the bands of galleries, some fluted with light, some bundles of conduits, tied by girders at a few heights. Under every gallery, keels at mid-span carry it from the abyss.
     */
    private void frame()
    {
        int a0 = Math.floorDiv(node.minX() - 40, PIER_GRID);
        int a1 = Math.floorDiv(node.maxX() + 40, PIER_GRID);
        int b0 = Math.floorDiv(node.minZ() - 40, PIER_GRID);
        int b1 = Math.floorDiv(node.maxZ() + 40, PIER_GRID);
        for (int a = a0; a <= a1; a++)
        {
            for (int b = b0; b <= b1; b++)
            {
                int pier = pierSize(a, b);
                if (pier == 0)
                    continue;
                int x = a * PIER_GRID + PIER_GRID / 2;
                int z = b * PIER_GRID + PIER_GRID / 2;
                var hash = new PalatineRandom(seed, PIER_SALT, a, b, 1);
                hash.nextLong();
                boolean conduit = hash.chance(0.2);
                if (conduit)
                    conduits(x, z);
                else
                    pier(x, z, pier, hash);
                if (!conduit && pierSize(a + 1, b) > 0 && !isConduit(a + 1, b))
                    girders(a, b, true, x, z, pier, pierSize(a + 1, b));
                if (!conduit && pierSize(a, b + 1) > 0 && !isConduit(a, b + 1))
                    girders(a, b, false, x, z, pier, pierSize(a, b + 1));
            }
        }
    }

    private boolean isConduit(int a, int b)
    {
        return conduitDrawn(seed, a, b);
    }

    private static boolean conduitDrawn(long seed, int a, int b)
    {
        var hash = new PalatineRandom(seed, PIER_SALT, a, b, 1);
        hash.nextLong();
        return hash.chance(0.2);
    }

    /**
     * Whether the frame draws a bundle of conduits at a lattice site rather than a pier, from the key alone: a node's hollow may still take it, so
     * what stands there is read from the plan or the world.
     */
    public static boolean conduitsDrawn(long seed, int a, int b)
    {
        return pierDrawn(seed, a, b) > 0 && conduitDrawn(seed, a, b);
    }

    /** The size of the pier the frame draws at a lattice site, or 0 where none is drawn: in the band of galleries, or by chance. */
    private static int pierDrawn(long seed, int a, int b)
    {
        int x = a * PIER_GRID + PIER_GRID / 2;
        int z = b * PIER_GRID + PIER_GRID / 2;
        var home = NodePos.containing(x, z);
        if (Math.abs(x - home.centreX()) < QUADRANT + 8 || Math.abs(z - home.centreZ()) < QUADRANT + 8)
            return 0;
        var hash = new PalatineRandom(seed, PIER_SALT, a, b);
        if (!hash.chance(0.55))
            return 0;
        return PIER_SIZES[hash.nextInt(PIER_SIZES.length)];
    }

    /** The size of the pier at this lattice site, or 0 where none stands: in the band of galleries, against a well, or by chance. */
    private int pierSize(int a, int b)
    {
        int size = pierDrawn(seed, a, b);
        if (size == 0)
            return 0;
        int x = a * PIER_GRID + PIER_GRID / 2;
        int z = b * PIER_GRID + PIER_GRID / 2;
        var home = NodePos.containing(x, z);
        if (home.equals(node) && well != null)
        {
            int reach = well.radius() + RING + size / 2 + 4;
            if (Octagon.contains(reach, well.chamfer(), x - home.centreX(), z - home.centreZ()))
                return 0;
        }
        if (home.equals(node) && (carceri != null || hypostyle != null || audience != null))
        {
            int reach = hollow() + RING + size / 2 + 4;
            if (Math.abs(x - home.centreX()) <= reach && Math.abs(z - home.centreZ()) <= reach)
                return 0;
        }
        return size;
    }

    private void pier(int x, int z, int size, PalatineRandom hash)
    {
        int half = size / 2;
        add(FRAME, PlanBox.of(x - half, Palatine.MIN_Y, z - half, x + half - 1, Palatine.MAX_Y, z + half - 1, STONE));
        if (PalatineRandom.unit(PalatineRandom.hash(seed, FIN_SALT, x, z)) < 0.35)
        {
            double phase = PalatineRandom.unit(PalatineRandom.hash(seed, FIN_SALT, z, x));
            for (double turn : new double[] { phase, phase + 0.5 })
                PalatineForms.fin(passes.get(FRAME), passes.get(DETAIL), x, z, half, 4, 3, FIN_PERIOD, turn, Palatine.MIN_Y, Palatine.MAX_Y, STONE, LIGHT, PlanBox.INLAY);
        }
        if (hash.chance(0.35))
        {
            int face = hash.nextInt(4);
            int fx = face == 2 ? x - half : face == 3 ? x + half - 1 : x;
            int fz = face == 0 ? z - half : face == 1 ? z + half - 1 : z;
            add(DETAIL, PlanBox.of(fx, Palatine.MIN_Y, fz, fx, Palatine.MAX_Y, fz, LIGHT, true));
        }
        if (hash.chance(0.1))
        {
            int fx = x - half;
            for (int y = -64; y <= 192; y += 8)
                add(DETAIL, PlanBox.of(fx, y, z, fx, y, z, SOCKET, true));
        }
    }

    private void conduits(int x, int z)
    {
        for (int[] tube : CONDUIT_TUBES)
        {
            int tx = x + tube[0];
            int tz = z + tube[1];
            add(FRAME, PlanBox.of(tx, Palatine.MIN_Y, tz, tx + CONDUIT_TUBE - 1, Palatine.MAX_Y, tz + CONDUIT_TUBE - 1, CONDUIT));
            add(DETAIL, PlanBox.of(tx + 1, Palatine.MIN_Y, tz + 1, tx + 2, Palatine.MAX_Y, tz + 2, LIGHT, true));
        }
    }

    private boolean crossesBridge(PlanBox girder)
    {
        for (var walk : quadrantWalks)
        {
            boolean alongZ = walk.axis() == Lane.Axis.Z;
            int across0 = alongZ ? girder.minX() : girder.minZ();
            int across1 = alongZ ? girder.maxX() : girder.maxZ();
            int along0 = alongZ ? girder.minZ() : girder.minX();
            int along1 = alongZ ? girder.maxZ() : girder.maxX();
            if (across1 < walk.across() - walk.half() - 1 || across0 > walk.across() + walk.half() + 1 || along1 < walk.from() || along0 > walk.to())
                continue;
            for (int u = Math.max(along0, walk.from()); u <= Math.min(along1, walk.to()); u++)
            {
                if (walk.meets(u, girder.minY(), girder.maxY()))
                    return true;
            }
        }
        return false;
    }

    private void girders(int a, int b, boolean alongX, int x, int z, int size, int otherSize)
    {
        for (int level : GIRDER_LEVELS)
        {
            if (PalatineRandom.unit(PalatineRandom.hash(seed, GIRDER_SALT, a, b, level, alongX ? 0 : 1)) >= 0.35)
                continue;
            var girder = alongX
                    ? PlanBox.of(x + size / 2, level, z - 2, x + PIER_GRID - otherSize / 2 - 1, level + 3, z + 1, STONE)
                    : PlanBox.of(x - 2, level, z + size / 2, x + 1, level + 3, z + PIER_GRID - otherSize / 2 - 1, STONE);
            if (!crossesBridge(girder))
                add(FRAME, girder);
        }
    }
}
