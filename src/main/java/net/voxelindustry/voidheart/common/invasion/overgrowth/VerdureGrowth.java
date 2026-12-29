package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.SplittableRandom;

/**
 * What a patch of the Verdure is drawn as: a mat over whatever it lies on, leaves twice a glebe's size arching off it over the next patches, and stems that
 * climb out of it to a crown. Every length is in pixels of a block, and each piece keeps its sheet's pixels their size. Pure, so it is unit tested.
 */
public final class VerdureGrowth
{
    /** Where a piece lies on its sheet: the strain's own of leaves, or the one of all yields and marks. */
    public enum Sprite
    {
        BROAD(0, 0, 19, 24), LESSER(19, 0, 15, 20), CROWN(34, 0, 23, 28), FROND(0, 28, 11, 32), TRIMMED_FROND(11, 28, 13, 32), YOUNG(24, 28, 11, 13),
        TRIMMED_YOUNG(35, 28, 11, 13), MAT(24, 44, 16, 16), OTHER_MAT(40, 44, 16, 16), BARK(56, 44, 8, 16),
        SKIN(0, 0), TOP(8, 0), EYE(16, 0), BURR(24, 0), CRYSTAL(32, 0), LANTERN(40, 0), POD(48, 0), BUD(56, 0),
        THORN(0, 8), COIL(8, 8), BELL(16, 8), BLOSSOM(24, 8), TRAP(32, 8), KNOB(40, 8);

        public final int u, v, wide, high;
        public final boolean leaf;

        Sprite(int u, int v, int wide, int high)
        {
            this(u, v, wide, high, true);
        }

        Sprite(int u, int v)
        {
            this(u, v, FRUIT, FRUIT, false);
        }

        Sprite(int u, int v, int wide, int high, boolean leaf)
        {
            this.u = u;
            this.v = v;
            this.wide = wide;
            this.high = high;
            this.leaf = leaf;
        }

        public boolean trimmed()
        {
            return this == CROWN || this == TRIMMED_FROND || this == TRIMMED_YOUNG;
        }
    }

    /**
     * One face, its corners counter-clockwise from its top left as seen from before it.
     *
     * @param u0    the part of its sprite it shows, in pixels of it, as are the others
     * @param foot  how bright its lower edge is, and {@code tip} its upper
     * @param tints whether it takes the colour of what the strain yields
     */
    public record Piece(Sprite sprite, float u0, float v0, float u1, float v1, Vector3f[] corners, float foot, float tip, boolean tints)
    {
        /** The same for every piece of one leaf, and hardly ever for another's: how it lies across. */
        public int of()
        {
            float x = Math.abs(corners[2].x - corners[1].x), y = Math.abs(corners[2].y - corners[1].y), z = Math.abs(corners[2].z - corners[1].z);
            return Math.round(x * 8) * 961 + Math.round(y * 8) * 31 + Math.round(z * 8);
        }
    }

    /**
     * A face of its block a patch lies on.
     *
     * @param gap  how far short of that face what it lies on stops, in pixels
     * @param thin whether that is no more than a post, on which leaves hang without a mat
     */
    public record Lie(Direction on, float gap, boolean thin)
    {
        public static Lie flat(Direction on)
        {
            return new Lie(on, 0, false);
        }
    }

    private static final int   FRUIT = 8, BLOCK = 16;
    /** How far the mat lies off what it covers. */
    private static final float MAT_OFF = 0.4F;
    /** How far any part of a patch reaches from its block's middle at the most. */
    public static final  float REACH = 40;

    /** How bright a leaf is at its foot, deep in the bed, where it bends, and at its tip, and how bright the mat is under it all. */
    private static final float DEEP = 0.5F, BENT = 0.84F, LIT = 1, BED = 0.62F;
    /** How much of a leaf's length rises before it bends. */
    private static final float BENDS = 0.42F;

    /** How steeply a leaf rises off the ground and how flat it ends, in degrees, and by how much either varies. */
    private static final float GROUND_RISES = 58, GROUND_ENDS = 8, GROUND_VARIES = 14;
    private static final float WALL_RISES = 46, WALL_ENDS = 2, WALL_VARIES = 10;
    /** How far round from straight down a leaf on a wall turns either way. */
    private static final float WALL_TURNS = 48;
    private static final float HANG_RISES = 40, HANG_ENDS = 74;
    /** One ripe patch of ground in so many has a trimmed crown over its leaves, and one in so many fronds standing out of them. */
    private static final int   CROWNED = 3, FRONDED = 5;

