package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Kind;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;

import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.DECK;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.WALL;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;

/**
 * A processional, the straight gallery laid kilometres long on the axis the Seat lies on ({@link Kind#PROCESSIONAL}): seated colossi line its walls in
 * pairs facing across it, faceless, a socket in each one's chest; and its end toward the Seat opens onto a balcony, the Seat framed in its mouth.
 * <p>
 * A colossus stands only where nothing else does: no other space's shell, no cut and no flight that could be laid takes any of its room, so every cell
 * that meets it lays it whole, and none takes a way from the processional's floor.
 */
final class Processional
{
    /** Colossi stand on a world grid along the processional, a pair at each site. */
    static final int COLOSSUS_PITCH = 64;
    /** How far a colossus reaches either way along the wall from its site, and out from the wall into the processional. */
    static final int COLOSSUS_HALF = 12;
    static final int COLOSSUS_DEPTH = 18;
    /** The top of its crown over the floor, under the vault's spring. */
    static final int COLOSSUS_HEIGHT = 94;
    /** How far a pair may slide along from its site to stand clear of what crosses the processional, nearest first; sites stay a colossus apart. */
    static final int SLIDE = 16;
    static final int[] SLIDES = { 0, -8, 8, -16, 16 };
    /** How far from either end of the processional the first site stands. */
    static final int END_CLEAR = 48;
    /** How far the balcony runs out past the processional's end, and how far in from its walls it stands. */
    static final int BALCONY = 24;
    static final int BALCONY_INSET = 4;

    /**
     * A colossus's shape as boxes, {u0, u1, c0, c1, y0, y1, material}: u along the processional from its site, c out from the wall's face into the
     * processional, y up from the floor. Its body first, then what is cut and inlaid in it.
     */
    private static final int[][] SHAPE = {
            // Plinth and throne
            { -12, 11, 0, COLOSSUS_DEPTH - 1, 0, 9, 1 },
            { -11, 10, 0, 5, 10, 71, 1 },
            { -9, 8, 0, 4, 72, 73, 1 },
            { -11, -10, 6, 15, 10, 41, 1 },
            { 9, 10, 6, 15, 10, 41, 1 },
            // Feet, shins and lap
            { -8, -2, 11, 17, 10, 12, 1 },
            { 1, 7, 11, 17, 10, 12, 1 },
            { -8, -2, 11, 16, 13, 35, 1 },
            { 1, 7, 11, 16, 13, 35, 1 },
            { -8, 7, 6, 16, 36, 43, 1 },
            // Torso, shoulders and arms, the forearms laid along the thighs
            { -7, 6, 6, 13, 44, 73, 1 },
            { -9, 8, 6, 12, 66, 75, 1 },
            { -9, -8, 6, 12, 46, 65, 1 },
            { 7, 8, 6, 12, 46, 65, 1 },
            { -8, -6, 8, 16, 44, 46, 1 },
            { 5, 7, 8, 16, 44, 46, 1 },
            // Neck, head and its cap, faceless
            { -2, 1, 8, 11, 76, 78, 1 },
            { -4, 3, 6, 12, 79, 90, 1 },
            { -5, 4, 6, 9, 79, 92, 1 },
            { -3, 2, 7, 11, 91, COLOSSUS_HEIGHT - 1, 1 },
            // A collar and cuffs of living metal
            { -9, 8, 6, 12, 74, 75, 2 },
            { -8, -6, 16, 16, 44, 46, 2 },
            { 5, 7, 16, 16, 44, 46, 2 },
            // The chest's socket in a lit frame, a dark band across the brow, a frieze round the plinth, script down the throne's arms
            { -2, 1, 13, 13, 61, 64, 3 },
            { -1, 0, 13, 13, 62, 63, 4 },
            { -4, 3, 12, 12, 86, 86, 5 },
            { -12, 11, COLOSSUS_DEPTH - 1, COLOSSUS_DEPTH - 1, 4, 5, 6 },
            { -12, 11, COLOSSUS_DEPTH - 1, COLOSSUS_DEPTH - 1, 9, 9, 5 },
            { -11, -11, 10, 10, 14, 38, 6 },
            { 10, 10, 10, 10, 14, 38, 6 },
    };

