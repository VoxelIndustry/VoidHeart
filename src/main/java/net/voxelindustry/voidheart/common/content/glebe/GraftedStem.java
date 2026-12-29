package net.voxelindustry.voidheart.common.content.glebe;

import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Frame;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Part;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Sprite;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFoliage.Tint;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * What a strain sends up out of the nape of a creature it has taken, in pixels from where it is rooted. It is built of the same leaves, bark and marks as the
 * strain's own growth, so a taken creature can be told by the glebe that took it, and each habit has its own outline: a stalk's cane, a carpet's mantle of
 * leaves over a stub, a creeper's vine reaching out ahead like a lure, a root's stump and bare limbs, a canopy's little tree. It ends where its bud turns.
 */
public final class GraftedStem
{
    /** How many ways a plant of one strain may grow, which its host's seed picks among. */
    public static final int VARIATIONS = 8;

    /** Each of a stalk's joints' height, how far ahead of its root it lies and how much of the stem's sway it takes. */
    private static final float[][] CANE_JOINTS = { { 0, 0, 0 }, { 5, -1.5F, 0.2F }, { 10, -3, 0.8F }, { 15, -2.5F, 1 }, { 19, 0.5F, 0.7F } };

    /** The same of a creeper's vine, on a back and on a nape, whose host's head it must climb over. */
    private static final float[][] VINE_JOINTS         = { { 0, 0, 0 }, { 6, -2.5F, 0.5F }, { 12, -1, 1 }, { 16, 4, 0.8F }, { 16.5F, 10, 0.3F }, { 12.5F, 14, 0 } };
    private static final float[][] VINE_JOINTS_UPRIGHT = { { 0, 0, 0 }, { 8, -4, 0.5F }, { 16, -4, 1 }, { 21, 1.5F, 0.8F }, { 21, 9, 0.3F }, { 16, 14, 0 } };

    /** How far a joint may stand to one side, and how far each stretch runs into the next so that no gap opens where they bend. */
    private static final int   SWAY = 3;
    private static final float LAP  = 0.4F;

    /** The joint a stalk's fronds rise from, and the one a lone small leaf does. */
    private static final int FRONDED = 2;
    private static final int LEAVED  = 1;

    /** Where along a stretch its mark stands, and how long the marks' own stems are, on a cane and on a vine, in pixels. */
    private static final float[] MARKED     = { 0.75F, 0.55F, 0.35F, 0.45F, 0.5F };
    private static final int     MARK_SIZE  = 4;
    private static final int     SMALL_MARK = 2;

    /** How far its host's hide lies over where it is rooted, in pixels. */
    private static final float HIDE = 0.5F;

    /** How far over the hide a lantern or a fruit sits among a mantle's leaves. */
    private static final float SEAT = 1.25F;

    private static final Sprite BARK      = new Sprite("glebe_trunk_side", 0, 0, 5, 16);
    private static final Sprite LIMB_BARK = new Sprite("glebe_trunk_side", 5, 0, 2, 16);
    private static final Sprite CUT_WOOD  = new Sprite("glebe_trunk_end", 5, 5, 5, 5);

    /**
     * What it grows on.
     *
     * @param half    half the width of its host's back, and {@code behind} how far that back runs on behind where it is rooted, in pixels
     * @param back    how much further back than a cow's it bends, in pixels, to clear its host's head
     * @param upright whether its host stands upright, its back a wall and its head over it
     */
    public record Perch(float half, float behind, float back, boolean upright)
    {
    }

    /**
     * How it moves.
     *
     * @param sways     how much of a stalk's sway it takes, {@code lashes} how much of its lean as it strikes
     * @param stretches how much longer it grows at the height of a strike, as a share
     */
    public record Manner(float sways, float lashes, float stretches)
    {
    }

    /**
     * @param bed  what lies on its host's hide and stays there, up out of the hide on y and toward the host's head on z
     * @param stem what stands out of it and moves, up on y and ahead of the host on z
     * @param hung what its strain yields that hangs off it
     * @param tip  where its bud turns, the end of the stem
     */
    public record Grown(List<Part> bed, List<Part> stem, List<Hung> hung, float[] tip, Manner manner)
    {
    }