    /** How many leaves lie on what has fallen at most. */
    private static final int   LITTERED = 2;

    private static final float STALK = 2, TRUNK = 3, STALK_TOP = 11;
    private static final int   STALK_FRONDS = 7, TREE_LEAVES = 6;
    /** How many leaves come off each block of a stem. */
    private static final int   STALK_SHOOTS = 1, TREE_SHOOTS = 2;
    /** The most of what it yields that hangs under a crown, and how far below its leaves the lowest does. */
    private static final int   HANGS = 3, HANGS_LOW = 7;

    private VerdureGrowth()
    {
    }

    /** A patch lying on some of its block's faces. */
    public static List<Piece> patch(long seed, int stage, Collection<Lie> clings, @Nullable Sprite bears, boolean looks)
    {
        var random = new SplittableRandom(seed);
        var pieces = new ArrayList<Piece>();
        for (var on : clings)
            lie(pieces, random, stage, on, clings.size() > 1);
        if (bears != null && !clings.isEmpty())
            bear(pieces, random, clings.iterator().next(), bears, looks);
        return pieces;
    }

    /** What a patch leaves lying on the ground once it has fallen: scraps of its bed and a leaf or two, flat. */
    public static List<Piece> litter(long seed)
    {
        var random = new SplittableRandom(seed);
        var pieces = new ArrayList<Piece>();
        var out = new Vector3f(0, 1, 0);
        var up = turned(out, new Vector3f(0, 0, -1), random.nextInt(4) * 90);
        var middle = new Vector3f(8, MAT_OFF, 8);
        sheet(pieces, random.nextBoolean() ? Sprite.MAT : Sprite.OTHER_MAT, 0, 16, new Vector3f(middle).fma(-8, up), new Vector3f(middle).fma(8, up), new Vector3f(up).cross(out), BED, BED, false);
        int leaves = 1 + random.nextInt(LITTERED);
        for (int i = 0; i < leaves; i++)
        {
            var sprite = i == 0 ? Sprite.YOUNG : Sprite.LESSER;
            var along = around(out, random.nextInt(360));
            var foot = new Vector3f(8 + spread(random, 5), MAT_OFF + 0.35F * (i + 1), 8 + spread(random, 5)).fma(-sprite.high / 2F, along);
            sheet(pieces, sprite, 0, sprite.high, foot, new Vector3f(foot).fma(sprite.high, along), new Vector3f(along).cross(out), BENT, LIT, false);
        }
        return pieces;
    }

    private static void lie(List<Piece> pieces, SplittableRandom random, int stage, Lie lie, boolean several)
    {
        var on = lie.on;
        var out = on.getOpposite().step();
        var at = new Vector3f(8, 8, 8).add(new Vector3f(out).mul(-8 - lie.gap + MAT_OFF));
        if (stage > 0 && !lie.thin)
        {
            var up = turned(out, on.getAxis().isVertical() ? new Vector3f(0, 0, -1) : new Vector3f(0, 1, 0), random.nextInt(4) * 90);
            var right = new Vector3f(up).cross(out);
            sheet(pieces, random.nextBoolean() ? Sprite.MAT : Sprite.OTHER_MAT, 0, 16, new Vector3f(at).fma(-8, up), new Vector3f(at).fma(8, up), right, BED, BED, false);
        }
        int leaves = stage == 0 ? 1 : several ? 1 : 2;
        var sprite = stage == 0 ? Sprite.YOUNG : stage == 1 ? Sprite.LESSER : Sprite.BROAD;
        float heading = random.nextInt(360);
        for (int i = 0; i < leaves; i++, heading += 360F / Math.max(leaves, 2) + spread(random, 35))
            leaf(pieces, random, sprite, on, out, at, heading, 1, false);
        if (stage < 2)
            return;
        if (random.nextInt(CROWNED) == 0)
            leaf(pieces, random, Sprite.CROWN, on, out, at, heading, 1.12F, true);
        else if (on == Direction.DOWN && random.nextInt(FRONDED) == 0)
            for (int i = 0; i < 3; i++)
                arch(pieces, i == 0 ? Sprite.TRIMMED_FROND : Sprite.FROND, at, out, around(out, heading + i * 120 + spread(random, 30)),
                        new float[] { 78 + spread(random, 8), 50 + spread(random, 12), 5 }, true);
        else if (!several)
            leaf(pieces, random, Sprite.LESSER, on, out, at, heading, 1.08F, false);
    }

