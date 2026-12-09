package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.mob.ForemanRenderState;
import net.voxelindustry.voidheart.common.content.foundry.Foreman;
import net.voxelindustry.voidheart.common.content.foundry.ForemanHeat;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Foreman: a squat riveted hulk on two thick legs, its chest a firebox behind a grate and three iron plates, each hinged at one side like a furnace
 * door, a hooded helm with a slit visor, a short stack on its back. Its right arm ends in a hammer's head, its left in a pair of tongs.
 * <p>
 * A blow is wound up overhead and brought down in two ticks; the tongs are held out open, snap shut and are yanked back up. While it vents its plates
 * swing open outward, top and bottom from the left, the middle from the right, and its arms draw back from the steam.
 */
public class ForemanModel extends EntityModel<ForemanRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "foreman"), "main");

    private static final float WALK_RATE = 0.6F;
    private static final float WALK_REACH = 0.55F;
    private static final float ARM_SWAY = 0.2F;
    /** How far a plate swings open, in radians. */
    private static final float PLATE_SWING = 1.9F;
    /** The hammer raised overhead at the top of its wind-up, where it lands, and how far the body leans into it. */
    private static final float HAMMER_RAISED = -2.7F;
    private static final float HAMMER_LANDED = -0.35F;
    private static final float HAMMER_LEAN = 0.22F;
    private static final float HAMMER_FALL_TICKS = 2;
    /** The tongs held out level, how far the jaws open, and how high the arm yanks after a snap. */
    private static final float TONGS_OUT = -1.45F;
    private static final float TONGS_YANK = -2.3F;
    private static final float JAWS_OPEN = 0.45F;
    private static final float TONGS_SNAP_TICKS = 3;
    /** While it vents its arms spread back from the jets and its head tips up. */
    private static final float VENT_ARM_SPREAD = 0.35F;
    private static final float VENT_ARM_BACK = 0.3F;
    private static final float VENT_HEAD_UP = -0.35F;

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart[] plates = new ModelPart[ForemanHeat.PLATES];
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart jawLeft;
    private final ModelPart jawRight;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ForemanModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        for (int i = 0; i < plates.length; i++)
            plates[i] = body.getChild("plate_" + i);
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        var wrist = leftArm.getChild("wrist");
        jawLeft = wrist.getChild("jaw_left");
        jawRight = wrist.getChild("jaw_right");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The trunk, with the grate sunk a pixel into its front and the stack sunk into its top, clear of its back
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-9, -18, -6, 18, 18, 12)
                        .texOffs(60, 15).addBox(-6, -16, -7, 12, 12, 2)
                        .texOffs(92, 0).addBox(-6, -26, 1.5F, 4, 9, 4),
                PartPose.offset(0, 10, 0));

        // Three plates over the grate, a hair apart and a hair off it, hinged on alternate sides
        for (int i = 0; i < ForemanHeat.PLATES; i++)
        {
            boolean left = i % 2 == 0;
            var plate = CubeListBuilder.create().texOffs(88, 15 + i * 5);
            if (left)
                plate.addBox(0, 0, -0.5F, 14, 4, 1, ModelBoxes.proud(-1, -1, -1));
            else
                plate.addBox(-14, 0, -0.5F, 14, 4, 1, ModelBoxes.proud(-1, -1, -1));
            body.addOrReplaceChild("plate_" + i, plate, PartPose.offset(left ? -7 : 7, -16 + i * 4, -7.5F));
        }

        // Head and arms hang on the trunk, so they lean with it into a blow
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(60, 0).addBox(-4, -7, -4, 8, 7, 8, ModelBoxes.proud(0, -1, 0)),
                PartPose.offset(0, -18, -1));

        // The hammer arm: an upper arm a hair clear of the trunk, ending in a hammer's head it sinks into
        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 30).addBox(-2.5F, -2, -3, 5, 14, 6),
                PartPose.offset(-11.6F, -16, 0));
        rightArm.addOrReplaceChild("hammer", CubeListBuilder.create()
                        .texOffs(22, 30).addBox(-4, -1, -4, 8, 7, 8),
                PartPose.offset(0, 12, 0));

        var leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(54, 30).addBox(-2.5F, -2, -3, 5, 14, 6),
                PartPose.offset(11.6F, -16, 0));
        var wrist = leftArm.addOrReplaceChild("wrist", CubeListBuilder.create()
                        .texOffs(22, 45).addBox(-2, -1, -2, 4, 3, 4),
                PartPose.offset(0, 12, 0));
        wrist.addOrReplaceChild("jaw_left", CubeListBuilder.create()
                        .texOffs(76, 30).addBox(-0.5F, 0, -1, 1, 9, 2),
                PartPose.offset(-1, 1.5F, 0));
        wrist.addOrReplaceChild("jaw_right", CubeListBuilder.create()
                        .texOffs(82, 30).addBox(-0.5F, 0, -1, 1, 9, 2),
                PartPose.offset(1, 1.5F, 0));

        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(88, 30).addBox(-3, 0, -3, 6, 14, 6, ModelBoxes.proud(0, -1, 0)),
                PartPose.offset(-4.5F, 10, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(88, 30).addBox(-3, 0, -3, 6, 14, 6, ModelBoxes.proud(0, -1, 0)),
                PartPose.offset(4.5F, 10, 0));

        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(ForemanRenderState state)
    {
        super.setupAnim(state);

        float opening = ForemanHeat.plateOpening(state.vent);
        for (int i = 0; i < plates.length; i++)
        {
            // The press tears the top plate off first
            plates[i].visible = i >= ForemanHeat.PLATES - state.plates;
            plates[i].yRot = (i % 2 == 0 ? 1 : -1) * opening * PLATE_SWING;
        }

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD + opening * VENT_HEAD_UP;

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;
        rightArm.xRot = -stride * ARM_SWAY;
        leftArm.xRot = stride * ARM_SWAY;
        rightArm.zRot = opening * VENT_ARM_SPREAD;
        leftArm.zRot = -opening * VENT_ARM_SPREAD;
        rightArm.xRot += opening * VENT_ARM_BACK;
        leftArm.xRot += opening * VENT_ARM_BACK;
        body.xRot = 0;

        if (state.hammer > 0)
            swing(state.hammer, state.windup);
        jawLeft.zRot = 0;
        jawRight.zRot = 0;
        if (state.tongs > 0)
            reach(state.tongs);
    }

    private void swing(float ticks, int windup)
    {
        float arm;
        float lean;
        if (ticks < windup)
        {
            float up = eased(ticks / windup);
            arm = HAMMER_RAISED * up;
            lean = -HAMMER_LEAN * 0.4F * up;
        }
        else if (ticks < windup + HAMMER_FALL_TICKS)
        {
            float fall = (ticks - windup) / HAMMER_FALL_TICKS;
            arm = Mth.lerp(fall * fall, HAMMER_RAISED, HAMMER_LANDED);
            lean = Mth.lerp(fall, -HAMMER_LEAN * 0.4F, HAMMER_LEAN);
        }
        else
        {
            float back = Math.min(1, (ticks - windup - HAMMER_FALL_TICKS) / (Foreman.HAMMER_FOLLOW_THROUGH - HAMMER_FALL_TICKS));
            arm = HAMMER_LANDED * (1 - eased(back));
            lean = HAMMER_LEAN * (1 - eased(back));
        }
        rightArm.xRot = arm;
        body.xRot = lean;
    }

    private void reach(float ticks)
    {
        if (ticks < Foreman.TONGS_WINDUP)
        {
            float out = eased(ticks / Foreman.TONGS_WINDUP);
            leftArm.xRot = TONGS_OUT * out;
            jawLeft.zRot = JAWS_OPEN * out;
            jawRight.zRot = -JAWS_OPEN * out;
            return;
        }
        float after = ticks - Foreman.TONGS_WINDUP;
        float yank = Math.min(1, after / TONGS_SNAP_TICKS);
        float back = Math.max(0, (after - TONGS_SNAP_TICKS) / (Foreman.TONGS_FOLLOW_THROUGH - TONGS_SNAP_TICKS));
        leftArm.xRot = Mth.lerp(eased(yank), TONGS_OUT, TONGS_YANK) * (1 - eased(back));
    }

    private static float eased(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
