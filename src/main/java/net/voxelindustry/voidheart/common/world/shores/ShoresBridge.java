package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The span over a ravine, at the inland of the ridges' passes: a deck of pale flagstone three wide between low parapets, level with the lower rim, carried rim to rim on two or three
 * round arches whose piers stand down in the ravine on stepped footings, with a short track levelled onto it at either end. Nobody keeps it; its piers
 * and parapets are cover from the throne's light. It keeps clear of every other work, shifting along the ravine where one is near, and is laid only
 * where it finds room. Pure.
 * <p>
 * Inland {@code i} is minus z, as everywhere on the coast.
 */
public final class ShoresBridge implements ShoresStructure
{
    /** The walk's half-width, and the half-width with its parapets. */
    public static final int WALK_HALF = 1;
    public static final int WIDE_HALF = 2;
    /** How high the parapets stand over the walk, and the newels at either end. */
    public static final int PARAPET = 1;
    public static final int NEWEL   = 2;
    /** How far out from the border its rims' heights are read, and the furthest out its ends are looked for. */
    static final int        RIM   = 26;
    static final int        REACH = 40;
    /** How far its tracks run off either end, levelled onto the deck in steps of a block. */
    public static final int APPROACH = 10;
    /** A pier's thickness along the span, and how many steps its footing climbs to it. */
    public static final int PIER    = 3;
    public static final int FOOTING = 2;
    /** How thick the deck is over an arch's crown, and the most an arch rises. */
    static final int        CROWN     = 2;
    static final int        RISE_MOST = 8;
    /** The narrowest an arch opens, so three are only thrown over a wide enough ravine. */
    static final int        OPENING_LEAST = 7;
    /** How much deeper than its deck the land must lie under its middle for it to span anything. */
    public static final int SPANS = 5;
    static final int        CLEAR = 3;
    /** How far along the ravine it may shift from the passes' inland to keep clear, nearest first; a ravine has no pass to keep to. */
    static final int[]      SHIFTS = { 0, -4, 4, -8, 8, -12, 12, -16, 16, -20, 20, -24, 24, -28, 28 };
    private static final long SALT = 0xB21D_6E5L;

    private final int       border;
    private final int       pass;
    private final int       deck;
    private final int       west;
    private final int       east;
    /** The lowest block the deck is built down to at each x from {@link #west} to {@link #east}, its arches' soffits, or the land at its piers. */
    private final int[]     bottom;
    /** Each pier's westmost x. */
    private final List<Integer> piers = new ArrayList<>();
    /** Each arch's crown x. */
    private final List<Integer> crowns = new ArrayList<>();
    /** The lowest land under each pier's footing, by pier. */
    private final List<Integer> footings = new ArrayList<>();
    /** How far over the deck each approach's track stands, west then east, by row across the deck's width and by blocks out from its end. */
    private final int[][][] approaches = new int[2][WIDE_HALF * 2 + 1][];

    private ShoresBridge(ShoresPlan plan, int border, int pass, int deck, int west, int east, int arches)
    {
        this.border = border;
        this.pass = pass;
        this.deck = deck;
        this.west = west;
        this.east = east;
        bottom = new int[east - west + 1];
        // Abutments at both ends; the openings between share what the piers leave
        int inner = east - west - 1;
        int open = inner - (arches - 1) * PIER;
        int x = west + 1;
        for (int arch = 0; arch < arches; arch++)
        {
            int width = open / arches + (arch < open % arches ? 1 : 0);
            double half = width / 2.0;
            double middle = x + half;
            int rise = (int) Math.min(RISE_MOST, Math.floor(half));
            int crown = deck - CROWN + 1;
            for (int at = x; at < x + width; at++)
            {
                double d = (at + 0.5 - middle) / half;
                bottom[at - west] = (int) Math.round(crown - rise + rise * Math.sqrt(Math.max(0, 1 - d * d)));
            }
            crowns.add(x + (width - 1) / 2);
            x += width;
            if (arch < arches - 1)
            {
                piers.add(x);
                int lowest = Integer.MAX_VALUE;
                for (int px = x - FOOTING; px < x + PIER + FOOTING; px++)
                {
                    for (int i = pass - WIDE_HALF - FOOTING; i <= pass + WIDE_HALF + FOOTING; i++)
                        lowest = Math.min(lowest, land(plan, px, i));
                }
                footings.add(lowest);
                for (int px = x; px < x + PIER; px++)
                    bottom[px - west] = lowest + 1;
                x += PIER;
            }
        }
        bottom[0] = Integer.MIN_VALUE;
        bottom[east - west] = Integer.MIN_VALUE;
        for (int row = 0; row <= WIDE_HALF * 2; row++)
        {
            approaches[0][row] = approach(plan, west, -1, pass - WIDE_HALF + row, deck);
            approaches[1][row] = approach(plan, east, 1, pass - WIDE_HALF + row, deck);
        }
    }