    /** A leaf off a face: out over the ground to any side, down a wall like a shingle, and hanging from a ceiling. */
    private static void leaf(List<Piece> pieces, SplittableRandom random, Sprite sprite, Direction on, Vector3f out, Vector3f at, float heading, float steeper, boolean behind)
    {
        var foot = new Vector3f(at);
        float rises, ends;
        Vector3f along;
        if (on == Direction.DOWN)
        {
            along = around(out, heading);
            rises = GROUND_RISES * steeper + spread(random, GROUND_VARIES);
            ends = GROUND_ENDS + spread(random, GROUND_VARIES);
            foot.fma(-spread(random, 3) - 2, along);
        }
        else if (on == Direction.UP)
        {
            along = around(out, heading);
            rises = HANG_RISES + spread(random, 12);
            ends = HANG_ENDS + spread(random, 8);
            foot.fma(spread(random, 4), along);
        }
        else
        {
            along = turned(out, new Vector3f(0, -1, 0), spread(random, WALL_TURNS));
            rises = WALL_RISES * steeper + spread(random, WALL_VARIES);
            ends = WALL_ENDS + spread(random, WALL_VARIES);
            foot.add(0, 2 + random.nextInt(6), 0).fma(spread(random, 5), new Vector3f(along).cross(out));
        }
        arch(pieces, sprite, foot, out, along, new float[] { rises, ends }, behind || on.getAxis().isVertical());
    }

    /**
     * A leaf bending over in as many parts as it is given angles, each off the surface it grows on, in degrees.
     *
     * @param behind whether it is seen from behind too
     */
    private static void arch(List<Piece> pieces, Sprite sprite, Vector3f foot, Vector3f out, Vector3f along, float[] angles, boolean behind)
    {
        var right = new Vector3f(along).cross(out);
        var from = new Vector3f(foot);
        float v = sprite.high;
        for (int i = 0; i < angles.length; i++)
        {
            float end = i == angles.length - 1 ? 0 : angles.length == 2 ? Math.round(sprite.high * (1 - BENDS)) : Math.round(sprite.high * (1 - (i + 1F) / angles.length));
            double angle = Math.toRadians(angles[i]);
            var to = new Vector3f(from).fma((v - end) * (float) Math.cos(angle), along).fma((v - end) * (float) Math.sin(angle), out);
            sheet(pieces, sprite, end, v, from, to, right, shade(v, sprite.high), shade(end, sprite.high), behind);
            from = to;
            v = end;
        }
    }

    private static float shade(float v, int high)
    {
        float up = 1 - v / high;
        return up < BENDS ? DEEP + (BENT - DEEP) * up / BENDS : BENT + (LIT - BENT) * (up - BENDS) / (1 - BENDS);
    }

    /** A strip of a sprite between two of its rows, from the middle of its foot to that of its top. */
    private static void sheet(List<Piece> pieces, Sprite sprite, float v0, float v1, Vector3f foot, Vector3f top, Vector3f right, float dark, float light, boolean behind)
    {
        float half = sprite.wide / 2F;
        var corners = new Vector3f[] { new Vector3f(top).fma(-half, right), new Vector3f(foot).fma(-half, right), new Vector3f(foot).fma(half, right), new Vector3f(top).fma(half, right) };
        pieces.add(new Piece(sprite, 0, v0, sprite.wide, v1, corners, dark, light, false));
        if (behind)
            pieces.add(new Piece(sprite, sprite.wide, v0, 0, v1, new Vector3f[] { corners[3], corners[2], corners[1], corners[0] }, dark, light, false));
    }

