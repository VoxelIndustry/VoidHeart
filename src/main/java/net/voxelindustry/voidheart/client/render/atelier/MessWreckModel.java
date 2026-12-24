package net.voxelindustry.voidheart.client.render.atelier;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel.*;

/**
 * The three builds of Mess that came into the palatine halls, each as it was left there: a Bulwark knelt behind its two tower shields, a Sapper head down
 * in the hole its drills were cutting, and a Bombard on its hands and knees under the mortar it carried. One frame, armed three ways.
 */
public class MessWreckModel extends Model<MessWreckModel.State>
{
    public static final ModelLayerLocation BULWARK = layer("bulwark"), SAPPER = layer("sapper"), BOMBARD = layer("bombard");

    /** Riveted plate, bare torn metal and tank track, on the wrecks' own sheet. */
    private static final int[] PLATE = { 0, 192 }, TORN = { 192, 192 };
    private static final float FLOOR = 24, THIGH = 16, SHIN = 14;

    public static class State
    {
        /** How it differs from the next of its build, -1 to 1. */
        public float askew;
    }

    public enum Build
    {
        BULWARK, SAPPER, BOMBARD
    }

    private final Build build;
    private final ModelPart body, waist, chest, head;
    private final ModelPart rightLeg, leftLeg, rightShin, leftShin;
    private final ModelPart rightUpper, leftUpper, rightLower, leftLower;
    private final ModelPart rightUpperFore, leftUpperFore, rightLowerFore, leftLowerFore;
    private final ModelPart leftDoor, rightDoor;

    public MessWreckModel(ModelPart root, Build build)
    {
        super(root, RenderTypes::entityCutout);
        this.build = build;
        body = root.getChild("body");
        waist = body.getChild("waist");
        chest = waist.getChild("chest");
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
        leftDoor = chest.getChild("left_door");
        rightDoor = chest.getChild("right_door");
        rightUpperFore.getChild("hand").getChild("sword").visible = false;
        leftUpperFore.getChild("hand").getChild("sword").visible = false;
        rightLowerFore.getChild("hand").getChild("hammer").visible = false;
        leftLowerFore.getChild("hand").getChild("arbalest").visible = false;
    }

