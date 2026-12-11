package net.voxelindustry.voidheart.common.world.shores;

import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The camp the atelier's maker pitched in the sealed dominion and left long ago: a canvas pavilion he worked in, a tent he slept in, a workshop under a
 * fly and a sighting post trained inland on the citadel, round a cold fire. It stands on one pad of ash levelled at the land's mean height, the land
 * blended back round it, and nothing in it is sealed. Pure.
 * <p>
 * Across the pad {@code u} runs east from its west edge and {@code i} north, inland, from its south edge; heights {@code h} are up from where feet stand.
 */
public final class ShoresCamp implements ShoresStructure
{
    /** How far east of its dominion's west border the pad starts, clear of the border's ridge or ravine. */
    static final int        WEST_GAP = 44;
    public static final int WIDTH    = 48;
    /** It lies across the ridges' pass, so whoever comes over from the dominion west of it walks into it. */
    public static final int SOUTH    = (int) ShoresTerrain.PASS_AT - 20;
    public static final int DEPTH    = 40;
    public static final int BLEND    = 10;
    static final int        LOW      = 1;
    static final int        HIGH     = 8;

    private static final int PAVILION_U = 6, PAVILION_I = 20, PAVILION_WIDTH = 9, PAVILION_DEPTH = 14;
    private static final int TENT_U     = 3, TENT_I = 5, TENT_WIDTH = 5, TENT_DEPTH = 8;
    private static final int FIRE_U     = 20, FIRE_I = 14;
    private static final int FLY_U0     = 27, FLY_I0 = 17, FLY_U1 = 34, FLY_I1 = 23, FLY_TOP = 3;
    private static final int POST_U0    = 36, POST_I0 = 32, POST_U1 = 42, POST_I1 = 38;

    private final int         west;
    private final int         level;
    private final int[]       grid   = new int[WIDTH * DEPTH * (LOW + HIGH)];
    private final List<int[]> folios = new ArrayList<>();
    /** Every block of every folio's holder, each a world x, y, z and the folio's index. */
    private final List<int[]> folioBlocks = new ArrayList<>();
    private int[]             telescope;

    ShoresCamp(ShoresPlan plan)
    {
        west = VoidShores.dominionWest(ShoresLanding.SEALED) + WEST_GAP;
        long feet = 0;
        for (int u = 0; u < WIDTH; u++)
        {
            for (int i = 0; i < DEPTH; i++)
                feet += ShoresTerrain.top(plan, west + u, -(SOUTH + i)) + 1;
        }
        level = Math.round(feet / (float) (WIDTH * DEPTH));
        layPavilion();
        layTent();
        layFire();
        layWorkshop();
        laySightingPost();
        layStores();
    }

    /** The height feet stand at all over the camp. */
    public int level()
    {
        return level;
    }

    public int west()
    {
        return west;
    }

    public boolean contains(int x, int z)
    {
        return inside(x - west, -z - SOUTH);
    }

    /** Where each of the camp's folios lies, in world coordinates: x, y, z of the block it lies on. */
    public List<int[]> folios()
    {
        return Collections.unmodifiableList(folios);
    }

    /** Which of its folios lies on the block at a place, its holder spanning several blocks, or -1. */
    public int folioAt(int x, int y, int z)
    {
        for (int[] block : folioBlocks)
        {
            if (block[0] == x && block[1] == y && block[2] == z)
                return block[3];
        }
        return -1;
    }

    /** Where the telescope on the sighting post stands, in world coordinates. */
    public int[] telescope()
    {
        return telescope.clone();
    }

    /** Where its cold fire lies, in world coordinates. */
    public int[] fire()
    {
        return new int[] { west + FIRE_U, level, -(SOUTH + FIRE_I) };
    }

    /** Where a player comes into the camp from the west, feet on its pad's west edge, facing east. */
    public int[] entrance()
    {
        return new int[] { west, level, -(SOUTH + PAVILION_I - 2) };
    }

