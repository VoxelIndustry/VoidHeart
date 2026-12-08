package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.MarionetteRenderState;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A painted toy soldier: a tall shako with a pompom and a peak, a coat with epaulettes on the shoulders, and a sabre held out before it in the right hand.
 */
public class MarionetteSoldierModel extends MarionetteModel
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "marionette_soldier"), "main");

    static final float ARM_PITCH = -0.6F;
    private static final float CHOP_LIFT = -1.5F;
    private static final float MARCH_SWING = 0.12F;

    private static final Vector3fc CROWN = new Vector3f(0, -13.05F, 0);
    private static final Vector3fc WRIST = new Vector3f(0, 9.5F, 0);

    public MarionetteSoldierModel(ModelPart root)
    {
        super(root);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                        .texOffs(32, 0).addBox(-3.5F, -13, -3.5F, 7, 5, 7, ModelBoxes.proud(0, 1, 0))
                        .texOffs(32, 12).addBox(-3, -8.5F, -5.8F, 6, 1, 2)
                        .texOffs(52, 12).addBox(-1, -13, -4.4F, 2, 2, 1),
                PartPose.offset(0, 0.3F, 0));

        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-4, 0, -2.5F, 8, 12, 5),
                PartPose.ZERO);

        var rightArm = addArm(root, "right_arm", -5.6F, false);
        addArm(root, "left_arm", 5.6F, true);
        rightArm.addOrReplaceChild("sabre", CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-0.5F, -0.4F, -13, 1, 1, 12)
                        .texOffs(26, 48).addBox(-2, -1, -2.6F, 4, 2, 1),
                PartPose.offset(0, WRIST.y(), 0));

        addLeg(root, "right_leg", -2, false);
        addLeg(root, "left_leg", 2, true);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static PartDefinition addArm(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(mirror ? 38 : 26, 16).addBox(-1.5F, -1, -1.5F, 3, 11, 3)
                .texOffs(26, 30).addBox(-2, -1.75F, -2, 4, 1, 4);
        return root.addOrReplaceChild(name, builder, PartPose.offsetAndRotation(x, 1, 0, ARM_PITCH, 0, 0));
    }

    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(mirror ? 12 : 0, 33).addBox(-1.5F, 0, -1.5F, 3, 12, 3, ModelBoxes.proud(0, 1, 0));
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 12, 0));
    }

    @Override
    protected Vector3fc limbPoint(MarionetteRig.Limb limb)
    {
        return limb == MarionetteRig.Limb.HEAD ? CROWN : WRIST;
    }

    @Override
    protected void pose(MarionetteRenderState state)
    {
        // The whole line swings its arms on one beat
        float march = Mth.sin(state.stepPhase * Mth.TWO_PI) * MARCH_SWING * Math.min(1, state.walkAnimationSpeed * 2);
        rightArm.xRot += march + Mth.sin(state.attack * Mth.PI) * CHOP_LIFT;
        leftArm.xRot -= march;
    }
}