    /**
     * Something the plant bears, hanging straight down and swinging whichever way what holds it lies.
     *
     * @param at    where it hangs from, up on y and ahead of the host on z, its own parts lying about that
     * @param stays whether it hangs off the bed rather than the stem
     */
    public record Hung(float[] at, List<Part> parts, boolean stays)
    {
    }

    private final List<Part>       bed  = new ArrayList<>();
    private final List<Part>       stem = new ArrayList<>();
    private final List<Hung>       hung = new ArrayList<>();
    private final SplittableRandom random;
    private final Perch            perch;
    /** What it bears, and what that is drawn from, apart so that a strain grows the same whatever it bears. */
    private final Allele           yield;
    private final SplittableRandom bearing;
    /** The side it leans to. */
    private final int side;

    private GraftedStem(Allele habit, Allele yield, int variation, Perch perch)
    {
        this.perch = perch;
        // Every addon's is shown as a Spores strain's puffballs, as its cells are
        this.yield = yield.kind() == null ? Allele.SPORES : yield;
        bearing = new SplittableRandom(0x7E1DL + variation * 6151L);
        random = new SplittableRandom(0x6AF7EDL + variation * 7331L + (habit == Allele.STALK ? 0 : habit.name().hashCode() * 131L));
        side = variation % 2 == 0 ? 1 : -1;
    }

    /** @param temper the strain's temper, whose marks it shows */
    public static Grown grow(Allele habit, Allele temper, Allele yield, int variation, Perch perch)
    {
        var grown = new GraftedStem(habit, yield, variation, perch);
        var marks = Tint.of(temper);
        return switch (habit.kind())
        {
            case CARPET -> grown.carpet(marks);
            case CREEPER -> grown.creeper(marks);
            case ROOT -> grown.root(marks);
            case CANOPY -> grown.canopy(marks);
            case null, default -> grown.stalk(marks);
        };
    }

    // The habits

    /** A cane bent back off its host, then over it, fronds falling from its middle. */
    private Grown stalk(Tint marks)
    {
        var joints = swayed(CANE_JOINTS);
        for (int i = 0; i < joints.length - 1; i++)
        {
            var frame = stretch(stem, joints[i], joints[i + 1], 2, GlebeFoliage.CANE, i * 3);
            if (i > 0)
                node(frame);
        }
        // Leaves point behind the host before they are turned, and fall to either side of it, never over its face
        float turn = random.nextInt(30) - 15;
        GlebeFoliage.arch(stem, GlebeFoliage.FROND_CROWN, 7, joints[FRONDED], 38 + random.nextInt(12), -30 - random.nextInt(15), 68 + turn);
        GlebeFoliage.arch(stem, GlebeFoliage.FROND, 7, joints[FRONDED], 28 + random.nextInt(12), -38 - random.nextInt(15), -74 + turn);
        GlebeFoliage.arch(stem, GlebeFoliage.STRAP, 5, joints[LEAVED], 30, -35, (random.nextBoolean() ? 115 : -115) + turn);
        mark(marks, joints, 0, 0.75F, MARK_SIZE);
        bears(joints[FRONDED], new float[] { side * 3, 0.5F, 1 });
        bears(joints[FRONDED + 1], new float[] { -side * 3, 0.5F, -1.5F });
        return grown(joints, new Manner(1, 1, 0));
    }

