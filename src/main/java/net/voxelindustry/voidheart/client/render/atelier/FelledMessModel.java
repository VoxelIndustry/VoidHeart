package net.voxelindustry.voidheart.client.render.atelier;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.world.shores.FelledMess;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel.*;

/**
 * A Kernacian Mess as it was left where it fell, posed by how it lies, its core gone and what was torn off it missing. The hulk is the same machine under a
 * second layer of plate: a boiler on its back, heavier shoulders, limbs and doors, and a collar round its head.
 */
public class FelledMessModel extends Model<FelledMessModel.State>
{
    public static final ModelLayerLocation HULK = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "felled_hulk"), "main");

    /** Down from the model's middle to the floor it stands on, in model pixels, and up to the middle of its length. */
    private static final float FLOOR = 24, MIDDLE = 14;
    /** How far its front stands out before its spine and its back behind it, which is how high it lies on either. */
    private static final float FRONT_DEEP = 5, BACK_DEEP = 5.5F;
    private static final float KNEEL = 0.9F, KNEEL_SINK = 9;
    private static final float THIGH = 16, SHIN = 14;
    /** How far over one cut off at the waist lies on its side, and how far along it from its hips its middle is. */
    private static final float TOPPLED = 1.2F, TOPPLED_MIDDLE = 14;
    private static final float DOOR_TORN = 2.3F, DOOR_AJAR = 0.9F, RIB_BENT = 1.2F;

    public static class State
    {
        public FelledMess.Pose pose = FelledMess.Pose.KNEELING;
    }

    private final ModelPart body, chest, head;
    private final ModelPart rightLeg, leftLeg, rightShin, leftShin;
    private final ModelPart rightUpper, leftUpper, rightLower, leftLower;
    private final ModelPart rightUpperFore, leftUpperFore, rightLowerFore, leftLowerFore;
    private final ModelPart rightSword, leftSword, hammer, arbalest;
    private final ModelPart leftDoor, rightDoor;
    private final ModelPart[] leftRibs = new ModelPart[RIBS_Y.length], rightRibs = new ModelPart[RIBS_Y.length];

    public FelledMessModel(ModelPart root)
    {
        super(root, RenderTypes::entityCutout);
        body = root.getChild("body");
        chest = body.getChild("waist").getChild("chest");
        head = chest.getChild("head");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightShin = rightLeg.getChild("shin");
        leftShin = leftLeg.getChild("shin");
        rightUpper = chest.getChild("right_upper");
        leftUpper = chest.getChild("left_upper");
        rightLower = chest.getChild("right_lower");
        leftLower = chest.getChild("left_lower");
        rightUpperFore = rightUpper.getChild("fore");
        leftUpperFore = leftUpper.getChild("fore");
        rightLowerFore = rightLower.getChild("fore");
        leftLowerFore = leftLower.getChild("fore");
        rightSword = rightUpperFore.getChild("hand").getChild("sword");
        leftSword = leftUpperFore.getChild("hand").getChild("sword");
        hammer = rightLowerFore.getChild("hand").getChild("hammer");
        arbalest = leftLowerFore.getChild("hand").getChild("arbalest");
        leftDoor = chest.getChild("left_door");
        rightDoor = chest.getChild("right_door");
        for (int rib = 0; rib < RIBS_Y.length; rib++)
        {
            leftRibs[rib] = chest.getChild("left_rib_" + rib);
            rightRibs[rib] = chest.getChild("right_rib_" + rib);
        }
        // Its core was torn out of it
        for (var name : new String[] { "core", "outer_ring", "inner_ring", "iris_0", "iris_1", "iris_2", "iris_3" })
            chest.getChild(name).visible = false;
    }

    public static LayerDefinition createHulkLayer()
    {
        var mesh = KernacianMessModel.createMesh();
        var root = mesh.getRoot();
        for (var name : new String[] { "right_leg", "left_leg" })
        {
            var leg = root.getChild(name);
            leg.addOrReplaceChild("cuisse", cube(PEWTER).addBox(-4.1F, 0.4F, -4.6F, 8.2F, 11.2F, 8.3F), PartPose.ZERO);
            var shin = leg.getChild("shin");
            shin.addOrReplaceChild("sabaton", cube(PEWTER).addBox(-3.8F, 1.2F, -4.4F, 7.6F, 9.2F, 7.6F), PartPose.ZERO);
            shin.addOrReplaceChild("hoof", cube(IRON).addBox(-4, 10.7F, -6.2F, 8, 3.1F, 10), PartPose.ZERO);
        }
        var waist = root.getChild("body").getChild("waist");
        waist.addOrReplaceChild("belly", cube(PEWTER).addBox(-4.7F, -7.3F, -4.7F, 9.4F, 7.1F, 9.4F), PartPose.ZERO);

        var chest = waist.getChild("chest");
        chest.addOrReplaceChild("boiler", cube(IRON).addBox(-5.6F, -18.6F, 4.2F, 11.2F, 13.4F, 6.3F), PartPose.ZERO);
        chest.addOrReplaceChild("boiler_bands", cube(BRASS).addBox(-5.9F, -16.4F, 4.4F, 11.8F, 1.5F, 6.4F).addBox(-5.9F, -8.8F, 4.4F, 11.8F, 1.5F, 6.4F),
                PartPose.ZERO);
        chest.getChild("left_door").addOrReplaceChild("slab", cube(PEWTER).addBox(0.6F, 1.2F, -2.6F, 6.3F, 13.6F, 1.8F), PartPose.ZERO);
        chest.getChild("right_door").addOrReplaceChild("slab", cube(PEWTER).addBox(-6.9F, 1.2F, -2.6F, 6.3F, 13.6F, 1.8F), PartPose.ZERO);
        chest.addOrReplaceChild("collar", cube(PEWTER).addBox(-6.7F, -25.7F, -8.3F, 13.4F, 4.1F, 1.4F).addBox(-8, -25.9F, -8.5F, 1.5F, 4.5F, 11.6F)
                .addBox(6.5F, -25.9F, -8.5F, 1.5F, 4.5F, 11.6F), PartPose.ZERO);
        chest.addOrReplaceChild("mantle", cube(PEWTER).addBox(-13.6F, -24.2F, -4.6F, 7.3F, 4.7F, 9.2F).addBox(6.3F, -24.2F, -4.6F, 7.3F, 4.7F, 9.2F), PartPose.ZERO);
        for (var name : new String[] { "right_upper", "left_upper" })
        {
            var arm = chest.getChild(name);
            arm.addOrReplaceChild("pauldron", cube(PEWTER).addBox(-5.1F, -5.4F, -5.1F, 10.2F, 6.8F, 10.2F), PartPose.ZERO);
            arm.addOrReplaceChild("spine", cube(IRON).addBox(-0.8F, -7.2F, -4.3F, 1.6F, 2.4F, 8.6F), PartPose.ZERO);
            bulk(arm);
        }
        for (var name : new String[] { "right_lower", "left_lower" })
            bulk(chest.getChild(name));
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void bulk(PartDefinition arm)
    {
        arm.addOrReplaceChild("rerebrace", cube(PEWTER).addBox(-2.9F, 2.3F, -2.9F, 5.8F, 6.6F, 5.8F), PartPose.ZERO);
        arm.getChild("fore").addOrReplaceChild("vambrace", cube(PEWTER).addBox(-3.1F, 2.2F, -3.1F, 6.2F, 7.9F, 6.2F), PartPose.ZERO);
    }

    @Override
    public void setupAnim(State state)
    {
        super.setupAnim(state);
        for (var part : new ModelPart[] { rightLeg, leftLeg, rightShin, leftShin, rightUpper, leftUpper, rightLower, leftLower, rightUpperFore, leftUpperFore,
                rightLowerFore, leftLowerFore, leftDoor, rightDoor })
            part.visible = true;
        rightSword.visible = leftSword.visible = hammer.visible = arbalest.visible = false;
        for (int rib = 0; rib < RIBS_Y.length; rib++)
        {
            // Bent open by what tore the core out, no two alike
            leftRibs[rib].yRot = -RIB_BENT + rib * 0.35F;
            rightRibs[rib].yRot = RIB_BENT - (rib * 2 % 3) * 0.4F;
        }
        switch (state.pose)
        {
            case KNEELING -> kneeling();
            case PRONE -> prone();
            case SUPINE -> supine();
            case TORSO -> torso();
            case HUNG -> hung();
            case WRENCHED -> wrenched();
        }
    }

    /** Down on its knees and bowed over them as it falls in its hall, one arm gone at the elbow. */
    private void kneeling()
    {
        rightLeg.xRot = leftLeg.xRot = -KNEEL;
        rightShin.xRot = leftShin.xRot = 1.8F * KNEEL;
        float drop = THIGH + SHIN - (THIGH * Mth.cos(KNEEL) + SHIN * Mth.cos(0.8F * KNEEL)) + KNEEL_SINK;
        body.y += drop;
        rightLeg.y += drop;
        leftLeg.y += drop;
        body.zRot = 0.1F;
        chest.xRot = 0.95F;
        chest.yRot = 0.15F;
        head.xRot = 0.8F;
        arm(rightUpper, rightUpperFore, -0.35F, 0.3F, 0);
        arm(leftUpper, leftUpperFore, -0.75F, -0.2F, -0.3F);
        arm(rightLower, rightLowerFore, -0.5F, 0.35F, 0.2F);
        arm(leftLower, leftLowerFore, -0.45F, -0.45F, 0);
        rightUpperFore.visible = false;
        doors(DOOR_AJAR, 0.4F);
    }

    /** On its face, its upper left arm reaching ahead of it and one shin left behind. */
    private void prone()
    {
        root.xRot = Mth.HALF_PI;
        root.y = FLOOR - FRONT_DEEP;
        root.z = MIDDLE;
        root.zRot = 0;
        chest.xRot = -0.04F;
        head.xRot = -0.45F;
        head.yRot = 0.3F;
        arm(leftUpper, leftUpperFore, 0, -2.75F, 0);
        arm(rightUpper, rightUpperFore, 0, 1.9F, 0);
        rightUpperFore.zRot = 0.9F;
        arm(rightLower, rightLowerFore, 0.1F, 0.7F, 0);
        arm(leftLower, leftLowerFore, 0.05F, -1.1F, 0);
        leftLowerFore.zRot = 0.8F;
        rightLeg.zRot = 0.22F;
        leftLeg.zRot = -0.12F;
        leftShin.zRot = 0.3F;
        rightShin.visible = false;
        doors(0, 0);
    }

    /** Thrown on its back, its arms flung wide, a knee up, one door of its chest torn away and the other hanging open. */
    private void supine()
    {
        root.xRot = -Mth.HALF_PI;
        root.y = FLOOR - BACK_DEEP;
        root.z = -MIDDLE;
        chest.xRot = 0;
        head.xRot = 0.25F;
        head.zRot = 0.35F;
        arm(rightUpper, rightUpperFore, 0.1F, 1.75F, -0.15F);
        arm(leftUpper, leftUpperFore, 0.12F, -1.2F, -0.25F);
        arm(rightLower, rightLowerFore, 0.1F, 0.9F, -0.4F);
        arm(leftLower, leftLowerFore, 0.05F, -0.6F, 0);
        leftLowerFore.visible = false;
        rightLeg.xRot = -0.75F;
        rightShin.xRot = 1.35F;
        leftLeg.zRot = -0.2F;
        doors(DOOR_TORN, 0);
        rightDoor.visible = false;
    }

    /** All that is left of it over the waist, tipped over onto its left side, one arm stretched out under its head and another hung across its open chest. */
    private void torso()
    {
        rightLeg.visible = leftLeg.visible = false;
        root.x = -TOPPLED_MIDDLE;
        body.y = FLOOR - 5.5F;
        body.zRot = TOPPLED;
        chest.xRot = 0.1F;
        head.xRot = 0.3F;
        head.zRot = 0.3F;
        arm(leftUpper, leftUpperFore, 0, -TOPPLED - Mth.HALF_PI, 0);
        arm(rightUpper, rightUpperFore, -0.6F, -TOPPLED, 0.3F);
        arm(rightLower, rightLowerFore, -0.9F, -TOPPLED, 0);
        arm(leftLower, leftLowerFore, 0.3F, Mth.HALF_PI - TOPPLED, 0);
        leftUpperFore.visible = false;
        rightLowerFore.visible = false;
        doors(DOOR_TORN, DOOR_AJAR);
    }

    /** Hung in its wall by its shoulders, its head on its chest and its legs clear of the floor, the hammer still in its hand. */
    private void hung()
    {
        body.zRot = -0.06F;
        chest.xRot = 0.22F;
        chest.yRot = -0.1F;
        head.xRot = 0.6F;
        head.zRot = -0.18F;
        arm(rightUpper, rightUpperFore, -0.25F, 0.85F, -0.5F);
        arm(leftUpper, leftUpperFore, -0.15F, -0.55F, -0.25F);
        arm(rightLower, rightLowerFore, -0.35F, 0.3F, -0.1F);
        arm(leftLower, leftLowerFore, -0.2F, -0.4F, -0.5F);
        hammer.visible = true;
        leftLowerFore.visible = false;
        rightLeg.xRot = -0.3F;
        rightShin.xRot = 0.55F;
        leftLeg.xRot = -0.05F;
        leftLeg.zRot = -0.12F;
        leftShin.xRot = 0.2F;
        doors(DOOR_TORN, DOOR_AJAR);
    }

    /** Driven in askew, one arm pinned over its head by the sword still in it, its blade run into the stone, one door and one shin gone. */
    private void wrenched()
    {
        root.zRot = 0.2F;
        chest.xRot = 0.12F;
        chest.yRot = 0.22F;
        head.xRot = 0.35F;
        head.yRot = -0.4F;
        head.zRot = 0.3F;
        arm(leftUpper, leftUpperFore, -0.12F, -2.25F, -0.2F);
        leftSword.visible = true;
        leftSword.xRot = 0.6F;
        arm(rightUpper, rightUpperFore, -0.45F, 0.3F, -0.6F);
        arm(rightLower, rightLowerFore, -0.2F, 0.75F, -0.3F);
        arm(leftLower, leftLowerFore, -0.5F, -0.2F, -0.2F);
        rightUpperFore.visible = false;
        leftLeg.xRot = -0.7F;
        leftShin.xRot = 1.1F;
        rightLeg.xRot = -0.1F;
        rightShin.visible = false;
        doors(DOOR_AJAR, 0);
        rightDoor.visible = false;
    }

    private static void arm(ModelPart upper, ModelPart fore, float forward, float out, float elbow)
    {
        upper.xRot = forward;
        upper.zRot = out;
        fore.xRot = elbow;
    }

    private void doors(float left, float right)
    {
        leftDoor.yRot = left;
        rightDoor.yRot = -right;
    }
}
