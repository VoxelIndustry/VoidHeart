package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.voxelindustry.voidheart.common.content.armillary.VoidBubble;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;

import java.util.ArrayList;
import java.util.List;

/**
 * The same slab and torn hole as the knowledge repository, seen from the side: the world the player stands in closes the hole at the top, the dark below it deepens band by band,
 * and the strata of the Daedalus closes it at the bottom. Once the Shores' mosaic has been read, the strata has an underside, and under it, past a band of black, lies their coast.
 */
final class ArmillaryChartBackground
{
    private static final int SKY_COLOR        = 0xFF0A0710;
    private static final int GRASS_TOP_COLOR  = 0xFF566B45;
    private static final int GRASS_COLOR      = 0xFF3C4D33;
    private static final int DIRT_COLOR       = 0xFF3B2E28;
    private static final int DIRT_SHADE_COLOR = 0xFF2B2120;
    private static final int STONE_COLOR      = 0xFF26212C;
    private static final int STONE_SHADE      = 0xFF1D1823;

    private static final int   GRASS_RISE    = 3;
    private static final int   GRASS_HEIGHT  = 5;
    private static final int   GRASS_STEP    = 8;
    private static final int   DIRT_HEIGHT   = 6;
    private static final int   STONE_HEIGHT  = 4;
    private static final int   SURFACE_ROWS  = GRASS_RISE + GRASS_HEIGHT + DIRT_HEIGHT + STONE_HEIGHT;
    private static final int   TORN_DEPTH    = 5;
    private static final float TORN_SCALE    = 0.09F;
    private static final float TOP_SHADOW    = 16;
    private static final float WALL_SHADOW   = 0.85F;

    private static final float DARKEST_BAND  = 0.82F;
    private static final float BAND_DITHER   = 0.14F;
    private static final int   TICK_LENGTH   = 5;

    // The strata: the slab itself closing the hole at the bottom, with the Daedalus cut into it. Sizes in units of the chart's pixel scale
    private static final int   LIP_TEAR       = 6;
    private static final float LIP_SCALE      = 0.11F;
    private static final float LIP_FINE_SCALE = 0.37F;
    private static final int   PITCH_UNITS    = 30;
    private static final float FISSURE_HALF   = 3.2F;
    private static final float FISSURE_NARROW = 0.75F;
    private static final float FISSURE_WANDER = 1.8F;
    private static final int   SOLID_UNITS    = 4;
    private static final int   TIER_UNITS     = 7;
    private static final int   HALL_TOP       = 3;
    private static final int   CELL_UNITS     = 5;
    private static final float HALL_CHANCE    = 0.28F;
    private static final float BRIDGE_CHANCE  = 0.35F;
    private static final int   EDGE_SEARCH    = 3;
    private static final float HOLLOW_DARK    = 0.9F;
    private static final float DEEP_FADE      = 0.7F;
    private static final float SHADOW_ROCK    = 0.1F;
    private static final float SHADOW_LIP     = 0.55F;
    private static final int   SHADOW_REACH   = 10;
    private static final float SHADOW_STRENGTH = 0.7F;

    // Light rising through the gaps between the districts, from the Shores under them
    private static final int   CRACK_RGB       = 0xB3A98F;
    private static final float CRACK_LIGHT     = 0.75F;
    private static final int   CRACK_REACH     = 14;

    // The Shores under the strata, in units of the chart's pixel scale
    private static final int   STRATA_TAIL     = 8;
    private static final int   UNDERSIDE_TEAR  = 5;
    private static final float UNDERSIDE_SCALE = 0.13F;
    private static final int   VOID_BAND       = 14;
    private static final int   COAST_UNITS     = 110;
    private static final int   STRAND_RISE     = 34;
    private static final int   STRAND_THICK    = 3;
    /** How far the ground under the strand gives out toward the sea for each unit it goes down, as a fraction, so the coast hangs over nothing. */
    private static final float UNDERCUT        = 0.6F;
    private static final int   SURF_UNITS      = 16;
    private static final float SURF_SINK       = 0.3F;
    /** One ledge for each throne, joined by climbs whose rise gathers in a few steep columns, so the cliffs read as rock and not as a stair. */
    private static final int   LEDGE_ROOM      = 2;
    private static final int   LEDGE_SPREAD    = 3;
    private static final int   CLIMB_LEAST     = 2;
    private static final float CLIMB_SPREAD    = 1.4F;
    /** How much a climb's rise gathers into its steepest columns: the higher, the more it climbs in sheer pitches. */
    private static final int   CLIMB_GATHER    = 5;
    private static final int   CLIFF_CROWN     = 4;
    /** A jagged ridge behind the cliffs, near their crown by this share of their span, from a little before them, wandering this many units over or under. */
    private static final float RIDGE_SPAN      = 0.5F;
    private static final int   RIDGE_LEAD      = 16;
    private static final int   RIDGE_WANDER    = 3;
    private static final float RIDGE_CRAG      = 0.12F;
    private static final int   THRONES         = 8;
    private static final int   CHAIN_UNITS     = 7;
    /** Which throne is chained, counted down from the highest, so its chain has a cliff face above to run to. */
    private static final int   CHAINED_FROM_TOP = 1;
    /** Units kept clear of the frame's shadow at the chart's edge, where the crown runs on flat. */
    private static final int   CROWN_ROOM      = 10;
    private static final int   CHAIN_SAG       = 2;
    private static final float GROUND_FADE     = 0.35F;
    /** A dim dusk rising off the sea of nothing from the strand's level, in a few dithered steps. */
    private static final int   DUSK_UNITS      = 40;
    private static final int   DUSK_STEPS      = 4;
    private static final float DUSK_STRENGTH   = 0.5F;