    /** A bed of broad leaves mantling its host's back and falling over its flanks, its bud low among them on a stub: over an upright one's shoulder. */
    private Grown carpet(Tint marks)
    {
        var joints = perch.upright ? new float[][] { { 0, 0, 0 }, { side * 3.5F, 4, -3 }, { side * 7.5F, 7, -1.5F } }
                : new float[][] { { 0, 0, 0 }, { side * 0.8F, 4, -1.5F }, { side * 0.4F, 8.5F, 0.5F } };
        for (int i = 0; i < joints.length - 1; i++)
        {
            var frame = stretch(stem, joints[i], joints[i + 1], 2, GlebeFoliage.CANE, i * 5);
            if (i > 0)
                node(frame);
        }
        if (perch.upright)
            cloak();
        else
            mantle();
        mark(marks, joints, 0, 0.75F, SMALL_MARK);
        // Its marks stand in the bed too, as they do in a carpet's on the ground
        if (marks != null)
        {
            for (int i = 0; i < 2; i++)
            {
                var foot = new float[] { (i == 0 ? side : -side) * perch.half * 0.45F, HIDE + 0.5F, -perch.behind * (0.35F + 0.3F * i) };
                GlebeFoliage.mark(bed, marks, Frame.leaning(foot, random.nextInt(360), 10 + random.nextInt(12)), MARK_SIZE, random);
            }
        }
        for (int i = 0; i < 2; i++)
        {
            int way = i == 0 ? -side : side;
            if (perch.upright)
                // Off the cloak, clear of the leaves over it
                hangs(new float[] { way * 2.2F, -2 - i * 4, -4 }, true);
            else
                stands(new float[] { way * perch.half * 0.35F, HIDE + 2, -perch.behind * (0.32F + 0.4F * i) });
        }
        return grown(joints, new Manner(0.7F, 1, 0.8F));
    }

    /** Over a back: leaves out to either side as far as its edge, then hanging down the flank, and longer ones down the spine toward the tail. */
    private void mantle()
    {
        int hearts = 3;
        for (int i = 0; i < hearts; i++)
        {
            float along = 0.5F - i * (perch.behind - 4) / (hearts - 1);
            for (int way : new int[] { 1, -1 })
            {
                for (int j = 0; j < 2; j++)
                {
                    // Ahead of the shoulders only a little, or it would hide the hanging head
                    float yaw = -way * (i == 0 && j == 0 ? 116 + random.nextInt(8) : (j == 0 ? 112 : 58) + random.nextInt(16));
                    // Long and short by turns, so their tips make no even hem
                    drape((i + j + (way > 0 ? 1 : 0)) % 3 == 0 ? GlebeFoliage.GROWN_CROWN : j == 0 ? GlebeFoliage.BROAD : GlebeFoliage.WIDE,
                            new float[] { way * 0.8F, HIDE + 0.3F + j * 0.5F, along - j * 2 }, yaw, 9 + random.nextInt(9),
                            (j == 0 ? -44 : -66) - random.nextInt(16));
                }
            }
            float spine = (random.nextInt(2) == 0 ? 1 : -1) * (8 + random.nextInt(18));
            GlebeFoliage.arch(bed, i == 1 ? GlebeFoliage.BROAD : GlebeFoliage.GROWN_CROWN, 6, new float[] { 0, HIDE + 1, along }, 24 + random.nextInt(10),
                    i == hearts - 1 ? -34 - random.nextInt(12) : -4 - random.nextInt(8), spine);
        }
        ruff(5, 60);
    }

    /** Down a standing back: leaves over one another like a cloak's, some out over the arms, and a ruff of them standing up behind the head. */
    private void cloak()
    {
        for (int i = 0; i < 2; i++)
        {
            float along = -4.5F * i;
            for (int way : new int[] { 1, -1 })
            {
                GlebeFoliage.arch(bed, i == 0 ? GlebeFoliage.GROWN_CROWN : GlebeFoliage.BROAD, 7, new float[] { way, HIDE + 0.6F - i * 0.2F, along },
                        20 + random.nextInt(8), -6 - random.nextInt(10), -way * (18 + random.nextInt(14)));
                GlebeFoliage.arch(bed, i == 0 ? GlebeFoliage.BROAD : GlebeFoliage.WIDE, 5, new float[] { way * 1.5F, HIDE + 0.8F - i * 0.2F, along },
                        22 + random.nextInt(8), -20 - random.nextInt(14), -way * (64 + random.nextInt(16)));
            }
        }
        for (int i = 0; i < 4; i++)
        {
            float yaw = 180 + (i - 1.5F) * 38 + random.nextInt(11) - 5;
            GlebeFoliage.arch(bed, i % 3 == 0 ? GlebeFoliage.BROAD : GlebeFoliage.WIDE, 4, new float[] { 0, HIDE, 1 }, 48 + random.nextInt(10), 14 + random.nextInt(12),
                    yaw);
        }
    }

    /** A leaf lying out to the edge of its host's back, then hanging from there. */
    private void drape(Sprite sprite, float[] base, float yaw, float rises, float hangs)
    {
        int lying = Math.min(Math.round(perch.half), sprite.h() - 4);
        GlebeFoliage.arch(bed, sprite, sprite.h() - lying, base, rises, hangs, yaw);
    }

