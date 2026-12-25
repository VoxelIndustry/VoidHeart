package net.voxelindustry.voidheart.client.model.abomination;

import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Lays out a body from its design: a torso on legs, a head, perhaps a tail, the parts snapped onto it (sacs slung on the flanks, jointed arms folded
 * under the chest, hooks on its feet, fins on its back and flanks, wings folded along its flanks, a seat over its back, horns, ears, a throat gland,
 * eyes on its face, quills down its back), and lumps, stones or plates by its form, or a banded carapace, kept clear of the seat. The seed
 * stretches and squeezes each piece within its size's bounds, so that no two bodies look alike, and the same design always looks the same. Pure, in model
 * pixels with y down and the feet at {@link #GROUND}, the head toward -z. An upright body is laid out by {@link BipedBodyPlan} from the same pieces.
 * <p>
 * Pieces whose size varies sample a texture region of one even material, so any box laid anywhere in it reads right; teeth and claws keep one size and a
 * painted place of their own. Every box sinks into the piece it grows from, so no two faces share a plane.
 */
public final class AbominationBodyPlan
{
    public static final float GROUND = 24;

    /** The texture sheet each form is painted on, and its regions. */
    public static final int SHEET_WIDTH  = 128;
    public static final int SHEET_HEIGHT = 192;

    /** How far a folded wing leans off its flank, how far its folded tip leans back up past upright, and the tip's length against the membrane's. */
    public static final float WING_FLARE     = 0.18F;
    public static final float WING_TIP_FOLD  = (float) Math.PI - 0.25F;
    public static final float WING_TIP_SHARE = 0.85F;
    public static final float SEAM_BAND      = 1.2F;
    public static final float SEAM_PROUD     = 0.3F;

    public enum Region
    {
        HIDE(0, 0, 128, 64),
        LIMB(0, 64, 64, 32),
        TRIM(64, 64, 64, 32),
        TOOTH(0, 96, 4, 3),
        CLAW(8, 96, 8, 4),
        // Clear of the claws' unwrap, which runs past its region for the longer claws
        SAC(32, 96, 48, 32),
        WING(80, 96, 48, 32),
        // Below the claws' and fingers' unwrap
        FIN(0, 104, 32, 24),
        SADDLE(0, 128, 64, 32),
        CARAPACE(64, 128, 56, 16),
        HORN(64, 144, 16, 16),
        SPINE(80, 144, 8, 16),
        GLAND(88, 144, 24, 16),
        /** One eye of two pixels square, its front face the four texels a pixel in from the region's corner. */
        EYE(112, 144, 8, 4),
        SEAM(0, 160, 64, 16),
        /** A sunken eye of an upright body, its front face up to three pixels square and a pixel in from the region's corner. */
        PIT(0, 176, 8, 4),
        /** An upright body's slack mouth, its front face up to eight pixels by two. */
        GAPE(8, 176, 24, 4),
        /** A graft's growth, drawn by a model of its own over the body from the graft sheet rather than the form's skin. */
        GROWTH(64, 160, 64, 32);

        public final int u, v, width, height;

        Region(int u, int v, int width, int height)
        {
            this.u = u;
            this.v = v;
            this.width = width;
            this.height = height;
        }
    }

    public enum Role
    {
        TORSO,
        HEAD,
        JAW,
        LEG,
        TAIL,
        TRIM,
        TOOTH,
        CLAW,
        SAC,
        ARM,
        /** A forearm and its fingers, hung from the upper arm. */
        FOREARM,
        /** A wing's strut and membrane, folded along a flank at rest. */
        WING,
        WING_TIP,
        /** A fin standing on the back or reaching from a flank. */
        FIN,
        /** The seat over its back, its pommel and cantle. */
        SADDLE,
        HORN,
        SPINE,
        GLAND,
        EAR,
        /** A bellows' sac at the side of the throat, swelling as it calls. */
        THROAT_SAC,
        CARAPACE,
        /** The top of an upright body's trunk, undoing its stoop for the arms and head that hang from it. */
        SHOULDERS,
        /** An upright body's arm, which holds things. */
        HELD_ARM,
        HELD_FOREARM,
        SHIN,
        FOOT,
        /** A graft's growth: a mantle, a trail, a frond or a crown, held still. */
        GROWTH
    }

    /** One box, in its bone's frame. */
    public record Cube(Region region, float x, float y, float z, float width, float height, float depth)
    {
        /** The texture area its box unwrap takes, which must stay inside its region. */
        public int uvWidth()
        {
            return (int) Math.ceil(2 * (depth + width));
        }

        public int uvHeight()
        {
            return (int) Math.ceil(depth + height);
        }
    }

    /**
     * A jointed piece of the body.
     *
     * @param parent the bone it hangs from, or null for the body's root
     * @param phase  for a leg, where in the stride it moves; for a tail, its link from the root; for an upright body's forearm, how far down it its hand
     *               closes; for its head, 1 when sunk in the chest
     * @param side   for a leg, arm, wing or fin, -1 on the left and 1 on the right
     * @param roll   its turn about the body's length at rest, for a flank fin leaning down from the flank
     */
    public record Bone(String name, @Nullable String parent, Role role, float pivotX, float pivotY, float pivotZ, float pitch, List<Cube> cubes, float phase,
                       int side, float roll)
    {
        public Bone(String name, @Nullable String parent, Role role, float pivotX, float pivotY, float pivotZ, float pitch, List<Cube> cubes, float phase,
                    int side)
        {
            this(name, parent, role, pivotX, pivotY, pivotZ, pitch, cubes, phase, side, 0);
        }
    }

    public record Plan(List<Bone> bones)
    {
        public List<Bone> of(Role role)
        {
            return bones.stream().filter(bone -> bone.role() == role).toList();
        }
    }

    /** A frame's dimensions before the seed stretches them. */
    record Frame(float length, float width, float height, float legLength, float legThick, float head, float tooth, float claw)
    {
        static Frame of(FrameSize size)
        {
            return switch (size)
            {
                case SMALL -> new Frame(10, 7, 5, 5, 2, 5, 1, 2);
                case MEDIUM -> new Frame(16, 11, 8, 9, 3, 7, 1, 3);
                case LARGE -> new Frame(23, 15, 11, 13, 5, 10, 1, 3);
            };
        }
    }

    private AbominationBodyPlan()
    {
    }

    public static Plan of(AbominationDesign design)
    {
        if (design.biped())
            return BipedBodyPlan.of(design);
        var random = new Random(design.seed() * 31 + design.size().ordinal());
        var frame = Frame.of(design.size());
        var bones = new ArrayList<Bone>();

        float length = Math.round(frame.length() * vary(random, 0.85F, 1.2F));
        float width = Math.round(frame.width() * vary(random, 0.85F, 1.15F));
        float height = Math.round(frame.height() * vary(random, 0.85F, 1.15F));
        float legLength = Math.max(2, Math.round(frame.legLength() * vary(random, 0.8F, 1.25F)));
        float legThick = frame.legThick();
        float hunch = (float) Math.toRadians(vary(random, -4, 8));

        // The torso hangs from a root at its middle, its underside where the legs end
        float bodyY = GROUND - legLength - height / 2;
        bones.add(new Bone("torso", null, Role.TORSO, 0, bodyY, 0, hunch, List.of(new Cube(Region.HIDE, -width / 2, -height / 2, -length / 2, width, height,
                length)), 0, 0));

        legs(design, frame, bones, length, width, height, legLength, legThick);
        var head = head(design, frame, random, bones, length, width, height, null);
        if (design.has(AbominationPart.HORNS))
            horns(random, bones, head);
        if (design.has(AbominationPart.EARS))
            ears(random, bones, head);
        if (design.has(AbominationPart.SPIT))
            gland(random, bones, head);
        // From a random of its own, so the parts laid after keep the look they had without it
        if (design.has(AbominationPart.BELLOWS))
            throatSacs(new Random(design.seed() ^ BELLOWS_SALT), bones, head);
        // How far past the flanks the sacs reach, so folded wings lie over them
        float flank = width / 2;
        if (design.has(AbominationPart.POUCH))
            flank = sacs(random, bones, length, width, height);
        if (design.has(AbominationPart.ARMS))
            arms(frame, random, bones, length, width, height, legLength, legThick, Float.NaN, 0);
        tail(random, bones, length, width, height, length / 2 - 1, 0);
        // The seat takes the middle of the back; trims and a dorsal fin keep behind or before it
        float[] seat = design.has(AbominationPart.SADDLE_BACK) ? saddle(random, bones, length, width, height) : null;
        if (design.has(AbominationPart.FINS))
            fins(random, bones, length, width, height, seat, design.has(AbominationPart.WINGS));
        if (design.has(AbominationPart.WINGS))
            wings(random, bones, length, height, flank, design.size() != FrameSize.SMALL);
        if (design.has(AbominationPart.CARAPACE))
            carapace(bones, length, width, height, seat);
        else
            trims(design.form(), random, bones, length, width, height, seat);
        if (design.has(AbominationPart.SPINES))
            spines(design.size(), random, bones, length, width, height, seat);
        // A graft's growth from a random of its own, so the body under it keeps the look it had
        if (design.graft() != null)
            growth(design.graft().expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.HABIT), design.size(), new Random(design.seed() ^ GROWTH_SALT),
                    bones, length, width, height, head, seat, design.form().kind() == net.voxelindustry.voidheart.common.content.abomination.BuiltInForm.FLESH);
        // Addons' form and parts last, from a random of their own, so a body's own parts keep the look they had
        BodyContributors.build(design.form(), design.parts(), design.size(), design.seed(), length, width, height, head.width(), head.height(), head.depth(), head.top(),
                head.front(), seat, bones);
        return new Plan(List.copyOf(bones));
    }

    private static void legs(AbominationDesign design, Frame frame, List<Bone> bones, float length, float width, float height, float legLength, float legThick)
    {
        boolean clawed = design.has(AbominationPart.CLAWS);
        int pairs = design.has(AbominationPart.LEGS) ? 3 : 2;
        // Legs hang from the torso's underside, inset from its sides and ends so no face lies in the torso's planes, the thicker clawed forelegs too
        float inset = (clawed ? legThick + 1 : legThick) / 2 + 0.5F;
        float frontZ = -length / 2 + inset;
        float backZ = length / 2 - inset;
        for (int pair = 0; pair < pairs; pair++)
        {
            float z = pairs == 1 ? 0 : frontZ + (backZ - frontZ) * pair / (pairs - 1);
            boolean fore = pair == 0;
            float thick = fore && clawed ? legThick + 1 : legThick;
            for (int side = -1; side <= 1; side += 2)
            {
                // On a narrow body the legs stand out past its flanks rather than cross under it
                float x = side * Math.max(width / 2 - thick / 2 - 0.5F, thick / 2 + 0.3F);
                // The leg's root sinks a pixel into the torso; its foot stands on the ground
                var cubes = new ArrayList<Cube>();
                cubes.add(new Cube(Region.LIMB, -thick / 2, -1, -thick / 2, thick, legLength + 1, thick));
                cubes.add(cuff(thick, thick, 0.2F + pair * 0.13F, SEAM_PROUD + pair * 0.06F));
                if (fore && clawed)
                    claws(frame, cubes, thick, legLength);
                if (design.has(AbominationPart.HOOKED_LEGS))
                    hook(frame, cubes, thick, legLength);
                // Diagonal legs step together; a middle pair steps against both
                float phase = (pair % 2 == 0) == (side < 0) ? 0 : (float) Math.PI;
                bones.add(new Bone("leg_" + pair + (side < 0 ? "_left" : "_right"), "torso", Role.LEG, x, height / 2, z, 0, cubes, phase, side));
            }
        }
    }

    static Cube cuff(float width, float depth, float from, float proud)
    {
        return new Cube(Region.SEAM, -width / 2 - proud, from, -depth / 2 - proud, width + 2 * proud, SEAM_BAND, depth + 2 * proud);
    }

    private static void claws(Frame frame, List<Cube> cubes, float thick, float legLength)
    {
        float claw = frame.claw();
        // Three hooks out of the foot's front, lifted off the ground so they never share the sole's plane. The outer two stand in from the foot's sides
        // and a little higher, the middle one reaches further, so no two share a face
        for (int hook = -1; hook <= 1; hook++)
        {
            float lift = hook == 0 ? 0 : 0.15F;
            float reach = hook == 0 ? 0.5F : 0;
            cubes.add(new Cube(Region.CLAW, hook * (thick / 2 - 0.75F) - 0.5F, legLength - 1.5F - lift, -thick / 2 - claw - reach + 0.5F, 1, 1, claw + reach));
        }
    }

    /**
     * A hooked spur out of the back of the foot, sunk half a pixel into it, lifted off the ground and off the claws' planes, to hold a wall by.
     */
    static void hook(Frame frame, List<Cube> cubes, float thick, float legLength)
    {
        float reach = frame.claw() - 0.5F;
        cubes.add(new Cube(Region.CLAW, -0.5F, legLength - 1.95F, thick / 2 - 0.5F, 1, 1, reach + 0.5F));
        // A second, shorter hook higher up the shin, so it reads as a climbing limb from the side
        cubes.add(new Cube(Region.CLAW, -0.4F, legLength * 0.45F - 0.35F, thick / 2 - 0.5F, 0.8F, 0.8F, Math.max(1.2F, reach * 0.6F) + 0.5F));
    }

    /** The head's box in its bone's frame: its front face at {@code front}, its top at {@code top}, its back at 1. */
    record Head(float width, float height, float depth, float top, float front, boolean maw)
    {
    }

    /**
     * Where an upright body's head sits, in its shoulders' frame.
     *
     * @param chin    the height of its underside
     * @param z       its middle, or its face when {@code sunk} in the chest
     * @param cocked  how far it tilts to one side
     */
    record Neck(float x, float chin, float z, boolean sunk, float cocked)
    {
    }

    /** The head and what it wears, grown out of the torso's front, or set on an upright body's neck. */
    static Head head(AbominationDesign design, Frame frame, Random random, List<Bone> bones, float length, float width, float height, @Nullable Neck neck)
    {
        boolean maw = design.has(AbominationPart.MAW);
        float size = frame.head() * vary(random, 0.85F, 1.15F);
        float headWidth = Math.round(maw ? size * 1.3F : size);
        float headHeight = Math.round(size * vary(random, 0.8F, 1F));
        float headDepth = Math.round(size * vary(random, 0.9F, 1.3F));
        // Never as wide as the torso, so their sides keep apart
        if (headWidth == width)
            headWidth -= 1;
        // On a half-pixel grid set off by 0.3, so its top and underside never lie in the torso's
        float lift = half(vary(random, -0.2F, 0.3F) * height) + 0.3F;

        // The head grows out of the torso's front, its back a pixel inside it. A fifth of a pixel wider than whole, its flanks never meet a leg's or
        // the torso's
        var shape = new Head(headWidth, headHeight, headDepth, -headHeight / 2 - 0.5F, -headDepth + 1, maw);
        var headCubes = new ArrayList<Cube>();
        headCubes.add(new Cube(Region.HIDE, -headWidth / 2 - 0.1F, shape.top(), shape.front(), headWidth + 0.2F, headHeight, headDepth));
        float collarWidth = headWidth + 0.2F + 2 * SEAM_PROUD;
        headCubes.add(new Cube(Region.SEAM, -collarWidth / 2, shape.top() - SEAM_PROUD, -0.15F - SEAM_BAND, collarWidth, headHeight + 2 * SEAM_PROUD,
                SEAM_BAND));
        if (design.has(AbominationPart.EYES))
            eyes(random, headCubes, shape);
        else if (design.form() == FrameForm.WRAITH && neck == null)
            sockets(headCubes, shape);
        if (design.has(AbominationPart.FEEDING_MOUTH))
            feedingMouth(frame, headCubes, shape);
        if (neck == null)
            bones.add(new Bone("head", "torso", Role.HEAD, 0, -lift, -length / 2, 0, List.copyOf(headCubes), 0, 0));
        else
            bones.add(new Bone("head", "shoulders", Role.HEAD, neck.x() + 0.09F, neck.chin() - headHeight / 2 + 0.5F,
                    neck.sunk() ? neck.z() + headDepth - 1 : neck.z() + headDepth / 2 - 1, 0, List.copyOf(headCubes), neck.sunk() ? 1 : 0, 0, neck.cocked()));

        if (!maw)
            return shape;
        // An underslung jaw jutting past the head's snout, its teeth standing over its rim
        float jawWidth = headWidth - 1.2F;
        float jawHeight = Math.max(2, Math.round(headHeight * 0.45F));
        float jawDepth = headDepth + 1;
        var cubes = new ArrayList<Cube>();
        // Its back stops half a pixel short of the head's, inside it
        cubes.add(new Cube(Region.HIDE, -jawWidth / 2, -0.5F, -jawDepth, jawWidth, jawHeight, jawDepth - 0.5F));
        float tooth = frame.tooth();
        int teeth = Math.max(2, (int) (jawWidth / 2));
        // A narrow jaw's teeth stand out past it rather than in each other
        float row = Math.max(jawWidth - 1 - tooth, (teeth - 1) * (tooth + 0.23F));
        for (int i = 0; i < teeth; i++)
        {
            float x = -(row + tooth) / 2 + i * row / Math.max(1, teeth - 1);
            cubes.add(new Cube(Region.TOOTH, x, -2 * tooth + 0.5F, -jawDepth + 0.5F, tooth, 2 * tooth, tooth));
        }
        bones.add(new Bone("jaw", "head", Role.JAW, 0, headHeight / 2 - 0.5F, 1, 0, cubes, 0, 0));
        return shape;
    }

    /**
     * A feeding mouth: a tube jutting from the lower face, its back half a pixel inside the head, and a ring of four teeth standing out round its tip,
     * each set off its faces by more than a tenth of a pixel so none shares a plane with it.
     */
    private static void feedingMouth(Frame frame, List<Cube> cubes, Head head)
    {
        // Within the head's width, and below where eyes may sit on the upper face, hanging under a small head's chin if it must
        float tube = Math.max(1.2F, Math.min(3.2F, head.width() - 1.4F));
        float length = Math.max(2.5F, head.depth() * 0.6F);
        float y = head.top() + Math.max(2.2F, head.height() * 0.55F) + 0.25F;
        float x = -tube / 2 + 0.05F;
        float front = head.front() - length;
        cubes.add(new Cube(Region.HIDE, x, y, front, tube, tube, length + 0.5F));
        float tooth = frame.tooth();
        float out = 0.35F;
        for (int corner = 0; corner < 4; corner++)
        {
            float tx = (corner & 1) == 0 ? x - out : x + tube + out - tooth;
            float ty = (corner & 2) == 0 ? y - out : y + tube + out - tooth;
            // As deep as wide, so it unwraps within the tooth's region, standing out of the tube's tip
            cubes.add(new Cube(Region.TOOTH, tx, ty, front - tooth * 0.6F, tooth, tooth, tooth));
        }
    }

    /**
     * Eyes clustered on the upper face, each two pixels square and standing proud of it by a little more than the last, so no two fronts share a plane.
     * Set apart far enough that no two touch.
     */
    private static void eyes(Random random, List<Cube> cubes, Head head)
    {
        int wanted = Math.max(2, Math.min(5, (int) (head.width() / 2.2F)));
        float spanX = head.width() / 2 - 1.3F;
        float upper = head.top() + 0.6F;
        float lower = head.top() + Math.max(2.2F, head.height() * 0.55F);
        var placed = new ArrayList<float[]>();
        for (int attempt = 0; attempt < 60 && placed.size() < wanted; attempt++)
        {
            float x = vary(random, -spanX, spanX);
            float y = vary(random, upper + 1, lower - 1);
            boolean clear = true;
            for (var other : placed)
                clear &= Math.abs(other[0] - x) > 2.3F || Math.abs(other[1] - y) > 2.3F;
            if (clear)
                placed.add(new float[] { x, y });
        }
        for (int i = 0; i < placed.size(); i++)
        {
            var at = placed.get(i);
            float proud = 0.4F + i * 0.07F;
            cubes.add(new Cube(Region.EYE, at[0] - 1, at[1] - 1, head.front() - proud, 2, 2, 1));
        }
    }

    /** A Wraith's two sunken eyes, on a face that wears none: an upright body has its own, see {@link BipedBodyPlan}. */
    private static void sockets(List<Cube> cubes, Head head)
    {
        float wide = head.width() >= 8 ? 3 : head.width() >= 5 ? 2 : 1;
        float brow = head.top() + Math.max(0.6F, head.height() * 0.16F);
        float apart = Math.max(0.4F, head.width() * 0.09F);
        cubes.add(new Cube(Region.PIT, apart, brow, head.front() - 0.11F, wide, wide, 1));
        cubes.add(new Cube(Region.PIT, -apart - wide, brow + 0.17F, head.front() - 0.15F, wide, wide, 1));
    }

    static void horns(Random random, List<Bone> bones, Head head)
    {
        float size = Math.min(head.width(), head.depth());
        float thick = Math.max(1.5F, Math.round(size * 0.25F * 2) / 2F) + 0.1F;
        float base = Math.max(2, Math.round(size * vary(random, 0.4F, 0.55F))) + 0.3F;
        float tipThick = Math.max(1, thick * 0.6F);
        float tip = Math.max(1.5F, Math.round(base * vary(random, 0.7F, 0.9F))) + 0.2F;
        float lean = (float) Math.toRadians(vary(random, 15, 30));
        float splay = (float) Math.toRadians(vary(random, 15, 28));
        float bend = (float) Math.toRadians(vary(random, 25, 40));
        float x = head.width() / 2 - thick / 2 - 0.35F;
        float z = head.front() + Math.max(thick / 2 + 0.4F, head.depth() * 0.3F);
        for (int side = -1; side <= 1; side += 2)
        {
            var name = side < 0 ? "horn_left" : "horn_right";
            bones.add(new Bone(name, "head", Role.HORN, side * x, head.top() + 0.6F, z, lean,
                    List.of(new Cube(Region.HORN, -thick / 2, -base, -thick / 2, thick, base + 0.6F, thick)), 0, side, side * splay));
            bones.add(new Bone(name + "_tip", name, Role.HORN, 0, -base + 0.3F, 0, bend,
                    List.of(new Cube(Region.HORN, -tipThick / 2, -tip, -tipThick / 2, tipThick, tip + 0.3F, tipThick)), 0, side));
        }
    }

    /**
     * A flared ear at each back corner of the head, a thin leaf of membrane rising out and back, its narrower top a third of a pixel inside it.
     */
    static void ears(Random random, List<Bone> bones, Head head)
    {
        float tall = Math.max(2.5F, Math.round(head.height() * vary(random, 0.7F, 1F))) + 0.2F;
        float broad = Math.max(2, Math.round(head.depth() * vary(random, 0.35F, 0.5F))) + 0.3F;
        float top = Math.max(1.2F, tall * 0.5F);
        float splay = (float) Math.toRadians(vary(random, 30, 45));
        float back = (float) Math.toRadians(vary(random, -25, -10));
        for (int side = -1; side <= 1; side += 2)
        {
            var cubes = List.of(
                    new Cube(Region.WING, -0.25F, -tall, -broad / 2, 0.5F, tall + 0.5F, broad),
                    new Cube(Region.WING, -0.2F, -tall - top + 0.35F, -broad * 0.3F, 0.4F, top, broad * 0.6F));
            bones.add(new Bone(side < 0 ? "ear_left" : "ear_right", "head", Role.EAR, side * (head.width() / 2 - 0.4F), head.top() + 0.8F,
                    1 - Math.min(head.depth() * 0.35F, broad / 2 + 1), back, cubes, 0, side, side * splay));
        }
    }

    static void gland(Random random, List<Bone> bones, Head head)
    {
        float across = Math.clamp(Math.round(head.width() * vary(random, 0.45F, 0.6F)), 2, 6) + 0.15F;
        float hang = Math.clamp(Math.round(head.height() * vary(random, 0.35F, 0.5F)), 2, 5) + 0.25F;
        float along = Math.clamp(Math.round(head.depth() * vary(random, 0.4F, 0.55F)), 2, 5) + 0.35F;
        float bottom = head.top() + head.height();
        bones.add(new Bone("gland", "head", Role.GLAND, 0.07F, bottom - 0.7F, 1 - head.depth() * 0.45F, 0,
                List.of(new Cube(Region.GLAND, -across / 2, 0, -along / 2, across, hang, along)), 0, 0));
    }

    static final long BELLOWS_SALT = 0xB3_770F_5ACL;

    /**
     * The bellows: a sac either side of the throat, hung from the head's flanks near its back and sunk into them, bulging out past them and sagging below
     * the jaw line. Each pivots at its inner top back corner, so it swells outward, forward and down.
     */
    static void throatSacs(Random random, List<Bone> bones, Head head)
    {
        // Odd fractions keep its faces off the head's, the torso's and the collar's planes
        float across = Math.clamp(Math.round(head.width() * vary(random, 0.25F, 0.35F)), 1, 3) + 0.27F;
        float hang = Math.clamp(Math.round(head.height() * vary(random, 0.45F, 0.6F)), 2, 5) + 0.21F;
        float along = Math.clamp(Math.round(head.depth() * vary(random, 0.35F, 0.5F)), 2, 4) + 0.33F;
        float top = head.top() + Math.round(head.height() * 0.4F) + 0.13F;
        for (int side = -1; side <= 1; side += 2)
            bones.add(new Bone(side < 0 ? "throat_sac_left" : "throat_sac_right", "head", Role.THROAT_SAC, side * (head.width() / 2 - 0.35F), top, 0.37F, 0,
                    List.of(new Cube(Region.SAC, side > 0 ? 0 : -across, 0, -along, across, hang, along)), 0, side));
    }

    static final long GROWTH_SALT = 0x5EED_6A4FL;

    /**
     * A graft's growth by its habit: a carpet lies as a mantle of moss along the back, in overlapping lengths; a creeper trails down both flanks below
     * the belly; a stalk stands as fronds either side of the spine; a canopy crowns the head, a tuft on a small one. A root shows only as veins under the
     * hide, laid by the renderer. In flesh the growth is knotted into the meat: a creeper's trails swell into knots along their length, and a root raises
     * lumps along the back and flanks over its veins. Each box sits at its own odd offset off the body's faces, so none shares their planes or another's.
     */
    static void growth(net.voxelindustry.voidheart.common.content.glebe.Allele habit, FrameSize size, Random random, List<Bone> bones, float length,
                               float width, float height, Head head, float @Nullable [] seat, boolean flesh)
    {
        var cubes = new ArrayList<Cube>();
        switch (habit.kind())
        {
            case CARPET ->
            {
                // Lengths of mantle from nose to rump, each overlapping the next, stepping off the back and flanks by turns
                int pieces = Math.max(2, Math.round(length / 7));
                float from = -length / 2 + 0.7F, to = length / 2 - 0.9F;
                float piece = (to - from) / pieces;
                for (int i = 0; i < pieces; i++)
                {
                    float z0 = from + i * piece - (i > 0 ? 0.45F : 0);
                    float z1 = from + (i + 1) * piece;
                    if (seat != null && z1 > seat[0] && z0 < seat[1])
                        continue;
                    float proud = 0.33F + 0.07F * (i % 2);
                    float lift = 0.61F + 0.09F * (i % 2);
                    cubes.add(new Cube(Region.GROWTH, -width / 2 - proud, -height / 2 - lift, z0, width + 2 * proud, 1, z1 - z0));
                    // A fringe hanging off each flank under it
                    float hang = Math.max(1, Math.round(height * vary(random, 0.25F, 0.45F)));
                    for (int side = -1; side <= 1; side += 2)
                        cubes.add(new Cube(Region.GROWTH, side < 0 ? -width / 2 - proud - 0.13F : width / 2 + proud - 0.42F, -height / 2 - lift + 0.5F,
                                z0 + 0.27F, 0.55F, hang, Math.max(0.6F, z1 - z0 - 0.54F)));
                }
            }
            case CREEPER ->
            {
                int strands = Math.max(2, Math.round(length / 5));
                for (int side = -1; side <= 1; side += 2)
                    for (int i = 0; i < strands; i++)
                    {
                        float z = -length / 2 + 1.2F + (length - 2.4F) * (i + (side < 0 ? 0.3F : 0.7F)) / strands;
                        float trail = height * vary(random, 0.7F, 1) + vary(random, 1, 3);
                        float proud = 0.38F + 0.04F * (i % 3);
                        cubes.add(new Cube(Region.GROWTH, side < 0 ? -width / 2 - proud : width / 2 + proud - 0.5F, -height / 2 + 0.6F + 0.11F * (i % 2),
                                z - 0.41F, 0.5F, trail, 0.82F));
                        // Knotted into meat, each trail swells twice along its length, each knot at its own height and size
                        if (flesh)
                            for (int knot = 1; knot <= 2; knot++)
                            {
                                float k = 1.1F + 0.13F * knot + 0.07F * (i % 3);
                                float x = side < 0 ? -width / 2 - proud - k / 2 + 0.33F : width / 2 + proud - 0.33F - k / 2 + 0.17F;
                                cubes.add(new Cube(Region.GROWTH, x, -height / 2 + 0.6F + trail * knot / 3F - k / 2 + 0.09F * knot, z - k / 2 + 0.03F * knot, k, k, k));
                            }
                    }
            }
            case STALK ->
            {
                int fronds = Math.max(3, Math.round(length / 3));
                for (int i = 0; i < fronds; i++)
                {
                    float z = -length / 2 + 1.1F + (length - 2.2F) * (i + 0.5F) / fronds;
                    if (seat != null && z > seat[0] - 0.4F && z < seat[1] + 0.4F)
                        continue;
                    int side = i % 2 == 0 ? -1 : 1;
                    float tall = Math.max(2, Math.round(height * vary(random, 0.4F, 0.75F))) + 0.13F * (i % 3);
                    float lean = side * (float) Math.toRadians(vary(random, 10, 24));
                    bones.add(new Bone("frond_" + i, "torso", Role.GROWTH, side * Math.max(1.3F, width * 0.33F), -height / 2 + 0.37F, z,
                            (float) Math.toRadians(vary(random, -12, 12)),
                            List.of(new Cube(Region.GROWTH, -0.23F, -tall, -0.79F, 0.46F, tall + 0.37F, 1.58F)), 0, side, lean));
                }
            }
            case CANOPY ->
            {
                // Over the head's top, from behind its front to its back; a small body bears a tuft
                float crown = size == FrameSize.SMALL ? 0 : 1;
                float deep = Math.max(2, head.depth() * (size == FrameSize.SMALL ? 0.4F : 0.8F));
                float wide = size == FrameSize.SMALL ? Math.max(1.5F, head.width() * 0.4F) : head.width() + 0.86F;
                var crownCubes = new ArrayList<Cube>();
                crownCubes.add(new Cube(Region.GROWTH, -wide / 2, head.top() - 1.53F - crown, head.front() + 0.47F, wide, 1.9F + crown, deep));
                if (size != FrameSize.SMALL)
                    crownCubes.add(new Cube(Region.GROWTH, -wide / 3, head.top() - 2.71F - crown, head.front() + 0.47F + deep * 0.2F, wide * 2 / 3,
                            1.4F, deep * 0.6F));
                bones.add(new Bone("crown", "head", Role.GROWTH, 0, 0, 0, 0, crownCubes, 0, 0));
            }
            case ROOT ->
            {
                // In flesh the roots raise lumps along the back and down the flanks, over the veins the renderer lays
                if (!flesh)
                    break;
                int lumps = Math.max(3, Math.round(length / 4));
                for (int i = 0; i < lumps; i++)
                {
                    float z = -length / 2 + 1.3F + (length - 2.6F) * (i + 0.5F) / lumps;
                    if (seat != null && z > seat[0] - 0.6F && z < seat[1] + 0.6F)
                        continue;
                    float k = 1.2F + 0.11F * (i % 4) + vary(random, 0, 0.4F);
                    float across = (i % 3 - 1) * width * 0.27F + 0.07F * i;
                    if (i % 2 == 0)
                        cubes.add(new Cube(Region.GROWTH, across - k / 2, -height / 2 - k + 0.41F + 0.03F * i, z - k / 2, k, k, k));
                    else
                    {
                        int side = i % 4 == 1 ? -1 : 1;
                        float x = side < 0 ? -width / 2 - k + 0.43F + 0.02F * i : width / 2 - 0.43F - 0.02F * i;
                        cubes.add(new Cube(Region.GROWTH, x, -height / 2 + height * 0.3F + 0.05F * i, z - k / 2, k, k, k));
                    }
                }
            }
            default ->
            {
            }
        }
        if (!cubes.isEmpty())
            bones.add(new Bone("growth", "torso", Role.GROWTH, 0, 0, 0, 0, cubes, 0, 0));
    }

    /**
     * Quills in two rows down the back, either side of its line, none over the seat. Each is its own bone so it can lie back at rest and stand up when
     * struck; they lean apart at the roots, so none lies in another's planes.
     */
    static void spines(FrameSize size, Random random, List<Bone> bones, float length, float width, float height, float @Nullable [] seat)
    {
        float quill = size == FrameSize.LARGE ? 1 : size == FrameSize.MEDIUM ? 0.8F : 0.6F;
        int perRow = Math.max(2, Math.round(length / 4));
        float first = -length / 2 + 1.5F;
        float last = length / 2 - 1.5F;
        int index = 0;
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * Math.max(0.9F, width * vary(random, 0.18F, 0.28F));
            for (int i = 0; i < perRow; i++)
            {
                float z = first + (last - first) * (i + (side < 0 ? 0.25F : 0.75F)) / perRow;
                if (seat != null && z > seat[0] - 0.5F && z < seat[1] + 0.5F)
                    continue;
                float tall = Math.max(2, Math.round(height * vary(random, 0.55F, 0.85F))) + 0.1F * (index % 4);
                float lean = (float) -Math.toRadians(vary(random, 40, 58));
                float splay = side * (float) Math.toRadians(vary(random, 6, 14));
                bones.add(new Bone("spine_" + index++, "torso", Role.SPINE, x, -height / 2 + 0.4F, z, lean,
                        List.of(new Cube(Region.SPINE, -quill / 2, -tall, -quill / 2, quill, tall + 0.4F, quill)), 0, side, splay));
            }
        }
    }

    /**
     * Bands of shell across the back, each overhanging the flanks and hanging a third of the way down them, each overlapping the next a little, none over
     * the seat. Neighbours differ in width and height, so their faces keep apart, and both are off the head's grid, whose back sinks under the first.
     */
    static void carapace(List<Bone> bones, float length, float width, float height, float @Nullable [] seat)
    {
        int bands = Math.max(3, Math.round(length / 5));
        float step = (length - 1) / bands;
        var cubes = new ArrayList<Cube>();
        for (int i = 0; i < bands; i++)
        {
            float z = -length / 2 + 0.5F + i * step - 0.3F;
            float depth = step + 0.6F;
            if (seat != null && z < seat[1] && z + depth > seat[0])
                continue;
            float across = width + 1.45F + (i % 2) * 0.3F;
            float top = -height / 2 - 1.15F - (i % 2) * 0.15F - i * 0.03F;
            float bottom = -height / 2 + height * 0.35F + i * 0.05F;
            cubes.add(new Cube(Region.CARAPACE, -across / 2, top, z, across, bottom - top, depth));
        }
        if (!cubes.isEmpty())
            bones.add(new Bone("carapace", "torso", Role.CARAPACE, 0, 0, 0, 0, List.copyOf(cubes), 0, 0));
    }

    /**
     * A sac slung on each flank like a saddlebag, a pixel sunk into it, behind the middle and within the torso's height so it never meets a leg's root.
     * Set off from the half-pixel grid by fifths, so none of its faces lies in the torso's, a leg's or a trim's plane.
     */
    private static float sacs(Random random, List<Bone> bones, float length, float width, float height)
    {
        float out = Math.max(3, Math.round(width * vary(random, 0.35F, 0.45F)));
        float tall = Math.max(2, Math.min(height - 1, Math.round(height * vary(random, 0.55F, 0.7F))));
        float along = Math.max(2, Math.round(length * vary(random, 0.3F, 0.4F)));
        float top = -height / 2 + (height - tall) / 2 + 0.3F;
        float back = Math.min(length / 2 - 1.2F, length * 0.1F + along / 2) + 0.35F;
        for (int side = -1; side <= 1; side += 2)
        {
            float inner = width / 2 - 1.2F;
            float x = side < 0 ? -inner - out : inner;
            bones.add(new Bone(side < 0 ? "sac_left" : "sac_right", "torso", Role.SAC, 0, 0, 0, 0, List.of(new Cube(Region.SAC, x, top, back - along, out,
                    tall, along)), 0, side));
        }
        return width / 2 - 1.2F + out;
    }

    /**
     * A broad seat over the middle of the back, a little before it, sunk a third of a pixel into it: a pommel rising at its front and a cantle at its
     * back, both narrower than the seat. Set off the half-pixel grid by fractions, so no face lies in the torso's or a trim's plane.
     *
     * @return the stretch along the back it takes, from front to back, which trims and a dorsal fin keep out of
     */
    private static float[] saddle(Random random, List<Bone> bones, float length, float width, float height)
    {
        float seatWidth = Math.max(3, width - 1.4F);
        float seatDepth = Math.max(4, Math.round(length * vary(random, 0.42F, 0.5F))) + 0.3F;
        float front = -seatDepth / 2 - Math.round(length * 0.05F) - 0.15F;
        float top = -height / 2 - 1.2F;
        float pommel = Math.max(2, seatWidth * 0.45F) + 0.1F;
        float cantle = Math.max(2.5F, seatWidth * 0.75F) + 0.2F;
        var cubes = List.of(
                new Cube(Region.SADDLE, -seatWidth / 2, top, front, seatWidth, 1.5F, seatDepth),
                new Cube(Region.SADDLE, -pommel / 2, top - 1.45F, front - 0.35F, pommel, 1.7F, 1.4F),
                new Cube(Region.SADDLE, -cantle / 2, top - 1.15F, front + seatDepth - 1.55F, cantle, 1.4F, 1.8F));
        bones.add(new Bone("saddle", "torso", Role.SADDLE, 0, 0, 0, 0, cubes, 0, 0));
        return new float[] { front - 0.6F, front + seatDepth + 0.6F };
    }

    /**
     * A fin standing up along the back, behind the seat if there is one, and a fin reaching flat from each flank a little below its top. Each is half a
     * pixel thick and sunk into the torso, its faces off the torso's planes.
     */
    private static void fins(Random random, List<Bone> bones, float length, float width, float height, float @Nullable [] seat, boolean winged)
    {
        float tall = Math.max(2, Math.round(height * vary(random, 0.45F, 0.65F))) + 0.5F;
        float from = seat == null ? -length * vary(random, 0.3F, 0.15F) : seat[1];
        float to = length / 2 - 0.7F;
        if (to - from >= 2)
            bones.add(new Bone("fin_dorsal", "torso", Role.FIN, 0, -height / 2, 0, 0, List.of(new Cube(Region.FIN, -0.25F, -tall + 0.4F, from, 0.5F, tall,
                    Math.min(to - from, 20))), 0, 0));

        float reach = Math.max(2, Math.round(width * vary(random, 0.3F, 0.45F))) + 0.3F;
        float along = Math.max(2, Math.round(length * vary(random, 0.2F, 0.3F))) + 0.2F;
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * (width / 2 - 0.6F);
            float lean = (float) Math.toRadians(side * vary(random, 8, 18));
            // Under a folded wing's strut when it has wings, so the two never meet
            float y = winged ? -height / 2 + Math.max(2.85F, height * 0.45F) : -height / 2 + 1.35F;
            bones.add(new Bone(side < 0 ? "fin_left" : "fin_right", "torso", Role.FIN, x, y, -length * 0.22F, 0,
                    List.of(new Cube(Region.FIN, side < 0 ? -reach : 0, -0.25F, -along / 2, reach, 0.5F, along)), 0, side, lean));
        }
    }

    /**
     * A wing folded along each flank, its root a little outside it so the membrane never lies in the torso's or a sac's plane. A Medium or Large wing has
     * a tip panel hinged at the membrane's lower edge, a little thinner so the two never share a face once it opens out level with it.
     */
    private static void wings(Random random, List<Bone> bones, float length, float height, float flank, boolean tipped)
    {
        float depth = Math.min(16, Math.max(5, Math.round(length * vary(random, 0.7F, 0.85F))));
        float drop = Math.min(32 - depth - 1, Math.max(4, Math.round(height * vary(random, 0.9F, 1.2F))));
        float tipDepth = depth - 2.1F;
        float tipDrop = Math.min(31 - (float) Math.ceil(tipDepth), Math.max(3, Math.round(drop * WING_TIP_SHARE)));
        float strut = 1.2F;
        float z = -length / 2 + Math.max(1.5F, length * 0.18F);
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * (flank + 0.55F);
            var name = side < 0 ? "wing_left" : "wing_right";
            var cubes = List.of(
                    new Cube(Region.LIMB, -strut / 2, -strut / 2, -0.4F, strut, strut, depth + 0.4F),
                    // The membrane hangs from inside the strut, its far edge a little short of the strut's tip
                    new Cube(Region.WING, -0.25F, 0.1F, 0.3F, 0.5F, drop, depth - 1.1F));
            bones.add(new Bone(name, "torso", Role.WING, x, -height / 2 + 0.85F, z, 0, cubes, 0, side, -side * WING_FLARE));
            if (tipped)
                bones.add(new Bone(name + "_tip", name, Role.WING_TIP, 0, drop - 0.3F, 0, 0,
                        List.of(new Cube(Region.WING, -0.2F, 0, 0.6F, 0.4F, tipDrop, tipDepth)), 0, side, -side * WING_TIP_FOLD));
        }
    }

    /**
     * A pair of jointed arms folded under the chest, between the forelegs: an upper arm reaching down and forward, a thinner forearm bent further forward,
     * and fingers a pixel thick from its end, the middle one longest. Its root sinks a pixel into the torso, and thicknesses and offsets keep every face out
     * of the torso's, the legs' and the head's planes.
     *
     * @param at   where along the torso they grow, or not a number for a beast's place at its front
     * @param turn how much further back they reach, for a torso stood on end
     */
    static void arms(Frame frame, Random random, List<Bone> bones, float length, float width, float height, float legLength, float legThick,
                     float at, float turn)
    {
        float thick = Math.max(1.5F, legThick - 0.5F);
        float foreThick = thick - 0.4F;
        float upper = Math.max(3, Math.round(legLength * vary(random, 0.75F, 0.9F)));
        float fore = Math.max(3, Math.round(legLength * vary(random, 0.65F, 0.8F)));
        float finger = Math.min(3, frame.claw());
        int fingers = foreThick >= 2.5F ? 3 : 2;
        // Never into each other, however narrow the body
        float x = Math.max(thick / 2 + 0.23F, Math.min(width / 2 - thick / 2 - 0.7F, thick / 2 + 0.35F + width * 0.1F));
        // Nor their cuffs' flanks in the torso's
        if (Math.abs(x + thick / 2 + SEAM_PROUD - 0.03F - width / 2) < 0.08F)
            x += 0.17F;
        float z = Float.isNaN(at) ? -length / 2 + thick / 2 + 0.85F : at;
        // Reaching down and forward, the forearm bent further forward so the hands show past the chin
        float pitch = (float) Math.toRadians(vary(random, -50, -38)) + turn;
        float bend = (float) Math.toRadians(vary(random, -40, -25));
        for (int side = -1; side <= 1; side += 2)
        {
            var name = side < 0 ? "left" : "right";
            bones.add(new Bone("arm_" + name, "torso", Role.ARM, side * x, height / 2 - 1, z, pitch, List.of(new Cube(Region.LIMB, -thick / 2, -0.5F,
                    -thick / 2, thick, upper + 0.5F, thick), cuff(thick, thick, 1.5F, SEAM_PROUD - 0.03F)), 0, side));

            var cubes = new ArrayList<Cube>();
            cubes.add(new Cube(Region.LIMB, -foreThick / 2, -0.6F, -foreThick / 2, foreThick, fore + 0.6F, foreThick));
            // Fingers fan out past a thin forearm, a little apart so no two share a flank
            float span = Math.max(foreThick + 0.6F, fingers * 1.1F);
            for (int i = 0; i < fingers; i++)
            {
                float spread = fingers == 1 ? 0 : (float) i / (fingers - 1);
                float fx = -span / 2 + spread * (span - 1);
                boolean middle = fingers == 3 && i == 1 || fingers == 2 && i == 0;
                float reach = middle ? finger : Math.max(1.5F, finger - 0.75F);
                cubes.add(new Cube(Region.CLAW, fx, fore - 0.85F - i * 0.13F, -0.57F + i * 0.17F, 1, reach + 0.85F, 1));
            }
            bones.add(new Bone("forearm_" + name, "arm_" + name, Role.FOREARM, 0, upper, 0, bend, List.copyOf(cubes), 0, side));
        }
    }

    /** @param lift how much further its root turns up, for a torso stood on end */
    static void tail(Random random, List<Bone> bones, float length, float width, float height, float root, float lift)
    {
        int links = random.nextInt(4);
        float thick = Math.max(1, Math.round(Math.min(width, height) * 0.4F));
        String parent = "torso";
        float pivotZ = root;
        float pivotY = vary(random, -0.25F, 0.15F) * height;
        for (int link = 0; link < links; link++)
        {
            float linkLength = Math.max(2, Math.round(length * vary(random, 0.2F, 0.35F)));
            // Each link thinner than the one it hangs from, so their flanks never share a plane
            float linkThick = thick * (1 - link * 0.22F);
            var name = "tail_" + link;
            var cubes = new ArrayList<Cube>();
            cubes.add(new Cube(Region.HIDE, -linkThick / 2, -linkThick / 2, 0, linkThick, linkThick, linkLength + 0.5F));
            if (link == 0)
            {
                float collar = linkThick + 2 * SEAM_PROUD;
                cubes.add(new Cube(Region.SEAM, -collar / 2, -collar / 2, 1.2F, collar, collar, SEAM_BAND));
            }
            // Off an upright body's middle, clear of the planes of what grows down its back
            bones.add(new Bone(name, parent, Role.TAIL, link == 0 && lift != 0 ? 0.11F : 0, pivotY, pivotZ, (float) Math.toRadians(vary(random, -25, 10)) + (link == 0 ? lift : 0),
                    List.copyOf(cubes), link, 0));
            parent = name;
            pivotY = 0;
            pivotZ = linkLength;
        }
    }

    /** Swellings for Flesh, boulders for Earth, plates for Metal and bare ribs for Wraith, along the back, none under the seat; an addon's form lays its own, see BodyContributors. */
    static void trims(FrameForm form, Random random, List<Bone> bones, float length, float width, float height, float @Nullable [] seat)
    {
        var cubes = new ArrayList<Cube>();
        switch (form.kind())
        {
            case null ->
            {
            }
            case FLESH ->
            {
                int swellings = 2 + random.nextInt(3);
                for (int i = 0; i < swellings; i++)
                {
                    float size = Math.max(2, Math.round(Math.min(width, length) * vary(random, 0.2F, 0.35F)));
                    float x = vary(random, -0.4F, 0.4F) * width;
                    float z = vary(random, -0.4F, 0.4F) * length;
                    cubes.add(new Cube(Region.TRIM, apart(clamp(half(x - size / 2), width) + i * 0.11F, size, width), -height / 2 - size + 1.5F - i * 0.13F,
                            apart(clamp(half(z - size / 2), length) + i * 0.17F, size, length), size, size, size));
                }
            }
            case EARTH ->
            {
                int stones = 2 + random.nextInt(3);
                for (int i = 0; i < stones; i++)
                {
                    float across = Math.max(2, Math.round(width * vary(random, 0.3F, 0.55F)));
                    float tall = Math.max(2, Math.round(height * vary(random, 0.35F, 0.6F)));
                    float along = Math.max(2, Math.round(length * vary(random, 0.15F, 0.3F)));
                    float x = vary(random, -0.3F, 0.3F) * width;
                    float z = vary(random, -0.4F, 0.4F) * length;
                    cubes.add(new Cube(Region.TRIM, apart(clamp(half(x - across / 2), width) + i * 0.11F, across, width), -height / 2 - tall + 1.5F - i * 0.13F,
                            apart(clamp(half(z - along / 2), length) + i * 0.17F, along, length), across, tall, along));
                }
            }
            case METAL ->
            {
                int plates = 2 + random.nextInt(2);
                // The plates and the gaps between them fill the back but stop short of both its ends
                float along = (length - plates - 0.5F) / plates;
                for (int i = 0; i < plates; i++)
                {
                    // Each plate overhangs the flanks and sits half sunk in the back; plates stand apart along it
                    float z = -length / 2 + 0.75F + i * (along + 1);
                    cubes.add(new Cube(Region.TRIM, -width / 2 - 0.5F, -height / 2 - 1.5F, z, width + 1, 2, along));
                }
            }
            case WRAITH ->
            {
                // Its ribs lie over its hide, each reaching down both flanks to its own length, a spur of its spine standing over most of them. Odd
                // fractions keep them out of a fin's or a sac's planes
                int ribs = Math.max(2, Math.min(5, Math.round(length / 3)));
                float apart = (length - 2) / ribs;
                for (int i = 0; i < ribs; i++)
                {
                    float proud = 0.55F + i * 0.05F;
                    float reach = Math.max(2, Math.round(height * vary(random, 0.45F, 0.75F))) + i * 0.13F;
                    float z = -length / 2 + 0.8137F + i * apart;
                    cubes.add(new Cube(Region.TRIM, -width / 2 - proud, -height / 2 - proud, z, width + 2 * proud, reach, 1));
                    if (random.nextInt(4) == 0)
                        continue;
                    float tall = Math.max(1.5371F, height * vary(random, 0.2F, 0.4F));
                    cubes.add(new Cube(Region.TRIM, -0.6F, -height / 2 - proud - tall, z - 0.1723F, 1.2F, tall + 0.3F, 1.3391F));
                }
            }
        }
        if (seat != null)
            cubes.removeIf(cube -> cube.z() < seat[1] && cube.z() + cube.depth() > seat[0]);
        if (!cubes.isEmpty())
            bones.add(new Bone("trim", "torso", Role.TRIM, 0, 0, 0, 0, List.copyOf(cubes), 0, 0));
    }

    /** Moves a trim a little along an axis where one of its faces would lie in the torso's, so the two never fight. */
    private static float apart(float corner, float size, float span)
    {
        boolean flush = Math.abs(corner + span / 2) < 0.1F || Math.abs(corner + size - span / 2) < 0.1F;
        return flush ? corner + 0.25F : corner;
    }

    /**
     * Rounds to the half pixel. Trims stand on this grid, each set off by its index, so two never share a plane by chance.
     */
    static float half(float value)
    {
        return Math.round(value * 2) / 2F;
    }

    /** Keeps a trim's corner where the trim still rests on the torso. */
    private static float clamp(float corner, float span)
    {
        return Math.max(-span / 2 + 0.5F, Math.min(span / 2 - 1.5F, corner));
    }

    static float vary(Random random, float low, float high)
    {
        return low + random.nextFloat() * (high - low);
    }
}