    private static final int STRAND_TOP_COLOR   = 0xFFCFC3A4;
    private static final int STRAND_COLOR       = 0xFF9A8F77;
    private static final int STRAND_SHADE_COLOR = 0xFF7C735F;
    private static final int SURF_COLOR         = 0xFFC9C2AE;
    private static final int SURF_SHADE_COLOR   = 0xFF8E8776;
    private static final int DUSK_COLOR         = 0xFF2C1830;
    private static final int GROUND_COLOR       = 0xFF262030;
    private static final int GROUND_GRAIN_COLOR = 0xFF332A3B;
    private static final int RIDGE_TOP_COLOR    = 0xFF33263B;
    private static final int RIDGE_COLOR        = 0xFF1E1526;
    private static final int CLIFF_TOP_COLOR    = 0xFF4D4357;
    private static final int CLIFF_FACE_COLOR   = 0xFF2F2737;
    private static final int CLIFF_COLOR        = 0xFF231C2A;
    private static final int CLIFF_SHADE_COLOR  = 0xFF1A1420;
    private static final int THRONE_COLOR       = 0xFFD9CEB3;
    private static final int THRONE_SHADE_COLOR = 0xFFA79C84;
    private static final int CHAIN_COLOR        = 0xFF8E8794;
    private static final int CHAIN_DARK_COLOR   = 0xFF5E5966;
    /** How dark the band between the strata and the coast is, with nothing in it but what light reaches it. */
    private static final float VOID_DARK        = 1;

    /** A throne seen from the side, facing the sea: its tall back on the east, an arm and a seat reaching west, and legs. Light where its back, arm and seat catch the dusk. */
    private static final String[] THRONE = {
            "...##",
            "....#",
            "....#",
            "....#",
            "....#",
            "#####",
            "#...#",
            "#####",
            "#...#",
            "#...#" };
    private static final int      THRONE_ARM = 5;
    private static final int      THRONE_SEAT = 7;

    /**
     * How the strata shows: a shapeless shadow to whoever has not studied it, and to whoever has, the Daedalus cut into it. Only light ever colours it.
     *
     * @param top where its lip runs, on screen, before it is torn
     */
    record Strata(boolean known, int top)
    {
    }

    /**
     * The Shores under the strata.
     *
     * @param cracks      whether light rises through the gaps between the districts, for whoever has studied the Shores
     * @param shown       whether the coast lies under the strata at all, once their mosaic has been read; the chart then grows taller and scrolls down to it
     * @param bottom      where the strata ends before its underside is torn, the screen's bottom while the coast is not shown
     * @param top         where the coast's band begins, under the black under the strata
     * @param strandY     the strand's surface
     * @param seaX        where the strand meets the sea of nothing, on screen
     * @param cliffX      where the cliffs rise from it
     * @param imageHeight how tall the whole chart is
     */
    record Coast(boolean cracks, boolean shown, int bottom, int top, int strandY, int seaX, int cliffX, int imageHeight)
    {
        static Coast of(boolean cracks, boolean shown, int height, int scale, int seaX, int cliffX)
        {
            int bottom = shown ? height + STRATA_TAIL * scale : height;
            int top = bottom + VOID_BAND * scale;
            int imageHeight = shown ? top + COAST_UNITS * scale : height;
            return new Coast(cracks, shown, bottom, top, imageHeight - STRAND_RISE * scale, seaX, cliffX, imageHeight);
        }
    }

    private ArmillaryChartBackground()
    {
    }

    /**
     * Where the strata's torn lip is at a column of the screen, the same in every bake for one seed.
     */
    static int lipY(int x, int left, int top, int scale, long seed)
    {
        int unitX = Math.floorDiv(x - left, scale);
        return top + lipUnits(unitX, seed) * scale;
    }

    private static int lipUnits(int unitX, long seed)
    {
        float tear = ResearchVoid.smooth(unitX * LIP_SCALE, 13.7F, seed) * 0.7F + ResearchVoid.smooth(unitX * LIP_FINE_SCALE, 29.3F, seed) * 0.3F;
        return Math.round(tear * LIP_TEAR);
    }

    /**
     * Where the strata's torn underside is at a column of the chart, or the screen's bottom while no coast lies under it.
     */
    static int undersideY(int x, int left, Coast coast, int scale, long seed)
    {
        if (!coast.shown())
            return coast.bottom();
        return coast.bottom() - undersideUnits(Math.floorDiv(x - left, scale), seed) * scale;
    }

    private static int undersideUnits(int unitX, long seed)
    {
        return Math.round(ResearchVoid.smooth(unitX * UNDERSIDE_SCALE, 41.7F, seed) * UNDERSIDE_TEAR);
    }

    /**
     * The centre the gap between two districts wanders about as it goes down, in units from the left of the screen.
     */
    private static float fissureCentre(int district, int depth, long seed)
    {
        return district * PITCH_UNITS + (ResearchVoid.smooth(depth * 0.13F, district * 3.1F, seed + 7) - 0.5F) * 2 * FISSURE_WANDER;
    }

