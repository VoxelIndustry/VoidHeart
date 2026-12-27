package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.content.stainedglass.HungGlass;
import net.voxelindustry.voidheart.common.content.stainedglass.StainedGlass;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.atelier.AtelierMaterial.*;

/**
 * The Kernacian Atelier, laid out once: three tiers of bays round the Orrery Hall, the foundry tier with the hall's floor, the factory and the
 * vault, the gallery tier where the Atelier Door lets in and a balcony rings the hall, and the observatory tier with the study over the vault.
 * <p>
 * Places are counted from the plan's corner: {@code x} from west to east, {@code z} from north to the door in the south, {@code y} up from the
 * bottom of the Underway, so {@code y} 0 is {@link UnderwayLevels#MIN_Y}. A floor is the block walked on.
 */
public final class AtelierPlan
{
    public static final int WIDTH  = 113;
    public static final int LENGTH = 120;
    public static final int HEIGHT = UnderwayLevels.HEIGHT;

    public static final int CENTRE_X = 56;
    public static final int CENTRE_Z = 58;

    public static final int FOUNDRY_FLOOR     = 5;
    public static final int GALLERY_FLOOR     = UnderwayLevels.PLATFORM_FLOOR - UnderwayLevels.MIN_Y;
    public static final int OBSERVATORY_FLOOR = 31;

    /** The star chart's radius, so it is 45 across. */
    public static final double ARENA_RADIUS = 22.5;
    public static final double BALCONY_RADIUS = 28;
    public static final double WALL_RADIUS    = 30;
    public static final int    CROWN_Y        = 58;
    public static final int    ORRERY_Y       = CROWN_Y + 1;

    /** Where the Mess stands dormant in its gantry, looking south to the Grand Stair. */
    public static final int MESS_X = CENTRE_X, MESS_Y = FOUNDRY_FLOOR + 1, MESS_Z = CENTRE_Z;
    public static final int ENTRY_X = CENTRE_X, ENTRY_Y = GALLERY_FLOOR + 1, ENTRY_Z = 115;

    public static final int DOOR_X0 = 52, DOOR_X1 = 60, DOOR_Y0 = GALLERY_FLOOR + 1, DOOR_Y1 = GALLERY_FLOOR + 9, DOOR_Z = 110;
    /** The door's front looks out to the forecourt, so its lattice is held from its lowest block on the east, at the left seen from there. */
    public static final int DOOR_FRONT = Compass.SOUTH, DOOR_MASTER_X = DOOR_X1;
    /** The lock on the door's right jamb seen from the forecourt, at chest height, looking south. */
    public static final int LOCK_X = 63, LOCK_Y = GALLERY_FLOOR + 2, LOCK_Z = 111;
    /** Where the Atelier Gallery from the hub meets the plan's south face. */
    public static final int MOUTH_X0 = 53, MOUTH_X1 = 59, MOUTH_HEIGHT = 7;

    public static final int REWARD_X = CENTRE_X, REWARD_Y = FOUNDRY_FLOOR + 1, REWARD_Z = 12;
    /** The window in the vault's back wall, over what it was built to keep. */
    public static final HungGlass WINDOW_GLASS = new HungGlass(StainedGlass.WORLD_TREE, CENTRE_X - 2, FOUNDRY_FLOOR + 3, 3, Compass.SOUTH);
    public static final int DIARY_X  = 52, DIARY_Y = OBSERVATORY_FLOOR + 1, DIARY_Z = 12;

    static final int TUBE_GATE_WIDTH  = 3;
    static final int TUBE_GATE_HEIGHT = 4;

    private static final int GALLERY_STAND = GALLERY_FLOOR + 1;
    /** How high over the balcony's railing its grilles reach at lockdown, enough that nothing is shot down past them. */
    private static final int GRILLE_HEIGHT = 3;
    /** How far along the two ways off the balcony's north side their grilles stand, just inside from the balcony. */
    private static final int SIDE_WAY_Z = 36;
    private static final int FOUNDRY_STAND = FOUNDRY_FLOOR + 1;
    private static final int OBSERVATORY_STAND = OBSERVATORY_FLOOR + 1;
    private static final int UPPER_HALL_TOP = 29;
    private static final int DOME_SPRING = 29;
    private static final double DOME_RISE = 30;
    /** The star chart room's dais at its east end, the stair up its west edge, and the niche its scrying glass is set in. */
    static final int DAIS_X0 = 87, DAIS_Z0 = 92, DAIS_Z1 = 100, DAIS_STEPS_Z0 = 95, DAIS_STEPS_Z1 = 97, GLASS_Z0 = 95;
    private static final int[] PILASTERS_X = { 70, 76, 87 };
    /** Kernacien's garden behind the study's west wall, its beds of asphodels quartered by paths, and the door in from the study in line with its north path. */
    static final int GARDEN_X0 = 33, GARDEN_X1 = 43, GARDEN_Z0 = 8, GARDEN_Z1 = 18, GARDEN_HEIGHT = 6, GARDEN_DOOR_Z = GARDEN_Z0;
    private static final int VAULT_X0 = 71, VAULT_X1 = 83, VAULT_Z0 = 93, VAULT_Z1 = 100;
    private static final int[] GRINDERY_COLUMNS_X = { 14, 21, 28, 35, 42 };
    private static final int[] GRINDERY_COLUMNS_Z = { 93, 102 };
    /** Blocks over the dome's springing where brass ring courses run round it, tiering its coffers. */
    private static final int[] DOME_COURSES = { 9, 17, 23 };
    private static final int DOME_DOUBLE_RIBS = 17;
    private static final int DOME_WALNUT_TIER = 9;
    private static final int DOME_CAP = 27;
    private static final double CORBEL_SPACING = 11.25;
    private static final int PIERS = 8;
    private static final double PIER_RADIUS = 1.4;
    private static final double PLINTH_REACH = 8;
    private static final int PASSAGE_HEIGHT = 3;
    /** Air a stair's tread needs over it to be climbed: two for whoever stands on it, one more as their head rises into the next. */
    static final int STAIR_HEADROOM = 3;
    private static final int SPIRAL = 5;

    private record Landing(int surface, int side)
    {
    }

