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
 * Lays out a body from its design: a torso on legs, a head, perhaps a tail, the parts snapped onto it, and lumps, stones or plates by its form. The seed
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
    public static final int SHEET_HEIGHT = 128;

    public enum Region
    {
        HIDE(0, 0, 128, 64),
        LIMB(0, 64, 64, 32),
        TRIM(64, 64, 64, 32),
        TOOTH(0, 96, 4, 3),
        CLAW(8, 96, 8, 4);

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
        CLAW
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
     * @param side   for a leg, -1 on the left and 1 on the right
     */
    public record Bone(String name, @Nullable String parent, Role role, float pivotX, float pivotY, float pivotZ, float pitch, List<Cube> cubes, float phase,
                       int side)
    {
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
        tail(random, bones, length, width, height);
        trims(design.form(), random, bones, length, width, height);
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

    /** Swellings for Flesh, boulders for Earth and plates for Metal, along the back. */
    private static void trims(FrameForm form, Random random, List<Bone> bones, float length, float width, float height)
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