    /** Small leaves standing steeply round the stub, none straight ahead, where its bud looks. */
    private void ruff(int count, float clear)
    {
        for (int i = 0; i < count; i++)
        {
            float yaw = (i / (count - 1F) - 0.5F) * (360 - clear * 2) + random.nextInt(13) - 6;
            bed.add(GlebeFoliage.leaf(i % 2 == 0 ? GlebeFoliage.YOUNG_CROWN : GlebeFoliage.MEDIUM, 0, i % 2 == 0 ? GlebeFoliage.YOUNG_CROWN.h() : GlebeFoliage.MEDIUM.h(),
                    new float[] { 0, HIDE + 0.5F, 0 }, 42 + random.nextInt(14), yaw));
        }
    }

    /** Two vines wound together, reaching up and over its host to hang the bud before its face, and others trailing over its back with loose ends. */
    private Grown creeper(Tint marks)
    {
        var joints = swayed(perch.upright ? VINE_JOINTS_UPRIGHT : VINE_JOINTS);
        for (int i = 0; i < joints.length - 1; i++)
            stem.add(GlebeFoliage.rod(joints[i], joints[i + 1], GlebeFoliage.VINE, Tint.FEED, true));
        int turns = (joints.length - 1) * 2;
        float[] last = joints[0];
        for (int i = 1; i <= turns; i++)
        {
            double angle = Math.toRadians(i * 115 + side * 40);
            var on = between(joints[(i - 1) / 2], joints[(i + 1) / 2], i % 2 == 0 ? 1 : 0.5F);
            var at = i == turns ? on : new float[] { on[0] + (float) Math.cos(angle) * 1.2F, on[1] + (float) Math.sin(angle) * 0.6F, on[2] + (float) Math.sin(angle) * 1.2F };
            stem.add(GlebeFoliage.rod(last, at, GlebeFoliage.VINE, Tint.FEED, true));
            last = at;
        }
        // Its leaves hang from it to either side, larger near its root
        for (int i = 1; i < joints.length - 1; i++)
        {
            int way = i % 2 == 0 ? side : -side;
            hangs(stem, i < 3 ? GlebeFoliage.HEART_CROWN : i == 3 ? GlebeFoliage.YOUNG_HEART : GlebeFoliage.LEAFLET, joints[i], way * (60 + random.nextInt(50)),
                    -34 - random.nextInt(26));
        }

        for (int i = 0; i < 3; i++)
            trail(i == 1 ? -side : side, i, 1);
        mark(marks, joints, 1, 0.5F, SMALL_MARK);
        for (int i = 2; i <= 3; i++)
            bears(joints[i], new float[] { (i == 2 ? side : -side) * 1.5F, -0.5F, 0 });
        return grown(joints, new Manner(1.5F, 1.5F, 0.15F));
    }

    /** A vine creeping out over its host's hide from the collar: down a flank to hang there, or down a standing back. */
    private void trail(int way, int which, float thick)
    {
        float lie = HIDE + thick / 2;
        float edge = perch.half + thick / 2 + 0.1F;
        float[][] joints;
        if (perch.upright)
        {
            float out = way * (1 + which * 0.9F);
            joints = new float[][] { { way * 0.8F, lie, 0 }, { out, lie, -3 - which }, { out - way * 1.4F, lie, -6 - which * 0.7F }, { out + way * 0.3F, lie, -perch.behind + which } };
        }
        else
        {
            float along = -perch.behind * (0.2F + which * 0.27F);
            float drop = 5 + which * 1.5F + random.nextInt(2);
            joints = new float[][] { { way * 0.8F, lie, -which }, { way * perch.half * 0.45F, lie, along + 1.5F }, { way * edge, lie, along },
                    { way * edge, HIDE - drop * 0.55F, along - 1.5F }, { way * (edge + 0.5F), HIDE - drop, along - 0.5F } };
        }
        for (int i = 0; i < joints.length - 1; i++)
        {
            bed.add(GlebeFoliage.rod(joints[i], joints[i + 1], GlebeFoliage.VINE, Tint.FEED, true));
            boolean lying = perch.upright || i < 1;
            // A different leaf at each joint of each vine, or two side by side read as saddlebags
            var sprite = switch ((i + which) % 4)
            {
                case 0 -> GlebeFoliage.YOUNG_HEART;
                case 1 -> GlebeFoliage.HEART;
                case 2 -> GlebeFoliage.LEAFLET;
                default -> GlebeFoliage.HEART_CROWN;
            };
            // Over a flat hide they lie to one side of the vine, and past its edge they hang
            if (lying)
                bed.add(GlebeFoliage.leaf(sprite, 0, sprite.h(), up(joints[i + 1], 0.6F), (perch.upright ? 4 : 10) + random.nextInt(10), -way * (i % 2 == 0 ? 1 : -1) * (35 + random.nextInt(35))));
            else
                hangs(bed, sprite, joints[i + 1], -way * (90 + ((i + which) % 2 == 0 ? 1 : -1) * (25 + random.nextInt(30))), -52 - random.nextInt(20));
        }
    }