    /**
     * A tube gate's opening, one block thick.
     *
     * @param lockdown whether it shuts the hall during the fight, rather than keeping the vault
     * @param alongX   whether it spans along x, so it is passed going north or south
     * @param front    the way its front looks, towards the hall
     */
    public record Gate(boolean lockdown, boolean alongX, int x0, int y0, int z0, int front)
    {
        /** @return the block its lattice is held from, the lowest at its left seen from the hall */
        public int masterX()
        {
            return front == Compass.SOUTH ? x1() : x0;
        }

        public int masterZ()
        {
            return front == Compass.EAST ? z0 : front == Compass.WEST ? z1() : z0;
        }

        public int x1()
        {
            return alongX ? x0 + TUBE_GATE_WIDTH - 1 : x0;
        }

        public int z1()
        {
            return alongX ? z0 : z0 + TUBE_GATE_WIDTH - 1;
        }

        public int y1()
        {
            return y0 + TUBE_GATE_HEIGHT - 1;
        }

        public boolean contains(int x, int y, int z)
        {
            return x >= x0 && x <= x1() && y >= y0 && y <= y1() && z >= z0 && z <= z1();
        }
    }

    /**
     * A way out of the hall off its balcony, shut during the fight by grilles standing one block thick across it.
     *
     * @param front the way into the hall
     */
    public record Way(int x0, int y0, int z0, int x1, int y1, int z1, int front)
    {
    }

    /**
     * A place a grille stands in at lockdown.
     *
     * @param step  when it shuts, from 0 to {@link #GRILLE_STEPS} - 1, all ending together: each way out from its head down, and over the open
     *              railing, where nothing would hold a grille up, from the rail up
     * @param front the way into the hall for one across a way out, or {@link #ON_RAILING}
     */
    public record Grille(int x, int y, int z, int step, int front)
    {
    }

    public static final int ON_RAILING = -1;
    /** How many steps the grilles come down in: a row each in the tallest way out, the mouth of the Hall of Instruments. */
    public static final int GRILLE_STEPS = 9;

    /** What {@link #prop} gives where no prop stands. */
    public static final int NO_PROP = -1;

    private static AtelierPlan instance;

    private final byte[] cells = new byte[WIDTH * LENGTH * HEIGHT];
    /** The props standing in the air of the plan, by place: which prop, which of its pieces, and the way it faces. */
    private final Int2IntOpenHashMap props = new Int2IntOpenHashMap();
    /** Where a lamp hung before the window took its place, as it still does in ateliers written before the window. */
    private final List<int[]> takenLamps = new ArrayList<>();
    private final List<AtelierRoom> rooms = new ArrayList<>();
    private final List<Gate> gates = new ArrayList<>();
    private final List<Way> ways = new ArrayList<>();
    private @Nullable List<Grille> grilles;

    private AtelierPlan()
    {
        props.defaultReturnValue(NO_PROP);
    }

    /** @return the one plan every atelier is built from */
    public static synchronized AtelierPlan get()
    {
        if (instance == null)
        {
            var plan = new AtelierPlan();
            plan.build();
            instance = plan;
        }
        return instance;
    }

    public static boolean inside(int x, int y, int z)
    {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT && z >= 0 && z < LENGTH;
    }

    public AtelierMaterial material(int x, int y, int z)
    {
        if (!inside(x, y, z))
            return SHELL;
        return AtelierMaterial.of(cells[index(x, y, z)]);
    }

    /** @return the prop standing at a place, read with {@link #isUnderwayProp}, {@link #propOrdinal}, {@link #propPiece} and {@link #propFacing}, or {@link #NO_PROP} */
    public int prop(int x, int y, int z)
    {
        if (!inside(x, y, z))
            return NO_PROP;
        return props.get(index(x, y, z));
    }

    /** @return where only an atelier written before the vault's window has a lamp, each as x, y and z */
    List<int[]> takenLamps()
    {
        return takenLamps;
    }

    public static boolean isUnderwayProp(int placed)
    {
        return (placed >> 24 & 1) == 1;
    }

    public static int propOrdinal(int placed)
    {
        return placed >> 12 & 0xFFF;
    }

    public static int propPiece(int placed)
    {
        return placed >> 4 & 0xFF;
    }

    /** @return the way the prop's front looks, in the plan */
    public static int propFacing(int placed)
    {
        return placed & 3;
    }

    /** @return how many places hold part of a prop */
    public int propCount()
    {
        return props.size();
    }

    /** @return whether nothing stands at a place: open air with no prop in it */
    public boolean isFree(int x, int y, int z)
    {
        return inside(x, y, z) && material(x, y, z) == AIR && prop(x, y, z) == NO_PROP;
    }

    /**
     * Stands a prop with the least corner of its footprint at a place, turned to face a way, if every block it fills is free and what it is
     * mounted on is there: the ground under a floor prop, which may be a table, the wall behind a wall prop, the ceiling over a ceiling prop.
     *
     * @return whether it was placed
     */
    boolean place(AtelierProp prop, int x0, int y0, int z0, int facing)
    {
        for (var piece : prop.pieces())
        {
            int[] at = prop.turned(piece.x(), piece.z(), facing);
            int x = x0 + at[0], y = y0 + piece.y(), z = z0 + at[1];
            if (!isFree(x, y, z) || !mounted(prop.mount(), facing, x, y, z, piece.y() == 0, piece.z() == prop.depth() - 1, piece.y() == prop.height() - 1))
                return false;
        }
        for (var piece : prop.pieces())
        {
            int[] at = prop.turned(piece.x(), piece.z(), facing);
            props.put(index(x0 + at[0], y0 + piece.y(), z0 + at[1]), prop.ordinal() << 12 | piece.index() << 4 | facing);
        }
        return true;
    }

    /** Stands one of the Underway's props, which the same people made, if its block is free and it is mounted. */
    boolean place(UnderwayProp prop, int x, int y, int z, int facing)
    {
        var mount = switch (prop.mount())
        {
            case FLOOR -> AtelierProp.Mount.FLOOR;
            case WALL -> AtelierProp.Mount.WALL;
            case CEILING -> AtelierProp.Mount.CEILING;
        };
        if (!isFree(x, y, z) || !mounted(mount, facing, x, y, z, true, true, true))
            return false;
        props.put(index(x, y, z), 1 << 24 | prop.ordinal() << 12 | facing);
        return true;
    }

