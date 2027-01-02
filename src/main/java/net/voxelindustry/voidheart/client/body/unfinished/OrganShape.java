package net.voxelindustry.voidheart.client.body.unfinished;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What each organ is built of, in whole pixels of a player's model: bones hung from a part of their body, each holding a few boxes and turned from the one it
 * grows out of. The first of every chain is the rim of raw flesh it broke through.
 */
public final class OrganShape
{
    public static final int SHEET = 64;

    public enum Host
    {
        HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

        public boolean isArm()
        {
            return this == RIGHT_ARM || this == LEFT_ARM;
        }
    }

    /** What a box is made of, each a stretch of the sheet that {@code unfinished_flesh_textures.lua} draws in the same place. */
    public enum Skin
    {
        RAW(0, 0, 24, 14), HORN(24, 0, 16, 24), EAR(40, 0, 12, 17), EAR_IN(52, 0, 12, 17), CHITIN(0, 14, 24, 12), QUILL(40, 17, 8, 12), MEMBRANE(48, 17, 16, 17),
        ACID(0, 26, 16, 7), ACID_LOW(0, 33, 10, 3), SCLERA(16, 26, 12, 4), IRIS_3(28, 26, 8, 3), IRIS_2(28, 29, 6, 3), IRIS_1(34, 29, 4, 3), LID(16, 30, 12, 4),
        RAY(0, 36, 18, 10), NAPE_HEAD(18, 36, 12, 4), NAPE_BODY(18, 40, 12, 5);

        public final int u, v, wide, high;

        Skin(int u, int v, int wide, int high)
        {
            this.u = u;
            this.v = v;
            this.wide = wide;
            this.high = high;
        }
    }

    /** How a bone stirs by itself. */
    public enum Stir
    {
        NONE, EAR, QUILL, SAIL, IRIS, LID, SAC
    }

    /** A box of the sheet's {@code skin}, its corner at a place and its texels from {@code u} and {@code v}. Nothing wide, it is a sheet seen from both sides. */
    public record Box(Skin skin, float x, float y, float z, int wide, int high, int deep, int u, int v)
    {
        public boolean lit()
        {
            return skin == Skin.ACID || skin == Skin.ACID_LOW || skin == Skin.IRIS_1 || skin == Skin.IRIS_2 || skin == Skin.IRIS_3;
        }
    }

    /**
     * @param stage which turn it comes out in, the rim first at 0
     * @param sinkY how far down its own length it starts, inside what it grows out of, and {@code sinkZ} how far back
     * @param swells whether it swells to its size rather than slide out
     * @param seed  what sets it apart from others that stir as it does
     */
    public record Bone(float x, float y, float z, float xRot, float yRot, float zRot, int stage, float sinkY, float sinkZ, boolean swells, Stir stir, int seed,
                       List<Box> boxes, List<Bone> next)
    {
    }

    public record Root(Host host, Bone bone)
    {
    }

    /** How deep the caps of a chain's boxes go, over the rows that run along it. */
    private static final int   CAPS = 3;
    /** What keeps the faces of two boxes that meet out of one plane. */
    private static final float GAP = 0.03F;

    private static final Map<Organ, List<Root>> ORGANS = new EnumMap<>(Organ.class);
    private static final Map<Organ, Integer>    STAGES = new EnumMap<>(Organ.class);
    public static final  List<Root>             NAPE   = List.of(
            new Root(Host.HEAD, still(0, 0, 0, List.of(new Box(Skin.NAPE_HEAD, -2, -2, 3.64F, 4, 2, 1, 18, 36)))),
            new Root(Host.BODY, still(0, 0, 0, List.of(new Box(Skin.NAPE_BODY, -2, -0.02F, 1.42F, 4, 3, 1, 18, 40)))));

    static
    {
        ORGANS.put(Organ.HORNS, both(OrganShape::horn));
        ORGANS.put(Organ.EARS, both(OrganShape::ear));
        ORGANS.put(Organ.EYES, eyes());
        ORGANS.put(Organ.GLAND, List.of(gland()));
        ORGANS.put(Organ.QUILLS, quills());
        ORGANS.put(Organ.FINS, both(OrganShape::fins));
        ORGANS.put(Organ.HOOKED_FEET, both(OrganShape::foot));
        ORGANS.forEach((organ, roots) -> STAGES.put(organ, roots.stream().mapToInt(root -> last(root.bone())).max().orElse(0)));
    }

    private OrganShape()
    {
    }

    public static List<Root> of(Organ organ)
    {
        return ORGANS.get(organ);
    }

