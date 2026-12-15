package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.KeepEngineRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's ballista: a voidstone turntable and an iron post, and over it a cradle that tilts with its lay, a long stock with a winch at its back, two iron
 * arms whose string draws back as they bend, and the bolt lying in its groove. The arms spring forward when it looses and bend back as it winds. The texture
 * layout is shared with {@code .claude/tools/keep_engines.lua}.
 */
public class KeepBallistaModel extends EntityModel<KeepEngineRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "keep_ballista"), "main");

    // The cradle's pivot over the feet, in model units, matching KeepBallista.PIVOT_HEIGHT
    private static final float PIVOT_Y      = 24 - 16;
    private static final float ARM_ROOT_X   = 1.5F;
    private static final float ARM_ROOT_Z   = -10;
    private static final float ARM_LENGTH   = 10;
    private static final float ARM_DRAWN    = 0.5F;
    private static final float ARM_SLACK    = 0.08F;
    private static final float STRING_WIDTH = 24;

    private final ModelPart cradle;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart string;
    private final ModelPart bolt;

    public KeepBallistaModel(ModelPart root)
    {
        super(root);
        cradle = root.getChild("cradle");
        rightArm = cradle.getChild("right_arm");
        leftArm = cradle.getChild("left_arm");
        string = cradle.getChild("string");
        bolt = cradle.getChild("bolt");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, 20, -7, 14, 4, 14)
                .texOffs(56, 0).addBox(-1.5F, 9, -1.5F, 3, 12, 3), PartPose.ZERO);

        var cradle = root.addOrReplaceChild("cradle", CubeListBuilder.create()
                // The stock, its groove along its top, and the winch across its back
                .texOffs(0, 20).addBox(-2, -1.5F, -14, 4, 3, 24)
                .texOffs(60, 44).addBox(-4, -1, 6.5F, 8, 3, 3, ModelBoxes.proud(1, 1, 1)), PartPose.offset(0, PIVOT_Y, 0));
        cradle.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(72, 0).addBox(-ARM_LENGTH, -1, -1, ARM_LENGTH, 2, 2),
                PartPose.offset(-ARM_ROOT_X, 0, ARM_ROOT_Z));
        cradle.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(72, 0).mirror().addBox(0, -1, -1, ARM_LENGTH, 2, 2),
                PartPose.offset(ARM_ROOT_X, 0, ARM_ROOT_Z));
        cradle.addOrReplaceChild("string", CubeListBuilder.create().texOffs(56, 18).addBox(-STRING_WIDTH / 2, -0.5F, -0.5F, STRING_WIDTH, 1, 1, ModelBoxes.SUNK),
                PartPose.offset(0, 0, ARM_ROOT_Z));
        cradle.addOrReplaceChild("bolt", CubeListBuilder.create()
                .texOffs(60, 24).addBox(-0.5F, -2.45F, -15, 1, 1, 18)
                .texOffs(100, 24).addBox(-1, -3, -18, 2, 2, 3, ModelBoxes.PROUD), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(KeepEngineRenderState state)
    {
        super.setupAnim(state);
        cradle.xRot = state.xRot * Mth.DEG_TO_RAD;
        // Bent back, the tips swing toward the winch; the string runs straight from tip to tip
        float bend = Mth.lerp(state.draw, ARM_SLACK, ARM_DRAWN);
        rightArm.yRot = bend;
        leftArm.yRot = -bend;
        float tipX = ARM_ROOT_X + ARM_LENGTH * Mth.cos(bend);
        float tipZ = ARM_ROOT_Z + ARM_LENGTH * Mth.sin(bend);
        string.z = tipZ;
        string.xScale = 2 * tipX / STRING_WIDTH;
        bolt.visible = state.loaded;
    }
}