    private boolean mounted(AtelierProp.Mount mount, int facing, int x, int y, int z, boolean bottom, boolean back, boolean top)
    {
        return switch (mount)
        {
            case FLOOR -> !bottom || material(x, y - 1, z) != AIR || prop(x, y - 1, z) != NO_PROP;
            case WALL ->
            {
                int behind = Compass.opposite(facing);
                yield !back || isWall(x + Compass.dx(behind), y, z + Compass.dz(behind));
            }
            case CEILING -> !top || isWall(x, y + 1, z) || hangsFrom(x, y + 1, z);
        };
    }

    /** @return whether a ceiling prop stands at a place, which another can hang under, as a lamp on a chain */
    private boolean hangsFrom(int x, int y, int z)
    {
        int placed = prop(x, y, z);
        return placed != NO_PROP && !isUnderwayProp(placed) && AtelierProp.of(propOrdinal(placed)).mount() == AtelierProp.Mount.CEILING;
    }

    /** @return whether a place is masonry, panelling or plate that a prop can hang on */
    private boolean isWall(int x, int y, int z)
    {
        var material = material(x, y, z);
        return material != AIR && material != RAILING && material != DOOR && material != TUBE_GATE && material != LOCK && !material.isStairs() && prop(x, y, z) == NO_PROP;
    }

    public List<AtelierRoom> rooms()
    {
        return Collections.unmodifiableList(rooms);
    }

    public List<Gate> gates()
    {
        return Collections.unmodifiableList(gates);
    }

    public AtelierRoom room(AtelierRoomKind kind)
    {
        for (var room : rooms)
        {
            if (room.kind() == kind)
                return room;
        }
        throw new IllegalArgumentException("No " + kind + " in the atelier");
    }

    public static double fromCentre(double x, double z)
    {
        return Math.hypot(x - CENTRE_X, z - CENTRE_Z);
    }

    /** @return whether a column of the plan lies on the star chart, where the Mess fights and lands */
    public static boolean onStarFloor(int x, int z)
    {
        return fromCentre(x, z) <= ARENA_RADIUS;
    }

    /** @return whether a place is on the line the balcony's grilles drop along at lockdown */
    public boolean onGrilleLine(int x, int y, int z)
    {
        return y == GALLERY_STAND && material(x, y, z) == RAILING && fromCentre(x, z) <= ARENA_RADIUS + 1;
    }

    /** @return the ways out of the hall off its balcony, which its grilles shut; those off its floor have tube gates */
    public List<Way> ways()
    {
        return Collections.unmodifiableList(ways);
    }

    /**
     * @return the places a grille drops into at lockdown: the open air over the balcony's railing, up to a reach over it, every way out off the
     * balcony, and as teeth the heads of the hall's tube gates, which show from the floor that they are about to shut
     */
    public List<Grille> grilles()
    {
        if (grilles == null)
        {
            var found = new ArrayList<Grille>();
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (onGrilleLine(x, GALLERY_STAND, z))
                        for (int y = GALLERY_STAND + 1; y <= GALLERY_STAND + GRILLE_HEIGHT; y++)
                            if (material(x, y, z) == AIR && prop(x, y, z) == NO_PROP)
                                found.add(new Grille(x, y, z, step(y - GALLERY_STAND - 1, GRILLE_HEIGHT), ON_RAILING));
            for (var way : ways)
                for (int y = way.y0(); y <= way.y1(); y++)
                    for (int z = way.z0(); z <= way.z1(); z++)
                        for (int x = way.x0(); x <= way.x1(); x++)
                            found.add(new Grille(x, y, z, step(way.y1() - y, way.y1() - way.y0() + 1), way.front()));
            for (var gate : gates)
                if (gate.lockdown())
                    for (int z = gate.z0(); z <= gate.z1(); z++)
                        for (int x = gate.x0(); x <= gate.x1(); x++)
                            found.add(new Grille(x, gate.y1(), z, 0, gate.front()));
            grilles = List.copyOf(found);
        }
        return grilles;
    }

    /** @return the step a row shuts at, so many rows after the first of so many */
    private static int step(int row, int rows)
    {
        return rows == 1 ? 0 : Math.round(row * (GRILLE_STEPS - 1) / (float) (rows - 1));
    }

    private static int index(int x, int y, int z)
    {
        return (y * LENGTH + z) * WIDTH + x;
    }

