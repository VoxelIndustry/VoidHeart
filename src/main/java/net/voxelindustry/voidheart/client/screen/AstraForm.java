package net.voxelindustry.voidheart.client.screen;

import net.voxelindustry.voidheart.common.content.research.Constellation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The body each constellation's astra takes, with the path its insights ride round it. What a body tells is the same for all of them: it fills as the next
 * breakthrough is worked. A constellation without a body of its own takes the plain star.
 */
enum AstraForm
{
    /** An eight-pointed star in a round orbit, its points lengthening into rays as it burns. */
    STAR
            {
                @Override
                Shape shape(double turn)
                {
                    return STAR_SHAPE;
                }
            },

    /** Wayfaring's: a whirl as a portal's, turning faster and throwing its arms further out as it burns. */
    WHIRL
            {
                @Override
                Shape shape(double turn)
                {
                    return WHIRL_SHAPES[Math.floorMod((int) Math.floor(turn * WHIRL_FRAMES), WHIRL_FRAMES)];
                }
            },

    /** The Host's: a horned head, filling from its teeth up, ringed by ranks marching a square. Its eyes and horns catch as it burns. */
    HORNED
            {
                @Override
                Shape shape(double turn)
                {
                    return HORNED_SHAPE;
                }

                @Override
                double[] orbit(double turn)
                {
                    // Once round a square from its top left corner
                    double along = (turn - Math.floor(turn)) * 4;
                    int side = (int) along;
                    double run = (along - side) * 2 * SQUARE - SQUARE;
                    return switch (side)
                    {
                        case 0 -> new double[] { run, -SQUARE };
                        case 1 -> new double[] { SQUARE, run };
                        case 2 -> new double[] { -run, SQUARE };
                        default -> new double[] { -SQUARE, -run };
                    };
                }
            },

    /** Ascension's: a star borne up on wings from its floor, filling as it rises, in an orbit seen from the side. A shaft climbs from it as it burns. */
    RISEN
            {
                @Override
                Shape shape(double turn)
                {
                    return RISEN_SHAPE;
                }

                @Override
                double[] orbit(double turn)
                {
                    double angle = turn * Math.PI * 2;
                    return new double[] { Math.cos(angle) * TILTED_WIDE, TILTED_DROP + Math.sin(angle) * TILTED_DEEP };
                }

                @Override
                boolean behind(double turn)
                {
                    return Math.sin(turn * Math.PI * 2) < 0;
                }
            };

    /** How far from its middle a body reaches, past which a whirl's arms are only thrown while it burns. */
    static final int BODY_REACH = 9;

    private static final double ORBIT  = 13;
    private static final int    SQUARE = 13;

    private static final double TILTED_WIDE = 14;
    private static final double TILTED_DEEP = 5;
    private static final double TILTED_DROP = 2;

    // The plain star: long points up, down and across, short ones on the diagonals, around a round body
    private static final int SHORT_POINT = 5;
    private static final int BODY        = 3;

    // The whirl: three arms winding out of a round heart, thinning toward their tips
    private static final int    WHIRL_ARMS   = 3;
    private static final int    WHIRL_FRAMES = 24;
    private static final double WHIRL_HEART  = 2.3;
    private static final double WHIRL_WIND   = 1.7;
    private static final int    WHIRL_THROWN = 15;

    private static final String[] HORNED_ROWS = {
            "#...............#",
            "##.............##",
            "##.............##",
            "###...........###",
            ".###.........###.",
            ".####.#####.####.",
            "..#############..",
            "...###########...",
            "...###########...",
            "...#..#####..#...",
            "...##..###..##...",
            "....#########....",
            "....####.####....",
            ".....#######.....",
            ".....#.#.#.#.....",
            ".....#.#.#.#....." };

    private static final String[] RISEN_ROWS = {
            "........#........",
            "........#........",
            ".......###.......",
            "#......###......#",
            "##....#####....##",
            "###...#####...###",
            "####.#######.####",
            "#################",
            ".###############.",
            ".##.#########.##.",
            "..##.#######.##..",
            "..#.#.#####.#.#..",
            "....#..###..#....",
            ".......###.......",
            "........#........",
            "........#........",
            ".................",
            "....#########...." };

    /** Where the horned head's eyes are, which light as it burns. */
    static final int[][] EYES  = { { -4, 1 }, { -3, 1 }, { -3, 2 }, { -2, 2 }, { 3, 1 }, { 4, 1 }, { 2, 2 }, { 3, 2 } };
    /** The tips of its horns, which flame. */
    static final int[][] HORNS = { { -8, -9 }, { 8, -9 } };
    /** How far over its middle the risen star's tip stands, which its shaft climbs from. */
    static final int     TIP   = 10;

    // Nearest first, so a fill grows outward
    private static final Comparator<int[]> FROM_THE_MIDDLE = Comparator.comparingInt((int[] cell) -> cell[0] * cell[0] + cell[1] * cell[1])
            .thenComparingInt(cell -> cell[1]).thenComparingInt(cell -> cell[0]);

    private static final int[][] MIDDLE = { { 0, 0 } };

    private static final Shape   STAR_SHAPE   = star();
    private static final Shape[] WHIRL_SHAPES = whirl();
    // Both fill from their foot up
    private static final Shape   HORNED_SHAPE = drawn(HORNED_ROWS, -8, new int[][] { { -3, 2 }, { 3, 2 } });
    private static final Shape   RISEN_SHAPE  = drawn(RISEN_ROWS, -TIP, new int[][] { { 0, -3 } });

