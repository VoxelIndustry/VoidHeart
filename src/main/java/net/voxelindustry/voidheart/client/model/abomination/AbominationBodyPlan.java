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
 * under the chest, hooks on its feet, fins on its back and flanks, wings folded along its flanks, a seat over its back), and lumps, stones or plates by
 * its form, kept clear of the seat. The seed
 * stretches and squeezes each piece within its size's bounds, so that no two bodies look alike, and the same design always looks the same. Pure, in model
 * pixels with y down and the feet at {@link #GROUND}, the head toward -z.
 * <p>
 * Pieces whose size varies sample a texture region of one even material, so any box laid anywhere in it reads right; teeth and claws keep one size and a
 * painted place of their own. Every box sinks into the piece it grows from, so no two faces share a plane.
 */
public final class AbominationBodyPlan
{
    public static final float GROUND = 24;

    /** The texture sheet each form is painted on, and its regions. */
    public static final int SHEET_WIDTH  = 128;
    public static final int SHEET_HEIGHT = 160;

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
        SADDLE(0, 128, 64, 32);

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
        /** An upper arm, hung from the chest. */
        ARM,
        /** A forearm and its fingers, hung from the upper arm. */
        FOREARM,
        /** A wing's strut and membrane, folded along a flank at rest. */
        WING,
        /** A fin standing on the back or reaching from a flank. */
        FIN,
        /** The seat over its back, its pommel and cantle. */
        SADDLE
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
     * @param phase  for a leg, where in the stride it moves; for a tail, its link from the root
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
    private record Frame(float length, float width, float height, float legLength, float legThick, float head, float tooth, float claw)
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
        head(design, frame, random, bones, length, width, height);
        // How far past the flanks the sacs reach, so folded wings lie over them
        float flank = width / 2;
        if (design.has(AbominationPart.POUCH))
            flank = sacs(random, bones, length, width, height);
        if (design.has(AbominationPart.ARMS))
            arms(frame, random, bones, length, width, height, legLength, legThick);
        tail(random, bones, length, width, height);
        // The seat takes the middle of the back; trims and a dorsal fin keep behind or before it
        float[] seat = design.has(AbominationPart.SADDLE_BACK) ? saddle(random, bones, length, width, height) : null;
        if (design.has(AbominationPart.FINS))
            fins(random, bones, length, width, height, seat, design.has(AbominationPart.WINGS));
        if (design.has(AbominationPart.WINGS))
            wings(random, bones, length, width, height, flank);
        trims(design.form(), random, bones, length, width, height, seat);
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
    private static void hook(Frame frame, List<Cube> cubes, float thick, float legLength)
    {
        float reach = frame.claw() - 0.5F;
        cubes.add(new Cube(Region.CLAW, -0.5F, legLength - 1.95F, thick / 2 - 0.5F, 1, 1, reach + 0.5F));
        // A second, shorter hook higher up the shin, so it reads as a climbing limb from the side
        cubes.add(new Cube(Region.CLAW, -0.4F, legLength * 0.45F - 0.35F, thick / 2 - 0.5F, 0.8F, 0.8F, Math.max(1.2F, reach * 0.6F) + 0.5F));
    }

    private static void head(AbominationDesign design, Frame frame, Random random, List<Bone> bones, float length, float width, float height)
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
        bones.add(new Bone("head", "torso", Role.HEAD, 0, -lift, -length / 2, 0, List.of(new Cube(Region.HIDE, -headWidth / 2 - 0.1F, -headHeight / 2 - 0.5F,
                -headDepth + 1, headWidth + 0.2F, headHeight, headDepth)), 0, 0));

        if (!maw)
            return;
        // An underslung jaw jutting past the head's snout, its teeth standing over its rim
        float jawWidth = headWidth - 1.2F;
        float jawHeight = Math.max(2, Math.round(headHeight * 0.45F));
        float jawDepth = headDepth + 1;
        var cubes = new ArrayList<Cube>();
        // Its back stops half a pixel short of the head's, inside it
        cubes.add(new Cube(Region.HIDE, -jawWidth / 2, -0.5F, -jawDepth, jawWidth, jawHeight, jawDepth - 0.5F));
        float tooth = frame.tooth();
        int teeth = Math.max(2, (int) (jawWidth / 2));
        for (int i = 0; i < teeth; i++)
        {
            float x = -jawWidth / 2 + 0.5F + i * (jawWidth - 1 - tooth) / Math.max(1, teeth - 1);
            cubes.add(new Cube(Region.TOOTH, x, -2 * tooth + 0.5F, -jawDepth + 0.5F, tooth, 2 * tooth, tooth));
        }
        bones.add(new Bone("jaw", "head", Role.JAW, 0, headHeight / 2 - 0.5F, 1, 0, cubes, 0, 0));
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
     * A wing folded along each flank, its strut along the top and its membrane hanging from it over the flank, the sacs too. Its root stands a little
     * outside the flank, so the membrane's inner face never lies in the torso's or a sac's plane.
     */
    private static void wings(Random random, List<Bone> bones, float length, float width, float height, float flank)
    {
        float depth = Math.min(16, Math.max(5, Math.round(length * vary(random, 0.7F, 0.85F))));
        float drop = Math.min(32 - depth - 1, Math.max(4, Math.round(height * vary(random, 0.9F, 1.2F))));
        float strut = 1.2F;
        float z = -length / 2 + Math.max(1.5F, length * 0.18F);
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * (flank + 0.55F);
            var cubes = List.of(
                    new Cube(Region.LIMB, -strut / 2, -strut / 2, -0.4F, strut, strut, depth + 0.4F),
                    // The membrane hangs from inside the strut, its far edge a little short of the strut's tip
                    new Cube(Region.WING, -0.25F, 0.1F, 0.3F, 0.5F, drop, depth - 1.1F));
            bones.add(new Bone(side < 0 ? "wing_left" : "wing_right", "torso", Role.WING, x, -height / 2 + 0.85F, z, 0, cubes, 0, side));
        }
    }

    /**
     * A pair of jointed arms folded under the chest, between the forelegs: an upper arm reaching down and forward, a thinner forearm bent further forward,
     * and fingers a pixel thick from its end, the middle one longest. Its root sinks a pixel into the torso, and thicknesses and offsets keep every face out
     * of the torso's, the legs' and the head's planes.
     */
    private static void arms(Frame frame, Random random, List<Bone> bones, float length, float width, float height, float legLength, float legThick)
    {
        float thick = Math.max(1.5F, legThick - 0.5F);
        float foreThick = thick - 0.4F;
        float upper = Math.max(3, Math.round(legLength * vary(random, 0.75F, 0.9F)));
        float fore = Math.max(3, Math.round(legLength * vary(random, 0.65F, 0.8F)));
        float finger = Math.min(3, frame.claw());
        int fingers = foreThick >= 2.5F ? 3 : 2;
        float x = Math.min(width / 2 - thick / 2 - 0.7F, thick / 2 + 0.35F + width * 0.1F);
        float z = -length / 2 + thick / 2 + 0.85F;
        // Reaching down and forward, the forearm bent further forward so the hands show past the chin
        float pitch = (float) Math.toRadians(vary(random, -50, -38));
        float bend = (float) Math.toRadians(vary(random, -40, -25));
        for (int side = -1; side <= 1; side += 2)
        {
            var name = side < 0 ? "left" : "right";
            bones.add(new Bone("arm_" + name, "torso", Role.ARM, side * x, height / 2 - 1, z, pitch, List.of(new Cube(Region.LIMB, -thick / 2, -0.5F,
                    -thick / 2, thick, upper + 0.5F, thick)), 0, side));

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

    private static void tail(Random random, List<Bone> bones, float length, float width, float height)
    {
        int links = random.nextInt(4);
        float thick = Math.max(1, Math.round(Math.min(width, height) * 0.4F));
        String parent = "torso";
        float pivotZ = length / 2 - 1;
        float pivotY = vary(random, -0.25F, 0.15F) * height;
        for (int link = 0; link < links; link++)
        {
            float linkLength = Math.max(2, Math.round(length * vary(random, 0.2F, 0.35F)));
            // Each link thinner than the one it hangs from, so their flanks never share a plane
            float linkThick = thick * (1 - link * 0.22F);
            var name = "tail_" + link;
            bones.add(new Bone(name, parent, Role.TAIL, 0, pivotY, pivotZ, (float) Math.toRadians(vary(random, -25, 10)), List.of(new Cube(Region.HIDE,
                    -linkThick / 2, -linkThick / 2, 0, linkThick, linkThick, linkLength + 0.5F)), link, 0));
            parent = name;
            pivotY = 0;
            pivotZ = linkLength;
        }
    }

    /** Swellings for Flesh, boulders for Earth and plates for Metal, along the back, none under the seat. */
    private static void trims(FrameForm form, Random random, List<Bone> bones, float length, float width, float height, float @Nullable [] seat)
    {
        var cubes = new ArrayList<Cube>();
        switch (form)
        {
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
    private static float half(float value)
    {
        return Math.round(value * 2) / 2F;
    }

    /** Keeps a trim's corner where the trim still rests on the torso. */
    private static float clamp(float corner, float span)
    {
        return Math.max(-span / 2 + 0.5F, Math.min(span / 2 - 1.5F, corner));
    }

    private static float vary(Random random, float low, float high)
    {
        return low + random.nextFloat() * (high - low);
    }
}
