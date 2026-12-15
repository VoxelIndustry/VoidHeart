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
    public static final String BLADES    = "glebe_blades";
    public static final String BULB      = "glebe_bulb";
    public static final String ORNAMENTS = "glebe_ornaments";
    public static final String SOIL      = "glebe_root_dirt_top_0";

    /** A rectangle of a sheet, in texels, which `glebe_textures.lua` draws at the same place. */
    public record Sprite(String sheet, int u, int v, int w, int h)
    {
    }

    // The leaves' sheet, each leaf drawn tip up, its base on its bottom row
    public static final Sprite BROAD  = new Sprite(LEAVES, 0, 0, 9, 10);
    public static final Sprite WIDE   = new Sprite(LEAVES, 9, 0, 7, 10);
    public static final Sprite MEDIUM = new Sprite(LEAVES, 0, 10, 7, 6);
    public static final Sprite SMALL  = new Sprite(LEAVES, 7, 10, 5, 5);
    public static final Sprite SPROUT = new Sprite(LEAVES, 12, 10, 3, 3);
    // The blades' sheet: long strap leaves tip up, a stalk's drooping frond, its stem's skin and the ring at its node
    public static final Sprite STRAP  = new Sprite(BLADES, 0, 0, 3, 11);
    public static final Sprite RIBBON = new Sprite(BLADES, 3, 0, 2, 10);
    public static final Sprite FROND  = new Sprite(BLADES, 5, 0, 5, 15);
    public static final Sprite CANE   = new Sprite(BLADES, 10, 0, 2, 16);
    public static final Sprite NODE   = new Sprite(BLADES, 12, 0, 4, 4);
    // The fronds' sheet: a canopy's broad split leaf and its palm frond, a creeper's heart leaves, its vine and the aerial roots
    public static final String FRONDS   = "glebe_fronds";
    public static final Sprite MONSTERA = new Sprite(FRONDS, 0, 0, 9, 11);
    public static final Sprite PALM     = new Sprite(FRONDS, 9, 0, 5, 12);
    public static final Sprite HEART    = new Sprite(FRONDS, 0, 11, 7, 5);
    public static final Sprite LEAFLET  = new Sprite(FRONDS, 7, 11, 3, 3);
    public static final Sprite VINE     = new Sprite(FRONDS, 14, 0, 1, 16);
    public static final Sprite ROOTLET  = new Sprite(FRONDS, 15, 0, 1, 16);
    // A bulb's skin: its sides, shoulder at the top row and soil-stained foot at the bottom, and its tops, crowned in the middle
    public static final Sprite BULB_SIDE = new Sprite(BULB, 0, 0, 8, 8);
    public static final Sprite BULB_TOP  = new Sprite(BULB, 8, 0, 8, 8);
    // What ripe strains yield, drawn pale for their yield's tint
    public static final Sprite SKIN    = new Sprite(ORNAMENTS, 0, 0, 4, 4);
    public static final Sprite LANTERN = new Sprite(ORNAMENTS, 4, 0, 4, 4);
    public static final Sprite CRYSTAL = new Sprite(ORNAMENTS, 8, 0, 2, 6);
    public static final Sprite PUFF    = new Sprite(ORNAMENTS, 10, 0, 4, 4);
    public static final Sprite POD     = new Sprite(ORNAMENTS, 0, 4, 4, 5);
    public static final Sprite BEAD    = new Sprite(ORNAMENTS, 4, 4, 2, 2);
    public static final Sprite STEM    = new Sprite(ORNAMENTS, 6, 4, 1, 8);
    public static final Sprite CLOD    = new Sprite(SOIL, 0, 0, 16, 16);

    /** How far a hooded pod leans, which keeps every face of one over a root off the axes. */
    public static final float POD_LEAN = 8;

    /** How near a part over a root may turn to the block's axes, in degrees. */
    public static final float OFF_AXIS = 8;

    /** Light a lantern gives its own faces, and the faint glow of an essence crystal. */
    public static final int LANTERN_LIGHT = 15;
    public static final int CRYSTAL_LIGHT = 7;

    /** Which colour a part takes: its strain's feed, its yield, the carpet beside it for undergrowth, or its own. */
    public enum Tint
    {
        FEED(0), YIELD(1), UNDER(2), NONE(-1);

        public final int index;

        Tint(int index)
        {
            this.index = index;
        }
    }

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
     * third sprouting, then three ripe, each with steeper leaves in its middle; a ripe one shows what it yields among them.
     */
    public static List<Part> carpet(int stage, int shape, Allele yield)
    {
        var parts = new ArrayList<Part>();
        var litter = "glebe_carpet_" + stage + "_" + (shape % 2);
        var faces = new EnumMap<Direction, Face>(Direction.class);
        faces.put(Direction.UP, new Face(litter, 0, 0, 16, 16));
        parts.add(new Part(new float[] { 0, 0.25F, 0 }, new float[] { 16, 0.25F, 16 }, new float[3], 0, 0, 0, faces, Tint.FEED, 0));

        var hearts = hearts(new SplittableRandom(0x6C4A1L + shape * 7919L));
        for (int r = 0; r < hearts.length; r++)
        {
            int age = stage == 0 ? (r == 0 ? 0 : -1) : stage == 1 ? (r < 2 ? 1 : 0) : 2;
            if (age >= 0)
                rosette(parts, hearts[r], age, new SplittableRandom(0x50E77EL + shape * 131L + r * 17L));
        }
        if (stage == 2)
            ornaments(parts, yield, hearts, false, 0, new SplittableRandom(0x0A7E5L + shape * 977L + yield.ordinal() * 31L));
        return parts;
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
                var at = new float[] { 5.5F + random.nextInt(6), 0, 5.5F + random.nextInt(6) };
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

    /** A rosette of leaves round one heart, each drawn the same at every age, only more and larger as it grows. */
    private static void rosette(List<Part> parts, float[] heart, int age, SplittableRandom random)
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
                case 1 -> parts.add(leaf(MEDIUM, 0, MEDIUM.h(), heart, 30 + lifts[i] * 15, yaw));
                // Broad leaves rising from the heart, their tips bowed over
                default -> arch(parts, i % 2 == 0 ? BROAD : WIDE, 4, heart, 32 + lifts[i] * 20, -5 + droops[i] * 13, yaw);
            }
        }
        // Younger leaves stand steeper in the middle, raised on the older ones' stems
        if (age == 1)
            parts.add(leaf(SMALL, 0, SMALL.h(), new float[] { heart[0], 1, heart[2] }, 60, turn + 180 / count));
        if (age == 2)
            for (int i = 0; i < 2; i++)
                parts.add(leaf(MEDIUM, 0, MEDIUM.h(), new float[] { heart[0], 2, heart[2] }, 60 + lifts[i] * 8, turn + 45 + i * 180));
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
            rosette(rosette, heart, 1, new SplittableRandom(random.nextLong()));
            for (var part : rosette)
                parts.add(new Part(part.from(), part.to(), part.origin(), part.pitch(), part.yaw(), part.roll(), part.faces(), Tint.UNDER, part.light()));
        }
        return parts;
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
                    arch(parts, STRAP, 4, top, 64 + random.nextInt(7), 12 + random.nextInt(11), spread + i * 72 + random.nextInt(16));
                // What it yields sits about its crown and shoulders, its yaw kept off the axes as the bulb's is
                ornaments(parts, yield, new float[][] { top }, true, yaw, new SplittableRandom(0x0B0BL + shape * 977L + yield.ordinal() * 31L));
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
            faces.put(side, new Face(BLADES, CANE.u(), CANE.v() + 16 - caneTop, CANE.u() + 2, CANE.v() + 16));
        if (top)
            faces.put(Direction.UP, new Face(BLADES, NODE.u() + 1, NODE.v() + 1, NODE.u() + 3, NODE.v() + 3));
        parts.add(new Part(new float[] { 7, 0, 7 }, new float[] { 9, caneTop, 9 }, new float[] { 8, 0, 8 }, 0, 0, 0, faces, Tint.FEED, 0));

        float nodeY = 5 + random.nextInt(4);
        var node = new float[] { 8, nodeY, 8 };
        if (stage >= 1)
        {
            var ring = new EnumMap<Direction, Face>(Direction.class);
            for (var side : Direction.values())
                ring.put(side, side.getAxis() == Direction.Axis.Y ? new Face(BLADES, NODE.u(), NODE.v(), NODE.u() + 4, NODE.v() + 4)
                        : new Face(BLADES, NODE.u(), NODE.v(), NODE.u() + 4, NODE.v() + 1));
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
                default -> arch(parts, FROND, 6, base, 40 + random.nextInt(15), -25 - random.nextInt(20), yaw);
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
                    case 1 -> arch(parts, STRAP, 5, crown, 50, -10, yaw);
                    // An open tuft, splaying out and bowing over the column
                    default -> arch(parts, FROND, 6, crown, 40 + random.nextInt(11), -15 - random.nextInt(21), yaw);
                }
            }
        }
        if (stage == 2)
            yieldAt(parts, yield, new float[] { 8, nodeY, 8 }, Hold.HANG, turn + 60, 1.5F, new SplittableRandom(0x57A2L + shape * 977L + yield.ordinal() * 31L));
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
                        parts.add(sheet(stage == 0 ? LEAFLET : HEART, 0, stage == 0 ? LEAFLET.h() : HEART.h(), at, -35 - random.nextInt(25),
                                180 + random.nextInt(50) - 25, Tint.FEED, 0));
                    }
                    holds.add(to.clone());
                }
                from = to;
            }
        }
        if (stage == 2)
        {
            // Held at one or two points along the vines, or none, each shape its own, so a wall of them never lines up in rows
            var yieldRandom = new SplittableRandom(0xC1EFL + shape * 977L);
            int held = new int[] { 1, 2, 0, 1 }[shape % 4];
            for (int i = 0; i < held; i++)
            {
                var hold = holds.get(yieldRandom.nextInt(holds.size()));
                float drop = 1 + yieldRandom.nextInt(4);
                yieldAt(parts, yield, new float[] { hold[0] + yieldRandom.nextInt(3) - 1, hold[1] - drop, 1.5F }, Hold.JUT, 0, 1,
                        new SplittableRandom(0xC1F0L + shape * 977L + i * 13L + yield.ordinal() * 31L));
            }
        }
        return parts;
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
            if (i < leaves)
                parts.add(sheet(stage == 0 ? LEAFLET : HEART, 0, stage == 0 ? LEAFLET.h() : HEART.h(), at, pitch, yaw, Tint.FEED, 0));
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
        if (stage == 2)
        {
            var yieldRandom = new SplittableRandom(0xCE12L + shape * 977L + yield.ordinal() * 31L);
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
                    arch(parts, (i + h) % 2 == 0 ? MONSTERA : PALM, 5, hub, rise, bow, yaw);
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
            var yieldRandom = new SplittableRandom(0xCA71L + shape * 977L + yield.ordinal() * 31L);
            for (int i = 0; i < 2; i++)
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

    // What ripe strains yield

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
            switch (yield)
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
                        var at = around(centre, root ? 2 : 1.2F, turn + 40 + i * 360F / count);
                        at[1] += root ? -1 : (i == 0 ? 0.5F : 0);
                        float size = !root && i == 0 ? 3 : 2;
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
                        parts.add(box(new float[] { tip[0], tip[1] - 0.5F, tip[2] }, new float[] { 2, 3, 2 }, yaw + 9, 0, LANTERN, LANTERN, 0, Tint.YIELD,
                                LANTERN_LIGHT, true));
                    }
                }
                case SAP ->
                {
                    for (int i = 0; i < 4; i++)
                    {
                        float reach = root ? (i % 2 == 0 ? 3.5F : 2.5F) : 1 + random.nextFloat() * 1.5F;
                        var at = around(heart, reach, turn + i * 90 + random.nextInt(30));
                        // Over a root, on the exposed rings of the bulb's widest course and the one over it; over a carpet, on its litter
                        at[1] = root ? heart[1] - (i % 2 == 0 ? 3 : 2) : 0.25F;
                        float size = !root && i == 0 ? 2 : 1;
                        parts.add(box(at, new float[] { size, size, size }, (root ? rootYaw : 0) + 11 + random.nextInt(30), 0, BEAD, BEAD, 0, Tint.YIELD, 0,
                                false));
                    }
                }
                case ESSENCE ->
                {
                    int count = root ? 2 : 3;
                    float[][] sizes = { { 2, 5, 2 }, { 1, 4, 1 }, { 1, 3, 1 } };
                    for (int i = 0; i < count; i++)
                    {
                        float yaw = turn + i * 120;
                        var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5, yaw) : around(heart, 0.8F, yaw);
                        parts.add(box(at, sizes[i], yaw + 7, 14 + random.nextInt(12), CRYSTAL, CRYSTAL, 0, Tint.YIELD, CRYSTAL_LIGHT, false));
                    }
                }
                case SHADE ->
                {
                    var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn) : around(heart, 1.5F, turn);
                    float yaw = offAxis(turn + 13);
                    // The pod leans a little, and its hood with it, a cap over its mouth reaching a pixel past its front
                    parts.add(box(at, new float[] { 3, 4, 3 }, yaw, POD_LEAN, POD, POD, 0, Tint.YIELD, 0, false));
                    var faces = boxFaces(new float[] { 4, 1, 4 }, POD, POD, 0, true);
                    parts.add(new Part(new float[] { at[0] - 2, at[1] + 4, at[2] - 2.5F }, new float[] { at[0] + 2, at[1] + 5, at[2] + 1.5F }, at.clone(),
                            POD_LEAN, yaw, 0, faces, Tint.YIELD, 0));
                }
                case SPORES ->
                {
                    var at = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn) : around(heart, 1.8F, turn);
                    parts.add(box(at, new float[] { 3, 3, 3 }, (root ? rootYaw : 0) + 21, 0, PUFF, PUFF, 0, Tint.YIELD, 0, false));
                    var small = root ? around(new float[] { heart[0], 16, heart[2] }, 5.5F, turn + 70) : around(heart, 2.2F, turn + 110);
                    parts.add(box(small, new float[] { 2, 2, 2 }, (root ? rootYaw : 0) + 37, 0, PUFF, PUFF, 0, Tint.YIELD, 0, false));
                }
                default ->
                {
                }
            }
        }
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
    private static void yieldAt(List<Part> parts, Allele yield, float[] at, Hold hold, float yaw, float spread, SplittableRandom random)
    {
        boolean jut = hold == Hold.JUT;
        // How a box held this way is pitched: upright, upside down, or laid out of the wall
        float pitch = switch (hold)
        {
            case STAND -> 0;
            case HANG -> 180;
            case JUT -> 90;
        };
        switch (yield)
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
                    var spot = count == 1 ? end : around(end, 1, yaw + i * 120);
                    float size = lantern ? 2 : (i == 0 ? 3 : 2);
                    float height = lantern ? 3 : size;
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
                    float size = i == 0 ? 2 : 1;
                    parts.add(box(spot, new float[] { size, size, size }, yaw + random.nextInt(jut ? 30 : 60), pitch, BEAD, BEAD, 0, Tint.YIELD, 0, true));
                }
            }
            case ESSENCE ->
            {
                float[][] sizes = { { 2, 5, 2 }, { 1, 4, 1 }, { 1, 3, 1 } };
                for (int i = 0; i < 3; i++)
                {
                    var spot = spreadAt(at, jut, spread * 0.6F, yaw + i * 120);
                    float lean = (random.nextInt(2) == 0 ? 1 : -1) * (12 + random.nextInt(14));
                    parts.add(box(spot, sizes[i], yaw + (jut ? i * 25 - 25 : i * 120 + 7), pitch + lean, CRYSTAL, CRYSTAL, 0, Tint.YIELD, CRYSTAL_LIGHT,
                            true));
                }
            }
            case SHADE ->
            {
                var spot = spreadAt(at, jut, spread * 0.5F, yaw);
                parts.add(box(spot, new float[] { 3, 4, 3 }, yaw + 13, pitch + POD_LEAN, POD, POD, 0, Tint.YIELD, 0, true));
                // Its hood over its mouth, whichever way the pod is held
                var faces = boxFaces(new float[] { 4, 1, 4 }, POD, POD, 0, true);
                parts.add(new Part(new float[] { spot[0] - 2, spot[1] + 4, spot[2] - 2.5F }, new float[] { spot[0] + 2, spot[1] + 5, spot[2] + 1.5F },
                        spot.clone(), pitch + POD_LEAN, offAxis(yaw + 13), 0, faces, Tint.YIELD, 0));
            }
            case SPORES ->
            {
                parts.add(box(spreadAt(at, jut, spread * 0.6F, yaw), new float[] { 3, 3, 3 }, yaw + 21, pitch, PUFF, PUFF, 0, Tint.YIELD, 0, true));
                parts.add(box(spreadAt(at, jut, spread * 0.9F + 1.5F, yaw + 110), new float[] { 2, 2, 2 }, yaw + (jut ? -17 : 37), pitch, PUFF, PUFF, 0,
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
