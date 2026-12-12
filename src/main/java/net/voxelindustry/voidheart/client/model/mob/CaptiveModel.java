package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.CaptiveRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One of the people of a taken world before the kiln: the Taken's body in the same gear, but bareheaded, its grey face showing, its head bowed and its
 * wrists bound before it. It shares each origin's texture with the Taken, whose free corner holds its head and the cord round its wrists, painted by
 * {@code .claude/tools/taken_texture.lua}.
 */
public class CaptiveModel extends EntityModel<CaptiveRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "captive"), "main");

    private static final float WALK_RATE  = 0.6F;
    private static final float WALK_REACH = 0.4F;
    /** How far the head hangs, and how much of where it looks it follows. */
    private static final float BOWED      = 0.4F;
    private static final float LOOK_SHARE = 0.6F;
    // The arms drawn forward and in, so the wrists meet before the belly where the cord binds them
    private static final float BOUND_X    = -0.6F;
    private static final float BOUND_Z    = 0.6F;
    private static final float SWAY       = 0.04F;

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CaptiveModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(64, 24).addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
        // The body as the Taken's under its tabard, and the cord round the wrists where the bound arms bring them
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-4, 0, -2, 8, 12, 4)
                .texOffs(96, 24).addBox(-3, 6.45F, -6.05F, 6, 2, 3), PartPose.ZERO);

        addArm(root, "right_arm", -5.45F, false);
        addArm(root, "left_arm", 5.45F, true);
        addLeg(root, "right_leg", -2, false);
        addLeg(root, "left_leg", 2, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static void addArm(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(24, 28).addBox(-1.5F, -1.8F, -1.5F, 3, 12, 3);
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 2, 0));
    }

    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(36, 28).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(-0.1F, 0.15F, -0.1F));
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 12, 0));
    }

    @Override
    public void setupAnim(CaptiveRenderState state)
    {
        super.setupAnim(state);

        head.yRot = state.yRot * Mth.DEG_TO_RAD * LOOK_SHARE;
        head.xRot = BOWED + state.xRot * Mth.DEG_TO_RAD * LOOK_SHARE;

        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * WALK_REACH * speed;
        rightLeg.xRot = stride;
        leftLeg.xRot = -stride;

        float sway = Mth.sin(state.ageInTicks * 0.05F) * SWAY;
        rightArm.xRot = BOUND_X + sway;
        leftArm.xRot = BOUND_X + sway;
        rightArm.zRot = -BOUND_Z;
        leftArm.zRot = BOUND_Z;
        body.xRot = 0;
    }
}
