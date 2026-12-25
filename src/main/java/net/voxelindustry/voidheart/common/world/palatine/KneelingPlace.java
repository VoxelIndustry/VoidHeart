package net.voxelindustry.voidheart.common.world.palatine;

import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * Where the court knelt: at the foot of a pier holding up a hung floor, one in some fifteen, wound with two fins lit along their edges, a socket set in
 * the floor before it with five steel cushions round it and a green line round them. Nothing more; it rewards looking.
 *
 * @param x      the pier's middle
 * @param z      the pier's middle
 * @param floor  the floor's height at the pier's foot, where one stands
 * @param top    the last block of the pier, under the deck it holds
 * @param facing which way from the pier the socket lies: 0 to 3 toward low z, high x, high z and low x
 */
record KneelingPlace(int x, int z, int floor, int top, int facing)
{
    /** Of the piers holding up a hung floor, the share drawn to hold one. */
    static final double ODDS = 1.0 / 15;
    /** How far the fins stand out from the pier's faces, and how far apart they climb a turn. */
    static final int FIN_REACH = 2;
    static final int FIN_PERIOD = 40;
    /** How far the socket lies from the pier's middle. */
    static final int OUT = 14;
    /** How far round the socket the cushions kneel, and the green line round them. */
    static final double KNEEL = 4;
    static final double LINE = 7;
    static final int CUSHIONS = 5;
    /** How far round the socket its room reaches. */
    static final int REACH = 8;
    private static final long SALT = 0x6B6E65656C696E67L;

    /** Whether the pier at a place is drawn to hold one, and which way it tries first, or -1. */
    static int drawn(long seed, int x, int z)
    {
        long hash = PalatineRandom.hash(seed, SALT, x, z);
        return PalatineRandom.unit(hash) < ODDS ? (int) Math.floorMod(hash >>> 12, 4L) : -1;
    }

    int socketX()
    {
        return x + (facing == 1 ? OUT : facing == 3 ? -OUT : 0);
    }

    int socketZ()
    {
        return z + (facing == 2 ? OUT : facing == 0 ? -OUT : 0);
    }

    /** The room it takes, from the deck under the floor to headroom over the cushions: the ring round the socket, and the pier with its fins. */
    int[][] rooms(int half)
    {
        int sx = socketX();
        int sz = socketZ();
        int fin = half + FIN_REACH;
        return new int[][] {
                { sx - REACH, floor - PalatineVolumes.DECK, sz - REACH, sx + REACH, floor + 3, sz + REACH },
                { x - fin, floor, z - fin, x + fin - 1, top, z + fin - 1 }
        };
    }

    /** The columns of floor it needs whole round the socket. */
    int[] ground()
    {
        int sx = socketX();
        int sz = socketZ();
        return new int[] { sx - REACH, sz - REACH, sx + REACH, sz + REACH };
    }

    /** Lays it: the fins round the pier into {@code solid}, the cushions over the floor, and the socket and the green line into it. */
    void lay(long seed, int half, List<PlanBox> solid, List<PlanBox> detail)
    {
        double phase = PalatineRandom.unit(PalatineRandom.hash(seed, SALT, z, x));
        for (double turn : new double[] { phase, phase + 0.5 })
            PalatineForms.fin(solid, solid, x, z, half, FIN_REACH, 2, FIN_PERIOD, turn, floor, top, STONE, LIGHT, PlanBox.SET);
        int sx = socketX();
        int sz = socketZ();
        detail.add(PlanBox.of(sx, floor - 1, sz, sx, floor - 1, sz, SOCKET, PlanBox.INLAY));
        PalatineForms.ring(detail, PalatineForms.Normal.Y, sx, floor - 1, sz, LINE - 0.5, LINE + 0.5, 1, GREEN, PlanBox.INLAY);
        // The cushions, the first facing the pier across the socket
        double toward = Math.atan2(z - sz, x - sx);
        for (int n = 0; n < CUSHIONS; n++)
        {
            double angle = toward + Math.PI + n * 2 * Math.PI / CUSHIONS;
            int cx = (int) Math.round(sx + Math.cos(angle) * KNEEL);
            int cz = (int) Math.round(sz + Math.sin(angle) * KNEEL);
            solid.add(PlanBox.of(cx, floor, cz, cx, floor, cz, METAL, PlanBox.SET));
        }
    }
}
