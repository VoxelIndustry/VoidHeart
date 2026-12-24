package net.voxelindustry.voidheart.client.model.abomination;

import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Bone;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Cube;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Frame;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Head;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Neck;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Plan;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Region;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Role;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BipedBuild;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.*;

/**
 * Lays out an upright body: a misshapen figure on two jointed legs, one of the builds of {@link BipedBuild} by its seed and stretched within it. Its
 * torso is a beast's stood on end, its length running up and its back behind, so every part a beast wears on its back or head lands on an upright body's
 * the same way; what a beast slings on its flanks goes behind, out of the way of the arms. The arms hang from a bone at the top of the torso that undoes
 * its stoop, and hold what the body is given.
 */
final class BipedBodyPlan
{
    private static final long SALT = 0xB1_9ED0_B0D7L;
    private static final long FACE_SALT = 0xFACE_0FF5L;
    /** Where ribs lie within half a pixel, which what grows down the back never does, see {@link AbominationBodyPlan#trims}. */
    private static final float OFF_TRIM = 0.38F;

    /**
     * One build's proportions, as shares of the body's height.
     *
     * @param headBottom how far below the top of the shoulders the head's chin lies, below none for a head on a neck
     * @param mainArm    the length and thickness of the arm it favours, then of the other, then the thickness of the leg on each of those sides
     */
    private record Build(float legs, float torso, float width, float depth, float hunchLow, float hunchHigh, float tilt, float head, float headBottom,
                         float mainArm, float mainThick, float offArm, float offThick, float mainLeg, float offLeg, float shin)
    {
        static Build of(BipedBuild build)
        {
            return switch (build)
            {
                case LOPSIDED -> new Build(0.36F, 0.44F, 0.35F, 0.22F, 13, 21, 5, 0.17F, 0.04F, 0.61F, 0.165F, 0.36F, 0.06F, 0.135F, 0.085F, 1);
                case STRETCHED -> new Build(0.5F, 0.31F, 0.235F, 0.135F, 17, 25, 0, 0.145F, -0.05F, 0.6F, 0.064F, 0.6F, 0.064F, 0.072F, 0.072F, 1.25F);
                case TOP_HEAVY -> new Build(0.27F, 0.69F, 0.43F, 0.3F, 7, 13, 0, 0.25F, 0.36F, 0.5F, 0.125F, 0.5F, 0.125F, 0.1F, 0.1F, 0.9F);
            };
        }
    }

    private BipedBodyPlan()
    {
    }