    /** What the strain yields, up to three of it among the leaves, the first with an eye if it looks. */
    private static void bear(List<Piece> pieces, SplittableRandom random, Lie lie, Sprite yield, boolean looks)
    {
        var on = lie.on;
        var out = on.getOpposite().step();
        int most = on == Direction.DOWN ? 1 + random.nextInt(2) : 2 + random.nextInt(2);
        float heading = random.nextInt(360);
        for (int i = 0; i < most; i++)
        {
            var way = around(out, heading + i * 360F / most);
            float off = (on == Direction.DOWN ? 9 + random.nextInt(5) : 7) - lie.gap;
            var middle = new Vector3f(8, 8, 8).fma(-8 + off, out).fma(5, way);
            fruit(pieces, random, middle, yield, looks && i == 0 ? on.getAxis().isVertical() ? way : out : null);
        }
    }

    /** One whole yield about a point, with an eye toward a side if given one. */
    private static void fruit(List<Piece> pieces, SplittableRandom random, Vector3f middle, Sprite yield, @Nullable Vector3f toward)
    {
        // Turned off the block's axes, so that its faces never lie in a leaf's or a wall's plane; one with an eye has a side to it
        double yaw = toward != null && Math.abs(toward.y) < 0.9F ? Math.atan2(toward.x, toward.z) : Math.toRadians(random.nextInt(4) * 90 + 12 + random.nextInt(66));
        float half = FRUIT / 2F;
        var up = new Vector3f(0, 1, 0);
        for (int side = 0; side < 4; side++)
        {
            double turn = yaw + side * Math.PI / 2;
            var face = new Vector3f((float) Math.sin(turn), 0, (float) Math.cos(turn));
            // A crystal is two sheets crossed, and a burr's spines are seen through one another
            var at = new Vector3f(middle).fma(yield == Sprite.CRYSTAL ? 0 : half, face);
            var right = new Vector3f(up).cross(face);
            tile(pieces, yield, at, up, right, 0.8F, 1, true);
            if (toward != null && side == 0)
                tile(pieces, Sprite.EYE, new Vector3f(middle).fma(half + 0.15F, face), up, right, 1, 1, false);
        }
        if (yield == Sprite.CRYSTAL)
            return;
        var ahead = new Vector3f((float) Math.sin(yaw), 0, (float) Math.cos(yaw));
        var cap = yield == Sprite.BURR ? yield : Sprite.TOP;
        tile(pieces, cap, new Vector3f(middle).add(0, half, 0), new Vector3f(ahead).negate(), new Vector3f(ahead).negate().cross(up), 1, 1, true);
        var down = new Vector3f(0, -1, 0);
        tile(pieces, cap, new Vector3f(middle).add(0, -half, 0), ahead, new Vector3f(ahead).cross(down), 0.7F, 0.7F, true);
    }

    private static void tile(List<Piece> pieces, Sprite sprite, Vector3f at, Vector3f up, Vector3f right, float dark, float light, boolean tints)
    {
        float half = FRUIT / 2F;
        var foot = new Vector3f(at).fma(-half, up);
        var top = new Vector3f(at).fma(half, up);
        var corners = new Vector3f[] { new Vector3f(top).fma(-half, right), new Vector3f(foot).fma(-half, right), new Vector3f(foot).fma(half, right), new Vector3f(top).fma(half, right) };
        pieces.add(new Piece(sprite, 0, 0, FRUIT, FRUIT, corners, dark, light, tints));
    }