    private static final PalatineMaterial[] MATERIALS = { AIR, STONE, METAL, CARVED, SOCKET, CARVED_DARK, GLYPH };

    /**
     * A colossus at a site along a processional's wall.
     *
     * @param side 0 against the wall at the processional's low edge across its axis, 1 against the high one
     */
    record Colossus(Volume processional, int axis, int side, int site)
    {
        /** The wall's face this colossus sits against, the first block inside the processional, and which way is out from the wall into it. */
        int inner()
        {
            return side == 0 ? processional.across0(axis) : processional.across1(axis);
        }

        int out()
        {
            return side == 0 ? 1 : -1;
        }

        /** The room it takes: its whole block, from under the floor's deck to over its crown, room for another space's deck above it included. */
        int[] room()
        {
            int c0 = inner();
            int c1 = inner() + out() * (COLOSSUS_DEPTH + 1);
            var box = VolumePlan.slab(axis, site - COLOSSUS_HALF, processional.y0() - DECK, Math.min(c0, c1), site + COLOSSUS_HALF - 1,
                    processional.y0() + COLOSSUS_HEIGHT + DECK,
                    Math.max(c0, c1), AIR, PlanBox.SET);
            return new int[] { box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ() };
        }

        /** The arcade bay starting at {@code b0} along the wall it sits against, pilasters counted, lies behind it. */
        boolean hides(int b0, int bay)
        {
            return b0 - 2 <= site + COLOSSUS_HALF - 1 && b0 + bay + 1 >= site - COLOSSUS_HALF;
        }

        /** Its boxes, body first. */
        void lay(List<PlanBox> out)
        {
            int floor = processional.y0();
            for (int[] part : SHAPE)
            {
                int a = inner() + out() * part[2];
                int b = inner() + out() * part[3];
                out.add(VolumePlan.slab(axis, site + part[0], floor + part[4], Math.min(a, b), site + part[1], floor + part[5], Math.max(a, b),
                        MATERIALS[part[6]], PlanBox.SET));
            }
        }

        /** It as whatever wears it knows it. */
        Statue statue()
        {
            return new Statue(axis, site, inner(), out(), processional.y0());
        }

        /** Where one stands on the floor before it, looking up at it. */
        CellPlan.Spot before()
        {
            return PalatineVolumes.at(axis, site, processional.y0(), inner() + out() * (COLOSSUS_DEPTH + 6), "colossus");
        }
    }

    private Processional()
    {
    }

    /** The sites colossi may stand at along a processional, on the world's grid, clear of its ends. */
    static int[] sites(Volume v, int axis)
    {
        int first = Math.ceilDiv(v.along0(axis) + END_CLEAR + COLOSSUS_HALF + SLIDE - COLOSSUS_PITCH / 2, COLOSSUS_PITCH);
        int last = Math.floorDiv(v.along1(axis) - END_CLEAR - COLOSSUS_HALF - SLIDE - COLOSSUS_PITCH / 2, COLOSSUS_PITCH);
        if (last < first)
            return new int[0];
        int[] sites = new int[last - first + 1];
        for (int k = 0; k < sites.length; k++)
            sites[k] = (first + k) * COLOSSUS_PITCH + COLOSSUS_PITCH / 2;
        return sites;
    }

    /** Which end of a processional lies toward the Seat: its high end along its axis, or its low one. */
    static boolean seatAtHigh(long key)
    {
        return PalatineSeat.sense(key) > 0;
    }

    /** The balcony's deck past a processional's end toward the Seat, {x0, z0, x1, z1}, walls inset. */
    static int[] balcony(long key, Volume v)
    {
        int axis = PalatineSeat.axis(key);
        boolean high = seatAtHigh(key);
        int a0 = high ? v.along1(axis) + 1 : v.along0(axis) - WALL - BALCONY;
        int a1 = high ? v.along1(axis) + WALL + BALCONY : v.along0(axis) - 1;
        int c0 = v.across0(axis) + BALCONY_INSET;
        int c1 = v.across1(axis) - BALCONY_INSET;
        return axis == X ? new int[] { a0, c0, a1, c1 } : new int[] { c0, a0, c1, a1 };
    }
}
