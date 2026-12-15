package net.voxelindustry.voidheart.client.model.abomination;

import net.voxelindustry.voidheart.api.abomination.BodyBuilder;
import net.voxelindustry.voidheart.api.abomination.BodyContributor;
import net.voxelindustry.voidheart.api.abomination.BodyFrame;
import net.voxelindustry.voidheart.api.abomination.BodyRegion;
import net.voxelindustry.voidheart.api.abomination.BodySize;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Bone;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Cube;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Region;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Role;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;

import net.minecraft.resources.Identifier;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The looks of addons' parts, each adding boxes to a body that has its part once the mod's own parts are laid out.
 */
public final class BodyContributors
{
    private static final Map<AbominationPart, BodyContributor> CONTRIBUTORS = new ConcurrentHashMap<>();
    private static final Map<FrameForm, BodyContributor>       FORMS        = new ConcurrentHashMap<>();

    /** How far each box is set proud of its given place, past the half and fifth-pixel grids the mod's own parts keep to. */
    static final float PROUD      = 0.043F;
    /** How much prouder each next box of the body is, so two of addons' boxes given one face still don't share it. */
    static final float PROUD_STEP = 0.011F;

    private BodyContributors()
    {
    }

    public static void register(AbominationPart part, BodyContributor contributor)
    {
        if (part.kind() != null)
            throw new IllegalArgumentException(part + " is VoidHeart's own, whose look is its own");
        if (CONTRIBUTORS.putIfAbsent(part, contributor) != null)
            throw new IllegalArgumentException("A look is already registered for " + part);
    }

    /** Gives an addon's form the trims it lays along its bodies' backs, as the mod's own lay swellings, boulders or plates. */
    public static void register(FrameForm form, BodyContributor contributor)
    {
        if (form.kind() != null)
            throw new IllegalArgumentException(form + " is VoidHeart's own, whose look is its own");
        if (FORMS.putIfAbsent(form, contributor) != null)
            throw new IllegalArgumentException("A look is already registered for " + form);
    }

    /** Gives a look to a part tests made, never listed, replacing any it had. */
    public static void registerForTests(AbominationPart part, BodyContributor contributor)
    {
        CONTRIBUTORS.put(part, contributor);
    }

    /** Gives a look to a form tests made, never listed, replacing any it had. */
    public static void registerForTests(FrameForm form, BodyContributor contributor)
    {
        FORMS.put(form, contributor);
    }

    /**
     * Adds the looks of the design's addon form and parts, the form's first.
     */
    static void build(FrameForm form, List<AbominationPart> parts, FrameSize size, long seed, float length, float width, float height, float headWidth,
                      float headHeight, float headDepth, float headTop, float headFront, float @org.jspecify.annotations.Nullable [] seat, List<Bone> bones)
    {
        var frame = new BodyFrame(BodySize.values()[size.ordinal()], length, width, height, headWidth, headHeight, headDepth, headTop, headFront,
                seat == null ? Float.NaN : seat[0], seat == null ? Float.NaN : seat[1]);
        int[] count = { 0 };
        var formLook = FORMS.get(form);
        if (formLook != null)
            build(form.id(), formLook, frame, seed, count, bones);
        for (var part : parts)
        {
            var contributor = CONTRIBUTORS.get(part);
            if (contributor != null)
                build(part.id(), contributor, frame, seed, count, bones);
        }
    }

    private static void build(Identifier id, BodyContributor contributor, BodyFrame frame, long seed, int[] count, List<Bone> bones)
    {
        var prefix = "addon_" + id.getNamespace() + "_" + id.getPath() + "_";
        var builder = new BodyBuilder()
        {
            @Override
            public void onTorso(String name, BodyRegion region, float x, float y, float z, float width, float height, float depth)
            {
                add("torso", name, region, x, y, z, width, height, depth);
            }

            @Override
            public void onHead(String name, BodyRegion region, float x, float y, float z, float width, float height, float depth)
            {
                add("head", name, region, x, y, z, width, height, depth);
            }

            private void add(String parent, String name, BodyRegion region, float x, float y, float z, float width, float height, float depth)
            {
                if (width <= 0 || height <= 0 || depth <= 0)
                    throw new IllegalArgumentException("A box of " + id + " has no size");
                float proud = PROUD + PROUD_STEP * count[0]++;
                bones.add(new Bone(prefix + name, parent, Role.TRIM, 0, 0, 0, 0, List.of(new Cube(region(region), x - proud, y - proud, z - proud,
                        width + 2 * proud, height + 2 * proud, depth + 2 * proud)), 0, 0));
            }
        };
        contributor.build(frame, new Random(seed * 131 + id.hashCode()), builder);
    }

    private static Region region(BodyRegion region)
    {
        return switch (region)
        {
            case HIDE -> Region.HIDE;
            case LIMB -> Region.LIMB;
            case TRIM -> Region.TRIM;
            case HORN -> Region.HORN;
            case SPINE -> Region.SPINE;
            case CARAPACE -> Region.CARAPACE;
        };
    }
}