    /**
     * A block of a stem, standing in its cell's middle.
     *
     * @param top how high it goes in its block: all of it, but for the one under a crown's leaves
     */
    public static void stem(List<Piece> pieces, long seed, VerdureSite site, float top, @Nullable Sprite mark)
    {
        var random = new SplittableRandom(seed ^ 0x57E3L);
        float half = site.tree() ? TRUNK : STALK;
        for (int side = 0; side < 4; side++)
        {
            var out = around(new Vector3f(0, 1, 0), side * 90);
            var right = new Vector3f(0, 1, 0).cross(out);
            var foot = new Vector3f(8, 0, 8).fma(half, out);
            var over = new Vector3f(8, top, 8).fma(half, out);
            pieces.add(new Piece(Sprite.BARK, 4 - half, 16 - top, 4 + half, 16, new Vector3f[] { new Vector3f(over).fma(-half, right), new Vector3f(foot).fma(-half, right),
                    new Vector3f(foot).fma(half, right), new Vector3f(over).fma(half, right) }, 0.9F, 0.9F, false));
        }
        if (top < BLOCK)
            return;
        var up = new Vector3f(0, 1, 0);
        float heading = random.nextInt(360);
        for (int i = 0; i < (site.tree() ? TREE_SHOOTS : STALK_SHOOTS); i++, heading += 180 + spread(random, 40))
        {
            var way = around(up, heading);
            arch(pieces, site.tree() ? Sprite.BROAD : Sprite.LESSER, new Vector3f(8, 2 + random.nextInt(10), 8).fma(half * 0.7F, way), up, way,
                    new float[] { 48 + spread(random, 14), -10 + spread(random, 16) }, true);
        }
        if (mark == null)
            return;
        for (int i = 0; i < 2; i++)
        {
            var out = around(new Vector3f(0, 1, 0), random.nextInt(4) * 90 + 20 + random.nextInt(50));
            var way = new Vector3f(out).mul(0.8F).add(0, 0.6F, 0);
            var right = new Vector3f(0, 1, 0).cross(out);
            var at = new Vector3f(8, 1 + i * top / 2 + random.nextInt(4), 8).fma(half * 0.8F + FRUIT / 2F * 0.8F, out).add(0, FRUIT / 2F * 0.6F, 0);
            tile(pieces, mark, at, way, right, 1, 1, false);
            tile(pieces, mark, at, way, new Vector3f(right).negate(), 1, 1, false);
        }
    }

    /** What a stem ends in: fronds arching out of its top, or on some and on every tree broad leaves lying out like an umbrella, with what it yields under them. */
    public static List<Piece> crown(long seed, VerdureSite site, @Nullable Sprite bears, boolean looks)
    {
        var random = new SplittableRandom(seed);
        var pieces = new ArrayList<Piece>();
        stem(pieces, seed, site, STALK_TOP, null);
        var up = new Vector3f(0, 1, 0);
        var top = new Vector3f(8, STALK_TOP - 1, 8);
        float heading = random.nextInt(360);
        if (site.umbrella())
            for (int i = 0; i < TREE_LEAVES; i++, heading += 360F / TREE_LEAVES)
                arch(pieces, i % 2 == 0 ? Sprite.CROWN : Sprite.BROAD, new Vector3f(top).add(0, i % 2 * 2 - 1, 0), up, around(up, heading + spread(random, 12)),
                        new float[] { 34 + spread(random, 10), -14 + spread(random, 10) }, true);
        else
            for (int i = 0; i < STALK_FRONDS; i++, heading += 360F / STALK_FRONDS)
                arch(pieces, i % 3 == 0 ? Sprite.TRIMMED_FROND : Sprite.FROND, top, up, around(up, heading + spread(random, 14)),
                        new float[] { 68 + spread(random, 12), 30 + spread(random, 14), -22 + spread(random, 16) }, true);
        if (bears != null)
            for (int i = 0, most = site.tree() ? HANGS : 1 + random.nextInt(HANGS); i < most; i++)
            {
                var way = around(up, heading + 25 + i * 120 + spread(random, 20));
                fruit(pieces, random, new Vector3f(8, STALK_TOP - 5 - random.nextInt(HANGS_LOW), 8).fma(site.tree() ? 8 : 7, way), bears, looks && i == 0 ? way : null);
            }
        return pieces;
    }

    private static float spread(SplittableRandom random, float most)
    {
        return (float) (random.nextDouble() * 2 - 1) * most;
    }

    /** A way along a surface, turned by so many degrees. */
    private static Vector3f around(Vector3f out, float heading)
    {
        return turned(out, Math.abs(out.y) > 0.5F ? new Vector3f(0, 0, 1) : new Vector3f(0, 1, 0), heading);
    }

    private static Vector3f turned(Vector3f out, Vector3f way, float degrees)
    {
        return new Vector3f(way).rotateAxis((float) Math.toRadians(degrees), out.x, out.y, out.z);
    }
}