    /**
     * The district whose gap lies nearest a place on screen.
     */
    static int nearestDistrict(float x, int left, int scale)
    {
        return Math.round((x - left) / scale / PITCH_UNITS);
    }

    static int pitch(int scale)
    {
        return PITCH_UNITS * scale;
    }

    /**
     * How many units the strata runs under its lip at a district's gap, down to its underside.
     */
    static int fissureDepth(int district, int top, Coast coast, int scale, long seed)
    {
        int unitX = district * PITCH_UNITS;
        int under = coast.shown() ? coast.bottom() - undersideUnits(unitX, seed) * scale : coast.bottom();
        return Math.max(0, (under - top) / scale - lipUnits(unitX, seed));
    }

    /**
     * Where a district's gap leaves the strata at its underside, on screen.
     */
    static float fissureExitX(int district, int left, int top, Coast coast, int scale, long seed)
    {
        return left + gapMiddle(district, fissureDepth(district, top, coast, scale, seed), rows(top, coast, scale), seed) * scale;
    }

    /**
     * Where the strata's lip is at a district's gap, in units under its top.
     */
    static int gapLip(int district, long seed)
    {
        return lipUnits(district * PITCH_UNITS, seed);
    }

    /**
     * How far down the screen the overworld can reach.
     */
    static int surfaceBottom(int scale)
    {
        return (SURFACE_ROWS + TORN_DEPTH) * scale;
    }

    static void bake(Minecraft minecraft, Identifier target, int width, int left, int right, int chartTop, int chartBottom, int scale, List<ResearchVoid.Light> lights, long seed,
                     Strata strata, Coast coast)
    {
        int chartHeight = chartBottom - chartTop;
        int height = coast.imageHeight();
        var image = ResearchVoid.paint(minecraft, width, height, left, right, lights, seed,
                (x, y) -> coast.shown() && y >= coast.bottom() - UNDERSIDE_TEAR * scale ? VOID_DARK : bandDarkness(x, y - chartTop, chartHeight));

        surface(image, width, height, left, right, scale, seed);
        depthTicks(image, left, right, chartTop, chartHeight, scale, seed);
        var stone = ResearchVoid.readStone(minecraft);
        strata(image, stone, width, left, right, scale, seed, strata, coast, lights);
        if (stone != null)
            stone.close();
        strataTick(image, left, right, strata.top(), scale, seed);
        if (coast.shown())
            coast(image, width, left, right, scale, seed, coast);
        ResearchVoid.upload(minecraft, target, image);
    }

    /**
     * Pale light low in each gap between the districts, rising from where it leaves the strata.
     */
    private static List<ResearchVoid.Light> cracks(int width, int left, int top, int scale, long seed, Coast coast)
    {
        var lights = new ArrayList<ResearchVoid.Light>();
        int first = Math.floorDiv(Math.floorDiv(-left, scale), PITCH_UNITS);
        int last = Math.floorDiv(Math.floorDiv(width - left, scale), PITCH_UNITS) + 1;
        for (int district = first; district <= last; district++)
        {
            float x = fissureExitX(district, left, top, coast, scale, seed);
            int y = undersideY(Math.round(x), left, coast, scale, seed);
            lights.add(new ResearchVoid.Light(x, y, CRACK_REACH * scale, CRACK_LIGHT, CRACK_RGB));
        }
        return lights;
    }