    /** The last turn any of its bones comes out in. */
    public static int stages(Organ organ)
    {
        return STAGES.get(organ);
    }

    private static int last(Bone bone)
    {
        return Math.max(bone.stage(), bone.next().stream().mapToInt(OrganShape::last).max().orElse(0));
    }

    private interface Sided
    {
        List<Root> of(int side);
    }

    private static List<Root> both(Sided sided)
    {
        var roots = new ArrayList<>(sided.of(-1));
        roots.addAll(sided.of(1));
        return List.copyOf(roots);
    }

    private static Bone still(float x, float y, float z, List<Box> boxes)
    {
        return new Bone(x, y, z, 0, 0, 0, 0, 0, 0, false, Stir.NONE, 0, boxes, List.of());
    }

    private static Box box(Skin skin, float x, float y, float z, int wide, int high, int deep)
    {
        return new Box(skin, x, y, z, wide, high, deep, skin.u, skin.v);
    }

    /** One link of a chain: a length, a width and how it turns from the last one. */
    private record Link(int length, int wide, float xRot, float zRot)
    {
    }

    /** Links growing out of one another along -y, whose texture runs on from root to tip. */
    private static List<Bone> chain(Skin skin, int deep, List<Link> links)
    {
        Bone outer = null;
        int beyond = 0;
        for (int i = links.size() - 1; i >= 0; i--)
        {
            var link = links.get(i);
            float from = i == 0 ? 0 : -links.get(i - 1).length(), off = GAP * (i % 3 + 1);
            int thick = deep == 0 ? link.wide() : deep;
            var boxes = new ArrayList<Box>();
            boxes.add(new Box(skin, -link.wide() / 2F, -link.length(), -thick / 2F + off, link.wide(), link.length() + 1, thick, skin.u,
                    skin.v + CAPS - thick + beyond));
            if (skin == Skin.EAR && link.wide() > 2)
                boxes.add(new Box(Skin.EAR_IN, 1 - link.wide() / 2F, -link.length() + GAP, -thick / 2F - 0.3F - off, link.wide() - 2, link.length() + 1, 1,
                        Skin.EAR_IN.u, Skin.EAR_IN.v + CAPS - 1 + beyond));
            outer = new Bone(0, from, 0, link.xRot(), 0, link.zRot(), i + 1, link.length(), 0, false, Stir.NONE, i, List.copyOf(boxes),
                    outer == null ? List.of() : List.of(outer));
            beyond += link.length();
        }
        return List.of(outer);
    }

    private static List<Root> horn(int side)
    {
        var links = List.of(new Link(3, 3, -0.15F, side * 0.75F), new Link(4, 2, 0.1F, side * -0.35F), new Link(4, 2, 0.12F, side * -0.45F),
                new Link(3, 1, 0.05F, side * -0.3F), new Link(2, 1, 0, side * -0.15F));
        return List.of(new Root(Host.HEAD, new Bone(side * 3, -7.4F, -1, 0, 0, 0, 0, 2, 0, false, Stir.NONE, 0,
                List.of(box(Skin.RAW, -2, -1.2F, -2, 4, 2, 4)), chain(Skin.HORN, 0, links))));
    }

    private static List<Root> ear(int side)
    {
        var links = List.of(new Link(3, 3, 0, 0), new Link(3, 4, 0, side * 0.05F), new Link(3, 4, 0, side * -0.12F),
                new Link(2, 3, 0, side * -0.16F), new Link(2, 1, 0, side * -0.1F));
        return List.of(new Root(Host.HEAD, new Bone(side * 3.7F, -4.6F, 0.4F, -0.12F, side * -0.3F, side * 0.62F, 0, 2, 0, false, Stir.EAR, side,
                List.of(box(Skin.RAW, -2, -1.4F, -1, 4, 2, 2)), chain(Skin.EAR, 1, links))));
    }

