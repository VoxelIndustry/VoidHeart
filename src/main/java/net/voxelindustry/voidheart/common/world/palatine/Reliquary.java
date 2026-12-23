package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;

/**
 * A reliquary: a chapel on a player's own scale at the back of a bay off a gallery. Three steps climb a dais as wide as a flight is twice; on it a
 * plinth of living metal holds a case of obsidian glass, and behind it a niche is cut into the back wall, a socket at its back, framed in carved bands,
 * lit within and dark without, under a glyph lintel. It stands only in a bay level with its gallery whose room no other space, cut or flight takes,
 * so every cell meeting it lays it whole.
 *
 * @param bay   the bay it stands in
 * @param axis  the bay's long axis, the gallery's
 * @param back  the last block of the bay's air before its back wall, across the axis
 * @param out   which way across the axis the back wall lies
 * @param middle where along the axis its middle stands
 */
public record Reliquary(Volume bay, int axis, int back, int out, int middle)
{
    /**
     * Where a reliquary stands, as the halls' cells keep it for what is done there.
     *
     * @param x  the lower of its case's two blocks of glass, on the plinth
     * @param dx which way it faces, one of {@code dx} and {@code dz} 1 or -1 and the other 0
     */
    public record Site(int x, int y, int z, int dx, int dz)
    {
        /** How far behind its case and over the case's foot its socket is set. */
        public static final int SOCKET_BACK = CASE_ROW + NICHE_DEEP + 1;
        public static final int SOCKET_UP = 3;
        /** How far a block of it lies from its case at most, along either axis. */
        public static final int REACH = SOCKET_BACK;

        public int socketX()
        {
            return x - dx * SOCKET_BACK;
        }

        public int socketY()
        {
            return y + SOCKET_UP;
        }

        public int socketZ()
        {
            return z - dz * SOCKET_BACK;
        }

        /** Whether a block is of its case, the case's cap, its plinth or its socket. */
        public boolean holds(int blockX, int blockY, int blockZ)
        {
            if (blockX == socketX() && blockY == socketY() && blockZ == socketZ())
                return true;
            int aside = Math.max(Math.abs(blockX - x), Math.abs(blockZ - z));
            return aside == 0 && blockY >= y && blockY <= y + 2 || aside <= 1 && blockY == y - 1;
        }

        /** The height of the bay's floor its steps come down to. */
        public int floor()
        {
            return y - 1 - STEPS;
        }
    }

    /** The share of the bays that fit one which hold one: all, since only about one bay in thirty fits, fewer than the one in twenty wanted. */
    static final double ODDS = 1;
    /** The dais's half width along the bay, its depth from the back wall and its steps' rise. */
    static final int HALF = 5;
    public static final int DAIS = 6;
    public static final int STEPS = 3;
    /** The niche's half width, height over the dais and depth into the wall. */
    static final int NICHE_HALF = 2;
    static final int NICHE_HIGH = 7;
    public static final int NICHE_DEEP = 2;
    /** How far out from the back wall its case stands. */
    static final int CASE_ROW = 2;
    /** The least a bay must run along its gallery and reach back from its mouth to hold one, and how far round it must lie clear. */
    static final int LEAST_LENGTH = 24;
    static final int LEAST_DEPTH = 20;
    private static final long SALT = 0x72656C6971756172L;

    /** Whether the key draws a reliquary into this bay, before whether it fits. */
    static boolean drawn(long key, Volume bay)
    {
        return PalatineRandom.unit(PalatineRandom.hash(key, SALT, bay.hash())) < ODDS;
    }

    int floor()
    {
        return bay.y0();
    }

    /** A place given along the axis and back from the back wall's inner face, {@code 0} the last row of air. */
    int across(int fromBack)
    {
        return back - out * fromBack;
    }

    /** Which of the bay's walls is its back: 0 and 1 the walls at its low and high x, 2 and 3 at its low and high z, as the arcades count them. */
    int backSide()
    {
        return (axis == X ? 2 : 0) + (out > 0 ? 1 : 0);
    }

    /** The arcade bay starting at {@code b0} along the back wall lies behind its frames. */
    boolean hides(int b0, int bayWidth)
    {
        return b0 - 2 <= middle + HALF + 1 && b0 + bayWidth + 1 >= middle - HALF - 1;
    }