    /**
     * The Shores seen from the side, as the strata is: a bone strand running east from a sea of nothing, which it meets in a dithered surf, over ground that gives out
     * under it toward the sea, and cliffs climbing from it to the east, with eight thrones on their ledges looking out to sea, one of them chained, before a hazier ridge.
     * A dim dusk rises off the sea from the strand's level. Whole units of the chart's scale, so nothing is smooth.
     */
    private static void coast(NativeImage image, int width, int left, int right, int scale, long seed, Coast coast)
    {
        int seaUnit = Math.floorDiv(coast.seaX() - left, scale);
        int cliffUnit = Math.floorDiv(coast.cliffX() - left, scale);
        int lastUnit = Math.floorDiv(width - left, scale);
        int strandRow = (coast.strandY() - coast.top()) / scale;
        int rows = (coast.imageHeight() - coast.top()) / scale;
        // Laid out over what shows inside the chart's frame, and held at the crown under it
        var cliffs = cliffs(cliffUnit, Math.floorDiv(right - left, scale) - CROWN_ROOM, strandRow, seed);
        var land = new int[lastUnit - seaUnit + SURF_UNITS + 2][rows];

        for (int unitX = seaUnit; unitX <= lastUnit; unitX++)
        {
            int at = unitX - seaUnit + SURF_UNITS;
            int column = unitX - cliffUnit;
            int last = cliffs.tops().length - 1;
            boolean cliff = column >= 0;
            int top = cliff ? cliffs.tops()[Math.min(column, last)] : strandRow;
            int westTop = column > 0 ? cliffs.tops()[Math.min(column - 1, last)] : strandRow;
            for (int row = top; row < rows; row++)
            {
                float grain = ResearchVoid.hash(unitX, row, seed + 61);
                int color;
                if (row > strandRow + STRAND_THICK)
                    color = grain < 0.22F ? GROUND_GRAIN_COLOR : GROUND_COLOR;
                else if (!cliff)
                    color = row == top ? STRAND_TOP_COLOR : grain < 0.3F ? STRAND_SHADE_COLOR : STRAND_COLOR;
                else if (row == top && (column <= last && cliffs.ledge()[column] || westTop - top <= 1))
                    color = CLIFF_TOP_COLOR;
                else if (row < westTop)
                    color = CLIFF_FACE_COLOR;
                else
                    color = grain < 0.35F ? CLIFF_SHADE_COLOR : CLIFF_COLOR;
                land[at][row] = color;
            }
        }

        ridge(land, cliffUnit, lastUnit, seaUnit, strandRow, seed);

        // The ground gives out under where the strand ends, more the deeper it goes, so the coast hangs over nothing as the strata does
        for (int row = strandRow + 1; row < rows; row++)
        {
            int bite = Math.round((row - strandRow - 1) * UNDERCUT) + (int) (ResearchVoid.hash(row / 2, 5, seed + 63) * 3);
            for (int unitX = seaUnit; unitX < seaUnit + bite && unitX <= lastUnit; unitX++)
                land[unitX - seaUnit + SURF_UNITS][row] = 0;
        }

        // The surf: the strand's edge breaking up into the sea a dither at a time, thinner a row down
        for (int unitX = seaUnit - SURF_UNITS; unitX < seaUnit; unitX++)
        {
            float out = (seaUnit - unitX) / (float) SURF_UNITS;
            for (int row = strandRow; row <= strandRow + 1 && row < rows; row++)
            {
                if (ResearchVoid.BAYER[Math.floorMod(row, 4)][Math.floorMod(unitX, 4)] >= out + (row - strandRow) * SURF_SINK)
                    land[unitX - seaUnit + SURF_UNITS][row] = row == strandRow ? SURF_COLOR : SURF_SHADE_COLOR;
            }
        }

        thrones(land, cliffs, cliffUnit, seaUnit, rows);

        for (int x = 0; x < width; x++)
        {
            int unitX = Math.floorDiv(x - left, scale);
            int at = unitX - seaUnit + SURF_UNITS;
            for (int y = coast.top(); y < coast.imageHeight(); y++)
            {
                int edgeLeft = ResearchVoid.edgeLeft(y, left, seed);
                int edgeRight = ResearchVoid.edgeRight(y, right, seed);
                int row = (y - coast.top()) / scale;
                if (x < edgeLeft || x >= edgeRight || row >= rows)
                    continue;

                float wall = Math.min(x - edgeLeft, edgeRight - 1 - x);
                int color;
                if (at < 0 || at >= land.length || land[at][row] == 0)
                {
                    // Nothing here but the dusk over the sea, which only reaches up from the strand's level
                    float dusk = dusk(unitX, row, strandRow);
                    if (dusk <= 0)
                        continue;
                    color = ARGB.srgbLerp(dusk, image.getPixel(x, y), DUSK_COLOR);
                }
                else
                {
                    color = land[at][row];
                    float deep = Math.clamp((row - strandRow) / (float) Math.max(1, rows - strandRow), 0, 1) * GROUND_FADE;
                    if (deep > 0)
                        color = ARGB.srgbLerp(deep, color, ResearchVoid.DEEP_COLOR);
                }
                if (wall < ResearchVoid.INNER_SHADOW)
                    color = ARGB.srgbLerp((1 - wall / ResearchVoid.INNER_SHADOW) * WALL_SHADOW, color, ResearchVoid.DEEP_COLOR);
                image.setPixel(x, y, color);
            }
        }
    }

    /**
     * How much of the dusk lies on one unit of the dark, in a few steps broken up by a dither, strongest at the strand's level and gone a little over it.
     */
    private static float dusk(int unitX, int row, int strandRow)
    {
        int over = strandRow - row;
        if (over < -1 || over >= DUSK_UNITS)
            return 0;
        float level = (1 - Math.max(0, over) / (float) DUSK_UNITS) * DUSK_STEPS;
        int step = (int) level;
        if (ResearchVoid.BAYER[Math.floorMod(row, 4)][Math.floorMod(unitX, 4)] < level - step)
            step++;
        return step * DUSK_STRENGTH / DUSK_STEPS;
    }

    /**
     * The cliffs, as the top row of each of their columns from where they leave the strand to the chart's edge.
     *
     * @param ledge   whether a column lies on one of the flat ledges
     * @param thrones the first column of each throne, one to a ledge
     * @param chained which throne is chained, its ledge running on east for its chain to reach the cliff
     */
    private record Cliffs(int[] tops, boolean[] ledge, int[] thrones, int chained)
    {
    }

