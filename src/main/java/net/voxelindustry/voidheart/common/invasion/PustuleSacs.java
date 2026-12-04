package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * The bunches of sacs a pus cluster may grow as it stands on a floor, each a cube a whole number of pixels wide so its faces keep the block's pixel scale.
 * A cluster takes one bunch at random by its place and keeps it as it grows, so its buds come up where its ripe sacs will swell: each bunch is laid out
 * ripe from a mix of sizes and a seed, its younger stages shrunk from it round the same middles, and primed swells every sac a pixel. Every layout comes
 * mirrored four ways, and a bunch's sacs and colours take one of two drawings each, so no two clusters side by side look alike. Each face shows a sac
 * face of its size from the cluster's sheet, laid out as {@code .claude/tools/breach_textures.lua} draws it. Pure, so it is unit tested.
 */
public final class PustuleSacs
{
    /**
     * A sac: its size in pixels, the corner it grows from, and which of its size's two face drawings it shows.
     */
    public record Sac(int size, float x, float y, float z, int drawing)
    {
        public float[] from()
        {
            return new float[] { x, y, z };
        }

        public float[] to()
        {
            return new float[] { x + size, y + size, z + size };
        }

        float middle(int axis)
        {
            return from()[axis] + size / 2F;
        }
    }

    /**
     * A bunch through its stages, budding to ripe, then primed, drawn in one of two palettes.
     */
    public record Bunch(List<List<Sac>> stages, List<Sac> primed, int palette)
    {
    }

    public static final int STAGES = InvasionBalance.PUSTULE_RIPE + 1;
    public static final int SHEET  = 64;
    public static final int MIN    = 2;
    public static final int MAX    = 13;

    // The mix of sizes each seeded layout swells to: one huge sac and buds, two big, an even clutch, a tower and so on
    private static final int[][] MIXES = {
            { 12, 5, 4, 3, 3, 2 }, { 11, 7, 5, 4, 3, 3 }, { 9, 8, 4, 3, 2 }, { 8, 7, 6, 4, 3 },
            { 10, 6, 5, 3, 3, 2 }, { 7, 6, 6, 5, 4, 3 }, { 12, 8, 3, 2 }, { 9, 6, 5, 5, 3 } };
    private static final float[] YOUNG_SCALE = { 0.3F, 0.5F, 0.75F };
    private static final int[]   YOUNG_KEEP  = { 2, 3, 5 };

    public static final List<Bunch> BUNCHES = generate();

    private PustuleSacs()
    {
    }

    /**
     * Where a size's face drawing sits on the sheet, in pixels: the big sizes in one row and the small in the next, each drawing its own pair of rows.
     */
    public static int[] face(int size, int drawing)
    {
        if (size < MIN || size > MAX || drawing < 0 || drawing > 1)
            throw new IllegalArgumentException("No sac face is drawn " + size + " pixels wide as drawing " + drawing);
        int top = drawing * 21;
        int[] bigAt = { 0, 13, 25, 36, 46, 55 };
        int[] smallAt = { 0, 7, 13, 18, 22, 25 };
        return size >= 8 ? new int[] { bigAt[MAX - size], top } : new int[] { smallAt[7 - size], top + 13 };
    }

    /**
     * A sac's face drawing on the sheet in model texture units, from and to.
     */
    public static float[] uv(Sac sac)
    {
        var at = face(sac.size(), sac.drawing());
        float unit = 16F / SHEET;
        return new float[] { at[0] * unit, at[1] * unit, (at[0] + sac.size()) * unit, (at[1] + sac.size()) * unit };
    }

    private static List<Bunch> generate()
    {
        var bunches = new ArrayList<Bunch>();
        for (int seed = 0; seed < MIXES.length; seed++)
        {
            var random = new Random(0x5DEECE66DL * (seed + 7));
            var ripe = ripe(MIXES[seed], random);
            var stages = new ArrayList<List<Sac>>();
            for (int stage = 0; stage < YOUNG_SCALE.length; stage++)
                stages.add(young(ripe, stage));
            stages.add(ripe);
            var primed = primed(ripe);
            for (int mirror = 0; mirror < 4; mirror++)
            {
                boolean flipX = (mirror & 1) != 0, flipZ = (mirror & 2) != 0;
                var turned = new ArrayList<List<Sac>>();
                for (var stage : stages)
                    turned.add(mirrored(stage, flipX, flipZ));
                bunches.add(new Bunch(List.copyOf(turned), mirrored(primed, flipX, flipZ), (seed + mirror) % 2));
            }
        }
        return List.copyOf(bunches);
    }

    private static List<Sac> ripe(int[] sizes, Random random)
    {
        var sacs = new ArrayList<Sac>();
        for (int size : sizes)
        {
            for (int attempt = 0; attempt < 600; attempt++)
            {
                var candidate = place(size, sacs, random);
                if (candidate != null && fits(candidate) && !swallowed(candidate, sacs) && clear(candidate, sacs))
                {
                    sacs.add(candidate);
                    break;
                }
            }
        }
        return List.copyOf(sacs);
    }

