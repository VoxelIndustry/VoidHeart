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
 * A jester in motley with a ruff, a two-horned cap belled at both tips, and its arms held out wide with a knife in each hand. Strung at the crown, between the
 * shoulders and at both wrists.
 */
public class MarionetteJesterModel extends MarionetteModel
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "marionette_jester"), "main");

    static final float ARM_SPREAD = 1.2F;
    private static final float PRONG_TILT = 0.9F;
    private static final float THROW_LIFT = -1.3F;
    private static final float JINGLE = 0.12F;

    private static final Vector3fc CROWN = new Vector3f(0, -9.5F, 0);
    private static final Vector3fc SHOULDERS = new Vector3f(0, 2.4F, 2);
    private static final Vector3fc WRIST = new Vector3f(0, 9.5F, 0);

    private final ModelPart rightProng;
    private final ModelPart leftProng;

    public MarionetteJesterModel(ModelPart root)
    {
        super(root);
        rightProng = head.getChild("right_prong");
        leftProng = head.getChild("left_prong");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                        .texOffs(0, 16).addBox(-4.5F, -9.5F, -4.5F, 9, 3, 9),
                PartPose.offset(0, 0.3F, 0));
        addProng(head, "right_prong", -3, PRONG_TILT * -1, false);
        addProng(head, "left_prong", 3, PRONG_TILT, true);

        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 28).addBox(-4, 0, -2, 8, 12, 4)
                        .texOffs(24, 28).addBox(-5, -0.5F, -3, 10, 1.5F, 6),
                PartPose.ZERO);

        addArm(root, "right_arm", -5.6F, ARM_SPREAD, false);
        addArm(root, "left_arm", 5.6F, -ARM_SPREAD, true);

        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 44).addBox(-1.5F, 0, -1.5F, 3, 12, 3, ModelBoxes.proud(0, 1, 0)),
                PartPose.offset(-2, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror().texOffs(12, 44).addBox(-1.5F, 0, -1.5F, 3, 12, 3, ModelBoxes.proud(0, 1, 0)),
                PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addProng(PartDefinition head, String name, float x, float tilt, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(mirror ? 44 : 36, 16).addBox(-1, -7, -1, 2, 7, 2)
                .texOffs(52, 16).addBox(-1, -8.5F, -1, 2, 2, 2, ModelBoxes.proud(1, 0, 1));
        head.addOrReplaceChild(name, builder, PartPose.offsetAndRotation(x, -9, 0, 0, 0, tilt));
    }

    private static void addArm(PartDefinition root, String name, float x, float spread, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(mirror ? 36 : 24, 36).addBox(-1.5F, -1, -1.5F, 3, 11, 3)
                // A knife held point out, beyond the fist
                .texOffs(48, 36).addBox(-0.5F, 8.5F, -5, 1, 1, 6);
        root.addOrReplaceChild(name, builder, PartPose.offsetAndRotation(x, 1, 0, 0, 0, spread));
    }

    @Override
    protected Vector3fc limbPoint(MarionetteRig.Limb limb)
    {
        return switch (limb)
        {
            case HEAD -> CROWN;
            case BACK -> SHOULDERS;
            case RIGHT_HAND, LEFT_HAND -> WRIST;
        };
    }

    @Override
    protected void pose(MarionetteRenderState state)
    {
        // Its throwing arm comes up and over
        float swing = Mth.sin(state.attack * Mth.PI) * THROW_LIFT;
        rightArm.xRot += swing;
        float jingle = Mth.sin(state.ageInTicks * 0.3F) * JINGLE;
        rightProng.zRot += jingle;
        leftProng.zRot -= jingle;
        // Legs hang loose under it as it is lifted
        rightLeg.xRot += 0.15F;
        leftLeg.xRot -= 0.1F;
    }
}