    /**
     * A climb off the strand, then a ledge for each throne and a climb after it, the last to the crown. Each climb's rise gathers in a few of its columns, so it climbs
     * in steep, uneven pitches.
     */
    private static Cliffs cliffs(int cliffUnit, int lastUnit, int strandRow, long seed)
    {
        int span = Math.max(1, lastUnit - cliffUnit + 1);
        int wide = THRONE[0].length();
        int ledges = THRONES;
        var ledgeWidths = new int[ledges];
        int ledgeSum;
        int chained;
        // As many ledges as leave the climbs room, on a narrow chart fewer thrones
        while (true)
        {
            ledgeSum = 0;
            chained = Math.max(0, ledges - 1 - CHAINED_FROM_TOP);
            for (int index = 0; index < ledges; index++)
            {
                ledgeWidths[index] = wide + LEDGE_ROOM + (int) (ResearchVoid.hash(index, 3, seed + 67) * LEDGE_SPREAD) + (index == chained ? CHAIN_UNITS : 0);
                ledgeSum += ledgeWidths[index];
            }
            if (ledges <= 1 || span - ledgeSum >= (ledges + 1) * CLIMB_LEAST)
                break;
            ledges--;
        }

        var climbWeights = new float[ledges + 1];
        var riseWeights = new float[ledges + 1];
        float climbSum = 0;
        float riseSum = 0;
        for (int index = 0; index <= ledges; index++)
        {
            climbWeights[index] = 1 + ResearchVoid.hash(index, 5, seed + 75) * CLIMB_SPREAD;
            riseWeights[index] = 0.4F + ResearchVoid.hash(index, 9, seed + 69) * 1.2F;
            climbSum += climbWeights[index];
            riseSum += riseWeights[index];
        }

        var tops = new int[span];
        var ledge = new boolean[span];
        var thrones = new int[ledges];
        int room = Math.max(ledges + 1, span - ledgeSum);
        int climb = Math.max(0, strandRow - CLIFF_CROWN);
        int column = 0;
        int top = strandRow;
        float risen = 0;
        for (int index = 0; index <= ledges; index++)
        {
            int climbWidth = index == ledges ? span - column : Math.max(1, Math.round(climbWeights[index] / climbSum * room));
            risen += riseWeights[index];
            int target = strandRow - Math.round(risen / riseSum * climb);
            column = climbUp(tops, column, climbWidth, top, Math.min(top - 1, target), index, seed);
            top = Math.min(top - 1, target);
            if (index == ledges || column >= span)
                break;

            thrones[index] = cliffUnit + column + 1 + (index == chained ? 0 : (int) (ResearchVoid.hash(index, 7, seed + 71) * (ledgeWidths[index] - wide - LEDGE_ROOM)));
            for (int along = 0; along < ledgeWidths[index] && column < span; along++, column++)
            {
                tops[column] = top;
                ledge[column] = true;
            }
        }
        return new Cliffs(tops, ledge, thrones, chained);
    }

    /**
     * Raises the cliff from one height to another over some columns, the rise put mostly in the columns whose weight comes out highest.
     */
    private static int climbUp(int[] tops, int column, int width, int from, int to, int index, long seed)
    {
        var weights = new float[width];
        float sum = 0;
        for (int along = 0; along < width; along++)
        {
            float weight = ResearchVoid.hash(index * 31 + along, 13, seed + 77);
            weights[along] = (float) Math.pow(weight, CLIMB_GATHER) + 0.01F;
            sum += weights[along];
        }
        float gathered = 0;
        for (int along = 0; along < width && column < tops.length; along++, column++)
        {
            gathered += weights[along];
            tops[column] = from - Math.round(gathered / sum * (from - to));
        }
        return column;
    }

    /**
     * A hazier ridge behind the cliffs, only showing where it stands over them and over the strand: it climbs from a little before them to near their crown,
     * wandering a unit up or down from one column to the next, with a crag now and then.
     */
    private static void ridge(int[][] land, int cliffUnit, int lastUnit, int seaUnit, int strandRow, long seed)
    {
        float span = Math.max(1, (lastUnit - cliffUnit) * RIDGE_SPAN + RIDGE_LEAD);
        int wander = 0;
        for (int unitX = cliffUnit - RIDGE_LEAD; unitX <= lastUnit; unitX++)
        {
            float step = ResearchVoid.hash(unitX, 15, seed + 79);
            wander = Math.clamp(wander + (step < 0.3F ? -1 : step > 0.7F ? 1 : 0), -RIDGE_WANDER, RIDGE_WANDER);
            int at = unitX - seaUnit + SURF_UNITS;
            if (at < 0 || at >= land.length)
                continue;
            float rise = Math.clamp((unitX - cliffUnit + RIDGE_LEAD) / span, 0, 1);
            int top = strandRow - Math.round(rise * (strandRow - CLIFF_CROWN - RIDGE_WANDER)) + wander;
            if (ResearchVoid.hash(unitX, 17, seed + 81) < RIDGE_CRAG)
                top -= 2;
            for (int row = Math.max(0, top); row < strandRow; row++)
            {
                if (land[at][row] == 0)
                    land[at][row] = row == top ? RIDGE_TOP_COLOR : RIDGE_COLOR;
            }
        }
    }