    /** A leaf hung from a point, falling away toward a yaw. */
    private void hangs(List<Part> parts, Sprite sprite, float[] from, float yaw, float pitch)
    {
        parts.add(GlebeFoliage.leaf(sprite, 0, sprite.h(), from, pitch, yaw));
    }

    /** A stump of bark out of torn soil, bare limbs forking up either side of its bud like antlers. */
    private Grown root(Tint marks)
    {
        var joints = perch.upright ? new float[][] { { 0, 0, 0 }, { side, 5, -4 }, { -side * 0.6F, 10, -5 }, { 0, 15, -2 } }
                : new float[][] { { 0, -1, 0 }, { side, 3.5F, -1.5F }, { -side * 0.6F, 7, -1.2F }, { 0, 10.5F, 0.8F } };
        float[] widths = { 5, 4, 3 };
        for (int i = 0; i < widths.length; i++)
        {
            var from = joints[i];
            var frame = Frame.along(from, way(from, joints[i + 1]), new float[] { i * 0.35F, 0, 1 });
            stem.add(frame.course(widths[i], -LAP, length(from, joints[i + 1]) + LAP, BARK, CUT_WOOD, i * 4, true, false, Tint.FEED));
        }

        for (int way : new int[] { side, -side })
        {
            boolean larger = way == side;
            float tall = (larger ? 1 : 0.8F) * (perch.upright ? 1.05F : 1);
            var foot = joints[larger ? 1 : 2];
            float rise = random.nextInt(3) - 1;
            var elbow = new float[] { foot[0] + way * 5, foot[1] + 2.5F, foot[2] - 1.5F };
            var fork = new float[] { foot[0] + way * 7.5F, foot[1] + (8 + rise) * tall, foot[2] - 2.5F };
            stretch(stem, foot, elbow, 2, LIMB_BARK, 0);
            stretch(stem, elbow, fork, 1.95F, LIMB_BARK, 6);
            // Each ends in bare forks, crooked in again at their tips
            twig(fork, new float[] { fork[0] - way * 1.5F, fork[1] + 5 * tall, fork[2] + 1 }, new float[] { fork[0] - way * 0.5F, fork[1] + 9 * tall, fork[2] });
            twig(fork, new float[] { fork[0] + way * 3.5F, fork[1] + 2.5F * tall, fork[2] - 1 }, new float[] { fork[0] + way * 3, fork[1] + 6 * tall, fork[2] - 1.5F });
            twig(elbow, new float[] { elbow[0] + way * 3, elbow[1] + 0.5F, elbow[2] + 2 }, new float[] { elbow[0] + way * 4, elbow[1] + 3.5F, elbow[2] + 3 });
            GlebeFoliage.arch(stem, larger ? GlebeFoliage.STRAP_CROWN : GlebeFoliage.STRAP, 6, foot, 30 + random.nextInt(12), -34 - random.nextInt(14),
                    -way * (30 + random.nextInt(25)));
            // Off the outermost of its limbs, and the lowest of the larger side's
            hangs(new float[] { fork[0] + way * 3.5F, fork[1] + 2.5F * tall, fork[2] - 1 }, false);
            if (larger)
                hangs(new float[] { elbow[0] + way * 4, elbow[1] + 3.5F, elbow[2] + 3 }, false);
        }

        for (int i = 0; i < 5; i++)
        {
            double heading = Math.toRadians(i * 72 + random.nextInt(30));
            float out = 3.2F + random.nextFloat() * 1.2F;
            float size = i % 2 == 0 ? 4 : 3;
            var foot = new float[] { Math.clamp((float) Math.cos(heading) * out, 1.5F - perch.half, perch.half - 1.5F), HIDE - 0.8F, (float) Math.sin(heading) * out - 0.5F };
            bed.add(GlebeFoliage.box(foot, new float[] { size, i % 2 == 0 ? 3 : 2, size - 1 }, random.nextInt(360), random.nextInt(17) - 8, GlebeFoliage.CLOD,
                    GlebeFoliage.CLOD, i * 2, Tint.NONE, 0, false));
        }
        for (int i = 0; i < 3; i++)
            knuckle(i == 1 ? -side : side, i);
        mark(marks, joints, 0, 1.75F, SMALL_MARK);
        return grown(joints, new Manner(0.4F, 0.8F, 0.35F));
    }