    private void set(int x, int y, int z, AtelierMaterial material)
    {
        if (inside(x, y, z))
            cells[index(x, y, z)] = (byte) material.ordinal();
    }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, AtelierMaterial material)
    {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
                    set(x, y, z, material);
    }

    private void fillBoth(int x0, int y0, int z0, int x1, int y1, int z1, AtelierMaterial material)
    {
        fill(x0, y0, z0, x1, y1, z1, material);
        fill(mirror(x0), y0, z0, mirror(x1), y1, z1, material);
    }

    private static int mirror(int x)
    {
        return 2 * CENTRE_X - x;
    }

    private AtelierRoom room(AtelierRoomKind kind, int x0, int z0, int x1, int z1, int floorY, int height)
    {
        var floor = kind.isAstronomer() || kind == AtelierRoomKind.FORECOURT || kind == AtelierRoomKind.GARDEN ? FLAGS : PLATE;
        fill(x0, floorY, z0, x1, floorY, z1, floor);
        fill(x0, floorY + 1, z0, x1, floorY + height, z1, AIR);
        var room = new AtelierRoom(kind, x0, z0, x1, z1, floorY, height);
        rooms.add(room);
        return room;
    }

    private void passage(int x0, int z0, int x1, int z1, int floorY, int height)
    {
        fill(x0, floorY + 1, z0, x1, floorY + height, z1, AIR);
    }

    private void build()
    {
        fill(0, 0, 0, WIDTH - 1, HEIGHT - 1, LENGTH - 1, ASHLAR);
        hall();
        dome();
        cornice();
        factory();
        galleryTier();
        observatoryTier();
        grandStair();
        towers();
        vault();
        garden();
        door();
        dress();
        starChartRoom();
        opticsGrindery();
        shell();
        AtelierFurnisher.furnish(this);
        glaze();
    }

    /**
     * Sets the window into the vault's back wall, lit from a hollow behind it, once everything is furnished, taking down the lamp that hung there, so that every other lamp stays where
     * ateliers written before the window have theirs.
     */
    private void glaze()
    {
        WINDOW_GLASS.forEach((x, y, z, tile) ->
        {
            set(x, y, z, WINDOW);
            set(x - Compass.dx(WINDOW_GLASS.facing()), y, z - Compass.dz(WINDOW_GLASS.facing()), WINDOW_HOLLOW);
            int beforeX = x + Compass.dx(WINDOW_GLASS.facing()), beforeZ = z + Compass.dz(WINDOW_GLASS.facing());
            int taken = props.remove(index(beforeX, y, beforeZ));
            if (taken != NO_PROP && !isUnderwayProp(taken) && AtelierProp.of(propOrdinal(taken)).isLamp())
                takenLamps.add(new int[] { beforeX, y, beforeZ });
        });
    }

    /** The Orrery Hall: the star chart over its steam line, the drum round it, the balcony, the piers and the plinths that give cover. */
    private void hall()
    {
        for (int z = 0; z < LENGTH; z++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                double d = fromCentre(x, z);
                if (d <= ARENA_RADIUS)
                {
                    set(x, FOUNDRY_FLOOR - 1, z, STEAM_BED);
                    set(x, FOUNDRY_FLOOR, z, STAR_FLOOR);
                    fill(x, FOUNDRY_STAND, z, x, UPPER_HALL_TOP, z, AIR);
                }
                else if (d <= BALCONY_RADIUS)
                {
                    set(x, GALLERY_FLOOR, z, FLAGS);
                    fill(x, GALLERY_STAND, z, x, UPPER_HALL_TOP, z, AIR);
                    if (d <= ARENA_RADIUS + 1)
                        set(x, GALLERY_STAND, z, RAILING);
                }
                else if (d <= BALCONY_RADIUS + 1)
                    fill(x, GALLERY_STAND, z, x, UPPER_HALL_TOP, z, PANEL);
            }
        }
        for (int pier = 0; pier < PIERS; pier++)
        {
            double angle = Math.toRadians(22.5 + 45 * pier);
            double px = CENTRE_X + ARENA_RADIUS * Math.sin(angle), pz = CENTRE_Z - ARENA_RADIUS * Math.cos(angle);
            for (int z = (int) Math.floor(pz - 2); z <= pz + 2; z++)
                for (int x = (int) Math.floor(px - 2); x <= px + 2; x++)
                    if (Math.hypot(x - px, z - pz) <= PIER_RADIUS)
                        fill(x, FOUNDRY_STAND, z, x, UPPER_HALL_TOP, z, PIER);
        }
        for (int sx = -1; sx <= 1; sx += 2)
            for (int sz = -1; sz <= 1; sz += 2)
            {
                int x = CENTRE_X + (int) Math.round(sx * PLINTH_REACH), z = CENTRE_Z + (int) Math.round(sz * PLINTH_REACH);
                fill(x - 1, FOUNDRY_STAND, z - 1, x + 1, FOUNDRY_STAND + 1, z + 1, PLINTH);
            }
        rooms.add(new AtelierRoom(AtelierRoomKind.ORRERY_HALL, CENTRE_X - 22, CENTRE_Z - 22, CENTRE_X + 22, CENTRE_Z + 22, FOUNDRY_FLOOR, CROWN_Y - FOUNDRY_FLOOR));
    }

    /**
     * A dome from the top of the panelled wall to its crown: a cornice round its foot, then tiers of sunken coffers between brass ring courses
     * and ribs, the ribs carrying on up from the piers, twice as many in the lower tiers as in the upper. The lowest tier's coffers are walnut,
     * the rest starred violet, and the crown is a plain violet cap round the orrery's boss.
     */
    private void dome()
    {
        for (int y = DOME_SPRING + 1; y < HEIGHT; y++)
        {
            double inner = radius(BALCONY_RADIUS, DOME_RISE, y - DOME_SPRING);
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    if (fromCentre(x, z) < inner)
                        set(x, y, z, AIR);
                }
            }
        }
        // The dome's face is whatever its air touches. It is found whole before any of it is sunk, so sinking a coffer doesn't open more face
        var face = new ArrayList<int[]>();
        for (int y = DOME_SPRING + 1; y < HEIGHT - 1; y++)
        {
            for (int z = 1; z < LENGTH - 1; z++)
            {
                for (int x = 1; x < WIDTH - 1; x++)
                {
                    if (fromCentre(x, z) > WALL_RADIUS || material(x, y, z) != ASHLAR)
                        continue;
                    if (material(x, y - 1, z) == AIR || material(x + 1, y, z) == AIR || material(x - 1, y, z) == AIR || material(x, y, z + 1) == AIR
                        || material(x, y, z - 1) == AIR)
                        face.add(new int[] { x, y, z });
                }
            }
        }
        for (int[] at : face)
        {
            int x = at[0], y = at[1], z = at[2];
            int above = y - DOME_SPRING;
            double d = fromCentre(x, z);
            if (above == 1)
                set(x, y, z, BAND);
            else if (above >= DOME_CAP)
                set(x, y, z, COFFER);
            else if (isCourse(above) || onRib(x, z, d, above < DOME_DOUBLE_RIBS ? 16 : 8))
                set(x, y, z, RIB);
            else
                sink(x, y, z, above < DOME_WALNUT_TIER ? PANEL : COFFER);
        }
        set(CENTRE_X, ORRERY_Y, CENTRE_Z, ORRERY_ANCHOR);
    }

    private static double radius(double radius, double rise, double above)
    {
        double t = above / rise;
        return t >= 1 ? -1 : radius * Math.sqrt(1 - t * t);
    }

    /** @return whether a place lies on one of {@code ribs} ribs, the first of them rising over a pier */
    private static boolean onRib(int x, int z, double d, int ribs)
    {
        double spacing = 360.0 / ribs;
        double angle = Math.toDegrees(Math.atan2(x - CENTRE_X, CENTRE_Z - z));
        double fromRib = Math.abs((angle - 22.5) % spacing);
        fromRib = Math.min(fromRib, spacing - fromRib);
        return Math.toRadians(fromRib) * Math.max(d, 1) < 1;
    }

    private static boolean isCourse(int above)
    {
        for (int course : DOME_COURSES)
            if (course == above)
                return true;
        return false;
    }

    /** Sinks a coffer one block into the dome, along the line from the dome's centre, leaving its face open; where that can't be done it lies flush. */
    private void sink(int x, int y, int z, AtelierMaterial coffer)
    {
        double dx = x - CENTRE_X, dy = y - DOME_SPRING, dz = z - CENTRE_Z;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int bx = (int) Math.round(x + dx / length), by = (int) Math.round(y + dy / length), bz = (int) Math.round(z + dz / length);
        if ((bx != x || by != y || bz != z) && material(bx, by, bz) == ASHLAR && inside(bx, by, bz) && !(bx == 0 || bz == 0 || by >= HEIGHT - 1 || bx == WIDTH - 1
                                                                                                               || bz == LENGTH - 1))
        {
            set(x, y, z, AIR);
            set(bx, by, bz, coffer);
        }
        else
            set(x, y, z, coffer);
    }

    /** A cornice where the panelled wall meets the dome: a moulding along the wall's top course, standing a block out over the balcony on corbels. */
    private void cornice()
    {
        for (int z = 0; z < LENGTH; z++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                double d = fromCentre(x, z);
                if (d > BALCONY_RADIUS - 1 && d <= BALCONY_RADIUS + 1 && material(x, UPPER_HALL_TOP, z) != AIR || d > BALCONY_RADIUS - 1 && d <= BALCONY_RADIUS
                                                                                                                    && material(x, UPPER_HALL_TOP, z) == AIR)
                    set(x, UPPER_HALL_TOP, z, CORNICE);
                double angle = Math.toDegrees(Math.atan2(x - CENTRE_X, CENTRE_Z - z));
                double fromCorbel = Math.abs(angle % CORBEL_SPACING);
                fromCorbel = Math.min(fromCorbel, CORBEL_SPACING - fromCorbel);
                if (d > BALCONY_RADIUS - 1 && d <= BALCONY_RADIUS && Math.toRadians(fromCorbel) * d < 0.5 && material(x, UPPER_HALL_TOP - 1, z) == AIR)
                    set(x, UPPER_HALL_TOP - 1, z, CORNICE);
            }
        }
    }

    /**
     * The factory on the foundry tier: the Foundry and the Boiler Hall either side of the hall, two tiers tall, with an arch onto the floor
     * each; the Assembly Bay where the Dragoons were built beside the Foundry, and the stores behind the Boiler Hall.
     */
    private void factory()
    {
        int tall = UPPER_HALL_TOP - FOUNDRY_FLOOR;
        room(AtelierRoomKind.FOUNDRY, 2, 30, 25, 86, FOUNDRY_FLOOR, tall);
        room(AtelierRoomKind.BOILER_HALL, mirror(25), 30, mirror(2), 86, FOUNDRY_FLOOR, tall);
        room(AtelierRoomKind.ASSEMBLY_BAY, 2, 2, 40, 27, FOUNDRY_FLOOR, tall);
        room(AtelierRoomKind.STORES, 79, 2, 110, 27, FOUNDRY_FLOOR, 9);

        passage(12, 28, 14, 29, FOUNDRY_FLOOR, TUBE_GATE_HEIGHT);
        fill(12, FOUNDRY_FLOOR, 28, 14, FOUNDRY_FLOOR, 29, PLATE);
        passage(98, 28, 100, 29, FOUNDRY_FLOOR, TUBE_GATE_HEIGHT);
        fill(98, FOUNDRY_FLOOR, 28, 100, FOUNDRY_FLOOR, 29, PLATE);

        int gateZ = CENTRE_Z - 1;
        passage(26, gateZ, 33, gateZ + 2, FOUNDRY_FLOOR, TUBE_GATE_HEIGHT);
        passage(mirror(33), gateZ, mirror(26), gateZ + 2, FOUNDRY_FLOOR, TUBE_GATE_HEIGHT);
        fillBoth(26, FOUNDRY_FLOOR, gateZ, 33, FOUNDRY_FLOOR, gateZ + 2, PLATE);
        gate(true, false, 33, gateZ, Compass.EAST);
        gate(true, false, mirror(33), gateZ, Compass.WEST);

        // From the balcony, a window over each of the factory's halls
        passage(26, CENTRE_Z - 2, 28, CENTRE_Z + 2, GALLERY_FLOOR, 6);
        passage(mirror(28), CENTRE_Z - 2, mirror(26), CENTRE_Z + 2, GALLERY_FLOOR, 6);
        fillBoth(26, GALLERY_STAND, CENTRE_Z - 2, 26, GALLERY_STAND, CENTRE_Z + 2, RAILING);
        ways.add(new Way(26, GALLERY_STAND + 1, CENTRE_Z - 2, 26, GALLERY_FLOOR + 6, CENTRE_Z + 2, Compass.EAST));
        ways.add(new Way(mirror(26), GALLERY_STAND + 1, CENTRE_Z - 2, mirror(26), GALLERY_FLOOR + 6, CENTRE_Z + 2, Compass.WEST));
    }

    /**
     * The gallery tier: the forecourt and the Hall of Instruments behind the door, opening onto the balcony; the Optics Grindery and the
     * Archive either side of it, and the Drafting Hall over the stores. A way leads off the balcony to the Drafting Hall, and its twin to a
     * ledge over the Assembly Bay.
     */
    private void galleryTier()
    {
        room(AtelierRoomKind.FORECOURT, 46, 112, 66, 117, GALLERY_FLOOR, 11);
        room(AtelierRoomKind.HALL_OF_INSTRUMENTS, 50, 89, 62, 108, GALLERY_FLOOR, UPPER_HALL_TOP - GALLERY_FLOOR);
        room(AtelierRoomKind.OPTICS_GRINDERY, 8, 89, 46, 106, GALLERY_FLOOR, 11);
        room(AtelierRoomKind.ARCHIVE, mirror(46), 89, mirror(8), 106, GALLERY_FLOOR, 11);
        room(AtelierRoomKind.DRAFTING_HALL, 72, 2, 110, 27, GALLERY_FLOOR, 11);

        passage(52, 86, 60, 88, GALLERY_FLOOR, 9);
        passage(47, 97, 49, 99, GALLERY_FLOOR, TUBE_GATE_HEIGHT);
        passage(mirror(49), 97, mirror(47), 99, GALLERY_FLOOR, TUBE_GATE_HEIGHT);
        fill(52, GALLERY_FLOOR, 86, 60, GALLERY_FLOOR, 88, FLAGS);
        fillBoth(47, GALLERY_FLOOR, 97, 49, GALLERY_FLOOR, 99, FLAGS);
        ways.add(new Way(52, GALLERY_STAND, 87, 60, GALLERY_FLOOR + 9, 87, Compass.NORTH));

        for (int z = 28; ; z++)
        {
            if (fromCentre(77, z) <= BALCONY_RADIUS - 1)
                break;
            passage(76, z, 78, z, GALLERY_FLOOR, TUBE_GATE_HEIGHT);
            passage(mirror(78), z, mirror(76), z, GALLERY_FLOOR, TUBE_GATE_HEIGHT);
            fillBoth(76, GALLERY_FLOOR, z, 78, GALLERY_FLOOR, z, FLAGS);
        }
        fill(mirror(78), GALLERY_STAND, 28, mirror(76), GALLERY_STAND, 28, RAILING);
        ways.add(new Way(76, GALLERY_STAND, SIDE_WAY_Z, 78, GALLERY_FLOOR + TUBE_GATE_HEIGHT, SIDE_WAY_Z, Compass.SOUTH));
        ways.add(new Way(mirror(78), GALLERY_STAND, SIDE_WAY_Z, mirror(76), GALLERY_FLOOR + TUBE_GATE_HEIGHT, SIDE_WAY_Z, Compass.SOUTH));
    }

    /** The observatory tier over the south bays: the calculating engine and the star chart room, joined behind the Hall of Instruments. */
    private void observatoryTier()
    {
        room(AtelierRoomKind.CALCULATING_ENGINE, 16, 89, 46, 104, OBSERVATORY_FLOOR, 10);
        room(AtelierRoomKind.STAR_CHART_ROOM, mirror(46), 89, mirror(16), 104, OBSERVATORY_FLOOR, 10);
        passage(47, 96, 65, 98, OBSERVATORY_FLOOR, 4);
        fill(47, OBSERVATORY_FLOOR, 96, 65, OBSERVATORY_FLOOR, 98, FLAGS);
    }

    /**
     * Two flights down from the balcony's south side, under it and inside the drum, which meet at a landing behind a tube gate opening onto
     * the floor. Where a flight starts the balcony is open over it, with a railing.
     */
    private void grandStair()
    {
        int z0 = 82, z1 = 84;
        room(AtelierRoomKind.GRAND_STAIR, 42, z0, mirror(42), z1, FOUNDRY_FLOOR, GALLERY_FLOOR - FOUNDRY_FLOOR - 1);
        for (int x = 42; x <= CENTRE_X; x++)
        {
            // Every block of the rise has its stair, the top one level with the balcony, so no step is a full block to jump
            int surface = Math.max(FOUNDRY_STAND, Math.min(GALLERY_STAND, GALLERY_STAND - (x - 43)));
            boolean step = surface > FOUNDRY_STAND && x > 42;
            // A tread needs three blocks of air over it to be climbed, so the balcony is cut open over those it would crowd
            boolean open = surface + STAIR_HEADROOM - 1 >= GALLERY_FLOOR;
            int ceiling = open ? GALLERY_FLOOR + PASSAGE_HEIGHT : GALLERY_FLOOR - 1;
            for (int side = 0; side < 2; side++)
            {
                int at = side == 0 ? x : mirror(x);
                if (surface - 2 >= FOUNDRY_FLOOR)
                    fill(at, FOUNDRY_FLOOR, z0, at, surface - 2, z1, ASHLAR);
                fill(at, surface - 1, z0, at, surface - 1, z1, step ? stairs(side == 0 ? Compass.WEST : Compass.EAST) : FLAGS);
                fill(at, surface, z0, at, ceiling, z1, AIR);
                if (open && step)
                {
                    for (int z : new int[] { z0 - 1, z1 + 1 })
                        if (material(at, GALLERY_STAND, z) == AIR)
                            set(at, GALLERY_STAND, z, RAILING);
                }
            }
        }
        gate(true, true, CENTRE_X - 1, z0 - 1, Compass.NORTH);
    }

    /** A stair tower behind each southern corner of the hall, from the factory's floor to the observatory, with a door onto the balcony. */
    private void towers()
    {
        for (int side = 0; side < 2; side++)
        {
            boolean west = side == 0;
            int x0 = west ? 29 : mirror(33);
            int z0 = 82;
            int outward = west ? Compass.WEST : Compass.EAST;
            spiral(x0, z0, List.of(new Landing(FOUNDRY_STAND, outward), new Landing(GALLERY_STAND, Compass.opposite(outward)),
                    new Landing(OBSERVATORY_STAND, Compass.SOUTH)), OBSERVATORY_STAND);
            rooms.add(new AtelierRoom(AtelierRoomKind.STAIR_TOWER, x0, z0, x0 + SPIRAL - 1, z0 + SPIRAL - 1, FOUNDRY_FLOOR, OBSERVATORY_STAND + 2 - FOUNDRY_FLOOR));

            int middle = z0 + SPIRAL / 2;
            int far = west ? x0 - 1 : x0 + SPIRAL;
            passage(far, middle, west ? 26 : mirror(26), middle, FOUNDRY_FLOOR, PASSAGE_HEIGHT);
            int near = west ? x0 + SPIRAL : x0 - 1;
            passage(near, middle, west ? 41 : mirror(41), middle, GALLERY_FLOOR, PASSAGE_HEIGHT);
            fill(near, GALLERY_FLOOR, middle, west ? 41 : mirror(41), GALLERY_FLOOR, middle, FLAGS);
            int door = west ? 41 : mirror(41);
            ways.add(new Way(door, GALLERY_STAND, middle, door, GALLERY_FLOOR + PASSAGE_HEIGHT, middle, west ? Compass.EAST : Compass.WEST));
            int branch = west ? 38 : mirror(39);
            passage(branch, middle + 1, branch + 1, 88, GALLERY_FLOOR, PASSAGE_HEIGHT);
            fill(branch, GALLERY_FLOOR, middle + 1, branch + 1, GALLERY_FLOOR, 88, FLAGS);
            int centre = x0 + SPIRAL / 2;
            passage(centre, z0 + SPIRAL, centre, 88, OBSERVATORY_FLOOR, PASSAGE_HEIGHT);
            fill(centre, OBSERVATORY_FLOOR, z0 + SPIRAL, centre, OBSERVATORY_FLOOR, 88, FLAGS);
        }
    }

    /** The vault behind its tube gate north of the floor, and the spiral stair from it up into the study. */
    private void vault()
    {
        room(AtelierRoomKind.VAULT, 44, 4, 68, 24, FOUNDRY_FLOOR, 10);
        room(AtelierRoomKind.STUDY, 46, 6, 66, 22, OBSERVATORY_FLOOR, 9);
        int gateZ = (int) Math.ceil(CENTRE_Z - ARENA_RADIUS) - 1;
        passage(CENTRE_X - 1, 25, CENTRE_X + 1, gateZ, FOUNDRY_FLOOR, TUBE_GATE_HEIGHT);
        fill(CENTRE_X - 1, FOUNDRY_FLOOR, 25, CENTRE_X + 1, FOUNDRY_FLOOR, gateZ, FLAGS);
        gate(false, true, CENTRE_X - 1, gateZ, Compass.SOUTH);
        spiral(62, 6, List.of(new Landing(FOUNDRY_STAND, Compass.WEST), new Landing(OBSERVATORY_STAND, Compass.SOUTH)), OBSERVATORY_STAND);
    }

    /**
     * The garden Kernacien kept beside the study, walled in plain stone under a starred vault: four square beds of grass between flagged paths
     * along its walls and crossing in the middle, where its basin stands. It is only reached through the study.
     */
    private void garden()
    {
        var room = room(AtelierRoomKind.GARDEN, GARDEN_X0, GARDEN_Z0, GARDEN_X1, GARDEN_Z1, OBSERVATORY_FLOOR, GARDEN_HEIGHT);
        for (int z = room.z0() + 1; z < room.z1(); z++)
            for (int x = room.x0() + 1; x < room.x1(); x++)
                if (x != room.centreX() && z != room.centreZ())
                    set(x, OBSERVATORY_FLOOR, z, SOIL);
        fill(room.x0(), OBSERVATORY_FLOOR + GARDEN_HEIGHT + 1, room.z0(), room.x1(), OBSERVATORY_FLOOR + GARDEN_HEIGHT + 1, room.z1(), COFFER);
        int study = room(AtelierRoomKind.STUDY).x0();
        passage(room.x1() + 1, GARDEN_DOOR_Z, study - 1, GARDEN_DOOR_Z, OBSERVATORY_FLOOR, PASSAGE_HEIGHT);
        fill(room.x1() + 1, OBSERVATORY_FLOOR, GARDEN_DOOR_Z, study - 1, OBSERVATORY_FLOOR, GARDEN_DOOR_Z, FLAGS);
    }

    /** @return whether an asphodel grows from the garden's soil at a column: about two in three, scattered the same in every atelier */
    public static boolean blooms(int x, int z)
    {
        int hash = x * 0x2F0B3 ^ z * 0x1B873;
        hash ^= hash >>> 13;
        hash *= 0x5BD1E995;
        hash ^= hash >>> 15;
        return Math.floorMod(hash, 3) != 0;
    }

    /**
     * The Atelier Door in the forecourt's north wall, a lattice of tubes nine blocks square in a frame banded in brass, the lock on its right
     * jamb, and the mouth the gallery from the hub comes in by.
     */
    private void door()
    {
        fill(DOOR_X0, GALLERY_FLOOR, DOOR_Z - 1, DOOR_X1, GALLERY_FLOOR, DOOR_Z + 1, FLAGS);
        fill(DOOR_X0, DOOR_Y0, DOOR_Z - 1, DOOR_X1, DOOR_Y1, DOOR_Z + 1, AIR);
        fill(DOOR_X0, DOOR_Y0, DOOR_Z, DOOR_X1, DOOR_Y1, DOOR_Z, DOOR);
        for (int z : new int[] { DOOR_Z - 1, DOOR_Z + 1 })
        {
            fill(DOOR_X0 - 1, DOOR_Y0, z, DOOR_X0 - 1, DOOR_Y1 + 1, z, BAND);
            fill(DOOR_X1 + 1, DOOR_Y0, z, DOOR_X1 + 1, DOOR_Y1 + 1, z, BAND);
            fill(DOOR_X0 - 1, DOOR_Y1 + 1, z, DOOR_X1 + 1, DOOR_Y1 + 1, z, BAND);
        }
        set(LOCK_X, LOCK_Y, LOCK_Z, LOCK);
        passage(MOUTH_X0, 118, MOUTH_X1, LENGTH - 1, GALLERY_FLOOR, MOUTH_HEIGHT);
        fill(MOUTH_X0, GALLERY_FLOOR, 118, MOUTH_X1, GALLERY_FLOOR, LENGTH - 1, FLAGS);
    }

    /** Panels the walls of the astronomer's rooms in walnut. */
    private void dress()
    {
        for (var room : rooms)
        {
            if (!room.kind().isAstronomer())
                continue;
            for (int y = room.floorY() + 1; y <= room.floorY() + room.height(); y++)
            {
                for (int z = room.z0() - 1; z <= room.z1() + 1; z++)
                {
                    for (int x = room.x0() - 1; x <= room.x1() + 1; x++)
                    {
                        boolean edge = x < room.x0() || x > room.x1() || z < room.z0() || z > room.z1();
                        if (edge && material(x, y, z) == ASHLAR)
                            set(x, y, z, PANEL);
                    }
                }
            }
        }
    }

    /**
     * The star chart room: a dais raised a step at its east end for the great telescope, railed but for its stair, the scrying glass set in a
     * niche framed in brass, pilasters down both long walls carrying beams across, and over the middle a vault raised two blocks and starred.
     */
    private void starChartRoom()
    {
        var room = room(AtelierRoomKind.STAR_CHART_ROOM);
        int floor = room.floorY(), top = floor + room.height();
        fill(DAIS_X0, floor + 1, DAIS_Z0, room.x1(), floor + 1, DAIS_Z1, FLAGS);
        for (int z = DAIS_Z0; z <= DAIS_Z1; z++)
        {
            boolean steps = z >= DAIS_STEPS_Z0 && z <= DAIS_STEPS_Z1;
            set(DAIS_X0, floor + 1, z, steps ? stairs(Compass.EAST) : FLAGS);
            if (!steps)
                set(DAIS_X0 + 1, floor + 2, z, RAILING);
        }
        for (int x = DAIS_X0 + 1; x < room.x1(); x++)
        {
            set(x, floor + 2, DAIS_Z0, RAILING);
            set(x, floor + 2, DAIS_Z1, RAILING);
        }
        // The niche, and its frame flush in the wall round it
        int wall = room.x1() + 1;
        fill(wall, floor + 3, GLASS_Z0, wall, floor + 4, GLASS_Z0 + 1, AIR);
        for (int y = floor + 2; y <= floor + 5; y++)
            for (int z = GLASS_Z0 - 1; z <= GLASS_Z0 + 2; z++)
                if (material(wall, y, z) != AIR)
                    set(wall, y, z, BAND);
        for (int x : PILASTERS_X)
        {
            for (int z : new int[] { room.z0(), room.z1() })
                if (material(x, floor + 1, z + (z == room.z0() ? -1 : 1)) != AIR)
                    fill(x, floor + 1, z, x, top, z, PIER);
            fill(x, top, room.z0() + 1, x, top, room.z1() - 1, RIB);
        }
        fill(VAULT_X0, top + 1, VAULT_Z0, VAULT_X1, top + 2, VAULT_Z1, AIR);
        fill(VAULT_X0, top + 3, VAULT_Z0, VAULT_X1, top + 3, VAULT_Z1, COFFER);
        for (int x = VAULT_X0 - 1; x <= VAULT_X1 + 1; x++)
            for (int z = VAULT_Z0 - 1; z <= VAULT_Z1 + 1; z++)
                if (x < VAULT_X0 || x > VAULT_X1 || z < VAULT_Z0 || z > VAULT_Z1)
                    fill(x, top + 1, z, x, top + 2, z, BAND);
    }

    /** The optics grindery: two rows of columns down its length make a nave of the way through, with a beam across from each pair. */
    private void opticsGrindery()
    {
        var room = room(AtelierRoomKind.OPTICS_GRINDERY);
        int floor = room.floorY(), top = floor + room.height();
        for (int x : GRINDERY_COLUMNS_X)
        {
            for (int z : GRINDERY_COLUMNS_Z)
                fill(x, floor + 1, z, x, top, z, PIER);
            fill(x, top, GRINDERY_COLUMNS_Z[0] + 1, x, top, GRINDERY_COLUMNS_Z[1] - 1, RIB);
        }
    }

    /** Every face of the plan is the shell, but for the gallery's mouth. */
    private void shell()
    {
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int z = 0; z < LENGTH; z++)
            {
                for (int x = 0; x < WIDTH; x++)
                {
                    boolean face = x == 0 || z == 0 || y == 0 || x == WIDTH - 1 || z == LENGTH - 1 || y == HEIGHT - 1;
                    if (face && material(x, y, z) != AIR)
                        set(x, y, z, SHELL);
                }
            }
        }
    }

    private void gate(boolean lockdown, boolean alongX, int x0, int z0, int front)
    {
        var gate = new Gate(lockdown, alongX, x0, FOUNDRY_STAND, z0, front);
        fill(gate.x0(), gate.y0(), gate.z0(), gate.x1(), gate.y1(), gate.z1(), TUBE_GATE);
        gates.add(gate);
    }

    /**
     * A spiral stair round a core in a well {@value #SPIRAL} blocks square, climbing one block a step along each side and turning on flat
     * corners. Between landings it climbs, and at each landing it runs flat until it reaches the middle of the landing's side, where a door
     * leaves. Under the first turn it stands on solid masonry.
     *
     * @param railY where a railing guards the well's mouth over its last landing
     */
    private void spiral(int x0, int z0, List<Landing> landings, int railY)
    {
        int ring = 4 * (SPIRAL - 1);
        int[][] cells = new int[ring][];
        int[] travel = new int[ring];
        int last = SPIRAL - 1;
        for (int i = 0; i < ring; i++)
        {
            int side = i / last, along = i % last;
            cells[i] = switch (side)
            {
                case 0 -> new int[] { along, 0 };
                case 1 -> new int[] { last, along };
                case 2 -> new int[] { last - along, last };
                default -> new int[] { 0, last - along };
            };
            travel[i] = switch (side)
            {
                case 0 -> along == 0 ? Compass.NORTH : Compass.EAST;
                case 1 -> along == 0 ? Compass.EAST : Compass.SOUTH;
                case 2 -> along == 0 ? Compass.SOUTH : Compass.WEST;
                default -> along == 0 ? Compass.WEST : Compass.NORTH;
            };
        }
        int top = landings.getLast().surface();
        fill(x0, landings.getFirst().surface(), z0, x0 + last, top + PASSAGE_HEIGHT - 1, z0 + last, AIR);
        fill(x0 + 1, landings.getFirst().surface(), z0 + 1, x0 + last - 1, top - 1, z0 + last - 1, ASHLAR);

        int[] lowest = new int[ring];
        int[] highest = new int[ring];
        java.util.Arrays.fill(lowest, -1);
        int at = middleOf(landings.getFirst().side());
        int surface = landings.getFirst().surface();
        int next = 1;
        lowest[at] = highest[at] = surface - 1;
        while (next < landings.size())
        {
            at = (at + 1) % ring;
            var landing = landings.get(next);
            boolean corner = at % last == 0;
            int x = x0 + cells[at][0], z = z0 + cells[at][1];
            if (surface < landing.surface() && !corner)
            {
                surface++;
                set(x, surface - 1, z, stairs(travel[at]));
            }
            else
                set(x, surface - 1, z, FLAGS);
            if (lowest[at] < 0)
                lowest[at] = surface - 1;
            highest[at] = surface - 1;
            if (surface == landing.surface() && at == middleOf(landing.side()))
                next++;
        }
        for (int i = 0; i < ring; i++)
        {
            int x = x0 + cells[i][0], z = z0 + cells[i][1];
            if (lowest[i] > landings.getFirst().surface())
                fill(x, landings.getFirst().surface(), z, x, lowest[i] - 1, z, ASHLAR);
            if (highest[i] <= railY - 4)
                set(x, railY, z, RAILING);
        }
    }

    private static int middleOf(int side)
    {
        int half = (SPIRAL - 1) / 2;
        return switch (side)
        {
            case Compass.NORTH -> half;
            case Compass.EAST -> (SPIRAL - 1) + half;
            case Compass.SOUTH -> 2 * (SPIRAL - 1) + half;
            default -> 3 * (SPIRAL - 1) + half;
        };
    }
}