    /** An eye as wide as it is told, looking along -z, two pixels high: its rim, the white of it, the iris that slides over that and the lid that shuts. */
    private static Root eye(Host host, float x, float y, float z, float yRot, int wide, float proud, int seed)
    {
        var iris = wide > 3 ? Skin.IRIS_3 : wide > 2 ? Skin.IRIS_2 : Skin.IRIS_1;
        int across = Math.max(1, wide - 1);
        var open = new Bone(0, 0, 0, 0, 0, 0, 2, 0, 1, false, Stir.IRIS, seed, List.of(box(iris, -wide / 2F, -1, -proud - 0.25F, across, 2, 1)), List.of());
        var lid = new Bone(0, 0, 0, 0, 0, 0, 1, 0, 1, false, Stir.LID, seed, List.of(box(Skin.LID, -wide / 2F, -1, -proud - 0.35F, wide, 2, 1)), List.of());
        var white = new Bone(0, 0, 0, 0, 0, 0, 1, 0, 1, false, Stir.NONE, seed,
                List.of(box(Skin.SCLERA, -wide / 2F, -1, -proud - 0.15F, wide, 2, 1)), List.of(open, lid));
        return new Root(host, new Bone(x, y, z, 0, yRot, 0, 0, 0, 1, false, Stir.NONE, seed,
                List.of(box(Skin.RAW, -wide / 2F - 1, -2, -proud, wide + 2, 4, 1)), List.of(white)));
    }

    private static List<Root> eyes()
    {
        float right = Mth.HALF_PI, left = -Mth.HALF_PI, back = Mth.PI;
        return List.of(eye(Host.HEAD, 0, -6.6F, -4, 0, 4, 0.6F, 1), eye(Host.HEAD, -4, -5.4F, -1, right, 3, 0.6F, 2),
                eye(Host.HEAD, 4, -4.4F, 0.4F, left, 3, 0.6F, 3), eye(Host.HEAD, 1.4F, -5.8F, 4, back, 3, 0.6F, 4), eye(Host.HEAD, -2, -3.9F, 4, back, 2, 0.66F, 5),
                eye(Host.BODY, 1.5F, 2.4F, -2, 0, 3, 0.35F, 6), eye(Host.LEFT_ARM, 3, 1, 0, left, 2, 0.35F, 7));
    }

    private static Root gland()
    {
        var low = new Bone(0, 4, 0, 0, 0, 0, 2, -2, 0, false, Stir.NONE, 1, List.of(box(Skin.ACID_LOW, -1.5F, 0, -2.9F, 3, 1, 2)), List.of());
        var sac = new Bone(0, 0.2F, 0, 0, 0, 0, 1, 0, 0, true, Stir.SAC, 0, List.of(box(Skin.ACID, -2.5F, 0, -3.4F, 5, 4, 3)), List.of(low));
        return new Root(Host.BODY, new Bone(0, 0.2F, -2, 0.05F, 0, 0, 0, 0, 1, false, Stir.NONE, 0,
                List.of(box(Skin.RAW, -3.5F, -0.4F, -1, 7, 2, 2)), List.of(sac)));
    }

    private static Root quill(Host host, float x, float y, float z, float xRot, float zRot, int first, int second, int seed)
    {
        var links = List.of(new Link(first, 1, 0, 0), new Link(second, 1, 0.12F, 0.04F));
        return new Root(host, new Bone(x, y, z, xRot, 0, zRot, 0, 1, 0, false, Stir.QUILL, seed, List.of(box(Skin.RAW, -1, -0.7F, -1, 2, 1, 2)),
                chain(Skin.QUILL, 0, links)));
    }

    private static List<Root> quills()
    {
        var roots = new ArrayList<Root>();
        float[] rows = {1.2F, 3.9F, 6.6F, 9};
        int[][] lengths = {{3, 3}, {3, 2}, {2, 2}, {2, 1}};
        float[] columns = {-3, -1.3F, 1.3F, 3};
        for (int row = 0; row < rows.length; row++)
            for (int column = 0; column < columns.length; column++)
            {
                int seed = row * columns.length + column;
                float strays = Mth.frac(seed * 0.618F) - 0.5F;
                roots.add(quill(Host.BODY, columns[column], rows[row] + strays * 0.8F, 1.8F, -0.95F - rows[row] * 0.05F, columns[column] * 0.07F + strays * 0.25F,
                        lengths[row][0], lengths[row][1], seed));
            }
        float[] down = {4, 6.4F, 8.6F};
        for (int side : new int[]{-1, 1})
            for (int row = 0; row < down.length; row++)
                roots.add(quill(side < 0 ? Host.RIGHT_ARM : Host.LEFT_ARM, side * 2.8F, down[row], 0.8F, -0.5F, side * 1.05F, 2, row == 0 ? 2 : 1, 20 + row));
        return List.copyOf(roots);
    }