    /** The code of the camp's block at a place, read with {@link CampBlock}, or 0 where it leaves the land as it is. */
    public int code(int x, int y, int z)
    {
        int u = x - west;
        int i = -z - SOUTH;
        int h = y - level;
        if (!inside(u, i) || h < -LOW || h >= HIGH)
            return 0;
        return grid[index(u, i, h)];
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        if (top == ShoresTerrain.NONE)
            return top;
        int u = x - west;
        int i = -z - SOUTH;
        if (inside(u, i))
            return level - 1;
        int out = Math.max(Math.max(-u, u - (WIDTH - 1)), Math.max(-i, i - (DEPTH - 1)));
        if (out > BLEND)
            return top;
        int edge = level - 1;
        return Math.round(edge + (top - edge) * out / (float) (BLEND + 1));
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        return code(x, y, z) == 0 ? ShoresBuild.EMPTY : ShoresBuild.CAMP;
    }

    @Override
    public int[] builtSpan(int x, int z)
    {
        return contains(x, z) ? new int[] { level - LOW, level + HIGH - 1 } : null;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }

    private static boolean inside(int u, int i)
    {
        return u >= 0 && u < WIDTH && i >= 0 && i < DEPTH;
    }

    private static int index(int u, int i, int h)
    {
        return ((h + LOW) * DEPTH + i) * WIDTH + u;
    }

    private void set(int u, int i, int h, int code)
    {
        int index = index(u, i, h);
        if (grid[index] != 0)
            throw new IllegalStateException("Two things laid at " + u + " " + i + " " + h + " in the camp");
        grid[index] = code;
    }

    private void deck(int u0, int i0, int u1, int i1)
    {
        for (int u = u0; u <= u1; u++)
        {
            for (int i = i0; i <= i1; i++)
                set(u, i, -1, CampBlock.DECK.code());
        }
    }

    /**
     * Pitches a ridge tent running north from {@code i0}, its canvas stepping up from both sides to a ridge over its middle column, each closed end walled
     * up to the roof and its ridge run on a block past it onto a pole.
     */
    private void tent(int u0, int i0, int width, int depth, boolean closedSouth, boolean closedNorth)
    {
        int half = width / 2;
        int i1 = i0 + depth - 1;
        for (int column = 0; column < width; column++)
        {
            int u = u0 + column;
            int roof = half - Math.abs(column - half);
            int code = column == half ? CampBlock.CANVAS_SLAB.code() : CampBlock.CANVAS_STAIRS.code(column < half ? Compass.EAST : Compass.WEST, false);
            for (int i = i0; i <= i1; i++)
                set(u, i, roof, code);
            for (int h = 0; h < roof; h++)
            {
                if (closedSouth)
                    set(u, i0, h, CampBlock.CANVAS.code());
                if (closedNorth)
                    set(u, i1, h, CampBlock.CANVAS.code());
            }
        }
        if (closedSouth)
            ridgePole(u0 + half, i0 - 1, half);
        if (closedNorth)
            ridgePole(u0 + half, i1 + 1, half);
    }

    private void ridgePole(int u, int i, int top)
    {
        for (int h = 0; h < top; h++)
            set(u, i, h, CampBlock.POLE.code());
        set(u, i, top, CampBlock.CANVAS_SLAB.code());
    }

    /**
     * Stands a prop with its footprint's north-west corner at a place.
     */
    private void put(AtelierProp prop, int u, int i, int h, int facing)
    {
        for (var piece : prop.pieces())
        {
            int[] at = prop.turned(piece.x(), piece.z(), facing);
            set(u + at[0], i - at[1], h + piece.y(), CampBlock.of(prop, piece.index(), facing));
        }
    }

    private void put(UnderwayProp prop, int u, int i, int facing)
    {
        put(prop, u, i, 0, facing);
    }

    private void put(UnderwayProp prop, int u, int i, int h, int facing)
    {
        set(u, i, h, CampBlock.of(prop, facing));
    }