    /**
     * An approach's track at one inland, by blocks out from the deck's end: it follows the land in steps of a block and meets it at its far end, as far as
     * it can climb or fall to it from the deck.
     */
    private static int[] approach(ShoresPlan plan, int end, int step, int inland, int deck)
    {
        var rise = new int[APPROACH + 1];
        int far = Math.clamp(over(plan, end + step * APPROACH, inland, deck), -APPROACH, APPROACH);
        for (int away = 1; away <= APPROACH; away++)
        {
            int left = APPROACH - away;
            int low = Math.max(rise[away - 1] - 1, far - left), high = Math.min(rise[away - 1] + 1, far + left);
            rise[away] = Math.clamp(over(plan, end + step * away, inland, deck), low, high);
        }
        return rise;
    }

    /** How far the land stands over the deck at a column, the void lying as deep as an approach can fall. */
    private static int over(ShoresPlan plan, int x, int inland, int deck)
    {
        int land = land(plan, x, inland);
        return land == ShoresTerrain.NONE ? -APPROACH : land - deck;
    }

    /**
     * Lays the span over a ravine border, or null where it finds no room.
     *
     * @param border the dominion east of the border, 1 to 7
     */
    static @Nullable ShoresBridge lay(ShoresClear clear, int border)
    {
        var plan = clear.plan();
        var random = new SplittableRandom(plan.seed() ^ SALT ^ border * 0x9E37_79B9_7F4A_7C15L);
        int line = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
        for (int shift : SHIFTS)
        {
            int pass = Math.round(ShoresTerrain.PASS_AT) + shift;
            // Level with the lower rim, so both ends meet the land; the higher one's track cuts down to it
            int deck = (int) Math.floor(Math.min(rim(plan, line - RIM, pass), rim(plan, line + RIM - 1, pass)));
            int west = end(plan, line - 1, -1, pass, deck);
            int east = end(plan, line, 1, pass, deck);
            if (west == Integer.MIN_VALUE || east == Integer.MIN_VALUE)
                continue;
            if (deck - Math.max(land(plan, line - 1, pass), land(plan, line, pass)) < SPANS)
                continue;
            if (!clear.free(west - APPROACH - CLEAR, -(pass - WIDE_HALF - FOOTING - CLEAR), east + APPROACH + CLEAR, -(pass + WIDE_HALF + FOOTING + CLEAR)))
                continue;
            int inner = east - west - 1;
            int arches = inner - 2 * PIER >= 3 * OPENING_LEAST && random.nextBoolean() ? 3 : 2;
            return new ShoresBridge(plan, border, pass, deck, west, east, arches);
        }
        return null;
    }

    /** The land's mean height across the deck's width at an x. */
    private static float rim(ShoresPlan plan, int x, int pass)
    {
        int sum = 0;
        for (int i = pass - WIDE_HALF; i <= pass + WIDE_HALF; i++)
            sum += land(plan, x, i);
        return sum / (float) (WIDE_HALF * 2 + 1);
    }

    /** The first x out from the border, going one way, where the land across the deck's width has climbed to a block under it. */
    private static int end(ShoresPlan plan, int from, int step, int pass, int deck)
    {
        for (int x = from; Math.abs(x - from) < REACH; x += step)
        {
            int lowest = Integer.MAX_VALUE;
            for (int i = pass - WIDE_HALF; i <= pass + WIDE_HALF; i++)
                lowest = Math.min(lowest, land(plan, x, i));
            if (lowest >= deck - 1)
                return x;
        }
        return Integer.MIN_VALUE;
    }

