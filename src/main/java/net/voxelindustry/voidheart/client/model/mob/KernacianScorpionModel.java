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
import net.voxelindustry.voidheart.client.render.state.KernacianScorpionRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.LimbBend;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionGait;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionTail;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * The Kernacian Scorpion: riveted pewter plate over a frame of void metal, low and broad, its joints brass. Its core shows between the front plate and the
 * first of the back's, under the driver, who sits behind its head; the gunner sits on a pedestal at the root of the tail, which is carried high over both.
 * Its feet stand where {@link ScorpionGait} has them, its legs bent to them by {@link LimbBend}. Every box's place on the texture is repeated in
 * {@code .claude/tools/kernacian_scorpion.lua}, which paints it.
 */
public class KernacianScorpionModel extends EntityModel<KernacianScorpionRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "kernacian_scorpion"), "main");

    private static final float PIXELS = 16, GROUND = 24;
    private static final float HIPS = GROUND - (float) HIP_UP * PIXELS;

    /** How much slimmer each plate of the tail is than the one before. */
    private static final float SLIMMER = 0.32F, TAIL_LINK = (float) ScorpionTail.LINK * PIXELS;
    /** Its plates apart by more than this, the rods between them show. */
    private static final float APART = 1.02F;
    private static final int   ROD_U = 224, ROD_V = 26;
    private static final float BREATH_RATE = 0.06F, BREATH = 0.012F;
    private static final float CLAW_OPEN = 0.16F, CLAW_RATE = 0.045F, CLAW_IDLE = 0.05F, HOOK = 0.5F, CLAW_GAPE = 0.55F;
    /** How far a striking arm runs forward, how nearly it straightens and how far in it turns, and how far the arms rise and close in to parry. */
    private static final float RUNS_OUT = 7, STRAIGHTENS = 0.8F, REACHES_IN = 0.25F, RISES = 0.75F, CLOSES = 0.45F;

    /** How its arms lie folded: turned out from the shoulder, back in from the elbow, and one higher than the other. */
    private static final float ARM_OUT = 0.9F, ARM_IN = 2.35F, ARM_OVER = 0.2F;

    private final ModelPart[] tail   = new ModelPart[ScorpionTail.LINKS];
    private final ModelPart[] rods   = new ModelPart[ScorpionTail.LINKS];
    private final ModelPart   sting;
    private final ModelPart[] arms   = new ModelPart[2], forearms = new ModelPart[2];
    private final ModelPart[] claws  = new ModelPart[2];
    private final ModelPart[] seats  = new ModelPart[2];
    private final ModelPart[] posts  = new ModelPart[2];
    private final ModelPart   front;
    private final ModelPart[] uppers = new ModelPart[ScorpionGait.LEGS];
    private final ModelPart[] lowers = new ModelPart[ScorpionGait.LEGS];

    public KernacianScorpionModel(ModelPart root)
    {
        super(root);
        var body = root.getChild("body");
        var link = body;
        for (int i = 0; i < tail.length; i++)
        {
            tail[i] = link = link.getChild("tail" + i);
            rods[i] = link.getChild("rod");
        }
        sting = link.getChild("sting");
        for (int i = 0; i < 2; i++)
        {
            arms[i] = body.getChild("arm" + i);
            forearms[i] = arms[i].getChild("forearm");
            claws[i] = forearms[i].getChild("palm").getChild("claw");
        }
        seats[0] = body.getChild("driver_seat");
        seats[1] = body.getChild("gunner_seat");
        posts[0] = body.getChild("driver_post");
        posts[1] = body.getChild("gunner_post");
        front = body.getChild("front");
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
        {
            uppers[leg] = root.getChild("upper" + leg);
            lowers[leg] = root.getChild("lower" + leg);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                // The frame under the plates of the back
                .texOffs(0, 80).addBox(-10, -2.8F, -0.5F, 20, 6, 40)
                // The core in its three ribs, and the plates behind it
                .texOffs(0, 148).addBox(-14, -10.4F, -0.5F, 28, 9, 8)
                .texOffs(72, 148).addBox(-12.3F, -12, -1, 2, 12, 10)
                .texOffs(72, 148).addBox(-1, -12.1F, -1, 2, 12, 10)
                .texOffs(72, 148).addBox(10.3F, -12, -1, 2, 12, 10)
                .texOffs(132, 0).addBox(-17, -13.5F, 7, 34, 12, 13)
                .texOffs(132, 25).addBox(-16, -14.2F, 18.5F, 32, 12, 13)
                .texOffs(132, 50).addBox(-14, -13.1F, 30, 28, 11, 13)
                .texOffs(132, 74).addBox(-11, -11.6F, 41.5F, 22, 10, 12), PartPose.offset(0, HIPS, 0));

        var front = body.addOrReplaceChild("front", CubeListBuilder.create()
                .texOffs(0, 43).addBox(-12, -3, -30, 24, 7, 30)
                .texOffs(0, 0).addBox(-17, -13, -32, 34, 11, 32)
                // The shield before the driver, and the two levers behind it
                .texOffs(178, 148).addBox(-11, -16, -31, 22, 4, 9)
                .texOffs(178, 168).addBox(-5, -18, -21, 1, 6, 1)
                .texOffs(178, 168).addBox(4, -18, -21, 1, 6, 1), PartPose.ZERO);
        front.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 127).addBox(-11, -4.5F, -12, 22, 9, 12)
                .texOffs(68, 127).addBox(-8, -2, -12.6F, 16, 3, 1)
                .texOffs(68, 131).addBox(-8, 1.8F, -14, 4, 7, 5)
                .texOffs(68, 131).addBox(4, 1.8F, -14, 4, 7, 5), PartPose.offset(0, -5, -31));
        for (int side : new int[] { -1, 1 })
        {
            // Plates hung over the legs' roots, flaring out
            body.addOrReplaceChild(side < 0 ? "left_skirt" : "right_skirt", CubeListBuilder.create()
                    .texOffs(132, 96).addBox(side < 0 ? -3 : 0, 0, -13, 3, 10, 26), PartPose.offsetAndRotation(side * 16.6F, -10.5F, -15.5F, 0, 0, -side * 0.42F));
            body.addOrReplaceChild(side < 0 ? "left_stack" : "right_stack", CubeListBuilder.create()
                    .texOffs(120, 170).addBox(-2.5F, -12, -2.5F, 5, 12, 5), PartPose.offsetAndRotation(side * 9, -12, 24, -0.3F, 0, side * 0.12F));
            arm(body, side);
        }

        // The seats hang by their middle, so they stay level when it climbs
        body.addOrReplaceChild("driver_seat", seat().texOffs(48, 170).addBox(-5.5F, -10, 5.2F, 11, 12, 2), PartPose.offset(0, HIPS_TO_DRIVER, -(float) DRIVER_ALONG * PIXELS));
        body.addOrReplaceChild("pedestal", CubeListBuilder.create()
                .texOffs(200, 100).addBox(-5, -17, -5, 10, 16, 10), PartPose.offset(0, -12, -(float) GUNNER_ALONG * PIXELS));
        // Its back is low, so that whoever watches from behind sees over it
        body.addOrReplaceChild("gunner_seat", seat().texOffs(90, 127).addBox(-5.5F, -4, 5.2F, 11, 5, 2),
                PartPose.offset(0, HIPS_TO_GUNNER, -(float) GUNNER_ALONG * PIXELS));
        // What the seats swing out on, sunk in the hull till then
        body.addOrReplaceChild("driver_post", post(), PartPose.offset(0, HIPS_TO_DRIVER, -(float) DRIVER_ALONG * PIXELS));
        body.addOrReplaceChild("gunner_post", post(), PartPose.offset(0, HIPS_TO_GUNNER, -(float) GUNNER_ALONG * PIXELS));

        tail(body);
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
            leg(root, leg);
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static final float HIPS_TO_DRIVER = (float) (HIP_UP - DRIVER_UP) * 16, HIPS_TO_GUNNER = (float) (HIP_UP - GUNNER_UP) * 16;

    private static CubeListBuilder seat()
    {
        return CubeListBuilder.create().texOffs(0, 170).addBox(-6, 0, -6, 12, 3, 12);
    }

    private static CubeListBuilder post()
    {
        return CubeListBuilder.create().texOffs(186, 168).addBox(-2, 1.5F, -2, 4, 12, 4);
    }

    private static void arm(PartDefinition body, int side)
    {
        var arm = body.addOrReplaceChild("arm" + (side < 0 ? 0 : 1), CubeListBuilder.create()
                .texOffs(140, 148).addBox(-4.5F, -4.5F, -4.5F, 9, 9, 9)
                .texOffs(88, 190).addBox(-4, -4, -19, 8, 8, 18), PartPose.offsetAndRotation(side * 15, -3, -28, 0.12F, -side * 0.75F, 0));
        var forearm = arm.addOrReplaceChild("forearm", CubeListBuilder.create()
                .texOffs(140, 148).addBox(-4.5F, -4.5F, -4.5F, 9, 9, 9, new CubeDeformation(-0.3F))
                .texOffs(140, 190).addBox(-4.5F, -4.4F, -17, 9, 9, 16, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, 0, -20, -0.05F, side * 0.95F, 0));
        var palm = forearm.addOrReplaceChild("palm", CubeListBuilder.create()
                .texOffs(190, 190).addBox(-7, -5, -14, 14, 10, 14)
                // The finger that stays still is the outer one
                .texOffs(0, 220).addBox(side > 0 ? 1.5F : -6.5F, -3.5F, -33, 5, 7, 20), PartPose.offsetAndRotation(0, 0, -15, -0.1F, -side * 0.1F, 0));
        palm.addOrReplaceChild("hook", hook(), PartPose.offsetAndRotation(side * 4, 0, -31, 0, side * HOOK, 0));
        var claw = palm.addOrReplaceChild("claw", CubeListBuilder.create()
                .texOffs(50, 220).addBox(-2, -3, -19, 4, 6, 20), PartPose.offsetAndRotation(-side * 4.4F, 0, -13, 0, side * CLAW_OPEN, 0));
        claw.addOrReplaceChild("hook", hook(), PartPose.offsetAndRotation(0, 0, -17, 0, -side * HOOK, 0));
    }

    /** The end of a finger, bent in toward the other. */
    private static CubeListBuilder hook()
    {
        return CubeListBuilder.create().texOffs(90, 134).addBox(-1.5F, -2.5F, -9, 3, 5, 10);
    }

    private static void tail(PartDefinition body)
    {
        var link = body;
        var bends = ScorpionTail.REST.bends();
        for (int i = 0; i < bends.length; i++)
        {
            var pose = i == 0 ? PartPose.offsetAndRotation(0, -7, 50, bends[0], 0, 0) : PartPose.offsetAndRotation(0, 0, TAIL_LINK, bends[i], 0, 0);
            link = link.addOrReplaceChild("tail" + i, CubeListBuilder.create()
                    .texOffs(146, 220).addBox(-3, -3, -3, 6, 6, 6, new CubeDeformation(0.4F))
                    .texOffs(98, 220).addBox(-5.5F, -5, 0.5F, 11, 10, 13, new CubeDeformation(-i * SLIMMER, -i * SLIMMER, -0.6F)), pose);
            link.addOrReplaceChild("rod", CubeListBuilder.create().texOffs(ROD_U, ROD_V).addBox(-2, -2, 0, 4, 4, 12), PartPose.ZERO);
        }
        link.addOrReplaceChild("sting", CubeListBuilder.create()
                .texOffs(146, 220).addBox(-3, -3, -3, 6, 6, 6)
                .texOffs(170, 216).addBox(-6, -6, 0.5F, 12, 12, 14, new CubeDeformation(-0.5F))
                .texOffs(222, 214).addBox(-1.5F, -0.5F, 13, 3, 3, 12), PartPose.offsetAndRotation(0, 0, TAIL_LINK, ScorpionTail.REST.stingPitch(), 0, 0));
    }

    private static void leg(PartDefinition root, int leg)
    {
        var pose = new Limb().bend(leg, (float) FOOT_ALONG[ScorpionGait.row(leg)], (float) (ScorpionGait.side(leg) * FOOT_ASIDE), 0);
        root.addOrReplaceChild("upper" + leg, CubeListBuilder.create()
                .texOffs(0, 190).addBox(-3, -1, -3, 6, 20, 6), PartPose.offsetAndRotation(pose.hipX, pose.hipY, pose.hipZ, pose.upper, pose.turn, 0));
        root.addOrReplaceChild("lower" + leg, CubeListBuilder.create()
                .texOffs(40, 190).addBox(-3.5F, -3.5F, -3.5F, 7, 7, 7)
                .texOffs(24, 190).addBox(-2, 1, -2, 4, 26, 4)
                .texOffs(68, 190).addBox(-1.5F, (float) LOWER * PIXELS - 8, -1.5F, 3, 8, 3), PartPose.offsetAndRotation(pose.kneeX, pose.kneeY, pose.kneeZ, pose.lower, pose.turn, 0));
    }

    /** One leg's bones as the model takes them. */
    private static final class Limb
    {
        private float hipX, hipY, hipZ, kneeX, kneeY, kneeZ, turn, upper, lower;

        /** @param along where the foot is along the body, {@code aside} to its right and {@code up} over the middle of its feet, in blocks */
        private Limb bend(int leg, float along, float aside, float up)
        {
            float hipAlong = (float) HIP_ALONG[ScorpionGait.row(leg)], hipAside = (float) (ScorpionGait.side(leg) * HIP_ASIDE);
            // The model faces -z with its right on -x
            float wayX = -(aside - hipAside), wayZ = -(along - hipAlong);
            float reach = Mth.sqrt(wayX * wayX + wayZ * wayZ);
            wayX = reach < 1e-3F ? -ScorpionGait.side(leg) : wayX / reach;
            wayZ = reach < 1e-3F ? 0 : wayZ / reach;
            var bend = LimbBend.of(reach, HIP_UP - up, UPPER, LOWER);
            hipX = -hipAside * PIXELS;
            hipY = HIPS;
            hipZ = -hipAlong * PIXELS;
            kneeX = hipX + wayX * (float) bend.out() * PIXELS;
            kneeY = hipY - (float) bend.up() * PIXELS;
            kneeZ = hipZ + wayZ * (float) bend.out() * PIXELS;
            turn = (float) Mth.atan2(wayX, wayZ);
            upper = (float) bend.upperLean();
            lower = (float) bend.lowerLean();
            return this;
        }
    }

    private final Limb limb = new Limb();
    private final Quaternionf seatTurn = new Quaternionf();
    private final Vector3f seatAngles = new Vector3f();

    @Override
    public void setupAnim(KernacianScorpionRenderState state)
    {
        super.setupAnim(state);
        float breath = Mth.sin(state.ageInTicks * BREATH_RATE) * BREATH;
        for (int i = 0; i < tail.length; i++)
        {
            tail[i].xRot = state.tail.bends()[i] + breath;
            tail[i].yRot = state.tailSway * Mth.DEG_TO_RAD / tail.length + (i == 0 ? state.tail.yaw() : 0);
            if (i > 0)
                tail[i].z = TAIL_LINK * state.tail.stretch();
            rods[i].visible = state.tail.stretch() > APART;
            rods[i].zScale = state.tail.stretch();
        }
        sting.xRot = state.tail.stingPitch();
        sting.yRot = state.tail.stingYaw();
        sting.z = TAIL_LINK * state.tail.stretch();
        for (int i = 0; i < 2; i++)
        {
            int side = i == 0 ? -1 : 1;
            arms[i].z -= state.thrust[i] * RUNS_OUT;
            arms[i].yRot = Mth.lerp(state.thrust[i], arms[i].yRot, side * REACHES_IN);
            forearms[i].yRot *= 1 - state.thrust[i] * STRAIGHTENS;
            arms[i].xRot -= state.raised * RISES + state.lift;
            forearms[i].yRot += side * state.raised * CLOSES;
            // Folded they lie crossed before it, one over the other
            arms[i].yRot = Mth.lerp(state.tuck, arms[i].yRot, -side * ARM_OUT);
            arms[i].xRot = Mth.lerp(state.tuck, arms[i].xRot, side * ARM_OVER);
            forearms[i].yRot = Mth.lerp(state.tuck, forearms[i].yRot, side * ARM_IN);
            claws[i].yRot += Mth.sin(state.ageInTicks * CLAW_RATE + i * 2.1F) * CLAW_IDLE + side * state.gape[i] * CLAW_GAPE;
        }
        seatTurn.set(state.level).getEulerAnglesZYX(seatAngles);
        front.visible = !state.seenThrough;
        for (var post : posts)
            post.y -= state.seatsOut * PIXELS;
        for (var seat : seats)
        {
            seat.y -= state.seatsOut * PIXELS;
            seat.xRot = seatAngles.x;
            seat.yRot = seatAngles.y;
            seat.zRot = seatAngles.z;
        }
        for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
        {
            limb.bend(leg, state.along[leg], state.aside[leg], state.up[leg]);
            set(uppers[leg], limb.hipX, limb.hipY, limb.hipZ, limb.upper, limb.turn);
            set(lowers[leg], limb.kneeX, limb.kneeY, limb.kneeZ, limb.lower, limb.turn);
        }
    }

    private static void set(ModelPart part, float x, float y, float z, float xRot, float yRot)
    {
        part.x = x;
        part.y = y;
        part.z = z;
        part.xRot = xRot;
        part.yRot = yRot;
    }
}