    /** Lays a folio on a prop just put at a place, and on whatever was put over it. */
    private void folio(AtelierProp holder, int u, int i, int facing)
    {
        int index = folios.size();
        folios.add(new int[] { west + u, level, -(SOUTH + i) });
        for (var piece : holder.pieces())
        {
            int[] at = holder.turned(piece.x(), piece.z(), facing);
            for (int h = piece.y(); h < HIGH && grid[index(u + at[0], i - at[1], h)] != 0; h++)
                folioBlocks.add(new int[] { west + u + at[0], level + h, -(SOUTH + i - at[1]), index });
        }
    }

    /** His study, open toward the fire: a desk at its back, a lectern, his plans and instruments along its low sides. */
    private void layPavilion()
    {
        int u0 = PAVILION_U, i0 = PAVILION_I;
        tent(u0, i0, PAVILION_WIDTH, PAVILION_DEPTH, false, true);
        deck(u0 + 1, i0, u0 + PAVILION_WIDTH - 2, i0 + PAVILION_DEPTH - 1);
        put(AtelierProp.READING_DESK, u0 + 3, i0 + 12, 0, Compass.SOUTH);
        put(AtelierProp.INK_AND_QUILLS, u0 + 4, i0 + 12, 1, Compass.SOUTH);
        put(AtelierProp.STOOL, u0 + 3, i0 + 11, 0, Compass.NORTH);
        put(AtelierProp.CHAINED_LECTERN, u0 + 2, i0 + 7, 0, Compass.EAST);
        folio(AtelierProp.CHAINED_LECTERN, u0 + 2, i0 + 7, Compass.EAST);
        put(AtelierProp.PLAN_RACK, u0 + 1, i0 + 10, 0, Compass.EAST);
        put(AtelierProp.PLAN_BIN, u0 + 1, i0 + 5, 0, Compass.EAST);
        put(AtelierProp.INSTRUMENT_CASE, u0 + 2, i0 + 3, 0, Compass.EAST);
        put(AtelierProp.CHART_CABINET, u0 + 7, i0 + 5, 0, Compass.WEST);
        put(AtelierProp.LAMP_STANDARD, u0 + 6, i0 + 2, 0, Compass.WEST);
    }

    private void layTent()
    {
        int u0 = TENT_U, i0 = TENT_I;
        tent(u0, i0, TENT_WIDTH, TENT_DEPTH, true, false);
        deck(u0 + 1, i0, u0 + TENT_WIDTH - 2, i0 + TENT_DEPTH - 1);
        put(UnderwayProp.COT, u0 + 1, i0 + 3, Compass.NORTH);
        put(UnderwayProp.KIT_BAG, u0 + 3, i0 + 2, Compass.WEST);
        put(UnderwayProp.FOOTLOCKER, u0 + 3, i0 + 5, Compass.WEST);
    }

    private void layFire()
    {
        set(FIRE_U, FIRE_I, 0, CampBlock.CAMPFIRE.code());
        put(UnderwayProp.BENCH, FIRE_U, FIRE_I - 3, Compass.NORTH);
        put(UnderwayProp.BENCH, FIRE_U - 3, FIRE_I, Compass.EAST);
        set(FIRE_U + 3, FIRE_I - 1, 0, CampBlock.LOG.code(Compass.NORTH, false));
        set(FIRE_U + 3, FIRE_I, 0, CampBlock.LOG.code(Compass.NORTH, false));
        put(UnderwayProp.MESS_KIT, FIRE_U + 1, FIRE_I - 3, Compass.NORTH);
        put(UnderwayProp.BUCKET, FIRE_U - 2, FIRE_I - 2, Compass.NORTH);
    }