    private void twig(float[]... joints)
    {
        for (int i = 0; i < joints.length - 1; i++)
            stem.add(GlebeFoliage.rod(joints[i], joints[i + 1], GlebeFoliage.ROOTLET, Tint.FEED, true));
    }

    /** A thick root gripping its host's back, thinning over its edge. */
    private void knuckle(int way, int which)
    {
        float lie = HIDE + 0.5F;
        if (perch.upright)
        {
            float out = way * (1.4F + which * 0.6F);
            var first = new float[] { out, lie, -3.5F };
            var second = new float[] { out + (which == 0 ? -way : way) * 1.2F, lie, -6.5F - which * 0.5F };
            stretch(bed, new float[3], first, 2, LIMB_BARK, 0);
            stretch(bed, first, second, 1.95F, LIMB_BARK, 6);
            bed.add(GlebeFoliage.rod(second, new float[] { out, lie, -perch.behind + which }, GlebeFoliage.ROOTLET, Tint.FEED, true));
            return;
        }
        float along = which == 0 ? 0.5F : -perch.behind * 0.25F * which;
        float edge = perch.half + 0.6F;
        var first = new float[] { way * perch.half * 0.5F, lie + 0.3F, along * 0.4F };
        var over = new float[] { way * edge, HIDE + 0.2F, along };
        var end = new float[] { way * edge, HIDE - 4, along - 1 };
        stretch(bed, new float[3], first, 2, LIMB_BARK, 0);
        stretch(bed, first, over, 1.95F, LIMB_BARK, 6);
        stretch(bed, over, end, 1.9F, LIMB_BARK, 3);
        bed.add(GlebeFoliage.rod(end, new float[] { way * edge, HIDE - 7 - random.nextInt(2), along + 0.5F }, GlebeFoliage.ROOTLET, Tint.FEED, true));
    }