    /** A sail standing out along +z from its edge at z 0: a ray every third row and the skin between them. */
    private static Root sail(Host host, float x, float y, float z, float yRot, int rows, float deep, int seed)
    {
        var boxes = new ArrayList<Box>();
        int[] reach = new int[rows];
        for (int row = 0; row < rows; row++)
        {
            float along = row / (rows - 1F);
            reach[row] = Math.max(1, Math.round(deep * (0.3F + 0.7F * (float) Math.pow(Math.sin(Math.PI * (0.1 + (1 - along) * 0.62)), 1.3))));
        }
        for (int row = 0; row < rows; row++)
        {
            int deepness = reach[row] + (row % 3 == 0 ? 1 : 0);
            if (row % 3 == 0)
                boxes.add(new Box(Skin.RAY, -0.5F, row, 0, 1, 1, deepness, Skin.RAY.u, Skin.RAY.v));
            else
                boxes.add(new Box(Skin.MEMBRANE, 0, row, 0, 0, 1, deepness, Skin.MEMBRANE.u, Skin.MEMBRANE.v + 7 - deepness + row % 9));
        }
        int longest = Arrays.stream(reach).max().orElse(1) + 1;
        var skin = new Bone(0, 0, 0, 0, 0, 0, 1, 0, -longest, false, Stir.NONE, seed, List.copyOf(boxes), List.of());
        return new Root(host, new Bone(x, y, z, 0, yRot, 0, 0, 0, -1, false, Stir.SAIL, seed,
                List.of(box(Skin.RAW, -1, -0.5F, 0.6F, 2, rows + 1, 1)), List.of(skin)));
    }

    private static List<Root> fins(int side)
    {
        boolean right = side < 0;
        return List.of(sail(right ? Host.RIGHT_ARM : Host.LEFT_ARM, side * 2.1F, 1.3F, 1.7F, side * 1.2F, 9, 7, 1),
                sail(right ? Host.RIGHT_LEG : Host.LEFT_LEG, side * 1.2F, 3.4F, 1.7F, side * 1.05F, 7, 6, 2),
                sail(Host.HEAD, side * 3.5F, -6.8F, 0.4F, side * 1.2F, 7, 5, 3));
    }

    private static List<Root> foot(int side)
    {
        float aside = side * GAP;
        var next = new ArrayList<Bone>();
        for (boolean outer : new boolean[]{true, false})
        {
            var tip = new Bone(0, 0.1F, -2.7F, 0.6F, 0, 0, 4, 0, 2, false, Stir.NONE, 0,
                    List.of(new Box(Skin.HORN, -0.5F + GAP, GAP, -2, 1, 1, 2, 24, 0)), List.of());
            var claw = new Bone(0, -0.3F, -2.4F, 0.35F, 0, 0, 3, 0, 3, false, Stir.NONE, 0,
                    List.of(new Box(Skin.HORN, -0.5F, 0, -3, 1, 1, 3, 24, 4)), List.of(tip));
            next.add(new Bone(side * (outer ? 1.6F : -0.8F), 1.2F + aside, -2.1F, 0, outer ? side * -0.2F : 0, 0, 2, 0, 2.6F, false, Stir.NONE, 0,
                    List.of(box(Skin.CHITIN, -1 + aside, outer ? -0.6F : -0.6F + GAP, -2.6F, 2, 2, 3)), List.of(claw)));
        }
        var spur = new Bone(0, 0.2F, 1.6F, -0.75F, 0, 0, 4, 0, -2, false, Stir.NONE, 0,
                List.of(new Box(Skin.HORN, -0.5F, -0.5F, 0, 1, 1, 2, 24, 0)), List.of());
        next.add(new Bone(0, 1.4F, 2.2F, 0, 0, 0, 3, 0, -1.8F, false, Stir.NONE, 0, List.of(box(Skin.CHITIN, -1, -0.6F, -0.2F, 2, 2, 2)), List.of(spur)));
        next.add(new Bone(0, -2.4F, -2.7F, 0, 0, 0, 2, 0, 1, false, Stir.NONE, 0, List.of(box(Skin.CHITIN, -1.5F, 0, 0, 3, 2, 1)), List.of()));
        var shoe = new Bone(aside, 8.05F + aside, aside, 0, 0, 0, 1, 0, 0, true, Stir.NONE, 0,
                List.of(box(Skin.CHITIN, -2.5F, 0, -2.5F, 5, 4, 5)), List.copyOf(next));
        return List.of(new Root(side < 0 ? Host.RIGHT_LEG : Host.LEFT_LEG, new Bone(0, 0, 0, 0, 0, 0, 0, 0, 0, true, Stir.NONE, 0,
                List.of(new Box(Skin.RAW, -2.5F + aside * 2, 7.1F + aside, -2.5F + aside * 2, 5, 1, 5, 0, 0)), List.of(shoe))));
    }
}