    private static ModelLayerLocation layer(String name)
    {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "kernacian_wreck"), name);
    }

    public static LayerDefinition createBulwark()
    {
        var mesh = KernacianMessModel.createMesh();
        var root = mesh.getRoot();
        // Its shields stand on the floor before it, whole on its right, cleft from the rim down on its left
        var right = root.addOrReplaceChild("right_shield", cube(PLATE).addBox(-11, -46, -1.5F, 22, 46, 3), PartPose.offset(-14, FLOOR, -17));
        right.addOrReplaceChild("rim", cube(BRASS).addBox(-11.6F, -46.6F, -2, 1.6F, 46.6F, 4).addBox(10, -46.6F, -2, 1.6F, 46.6F, 4)
                .addBox(-10, -46.6F, -2, 20, 1.8F, 4), PartPose.ZERO);
        right.addOrReplaceChild("boss", cube(IRON).addBox(-4, -29, -4, 8, 8, 2.6F).addBox(-1.2F, -44, -2.4F, 2.4F, 42, 1), PartPose.ZERO);
        var left = root.addOrReplaceChild("left_shield", cube(PLATE).addBox(-11, -30, -1.5F, 22, 30, 3), PartPose.offset(14, FLOOR, -17));
        left.addOrReplaceChild("rim", cube(BRASS).addBox(-11.6F, -30.6F, -2, 1.6F, 30.6F, 4).addBox(10, -21, -2, 1.6F, 21, 4), PartPose.ZERO);
        left.addOrReplaceChild("boss", cube(IRON).addBox(-4, -26, -4, 8, 6, 2.6F).addBox(-1.2F, -20, -2.4F, 2.4F, 18, 1), PartPose.ZERO);
        left.addOrReplaceChild("cleft", cube(TORN).addBox(-10, -31, -1, 20, 1.4F, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0.02F));
        left.addOrReplaceChild("shard", cube(PLATE).addBox(-10, -14, -1.5F, 19, 14, 3), PartPose.offsetAndRotation(3, -3.2F, -13, 1.42F, 0.5F, 0));
        return LayerDefinition.create(mesh, 256, 256);
    }

    public static LayerDefinition createSapper()
    {
        var mesh = KernacianMessModel.createMesh();
        for (var name : new String[] { "right_upper", "left_upper", "right_lower", "left_lower" })
        {
            boolean large = name.endsWith("upper");
            float wide = large ? 9 : 6;
            var drill = mesh.getRoot().getChild("body").getChild("waist").getChild("chest").getChild(name).getChild("fore").getChild("hand")
                    .addOrReplaceChild("drill", cube(BRASS).addBox(-wide / 2 - 0.6F, 1, -wide / 2 - 0.6F, wide + 1.2F, 3, wide + 1.2F), PartPose.offset(0, 2, 0));
            // Its bit in steps, each turned on the last, so it reads as fluted
            for (int step = 0; step < 5; step++)
            {
                float across = wide * (1 - step * 0.19F), at = 4 + step * (large ? 4 : 3);
                drill.addOrReplaceChild("bit_" + step, cube(STEEL).addBox(-across / 2, 0, -across / 2, across, large ? 4 : 3, across),
                        PartPose.offsetAndRotation(0, at, 0, 0, step * 0.42F, 0));
            }
        }
        var chest = mesh.getRoot().getChild("body").getChild("waist").getChild("chest");
        // The tank its drills were cooled from, and a lamp on its shoulder
        chest.addOrReplaceChild("tank", cube(VERDIGRIS).addBox(-6, -18, 4.4F, 12, 14, 7), PartPose.ZERO);
        chest.addOrReplaceChild("tank_bands", cube(BRASS).addBox(-6.4F, -16, 4.3F, 12.8F, 1.6F, 7.5F).addBox(-6.4F, -8, 4.3F, 12.8F, 1.6F, 7.5F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    public static LayerDefinition createBombard()
    {
        MeshDefinition mesh = KernacianMessModel.createMesh();
        var chest = mesh.getRoot().getChild("body").getChild("waist").getChild("chest");
        // On its hands and knees its back lies level: the mortar's bed on it, and the tube raised ahead off that
        chest.addOrReplaceChild("bed", cube(IRON).addBox(-7, -17, 4.4F, 14, 18, 3.6F), PartPose.ZERO);
        var tube = chest.addOrReplaceChild("mortar", cube(IRON).addBox(-6.5F, -30, -6.5F, 13, 36, 13), PartPose.offsetAndRotation(0, -4, 14, -0.62F, 0, 0));
        tube.addOrReplaceChild("mouth", cube(BRASS).addBox(-7.6F, -33, -7.6F, 15.2F, 5, 15.2F), PartPose.ZERO);
        tube.addOrReplaceChild("bore", cube(GLOW).addBox(-5, -33.3F, -5, 10, 1, 10), PartPose.ZERO);
        tube.addOrReplaceChild("bands", cube(BRASS).addBox(-7.1F, -18, -7.1F, 14.2F, 2.4F, 14.2F).addBox(-7.1F, -6, -7.1F, 14.2F, 2.4F, 14.2F), PartPose.ZERO);
        tube.addOrReplaceChild("breech", cube(BRASS).addBox(-7.3F, 4, -7.3F, 14.6F, 5, 14.6F), PartPose.ZERO);
        tube.addOrReplaceChild("split", cube(TORN).addBox(1, -27.5F, -6.8F, 4.5F, 16, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0.05F));
        for (int side = -1; side <= 1; side += 2)
            chest.addOrReplaceChild(side < 0 ? "right_trunnion" : "left_trunnion", cube(PEWTER).addBox(side < 0 ? -9.6F : 6.8F, -10, 4, 2.8F, 11, 13), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(State state)
    {
        super.setupAnim(state);
        switch (build)
        {
            case BULWARK -> bulwark(state.askew);
            case SAPPER -> sapper(state.askew);
            case BOMBARD -> bombard(state.askew);
        }
    }

    /** On one knee with its head down behind the shields, its upper arms over their rims and its lower ones braced on them. */
    private void bulwark(float askew)
    {
        rightLeg.xRot = -1.5F;
        rightShin.xRot = 1.5F;
        leftLeg.xRot = -0.05F;
        leftShin.xRot = 1.55F;
        sink(THIGH + SHIN - THIGH - 3);
        rightLeg.y -= 1;
        chest.xRot = 0.55F;
        chest.zRot = 0.1F * askew;
        head.xRot = 0.55F;
        head.yRot = 0.35F * askew;
        arm(rightUpper, rightUpperFore, -1.75F, -0.05F, 0.35F);
        arm(leftUpper, leftUpperFore, -1.2F, -0.1F, 0.55F);
        arm(rightLower, rightLowerFore, -1.15F, 0.2F, -0.5F);
        arm(leftLower, leftLowerFore, -1.05F, -0.25F, -0.55F);
        rightDoor.yRot = -0.35F;
    }

    /** Bent over from the hips into the hole before it, its legs braced behind it and its drills run into the stone round its head. */
    private void sapper(float askew)
    {
        rightLeg.xRot = 0.35F;
        rightShin.xRot = 0.5F;
        leftLeg.xRot = -0.6F;
        leftShin.xRot = 1.1F;
        body.z += 2;
        sink(6);
        body.xRot = 1.1F;
        waist.xRot = 0.5F;
        chest.xRot = 0.62F;
        chest.yRot = 0.12F * askew;
        head.xRot = -0.35F;
        head.zRot = 0.3F * askew;
        arm(rightUpper, rightUpperFore, -2.75F, 0.2F, 0.1F);
        arm(leftUpper, leftUpperFore, -2.55F, -0.25F, -0.1F);
        arm(rightLower, rightLowerFore, -2.3F, 0.35F, -0.3F);
        arm(leftLower, leftLowerFore, -0.9F, -0.7F, -0.5F);
        leftLowerFore.getChild("hand").getChild("drill").visible = true;
    }

    /** On its hands and knees with its back level, one arm folded under it, so the tube over it points ahead and up. */
    private void bombard(float askew)
    {
        body.xRot = 1.42F;
        rightLeg.xRot = leftLeg.xRot = -0.08F;
        rightLeg.zRot = 0.1F;
        leftLeg.zRot = -0.1F;
        rightShin.xRot = leftShin.xRot = 1.62F;
        sink(SHIN - 2.5F);
        rightLeg.z = leftLeg.z = 12;
        body.z = 12;
        waist.xRot = 0.06F;
        chest.xRot = 0.06F;
        chest.zRot = 0.06F * askew;
        head.xRot = -0.55F;
        head.zRot = 0.4F * askew;
        arm(rightUpper, rightUpperFore, -1.75F, 0.25F, 0.12F);
        arm(leftUpper, leftUpperFore, -1.6F, -0.35F, -0.15F);
        arm(rightLower, rightLowerFore, -1.3F, 0.35F, -0.4F);
        arm(leftLower, leftLowerFore, -0.4F, -0.9F, -0.2F);
    }

    private void sink(float by)
    {
        body.y += by;
        rightLeg.y += by;
        leftLeg.y += by;
    }

    private static void arm(ModelPart upper, ModelPart fore, float forward, float out, float elbow)
    {
        upper.xRot = forward;
        upper.zRot = out;
        fore.xRot = elbow;
    }
}