    private static Sac place(int size, List<Sac> sacs, Random random)
    {
        int drawing = random.nextInt(2);
        if (sacs.isEmpty())
        {
            float spread = (16 - size) * 0.6F;
            return new Sac(size, snap(8 - size / 2F + (random.nextFloat() - 0.5F) * spread), 0, snap(8 - size / 2F + (random.nextFloat() - 0.5F) * spread),
                    drawing);
        }
        var anchor = sacs.get(random.nextInt(sacs.size()));
        // Now and then a small sac perches on a much bigger one, sunk a pixel or two into it
        if (anchor.size() >= size + 3 && random.nextFloat() < 0.3F)
            return new Sac(size, snap(anchor.x() + random.nextFloat() * (anchor.size() - size)), snap(anchor.y() + anchor.size() - 1 - random.nextFloat()),
                    snap(anchor.z() + random.nextFloat() * (anchor.size() - size)), drawing);
        // Otherwise it swells against the anchor's side, a little into it
        double angle = random.nextDouble() * Math.PI * 2;
        float reach = (anchor.size() + size) / 2F - 0.5F - random.nextFloat() * 1.5F;
        float middleX = anchor.middle(0) + (float) Math.cos(angle) * reach;
        float middleZ = anchor.middle(2) + (float) Math.sin(angle) * reach;
        return new Sac(size, snap(middleX - size / 2F), 0, snap(middleZ - size / 2F), drawing);
    }

    /**
     * The ripe bunch shrunk round the same middles: the biggest few sacs, smaller the younger, the perched ones only once nearly ripe.
     */
    private static List<Sac> young(List<Sac> ripe, int stage)
    {
        var sacs = new ArrayList<Sac>();
        var biggest = ripe.stream().sorted(Comparator.comparingInt(Sac::size).reversed()).limit(YOUNG_KEEP[stage]).toList();
        for (var sac : biggest)
        {
            boolean perched = sac.y() > 0;
            if (perched && stage < 2)
                continue;
            int size = Math.max(MIN, Math.round(sac.size() * YOUNG_SCALE[stage]));
            float y = perched ? snap(sac.y() * YOUNG_SCALE[stage]) : 0;
            var shrunk = settle(new Sac(size, snap(sac.middle(0) - size / 2F), y, snap(sac.middle(2) - size / 2F), sac.drawing()), sacs);
            if (shrunk != null)
                sacs.add(shrunk);
        }
        return List.copyOf(sacs);
    }

    /**
     * The ripe bunch swollen taut, every sac a pixel bigger round its middle, or the ripe bunch as it is if that can't be done cleanly.
     */
    private static List<Sac> primed(List<Sac> ripe)
    {
        var sacs = new ArrayList<Sac>();
        for (var sac : ripe)
        {
            var grown = settle(new Sac(sac.size() + 1, sac.x() - 0.5F, sac.y() > 0 ? sac.y() - 0.5F : 0, sac.z() - 0.5F, sac.drawing()), sacs);
            if (grown == null)
                return ripe;
            sacs.add(grown);
        }
        return List.copyOf(sacs);
    }

    /**
     * A sac nudged into the block and a quarter pixel at a time off any face it would share with the sacs laid before it, or null if it can't be.
     */
    private static Sac settle(Sac sac, List<Sac> laid)
    {
        float x = Math.max(0, Math.min(16 - sac.size(), sac.x()));
        float y = Math.max(0, Math.min(16 - sac.size(), sac.y()));
        float z = Math.max(0, Math.min(16 - sac.size(), sac.z()));
        float[] nudges = { 0, 0.25F, -0.25F, 0.5F, -0.5F, 0.75F, -0.75F };
        for (float dx : nudges)
            for (float dz : nudges)
            {
                var moved = new Sac(sac.size(), x + dx, y, z + dz, sac.drawing());
                if (fits(moved) && clear(moved, laid))
                    return moved;
            }
        return null;
    }

    private static List<Sac> mirrored(List<Sac> sacs, boolean flipX, boolean flipZ)
    {
        var turned = new ArrayList<Sac>();
        for (var sac : sacs)
            turned.add(new Sac(sac.size(), flipX ? 16 - sac.x() - sac.size() : sac.x(), sac.y(), flipZ ? 16 - sac.z() - sac.size() : sac.z(),
                    flipX != flipZ ? 1 - sac.drawing() : sac.drawing()));
        return List.copyOf(turned);
    }

    private static float snap(float value)
    {
        return Math.round(value * 4) / 4F;
    }

    static boolean fits(Sac sac)
    {
        for (int axis = 0; axis < 3; axis++)
            if (sac.from()[axis] < 0 || sac.to()[axis] > 16)
                return false;
        return true;
    }

    private static boolean swallowed(Sac sac, List<Sac> others)
    {
        for (var other : others)
        {
            boolean inside = true;
            for (int axis = 0; axis < 3; axis++)
                inside &= sac.from()[axis] >= other.from()[axis] && sac.to()[axis] <= other.to()[axis];
            if (inside)
                return true;
        }
        return false;
    }

    /**
     * Whether a sac shares no face it shows with any other: two faces looking the same way from one plane and overlapping there flicker. Feet on the floor
     * may share it, since the block under them hides them.
     */
    static boolean clear(Sac sac, List<Sac> others)
    {
        for (var other : others)
            for (int axis = 0; axis < 3; axis++)
            {
                boolean feet = axis == 1 && sac.y() == 0 && other.y() == 0;
                if ((sac.from()[axis] == other.from()[axis] && !feet || sac.to()[axis] == other.to()[axis]) && overlap(sac, other, axis))
                    return false;
            }
        return true;
    }

    private static boolean overlap(Sac a, Sac b, int axis)
    {
        for (int other = 0; other < 3; other++)
            if (other != axis && Math.min(a.to()[other], b.to()[other]) - Math.max(a.from()[other], b.from()[other]) <= 0)
                return false;
        return true;
    }
}