    /**
     * @param cells   the body's pixels from its middle, in the order it fills
     * @param outline the dark pixels round them
     * @param heart   pixels that glint before anything is worked, so a fresh astra is not a dead hole
     * @param thrown  pixels past the body, nearest first, lit only as far as it burns
     */
    record Shape(int[][] cells, int[][] outline, int[][] heart, int[][] thrown)
    {
    }

    /** The body's pixels, this many turns round. */
    abstract Shape shape(double turn);

    /** Where on its orbit something this many turns round is, from its middle. */
    double[] orbit(double turn)
    {
        double angle = turn * Math.PI * 2;
        return new double[] { Math.cos(angle) * ORBIT, Math.sin(angle) * ORBIT };
    }

    /** Whether something this many turns round its orbit passes behind the body. */
    boolean behind(double turn)
    {
        return false;
    }

    static AstraForm of(Constellation constellation)
    {
        return switch (constellation.id().toString())
        {
            case "voidheart:wayfaring" -> WHIRL;
            case "voidheart:host" -> HORNED;
            case "voidheart:ascension" -> RISEN;
            default -> STAR;
        };
    }

    private static Shape star()
    {
        List<int[]> cells = new ArrayList<>();
        for (int dy = -BODY_REACH; dy <= BODY_REACH; dy++)
        {
            for (int dx = -BODY_REACH; dx <= BODY_REACH; dx++)
            {
                int ax = Math.abs(dx);
                int ay = Math.abs(dy);
                boolean body = ax * ax + ay * ay <= BODY * BODY + 1;
                boolean upright = ax * 3 + ay <= BODY_REACH + 1 && ax <= 1;
                boolean across = ay * 3 + ax <= BODY_REACH + 1 && ay <= 1;
                boolean diagonal = ax == ay && ax <= SHORT_POINT - 1;
                if (body || upright || across || diagonal)
                    cells.add(new int[] { dx, dy });
            }
        }
        cells.sort(FROM_THE_MIDDLE);
        return shape(cells, MIDDLE, List.of());
    }

    /** One arm's worth of the whirl's turn, after which it looks the same again. */
    private static Shape[] whirl()
    {
        var frames = new Shape[WHIRL_FRAMES];
        double between = Math.PI * 2 / WHIRL_ARMS;
        for (int frame = 0; frame < WHIRL_FRAMES; frame++)
        {
            double turned = between * frame / WHIRL_FRAMES;
            List<int[]> cells = new ArrayList<>();
            List<int[]> thrown = new ArrayList<>();
            for (int dy = -WHIRL_THROWN; dy <= WHIRL_THROWN; dy++)
            {
                for (int dx = -WHIRL_THROWN; dx <= WHIRL_THROWN; dx++)
                {
                    double out = Math.sqrt(dx * dx + dy * dy);
                    if (out > WHIRL_THROWN)
                        continue;
                    // How far round from the nearest arm, whose middle winds back the further out it is
                    double round = Math.atan2(dy, dx) - turned + WHIRL_WIND * Math.log(Math.max(1, out));
                    double off = Math.abs(round - Math.rint(round / between) * between) * out;
                    double half = out <= BODY_REACH ? 1.9 - out * 0.1 : 0.7;
                    if (out <= WHIRL_HEART || off <= half)
                        (out <= BODY_REACH + 0.5 ? cells : thrown).add(new int[] { dx, dy });
                }
            }
            cells.sort(FROM_THE_MIDDLE);
            thrown.sort(FROM_THE_MIDDLE);
            frames[frame] = shape(cells, MIDDLE, thrown);
        }
        return frames;
    }

    /** A body drawn as rows of pixels, its middle column on x 0, filling from its last row up and each row from its middle out. */
    private static Shape drawn(String[] rows, int top, int[][] heart)
    {
        List<int[]> cells = new ArrayList<>();
        for (int row = 0; row < rows.length; row++)
            for (int column = 0; column < rows[row].length(); column++)
                if (rows[row].charAt(column) == '#')
                    cells.add(new int[] { column - rows[row].length() / 2, top + row });
        cells.sort(Comparator.comparingInt((int[] cell) -> -cell[1]).thenComparingInt(cell -> Math.abs(cell[0])).thenComparingInt(cell -> cell[0]));
        return shape(cells, heart, List.of());
    }

    private static Shape shape(List<int[]> cells, int[][] heart, List<int[]> thrown)
    {
        Set<Long> body = new HashSet<>();
        for (int[] cell : cells)
            body.add(key(cell[0], cell[1]));
        Set<Long> edged = new HashSet<>();
        List<int[]> outline = new ArrayList<>();
        int[][] beside = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        for (int[] cell : cells)
        {
            for (int[] step : beside)
            {
                int x = cell[0] + step[0];
                int y = cell[1] + step[1];
                if (!body.contains(key(x, y)) && edged.add(key(x, y)))
                    outline.add(new int[] { x, y });
            }
        }
        return new Shape(cells.toArray(int[][]::new), outline.toArray(int[][]::new), heart, thrown.toArray(int[][]::new));
    }

    private static long key(int x, int y)
    {
        return (long) x << 32 | y & 0xFFFFFFFFL;
    }
}