    /**
     * A throne on each ledge, set back from its drop, looking out to sea. One has its chain sag from its arm to the cliff face east of it.
     */
    private static void thrones(int[][] land, Cliffs cliffs, int cliffUnit, int seaUnit, int rows)
    {
        int wide = THRONE[0].length();
        int count = cliffs.thrones().length;
        for (int index = 0; index < count; index++)
        {
            int column = cliffs.thrones()[index] - cliffUnit;
            if (column >= 0 && column < cliffs.tops().length)
                drawThrone(land, cliffs.thrones()[index] - seaUnit + SURF_UNITS, cliffs.tops()[column], rows);
        }
        if (cliffs.chained() >= count)
            return;

        int column = cliffs.thrones()[cliffs.chained()] - cliffUnit;
        if (column < 0 || column >= cliffs.tops().length)
            return;
        int base = cliffs.tops()[column];
        int armRow = base - THRONE.length + THRONE_ARM;
        int from = cliffs.thrones()[cliffs.chained()] + wide - seaUnit + SURF_UNITS;
        // Out to where the cliff rises past the arm, the ridge behind it no bar
        int links = 0;
        int last = cliffs.tops().length - 1;
        while (links < CHAIN_UNITS * 2 && from + links < land.length && cliffs.tops()[Math.min(column + wide + links, last)] > armRow)
            links++;
        for (int link = 0; link < links; link++)
        {
            int sag = Math.round(CHAIN_SAG * 4F * link * (links - 1 - link) / Math.max(1, (links - 1) * (links - 1)));
            int row = Math.min(base - 1, armRow + sag);
            if (row >= 0 && row < rows)
                land[from + link][row] = link % 2 == 0 ? CHAIN_COLOR : CHAIN_DARK_COLOR;
        }
        if (from + links < land.length && armRow >= 0)
            land[from + links][armRow] = CHAIN_DARK_COLOR;
    }

    private static void drawThrone(int[][] land, int at, int base, int rows)
    {
        int wide = THRONE[0].length();
        for (int row = 0; row < THRONE.length; row++)
        {
            int y = base - THRONE.length + row;
            for (int column = 0; column < wide; column++)
            {
                if (THRONE[row].charAt(column) != '#' || at + column < 0 || at + column >= land.length || y < 0 || y >= rows)
                    continue;
                boolean lit = row == THRONE_ARM || row == THRONE_SEAT || column == wide - 1;
                land[at + column][y] = lit ? THRONE_COLOR : THRONE_SHADE_COLOR;
            }
        }
    }

    private enum Cut
    {
        ROCK,
        HOLLOW,
        /** Hollow in a gap between two districts, the only place light from under the strata reaches. */
        GAP,
        BRIDGE
    }

    /**
     * The same voidstone as the slab's walls, with the same lip where it meets the dark. Studied, it opens on the Daedalus: chasms as fissures narrowing downward with bridges
     * hanging across, and corridors hollowed out tier under tier, where any light that reaches them shows. Steady from one bake to the next, so only the light ever changes.
     */
    private static void strata(NativeImage image, NativeImage stone, int width, int left, int right, int scale, long seed, Strata strata, Coast coast, List<ResearchVoid.Light> lights)
    {
        int height = coast.bottom();
        int firstUnit = Math.floorDiv(-left, scale);
        int columns = Math.floorDiv(width - left, scale) - firstUnit + 1;
        int rows = Math.max(1, (height - strata.top()) / scale + 1);

        var cuts = new Cut[columns][rows];
        var lips = new int[columns];
        for (int column = 0; column < columns; column++)
        {
            int unitX = firstUnit + column;
            lips[column] = lipUnits(unitX, seed);
            for (int row = 0; row < rows; row++)
            {
                if (row < lips[column])
                    continue;
                // Unstudied, the strata is a shadow, but for the gaps light shows through to whoever has studied the Shores
                if (strata.known())
                    cuts[column][row] = cutAt(unitX, row - lips[column], rows, seed);
                else
                    cuts[column][row] = coast.cracks() && inFissure(unitX, row - lips[column], rows, seed) ? Cut.GAP : Cut.ROCK;
            }
        }

        var gapLights = lights;
        if (coast.cracks())
        {
            gapLights = new ArrayList<>(lights);
            gapLights.addAll(cracks(width, left, strata.top(), scale, seed, coast));
        }

        for (int x = 0; x < width; x++)
        {
            int column = Math.floorDiv(x - left, scale) - firstUnit;
            int lipY = strata.top() + lips[column] * scale;
            int underside = undersideY(x, left, coast, scale, seed);
            for (int y = Math.max(0, lipY - SHADOW_REACH * scale); y < underside; y++)
            {
                int edgeLeft = ResearchVoid.edgeLeft(y, left, seed);
                int edgeRight = ResearchVoid.edgeRight(y, right, seed);
                if (x < edgeLeft || x >= edgeRight)
                    continue;

                if (y < lipY)
                {
                    // A dark rising a little above it, as there is under the overworld
                    float shade = (1 - (lipY - y) / (float) (SHADOW_REACH * scale)) * SHADOW_STRENGTH;
                    if (ResearchVoid.BAYER[y & 3][x & 3] < shade)
                        image.setPixel(x, y, ARGB.srgbLerp(shade, image.getPixel(x, y), ResearchVoid.DEEP_COLOR));
                    continue;
                }

                int row = Math.min(rows - 1, (y - strata.top()) / scale);
                float wall = Math.min(x - edgeLeft, edgeRight - 1 - x);
                float deep = Math.clamp((y - strata.top()) / (float) Math.max(1, height - strata.top()) * DEEP_FADE, 0, 1);
                int color = switch (cuts[column][row])
                {
                    case HOLLOW -> ResearchVoid.voidAt(x, y, wall, HOLLOW_DARK, lights, seed);
                    case GAP -> ResearchVoid.voidAt(x, y, wall, HOLLOW_DARK, gapLights, seed);
                    case BRIDGE -> ResearchVoid.LIP_COLOR;
                    case null, default -> rockAt(stone, cuts, column, row, x, y, (y - strata.top()) % scale == 0, scale, strata.known(), coast.shown() && y >= underside - scale, seed);
                };
                if (!isHollow(cuts[column][row]))
                {
                    color = ARGB.srgbLerp(deep, color, ResearchVoid.DEEP_COLOR);
                    if (wall < ResearchVoid.INNER_SHADOW)
                        color = ARGB.srgbLerp((1 - wall / ResearchVoid.INNER_SHADOW) * WALL_SHADOW, color, ResearchVoid.DEEP_COLOR);
                }
                image.setPixel(x, y, color);
            }
        }
    }