    /** Where he made the parts of what binds the sealed pilgrim, under a fly on four poles. */
    private void layWorkshop()
    {
        for (int u : new int[] { FLY_U0, FLY_U1 })
        {
            for (int i : new int[] { FLY_I0, FLY_I1 })
            {
                for (int h = 0; h < FLY_TOP; h++)
                    set(u, i, h, CampBlock.POLE.code());
            }
        }
        for (int u = FLY_U0; u <= FLY_U1; u++)
        {
            for (int i = FLY_I0; i <= FLY_I1; i++)
                set(u, i, FLY_TOP, CampBlock.CANVAS_SLAB.code());
        }
        put(AtelierProp.DRAFTING_TABLE, FLY_U0 + 1, FLY_I0 + 2, 0, Compass.SOUTH);
        folio(AtelierProp.DRAFTING_TABLE, FLY_U0 + 1, FLY_I0 + 2, Compass.SOUTH);
        put(AtelierProp.GRINDING_WHEEL, FLY_U0 + 1, FLY_I1 - 1, 0, Compass.SOUTH);
        put(AtelierProp.WORK_TABLE, FLY_U0 + 3, FLY_I1 - 1, 0, Compass.SOUTH);
        put(AtelierProp.ARM_MODELS, FLY_U0 + 3, FLY_I1 - 1, 1, Compass.SOUTH);
        put(AtelierProp.WORK_TABLE, FLY_U0 + 4, FLY_I1 - 1, 0, Compass.SOUTH);
        put(AtelierProp.COMPASSES, FLY_U0 + 4, FLY_I1 - 1, 1, Compass.SOUTH);
        put(AtelierProp.MODEL_ARMATURE, FLY_U0 + 6, FLY_I1 - 1, 0, Compass.SOUTH);
        put(AtelierProp.ANVIL, FLY_U0 + 5, FLY_I0 + 2, 0, Compass.WEST);
        put(AtelierProp.INGOT_STACK, FLY_U0 + 6, FLY_I0 + 2, 0, Compass.NORTH);
    }

    /** A deck at the camp's inland corner with his telescope and astrolabe trained north on the citadel. */
    private void laySightingPost()
    {
        deck(POST_U0, POST_I0, POST_U1, POST_I1);
        int u = POST_U0 + 3;
        put(AtelierProp.TELESCOPE_TRIPOD, u, POST_I1 - 1, 0, Compass.NORTH);
        telescope = new int[] { west + u, level, -(SOUTH + POST_I1 - 1) };
        put(AtelierProp.STANDING_ASTROLABE, POST_U0 + 1, POST_I1 - 1, 0, Compass.NORTH);
        put(AtelierProp.WORK_TABLE, POST_U1 - 1, POST_I0 + 3, 0, Compass.WEST);
        put(UnderwayProp.PAPERS, POST_U1 - 1, POST_I0 + 3, 1, Compass.WEST);
        folio(AtelierProp.WORK_TABLE, POST_U1 - 1, POST_I0 + 3, Compass.WEST);
        put(AtelierProp.STOOL, u, POST_I0 + 2, 0, Compass.NORTH);
        put(AtelierProp.LAMP_STANDARD, POST_U0, POST_I0 + 1, 0, Compass.EAST);
    }

    private void layStores()
    {
        put(UnderwayProp.CRATE_STACK, 16, 31, Compass.WEST);
        put(UnderwayProp.CRATE, 16, 29, Compass.WEST);
        put(UnderwayProp.SACKS, 17, 32, Compass.WEST);
        put(UnderwayProp.CRATE_OPEN, FLY_U1 + 2, FLY_I0 + 3, Compass.WEST);
        put(UnderwayProp.CRATE_STACK, FLY_U1 + 2, FLY_I0 + 1, Compass.WEST);
        put(UnderwayProp.SACKS, FLY_U1 + 2, FLY_I0 + 5, Compass.WEST);
        put(UnderwayProp.BROKEN_CRATE, FLY_U0 - 2, FLY_I1 + 1, Compass.SOUTH);
        put(UnderwayProp.TARP_PILE, FLY_U1 + 1, FLY_I1 + 2, Compass.NORTH);
        put(UnderwayProp.LITTER, 12, 16, Compass.NORTH);
        put(UnderwayProp.LITTER, 24, 9, Compass.EAST);
        put(UnderwayProp.LITTER, 30, 28, Compass.SOUTH);
    }
}
