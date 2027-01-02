package net.voxelindustry.voidheart.client.model.abomination;

import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Bone;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Cube;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Plan;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Region;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Role;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A design's body with only some of its parts set. A plan lays each part from one random after another, so a design with fewer parts lays another body
 * altogether: this lays the whole one and leaves out the boxes of the parts it lacks. Pure and unit tested.
 */
public final class PartsGrown
{
    private PartsGrown()
    {
    }

    /** The whole plan without the boxes of the parts not set, every bone kept so that what hangs from it still does. */
    public static Plan with(AbominationDesign design, Collection<AbominationPart> set)
    {
        var bones = new ArrayList<Bone>();
        for (var bone : AbominationBodyPlan.of(design).bones())
        {
            var cubes = new ArrayList<Cube>();
            for (int i = 0; i < bone.cubes().size(); i++)
            {
                var part = part(design, bone, i);
                if (part == null || set.contains(part))
                    cubes.add(bone.cubes().get(i));
            }
            bones.add(new Bone(bone.name(), bone.parent(), bone.role(), bone.pivotX(), bone.pivotY(), bone.pivotZ(), bone.pitch(), List.copyOf(cubes), bone.phase(),
                    bone.side(), bone.roll()));
        }
        return new Plan(List.copyOf(bones));
    }

    /** The part a bone's box came with, or null for one of the frame's own. */
    public static @Nullable AbominationPart part(AbominationDesign design, Bone bone, int index)
    {
        var part = of(design, bone, bone.cubes().get(index), index);
        return part != null && design.has(part) ? part : null;
    }

    private static @Nullable AbominationPart of(AbominationDesign design, Bone bone, Cube cube, int index)
    {
        if (cube.region() == Region.GROWTH)
            return AbominationPart.GRAFT;
        if (bone.name().startsWith("leg_1"))
            return AbominationPart.LEGS;
        return switch (bone.role())
        {
            case LEG, SHIN -> cube.region() != Region.CLAW ? null : cube.z() > 0 ? AbominationPart.HOOKED_LEGS : AbominationPart.CLAWS;
            case HELD_FOREARM -> cube.region() == Region.CLAW ? AbominationPart.CLAWS : null;
            case HEAD -> cube.region() == Region.EYE ? AbominationPart.EYES
                    : cube.region() == Region.TOOTH || cube.region() == Region.HIDE && index > 0 ? AbominationPart.FEEDING_MOUTH : null;
            case JAW -> AbominationPart.MAW;
            case SAC -> AbominationPart.POUCH;
            case ARM, FOREARM -> AbominationPart.ARMS;
            case SADDLE -> AbominationPart.SADDLE_BACK;
            case FIN -> AbominationPart.FINS;
            case WING, WING_TIP -> AbominationPart.WINGS;
            case CARAPACE -> AbominationPart.CARAPACE;
            case SPINE -> AbominationPart.SPINES;
            case HORN -> AbominationPart.HORNS;
            case EAR -> AbominationPart.EARS;
            case GLAND -> AbominationPart.SPIT;
            case THROAT_SAC -> AbominationPart.BELLOWS;
            case TRIM -> addons(design, bone);
            default -> null;
        };
    }

    private static @Nullable AbominationPart addons(AbominationDesign design, Bone bone)
    {
        for (var part : design.parts())
            if (part.kind() == null && bone.name().startsWith("addon_" + part.id().getNamespace() + "_" + part.id().getPath() + "_"))
                return part;
        return null;
    }
}