    /**
     * Rock lit from above where the dark opens over it, shaded where it opens beside or under it, and in the shadow nothing but a darker dark.
     */
    private static int rockAt(NativeImage stone, Cut[][] cuts, int column, int row, int x, int y, boolean firstRow, int scale, boolean known, boolean underside, long seed)
    {
        // Its underside, over the black: the same dark rim as any of the slab's edges
        if (underside)
            return ResearchVoid.LIP_SHADE_COLOR;
        if (!known)
        {
            // Only its torn edge catches any light, dimly
            if (isOpen(cuts, column, row - 1))
                return firstRow ? ARGB.srgbLerp(SHADOW_LIP, ResearchVoid.DEEP_COLOR, ResearchVoid.LIP_COLOR) : ResearchVoid.LIP_SHADE_COLOR;
            int rock = ResearchVoid.stoneAt(stone, x, y, (int) ResearchVoid.INNER_SHADOW, seed);
            return ARGB.srgbLerp(SHADOW_ROCK, ResearchVoid.DEEP_COLOR, rock);
        }

        if (isOpen(cuts, column, row - 1))
            return ResearchVoid.stoneAt(stone, x, y, firstRow ? 1 : 2, seed);

        int distance = EDGE_SEARCH + 1;
        for (int dy = -EDGE_SEARCH; dy <= EDGE_SEARCH; dy++)
        {
            for (int dx = -EDGE_SEARCH; dx <= EDGE_SEARCH; dx++)
            {
                if (isOpen(cuts, column + dx, row + dy))
                    distance = Math.min(distance, Math.max(Math.abs(dx), Math.abs(dy)));
            }
        }
        return ResearchVoid.stoneAt(stone, x, y, distance == 1 ? 2 : distance * scale + 1, seed);
    }

    private static boolean isOpen(Cut[][] cuts, int column, int row)
    {
        if (column < 0 || column >= cuts.length || row < 0)
            return row < 0;
        if (row >= cuts[column].length)
            return false;
        return cuts[column][row] == null || isHollow(cuts[column][row]);
    }

    private static boolean isHollow(Cut cut)
    {
        return cut == Cut.HOLLOW || cut == Cut.GAP;
    }

    /**
     * What one unit of the strata is, counted from its own lip.
     */
    private static Cut cutAt(int unitX, int depth, int rows, long seed)
    {
        int district = Math.floorDiv(unitX, PITCH_UNITS);
        if (inFissure(unitX, depth, rows, seed))
        {
            int tier = depth / TIER_UNITS;
            boolean bridged = depth > SOLID_UNITS && depth % TIER_UNITS == HALL_TOP + 2 && ResearchVoid.hash(district, tier, seed + 23) < BRIDGE_CHANCE;
            return bridged ? Cut.BRIDGE : Cut.GAP;
        }

        if (depth < SOLID_UNITS)
            return Cut.ROCK;

        int tier = (depth - SOLID_UNITS) / TIER_UNITS;
        int inTier = (depth - SOLID_UNITS) % TIER_UNITS;
        if (inTier < HALL_TOP)
            return Cut.ROCK;

        int within = Math.floorMod(unitX, PITCH_UNITS);
        int cell = within / CELL_UNITS;
        if (within % CELL_UNITS == 0)
            return ResearchVoid.hash(district * 41 + cell, tier, seed + 11) < 0.5F ? Cut.ROCK : Cut.HOLLOW;
        return ResearchVoid.hash(district * 17 + cell, tier, seed + 5) < HALL_CHANCE ? Cut.HOLLOW : Cut.ROCK;
    }

    /**
     * Whether one unit of the strata lies in the gap between two districts, the nearest one to it.
     */
    private static boolean inFissure(int unitX, int depth, int rows, long seed)
    {
        int district = Math.floorDiv(unitX, PITCH_UNITS);
        float sink = depth / (float) rows;
        float half = FISSURE_HALF * (1 - sink * FISSURE_NARROW) + (ResearchVoid.hash(depth, district, seed + 3) - 0.5F) * 0.8F;
        return Math.abs(unitX - fissureCentre(district, depth, seed)) < half;
    }

    /**
     * The middle of what is open of a district's gap at a depth, in units: only the side of its centre that lies in the district is cut, so where the gap wanders
     * west of the district's edge it pinches, and the middle hugs that edge.
     */
    static float gapMiddle(int district, int depth, int rows, long seed)
    {
        float centre = fissureCentre(district, depth, seed);
        float half = FISSURE_HALF * (1 - depth / (float) rows * FISSURE_NARROW);
        float west = Math.max(district * PITCH_UNITS, (float) Math.ceil(centre - half));
        float east = Math.max(west + 1, centre + half);
        return (west + east) / 2;
    }

