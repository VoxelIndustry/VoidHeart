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
import net.voxelindustry.voidheart.client.render.state.SecurityMobRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A walking boiler: a riveted iron drum on two short thick legs, under a copper dome and the stack at its back, with iron rams on its arms. Its firebox is
 * in its belly behind a glazed door, hinged on its left, that hangs open while it is banked; over it burns its one amber lamp.
 */
public class StokerModel extends EntityModel<SecurityMobRenderState.Stoker>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "stoker"), "main");

    private static final float WALK_RATE = 0.55F;
    private static final float WALK_REACH = 0.45F;
    private static final float ARM_SWING = 0.3F;
    /** Asleep, its arms hang and its drum settles on its legs. */
    private static final float SETTLED = 1.0F;
    /** How far its firebox door swings open, in radians. */
    private static final float DOOR_OPEN = 1.75F;
    /** Drawing back for a ram, it leans back and swings its rams behind it; lunging, it leans in and drives them forward. */
    private static final float LEAN_BACK = -0.22F;
    private static final float LEAN_IN = 0.3F;
    private static final float ARMS_IDLE = -0.2F;
    private static final float ARMS_BACK = 0.55F;
    private static final float ARMS_DRIVEN = -1.45F;
    /** Banked, its drum sags and its arms hang. */
    private static final float BANKED_SAG = 0.6F;
    /** A full boiler shudders on its legs. */
    private static final float SHUDDER = 0.18F;

    private final ModelPart body;
    private final ModelPart door;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public StokerModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        door = body.getChild("door");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The drum stands a hair proud of everything set against it: the dome, the legs under it, the door, the lamp and the pipes
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-8, -20, -7, 16, 20, 14, ModelBoxes.PROUD)
                        .texOffs(64, 0).addBox(-6, -23, -6, 12, 3, 12)
                        .texOffs(112, 0).addBox(-1.5F, -29.5F, 2, 3, 7, 3)
                        .texOffs(112, 10).addBox(-2, -30, 1.5F, 4, 1, 4)
                        .texOffs(64, 16).addBox(-2, -18, -8, 4, 2, 1)
                        .texOffs(104, 26).addBox(-6, -17, 7, 2, 14, 2)
                        .texOffs(104, 26).addBox(4, -17, 7, 2, 14, 2),
                PartPose.offset(0, 12, 0));
        body.addOrReplaceChild("door", CubeListBuilder.create().texOffs(76, 16).addBox(0, -3.5F, -1, 8, 7, 1), PartPose.offset(-4, -11, -7));

        body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(96, 16).addBox(-3, -3, -3, 6, 4, 6)
                        .texOffs(64, 26).addBox(-2, -2, -2, 4, 12, 4)
                        .texOffs(80, 26).addBox(-3, 9, -3, 6, 6, 6),
                PartPose.offset(-11.2F, -17, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(96, 16).addBox(-3, -3, -3, 6, 4, 6)
                        .texOffs(64, 26).addBox(-2, -2, -2, 4, 12, 4)
                        .texOffs(80, 26).addBox(-3, 9, -3, 6, 6, 6),
                PartPose.offset(11.2F, -17, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-3, 0, -3, 6, 11, 6)
                        .texOffs(24, 36).addBox(-3.5F, 10, -4.5F, 7, 2, 8),
                PartPose.offset(-5, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(0, 36).addBox(-3, 0, -3, 6, 11, 6)
                        .texOffs(24, 36).addBox(-3.5F, 10, -4.5F, 7, 2, 8),
                PartPose.offset(5, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(SecurityMobRenderState.Stoker state)
    {
        super.setupAnim(state);
        float up = Mth.clamp(state.wake * 2 - 1, 0, 1);
        body.y += Mth.lerp(up, SETTLED, 0) + state.door * BANKED_SAG;
        door.yRot = state.door * DOOR_OPEN;
        float arms = Mth.lerp(up, 0, ARMS_IDLE);
        if (state.ram < 0)
        {
            body.xRot = -state.ram * LEAN_BACK;
            arms = Mth.lerp(-state.ram, arms, ARMS_BACK);
        }
        else if (state.ram > 0)
        {
            body.xRot = state.ram * LEAN_IN;
            arms = Mth.lerp(state.ram, arms, ARMS_DRIVEN);
        }
        rightArm.xRot = arms;
        leftArm.xRot = arms;
        if (up <= 0)
            return;

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;
        SecurityKick.pose(rightLeg, state.kick);
        rightArm.xRot -= stride * ARM_SWING;
        leftArm.xRot += stride * ARM_SWING;
        // Its drum rocks from foot to foot, and shudders the more its fire is fed
        body.zRot = Mth.sin(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed * 0.06F;
        if (state.live)
            body.x += Mth.sin(state.ageInTicks * 2.7F) * SHUDDER * state.fill;
    }
}