    private static int land(ShoresPlan plan, int x, int inland)
    {
        return ShoresTerrain.top(plan, x, -inland);
    }

    public int border()
    {
        return border;
    }

    /** How far inland the middle of its walk lies. */
    public int pass()
    {
        return pass;
    }

    /** The walk's top block, which feet stand on across it. */
    public int deck()
    {
        return deck;
    }

    /** Its abutments' x, the deck running between them inclusive. */
    public int west()
    {
        return west;
    }

    public int east()
    {
        return east;
    }

    /** Each pier's westmost x. */
    public List<Integer> piers()
    {
        return piers;
    }

    public int arches()
    {
        return piers.size() + 1;
    }

    /** The top block of the approach's track at an x off either end and an inland across the deck's width. */
    public int approachTop(int x, int inland)
    {
        int away = x < west ? west - x : x - east;
        return deck + approaches[x < west ? 0 : 1][inland - pass + WIDE_HALF][away];
    }

    private boolean onApproach(int x, int i)
    {
        return Math.abs(i - pass) <= WIDE_HALF && (x >= west - APPROACH && x < west || x > east && x <= east + APPROACH);
    }

    private boolean onDeck(int x, int i)
    {
        return x >= west && x <= east && Math.abs(i - pass) <= WIDE_HALF;
    }

    /** Which pier's footing a column stands in, and how many steps up it lies, or null. */
    private int @Nullable [] footing(int x, int i)
    {
        for (int index = 0; index < piers.size(); index++)
        {
            int pier = piers.get(index);
            int out = Math.max(x < pier ? pier - x : x - (pier + PIER - 1), Math.abs(i - pass) - WIDE_HALF);
            out = Math.max(out, 0);
            if (out <= FOOTING && !(x >= pier && x < pier + PIER && Math.abs(i - pass) <= WIDE_HALF))
                return new int[] { index, FOOTING - out + 1 };
        }
        return null;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        if (top == ShoresTerrain.NONE)
            return top;
        int i = -z;
        if (onApproach(x, i))
            return approachTop(x, i);
        if (onDeck(x, i))
            return Math.min(top, deck);
        return top;
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        int i = -z;
        if (onApproach(x, i))
            return Math.abs(i - pass) <= WALK_HALF && y == approachTop(x, i) ? ShoresBuild.TRACK : ShoresBuild.EMPTY;
        if (onDeck(x, i))
        {
            boolean walk = Math.abs(i - pass) <= WALK_HALF;
            if (walk && y == deck)
                return ShoresBuild.FLAGSTONE;
            int ground = Math.min(land, deck);
            boolean end = x == west || x == east;
            int top = walk ? deck - 1 : deck + (end ? NEWEL : PARAPET);
            int low = bottom[x - west];
            if (y > ground && y >= low && y <= top)
                // A rune keystone over each arch, on either face
                return !walk && y == low && crowns.contains(x) ? ShoresBuild.RUNE : ShoresBuild.ASHLAR;
        }
        var foot = footing(x, i);
        if (foot != null && y > land && y <= footings.get(foot[0]) + foot[1])
            return ShoresBuild.ASHLAR;
        return ShoresBuild.EMPTY;
    }

    @Override
    public int @Nullable [] builtSpan(int x, int z)
    {
        int i = -z;
        if (onApproach(x, i))
            return Math.abs(i - pass) <= WALK_HALF ? new int[] { deck - APPROACH, deck + APPROACH } : null;
        var foot = footing(x, i);
        if (onDeck(x, i))
        {
            int low = bottom[x - west] == Integer.MIN_VALUE ? deck - 2 : bottom[x - west];
            if (foot != null)
                low = Math.min(low, footings.get(foot[0]) + 1);
            return new int[] { low, deck + NEWEL };
        }
        if (foot != null)
            return new int[] { footings.get(foot[0]) + 1, footings.get(foot[0]) + foot[1] };
        return null;
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }
}
