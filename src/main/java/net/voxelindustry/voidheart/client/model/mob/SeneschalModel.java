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
import net.voxelindustry.voidheart.client.render.mob.SeneschalRenderState;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel;
import net.voxelindustry.voidheart.common.content.palace.SeneschalDuel.Move;
import net.voxelindustry.voidheart.common.content.palace.SeneschalSeal;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Seneschal: a tall steward in gilded scale over a long robe, a high collar and a gilt mask, a ring of keys at its belt, and a halberd held in its
 * right hand, its blade and hook near the top of a haft taller than itself.
 * <p>
 * Every move is a blend between held poses, each starting from and ending in its guard, so one move hands over to the next without a jump. In guard
 * the haft lies level across its chest with the blade toward its foe; a parry snaps the haft up to meet the blow, then the blade is drawn back and
 * driven in. Its runs are a wide sweep from its right, a thrust and a blow from overhead; after a run it stands open, the halberd's tip on the floor
 * and its shoulders sunk. To seal a room it raises the halberd upright in both hands and drives its butt into the floor.
 */
public class SeneschalModel extends EntityModel<SeneschalRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "seneschal"), "main");

    private static final float WALK_RATE = 0.6F;
    private static final float WALK_REACH = 0.35F;
    private static final float ARM_SWAY = 0.12F;
    /** Where the right hand grips the haft, down its arm. */
    private static final float GRIP = 13;
    /** How far in front of the arm the haft is held. */
    private static final float HALBERD_OUT = -2.75F;

    /** Ticks it takes to snap from guard into a pose, and to strike once wound. */
    private static final float SNAP_TICKS = 2;
    private static final float STRIKE_TICKS = 2;
    private static final float OPEN_EASE_TICKS = 5;

    /**
     * A held pose: the body's lean and twist, the head's bow, both arms, the halberd's angles in the right hand, how far it slides down through the
     * grip and how far forward the right arm reaches. The halberd is turned across the body by the right arm's yaw, which turns about the body's
     * upright; its own yaw turns about the tilted arm and would tip the haft down.
     */
    private record Pose(float bodyX, float bodyY, float headX, float rightX, float rightY, float rightZ, float leftX, float leftY, float leftZ,
                        float halberdX, float halberdY, float halberdZ, float slide, float reach)
    {
        Pose lerp(Pose to, float t)
        {
            return new Pose(Mth.lerp(t, bodyX, to.bodyX), Mth.lerp(t, bodyY, to.bodyY), Mth.lerp(t, headX, to.headX),
                    Mth.lerp(t, rightX, to.rightX), Mth.lerp(t, rightY, to.rightY), Mth.lerp(t, rightZ, to.rightZ),
                    Mth.lerp(t, leftX, to.leftX), Mth.lerp(t, leftY, to.leftY), Mth.lerp(t, leftZ, to.leftZ),
                    Mth.lerp(t, halberdX, to.halberdX), Mth.lerp(t, halberdY, to.halberdY), Mth.lerp(t, halberdZ, to.halberdZ),
                    Mth.lerp(t, slide, to.slide), Mth.lerp(t, reach, to.reach));
        }
    }

    // Halberd upright beside it, the haft resting in its hand
    private static final Pose AT_EASE = new Pose(0, 0, 0, -0.2F, 0, 0, 0, 0, 0.05F, 0.2F, 0, 0, 0, 0);
    // The haft level across its chest, the blade toward its foe, the left hand on the haft
    private static final Pose GUARD = new Pose(0.05F, 0, 0, -0.75F, -0.45F, 0, -1.1F, 0.5F, 0, 2.15F, 0, 0, 2, 0);
    // The haft snapped up across its front to meet a blow
    private static final Pose PARRY = new Pose(-0.05F, -0.15F, -0.1F, -1.4F, -0.7F, 0, -1.7F, 0.6F, 0, 1.95F, 0, 0, 0, -1);
    // The blade drawn back past its right side, ready to be driven in
    private static final Pose DRAWN = new Pose(-0.05F, 0.45F, 0, -0.55F, 0.15F, 0, -1.0F, 0.45F, 0, 1.95F, 0, 0, 4, 3);
    private static final Pose LUNGE = new Pose(0.2F, -0.25F, 0.1F, -1.5F, -0.15F, 0, -1.3F, 0.35F, 0, Mth.PI, 0, 0, -2, -4);
    // The wide sweep: wound back to its right, then carried across to its left
    private static final Pose WIDE_WOUND = new Pose(0, 0.8F, 0, -1.45F, 1.0F, 0, -0.3F, 0, -0.2F, Mth.PI, 0, 0, -4, 0);
    private static final Pose WIDE_STRUCK = new Pose(0.1F, -0.7F, 0, -1.45F, -1.0F, 0, -0.2F, 0, -0.1F, Mth.PI, 0, 0, -4, 0);
    // The thrust: drawn back along its side, then driven straight out
    private static final Pose THRUST_DRAWN = new Pose(-0.12F, 0.3F, 0, -1.5F, 0.1F, 0, -1.3F, 0.4F, 0, Mth.PI, 0, 0, 2, 4);
    private static final Pose THRUST_STRUCK = new Pose(0.22F, -0.2F, 0.1F, -1.55F, 0, 0, -1.45F, 0.3F, 0, Mth.PI, 0, 0, -4, -5);
    // The overhead blow: raised high behind its head, then brought down before it
    private static final Pose OVERHEAD_RAISED = new Pose(-0.15F, 0, -0.2F, -2.9F, 0.15F, 0, -2.7F, 0.35F, 0, Mth.PI, 0, 0, -2, 0);
    private static final Pose OVERHEAD_STRUCK = new Pose(0.35F, 0, 0.25F, -0.75F, 0.05F, 0, -0.8F, 0.35F, 0, 2.75F, 0, 0, -2, -1);
    // Winded: the halberd's tip on the floor before it, the shoulders sunk and the head bowed
    private static final Pose OPEN = new Pose(0.28F, 0, 0.5F, -0.45F, -0.2F, 0.1F, 0.15F, 0, -0.15F, 2.55F, 0, 0, 4, 0);
    // The seal: the halberd held upright in both hands, raised, then its butt driven into the floor
    private static final Pose SLAM_RAISED = new Pose(-0.08F, 0, -0.25F, -1.9F, 0, 0, -2.0F, 0.6F, 0, 1.9F, 0, 0, -6, -1);
    private static final Pose SLAM_STRUCK = new Pose(0.12F, 0, 0.15F, -0.75F, 0, 0, -0.85F, 0.6F, 0, 0.75F, 0, 0, 7, -1);

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart halberd;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public SeneschalModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        halberd = rightArm.getChild("halberd");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The trunk sunk into the robe's skirt, the belt round both, the collar standing over the trunk's top, the keys hung a hair off the belt
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -16, -3, 10, 18, 6)
                        .texOffs(32, 0).addBox(-6, 0, -4, 12, 11, 8)
                        .texOffs(72, 0).addBox(-6.5F, -1, -4.5F, 13, 2, 9)
                        .texOffs(40, 24).addBox(-4.5F, -17, -4, 9, 3, 8)
                        .texOffs(54, 40).addBox(6.55F, 0, -1.5F, 1, 4, 3),
                PartPose.offset(0, 10, 0));

        // The head, its mask sunk a little into its face
        body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-3.5F, -8, -3.5F, 7, 8, 7)
                        .texOffs(28, 24).addBox(-2.5F, -7, -4.3F, 5, 5, 1),
                PartPose.offset(0, -16, 0));

        // Long arms a hair clear of the trunk, each under a pauldron that sinks into the trunk's shoulder
        var rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-1.5F, -2, -2, 3, 16, 4)
                        .texOffs(14, 40).addBox(-2.5F, -3.5F, -3.5F, 5, 4, 7),
                PartPose.offset(-6.6F, -14, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(0, 40).addBox(-1.5F, -2, -2, 3, 16, 4)
                        .texOffs(14, 40).addBox(-2.5F, -3.5F, -3.5F, 5, 4, 7),
                PartPose.offset(6.6F, -14, 0));

        // The halberd in the right hand, held a little in front of it: a haft taller than its bearer, a spike sunk onto its top, the blade
        // forward and the hook behind, each a hair thinner than the haft and sunk into it
        rightArm.addOrReplaceChild("halberd", CubeListBuilder.create()
                        .texOffs(124, 0).addBox(-0.5F, -31, -0.5F, 1, 41, 1)
                        .texOffs(74, 40).addBox(-0.5F, -35, -1, 1, 5, 2, ModelBoxes.proud(-1, 0, 0))
                        .texOffs(62, 40).addBox(-0.5F, -28, -5, 1, 6, 5, ModelBoxes.proud(-1, 0, 0))
                        .texOffs(80, 40).addBox(-0.5F, -27, -0.2F, 1, 2, 3, ModelBoxes.proud(-1, 0, 0)),
                PartPose.offset(0, GRIP, HALBERD_OUT));

        // Legs under the robe, showing below its hem
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(38, 40).addBox(-2, 0, -2, 4, 13, 4),
                PartPose.offset(-2.5F, 11, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().mirror()
                        .texOffs(38, 40).addBox(-2, 0, -2, 4, 13, 4),
                PartPose.offset(2.5F, 11, 0));

        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(SeneschalRenderState state)
    {
        super.setupAnim(state);

        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * state.walkAnimationSpeed;
        rightLeg.xRot = stride * WALK_REACH;
        leftLeg.xRot = -stride * WALK_REACH;

        var pose = pose(state);
        body.xRot = pose.bodyX;
        body.yRot = pose.bodyY;
        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD - pose.bodyY, -1, 1);
        head.xRot = state.xRot * Mth.DEG_TO_RAD + pose.headX;
        rightArm.xRot = pose.rightX + (state.guarding ? 0 : -stride * ARM_SWAY);
        rightArm.yRot = pose.rightY;
        rightArm.zRot = pose.rightZ;
        rightArm.z = pose.reach;
        leftArm.xRot = pose.leftX + (state.guarding ? 0 : stride * ARM_SWAY);
        leftArm.yRot = pose.leftY;
        leftArm.zRot = pose.leftZ;
        halberd.xRot = pose.halberdX;
        halberd.yRot = pose.halberdY;
        halberd.zRot = pose.halberdZ;
        halberd.y = GRIP + pose.slide;
    }

    private static Pose pose(SeneschalRenderState state)
    {
        if (state.slam > 0)
            return slam(state.slam, state.guarding ? GUARD : AT_EASE);
        if (!state.guarding && state.stance == SeneschalDuel.Stance.GUARD)
            return AT_EASE;
        float ticks = state.poseTicks;
        return switch (state.stance)
        {
            case GUARD -> GUARD;
            case RIPOSTE -> riposte(ticks);
            case OPEN -> open(ticks);
            case SWING -> state.move == null ? GUARD : swing(state.move, ticks);
        };
    }

    private static Pose slam(float ticks, Pose from)
    {
        if (ticks < SeneschalSeal.SLAM_STRIKE)
            return from.lerp(SLAM_RAISED, eased(ticks / (SeneschalSeal.SLAM_STRIKE - STRIKE_TICKS)));
        float after = ticks - SeneschalSeal.SLAM_STRIKE;
        if (after < STRIKE_TICKS)
            return SLAM_RAISED.lerp(SLAM_STRUCK, fall(after / STRIKE_TICKS));
        float back = (after - STRIKE_TICKS) / (SeneschalSeal.SLAM_TICKS - SeneschalSeal.SLAM_STRIKE - STRIKE_TICKS);
        return SLAM_STRUCK.lerp(from, eased(back));
    }

    /** The parry's snap, the blade drawn back while the glint runs up its edge, the lunge, and the return to guard. */
    private static Pose riposte(float ticks)
    {
        if (ticks < SNAP_TICKS)
            return GUARD.lerp(PARRY, fall(ticks / SNAP_TICKS));
        if (ticks < SeneschalDuel.RIPOSTE_TICKS)
            return PARRY.lerp(DRAWN, eased((ticks - SNAP_TICKS) / (SeneschalDuel.RIPOSTE_TICKS - SNAP_TICKS)));
        float after = ticks - SeneschalDuel.RIPOSTE_TICKS;
        if (after < STRIKE_TICKS)
            return DRAWN.lerp(LUNGE, fall(after / STRIKE_TICKS));
        return LUNGE.lerp(GUARD, eased((after - STRIKE_TICKS) / (SeneschalDuel.RIPOSTE_RECOVERY - STRIKE_TICKS)));
    }

    private static Pose open(float ticks)
    {
        if (ticks < OPEN_EASE_TICKS)
            return GUARD.lerp(OPEN, eased(ticks / OPEN_EASE_TICKS));
        float left = SeneschalDuel.OPEN_TICKS - ticks;
        if (left < OPEN_EASE_TICKS)
            return GUARD.lerp(OPEN, eased(left / OPEN_EASE_TICKS));
        return OPEN;
    }

    /** A swing wound up over most of its wind-up, held a moment, struck in two ticks, and drawn back to guard. */
    private static Pose swing(Move move, float ticks)
    {
        var wound = switch (move)
        {
            case WIDE -> WIDE_WOUND;
            case THRUST -> THRUST_DRAWN;
            case OVERHEAD -> OVERHEAD_RAISED;
        };
        var struck = switch (move)
        {
            case WIDE -> WIDE_STRUCK;
            case THRUST -> THRUST_STRUCK;
            case OVERHEAD -> OVERHEAD_STRUCK;
        };
        float strikeFrom = move.windup - STRIKE_TICKS;
        if (ticks < strikeFrom)
            return GUARD.lerp(wound, eased(ticks / (strikeFrom * 0.8F)));
        if (ticks < move.windup)
            return wound.lerp(struck, fall((ticks - strikeFrom) / STRIKE_TICKS));
        return struck.lerp(GUARD, eased((ticks - move.windup) / SeneschalDuel.SWING_RECOVERY));
    }

    /** How far into the riposte's draw the glint has run up the blade's edge, from 0 to 1, or -1 when there is none. */
    public static float glint(SeneschalRenderState state)
    {
        if (state.stance != SeneschalDuel.Stance.RIPOSTE || state.slam > 0 || state.poseTicks < SNAP_TICKS || state.poseTicks >= SeneschalDuel.RIPOSTE_TICKS)
            return -1;
        return (state.poseTicks - SNAP_TICKS) / (SeneschalDuel.RIPOSTE_TICKS - SNAP_TICKS);
    }

    private static float eased(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Fast at first, as a blow or a snap is. */
    private static float fall(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }
}