    /** A little tree, straight in the trunk, its roof of split leaves over its host and its bud hung under it on the side its host faces. */
    private Grown canopy(Tint marks)
    {
        float tall = perch.upright ? 23 : 18;
        float behind = perch.upright ? -4.5F : -1.5F;
        var joints = new float[][] { { 0, -0.5F, 0 }, { side * 0.6F, tall * 0.35F, behind }, { side * 0.2F, tall * 0.7F, behind - 0.4F }, { 0, tall, behind + 0.8F } };
        float[] widths = { 4, 3.05F, 3 };
        for (int i = 0; i < widths.length; i++)
            stretch(stem, joints[i], joints[i + 1], widths[i], BARK, i * 4);
        var hub = joints[joints.length - 1];

        int leaves = 7;
        float turn = random.nextInt(40) - 20;
        for (int i = 0; i < leaves; i++)
        {
            float yaw = turn + i * 360F / leaves + random.nextInt(13) - 6;
            // Those ahead held up, so that the bud sees out from under them
            boolean ahead = Math.cos(Math.toRadians(yaw)) < -0.5;
            var sprite = i % 3 == 0 ? GlebeFoliage.PALM : i % 3 == 1 ? GlebeFoliage.MONSTERA_CROWN : GlebeFoliage.MONSTERA;
            // Out from the hub a little on a bare stalk, or the roof is no wider than its bud
            double out = Math.toRadians(yaw);
            var foot = new float[] { hub[0] - (float) Math.sin(out) * 2.5F, hub[1] + 0.6F + 0.1F * i, hub[2] - (float) Math.cos(out) * 2.5F };
            stem.add(GlebeFoliage.rod(hub, foot, GlebeFoliage.VINE, Tint.FEED, false));
            GlebeFoliage.arch(stem, sprite, 6, foot, 8 + random.nextInt(8), ahead ? -10 - random.nextInt(8) : -34 - random.nextInt(14), yaw);
        }
        // Smaller ones close it over the hub, flat, or it reads as a flower's cup
        for (int i = 0; i < 3; i++)
            GlebeFoliage.arch(stem, i == 0 ? GlebeFoliage.MONSTERA_CROWN : GlebeFoliage.MONSTERA, 6, up(hub, 1.5F + i * 0.2F), 10 + random.nextInt(6), -14 - random.nextInt(8),
                    turn + 25 + i * 120);

        // An aerial root or two let down from the roof, and the vine the bud hangs by
        for (int i = 0; i < 2; i++)
        {
            float x = (i == 0 ? side : -side) * (4.5F + i);
            var from = new float[] { x, tall + 1, hub[2] + 0.5F - i };
            stem.add(GlebeFoliage.rod(from, new float[] { x, tall - 5 - random.nextInt(4), from[2] }, GlebeFoliage.ROOTLET, Tint.FEED, true));
        }
        var crook = new float[] { side * 0.4F, tall - 0.5F, hub[2] + 3.5F };
        var tip = new float[] { 0, tall - 5.5F, hub[2] + 5 };
        stem.add(GlebeFoliage.rod(hub, crook, GlebeFoliage.VINE, Tint.FEED, true));
        stem.add(GlebeFoliage.rod(crook, tip, GlebeFoliage.VINE, Tint.FEED, true));

        for (int i = 0; i < 2; i++)
            knuckle(i == 0 ? side : -side, i);
        mark(marks, joints, 0, 1.4F, SMALL_MARK);
        // Behind the trunk, under the roof, where they keep clear of the bud
        for (int way : new int[] { side, -side })
            bears(new float[] { hub[0], tall - 1, hub[2] }, new float[] { way * 4, 0.5F, way == side ? -5 : -4 });
        return new Grown(List.copyOf(bed), List.copyOf(stem), List.copyOf(hung), tip, new Manner(0.6F, 0.8F, 0));
    }

    // What they bear

    /** Hangs what it yields off a joint of its stem, out on a twig. */
    private void bears(float[] joint, float[] out)
    {
        if (yield == Allele.NOTHING)
            return;
        var at = new float[] { joint[0] + out[0], joint[1] + out[1], joint[2] + out[2] };
        stem.add(GlebeFoliage.rod(joint, at, GlebeFoliage.VINE, Tint.FEED, true));
        hangs(at, false);
    }

    private void hangs(float[] at, boolean stays)
    {
        if (yield == Allele.NOTHING)
            return;
        var parts = new ArrayList<Part>();
        if (yield == Allele.ARMED)
        {
            var foot = new float[] { 0, -2.5F, 0 };
            parts.add(GlebeFoliage.rod(new float[3], foot, GlebeFoliage.VINE, Tint.FEED, true));
            double aside = Math.toRadians(bearing.nextInt(360));
            GlebeFoliage.burr(parts, Frame.along(foot, new float[] { (float) Math.cos(aside) * 0.12F, -1, (float) Math.sin(aside) * 0.12F }, new float[] { 0.8F, 0, 0.6F }), false);
        }
        else
            GlebeFoliage.yieldAt(parts, yield, new float[3], GlebeFoliage.Hold.HANG, bearing.nextInt(360), 0.8F, bearing);
        hung.add(new Hung(at, List.copyOf(parts), stays));
    }

