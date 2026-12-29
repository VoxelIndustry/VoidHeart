package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * The growth a glebe's cells are drawn with, in pixels of their block, shared by their generated models and their outlines. Leaves are thin two-sided
 * sheets tilted at any angle, a long one bent once so it arches; stems, bulbs and what a ripe strain yields are boxes of whole pixels. A pixel of a
 * sprite is always a pixel of the block: every face takes as many texels as it is long.
 * <p>
 * Each habit is drawn in {@link #SHAPES} shapes, each laid out from its own seed whatever the stage, so a cell keeps its shape as it ripens: a blockstate
 * picks the same shape for a spot at every stage. Leaves reach up to {@link #REACH} pixels past their block, so neighbouring cells grow into one mass.
 * <p>
 * A carpet is a groundcover of broad leaves in rosettes over the litter it lies on. A root's soil block is drawn by its model alone; its growth breaks
 * the soil above it: a bulb's shoulder of stacked boxes, clods of soil round it and a fan of strap leaves. A root is a full block, so the game lights a
 * face of its growth lying flat on an axis from the neighbour it faces, which is soil; every part above it is turned off the block's axes, and none
 * faces down, so each is lit from the root's own block instead, which lets light in for it.
 */
public final class GlebeFoliage
{
    /** How many shapes each stage of a habit is drawn in. */
    public static final int SHAPES = 4;

    /** How far a leaf may reach past its block's sides, in pixels. */
    public static final float REACH = 5;

    /** How tall a carpet's growth stands at each stage, its tallest leaf tip, in pixels. */
    public static final float[] CARPET_HEIGHT = { 3, 5, 8 };

    /** How far a root's bulb stands proud of its soil at each stage, in pixels. */
    public static final int[] BULB_HEIGHT = { 1, 4, 6 };

    public static final String LEAVES    = "glebe_leaves";
    /** The leaves standing over a bed's others, the ones their feed is known by, which carry its trim. */
    public static final String CROWN     = "glebe_crown";
    /** A root's and a stalk's leaves, and those of theirs that carry their feed's trim. */
    public static final String BLADES    = "glebe_blades";
    public static final String TUFTS     = "glebe_tuft";
    /** A canopy's and a creeper's, and those of theirs that carry it. */
    public static final String FRONDS    = "glebe_fronds";
    public static final String ROOF      = "glebe_roof";
    /** A thistle's, which carry it on their spines. */
    public static final String SPINES    = "glebe_spined";
    /** What bears the leaves, pale for a strain's plain green: a stalk's cane and node, a vine and an aerial root. */
    public static final String STEMS     = "glebe_stems";
    public static final String BULB      = "glebe_bulb";
    public static final String ORNAMENTS = "glebe_ornaments";
    public static final String SOIL      = "glebe_root_dirt_top_0";

    /** The sheets painted anew for every feed, in its green, its cut of leaf and its trim, and those of them that carry the trim. */
    public static final List<String> PAINTED = List.of(LEAVES, CROWN, BLADES, TUFTS, FRONDS, ROOF, SPINES);
    public static final List<String> TRIMMED = List.of(CROWN, TUFTS, ROOF);

    /** A rectangle of a sheet, in texels, which `glebe_leaves.lua` draws at the same place if it is a leaf, and `glebe_textures.lua` if it isn't. */
    public record Sprite(String sheet, int u, int v, int w, int h)
    {
    }

    // The leaves' sheet, each leaf drawn tip up, its base on its bottom row
    public static final Sprite BROAD  = new Sprite(LEAVES, 0, 0, 9, 10);
    public static final Sprite WIDE   = new Sprite(LEAVES, 9, 0, 7, 10);
    public static final Sprite MEDIUM = new Sprite(LEAVES, 0, 10, 7, 6);
    public static final Sprite SMALL  = new Sprite(LEAVES, 7, 10, 5, 5);
    public static final Sprite SPROUT = new Sprite(LEAVES, 12, 10, 3, 3);
    public static final Sprite GROWN_CROWN = new Sprite(CROWN, 0, 0, 11, 14);
    public static final Sprite YOUNG_CROWN = new Sprite(CROWN, 11, 0, 5, 7);
    // Long strap leaves tip up, a root's or a young stalk's, and a stalk's drooping frond
    public static final Sprite STRAP  = new Sprite(BLADES, 0, 0, 3, 11);
    public static final Sprite RIBBON = new Sprite(BLADES, 3, 0, 2, 10);
    public static final Sprite FROND  = new Sprite(BLADES, 5, 0, 5, 15);
    public static final Sprite FROND_CROWN = new Sprite(TUFTS, 0, 0, 7, 15);
    public static final Sprite STRAP_CROWN = new Sprite(TUFTS, 7, 0, 5, 13);
    // A canopy's broad leaf and its narrow frond, a creeper's hanging leaves
    public static final Sprite MONSTERA = new Sprite(FRONDS, 0, 0, 9, 11);
    public static final Sprite PALM     = new Sprite(FRONDS, 9, 0, 5, 12);
    public static final Sprite HEART    = new Sprite(FRONDS, 0, 11, 7, 5);
    public static final Sprite LEAFLET  = new Sprite(FRONDS, 7, 11, 3, 3);
    public static final Sprite MONSTERA_CROWN = new Sprite(ROOF, 0, 0, 9, 11);
    public static final Sprite HEART_CROWN    = new Sprite(ROOF, 9, 0, 7, 8);
    public static final Sprite YOUNG_HEART    = new Sprite(ROOF, 9, 8, 5, 6);
    // What bears them
    public static final Sprite CANE     = new Sprite(STEMS, 0, 0, 2, 16);
    public static final Sprite NODE     = new Sprite(STEMS, 2, 0, 4, 4);
    public static final Sprite VINE     = new Sprite(STEMS, 6, 0, 1, 16);
    public static final Sprite ROOTLET  = new Sprite(STEMS, 7, 0, 1, 16);
    // A bulb's skin: its sides, shoulder at the top row and soil-stained foot at the bottom, and its tops, crowned in the middle
    public static final Sprite BULB_SIDE = new Sprite(BULB, 0, 0, 8, 8);
    public static final Sprite BULB_TOP  = new Sprite(BULB, 8, 0, 8, 8);
    // What ripe strains yield, drawn pale for their yield's tint
    public static final Sprite SKIN    = new Sprite(ORNAMENTS, 0, 0, 4, 4);
    public static final Sprite LANTERN = new Sprite(ORNAMENTS, 4, 0, 4, 4);
    public static final Sprite CRYSTAL = new Sprite(ORNAMENTS, 12, 6, 3, 7);
    public static final Sprite PUFF    = new Sprite(ORNAMENTS, 10, 0, 4, 4);
    public static final Sprite POD     = new Sprite(ORNAMENTS, 0, 9, 5, 6);
    public static final Sprite BEAD    = new Sprite(ORNAMENTS, 8, 6, 3, 3);
    public static final Sprite STEM    = new Sprite(ORNAMENTS, 6, 4, 1, 8);
    public static final Sprite CLOD    = new Sprite(SOIL, 0, 0, 16, 16);

    // The marks a strain's temper shows, which `glebe_marks.lua` draws in their own colours: a spike and its foot, the green stem a mark stands on, a
    // tendril, the coil it ends in and a small one with their edges, a bell and its brim, a petal and the gold at its heart, a trap's lobe from inside and
    // from behind, and an addon's knob, pale for its tint
    public static final String TEMPERS       = "glebe_marks";
    public static final Sprite MARK_SPIKE    = new Sprite(TEMPERS, 0, 0, 1, 8);
    public static final Sprite MARK_STEM     = new Sprite(TEMPERS, 1, 0, 1, 8);
    public static final Sprite SPIKE_FOOT    = new Sprite(TEMPERS, 4, 12, 2, 4);
    public static final Sprite TENDRIL       = new Sprite(TEMPERS, 15, 6, 1, 8);
    public static final Sprite COIL          = new Sprite(TEMPERS, 2, 0, 5, 5);
    public static final Sprite SMALL_COIL    = new Sprite(TEMPERS, 0, 12, 4, 4);
    public static final Sprite COIL_TOP      = new Sprite(TEMPERS, 2, 6, 3, 1);
    public static final Sprite COIL_SIDE     = new Sprite(TEMPERS, 7, 12, 1, 3);
    public static final Sprite BELL          = new Sprite(TEMPERS, 8, 0, 3, 3);
    public static final Sprite BRIM_EDGE     = new Sprite(TEMPERS, 11, 0, 5, 1);
    public static final Sprite BRIM          = new Sprite(TEMPERS, 11, 1, 5, 5);
    public static final Sprite MARK_PETAL    = new Sprite(TEMPERS, 0, 8, 3, 4);
    public static final Sprite MARK_HEART    = new Sprite(TEMPERS, 3, 8, 2, 2);
    public static final Sprite LOBE          = new Sprite(TEMPERS, 8, 6, 7, 5);
    public static final Sprite LOBE_BACK     = new Sprite(TEMPERS, 8, 11, 7, 5);
    public static final Sprite KNOB          = new Sprite(TEMPERS, 5, 8, 3, 3);

    // An Armed strain's thistles: a spined leaf, a burr's scaly cup and its top, the tuft over it, and the rings of thorns round a small burr and a large
    public static final String THISTLE    = "glebe_thistle";
    public static final Sprite SPINED     = new Sprite(SPINES, 9, 0, 7, 12);
    public static final Sprite CUP        = new Sprite(THISTLE, 7, 0, 6, 6);
    public static final Sprite TUFT       = new Sprite(THISTLE, 7, 6, 9, 5);
    public static final Sprite TUFT_TOP   = new Sprite(THISTLE, 0, 12, 4, 4);
    public static final Sprite CUP_TOP    = new Sprite(THISTLE, 4, 12, 4, 4);
    public static final Sprite THORNS     = new Sprite("glebe_burr_small", 0, 0, 10, 10);
    public static final Sprite LONG_THORNS = new Sprite("glebe_burr_large", 0, 0, 14, 14);

    // A great plant's: its cup, wider in its middle, its tuft and that one's top, a quarter of its ring of thorns and its broad leaf
    public static final Sprite GREAT_CUP      = new Sprite("glebe_thistle_cup", 0, 0, 10, 10);
    public static final Sprite GREAT_TUFT     = new Sprite("glebe_thistle_cup", 0, 10, 16, 6);
    public static final Sprite GREAT_TUFT_TOP = new Sprite("glebe_thistle_leaf", 9, 0, 6, 6);
    public static final Sprite GREAT_LEAF     = new Sprite(SPINES, 0, 0, 9, 16);
    public static final Sprite GREAT_THORNS   = new Sprite("glebe_burr_great", 0, 0, 12, 12);
    // A creeper's runner and the barbs off its sides, and the spikes a root's crown breaks its soil with
    public static final String BRIAR      = "glebe_briar";
    public static final Sprite RUNNER     = new Sprite(BRIAR, 0, 0, 2, 16);
    public static final Sprite BARBS      = new Sprite(BRIAR, 2, 0, 6, 16);
    public static final Sprite SPIKE      = new Sprite(BRIAR, 8, 0, 2, 4);
    public static final Sprite SPIKE_TIP  = new Sprite(BRIAR, 10, 0, 1, 5);
    public static final Sprite GREAT_SPIKE = new Sprite(BRIAR, 11, 0, 3, 7);

    // A great bloom's petals, outer and inner, the throat they open round and the crystals standing in it, which `glebe_bloom_textures.lua` draws
    public static final String BLOOM        = "glebe_bloom";
    public static final Sprite PETAL        = new Sprite(BLOOM, 0, 0, 9, 16);
    public static final Sprite INNER_PETAL  = new Sprite(BLOOM, 9, 0, 5, 11);
    public static final Sprite THROAT       = new Sprite(BLOOM, 9, 11, 5, 5);
    public static final Sprite HEART_SHARD  = new Sprite(BLOOM, 14, 0, 2, 9);
    public static final Sprite SHARD        = new Sprite(BLOOM, 14, 9, 2, 7);

    // A hedge cross's bud, its sides and its top
    public static final Sprite BUD     = new Sprite("hedge_cross_bud", 0, 0, 4, 4);
    public static final Sprite BUD_TOP = new Sprite("hedge_cross_bud", 4, 0, 4, 4);

    // What a bower hangs on its Trellis, which `glebe_bower_textures.lua` draws: a blossom's petals, the gold at their heart and a drop of dew's skin
    public static final String BOWER       = "glebe_bower";
    public static final Sprite BLOSSOM     = new Sprite(BOWER, 0, 0, 4, 5);
    public static final Sprite BLOSSOM_IN  = new Sprite(BOWER, 4, 0, 3, 3);
    public static final Sprite ANTHERS     = new Sprite(BOWER, 8, 0, 2, 3);
    public static final Sprite DROP        = new Sprite(BOWER, 0, 6, 3, 3);
    public static final Sprite DROP_NECK   = new Sprite(BOWER, 4, 6, 2, 2);

    /** The leaves and the stem of a sport's shoot, which `glebe_sport_textures.lua` draws. */
    public static final Sprite STREAKED       = new Sprite("glebe_sport", 0, 0, 5, 9);
    public static final Sprite STREAKED_SMALL = new Sprite("glebe_sport", 5, 0, 3, 5);
    public static final Sprite STREAKED_STEM  = new Sprite("glebe_sport", 15, 0, 1, 16);

    /**
     * Where a canopy's burr hangs from, in from its block's north-west corner and under its roof, and a great one's, in pixels. It keeps clear of a trunk
     * under its cell, and is never turned, so a strike starts where it hung.
     */
    public static final float CANOPY_HANG       = 3.5F;
    public static final float CANOPY_FOOT       = 11;
    public static final float GREAT_CANOPY_HANG = 0;
    public static final float GREAT_CANOPY_FOOT = 10;

    /** How far a great plant may reach past its block's sides, in pixels. */
    public static final float GREAT_REACH = 18;

    /** How far a canopy's burr may, hung as it is at its cell's corner. */
    public static final float HUNG_REACH = 7;

    /** How high over its ground a carpet's burr sits, and how far a stalk's stands off its cane, in pixels. */
    private static final int CARPET_BURR = 4;
    private static final int STALK_NECK  = 4;

    /** How far a hooded pod leans, which keeps every face of one over a root off the axes. */
    public static final float POD_LEAN = 8;

    /** How near a part over a root may turn to the block's axes, in degrees. */
    public static final float OFF_AXIS = 8;

    /** Light a lantern gives its own faces, and the faint glow of an essence crystal. */
    public static final int LANTERN_LIGHT = 15;
    public static final int CRYSTAL_LIGHT = 7;

    /** Light the petals of a great bloom give their own faces, fainter than the crystals at its heart. */
    public static final int PETAL_LIGHT = 4;

    /**
     * Which colour a part takes: its strain's feed, its yield, the carpet beside it for undergrowth, or its own; or the temper whose mark it is. A cell's
     * model bears the marks of every temper, of which only its own strain's are drawn. The index left out, the fourth, is a painted leaf's, which the
     * client alone lays.
     */
    public enum Tint
    {
        FEED(0), YIELD(1), UNDER(2), NONE(-1), SNARING(4), SOPORIFIC(5), THORNED(6), NOURISHING(7), HUNGRY(8), BROUGHT(9);

        public final int index;

        Tint(int index)
        {
            this.index = index;
        }

        /** The mark a temper shows, one shared by every addon's, or null for an Inert strain, which shows none. */
        public static @org.jspecify.annotations.Nullable Tint of(Allele temper)
        {
            return switch (temper.kind())
            {
                case SNARING -> SNARING;
                case SOPORIFIC -> SOPORIFIC;
                case THORNED -> THORNED;
                case NOURISHING -> NOURISHING;
                case HUNGRY -> HUNGRY;
                case null -> BROUGHT;
                default -> null;
            };
        }
    }

    /** Every temper's mark. */
    public static final List<Tint> MARKS = List.of(Tint.SNARING, Tint.SOPORIFIC, Tint.THORNED, Tint.NOURISHING, Tint.HUNGRY, Tint.BROUGHT);

    /** One face's texture and its rectangle on it, in texels, from the corner drawn at the face's top left. */
    public record Face(String texture, float u0, float v0, float u1, float v1)
    {
    }

    /**
     * One box or sheet, from and to in pixels before it is turned, turned about its origin by pitch about x, then yaw about y, then roll about z, the
     * way a model element's rotation turns it. A sheet is flat on y.
     */
    public record Part(float[] from, float[] to, float[] origin, float pitch, float yaw, float roll, Map<Direction, Face> faces, Tint tint, int light)
    {
        /** Its eight corners once turned, in pixels of its block. */
        public List<float[]> corners()
        {
            var corners = new ArrayList<float[]>();
            for (int i = 0; i < 8; i++)
                corners.add(turn(new float[] { (i & 1) == 0 ? from[0] : to[0], (i & 2) == 0 ? from[1] : to[1], (i & 4) == 0 ? from[2] : to[2] }, origin,
                        pitch, yaw, roll));
            return corners;
        }

        /** Which way one of its faces looks once turned. */
        public float[] normal(Direction face)
        {
            var normal = turn(new float[] { face.getStepX(), face.getStepY(), face.getStepZ() }, new float[3], pitch, yaw, roll);
            return normal;
        }
    }

    private GlebeFoliage()
    {
    }

    /** A point turned about an origin as a model element is: pitch about x first, then yaw about y, then roll about z, all in degrees. */
    public static float[] turn(float[] point, float[] origin, float pitch, float yaw, float roll)
    {
        double x = point[0] - origin[0], y = point[1] - origin[1], z = point[2] - origin[2];
        double a = Math.toRadians(pitch), b = Math.toRadians(yaw), c = Math.toRadians(roll);
        double y1 = y * Math.cos(a) - z * Math.sin(a);
        double z1 = y * Math.sin(a) + z * Math.cos(a);
        double x2 = x * Math.cos(b) + z1 * Math.sin(b);
        double z2 = -x * Math.sin(b) + z1 * Math.cos(b);
        double x3 = x2 * Math.cos(c) - y1 * Math.sin(c);
        double y3 = x2 * Math.sin(c) + y1 * Math.cos(c);
        return new float[] { (float) (x3 + origin[0]), (float) (y3 + origin[1]), (float) (z2 + origin[2]) };
    }

    /** A yaw nudged at least {@link #OFF_AXIS} degrees from the block's axes. */
    public static float offAxis(float yaw)
    {
        float within = ((yaw % 90) + 90) % 90;
        if (within < OFF_AXIS)
            return yaw + OFF_AXIS - within;
        if (within > 90 - OFF_AXIS)
            return yaw - (within - (90 - OFF_AXIS));
        return yaw;
    }

    // The habits

    /**
     * A carpet: its litter laid a quarter pixel over the ground, and rosettes of broad leaves standing out of it, one sprouting, then two grown with a
     * third sprouting, then three ripe, each with steeper leaves in its middle; a ripe one shows what it yields among them. A ripe Armed one is a head,
     * one thistle in the rosettes' place.
     */
    public static List<Part> carpet(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var litter = "glebe_carpet_" + stage + "_" + (shape % 2);
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face(litter, 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 0.25F, 0 }, new float[] { 16, 0.25F, 16 }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));

        if (stage == 2 && yield == Allele.ARMED)
        {
            thistle(parts, new SplittableRandom(0x7415713L + shape * 6007L));
            return parts;
        }

        var hearts = hearts(new SplittableRandom(0x6C4A1L + shape * 7919L));
        for (int r = 0; r < hearts.length; r++)
        {
            int age = stage == 0 ? (r == 0 ? 0 : -1) : stage == 1 ? (r < 2 ? 1 : 0) : 2;
            if (age >= 0)
                rosette(parts, hearts[r], age, r == 0, new SplittableRandom(0x50E77EL + shape * 131L + r * 17L));
        }
        if (stage == 2)
            ornaments(parts, yield, hearts, false, 0, new SplittableRandom(0x0A7E5L + shape * 977L + seed(yield) * 31L));
        return parts;
    }

    /** A carpet's head: a wide ring of spined leaves lying nearly flat, a few steeper ones, and a burr sitting low in their middle. */
    private static void thistle(List<Part> parts, SplittableRandom random)
    {
        var heart = new float[] { 7.5F + random.nextFloat(), 0, 7.5F + random.nextFloat() };
        float turn = random.nextInt(360);
        for (int i = 0; i < 6; i++)
            arch(parts, SPINED, 6, heart, 22 + random.nextInt(9), random.nextInt(14) - 6, turn + i * 60 + random.nextInt(17) - 8);
        for (int i = 0; i < 3; i++)
            parts.add(leaf(SPINED, 0, 9, new float[] { heart[0], 1, heart[2] }, 40 + random.nextInt(12), turn + 30 + i * 120 + random.nextInt(25) - 12));
        var foot = new float[] { heart[0], CARPET_BURR, heart[2] };
        parts.add(rod(heart, foot, CANE, Tint.FEED, false));
        burr(parts, foot, false, random.nextInt(360), 6 + random.nextInt(14));
    }

    /** A thistle's burr on its foot, leaning toward a yaw. */
    private static void burr(List<Part> parts, float[] foot, boolean large, float yaw, float lean)
    {
        burr(parts, Frame.leaning(foot, yaw, lean), large);
    }

    /**
     * A thistle's burr standing up its frame: a scaly cup of four pixels, or six when large, bristling with bone thorns on three planes crossed through its
     * middle, and a tuft flaring over it.
     */
    static void burr(List<Part> parts, Frame frame, boolean large)
    {
        int size = large ? 6 : 4;
        parts.add(frame.course(size, 0, size, CUP, large ? CUP : CUP_TOP, 0, true, true, Tint.FEED));
        var ring = large ? LONG_THORNS : THORNS;
        for (var axis : Direction.Axis.values())
            parts.add(frame.plane(axis, new float[] { 0, size / 2F, 0 }, ring, ring.w() / 2F, Tint.NONE));
        parts.add(frame.course(4, size, large ? 3 : 2, TUFT_TOP, TUFT_TOP, 0, true, false, Tint.YIELD));
        for (var axis : new Direction.Axis[] { Direction.Axis.X, Direction.Axis.Z })
            parts.add(frame.plane(axis, new float[] { 0, size + TUFT.h() / 2F, 0 }, TUFT, TUFT.h() / 2F, Tint.YIELD));
    }

    /** A great plant's burr, ten pixels through its middle, its ring of thorns a block and a half across. */
    private static void greatBurr(List<Part> parts, Frame frame)
    {
        parts.add(frame.course(8, 0, 2, GREAT_CUP, GREAT_CUP, 8, false, true, Tint.FEED));
        parts.add(frame.course(10, 2, 6, GREAT_CUP, GREAT_CUP, 2, true, true, Tint.FEED));
        parts.add(frame.course(8, 8, 2, GREAT_CUP, GREAT_CUP, 0, true, false, Tint.FEED));
        for (var axis : Direction.Axis.values())
            for (int across = -1; across <= 1; across += 2)
                for (int up = -1; up <= 1; up += 2)
                    parts.add(frame.quarter(axis, 5, across, up, GREAT_THORNS));
        parts.add(frame.course(6, 10, 4, GREAT_TUFT_TOP, GREAT_TUFT_TOP, 0, true, false, Tint.YIELD));
        for (var axis : new Direction.Axis[] { Direction.Axis.X, Direction.Axis.Z })
            parts.add(frame.plane(axis, new float[] { 0, 13, 0 }, GREAT_TUFT, 3, Tint.YIELD));
    }

    /**
     * A point and three directions square to each other, for parts laid out upright in it and turned as one, whichever way it points: a burr up its y, a
     * leaf tip up in its plane facing z.
     */
    record Frame(float[] foot, float[] x, float[] y, float[] z)
    {
        /** Pointing along a direction, its z as near another as it can lie. */
        static Frame along(float[] foot, float[] way, float[] facing)
        {
            var y = normalize(way);
            float along = dot(facing, y);
            var z = new float[] { facing[0] - along * y[0], facing[1] - along * y[1], facing[2] - along * y[2] };
            if (dot(z, z) < 1E-4F)
                return along(foot, way, Math.abs(y[1]) < 0.9F ? new float[] { 0, 1, 0 } : new float[] { 1, 0, 0 });
            z = normalize(z);
            return new Frame(foot, new float[] { y[1] * z[2] - y[2] * z[1], y[2] * z[0] - y[0] * z[2], y[0] * z[1] - y[1] * z[0] }, y, z);
        }

        /** Leaning from upright toward a yaw, kept off the block's axes. */
        static Frame leaning(float[] foot, float yaw, float lean)
        {
            float turned = offAxis(yaw);
            var none = new float[3];
            return new Frame(foot, turn(new float[] { 1, 0, 0 }, none, lean, turned, 0), turn(new float[] { 0, 1, 0 }, none, lean, turned, 0),
                    turn(new float[] { 0, 0, 1 }, none, lean, turned, 0));
        }

        float[] at(float right, float up, float out)
        {
            var at = new float[3];
            for (int i = 0; i < 3; i++)
                at[i] = foot[i] + x[i] * right + y[i] * up + z[i] * out;
            return at;
        }

        Part part(float[] middle, float[] half, Map<Direction, Face> faces, Tint tint)
        {
            return part(middle, half, faces, tint, 0);
        }

        /** A box or sheet about a point of the frame, half as large as it is each way, turned with the frame about its own middle. */
        Part part(float[] middle, float[] half, Map<Direction, Face> faces, Tint tint, int light)
        {
            var at = at(middle[0], middle[1], middle[2]);
            // The angles, about x, then y, then z, that turn the block's axes onto the frame's
            double yaw = Math.asin(Math.clamp(-x[2], -1, 1));
            boolean flat = Math.abs(x[2]) > 0.9999F;
            double pitch = flat ? Math.atan2(-z[1], y[1]) : Math.atan2(y[2], z[2]);
            double roll = flat ? 0 : Math.atan2(x[1], x[0]);
            return new Part(new float[] { at[0] - half[0], at[1] - half[1], at[2] - half[2] }, new float[] { at[0] + half[0], at[1] + half[1], at[2] + half[2] },
                    at, (float) Math.toDegrees(pitch), (float) Math.toDegrees(yaw), (float) Math.toDegrees(roll), faces, tint, light);
        }

        /** A box square across standing on the frame's axis from a height, its sides taking a sprite from a row down. */
        Part course(float width, float from, float height, Sprite side, Sprite top, int row, boolean topShown, boolean bottomShown, Tint tint)
        {
            var faces = boxFaces(new float[] { width, height, width }, side, top, 0, bottomShown);
            faces.replaceAll((face, laid) -> face.getAxis() == Direction.Axis.Y ? laid
                    : new Face(side.sheet(), laid.u0(), laid.v0() + row, laid.u1(), laid.v1() + row));
            if (!topShown)
                faces.remove(Direction.UP);
            return part(new float[] { 0, from + height / 2, 0 }, new float[] { width / 2, height / 2, width / 2 }, faces, tint);
        }

        /** A whole sprite on a plane square to one of the frame's axes, tip up unless it lies flat, seen from both sides. */
        Part plane(Direction.Axis axis, float[] middle, Sprite sprite, float halfHeight, Tint tint)
        {
            float half = sprite.w() / 2F;
            var faces = new EnumMap<Direction, Face>(Direction.class);
            float u0 = sprite.u(), v0 = sprite.v(), u1 = sprite.u() + sprite.w(), v1 = sprite.v() + sprite.h();
            for (var way : Direction.values())
            {
                if (way.getAxis() != axis)
                    continue;
                // The second side mirrored, so both show one picture
                boolean mirrored = way == Direction.NORTH || way == Direction.EAST;
                faces.put(way, way == Direction.DOWN ? new Face(sprite.sheet(), u0, v1, u1, v0) : new Face(sprite.sheet(), mirrored ? u1 : u0, v0, mirrored ? u0 : u1, v1));
            }
            var size = switch (axis)
            {
                case X -> new float[] { 0, halfHeight, half };
                case Y -> new float[] { half, 0, halfHeight };
                case Z -> new float[] { half, halfHeight, 0 };
            };
            return part(middle, size, faces, tint);
        }

        /** One of four quarters of a ring about a height up the frame, its sprite's bottom right corner at the ring's middle. */
        Part quarter(Direction.Axis axis, float height, int across, int up, Sprite sprite)
        {
            float half = sprite.w() / 2F;
            float u0 = sprite.u(), v0 = sprite.v(), u1 = sprite.u() + sprite.w(), v1 = sprite.v() + sprite.h();
            var faces = new EnumMap<Direction, Face>(Direction.class);
            for (var way : Direction.values())
            {
                if (way.getAxis() != axis)
                    continue;
                // Which way the sprite runs over this face: rightward along the plane's first axis or against it, and down its second or up it
                boolean rightward = way != Direction.NORTH && way != Direction.EAST;
                boolean down = way != Direction.UP;
                boolean far = rightward == across > 0;
                boolean low = down == up < 0;
                faces.put(way, new Face(sprite.sheet(), far ? u1 : u0, low ? v1 : v0, far ? u0 : u1, low ? v0 : v1));
            }
            float a = across * half, b = up * half;
            return switch (axis)
            {
                case X -> part(new float[] { 0, height + b, a }, new float[] { 0, half, half }, faces, Tint.NONE);
                case Y -> part(new float[] { a, height, b }, new float[] { half, 0, half }, faces, Tint.NONE);
                case Z -> part(new float[] { a, height + b, 0 }, new float[] { half, half, 0 }, faces, Tint.NONE);
            };
        }

        private static float dot(float[] a, float[] b)
        {
            return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        }

        private static float[] normalize(float[] way)
        {
            float length = (float) Math.sqrt(dot(way, way));
            return new float[] { way[0] / length, way[1] / length, way[2] / length };
        }
    }

    /** Spined leaves spread round a frame's foot like a collar, square to where it points, each lifted toward it by a share. */
    private static void collar(List<Part> parts, Frame frame, Sprite sprite, int rows, int count, float lift, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        for (int i = 0; i < count; i++)
        {
            double angle = Math.toRadians(turn + i * 360F / count + random.nextInt(21) - 10);
            splayed(parts, frame, frame.foot, sprite, rows, angle, lift + (random.nextFloat() - 0.5F) * 0.3F, Tint.FEED, 0);
        }
    }

    /** The upper rows of a leaf or petal spread from a point of a frame at an angle about it, square to where it points and lifted toward it by a share. */
    private static void splayed(List<Part> parts, Frame frame, float[] foot, Sprite sprite, int rows, double angle, float raised, Tint tint, int light)
    {
        var way = new float[3];
        for (int axis = 0; axis < 3; axis++)
            way[axis] = frame.x[axis] * (float) Math.cos(angle) + frame.z[axis] * (float) Math.sin(angle) + frame.y[axis] * raised;
        var leaf = Frame.along(foot, way, frame.y);
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.SOUTH, new Face(sprite.sheet(), sprite.u(), sprite.v() + sprite.h() - rows, sprite.u() + sprite.w(), sprite.v() + sprite.h()));
        faces.put(Direction.NORTH, new Face(sprite.sheet(), sprite.u() + sprite.w(), sprite.v() + sprite.h() - rows, sprite.u(), sprite.v() + sprite.h()));
        parts.add(leaf.part(new float[] { 0, rows / 2F, 0 }, new float[] { sprite.w() / 2F, rows / 2F, 0 }, faces, tint, light));
    }

    /** A stretch of thorny runner two pixels thick, its barbs on a plane facing a way. */
    private static void runner(List<Part> parts, float[] from, float[] to, float[] facing, int row)
    {
        var way = new float[] { to[0] - from[0], to[1] - from[1], to[2] - from[2] };
        float length = (float) Math.sqrt(Frame.dot(way, way));
        var frame = Frame.along(from, way, facing);
        parts.add(frame.course(2, 0, length, RUNNER, RUNNER, 0, true, true, Tint.FEED));
        float down = Math.min(row, 16 - length);
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.SOUTH, new Face(BRIAR, BARBS.u(), down, BARBS.u() + BARBS.w(), down + length));
        faces.put(Direction.NORTH, new Face(BRIAR, BARBS.u() + BARBS.w(), down, BARBS.u(), down + length));
        parts.add(frame.part(new float[] { 0, length / 2, 0 }, new float[] { BARBS.w() / 2F, length / 2, 0 }, faces, Tint.NONE));
    }

    /**
     * A creeper's head: a thorny runner coiled on what it clings to, drawing in as it winds, then standing off it to a burr at its end. Where it clings is
     * given by the coil's middle and the way out from the stone.
     */
    private static void coil(List<Part> parts, float[] middle, float[] out, float stand, float radius, float turns, boolean great, SplittableRandom random)
    {
        var flat = Frame.along(middle, out, new float[] { 0, 1, 0 });
        float turn = random.nextInt(360);
        int stretches = Math.round(turns * 8);
        float[] last = null;
        for (int i = 0; i <= stretches; i++)
        {
            float along = i / (float) stretches;
            double angle = Math.toRadians(turn + along * turns * 360);
            float reach = radius * (1 - along * 0.55F) + random.nextFloat() - 0.5F;
            var at = flat.at((float) Math.cos(angle) * reach, along * 2, (float) Math.sin(angle) * reach);
            if (last != null)
                runner(parts, last, at, out, random.nextInt(16));
            last = at;
        }
        var foot = flat.at(random.nextInt(3) - 1, stand, random.nextInt(3) - 1);
        runner(parts, last, foot, new float[] { 1, 0.3F, 0.2F }, random.nextInt(16));
        // Turned a little aside, a different way in every shape
        double aside = Math.toRadians(random.nextInt(360));
        var way = new float[3];
        for (int axis = 0; axis < 3; axis++)
            way[axis] = out[axis] + (flat.x[axis] * (float) Math.cos(aside) + flat.z[axis] * (float) Math.sin(aside)) * 0.16F;
        var frame = Frame.along(foot, way, new float[] { 0.3F, 1, 0.5F });
        collar(parts, frame, great ? GREAT_LEAF : SPINED, great ? 12 : 7, great ? 6 : 4, 0.15F, random);
        if (great)
            greatBurr(parts, frame);
        else
            burr(parts, frame, true);
    }

    /** A spike of bone breaking out of the soil, leaning toward a yaw, tapering in whole pixels, a great one from a thicker foot. */
    private static void spike(List<Part> parts, float[] foot, float yaw, float lean, boolean great)
    {
        var frame = Frame.leaning(foot, yaw, lean);
        float at = 0;
        if (great)
        {
            parts.add(frame.course(3, 0, 7, GREAT_SPIKE, GREAT_SPIKE, 0, true, false, Tint.NONE));
            at = 7;
        }
        parts.add(frame.course(2, at, 4, SPIKE, SPIKE, 0, true, false, Tint.NONE));
        parts.add(frame.course(1, at + 4, 5, SPIKE_TIP, SPIKE_TIP, 0, true, false, Tint.NONE));
    }

    // A great plant's heads, each habit's larger: one thistle a block and a half through its thorns

    /** A great carpet's head: two rings of broad spined leaves about two blocks across, and a great burr on a thick stem in their middle. */
    public static List<Part> greatCarpet(int shape)
    {
        var parts = new ArrayList<Part>(carpet(2, shape, Allele.NOTHING).subList(0, 1));
        var random = new SplittableRandom(0x64EA7L + shape * 6007L);
        var heart = new float[] { 8, 0, 8 };
        float turn = random.nextInt(360);
        for (int i = 0; i < 8; i++)
            arch(parts, GREAT_LEAF, 8, heart, 22 + random.nextInt(12), random.nextInt(14) - 7, turn + i * 45 + random.nextInt(15) - 7);
        for (int i = 0; i < 5; i++)
            parts.add(leaf(GREAT_LEAF, 2, 16, new float[] { 8, 2, 8 }, 42 + random.nextInt(12), turn + 20 + i * 72 + random.nextInt(25) - 12));
        parts.add(Frame.leaning(heart, turn, 0).course(4, 0, 7, GREAT_CUP, GREAT_CUP, 0, false, false, Tint.FEED));
        greatBurr(parts, Frame.leaning(new float[] { 8, 7, 8 }, random.nextInt(360), 5 + random.nextInt(8)));
        return parts;
    }

    /** A great stalk's: its crown under a wide collar of spined leaves and a great burr. */
    public static List<Part> greatStalk(int shape)
    {
        var parts = new ArrayList<Part>(stalk(2, shape, Allele.NOTHING, true));
        var random = new SplittableRandom(0x64EA8L + shape * 6007L);
        var foot = new float[] { 8, 14, 8 };
        parts.add(rod(new float[] { 8, 12, 8 }, foot, CANE, Tint.FEED, false));
        var frame = Frame.leaning(foot, random.nextInt(360), 4 + random.nextInt(6));
        collar(parts, frame, GREAT_LEAF, 14, 7, 0.1F, random);
        greatBurr(parts, frame);
        return parts;
    }

    /** A great creeper's on a wall: a wider coil and a great burr standing out of it. */
    public static List<Part> greatCreeperWall(int shape)
    {
        var parts = new ArrayList<Part>(creeperWall(2, shape, Allele.NOTHING));
        coil(parts, new float[] { 8, 8, 1.5F }, new float[] { 0, 0, 1 }, 8.5F, 9, 1.75F, true, new SplittableRandom(0x64EA9L + shape * 6007L));
        return parts;
    }

    public static List<Part> greatCreeperCeiling(int shape)
    {
        var parts = new ArrayList<Part>(creeperCeiling(2, shape, Allele.NOTHING));
        coil(parts, new float[] { 8, 14.5F, 8 }, new float[] { 0, -1, 0 }, 6, 9, 1.75F, true, new SplittableRandom(0x64EAAL + shape * 6007L));
        return parts;
    }

    /** A great canopy's: a great burr hung under the roof at its cell's corner. */
    public static List<Part> greatCanopy(int shape)
    {
        var parts = new ArrayList<Part>(canopy(2, shape, Allele.NOTHING));
        hung(parts, true, new SplittableRandom(0x64EABL + shape * 6007L));
        return parts;
    }

    /** A great root's: its bulb lost under a burr half sunk in the soil, tall spikes breaking the ground all round it and leaves splayed over that. */
    public static List<Part> greatRoot(int shape)
    {
        var parts = new ArrayList<Part>();
        var random = new SplittableRandom(0x64EACL + shape * 6007L);
        var middle = new float[] { 8, 16, 8 };
        float turn = random.nextInt(360);
        for (int i = 0; i < 6; i++)
            arch(parts, GREAT_LEAF, 8, middle, 20 + random.nextInt(8), random.nextInt(10) - 8, offAxis(turn + i * 60 + random.nextInt(15) - 7));
        for (int i = 0; i < 9; i++)
        {
            float heading = turn + i * 40 + random.nextInt(17) - 8;
            var foot = around(middle, 7 + random.nextFloat() * 1.5F, heading);
            spike(parts, foot, 90 - heading, 16 + random.nextInt(16), i % 3 != 2);
            if (i % 2 == 0)
                parts.add(box(around(middle, 9.5F, heading + 20), new float[] { 2 + i % 3 / 2, 1, 2 }, heading + 31, 0, CLOD, CLOD, 0, Tint.NONE, 0, false));
        }
        greatBurr(parts, Frame.leaning(new float[] { 8, 14, 8 }, random.nextInt(360), 5 + random.nextInt(4)));
        return parts;
    }

    // A great bloom, the one flower a Sessile strain's clump bears its essence in

    /** A great bloom opened along a frame: broad petals laid back in two staggered rows, narrow ones standing inside them, and crystals in its throat. */
    private static void bloom(List<Part> parts, Frame frame, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        for (int i = 0; i < 10; i++)
        {
            // Every other one lies under its neighbours, flatter and longer
            boolean under = i % 2 == 0;
            splayed(parts, frame, frame.at(0, under ? 0.25F : 1, 0), PETAL, under ? 16 : 13, Math.toRadians(turn + i * 36 + random.nextInt(9) - 4),
                    (under ? 0.24F : 0.62F) + random.nextFloat() * 0.14F, Tint.YIELD, PETAL_LIGHT);
        }
        for (int i = 0; i < 6; i++)
            splayed(parts, frame, frame.at(0, 1.5F, 0), INNER_PETAL, 11, Math.toRadians(turn + 18 + i * 60 + random.nextInt(13) - 6),
                    1.5F + random.nextFloat() * 0.5F, Tint.YIELD, PETAL_LIGHT);
        parts.add(lit(frame.course(5, 0, 2, THROAT, THROAT, 0, true, true, Tint.YIELD), CRYSTAL_LIGHT));
        parts.add(lit(frame.course(2, 2, 9, HEART_SHARD, HEART_SHARD, 0, true, false, Tint.YIELD), CRYSTAL_LIGHT));
        for (int i = 0; i < 4; i++)
        {
            double angle = Math.toRadians(turn + 40 + i * 90 + random.nextInt(31) - 15);
            float right = (float) Math.cos(angle), out = (float) Math.sin(angle);
            var way = new float[3];
            for (int axis = 0; axis < 3; axis++)
                way[axis] = frame.y[axis] + (frame.x[axis] * right + frame.z[axis] * out) * (0.3F + random.nextFloat() * 0.25F);
            var shard = Frame.along(frame.at(right * 1.4F, 1.5F, out * 1.4F), way, frame.z);
            parts.add(lit(shard.course(i % 2 == 0 ? 2 : 1, 0, i % 2 == 0 ? 7 : 5, SHARD, SHARD, 0, true, false, Tint.YIELD), CRYSTAL_LIGHT));
        }
    }

    private static Part lit(Part part, int light)
    {
        return new Part(part.from(), part.to(), part.origin(), part.pitch(), part.yaw(), part.roll(), part.faces(), part.tint(), light);
    }

    /** A carpet's great bloom: a ring of broad leaves flat over its litter, and the flower low in their middle. */
    public static List<Part> bloomCarpet(int shape)
    {
        var parts = new ArrayList<Part>(carpet(2, shape, Allele.NOTHING).subList(0, 1));
        var random = new SplittableRandom(0xB100AL + shape * 6007L);
        var heart = new float[] { 8, 0, 8 };
        pad(parts, heart, 7, 16, 9, random);
        parts.add(Frame.leaning(heart, random.nextInt(360), 0).course(2, 0, 5, CANE, CANE, 0, false, false, Tint.FEED));
        bloom(parts, Frame.leaning(new float[] { 8, 4, 8 }, random.nextInt(360), 5 + random.nextInt(9)), random);
        return parts;
    }

    /** A stalk's, opened over its crown. */
    public static List<Part> bloomStalk(int shape)
    {
        var parts = new ArrayList<Part>(stalk(2, shape, Allele.NOTHING, true));
        var random = new SplittableRandom(0xB100BL + shape * 6007L);
        var foot = new float[] { 8, 15, 8 };
        parts.add(rod(new float[] { 8, 12, 8 }, foot, CANE, Tint.FEED, false));
        bloom(parts, Frame.leaning(foot, random.nextInt(360), 6 + random.nextInt(9)), random);
        return parts;
    }

    /** A creeper's on a wall, facing out of it. */
    public static List<Part> bloomCreeperWall(int shape)
    {
        var parts = new ArrayList<Part>(creeperWall(2, shape, Allele.NOTHING));
        var random = new SplittableRandom(0xB100CL + shape * 6007L);
        var way = new float[] { (random.nextFloat() - 0.5F) * 0.3F, 0.12F + random.nextFloat() * 0.2F, 1 };
        bloom(parts, Frame.along(new float[] { 8, 8, 3 }, way, new float[] { 0.3F, 1, 0.5F }), random);
        return parts;
    }

    public static List<Part> bloomCreeperCeiling(int shape)
    {
        var parts = new ArrayList<Part>(creeperCeiling(2, shape, Allele.NOTHING));
        var random = new SplittableRandom(0xB100DL + shape * 6007L);
        bloom(parts, hanging(new float[] { 8, 13, 8 }, random), random);
        return parts;
    }

    /** A canopy's, hung under its roof at its cell's corner, clear of a trunk. */
    public static List<Part> bloomCanopy(int shape)
    {
        var parts = new ArrayList<Part>(canopy(2, shape, Allele.NOTHING));
        var random = new SplittableRandom(0xB100EL + shape * 6007L);
        var foot = new float[] { GREAT_CANOPY_HANG, GREAT_CANOPY_FOOT, GREAT_CANOPY_HANG };
        parts.add(rod(new float[] { foot[0], 14, foot[2] }, foot, VINE, Tint.FEED, false));
        bloom(parts, hanging(foot, random), random);
        return parts;
    }

    /** A root's, opened on the soil where its bulb would stand. */
    public static List<Part> bloomRoot(int shape)
    {
        var parts = new ArrayList<Part>();
        var random = new SplittableRandom(0xB100FL + shape * 6007L);
        var middle = new float[] { 8, 16, 8 };
        pad(parts, middle, 6, 14, 11, random);
        bloom(parts, Frame.leaning(new float[] { 8, 16.5F, 8 }, random.nextInt(360), 5 + random.nextInt(6)), random);
        return parts;
    }

    /** Pointing down, a little aside. */
    private static Frame hanging(float[] foot, SplittableRandom random)
    {
        double aside = Math.toRadians(random.nextInt(360));
        return Frame.along(foot, new float[] { (float) Math.cos(aside) * 0.14F, -1, (float) Math.sin(aside) * 0.14F }, new float[] { 0.8F, 0, 0.6F });
    }

    /** Broad leaves laid out low round a great bloom's foot. */
    private static void pad(List<Part> parts, float[] middle, int count, int lift, int spread, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        for (int i = 0; i < count; i++)
        {
            float yaw = offAxis(turn + i * 360F / count + random.nextInt(15) - 7);
            double out = Math.toRadians(-90 - yaw);
            var foot = new float[] { middle[0] + (float) Math.cos(out) * 4, middle[1] + 0.25F, middle[2] + (float) Math.sin(out) * 4 };
            arch(parts, i % 3 == 0 ? WIDE : BROAD, 5, foot, lift + random.nextInt(spread), (random.nextBoolean() ? 1 : -1) * (1.5F + random.nextInt(6)), yaw);
        }
    }

    /** A canopy's burr hung on a runner under its roof, a collar of leaves drooping round its foot. */
    private static void hung(List<Part> parts, boolean great, SplittableRandom random)
    {
        float in = great ? GREAT_CANOPY_HANG : CANOPY_HANG;
        var foot = new float[] { in, great ? GREAT_CANOPY_FOOT : CANOPY_FOOT, in };
        runner(parts, new float[] { in, 14, in }, foot, new float[] { 1, 0, 0.6F }, random.nextInt(8));
        double aside = Math.toRadians(random.nextInt(360));
        var frame = Frame.along(foot, new float[] { (float) Math.cos(aside) * 0.1F, -1, (float) Math.sin(aside) * 0.1F }, new float[] { 0.8F, 0, 0.6F });
        collar(parts, frame, great ? GREAT_LEAF : SPINED, great ? 13 : 7, great ? 6 : 4, 0.35F, random);
        if (great)
            greatBurr(parts, frame);
        else
            burr(parts, frame, true);
    }

    /** A root's head: a burr on its bulb's crown and spikes of bone breaking the soil round it. */
    private static void crown(List<Part> parts, float[] crown, float[] top, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        for (int i = 0; i < 6; i++)
        {
            float heading = turn + i * 60 + random.nextInt(25) - 12;
            spike(parts, around(crown, 5.5F + random.nextFloat(), heading), 90 - heading, 14 + random.nextInt(18), false);
        }
        burr(parts, top, false, random.nextInt(360), 9 + random.nextInt(8));
    }

    /** Where a carpet's rosettes stand, apart from each other and far enough in that their leaves keep within reach of the block. */
    private static float[][] hearts(SplittableRandom random)
    {
        var hearts = new float[3][];
        for (int i = 0; i < hearts.length; i++)
        {
            float[] best = null;
            float bestGap = -1;
            for (int attempt = 0; attempt < 24; attempt++)
            {
                // The first, the bed's crown, keeps near the middle, for its leaves reach furthest
                var at = i == 0 ? new float[] { 7.5F + random.nextInt(2) * 0.5F, 0, 7.5F + random.nextInt(2) * 0.5F }
                        : new float[] { 5.5F + random.nextInt(6), 0, 5.5F + random.nextInt(6) };
                float gap = Float.MAX_VALUE;
                for (int j = 0; j < i; j++)
                    gap = Math.min(gap, (float) Math.hypot(at[0] - hearts[j][0], at[2] - hearts[j][2]));
                if (gap > bestGap)
                {
                    best = at;
                    bestGap = gap;
                }
            }
            hearts[i] = best;
        }
        return hearts;
    }

    /**
     * A rosette of leaves round one heart, each drawn the same at every age, only more and larger as it grows. A bed's crown is the one that carries its
     * feed's trim.
     */
    private static void rosette(List<Part> parts, float[] heart, int age, boolean crown, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        int count = age == 0 ? 3 : 4;
        float[] jitters = new float[4];
        float[] lifts = new float[4];
        float[] droops = new float[4];
        for (int i = 0; i < 4; i++)
        {
            jitters[i] = random.nextInt(25) - 12;
            lifts[i] = random.nextFloat();
            droops[i] = random.nextFloat();
        }
        for (int i = 0; i < count; i++)
        {
            float yaw = turn + i * 360F / count + jitters[i];
            switch (age)
            {
                case 0 -> parts.add(leaf(SPROUT, 0, SPROUT.h(), heart, 48 + lifts[i] * 12, yaw));
                case 1 -> parts.add(crown ? leaf(YOUNG_CROWN, 0, YOUNG_CROWN.h(), heart, 34 + lifts[i] * 12, yaw)
                        : leaf(MEDIUM, 0, MEDIUM.h(), heart, 30 + lifts[i] * 15, yaw));
                // Broad leaves rising from the heart, their tips bowed over, a crown's the longest and over all of them
                default -> arch(parts, crown ? GROWN_CROWN : i % 2 == 0 ? BROAD : WIDE, crown ? 8 : 4, heart, crown ? 52 + lifts[i] * 9 : 32 + lifts[i] * 20,
                        crown ? 6 + droops[i] * 14 : -5 + droops[i] * 13, yaw);
            }
        }
        // Younger leaves stand steeper in the middle, raised on the older ones' stems
        if (age == 1)
            parts.add(leaf(SMALL, 0, SMALL.h(), new float[] { heart[0], 1, heart[2] }, 60, turn + 180 / count));
        if (age == 2)
            for (int i = 0; i < 2; i++)
                parts.add(leaf(crown ? YOUNG_CROWN : MEDIUM, 0, crown ? YOUNG_CROWN.h() : MEDIUM.h(), new float[] { heart[0], crown ? 1 : 2, heart[2] },
                        60 + lifts[i] * 8, turn + 45 + i * 180));
    }

    /**
     * The undergrowth a carpet beside it draws round a stalk's foot, a trunk's foot or a creeper on the ground: the carpet's litter and two grown rosettes
     * in opposite corners, clear of the cane or post in the middle, all tinted by that carpet.
     */
    public static List<Part> undergrowth(int shape)
    {
        var parts = new ArrayList<Part>();
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face("glebe_carpet_1_" + (shape % 2), 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 0.25F, 0 }, new float[] { 16, 0.25F, 16 }, new float[3], 0, 0, 0, faces, Tint.UNDER, 0));
        var random = new SplittableRandom(0x0DE7L + shape * 7411L);
        boolean flip = shape % 2 == 1;
        float[][] corners = { { 3.5F, 3.5F }, { 12.5F, 12.5F } };
        for (var corner : corners)
        {
            var heart = new float[] { flip ? 16 - corner[0] : corner[0], 0, corner[1] };
            heart[0] += random.nextInt(3) - 1;
            heart[2] += random.nextInt(3) - 1;
            var rosette = new ArrayList<Part>();
            rosette(rosette, heart, 1, false, new SplittableRandom(random.nextLong()));
            tinted(parts, rosette, Tint.UNDER);
        }
        return parts;
    }

    /** How high a hedge cross's vines climb before its bud, how far they wind round its middle and how many turns of each stretch, in pixels and degrees. */
    private static final int   HEDGE_VINES  = 4;
    private static final float HEDGE_RISE   = 2.9F;
    private static final float HEDGE_RADIUS = 1.9F;
    private static final float HEDGE_WIND   = 75;

    /**
     * A hedge cross: over a ripe carpet's litter, two vines wound round each other up to one pale bud, each in leaf to its own side. One vine takes the
     * first layer's tint and the other the second's, which its block gives the feeds of the two strains it came up between.
     */
    public static List<Part> hedgeCross(int shape)
    {
        var parts = new ArrayList<Part>();
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face("glebe_carpet_2_" + (shape % 2), 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 0.25F, 0 }, new float[] { 16, 0.25F, 16 }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));
        var random = new SplittableRandom(0x4ED6EL + shape * 5003L);
        float turn = random.nextInt(360);
        for (int vine = 0; vine < 2; vine++)
        {
            var tint = vine == 0 ? Tint.FEED : Tint.YIELD;
            var grown = new ArrayList<Part>();
            float side = turn + vine * 180;
            // Broad leaves at its foot, spread over half of the ground
            for (int i = -1; i <= 1; i++)
                arch(grown, i == 0 ? BROAD : WIDE, 4, around(new float[] { 8, 0, 8 }, 1.5F, side), 34 + random.nextInt(16), -4 + random.nextInt(12),
                        leafward(side + i * 58 + random.nextInt(17) - 8));
            var from = around(new float[] { 8, 0, 8 }, HEDGE_RADIUS, side);
            for (int step = 1; step <= HEDGE_VINES; step++)
            {
                float heading = side + step * HEDGE_WIND;
                var to = around(new float[] { 8, step * HEDGE_RISE, 8 }, step == HEDGE_VINES ? 0.9F : HEDGE_RADIUS, heading);
                grown.add(rod(from, to, CANE, tint, false));
                // A leaf off each bend, smaller toward the bud, the last lying out under it
                var leaf = step < 3 ? MEDIUM : SMALL;
                grown.add(leaf(leaf, 0, leaf.h(), to, step == HEDGE_VINES ? random.nextInt(9) - 14 : 28 + random.nextInt(22),
                        leafward(heading + random.nextInt(31) - 15)));
                from = to;
            }
            tinted(parts, grown, tint);
        }
        parts.add(box(new float[] { 8, HEDGE_VINES * HEDGE_RISE, 8 }, new float[] { 4, 4, 4 }, turn, 0, BUD, BUD_TOP, 0, Tint.NONE, CRYSTAL_LIGHT, true));
        return parts;
    }

    /** Adds parts grown apart, all in one tint. */
    private static void tinted(List<Part> parts, List<Part> grown, Tint tint)
    {
        for (var part : grown)
            parts.add(new Part(part.from(), part.to(), part.origin(), part.pitch(), part.yaw(), part.roll(), part.faces(), tint, part.light()));
    }

    // What a Trellis wears while a bower stands round it: two crossed panels of laths, each along a diagonal of the block

    /** How far a vine keeps off the panel it climbs, and the light its flowers and its dew give their own faces. */
    private static final float VINE_OFF   = 0.9F;
    private static final int   BOWER_LIGHT = 3;
    /** Where a vine goes along its panel from the middle, and how high, at each of its bends. */
    private static final float[][] BOWER_VINE = { { 2.5F, 0 }, { 7, 4 }, { 3.5F, 8 }, { 7.5F, 11.5F }, { 2.5F, 15 } };
    /** Where each panel's flowers open: along it, how high, and on which face. */
    private static final float[][][] BOWER_FLOWERS = { { { -6.5F, 5, 1 }, { 6, 4, -1 }, { 8.5F, 14, 1 } }, { { -6, 4.5F, -1 }, { 6.5F, 6, 1 }, { -8.5F, 14, -1 } } };

    /** A point beside one of a Trellis's panels: along it from the middle, up it, and off its face. */
    private static float[] onPanel(int panel, float along, float up, float off)
    {
        float diagonal = (float) Math.sqrt(0.5);
        float across = panel == 0 ? 1 : -1;
        return new float[] { 8 + (along + off) * diagonal, up, 8 + (along * across - off * across) * diagonal };
    }

    /** The vines that climb a bower's Trellis and the flowers open on them, one more at the crown where its panels cross, all in the bower's colour. */
    public static List<Part> bowerVines()
    {
        var parts = new ArrayList<Part>();
        var random = new SplittableRandom(0xB03E2L);
        for (int panel = 0; panel < 2; panel++)
        {
            for (int half = -1; half <= 1; half += 2)
            {
                int face = half;
                var from = onPanel(panel, BOWER_VINE[0][0] * half, 0, VINE_OFF * face);
                for (int bend = 1; bend < BOWER_VINE.length; bend++)
                {
                    // It weaves through the laths, so its bends lie on either face in turn
                    face = -face;
                    var to = onPanel(panel, BOWER_VINE[bend][0] * half, BOWER_VINE[bend][1], VINE_OFF * face);
                    parts.add(rod(from, to, VINE, Tint.FEED, false));
                    var out = onPanel(panel, 0, 0, face);
                    float heading = (float) Math.toDegrees(Math.atan2(out[2] - 8, out[0] - 8));
                    parts.add(leaf(HEART, 0, HEART.h(), to, 12 + random.nextInt(24), leafward(heading + random.nextInt(61) - 30)));
                    parts.add(leaf(LEAFLET, 0, LEAFLET.h(), onPanel(panel, (BOWER_VINE[bend][0] + 1) * half, BOWER_VINE[bend][1] - 2, VINE_OFF * -face),
                            20 + random.nextInt(30), leafward(heading + 180 + random.nextInt(61) - 30)));
                    from = to;
                }
            }
            for (var at : BOWER_FLOWERS[panel])
            {
                var foot = onPanel(panel, at[0], at[1], 1.4F * at[2]);
                var off = onPanel(panel, 0, 0, at[2]);
                blossom(parts, Frame.along(foot, new float[] { off[0] - 8, 0.35F, off[2] - 8 }, new float[] { 0, 1, 0 }), random);
            }
        }
        blossom(parts, Frame.leaning(new float[] { 8, 16, 8 }, 25, 12), random);
        return parts;
    }

    /** A flower opened along a frame: five broad petals laid back, three small ones standing inside them and the gold at its heart. */
    private static void blossom(List<Part> parts, Frame frame, SplittableRandom random)
    {
        float turn = random.nextInt(72);
        for (int i = 0; i < 5; i++)
            splayed(parts, frame, frame.at(0, i % 2 == 0 ? 0.2F : 0.5F, 0), BLOSSOM, BLOSSOM.h(), Math.toRadians(turn + i * 72 + random.nextInt(9) - 4),
                    0.32F + random.nextFloat() * 0.2F, Tint.YIELD, BOWER_LIGHT);
        for (int i = 0; i < 3; i++)
            splayed(parts, frame, frame.at(0, 0.8F, 0), BLOSSOM_IN, BLOSSOM_IN.h(), Math.toRadians(turn + 36 + i * 120), 1.1F, Tint.YIELD, BOWER_LIGHT);
        parts.add(lit(frame.course(2, 0.4F, 2, ANTHERS, ANTHERS, 0, true, false, Tint.NONE), BOWER_LIGHT));
    }

    /** One of the drops of dew a bower gathers, hung from its Trellis's rail between its flowers. */
    public static List<Part> bowerDew(int drop)
    {
        var at = onPanel(drop % 2, drop < 2 ? 4.2F : -4.2F, 0, 0);
        float yaw = drop * 47 + 20;
        var parts = new ArrayList<Part>();
        parts.add(box(new float[] { at[0], 9, at[2] }, new float[] { 3, 3, 3 }, yaw, 0, DROP, DROP, 0, Tint.NONE, CRYSTAL_LIGHT, true));
        parts.add(box(new float[] { at[0], 12, at[2] }, new float[] { 2, 1, 2 }, yaw, 0, DROP_NECK, DROP_NECK, 0, Tint.NONE, CRYSTAL_LIGHT, false));
        parts.add(box(new float[] { at[0], 13, at[2] }, new float[] { 1, 2, 1 }, yaw, 0, DROP_NECK, DROP_NECK, 0, Tint.NONE, CRYSTAL_LIGHT, false));
        return parts;
    }

    // The shoot of streaked leaves that gives a sport away, added to the plant it sprang on whatever that yields, in its own colours whatever it feeds on

    /** On a carpet: up out of its leaves, clear of the middle, where a head would stand, and taller than they are. */
    public static List<Part> oddCarpet(int shape)
    {
        var random = oddRandom(shape);
        float side = random.nextInt(360);
        var foot = around(new float[] { 8, 0, 8 }, 2.5F, side);
        var top = around(new float[] { foot[0], 7.5F, foot[2] }, 0.5F, side);
        return shoot(foot, top, 3, 52, 6, random.nextInt(360), 360, random);
    }

    /** On a stalk: jutting from its cane low down, under its fronds. */
    public static List<Part> oddStalk(int shape)
    {
        var random = oddRandom(shape);
        float side = random.nextInt(360);
        return shoot(new float[] { 8, 2, 8 }, around(new float[] { 8, 5.5F, 8 }, 3, side), 3, 46, 0, leafward(side), 130, random);
    }

    /** On the segment topping a stalk, besides the one on its cane: up through its crown, so it shows over a thicket of them. */
    public static List<Part> oddStalkTop(int shape)
    {
        var random = oddRandom(shape);
        float side = random.nextInt(360);
        return shoot(new float[] { 8, 12, 8 }, around(new float[] { 8, 24, 8 }, 1.5F, side), 3, 40, -6, random.nextInt(360), 360, random);
    }

    /** On a canopy: one sprig standing on its roof and one hanging under it, clear of a trunk's top, so it shows from above and from below. */
    public static List<Part> oddCanopy(int shape)
    {
        var random = oddRandom(shape);
        float side = 225 + random.nextInt(31) - 15;
        var under = around(new float[] { 8, 14, 8 }, 5, side);
        var parts = shoot(under, new float[] { under[0], 7.5F, under[2] }, 3, -36, -66, random.nextInt(360), 360, random);
        var over = around(new float[] { 8, 14, 8 }, 3, side + 180);
        parts.addAll(shoot(over, around(new float[] { over[0], 19, over[2] }, 1, side + 180), 3, 42, 0, random.nextInt(360), 360, random));
        return parts;
    }

    /** On a root: out of the soil beside its bulb, leaning away from it, every part off the block's axes as the rest of its growth is. */
    public static List<Part> oddRoot(int shape)
    {
        var random = oddRandom(shape);
        float side = 24 + shape * 90 + random.nextInt(20);
        var foot = around(new float[] { 8, 16, 8 }, 5, side);
        return shoot(foot, around(new float[] { foot[0], 21.5F, foot[2] }, 1, side), 3, 55, 12, 17 + random.nextInt(10), 360, random);
    }

    /** On a creeper's mat over the north wall: out from the wall, two leaves rising and two hanging, all of them broad side to the room. */
    public static List<Part> oddCreeperWall(int shape)
    {
        var random = oddRandom(shape);
        float x = 7 + random.nextInt(3);
        var foot = new float[] { x, 6, 1 };
        var end = new float[] { x + random.nextInt(3) - 1, 8, 4.5F };
        var parts = shoot(foot, end, 2, 74, 48, 180, 90, random);
        parts.addAll(shoot(foot, end, 2, -52, -78, 180, 80, random));
        return parts;
    }

    /** On a creeper's mat under a ceiling: hanging longer than its leaves. */
    public static List<Part> oddCreeperCeiling(int shape)
    {
        var random = oddRandom(shape);
        var foot = around(new float[] { 8, 15.7F, 8 }, 2, random.nextInt(360));
        return shoot(foot, new float[] { foot[0], 9, foot[2] }, 3, -28, -62, random.nextInt(360), 360, random);
    }

    private static SplittableRandom oddRandom(int shape)
    {
        return new SplittableRandom(0x5907L + shape * 6421L);
    }

    /**
     * A stem and its streaked leaves: long ones bowed from its end, spread round a way over an arc in degrees, a full turn all round it, and two small ones
     * half way along it.
     */
    private static List<Part> shoot(float[] foot, float[] end, int leaves, float lowPitch, float highPitch, float way, float arc, SplittableRandom random)
    {
        var grown = new ArrayList<Part>();
        grown.add(rod(foot, end, STREAKED_STEM, Tint.NONE, true));
        boolean round = arc >= 360;
        for (int i = 0; i < leaves; i++)
        {
            float yaw = way + (round ? i * 360F / leaves : (i / (leaves - 1F) - 0.5F) * arc) + random.nextInt(17) - 8;
            arch(grown, STREAKED, 5, end, lowPitch + random.nextInt(13) - 6, highPitch + random.nextInt(9) - 4, yaw);
        }
        var middle = new float[] { (foot[0] + end[0]) / 2, (foot[1] + end[1]) / 2, (foot[2] + end[2]) / 2 };
        for (int i = 0; i < 2; i++)
            grown.add(leaf(STREAKED_SMALL, 0, STREAKED_SMALL.h(), middle, lowPitch * 0.8F, way + (round ? 60 + i * 180 : (i - 0.5F) * arc * 0.7F)));
        var parts = new ArrayList<Part>();
        tinted(parts, grown, Tint.NONE);
        return parts;
    }

    /** The yaw that lays a leaf, its tip north unturned, toward a heading on the ground plane. */
    private static float leafward(float heading)
    {
        return -90 - heading;
    }

    /**
     * A root's growth above its soil: a nub, then a bulb's shoulder with clods of broken soil round it and a fan of arching blades from its crown, ripe a
     * pixel or two taller with more blades and what it yields on it.
     */
    public static List<Part> rootGrowth(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var random = new SplittableRandom(0xB01BL + shape * 4099L);
        var crown = new float[] { 8 + random.nextInt(3) - 1, 16, 8 + random.nextInt(3) - 1 };
        // Off the block's axes, never within ten degrees of one
        float yaw = 13 + shape * 21 + random.nextInt(6);
        // An onion: swelling from the soil to its widest a pixel up, then drawing in to a neck
        int[][] layers = stage == 0 ? new int[][] { { 2, 1 } } : stage == 1 ? new int[][] { { 4, 1 }, { 6, 1 }, { 4, 1 }, { 2, 1 } }
                : new int[][] { { 6, 1 }, { 8, 2 }, { 6, 1 }, { 4, 1 }, { 2, 1 } };
        float y = crown[1];
        for (int i = 0; i < layers.length; i++)
        {
            // A course's top shows only where the one over it is narrower
            boolean covered = i + 1 < layers.length && layers[i + 1][0] >= layers[i][0];
            bulbLayer(parts, crown, y, layers[i][0], layers[i][1], yaw, !covered);
            y += layers[i][1];
        }
        var top = new float[] { crown[0], y, crown[2] };

        if (stage >= 1)
        {
            float[][] clods = { { 2, 1, 1 }, { 1, 1, 2 }, { 2, 1, 2 } };
            int widest = 0;
            for (var layer : layers)
                widest = Math.max(widest, layer[0]);
            float reach = widest / 2F + 1.5F;
            for (int i = 0; i < clods.length; i++)
            {
                double angle = Math.toRadians(yaw + 40 + i * 120 + random.nextInt(30));
                var at = new float[] { crown[0] + (float) Math.cos(angle) * reach, crown[1], crown[2] + (float) Math.sin(angle) * reach };
                parts.add(box(at, clods[i], yaw + 17 + i * 23, 0, CLOD, CLOD, 0, Tint.NONE, 0, false));
            }
        }

        float spread = random.nextInt(360);
        switch (stage)
        {
            case 0 ->
            {
                for (int i = 0; i < 2; i++)
                    parts.add(leaf(SPROUT, 0, SPROUT.h(), top, 55, spread + i * 180));
            }
            case 1 ->
            {
                for (int i = 0; i < 3; i++)
                    arch(parts, RIBBON, 4, top, 68, 30, spread + i * 120 + random.nextInt(20));
            }
            default ->
            {
                for (int i = 0; i < 5; i++)
                    arch(parts, i % 2 == 0 ? STRAP_CROWN : STRAP, 4, top, 64 + random.nextInt(7), 12 + random.nextInt(11), spread + i * 72 + random.nextInt(16));
                // What it yields sits about its crown and shoulders, its yaw kept off the axes as the bulb's is
                if (yield == Allele.ARMED)
                    crown(parts, crown, top, new SplittableRandom(0x0B0CL + shape * 977L));
                else
                    ornaments(parts, yield, new float[][] { top }, true, yaw, new SplittableRandom(0x0B0BL + shape * 977L + seed(yield) * 31L));
            }
        }
        return parts;
    }

    /**
     * One course of a bulb, its corners clipped: a slab a pixel short on z with a pixel-deep cap on each long side, the caps' faces against the slab left
     * out, and its tops too when the course over it covers them.
     */
    private static void bulbLayer(List<Part> parts, float[] crown, float y, int width, int height, float yaw, boolean topShown)
    {
        float half = width / 2F;
        int row = (int) (BULB_SIDE.h() - (y + height - crown[1]));
        if (width < 4)
        {
            parts.add(bulbBox(crown, new float[] { crown[0] - half, y, crown[2] - half }, new float[] { crown[0] + half, y + height, crown[2] + half }, row, yaw,
                    topShown, null));
            return;
        }
        float inner = half - 1;
        parts.add(bulbBox(crown, new float[] { crown[0] - half, y, crown[2] - inner }, new float[] { crown[0] + half, y + height, crown[2] + inner }, row, yaw,
                topShown, null));
        parts.add(bulbBox(crown, new float[] { crown[0] - inner, y, crown[2] - half }, new float[] { crown[0] + inner, y + height, crown[2] - inner }, row, yaw,
                topShown, Direction.SOUTH));
        parts.add(bulbBox(crown, new float[] { crown[0] - inner, y, crown[2] + inner }, new float[] { crown[0] + inner, y + height, crown[2] + half }, row, yaw,
                topShown, Direction.NORTH));
    }

    private static Part bulbBox(float[] crown, float[] from, float[] to, int row, float yaw, boolean topShown, @org.jspecify.annotations.Nullable Direction hidden)
    {
        var faces = new EnumMap<Direction, Face>(Direction.class);
        for (var face : Direction.values())
        {
            if (face == Direction.DOWN || face == hidden || (face == Direction.UP && !topShown))
                continue;
            float width = face.getAxis() == Direction.Axis.X ? to[2] - from[2] : to[0] - from[0];
            float height = face.getAxis() == Direction.Axis.Y ? to[2] - from[2] : to[1] - from[1];
            if (face == Direction.UP)
            {
                // Tops take the crown's sheet about its middle, so every course's ring lines up with the one above it
                float u = BULB_TOP.u() + BULB_TOP.w() / 2F + (from[0] - crown[0]);
                float v = BULB_TOP.v() + BULB_TOP.h() / 2F + (from[2] - crown[2]);
                faces.put(face, new Face(BULB, u, v, u + width, v + height));
            }
            else
                faces.put(face, new Face(BULB, BULB_SIDE.u(), BULB_SIDE.v() + row, BULB_SIDE.u() + width, BULB_SIDE.v() + row + height));
        }
        return new Part(from, to, crown.clone(), 0, offAxis(yaw), 0, faces, Tint.FEED, 0);
    }

    /**
     * A stalk's segment: a cane of whole pixels up its middle, the same in every shape so a column's segments meet, ringed at a node from which fronds
     * rise and droop. The top segment's cane ends below a crown of blades rising out of it. A ripe segment hangs or sets what it yields at its node.
     */
    public static List<Part> stalk(int stage, int shape, Allele yield, boolean top)
    {
        var parts = new ArrayList<Part>();
        var random = new SplittableRandom(0x57A1CL + shape * 6151L);
        float caneTop = top ? 12 : 16;
        var faces = new EnumMap<Direction, Face>(Direction.class);
        for (var side : Direction.Plane.HORIZONTAL)
            faces.put(side, new Face(STEMS, CANE.u(), CANE.v() + 16 - caneTop, CANE.u() + 2, CANE.v() + 16));
        if (top)
            faces.put(Direction.UP, new Face(STEMS, NODE.u() + 1, NODE.v() + 1, NODE.u() + 3, NODE.v() + 3));
        parts.add(new Part(new float[] { 7, 0, 7 }, new float[] { 9, caneTop, 9 }, new float[] { 8, 0, 8 }, 0, 0, 0, faces, Tint.FEED, 0));

        float nodeY = 5 + random.nextInt(4);
        var node = new float[] { 8, nodeY, 8 };
        if (stage >= 1)
        {
            var ring = new EnumMap<Direction, Face>(Direction.class);
            for (var side : Direction.values())
                ring.put(side, side.getAxis() == Direction.Axis.Y ? new Face(STEMS, NODE.u(), NODE.v(), NODE.u() + 4, NODE.v() + 4)
                        : new Face(STEMS, NODE.u(), NODE.v(), NODE.u() + 4, NODE.v() + 1));
            parts.add(new Part(new float[] { 6, nodeY, 6 }, new float[] { 10, nodeY + 1, 10 }, node.clone(), 0, 0, 0, ring, Tint.FEED, 0));
        }
        float turn = random.nextInt(360);
        int fronds = stage == 0 ? 1 : stage == 1 ? 2 : 3;
        for (int i = 0; i < fronds; i++)
        {
            float yaw = turn + i * 360F / fronds + random.nextInt(30) - 15;
            var base = new float[] { 8, nodeY + 0.5F, 8 };
            switch (stage)
            {
                case 0 -> parts.add(leaf(RIBBON, 0, RIBBON.h(), base, 55, yaw));
                case 1 -> arch(parts, STRAP, 5, base, 45 + random.nextInt(10), -20, yaw);
                // One frond of each node carries the trim, so a column tells its feed all the way up
                default -> arch(parts, i == 0 ? FROND_CROWN : FROND, 6, base, 40 + random.nextInt(15), -25 - random.nextInt(20), yaw);
            }
        }
        if (top)
        {
            var crown = new float[] { 8, caneTop, 8 };
            int blades = stage == 0 ? 2 : stage == 1 ? 3 : 5;
            float spread = random.nextInt(360);
            for (int i = 0; i < blades; i++)
            {
                float yaw = spread + i * 360F / blades + random.nextInt(20);
                switch (stage)
                {
                    case 0 -> parts.add(leaf(RIBBON, 0, RIBBON.h(), crown, 72, yaw));
                    case 1 -> arch(parts, i == 0 ? STRAP_CROWN : STRAP, 5, crown, 50, -10, yaw);
                    // An open tuft, splaying out and bowing over the column
                    default -> arch(parts, i % 2 == 0 ? FROND_CROWN : FROND, 6, crown, (i % 2 == 0 ? 46 : 40) + random.nextInt(11), -15 - random.nextInt(21), yaw);
                }
            }
        }
        // A head at the top of its stalk leans out of the crown, over a collar of spined leaves; one the stalk has since outgrown juts from its node
        if (stage == 2 && top && yield == Allele.ARMED)
        {
            var bent = new SplittableRandom(0x57A3L + shape * 4099L);
            float yaw = bent.nextInt(360);
            float lean = 14 + bent.nextInt(12);
            var crown = new float[] { 8, caneTop, 8 };
            var foot = turn(new float[] { 8, caneTop + STALK_NECK, 8 }, crown, lean, offAxis(yaw), 0);
            parts.add(rod(crown, foot, CANE, Tint.FEED, false));
            for (int i = 0; i < 4; i++)
                parts.add(leaf(SPINED, 0, 9, foot, 12 + bent.nextInt(16), yaw + i * 90 + bent.nextInt(30)));
            burr(parts, foot, true, yaw, lean);
        }
        else if (stage == 2 && yield == Allele.ARMED)
        {
            float yaw = offAxis(turn + 60);
            burr(parts, turn(new float[] { 8, nodeY + 1, 9 }, node, 0, yaw, 0), false, yaw, 55);
        }
        else if (stage == 2)
            yieldAt(parts, yield, new float[] { 8, nodeY, 8 }, Hold.HANG, turn + 60, 1.5F, new SplittableRandom(0x57A2L + shape * 977L + seed(yield) * 31L));
        return parts;
    }

    /**
     * A creeper's mat on a wall, drawn on the north wall and turned to the others: the mat of moss laid on the wall, vines of whole pixels climbing over it
     * and heart leaves hanging off the vines, standing out from the wall, more vines and leaves as it ripens, and on a ripe one what it yields hanging
     * from them.
     */
    public static List<Part> creeperWall(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var faces = new EnumMap<Direction, Face>(Direction.class);
        var moss = "glebe_creeper_" + stage + "_" + (shape % 2);
        faces.put(Direction.SOUTH, new Face(moss, 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 0, 0.3F }, new float[] { 16, 16, 0.3F }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));

        var random = new SplittableRandom(0xC1EEL + shape * 3571L);
        int vines = stage == 0 ? 1 : stage == 1 ? 2 : 3;
        var holds = new ArrayList<float[]>();
        for (int v = 0; v < 3; v++)
        {
            // Every vine is laid whatever the stage, so each keeps its course as more of them grow
            float x = 2 + v * 5 + random.nextInt(3);
            var from = new float[] { x, 0, 1 };
            int lengths = v < vines ? (stage == 0 ? 1 : 3) : 0;
            float[] sways = { random.nextInt(7) - 3, random.nextInt(7) - 3, random.nextInt(7) - 3 };
            int leaves = stage == 0 ? 2 : stage == 1 ? 2 : 3;
            for (int segment = 0; segment < 3; segment++)
            {
                var to = new float[] { Math.clamp(from[0] + sways[segment], 1, 15), from[1] + 16 / 3F, 1 };
                if (segment < lengths)
                {
                    parts.add(rod(from, to, VINE, Tint.FEED, false));
                    for (int l = 0; l < (segment == 0 ? leaves : leaves - 1); l++)
                    {
                        float along = (l + 0.5F) / leaves;
                        // Off the vine's front, so a leaf turned aside keeps its edge clear of the wall
                        var at = new float[] { from[0] + (to[0] - from[0]) * along, from[1] + (to[1] - from[1]) * along, 2 };
                        var leaf = climbing(stage, l == 0 && (v + segment) % 2 == 0);
                        parts.add(sheet(leaf, 0, leaf.h(), at, -35 - random.nextInt(25), 180 + random.nextInt(50) - 25, Tint.FEED, 0));
                    }
                    holds.add(to.clone());
                }
                from = to;
            }
        }
        if (stage == 2 && yield == Allele.ARMED)
            coil(parts, new float[] { 8, 8, 1.5F }, new float[] { 0, 0, 1 }, 5.5F, 6, 1.25F, false, new SplittableRandom(0xC1F1L + shape * 977L));
        else if (stage == 2)
        {
            // Held at one or two points along the vines, or none, each shape its own, so a wall of them never lines up in rows
            var yieldRandom = new SplittableRandom(0xC1EFL + shape * 977L);
            int held = new int[] { 1, 2, 0, 1 }[shape % 4];
            for (int i = 0; i < held; i++)
            {
                var hold = holds.get(yieldRandom.nextInt(holds.size()));
                float drop = 1 + yieldRandom.nextInt(4);
                yieldAt(parts, yield, new float[] { hold[0] + yieldRandom.nextInt(3) - 1, hold[1] - drop, 1.5F }, Hold.JUT, 0, 1,
                        new SplittableRandom(0xC1F0L + shape * 977L + i * 13L + seed(yield) * 31L));
            }
        }
        return parts;
    }

    /** A creeper's leaf at a stage, one of the few that carry the trim or a plain one. */
    private static Sprite climbing(int stage, boolean crown)
    {
        return stage == 0 ? LEAFLET : !crown ? HEART : stage == 1 ? YOUNG_HEART : HEART_CROWN;
    }

    /**
     * A creeper's mat under a ceiling: its moss laid on the ceiling, heart leaves hung under it, and strands hanging down from it, leaved along their
     * length, longer as it ripens; on a ripe one what it yields hangs from the strands' ends.
     */
    public static List<Part> creeperCeiling(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var faces = new EnumMap<Direction, Face>(Direction.class);
        var moss = "glebe_creeper_" + stage + "_" + (shape % 2);
        faces.put(Direction.DOWN, new Face(moss, 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 15.7F, 0 }, new float[] { 16, 15.7F, 16 }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));

        var random = new SplittableRandom(0xCE11L + shape * 2357L);
        int leaves = stage == 0 ? 3 : stage == 1 ? 5 : 7;
        for (int i = 0; i < 7; i++)
        {
            var at = new float[] { 3 + random.nextInt(11), 15.4F, 3 + random.nextInt(11) };
            float pitch = -18 - random.nextInt(25);
            float yaw = random.nextInt(360);
            var leaf = climbing(stage, i % 3 == 0);
            if (i < leaves)
                parts.add(sheet(leaf, 0, leaf.h(), at, pitch, yaw, Tint.FEED, 0));
        }
        int strands = stage == 0 ? 0 : stage == 1 ? 1 : 3;
        var ends = new ArrayList<float[]>();
        for (int i = 0; i < 3; i++)
        {
            var at = new float[] { 3.5F + random.nextInt(9), 15.7F, 3.5F + random.nextInt(9) };
            float length = (stage == 1 ? 5 : 8) + random.nextInt(stage == 1 ? 3 : 7);
            if (i >= strands)
                continue;
            var end = new float[] { at[0], at[1] - length, at[2] };
            parts.add(rod(at, end, VINE, Tint.FEED, true));
            for (float down = 3; down < length - 1; down += 3.5F)
                parts.add(sheet(LEAFLET, 0, LEAFLET.h(), new float[] { at[0], at[1] - down, at[2] }, -55, random.nextInt(360), Tint.FEED, 0));
            ends.add(end);
        }
        if (stage == 2 && yield == Allele.ARMED)
            coil(parts, new float[] { 8, 14.5F, 8 }, new float[] { 0, -1, 0 }, 4.5F, 6, 1.25F, false, new SplittableRandom(0xCE13L + shape * 977L));
        else if (stage == 2)
        {
            var yieldRandom = new SplittableRandom(0xCE12L + shape * 977L + seed(yield) * 31L);
            for (int i = 0; i < 2 && i < ends.size(); i++)
                yieldAt(parts, yield, ends.get(i), Hold.HANG, random.nextInt(360), 0.5F, yieldRandom);
        }
        return parts;
    }

    /**
     * A canopy's cell: the mat of its roof with fronds spreading from two hubs over it, broad split leaves and palm fronds rising a little, then bowing
     * past the block's edges and down under it, a sparse roof sprouting, a full one ripe. A ripe cell lets aerial roots down and hangs what it yields
     * under the roof, where whoever stands below sees them.
     */
    public static List<Part> canopy(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var mat = "glebe_canopy_" + stage + "_" + (shape % 2);
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face(mat, 0, 0, 16, 16));
        faces.put(Direction.DOWN, new Face(mat, 0, 16, 16, 0));
        parts.add(new Part(new float[] { 0, 14, 0 }, new float[] { 16, 14, 16 }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));

        var random = new SplittableRandom(0xCA70L + shape * 5023L);
        for (int h = 0; h < 2; h++)
        {
            var hub = new float[] { 7 + random.nextInt(3), 14.5F + h * 0.5F, 7 + random.nextInt(3) };
            float turn = random.nextInt(360);
            int fronds = stage == 0 ? 2 : stage == 1 ? 3 : 4;
            for (int i = 0; i < 4; i++)
            {
                float yaw = turn + i * 90 + random.nextInt(30) - 15;
                float rise = 12 + random.nextInt(12);
                float bow = -28 - random.nextInt(18);
                if (i >= fronds)
                    continue;
                if (stage == 0)
                    parts.add(leaf(PALM, 4, PALM.h(), hub, 10, yaw));
                else
                    // The upper hub's carry the trim, one of them while it grows and all of them ripe
                    arch(parts, h == 1 && (stage == 2 || i == 0) ? MONSTERA_CROWN : (i + h) % 2 == 0 ? MONSTERA : PALM, 5, hub, rise, bow, yaw);
            }
        }
        if (stage == 2)
        {
            int roots = new int[] { 2, 1, 1, 0 }[shape % 4];
            for (int i = 0; i < roots; i++)
            {
                var at = new float[] { 3.5F + random.nextInt(9), 14, 3.5F + random.nextInt(9) };
                parts.add(rod(at, new float[] { at[0], 14 - 6 - random.nextInt(11), at[2] }, ROOTLET, Tint.FEED, true));
            }
            if (yield == Allele.ARMED)
                hung(parts, false, new SplittableRandom(0xCA72L + shape * 977L));
            var yieldRandom = new SplittableRandom(0xCA71L + shape * 977L + seed(yield) * 31L);
            for (int i = 0; i < 2 && yield != Allele.ARMED; i++)
                yieldAt(parts, yield, new float[] { 4.5F + yieldRandom.nextInt(8), 14, 4.5F + yieldRandom.nextInt(8) }, Hold.HANG, yieldRandom.nextInt(360),
                        1, yieldRandom);
        }
        return parts;
    }

    /**
     * What a canopy's trunk adds to its post: a ridge of bark proud of each face, and a root wound round it once a block, so the trunk, never turned, runs
     * one unbroken root up its height.
     */
    public static List<Part> trunk()
    {
        var parts = new ArrayList<Part>();
        float[][] ridges = { { 6, 4 }, { 11, 6 }, { 9, 11 }, { 4, 8 } };
        for (var ridge : ridges)
        {
            var faces = new EnumMap<Direction, Face>(Direction.class);
            for (var side : Direction.Plane.HORIZONTAL)
                faces.put(side, new Face("glebe_trunk_side", ridge[0], 0, ridge[0] + 1, 16));
            parts.add(new Part(new float[] { ridge[0], 0, ridge[1] }, new float[] { ridge[0] + 1, 16, ridge[1] + 1 }, new float[3], 0, 0, 0, faces,
                    Tint.FEED, 0));
        }
        // A turn of root a block, a quarter climbing four pixels across each face, half a pixel off the bark
        float[][] corners = { { 11.5F, 4.5F }, { 4.5F, 4.5F }, { 4.5F, 11.5F }, { 11.5F, 11.5F } };
        for (int i = 0; i < 4; i++)
        {
            var from = new float[] { corners[i][0], i * 4, corners[i][1] };
            var to = new float[] { corners[(i + 1) % 4][0], (i + 1) * 4, corners[(i + 1) % 4][1] };
            parts.add(rod(from, to, ROOTLET, Tint.FEED, false));
        }
        return parts;
    }

    /** The swelling of a trunk's top once it holds enough: courses of its bark out from the post, widest a little over their middle. */
    public static List<Part> swollenTrunk()
    {
        var parts = new ArrayList<Part>();
        // Each course's sides out from the middle, from where up to where, each in from its neighbours so no two share a plane
        float[][] courses = { { 3.75F, 2, 4 }, { 4.75F, 4, 12 }, { 4, 12, 14.5F } };
        for (int i = 0; i < courses.length; i++)
        {
            float out = courses[i][0], low = courses[i][1], high = courses[i][2];
            var faces = new EnumMap<Direction, Face>(Direction.class);
            for (var side : Direction.Plane.HORIZONTAL)
                faces.put(side, new Face("glebe_trunk_side", 8 - out, 16 - high, 8 + out, 16 - low));
            faces.put(Direction.UP, new Face("glebe_trunk_side", 8 - out, 0, 8 + out, 2 * out));
            faces.put(Direction.DOWN, new Face("glebe_trunk_side", 8 - out, 0, 8 + out, 2 * out));
            parts.add(new Part(new float[] { 8 - out, low, 8 - out }, new float[] { 8 + out, high, 8 + out }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));
        }
        return parts;
    }

    // The marks of a strain's temper, on its stems from grown on: none on a sprout, one or two grown, a few more ripe

    /** How tall a mark stands out of a bed of leaves, grown and ripe, and how far off a cane, a vine or a roof. */
    private static final int[] MARK_STANDS = { 0, 4, 6 };
    private static final int[] MARK_JUTS   = { 0, 1, 2 };

    /** How thick a Snaring strain's coils are. */
    private static final float COIL_THICK = 1;

    /** A carpet's marks, standing round its middle out of its leaves. */
    public static List<Part> carpetMarks(int stage, int shape, Tint temper)
    {
        var parts = new ArrayList<Part>();
        var random = markRandom(shape, 1);
        float turn = random.nextInt(360);
        for (int i = 0; i <= stage && stage > 0; i++)
        {
            float heading = turn + i * 120 + random.nextInt(31) - 15;
            var foot = around(new float[] { 8, 0.5F, 8 }, 4.5F + random.nextFloat(), heading);
            mark(parts, temper, Frame.leaning(foot, 90 - heading, 6 + random.nextInt(9)), MARK_STANDS[stage], random);
        }
        return parts;
    }

    /** A root's, out of the soil round its bulb. */
    public static List<Part> rootMarks(int stage, int shape, Tint temper)
    {
        var parts = new ArrayList<Part>();
        var random = markRandom(shape, 2);
        float turn = 25 + random.nextInt(40);
        for (int i = 0; i < stage; i++)
        {
            float heading = turn + i * 180 + random.nextInt(21) - 10;
            var foot = around(new float[] { 8, 16, 8 }, 6 + random.nextFloat() * 0.5F, heading);
            mark(parts, temper, Frame.leaning(foot, 90 - heading, 12 + random.nextInt(8)), MARK_STANDS[stage], random);
        }
        return parts;
    }

    /** A stalk segment's, off its cane over and under its node, between its fronds. */
    public static List<Part> stalkMarks(int stage, int shape, boolean top, Tint temper)
    {
        var parts = new ArrayList<Part>();
        // Its node and its fronds as the segment itself lays them
        var laid = new SplittableRandom(0x57A1CL + shape * 6151L);
        float node = 5 + laid.nextInt(4);
        float turn = laid.nextInt(360);
        var random = markRandom(shape, 3);
        for (int i = 0; i < stage; i++)
        {
            float heading = turn + 200 + i * 110 + random.nextInt(21) - 10;
            float height = i == 0 ? Math.min(node + 4, top ? 10 : 13) : node - 4;
            double angle = Math.toRadians(heading);
            var way = new float[] { (float) Math.cos(angle), 0.45F, (float) Math.sin(angle) };
            mark(parts, temper, Frame.along(around(new float[] { 8, height, 8 }, 1, heading), way, new float[] { 0, 1, 0 }), MARK_JUTS[stage], random);
        }
        return parts;
    }

    /** Where a creeper's marks stand on its mat, across it and up it, the second only once it is ripe. */
    private static final float[][] MAT_MARKS = { { 4.5F, 11 }, { 11, 5 } };

    /** A creeper's, off its mat on the north wall. */
    public static List<Part> creeperWallMarks(int stage, int shape, Tint temper)
    {
        var parts = new ArrayList<Part>();
        var random = markRandom(shape, 4);
        for (int i = 0; i < stage; i++)
        {
            float x = MAT_MARKS[i][0] + random.nextInt(3) - 1;
            var foot = new float[] { shape % 2 == 0 ? x : 16 - x, MAT_MARKS[i][1] + random.nextInt(3) - 1, 1 };
            mark(parts, temper, Frame.along(foot, new float[] { random.nextFloat() * 0.4F - 0.2F, 0.35F, 1 }, new float[] { 0, 1, 0 }), MARK_JUTS[stage], random);
        }
        return parts;
    }

    /** And off its mat under a ceiling. */
    public static List<Part> creeperCeilingMarks(int stage, int shape, Tint temper)
    {
        var parts = new ArrayList<Part>();
        var random = markRandom(shape, 5);
        for (int i = 0; i < stage; i++)
        {
            float x = MAT_MARKS[i][0] + random.nextInt(3) - 1;
            mark(parts, temper, hanging(new float[] { shape % 2 == 0 ? x : 16 - x, 15.5F, MAT_MARKS[i][1] + random.nextInt(3) - 1 }, random), MARK_JUTS[stage] + 1,
                    random);
        }
        return parts;
    }

    /** A canopy's, over its roof and, once ripe, one under it, in the corner across from the one a burr hangs at. */
    public static List<Part> canopyMarks(int stage, int shape, Tint temper)
    {
        var parts = new ArrayList<Part>();
        var random = markRandom(shape, 6);
        float turn = random.nextInt(360);
        for (int i = 0; i < stage; i++)
        {
            float heading = turn + i * 180 + random.nextInt(41) - 20;
            var foot = around(new float[] { 8, 14.25F, 8 }, 4.5F + random.nextFloat(), heading);
            mark(parts, temper, Frame.leaning(foot, 90 - heading, 6 + random.nextInt(9)), MARK_STANDS[stage], random);
        }
        if (stage == 2)
            mark(parts, temper, hanging(new float[] { 12 + random.nextFloat(), 13.75F, 12 + random.nextFloat() }, random), MARK_JUTS[stage] + 1, random);
        return parts;
    }

    private static SplittableRandom markRandom(int shape, int habit)
    {
        return new SplittableRandom(0x7E39E5L + shape * 6143L + habit * 389L);
    }

    /**
     * One mark, growing from a frame's foot the way it points: a clump of thorns; a tendril coiled at its end; a bell nodding from a crook, always
     * mouth down; an open blossom; a trap of two toothed lobes; or, for an addon's temper, a cluster of knobs.
     */
    static void mark(List<Part> parts, Tint temper, Frame frame, int stem, SplittableRandom random)
    {
        float turn = random.nextInt(360);
        switch (temper)
        {
            case THORNED ->
            {
                int tall = stem >= MARK_STANDS[1] ? stem + 1 : stem + 2;
                for (int i = 0; i < 3; i++)
                {
                    // Each stepped to a point from a foot twice as wide and half as tall as it is, or it reads as a peg
                    int height = i == 0 ? tall : Math.max(2, tall - 2);
                    int foot = height / 2;
                    var spike = fanned(frame, turn + i * 120, i == 0 ? 0.12F : 0.6F);
                    parts.add(spike.course(2, 0, foot, SPIKE_FOOT, SPIKE_FOOT, 0, true, false, temper));
                    parts.add(spike.course(1, foot, height - foot, MARK_SPIKE, MARK_SPIKE, 0, true, false, temper));
                }
            }
            case SNARING ->
            {
                boolean stands = stem >= MARK_STANDS[1];
                tendril(parts, temper, frame, stands ? stem : stem + 1, stem >= MARK_STANDS[2] ? COIL : SMALL_COIL, inward(frame, turn));
            }
            case SOPORIFIC -> bell(parts, temper, frame, stem, turn);
            case NOURISHING ->
            {
                parts.add(markStem(frame.foot, frame.at(0, stem, 0), temper));
                for (int i = 0; i < 5; i++)
                    splayed(parts, frame, frame.at(0, stem, 0), MARK_PETAL, MARK_PETAL.h(), Math.toRadians(turn + i * 72), 0.35F + i % 2 * 0.2F, temper, 0);
                parts.add(frame.course(2, stem, 1, MARK_HEART, MARK_HEART, 0, true, false, temper));
            }
            case HUNGRY -> trap(parts, temper, frame, Math.max(1, stem - 2), turn);
            case BROUGHT ->
            {
                parts.add(fanned(frame, turn, 0.1F).course(3, stem - 1, 3, KNOB, KNOB, 0, true, true, temper));
                for (int i = 1; i < 3; i++)
                    parts.add(fanned(frame, turn + i * 120, 0.55F).course(2, Math.max(0, stem - 2), 2, KNOB, KNOB, 0, true, true, temper));
            }
            default -> throw new IllegalArgumentException("Not a temper's mark: " + temper);
        }
    }

    /**
     * A tendril bowed away from the side it curls to, ending in a tight coil a pixel thick like a young fern's, so that it reads as one from any side and
     * from afar, where a loose one drawn as a line on a sheet is only a scribble.
     */
    private static void tendril(List<Part> parts, Tint temper, Frame frame, int stem, Sprite coil, float[] side)
    {
        var y = frame.y;
        // Its breadth lies toward the side it curls to
        var curled = Frame.along(frame.foot, y, new float[] { side[1] * y[2] - side[2] * y[1], side[2] * y[0] - side[0] * y[2], side[0] * y[1] - side[1] * y[0] });
        var bow = curled.at(-stem / 4F, stem / 2F, 0);
        parts.add(rod(frame.foot, bow, TENDRIL, temper, false));
        parts.add(rod(bow, curled.at(0, stem, 0), TENDRIL, temper, false));

        float half = coil.w() / 2F, inner = half - 1;
        var middle = new float[] { half - 0.5F, stem + inner, 0 };
        var broad = new EnumMap<Direction, Face>(Direction.class);
        broad.put(Direction.SOUTH, whole(coil, false));
        broad.put(Direction.NORTH, whole(coil, true));
        parts.add(curled.part(middle, new float[] { half, half, COIL_THICK / 2 }, broad, temper));
        // Its edges, leaving out the corners its round cuts off
        var sides = new EnumMap<Direction, Face>(Direction.class);
        var upright = new Face(COIL_SIDE.sheet(), COIL_SIDE.u(), COIL_SIDE.v(), COIL_SIDE.u() + COIL_THICK, COIL_SIDE.v() + inner * 2);
        sides.put(Direction.EAST, upright);
        sides.put(Direction.WEST, upright);
        parts.add(curled.part(middle, new float[] { half, inner, COIL_THICK / 2 }, sides, temper));
        var ends = new EnumMap<Direction, Face>(Direction.class);
        var level = new Face(COIL_TOP.sheet(), COIL_TOP.u(), COIL_TOP.v(), COIL_TOP.u() + inner * 2, COIL_TOP.v() + COIL_THICK);
        ends.put(Direction.UP, level);
        ends.put(Direction.DOWN, level);
        parts.add(curled.part(middle, new float[] { inner, half, COIL_THICK / 2 }, ends, temper));
    }

    /** A side of a frame for its mark to lean to: any for one jutting out, and for one that stands never outward, where it would reach past its block. */
    private static float[] inward(Frame frame, float turn)
    {
        double angle = Math.toRadians(turn);
        if (frame.y[1] > 0.8F)
        {
            angle = Math.atan2(frame.y[2], frame.y[0]) + Math.toRadians(90 + Math.floorMod((int) turn, 360) / 2F);
            return new float[] { (float) Math.cos(angle), 0, (float) Math.sin(angle) };
        }
        var side = new float[3];
        for (int axis = 0; axis < 3; axis++)
            side[axis] = frame.x[axis] * (float) Math.cos(angle) + frame.z[axis] * (float) Math.sin(angle);
        return side;
    }

    /** A bell hung from the end of its stem, which bends over at its top when it stands, so the bell clears it. */
    private static void bell(List<Part> parts, Tint temper, Frame frame, int stem, float turn)
    {
        boolean upright = frame.y[1] > 0.8F;
        var end = frame.at(0, stem + 1, 0);
        parts.add(markStem(frame.foot, end, temper));
        var away = new float[] { frame.y[0], 0, frame.y[2] };
        if (upright)
        {
            away = inward(frame, turn);
            var bent = new float[] { end[0] + away[0] * 2.5F, end[1] + 1, end[2] + away[2] * 2.5F };
            parts.add(markStem(end, bent, temper));
            end = bent;
        }
        var hung = Frame.along(end, new float[] { away[0] * 0.35F, -1, away[2] * 0.35F }, new float[] { 0.35F, 0.2F, 0.9F });
        parts.add(hung.course(1, 0, 1, MARK_STEM, MARK_STEM, 0, false, false, temper));
        parts.add(hung.course(3, 1, 3, BELL, BELL, 0, false, true, temper));
        parts.add(hung.course(5, 4, 1, BRIM_EDGE, BRIM, 0, true, true, temper));
    }

    /** A trap at the end of its neck, its two lobes parted, red inside and green behind. */
    private static void trap(List<Part> parts, Tint temper, Frame frame, int neck, float turn)
    {
        var hinge = frame.at(0, neck, 0);
        parts.add(markStem(frame.foot, hinge, temper));
        float across = (float) Math.cos(Math.toRadians(turn)), out = (float) Math.sin(Math.toRadians(turn));
        for (int side = -1; side <= 1; side += 2)
        {
            var in = new float[3];
            var way = new float[3];
            for (int axis = 0; axis < 3; axis++)
            {
                in[axis] = -side * (frame.x[axis] * across + frame.z[axis] * out);
                way[axis] = frame.y[axis] - in[axis] * 0.75F;
            }
            var faces = new EnumMap<Direction, Face>(Direction.class);
            faces.put(Direction.SOUTH, whole(LOBE, false));
            faces.put(Direction.NORTH, whole(LOBE_BACK, true));
            parts.add(Frame.along(hinge, way, in).part(new float[] { 0, LOBE.h() / 2F, 0 }, new float[] { LOBE.w() / 2F, LOBE.h() / 2F, 0 }, faces, temper));
        }
    }

    /** A frame from the same foot, bent off its way by a share toward an angle about it. */
    private static Frame fanned(Frame frame, float angle, float share)
    {
        double about = Math.toRadians(angle);
        var way = new float[3];
        for (int axis = 0; axis < 3; axis++)
            way[axis] = frame.y[axis] + (frame.x[axis] * (float) Math.cos(about) + frame.z[axis] * (float) Math.sin(about)) * share;
        return Frame.along(frame.foot, way, frame.z);
    }

    private static Part markStem(float[] from, float[] to, Tint temper)
    {
        return rod(from, to, MARK_STEM, temper, false);
    }

    /** All of a sprite, or its mirror image. */
    private static Face whole(Sprite sprite, boolean mirrored)
    {
        float u0 = sprite.u(), u1 = sprite.u() + sprite.w();
        return new Face(sprite.sheet(), mirrored ? u1 : u0, sprite.v(), mirrored ? u0 : u1, sprite.v() + sprite.h());
    }

    // What ripe strains yield

    /** What a yield's scatter is seeded by, its place among the yields past a fixed start, so a gene added elsewhere never moves a model. */
    private static long seed(Allele yield)
    {
        return 17 + Allele.of(Locus.YIELD).indexOf(yield);
    }

    /**
     * What a ripe strain yields, set round its hearts: hanging fruit, lanterns on stems lit by themselves, beads of sap, crystal points, hooded pods or
     * puffballs. Over a root every piece keeps the bulb's yaw, off the axes, and lies on the crown, the shoulders or the soil round them.
     */
    private static void ornaments(List<Part> parts, Allele yield, float[][] hearts, boolean root, float rootYaw, SplittableRandom random)
    {
        int clusters = root ? 1 : 2;
        for (int c = 0; c < clusters; c++)
        {
            var heart = hearts[c];
            float turn = random.nextInt(360);
            switch (yield.kind())
            {
                case FRUIT ->
                {
                    // Over a carpet the cluster is held up out of the leaves on a stem from the rosette's heart; over a root it sits on the crown
                    var centre = heart;
                    if (!root)
                    {
                        float pitch = 66 + random.nextInt(10);
                        parts.add(sheet(STEM, 3, 8, heart, pitch, turn, Tint.FEED, 0));
                        centre = turn(new float[] { heart[0], heart[1], heart[2] - 5 }, heart, pitch, turn, 0);
                        centre[1] -= 1;
                    }
                    int count = 3;
                    for (int i = 0; i < count; i++)
                    {
                        var at = around(centre, root ? 2.5F : 1.7F, turn + 40 + i * 360F / count);
                        at[1] += root ? -1 : (i == 0 ? 0.5F : 0);
                        float size = !root && i == 0 ? 4 : 3;
                        parts.add(box(at, new float[] { size, size, size }, (root ? rootYaw : 0) + random.nextInt(40) + 5, 0, SKIN, SKIN, 0, Tint.YIELD, 0,
                                !root));
                    }
                }
                case GLOW ->
                {
                    int count = root ? 2 : 1;
                    for (int i = 0; i < count; i++)
                    {
                        float yaw = turn + i * 150;
                        var base = root ? heart : around(heart, 0.5F, yaw);
                        float pitch = 76 + random.nextInt(8);
                        parts.add(sheet(STEM, 2, 8, base, pitch, yaw, Tint.FEED, 0));
                        var tip = turn(new float[] { base[0], base[1], base[2] - 6 }, base, pitch, yaw, 0);
                        parts.add(box(new float[] { tip[0], tip[1] - 0.5F, tip[2] }, new float[] { 3, i == 0 ? 4 : 3, 3 }, yaw + 9, 0, LANTERN, LANTERN, 0, Tint.YIELD,
                                LANTERN_LIGHT, true));
                    }
                }
                case SAP ->
                {
                    for (int i = 0; i < 4; i++)
                    {
                        float reach = root ? (i % 2 == 0 ? 3.5F : 2.5F) : 1.5F + random.nextFloat() * 1.5F;
                        var at = around(heart, reach, turn + i * 90 + random.nextInt(30));
                        // Over a root, on the exposed rings of the bulb's widest course and the one over it; over a carpet, on its litter
                        at[1] = root ? heart[1] - (i % 2 == 0 ? 3 : 2) : 0.25F;
                        float size = i == 0 ? 3 : i == 2 ? 2 : 1;
                        // The largest of a bed's wells up among its leaves, where it shows
                        if (!root && i == 0)
                            at[1] = 4;
                        parts.add(box(at, new float[] { size, size, size }, (root ? rootYaw : 0) + 11 + random.nextInt(30), 0, BEAD, BEAD, 0, Tint.YIELD, 0,
                                false));
                    }
                }
                case ESSENCE ->
                {
                    int count = root ? 2 : 3;
                    float[][] sizes = c == 0 ? new float[][] { { 3, 7, 3 }, { 2, 6, 2 }, { 2, 4, 2 } } : new float[][] { { 2, 6, 2 }, { 2, 4, 2 }, { 1, 3, 1 } };
                    for (int i = 0; i < count; i++)
                    {
                        float yaw = turn + i * 120;
                        var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5, yaw) : around(heart, 1, yaw);
                        // Over a bed it stands up among the leaves
                        if (!root && i < 2)
                            at[1] = 1;
                        parts.add(box(at, sizes[i], yaw + 7, 14 + random.nextInt(12), CRYSTAL, CRYSTAL, 0, Tint.YIELD, CRYSTAL_LIGHT, false));
                    }
                }
                case SHADE ->
                {
                    var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn) : around(heart, 1.5F, turn);
                    // Its mouth up over a bed's leaves, which would hide it
                    if (!root)
                        at[1] = 3;
                    float yaw = offAxis(turn + 13);
                    // The pod leans a little, and its hood with it, a cap over its mouth reaching a pixel past its front
                    parts.add(box(at, new float[] { 4, 5, 4 }, yaw, POD_LEAN, POD, POD, 1, Tint.YIELD, 0, false));
                    hood(parts, at, POD_LEAN, yaw);
                }
                case SPORES ->
                {
                    var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn) : around(heart, 1.8F, turn);
                    // Up among a bed's leaves, the widest of which would hide them
                    if (!root)
                        at[1] = 3.5F;
                    parts.add(box(at, new float[] { 4, 4, 4 }, (root ? rootYaw : 0) + 21, 0, PUFF, PUFF, 0, Tint.YIELD, 0, false));
                    var small = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn + 70) : around(heart, 2.5F, turn + 110);
                    if (!root)
                        small[1] = 2.5F;
                    parts.add(box(small, new float[] { 3, 3, 3 }, (root ? rootYaw : 0) + 37, 0, PUFF, PUFF, 0, Tint.YIELD, 0, false));
                }
                default ->
                {
                }
            }
        }
    }

    /** A pod's hood, a cap over its mouth reaching a pixel past its front, turned with the pod about its foot. */
    private static void hood(List<Part> parts, float[] foot, float pitch, float yaw)
    {
        parts.add(new Part(new float[] { foot[0] - 2.5F, foot[1] + 5, foot[2] - 3 }, new float[] { foot[0] + 2.5F, foot[1] + 6, foot[2] + 2 }, foot.clone(), pitch,
                yaw, 0, boxFaces(new float[] { 5, 1, 5 }, POD, POD, 0, true), Tint.YIELD, 0));
    }

    /** How what a strain yields is held: standing on what is under it, hanging under what is over it, or jutting out of the wall behind it, south. */
    enum Hold
    {
        STAND, HANG, JUT
    }

    /**
     * What a ripe stalk, creeper or canopy yields, held at a point: fruit and lanterns on stems, beads of sap, crystal points, pods and puffballs, a few
     * of each spread about the point, over the ground or, jutting from a wall, over the wall's face. A jutting piece keeps near its yaw, which faces out.
     */
    static void yieldAt(List<Part> parts, Allele yield, float[] at, Hold hold, float yaw, float spread, SplittableRandom random)
    {
        boolean jut = hold == Hold.JUT;
        // How a box held this way is pitched: upright, upside down, or laid out of the wall
        float pitch = switch (hold)
        {
            case STAND -> 0;
            case HANG -> 180;
            case JUT -> 90;
        };
        switch (yield.kind())
        {
            case FRUIT, GLOW ->
            {
                boolean lantern = yield == Allele.GLOW;
                int count = lantern ? 1 : 3;
                // A stem from the point, down unless it stands, and the fruit or lantern at its end
                float stemPitch = hold == Hold.STAND ? 75 : hold == Hold.HANG ? -80 : -55;
                float length = lantern ? 4 : 3;
                // A sheet's tip points north before it is turned, so one leaving a wall turns about to face out of it
                float stemYaw = jut ? yaw + 180 : yaw;
                parts.add(sheet(STEM, 0, (int) length, at, stemPitch, stemYaw, Tint.FEED, 0));
                var end = turn(new float[] { at[0], at[1], at[2] - length }, at, stemPitch, stemYaw, 0);
                for (int i = 0; i < count; i++)
                {
                    var spot = count == 1 ? end : around(end, 1.5F, yaw + i * 120);
                    float size = lantern ? 3 : (i == 0 ? 4 : 3);
                    float height = lantern ? 4 : size;
                    // Hung from its stem's end, unless it stands on it
                    if (hold != Hold.STAND)
                        spot[1] -= height - (i == 0 ? 0.5F : 1);
                    parts.add(box(spot, new float[] { size, height, size }, yaw + 9 + i * 31, 0, lantern ? LANTERN : SKIN, lantern ? LANTERN : SKIN, 0,
                            Tint.YIELD, lantern ? LANTERN_LIGHT : 0, true));
                }
            }
            case SAP ->
            {
                for (int i = 0; i < 4; i++)
                {
                    var spot = spreadAt(at, jut, spread * (0.5F + random.nextFloat()), yaw + i * 90 + random.nextInt(40));
                    spot[1] -= hold == Hold.HANG ? random.nextInt(3) : 0;
                    float size = i == 0 ? 3 : i == 2 ? 2 : 1;
                    parts.add(box(spot, new float[] { size, size, size }, yaw + random.nextInt(jut ? 30 : 60), pitch, BEAD, BEAD, 0, Tint.YIELD, 0, true));
                }
            }
            case ESSENCE ->
            {
                float[][] sizes = { { 3, 6, 3 }, { 2, 5, 2 }, { 2, 4, 2 } };
                for (int i = 0; i < 3; i++)
                {
                    var spot = spreadAt(at, jut, spread * 0.8F, yaw + i * 120);
                    float lean = (random.nextInt(2) == 0 ? 1 : -1) * (12 + random.nextInt(14));
                    parts.add(box(spot, sizes[i], yaw + (jut ? i * 25 - 25 : i * 120 + 7), pitch + lean, CRYSTAL, CRYSTAL, 0, Tint.YIELD, CRYSTAL_LIGHT,
                            true));
                }
            }
            case SHADE ->
            {
                var spot = spreadAt(at, jut, spread * 0.5F, yaw);
                parts.add(box(spot, new float[] { 4, 5, 4 }, yaw + 13, pitch + POD_LEAN, POD, POD, 1, Tint.YIELD, 0, true));
                // Its hood over its mouth, whichever way the pod is held
                hood(parts, spot, pitch + POD_LEAN, offAxis(yaw + 13));
            }
            case SPORES ->
            {
                parts.add(box(spreadAt(at, jut, spread * 0.6F, yaw), new float[] { 4, 4, 4 }, yaw + 21, pitch, PUFF, PUFF, 0, Tint.YIELD, 0, true));
                parts.add(box(spreadAt(at, jut, spread * 0.9F + 2, yaw + 110), new float[] { 3, 3, 3 }, yaw + (jut ? -17 : 37), pitch, PUFF, PUFF, 0,
                        Tint.YIELD, 0, true));
            }
            default ->
            {
            }
        }
    }

    /** A point a distance from another toward a heading in degrees, over the ground, or over a wall's face when it juts from one. */
    private static float[] spreadAt(float[] from, boolean wall, float distance, float heading)
    {
        if (!wall)
            return around(from, distance, heading);
        double angle = Math.toRadians(heading);
        return new float[] { from[0] + (float) Math.cos(angle) * distance, from[1] + (float) Math.sin(angle) * distance, from[2] };
    }

    /**
     * A rod a pixel thick from one point to another, a vine, a strand or a root, its sides taking its length of texels from a sprite's column, its ends
     * capped only when they hang free, since a vine's meet the next stretch or the stone.
     */
    static Part rod(float[] from, float[] to, Sprite sprite, Tint tint, boolean capped)
    {
        float dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float pitch = (float) Math.toDegrees(Math.acos(dy / length));
        float yaw = (float) Math.toDegrees(Math.atan2(dx, dz));
        var faces = new EnumMap<Direction, Face>(Direction.class);
        for (var side : Direction.values())
        {
            if (side.getAxis() == Direction.Axis.Y && !capped)
                continue;
            faces.put(side, side.getAxis() == Direction.Axis.Y ? new Face(sprite.sheet(), sprite.u(), sprite.v(), sprite.u() + 1, sprite.v() + 1)
                    : new Face(sprite.sheet(), sprite.u(), sprite.v(), sprite.u() + 1, sprite.v() + length));
        }
        return new Part(new float[] { from[0] - 0.5F, from[1], from[2] - 0.5F }, new float[] { from[0] + 0.5F, from[1] + length, from[2] + 0.5F }, from.clone(),
                pitch, yaw, 0, faces, tint, 0);
    }

    /** A point at a distance from another on the ground plane, toward a heading in degrees. */
    private static float[] around(float[] from, float distance, float heading)
    {
        double angle = Math.toRadians(heading);
        return new float[] { from[0] + (float) Math.cos(angle) * distance, from[1], from[2] + (float) Math.sin(angle) * distance };
    }

    // Builders

    /**
     * A leaf, or the rows of one between two of its sprite, as a sheet whose base edge lies across its origin and whose tip points north before it is
     * turned: pitched up by its pitch, then turned to its yaw. Its upper face shows the sprite tip up, its underside the same, mirrored.
     */
    static Part leaf(Sprite sprite, int fromRow, int toRow, float[] base, float pitch, float yaw)
    {
        return sheet(sprite, fromRow, toRow, base, pitch, yaw, Tint.FEED, 0);
    }

    private static Part sheet(Sprite sprite, int fromRow, int toRow, float[] base, float pitch, float yaw, Tint tint, int light)
    {
        float half = sprite.w() / 2F;
        float length = toRow - fromRow;
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face(sprite.sheet(), sprite.u(), sprite.v() + fromRow, sprite.u() + sprite.w(), sprite.v() + toRow));
        faces.put(Direction.DOWN, new Face(sprite.sheet(), sprite.u(), sprite.v() + toRow, sprite.u() + sprite.w(), sprite.v() + fromRow));
        return new Part(new float[] { base[0] - half, base[1], base[2] - length }, new float[] { base[0] + half, base[1], base[2] }, base.clone(), pitch, yaw,
                0, faces, tint, light);
    }

    /** A long leaf bent once: its lower rows pitched steeply from its base, its upper rows, from where they end, falling away flatter. */
    static void arch(List<Part> parts, Sprite sprite, int split, float[] base, float lowPitch, float highPitch, float yaw)
    {
        parts.add(leaf(sprite, split, sprite.h(), base, lowPitch, yaw));
        var bend = turn(new float[] { base[0], base[1], base[2] - (sprite.h() - split) }, base, lowPitch, yaw, 0);
        parts.add(leaf(sprite, 0, split, bend, highPitch, yaw));
    }

    /**
     * A box of whole pixels standing on a point of its foot's middle, turned there by its yaw and leaning by its pitch, each face taking its size of
     * texels from the sprites' corners, its bottom drawn only when asked.
     */
    static Part box(float[] foot, float[] size, float yaw, float pitch, Sprite side, Sprite top, int row, Tint tint, int light, boolean bottom)
    {
        var from = new float[] { foot[0] - size[0] / 2, foot[1], foot[2] - size[2] / 2 };
        var to = new float[] { foot[0] + size[0] / 2, foot[1] + size[1], foot[2] + size[2] / 2 };
        return new Part(from, to, foot.clone(), pitch, offAxis(yaw), 0, boxFaces(size, side, top, row, bottom), tint, light);
    }

    private static Map<Direction, Face> boxFaces(float[] size, Sprite side, Sprite top, int row, boolean bottom)
    {
        var faces = new EnumMap<Direction, Face>(Direction.class);
        for (var face : Direction.values())
        {
            if (face == Direction.DOWN && !bottom)
                continue;
            float width = face.getAxis() == Direction.Axis.X ? size[2] : size[0];
            float height = face.getAxis() == Direction.Axis.Y ? size[2] : size[1];
            var sprite = face.getAxis() == Direction.Axis.Y ? top : side;
            faces.put(face, new Face(sprite.sheet(), sprite.u(), sprite.v() + row, sprite.u() + width, sprite.v() + row + height));
        }
        return faces;
    }
}