    /** The room it takes from the bay: its dais and steps, the step before them and the headroom over all, {x0, y0, z0, x1, y1, z1}. */
    int[] room()
    {
        var box = VolumePlan.slab(axis, middle - HALF - 1, floor() - DECK, Math.min(across(-NICHE_DEEP - 2), across(DAIS + STEPS + 1)), middle + HALF + 1,
                floor() + STEPS + NICHE_HIGH + 6, Math.max(across(-NICHE_DEEP - 2), across(DAIS + STEPS + 1)), AIR, PlanBox.SET);
        return new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() };
    }

    /** The flight up its dais: its treads climb toward the back wall, the dais's top straight on past the last. */
    CellPlan.Flight flight()
    {
        int foot = across(DAIS + STEPS - 1);
        int u0 = middle - HALF;
        return axis == X
                ? new CellPlan.Flight(u0, floor(), foot, 0, out, 2 * HALF + 1, 1, 0, STEPS)
                : new CellPlan.Flight(foot, floor(), u0, out, 0, 2 * HALF + 1, 0, 1, STEPS);
    }

    /** What is cut into the back wall, written with the walls' openings. */
    void cut(List<PlanBox> walls)
    {
        int top = floor() + STEPS;
        walls.add(slab(middle - NICHE_HALF, middle + NICHE_HALF, top, top + NICHE_HIGH - 1, -1, -NICHE_DEEP, AIR, PlanBox.SET));
    }

    /** Its dais, steps, plinth and case, and what dresses the wall round its niche. */
    void lay(List<PlanBox> out)
    {
        int f = floor();
        int u0 = middle - HALF;
        int u1 = middle + HALF;
        out.add(slab(u0, u1, f, f + STEPS - 1, 0, DAIS + STEPS - 2, STONE, PlanBox.SET));
        var stair = axis == X ? PalatineMaterial.stair(0, this.out) : PalatineMaterial.stair(this.out, 0);
        for (int step = 0; step < STEPS; step++)
        {
            int row = DAIS + STEPS - 1 - step;
            if (step + 1 < STEPS)
                out.add(slab(u0, u1, f + step + 1, f + STEPS - 1, row, row, AIR, PlanBox.SET));
            out.add(slab(u0, u1, f + step, f + step, row, row, stair, PlanBox.SET));
        }
        int top = f + STEPS;
        out.add(slab(middle - 1, middle + 1, top, top, 1, 3, METAL, PlanBox.SET));
        out.add(slab(middle, middle, top + 1, top + 2, CASE_ROW, CASE_ROW, GLASS, PlanBox.SET));
        out.add(slab(middle, middle, top + 3, top + 3, CASE_ROW, CASE_ROW, METAL, PlanBox.SET));
        // The niche: a socket at its back, a lit frame round it, a dark one outside that and a glyph lintel between
        out.add(slab(middle, middle, top + 4, top + 4, -NICHE_DEEP - 1, -NICHE_DEEP - 1, SOCKET, PlanBox.SET));
        frame(out, middle - NICHE_HALF - 1, middle + NICHE_HALF + 1, top, top + NICHE_HIGH, CARVED);
        frame(out, middle - NICHE_HALF - 3, middle + NICHE_HALF + 3, top, top + NICHE_HIGH + 3, CARVED_DARK);
        out.add(slab(middle - NICHE_HALF - 2, middle + NICHE_HALF + 2, top + NICHE_HIGH + 1, top + NICHE_HIGH + 2, -1, -1, GLYPH, PlanBox.DRESS_STONE));
        // A green line across the bay's floor before the steps
        out.add(slab(u0 - 1, u1 + 1, f - 1, f - 1, DAIS + STEPS + 1, DAIS + STEPS + 1, MOSAIC_GREEN, PlanBox.DRESS_DECK));
    }

    /** Where one stands on the dais, before the case. */
    CellPlan.Spot spot()
    {
        return PalatineVolumes.at(axis, middle, floor() + STEPS, across(DAIS - 1), "reliquary");
    }

    Site site()
    {
        int row = across(CASE_ROW);
        int y = floor() + STEPS + 1;
        return axis == X ? new Site(middle, y, row, 0, -out) : new Site(row, y, middle, -out, 0);
    }

    /** Jambs and a head on the wall's face round the niche, open at the dais. */
    private void frame(List<PlanBox> out, int u0, int u1, int y0, int y1, PalatineMaterial band)
    {
        out.add(slab(u0, u1, y1, y1, -1, -1, band, PlanBox.DRESS_STONE));
        out.add(slab(u0, u0, y0, y1, -1, -1, band, PlanBox.DRESS_STONE));
        out.add(slab(u1, u1, y0, y1, -1, -1, band, PlanBox.DRESS_STONE));
    }

    /** A box along the bay from u0 to u1 and back from the back wall's inner face from {@code from} to {@code to}, negative into the wall. */
    private PlanBox slab(int u0, int u1, int y0, int y1, int from, int to, PalatineMaterial material, int mode)
    {
        int a = across(from);
        int b = across(to);
        return VolumePlan.slab(axis, u0, y0, Math.min(a, b), u1, y1, Math.max(a, b), material, mode);
    }
}