    /** Stands it among the leaves of a bed. */
    private void stands(float[] at)
    {
        if (yield == Allele.NOTHING)
            return;
        if (yield == Allele.ARMED)
        {
            bed.add(GlebeFoliage.rod(new float[] { at[0], HIDE, at[2] }, at, GlebeFoliage.VINE, Tint.FEED, true));
            GlebeFoliage.burr(bed, Frame.leaning(at, bearing.nextInt(360), 8 + bearing.nextInt(12)), false);
        }
        else
        {
            var foot = at;
            // What is held up on a thread of a stem on the ground would float over a back, so it sits down on the leaves, on a vine
            if (yield == Allele.GLOW || yield == Allele.FRUIT)
            {
                foot = new float[] { at[0], HIDE + SEAT - (yield == Allele.GLOW ? 3.9F : 2.9F), at[2] };
                bed.add(GlebeFoliage.rod(new float[] { at[0], HIDE, at[2] }, new float[] { at[0], HIDE + SEAT + 0.5F, at[2] }, GlebeFoliage.VINE, Tint.FEED, true));
            }
            GlebeFoliage.yieldAt(bed, yield, foot, GlebeFoliage.Hold.STAND, bearing.nextInt(360), 0.8F, bearing);
        }
    }

    // What they share

    private Grown grown(float[][] joints, Manner manner)
    {
        return new Grown(List.copyOf(bed), List.copyOf(stem), List.copyOf(hung), joints[joints.length - 1].clone(), manner);
    }

    /** A bend of its own for each variation, further back for a host with its head over its nape. */
    private float[][] swayed(float[][] from)
    {
        float sway = side * (1 + random.nextFloat() * (SWAY - 1));
        float taller = random.nextInt(3) - 1;
        // A vine's upright bend is already its own
        float back = from == CANE_JOINTS ? perch.back : 0;
        var joints = new float[from.length][];
        for (int i = 0; i < joints.length; i++)
        {
            float share = i / (float) (joints.length - 1);
            joints[i] = new float[] { from[i][2] * sway, from[i][0] + taller * share, from[i][1] - back * (float) Math.sin(Math.PI * Math.min(1, share * 1.25F)) };
        }
        return joints;
    }

    private static Frame stretch(List<Part> parts, float[] from, float[] to, float width, Sprite side, int row)
    {
        var frame = Frame.along(from, way(from, to), new float[] { 0, 0, 1 });
        float length = length(from, to) + 2 * LAP;
        parts.add(frame.course(width, -LAP, length, side, side == GlebeFoliage.CANE ? GlebeFoliage.NODE : CUT_WOOD, (int) Math.min(row, 16 - length), side != GlebeFoliage.CANE,
                false, Tint.FEED));
        return frame;
    }

    /** A cane's ring at the foot of a stretch. */
    private void node(Frame frame)
    {
        stem.add(frame.course(3, -0.5F, 1, GlebeFoliage.NODE, GlebeFoliage.NODE, 0, true, true, Tint.FEED));
    }

    /** One of its temper's marks on each stretch from one on, a turn apart, their feet so far off its middle. */
    private void mark(Tint marks, float[][] joints, int first, float off, int size)
    {
        if (marks == null)
            return;
        float heading = random.nextInt(360);
        for (int i = first; i < joints.length - 1; i++)
        {
            double angle = Math.toRadians(heading + i * 137);
            var way = new float[] { (float) Math.cos(angle), 0.45F, (float) Math.sin(angle) };
            var foot = between(joints[i], joints[i + 1], MARKED[i]);
            foot[0] += (float) Math.cos(angle) * off;
            foot[2] += (float) Math.sin(angle) * off;
            GlebeFoliage.mark(stem, marks, Frame.along(foot, way, new float[] { 0, 1, 0 }), size, random);
        }
    }

    private static float[] up(float[] from, float by)
    {
        return new float[] { from[0], from[1] + by, from[2] };
    }

    private static float[] between(float[] from, float[] to, float share)
    {
        var at = new float[3];
        for (int axis = 0; axis < 3; axis++)
            at[axis] = from[axis] + (to[axis] - from[axis]) * share;
        return at;
    }

    private static float[] way(float[] from, float[] to)
    {
        return new float[] { to[0] - from[0], to[1] - from[1], to[2] - from[2] };
    }

    private static float length(float[] from, float[] to)
    {
        var way = way(from, to);
        return (float) Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
    }
}
