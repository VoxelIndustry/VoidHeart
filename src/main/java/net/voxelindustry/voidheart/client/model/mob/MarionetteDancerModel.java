package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.MarionetteRenderState;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A slight ballerina with her hair in a bun and her arms raised over her head, a string to each hand. Her skirt is a ring of thin blades, tilted out from the
 * waist, that flare as she whirls.
 */
public class MarionetteDancerModel extends MarionetteModel
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "marionette_dancer"), "main");

    private static final int BLADES = 8;
    private static final float BLADE_TILT = -0.35F;
    private static final float SPIN_FLARE = 0.55F;
    static final float ARM_LEAN = 0.12F;
    private static final float FLICK = 0.5F;

    private static final Vector3fc HAND = new Vector3f(0, -10.5F, 0);

    private final ModelPart[] blades = new ModelPart[BLADES];

    public MarionetteDancerModel(ModelPart root)
    {
        super(root);
        for (int i = 0; i < BLADES; i++)
            blades[i] = body.getChild("blade_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3, -6, -3, 6, 6, 6)
                        .texOffs(24, 0).addBox(-1.5F, -8, -0.5F, 3, 3, 3),
                PartPose.offset(0, 0.5F, 0));

        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 12).addBox(-2.5F, 1, -1.5F, 5, 9, 3)
                        .texOffs(0, 34).addBox(-3.5F, 8.5F, -2.5F, 7, 2, 5),
                PartPose.ZERO);
        for (int i = 0; i < BLADES; i++)
            body.addOrReplaceChild("blade_" + i, CubeListBuilder.create().texOffs(0, 28).addBox(-1.5F, 0, 1.5F, 3, 0, 5, ModelBoxes.TOP),
                    PartPose.offsetAndRotation(0, 9.5F, 0, BLADE_TILT, i * Mth.TWO_PI / BLADES, 0));

        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(16, 12).addBox(-1, -11, -1, 2, 11, 2),
                PartPose.offsetAndRotation(-3.6F, 2, 0, 0, 0, ARM_LEAN));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror().texOffs(24, 12).addBox(-1, -11, -1, 2, 11, 2),
                PartPose.offsetAndRotation(3.6F, 2, 0, 0, 0, -ARM_LEAN));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(32, 12).addBox(-1, 0, -1, 2, 14, 2, ModelBoxes.proud(0, 1, 0)),
                PartPose.offset(-1.2F, 10, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror().texOffs(40, 12).addBox(-1, 0, -1, 2, 14, 2, ModelBoxes.proud(0, 1, 0)),
                PartPose.offset(1.2F, 10, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    protected Vector3fc limbPoint(MarionetteRig.Limb limb)
    {
        return HAND;
    }

    @Override
    protected void pose(MarionetteRenderState state)
    {
        float flare = state.spin != 0 ? SPIN_FLARE : Math.min(1, state.walkAnimationSpeed) * 0.15F;
        for (var blade : blades)
            blade.xRot = BLADE_TILT + flare;

        // A flick of the wrists as it cuts
        float flick = Mth.sin(state.attack * Mth.PI) * FLICK;
        rightArm.zRot += flick;
        leftArm.zRot -= flick;
        // One leg drawn up in a turn
        if (state.spin != 0)
            rightLeg.xRot = -0.9F;
    }
}
