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
import net.voxelindustry.voidheart.client.render.state.RegistrarRenderState;
import net.voxelindustry.voidheart.common.content.mob.Registrar;
import net.voxelindustry.voidheart.common.world.daedalus.RegistrarStamp;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A stooped clerk: a tall cabinet of a torso full of card drawers on long thin legs, bent forward from the hip under a yoke of shoulders, a low head
 * jutting out before it with two lit lenses, and a ledger chained to its chest whose cover swings open as it reads. Its right hand holds a brass stamp,
 * raised overhead through the tell and brought down before it; its left ends in a clawed hand.
 */
public class RegistrarModel extends EntityModel<RegistrarRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "registrar"), "main");

    private static final float HIP_Y        = 4;
    /** How far it is bent forward from the hip, the head and arms turned back so they hang and look ahead. */
    private static final float STOOP        = 0.4F;
    private static final float WALK_RATE    = 0.5F;
    private static final float LEG_SWING    = 0.55F;
    private static final float ARM_SWING    = 0.2F;
    /** Its stamp arm raised overhead through the tell, then brought down before it to the floor. */
    private static final float STAMP_RAISED = -2.7F;
    private static final float STAMP_DOWN   = -0.9F;
    /** How far its idle stamping lifts the arm. */
    private static final float WORK_LIFT    = 0.8F;
    /** How far the ledger's cover swings open as it reads. */
    private static final float COVER_OPEN   = -2.3F;
    private static final float PUNCH_PITCH  = -1.6F;
    private static final float BREATH_RATE  = 0.06F;
    private static final float BREATH_SWAY  = 0.03F;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart cover;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public RegistrarModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        cover = body.getChild("ledger").getChild("cover");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // From the hip: the cabinet of its torso, the pelvis under it and the yoke of its shoulders over it
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -17, -4, 10, 17, 8)
                        .texOffs(0, 25).addBox(-4.5F, -2, -3.5F, 9, 3, 7)
                        .texOffs(36, 0).addBox(-6.5F, -18, -4.5F, 13, 3, 9),
                PartPose.offsetAndRotation(0, HIP_Y, 0, STOOP, 0, 0));

        // A low head jutting out before the yoke, two lenses standing out of its face
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(80, 0).addBox(-3, -4, -7, 6, 5, 7)
                        .texOffs(106, 0).addBox(-2.5F, -3, -8, 2, 2, 1)
                        .texOffs(106, 0).mirror().addBox(0.5F, -3, -8, 2, 2, 1).mirror(false),
                PartPose.offsetAndRotation(0, -18, -2, -STOOP, 0, 0));

        // The ledger on its chest, sunk a little into it, its cover hinged on its right edge
        var ledger = body.addOrReplaceChild("ledger", CubeListBuilder.create()
                        .texOffs(36, 12).addBox(-4, -4, -2, 8, 9, 3),
                PartPose.offset(0, -12, -4));
        ledger.addOrReplaceChild("cover", CubeListBuilder.create()
                        .texOffs(58, 12).addBox(0, 0, -1, 8, 9, 1),
                PartPose.offset(-4, -4, -2));

        // Long thin arms from the yoke: the right holds the stamp by its handle, the left ends in a clawed hand
        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(76, 12).addBox(-2, -1, -1.5F, 3, 15, 3),
                PartPose.offsetAndRotation(-6.5F, -16, 0, -STOOP, 0, 0));
        rightArm.addOrReplaceChild("stamp", CubeListBuilder.create()
                        .texOffs(100, 12).addBox(-1, 0, -1, 2, 3, 2)
                        .texOffs(100, 17).addBox(-2.5F, 3, -2.5F, 5, 2, 5),
                PartPose.offset(-0.5F, 14, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(76, 12).addBox(-1, -1, -1.5F, 3, 15, 3)
                        .texOffs(100, 24).addBox(-1.5F, 13, -2, 4, 3, 4),
                PartPose.offsetAndRotation(6.5F, -16, 0, -STOOP, 0, 0));

        addLeg(root, "right_leg", -2.5F, false);
        addLeg(root, "left_leg", 2.5F, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A long thin leg in a flat iron shoe. */
    private static PartDefinition addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 35).addBox(-1.5F, 0, -1.5F, 3, 19, 3)
                .texOffs(12, 35).addBox(-2, 17, -4, 4, 3, 6);
        return root.addOrReplaceChild(name, builder, PartPose.offset(x, HIP_Y, 0));
    }

    @Override
    public void setupAnim(RegistrarRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = state.walkAnimationPos * WALK_RATE;
        float swing = Mth.sin(stride) * speed;
        rightLeg.xRot = swing * LEG_SWING;
        leftLeg.xRot = -swing * LEG_SWING;
        body.xRot = STOOP + Mth.sin(state.ageInTicks * BREATH_RATE) * BREATH_SWAY;

        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = -STOOP + state.xRot * Mth.DEG_TO_RAD;

        cover.yRot = opened(state.stamp) * COVER_OPEN;

        float rightPitch = -STOOP - swing * ARM_SWING;
        if (state.stamp > 0)
            rightPitch = stampPitch(state.stamp);
        else if (state.work > 0)
            rightPitch -= Mth.sin(state.work / Registrar.WORK_TICKS * Mth.PI) * WORK_LIFT;
        rightArm.xRot = rightPitch;

        float leftPitch = -STOOP + swing * ARM_SWING;
        if (state.attackTime > 0)
            leftPitch = Mth.lerp(Mth.sin(state.attackTime * Mth.PI), leftPitch, PUNCH_PITCH);
        leftArm.xRot = leftPitch;
    }

    /** How far the ledger stands open, 0 to 1: opening through the tell, shutting through the recovery. */
    private static float opened(float stamp)
    {
        if (stamp <= 0)
            return 0;
        float open = stamp <= RegistrarStamp.TELL_TICKS ? Mth.clamp(stamp / 6, 0, 1)
                                                        : Mth.clamp(1 - (stamp - RegistrarStamp.TELL_TICKS) / RegistrarStamp.RECOVER_TICKS, 0, 1);
        return open * open * (3 - 2 * open);
    }

    /** The stamp arm: rising overhead through the tell, slammed down before it as the tell ends, then lowered back through the recovery. */
    private static float stampPitch(float stamp)
    {
        if (stamp <= RegistrarStamp.TELL_TICKS)
        {
            float up = Mth.clamp(stamp / (RegistrarStamp.TELL_TICKS - 2), 0, 1);
            return Mth.lerp(up * up * (3 - 2 * up), -STOOP, STAMP_RAISED);
        }
        float after = stamp - RegistrarStamp.TELL_TICKS;
        if (after <= 1)
            return Mth.lerp(after, STAMP_RAISED, STAMP_DOWN);
        float back = Mth.clamp((after - 1) / (RegistrarStamp.RECOVER_TICKS - 1), 0, 1);
        return Mth.lerp(back, STAMP_DOWN, -STOOP);
    }
}