    /** An upright body's height in model pixels before the seed stretches it, a little under its hitbox's. */
    private static float tall(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 21;
            case MEDIUM -> 31;
            case LARGE -> 41.5F;
        };
    }

    static Plan of(AbominationDesign design)
    {
        var random = new Random(design.seed() * 31 + design.size().ordinal() ^ SALT);
        var kind = BipedBuild.of(design.seed());
        var build = Build.of(kind);
        var bones = new ArrayList<Bone>();
        float tall = tall(design.size()) * vary(random, 0.94F, 1.03F);
        // The model faces -z with its right hand at -x, so a left handed body's heavy side is +1
        int heavy = BipedBuild.leftHanded(design.seed()) ? 1 : -1;

        float length = Math.round(tall * build.torso() * vary(random, 0.95F, 1.05F));
        float width = Math.round(tall * build.width() * vary(random, 0.9F, 1.12F));
        float depth = Math.max(3, Math.round(tall * build.depth() * vary(random, 0.9F, 1.12F)));
        float legLength = tall * build.legs() * vary(random, 0.94F, 1.06F);
        float hunch = (float) Math.toRadians(vary(random, build.hunchLow(), build.hunchHigh()));
        float claw = design.size() == FrameSize.SMALL ? 2 : 3;
        var frame = new Frame(length, width, depth, tall * 0.32F, Math.max(1.6F, width * 0.2F), tall * build.head(), 1, claw);

        // The torso stands on its hind end over the hips, leaning forward, its middle kept over its feet
        float hipZ = length * 0.35F * (float) Math.sin(hunch);
        float pitch = hunch - (float) Math.PI / 2;
        bones.add(new Bone("torso", null, Role.TORSO, 0, GROUND - legLength + 0.8F - length / 2 * (float) Math.cos(hunch),
                hipZ - length / 2 * (float) Math.sin(hunch), pitch, torso(kind, length, width, depth), 0, 0, heavy * (float) Math.toRadians(build.tilt())));

        for (int side = -1; side <= 1; side += 2)
        {
            float thick = Math.max(1.4F, tall * (side == heavy ? build.mainLeg() : build.offLeg())) + (side == heavy ? 0.07F : 0);
            float hipX = side * Math.max(width / 2 - thick / 2 - 0.37F, thick / 2 + 0.33F);
            leg(design, frame, bones, "leg_0", side, hipX, hipZ, thick, legLength, vary(random, 0.12F, 0.3F), vary(random, 0.1F, 0.26F), build.shin());
            // More legs are a thinner pair, trailing behind
            if (design.has(AbominationPart.LEGS))
            {
                float thin = Math.max(1.1F, thick * 0.6F);
                float inner = Math.max(Math.abs(hipX) * 0.62F, thin / 2 + SEAM_PROUD + 0.13F);
                leg(design, frame, bones, "leg_1", side, side * inner, hipZ + depth * 0.22F, thin, legLength + 0.3F, -0.5F, 0.12F, build.shin());
            }
        }

        // The shoulders undo the stoop, so arms hang straight and a head looks ahead
        float drop = Math.max(1, tall * build.mainThick() * 0.5F) + 0.4F;
        var shoulders = new ArrayList<Cube>();
        if (kind == BipedBuild.LOPSIDED)
        {
            float lump = tall * build.mainThick() * 1.24F + 0.17F;
            shoulders.add(new Cube(Region.HIDE, heavy * width / 2 - lump / 2 - heavy * 0.23F, -lump * 0.78F, -lump / 2 + 0.11F, lump, lump, lump));
        }
        if (build.headBottom() < 0)
        {
            float neck = Math.max(1.5F, tall * 0.055F);
            shoulders.add(new Cube(Region.LIMB, -neck / 2, tall * build.headBottom() - drop - 0.6F, -neck / 2 - 0.4F, neck, drop - tall * build.headBottom() + 1.2F,
                    neck));
        }
        bones.add(new Bone("shoulders", "torso", Role.SHOULDERS, 0, 0, -length / 2 + drop, -pitch, shoulders, 0, 0));
        for (int side = -1; side <= 1; side += 2)
        {
            boolean main = side == heavy;
            arm(design, frame, random, bones, side, width, tall * (main ? build.mainArm() : build.offArm()) * vary(random, 0.96F, 1.04F),
                    Math.max(1.2F, tall * (main ? build.mainThick() : build.offThick())) + (main ? 0.05F : 0), main && kind == BipedBuild.LOPSIDED);
        }

        // Sunk in the chest its face shows a third of its depth, else it stands over the shoulders, off centre between uneven ones
        boolean sunk = kind == BipedBuild.TOP_HEAVY;
        // Never quite level, which also keeps its sides off the planes of the trunk's
        float cocked = heavy * (float) Math.toRadians(vary(random, 4, sunk ? 6 : 11));
        var neck = sunk ? new Neck(0, tall * build.headBottom() - drop, -depth / 2 - tall * build.head() * 0.34F, true, cocked)
                : new Neck(kind == BipedBuild.LOPSIDED ? -heavy * width * 0.17F : 0, tall * build.headBottom() - drop, -depth * 0.25F - 0.6F, false, cocked);
        var head = head(design, frame, random, bones, length, width, depth, neck);
        face(design, bones, head);
        if (design.has(AbominationPart.HORNS))
            horns(random, bones, head);
        if (design.has(AbominationPart.EARS))
            ears(random, bones, head);
        if (design.has(AbominationPart.SPIT))
            gland(random, bones, head);
        if (design.has(AbominationPart.BELLOWS))
            throatSacs(new Random(design.seed() ^ BELLOWS_SALT), bones, head);

        if (design.has(AbominationPart.POUCH))
            packs(random, bones, length, width, depth);
        // Lesser arms reach out of the belly, under a face sunk in the chest
        if (design.has(AbominationPart.ARMS))
            arms(frame, random, bones, length, width, depth, frame.legLength(), frame.legThick(), length * (sunk ? 0.22F : 0.08F), (float) Math.toRadians(88));
        if (random.nextInt(3) == 0)
            tail(random, bones, length * 0.8F, width, depth, length / 2 - 1, (float) Math.toRadians(52));
        boolean winged = design.has(AbominationPart.WINGS);
        if (design.has(AbominationPart.FINS))
            fins(random, bones, length, width, depth, winged);
        if (winged)
            wings(random, bones, length, width, depth, design.size() != FrameSize.SMALL);
        if (design.has(AbominationPart.CARAPACE))
            carapace(bones, length, width, depth, null);
        else
            trims(design.form(), random, bones, length, width, depth, null);
        if (design.has(AbominationPart.SPINES))
            spines(design.size(), random, bones, length, width, depth, null);
        if (design.graft() != null)
            growth(design.graft().expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.HABIT), design.size(), new Random(design.seed() ^ GROWTH_SALT),
                    bones, length, width, depth, head, null, design.form().kind() == net.voxelindustry.voidheart.common.content.abomination.BuiltInForm.FLESH);
        BodyContributors.build(design.form(), design.parts(), design.size(), design.seed(), length, width, depth, head.width(), head.height(), head.depth(), head.top(),
                head.front(), null, bones);
        return new Plan(List.copyOf(bones));
    }

    /** The trunk, a stretched one starved until its ribs stand out of it. */
    private static List<Cube> torso(BipedBuild kind, float length, float width, float depth)
    {
        var cubes = new ArrayList<Cube>();
        cubes.add(new Cube(Region.HIDE, -width / 2, -depth / 2, -length / 2, width, depth, length));
        if (kind == BipedBuild.STRETCHED)
        {
            int ribs = Math.max(3, Math.round(length / 2.6F));
            for (int i = 0; i < ribs - 1; i++)
            {
                float proud = 0.46F + 0.021F * i;
                // The back is left to what grows there
                cubes.add(new Cube(Region.HIDE, -width / 2 - proud, -depth / 2 + 0.83F, -length / 2 + half(1 + i * length * 0.68F / (ribs - 1)) + OFF_TRIM,
                        width + 2 * proud, depth - 0.83F + proud, 0.92F));
            }
        }
        return List.copyOf(cubes);
    }

    /**
     * A face, near enough: one eye pit larger and lower than the other, over a slack mouth off to a side. Watching eyes take the pits' place, and a jaw or
     * a feeding mouth the slack one's.
     */
    private static void face(AbominationDesign design, List<Bone> bones, Head head)
    {
        // Its own seed, so the rest of a body stays as it is whatever its face
        var random = new Random(design.seed() ^ FACE_SALT);
        int big = random.nextBoolean() ? 1 : -1;
        var cubes = new ArrayList<Cube>();
        if (!design.has(AbominationPart.EYES))
        {
            float wide = head.width() >= 8 ? 3 : head.width() >= 5 ? 2 : 1;
            float small = Math.max(1, wide - 1);
            float brow = head.top() + Math.max(0.6F, head.height() * 0.16F);
            float apart = Math.max(0.4F, head.width() * 0.09F);
            cubes.add(new Cube(Region.PIT, big > 0 ? apart : -apart - wide, brow + vary(random, 0.2F, 0.6F), head.front() - 0.11F, wide, wide, 1));
            cubes.add(new Cube(Region.PIT, big > 0 ? -apart - small : apart, brow, head.front() - 0.15F, small, small, 1));
        }
        if (!head.maw() && !design.has(AbominationPart.FEEDING_MOUTH))
        {
            float wide = Math.clamp(Math.round(head.width() * 0.62F), 1, 8);
            float tall = head.height() >= 6 ? 2 : 1;
            float x = -wide / 2 + random.nextInt(-1, 2) * (head.width() - wide) * 0.22F;
            cubes.add(new Cube(Region.GAPE, x, head.top() + head.height() - tall - Math.max(0.45F, head.height() * 0.12F), head.front() - 0.19F, wide, tall, 1));
        }
        if (!cubes.isEmpty())
            bones.add(new Bone("face", "head", Role.TRIM, 0, 0, 0, 0, List.copyOf(cubes), 0, 0));
    }

    /**
     * A leg of a thigh, a shin and a foot, its knee before it. The angles are how far the thigh leans forward and the shin back; the bones' lengths follow
     * from them, so the sole always lies on the ground.
     */
    private static void leg(AbominationDesign design, Frame frame, List<Bone> bones, String name, int side, float hipX, float hipZ, float thick, float legLength,
                            float forward, float back, float shinShare)
    {
        var full = name + (side < 0 ? "_left" : "_right");
        float foot = Math.max(1, thick * 0.36F);
        float span = legLength - foot;
        float thigh = span / (float) (Math.cos(forward) + shinShare * Math.cos(back));
        float shin = thigh * shinShare;
        float shinThick = thick * 0.84F;
        // The legs step in turn, a trailing pair against the first
        float phase = side < 0 == name.endsWith("0") ? 0 : (float) Math.PI;
        // A trailing sole hangs a hair over the ground, off the plane of the first
        float ground = name.endsWith("0") ? GROUND : GROUND - 0.17F;
        bones.add(new Bone(full, null, Role.LEG, hipX, ground - legLength, hipZ, -forward, List.of(
                new Cube(Region.LIMB, -thick / 2, -1, -thick / 2, thick, thigh + 1 + thick * 0.2F, thick),
                cuff(thick, thick, thigh * 0.45F, SEAM_PROUD)), phase, side));

        var cubes = new ArrayList<Cube>();
        cubes.add(new Cube(Region.LIMB, -shinThick / 2, -0.4F, -shinThick / 2 + 0.05F, shinThick, shin + 0.6F, shinThick));
        if (design.has(AbominationPart.HOOKED_LEGS))
            hook(frame, cubes, shinThick, shin);
        bones.add(new Bone(full + "_shin", full, Role.SHIN, 0, thigh, 0, forward + back, List.copyOf(cubes), phase, side));

        float broad = thick * 1.18F;
        float reach = thick * 1.55F;
        bones.add(new Bone(full + "_foot", full + "_shin", Role.FOOT, 0, shin, 0, -back, List.of(
                new Cube(Region.LIMB, -broad / 2, -0.37F, thick * 0.55F - reach, broad, foot + 0.37F, reach)), phase, side));
    }

    /**
     * An arm that hangs from the shoulders and holds things: an upper arm, a forearm and the fingers of its hand, which a clawed body grows long. A swollen
     * one's forearm is thicker than its upper arm.
     */
    private static void arm(AbominationDesign design, Frame frame, Random random, List<Bone> bones, int side, float width, float reach, float thick,
                            boolean swollen)
    {
        var name = side < 0 ? "left" : "right";
        float upper = reach * 0.48F;
        float fore = reach - upper;
        float foreThick = thick * (swollen ? 1.13F : 0.86F);
        float sink = Math.min(1, thick * 0.3F) + 0.07F;
        float splay = -side * (float) Math.toRadians(vary(random, 6, 11));
        bones.add(new Bone("hand_arm_" + name, "shoulders", Role.HELD_ARM, side * (width / 2 + thick / 2 - sink), 0, 0, (float) Math.toRadians(vary(random, -8, 4)),
                List.of(new Cube(Region.LIMB, -thick / 2, -thick / 2, -thick / 2, thick, upper + thick / 2 + 0.2F, thick),
                        cuff(thick, thick, upper * 0.55F, SEAM_PROUD - 0.04F)), 0, side, splay));

        var cubes = new ArrayList<Cube>();
        cubes.add(new Cube(Region.LIMB, -foreThick / 2, -0.55F, -foreThick / 2, foreThick, fore + 0.55F, foreThick));
        int fingers = foreThick >= 4 ? 4 : foreThick >= 2 ? 3 : 2;
        float finger = design.has(AbominationPart.CLAWS) ? frame.claw() : frame.claw() * 0.6F;
        float span = Math.max(foreThick + 0.5F, fingers * 1.1F);
        for (int i = 0; i < fingers; i++)
        {
            float x = -span / 2 + i * (span - 1) / (fingers - 1);
            float shorter = i == 0 || i == fingers - 1 ? 0.45F : 0;
            cubes.add(new Cube(Region.CLAW, x, fore - 0.85F - i * 0.13F, -foreThick / 2 - 0.41F + i * 0.09F, 1, finger - shorter + 0.85F, 1));
        }
        // Its phase keeps where its hand closes, for what it holds
        bones.add(new Bone("hand_forearm_" + name, "hand_arm_" + name, Role.HELD_FOREARM, 0, upper, 0, (float) Math.toRadians(vary(random, -30, -14)),
                List.copyOf(cubes), fore, side));
    }

    /** Sacs slung on the back like a pack, one over each side of the spine. */
    private static void packs(Random random, List<Bone> bones, float length, float width, float depth)
    {
        float across = Math.max(2, width * vary(random, 0.38F, 0.46F)) + 0.13F;
        float out = Math.max(2, Math.round(depth * vary(random, 0.5F, 0.7F))) + 0.27F;
        float along = Math.max(3, Math.round(length * vary(random, 0.36F, 0.46F))) + 0.19F;
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side < 0 ? -across - 0.36F : 0.36F;
            // One hangs lower than the other, so their ends never line up
            float z = length * 0.02F + (side < 0 ? 0 : 0.83F);
            bones.add(new Bone(side < 0 ? "sac_left" : "sac_right", "torso", Role.SAC, 0, 0, 0, 0,
                    List.of(new Cube(Region.SAC, x, -depth / 2 - out + 1.17F, z, across, out, along)), 0, side));
        }
    }

    /** A fin down the back and one from each side of it, swept behind the arms. */
    private static void fins(Random random, List<Bone> bones, float length, float width, float depth, boolean winged)
    {
        float tall = Math.max(2, Math.round(depth * vary(random, 0.5F, 0.7F))) + 0.5F;
        float from = half(-length * 0.24F) + 0.21F;
        bones.add(new Bone("fin_dorsal", "torso", Role.FIN, 0, -depth / 2, 0, 0, List.of(new Cube(Region.FIN, -0.23F, -tall + 0.4F, from, 0.5F, tall,
                Math.min(length / 2 - 0.79F - from, 18))), 0, 0));

        float reach = Math.max(2, Math.round(width * vary(random, 0.35F, 0.5F))) + 0.3F;
        float along = Math.max(2, Math.round(length * vary(random, 0.2F, 0.3F))) + 0.2F;
        for (int side = -1; side <= 1; side += 2)
            // Under the wings when it has them
            bones.add(new Bone(side < 0 ? "fin_left" : "fin_right", "torso", Role.FIN, side * (width / 2 - 0.6F), -depth / 2 + 1.35F, length * (winged ? 0.3F : 0.1F),
                    0, List.of(new Cube(Region.FIN, side < 0 ? -reach : 0, -0.25F, -along / 2, reach, 0.5F, along)), 0, side,
                    -side * (float) Math.toRadians(vary(random, 42, 56))));
    }

    /**
     * Wings folded behind the shoulders: each strut stands out of the back, its membrane hanging down it, and swings out to the side as it opens. A wing's
     * side is turned about from its place, since it opens the other way about its hinge than a beast's; its tip's is not.
     */
    private static void wings(Random random, List<Bone> bones, float length, float width, float depth, boolean tipped)
    {
        float reach = Math.min(12, Math.max(4, Math.round(length * vary(random, 0.45F, 0.55F))));
        float drop = Math.min(31 - reach, Math.max(4, Math.round(length * vary(random, 0.7F, 0.85F))));
        float tipReach = reach - 2.1F;
        float tipDrop = Math.min(30 - (float) Math.ceil(tipReach), Math.max(3, Math.round(drop * WING_TIP_SHARE)));
        float strut = 1.24F;
        for (int side = -1; side <= 1; side += 2)
        {
            var name = side < 0 ? "wing_left" : "wing_right";
            bones.add(new Bone(name, "torso", Role.WING, side * Math.max(1.1F, width * 0.24F), -depth / 2 + 0.55F, half(-length * 0.36F) + 0.34F, (float) Math.PI / 2, List.of(
                    new Cube(Region.LIMB, -strut / 2, -strut / 2, -0.4F, strut, strut, reach + 0.4F),
                    new Cube(Region.WING, -0.25F, 0.04F, 0.3F, 0.5F, drop, reach - 1.1F)), 0, -side, side * WING_REST));
            if (tipped)
                bones.add(new Bone(name + "_tip", name, Role.WING_TIP, 0, drop - 0.3F, 0, 0,
                        List.of(new Cube(Region.WING, -0.2F, 0, 0.6F, 0.4F, tipDrop, tipReach)), 0, side, -side * WING_TIP_FOLD));
        }
    }

    /** How far folded wings lean apart behind the back. */
    private static final float WING_REST = 0.42F;
}