    /**
     * How many rows of units the strata's cuts are worked out over, from its top to its bottom.
     */
    static int rows(int top, Coast coast, int scale)
    {
        return Math.max(1, (coast.bottom() - top) / scale + 1);
    }

    /**
     * A long notch in the lip of the hole where the depths end and the strata begins, longer than those between the depths.
     */
    private static void strataTick(NativeImage image, int left, int right, int top, int scale, long seed)
    {
        for (int row = top; row < top + scale; row++)
        {
            int edgeLeft = ResearchVoid.edgeLeft(row, left, seed);
            int edgeRight = ResearchVoid.edgeRight(row, right, seed);
            for (int along = 0; along < TICK_LENGTH * 2 * scale; along++)
            {
                int color = along < scale ? ResearchVoid.LIP_BRIGHT : ResearchVoid.LIP_COLOR;
                image.setPixel(edgeLeft + along, row, color);
                image.setPixel(edgeRight - 1 - along, row, color);
            }
        }
    }

    /**
     * Steps rather than a gradient, so that depth reads as strata. The step between two bands breaks up in a dither, like the edges of the light.
     */
    private static float bandDarkness(int x, int y, int chartHeight)
    {
        if (y <= 0)
            return 0;

        float bands = (float) y / (chartHeight * VoidBubble.DEPTHS_SHARE) * DungeonAddress.MAX_DIFFICULTY;
        int band = Math.min((int) bands, DungeonAddress.MAX_DIFFICULTY - 1);
        float within = bands - band;
        if (within > 1 - BAND_DITHER && ResearchVoid.BAYER[y & 3][x & 3] < (within - 1 + BAND_DITHER) / BAND_DITHER)
            band = Math.min(band + 1, DungeonAddress.MAX_DIFFICULTY - 1);
        return band * DARKEST_BAND / (DungeonAddress.MAX_DIFFICULTY - 1);
    }

    private static void surface(NativeImage image, int width, int height, int left, int right, int scale, long seed)
    {
        for (int x = 0; x < width; x++)
        {
            int block = x / scale;
            int bottom = (SURFACE_ROWS + Math.round(ResearchVoid.smooth(block * TORN_SCALE, 5.3F, seed) * TORN_DEPTH)) * scale;
            int rise = (int) (ResearchVoid.hash(block / GRASS_STEP, 7, seed) * (GRASS_RISE + 1));

            for (int y = 0; y < Math.min(height, bottom + (int) TOP_SHADOW); y++)
            {
                int edgeLeft = ResearchVoid.edgeLeft(y, left, seed);
                int edgeRight = ResearchVoid.edgeRight(y, right, seed);
                if (x < edgeLeft || x >= edgeRight)
                    continue;

                if (y >= bottom)
                {
                    float shadow = (1 - (y - bottom) / TOP_SHADOW) * WALL_SHADOW;
                    image.setPixel(x, y, ARGB.srgbLerp(shadow, image.getPixel(x, y), ResearchVoid.DEEP_COLOR));
                    continue;
                }

                int color = terrain(block, y / scale, (bottom - y - 1) / scale, rise, seed);
                float wall = Math.min(x - edgeLeft, edgeRight - 1 - x);
                if (wall < ResearchVoid.INNER_SHADOW)
                    color = ARGB.srgbLerp((1 - wall / ResearchVoid.INNER_SHADOW) * WALL_SHADOW, color, ResearchVoid.DEEP_COLOR);
                image.setPixel(x, y, color);
            }
        }
    }

    private static int terrain(int block, int row, int fromTear, int rise, long seed)
    {
        float grain = ResearchVoid.hash(block, row, seed);
        if (fromTear == 0)
            return grain > 0.72F ? ResearchVoid.LIP_BRIGHT : ResearchVoid.LIP_COLOR;
        if (fromTear == 1)
            return ResearchVoid.LIP_SHADE_COLOR;

        int turf = GRASS_RISE - rise;
        if (row < turf)
            return SKY_COLOR;
        if (row == turf)
            return GRASS_TOP_COLOR;
        if (row < GRASS_RISE + GRASS_HEIGHT - 2)
            return GRASS_COLOR;
        if (row < GRASS_RISE + GRASS_HEIGHT + DIRT_HEIGHT)
            return grain < 0.25F ? DIRT_SHADE_COLOR : DIRT_COLOR;
        return grain < 0.5F ? STONE_COLOR : STONE_SHADE;
    }

    /**
     * Notches in the lip of the hole where one depth meets the next.
     */
    private static void depthTicks(NativeImage image, int left, int right, int chartTop, int chartHeight, int scale, long seed)
    {
        for (int band = 1; band < DungeonAddress.MAX_DIFFICULTY; band++)
        {
            int y = chartTop + Math.round(VoidBubble.bandY(band) * chartHeight);
            for (int row = y; row < y + scale; row++)
            {
                int edgeLeft = ResearchVoid.edgeLeft(row, left, seed);
                int edgeRight = ResearchVoid.edgeRight(row, right, seed);
                for (int along = 0; along < TICK_LENGTH * scale; along++)
                {
                    int color = along < scale ? ResearchVoid.LIP_BRIGHT : ResearchVoid.LIP_COLOR;
                    image.setPixel(edgeLeft + along, row, color);
                    image.setPixel(edgeRight - 1 - along, row, color);
                }
            }
        }
    }
}
