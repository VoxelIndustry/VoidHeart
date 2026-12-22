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
import net.voxelindustry.voidheart.client.render.state.PallbearerRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.LimbBend;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerBalance.*;

/**
 * A long gaunt body carried high on four spindly legs, a ragged pall hung over its back and trailing behind, its neck hanging down before it under a hood
 * with a pale mask that has no eyes. Modelled at half size, a pixel to an eighth of a block. Its feet stand where the server has them and its legs bend
 * between them and its hips by {@link LimbBend}, so what is seen is what can be struck.
 */
public class PallbearerModel extends EntityModel<PallbearerRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "pallbearer"), "main");

    /** How much larger it is drawn than modelled, and how many of the model's pixels make a block then. */
    public static final float SCALE = 2;
    private static final float PIXELS = 16 / SCALE;
    private static final float GROUND = 24;

    private static final int   SEGMENTS = 3;
    private static final float SEGMENT_SPACING = 34;
    private static final float SWAY_RATE = 0.05F, SWAY = 0.035F, SWAY_LAG = 0.9F;
    private static final float CLOTH_RATE = 0.045F, CLOTH_SWAY = 0.07F, CLOTH_FLARE = 0.1F;
    private static final float TRAIN_LIFT = 0.25F;
    // How far a foot's talons are turned out from the way the body goes, and how they hang once it is this high off the ground
    private static final float SPLAY = 0.5F;
    private static final float HANG = 0.75F, HANG_AT = 5;

    private final ModelPart   body;
    private final ModelPart   neck;
    private final ModelPart   train;
    private final ModelPart[] segments = new ModelPart[SEGMENTS];
    private final ModelPart[] leftPall = new ModelPart[SEGMENTS];
    private final ModelPart[] rightPall = new ModelPart[SEGMENTS];
    private final ModelPart[] thighs = new ModelPart[PallbearerGait.LEGS];
    private final ModelPart[] shins  = new ModelPart[PallbearerGait.LEGS];
    private final ModelPart[] feet   = new ModelPart[PallbearerGait.LEGS];

    public PallbearerModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        train = body.getChild("train");
        for (int i = 0; i < SEGMENTS; i++)
        {
            segments[i] = body.getChild("segment" + i);
            leftPall[i] = segments[i].getChild("left_pall");
            rightPall[i] = segments[i].getChild("right_pall");
        }
        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
        {
            thighs[leg] = root.getChild("thigh" + leg);
            shins[leg] = root.getChild("shin" + leg);
            feet[leg] = root.getChild("foot" + leg);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-18, -12, -78, 36, 22, 28)
                .texOffs(0, 50).addBox(-15, -11, 52.5F, 30, 20, 24), PartPose.offset(0, GROUND - (float) STAND_HEIGHT * PIXELS, 0));
        for (int i = 0; i < SEGMENTS; i++)
            segment(body, i);
        // The pall's train, hung from the rump and trailing behind
        body.addOrReplaceChild("train", CubeListBuilder.create()
                .texOffs(150, 160).addBox(-18, 0, 0, 36, 60, 0, ModelBoxes.FRONT), PartPose.offsetAndRotation(0, -12.6F, 77.3F, TRAIN_LIFT, 0, 0));

        float ahead = (float) MASK_AHEAD * PIXELS, drop = (float) MASK_DROP * PIXELS;
        var neck = body.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0, 0, -(float) NECK_ALONG * PIXELS));
        neck.addOrReplaceChild("upper_neck", CubeListBuilder.create()
                .texOffs(108, 54).addBox(-5, -5, -27, 10, 10, 28), PartPose.rotation((float) Math.atan2(drop, ahead) - 0.35F, 0, 0));
        neck.addOrReplaceChild("lower_neck", CubeListBuilder.create()
                .texOffs(108, 54).addBox(-5, -5, -20, 10, 10, 28, new CubeDeformation(-0.7F)), PartPose.offsetAndRotation(0, 12, -23, 1.1F, 0, 0));
        neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 94).addBox(-13, -15, -11, 26, 28, 24)
                .texOffs(184, 54).addBox(-9, -11, -13.5F, 18, 26, 3)
                .texOffs(186, 140).addBox(-13.6F, 8, -7, 0, 34, 20, ModelBoxes.LEFT)
                .texOffs(166, 140).addBox(13.6F, 8, -7, 0, 34, 20, ModelBoxes.RIGHT)
                .texOffs(206, 160).addBox(-12, 9, 13.6F, 24, 40, 0, ModelBoxes.BACK), PartPose.offset(0, drop, -ahead));

        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
            leg(root, leg);
        return LayerDefinition.create(mesh, 256, 256);
    }

    private static void segment(PartDefinition body, int i)
    {
        // Each a hair larger than the one before it, so their sides never share a plane where they run into each other
        var segment = body.addOrReplaceChild("segment" + i, CubeListBuilder.create()
                .texOffs(128, 0).addBox(-10, -9, -18, 20, 18, 36, new CubeDeformation(i * 0.4F, i * 0.4F, 0)), PartPose.offset(0, i == 1 ? -3 : -1, (i - 1) * SEGMENT_SPACING));
        for (int n = 0; n < 3; n++)
        {
            float z = (n - 1) * 11.3F + 1;
            segment.addOrReplaceChild("spine" + n, CubeListBuilder.create()
                    .texOffs(144, 106).addBox(-1, -19, -2, 2, 12, 4), PartPose.offsetAndRotation(0, 0, z, -0.35F, 0, 0));
            segment.addOrReplaceChild("left_rib" + n, CubeListBuilder.create()
                    .texOffs(156, 106).addBox(-1, 0, -1.5F, 2, 20, 3), PartPose.offsetAndRotation(-9.5F, 3, z, 0.15F, 0, 0.3F));
            segment.addOrReplaceChild("right_rib" + n, CubeListBuilder.create()
                    .texOffs(156, 106).addBox(-1, 0, -1.5F, 2, 20, 3), PartPose.offsetAndRotation(9.5F, 3, z, 0.15F, 0, -0.3F));
        }
        // The pall lies over the back and hangs down either side, a different length of it on each segment
        float out = 15 + (i - 1) * 0.6F, top = -10.6F - i * 0.7F;
        segment.addOrReplaceChild("pall", CubeListBuilder.create()
                .texOffs(80, 160).addBox(-out, top, -20, 30, 0, 40, ModelBoxes.TOP), PartPose.ZERO);
        segment.addOrReplaceChild("left_pall", CubeListBuilder.create()
                .texOffs(i * 40, 120).addBox(0, 0, -20, 0, 52, 40, ModelBoxes.LEFT), PartPose.offsetAndRotation(-out, top, 0, 0, 0, CLOTH_FLARE));
        segment.addOrReplaceChild("right_pall", CubeListBuilder.create()
                .texOffs((2 - i) * 40 - 40, 120).addBox(0, 0, -20, 0, 52, 40, ModelBoxes.RIGHT), PartPose.offsetAndRotation(30 - out, top, 0, 0, 0, -CLOTH_FLARE));
    }

    private static void leg(PartDefinition root, int leg)
    {
        boolean front = PallbearerGait.isFront(leg);
        var pose = new Limb().bend(leg, (float) STAND_HEIGHT, (float) (front ? FOOT_ALONG : -FOOT_ALONG), (float) (PallbearerGait.side(leg) * FOOT_ASIDE), 0);
        float shin = (float) SHIN * PIXELS;
        root.addOrReplaceChild("thigh" + leg, CubeListBuilder.create()
                .texOffs(224, 84).addBox(-4, -3, -4, 8, 64, 8), PartPose.offsetAndRotation(pose.hipX, pose.hipY, pose.hipZ, pose.upper, pose.turn, 0));
        root.addOrReplaceChild("shin" + leg, CubeListBuilder.create()
                .texOffs(100, 92).addBox(-5.5F, -5.5F, -5.5F, 11, 11, 11)
                .texOffs(196, 92).addBox(-3.5F, 1, -3.5F, 7, 60, 7)
                .texOffs(176, 92).addBox(-2.5F, shin - 65, -2.5F, 5, 62, 5), PartPose.offsetAndRotation(pose.kneeX, pose.kneeY, pose.kneeZ, pose.lower, pose.turn, 0));
        var foot = root.addOrReplaceChild("foot" + leg, CubeListBuilder.create()
                .texOffs(144, 92).addBox(-4, -7, -4, 8, 6, 8), PartPose.offsetAndRotation(pose.footX, pose.footY, pose.footZ, 0, pose.toes, 0));
        for (int talon = -1; talon <= 1; talon++)
            foot.addOrReplaceChild("talon" + (talon + 1), CubeListBuilder.create()
                    .texOffs(100, 114).addBox(-1.5F, -1.5F, 0, 3, 3, 18, new CubeDeformation(talon * 0.1F)), PartPose.offsetAndRotation(talon * 3, -5, 2, -0.2F, talon * 0.45F, 0));
        foot.addOrReplaceChild("spur", CubeListBuilder.create()
                .texOffs(100, 114).addBox(-1.5F, -1.5F, 0, 3, 3, 18, new CubeDeformation(-0.3F, -0.3F, -3)), PartPose.offsetAndRotation(0, -5, 1, -0.3F, Mth.PI, 0));
    }

    /** One leg's bones as the model takes them: where its hip, knee and foot are, and how each bone lies. */
    private static final class Limb
    {
        private float hipX, hipY, hipZ, kneeX, kneeY, kneeZ, footX, footY, footZ, turn, upper, lower, toes;

        /** @param height how high the hips are, and where the foot is: along the body, to its right and up, all in blocks */
        private Limb bend(int leg, float height, float along, float aside, float up)
        {
            boolean front = PallbearerGait.isFront(leg);
            int side = PallbearerGait.side(leg);
            float hipAlong = (float) (front ? HIP_ALONG : -HIP_ALONG), hipAside = (float) (side * HIP_ASIDE);
            // The model faces -z with its right on -x
            float wayX = -(aside - hipAside), wayZ = -(along - hipAlong);
            float reach = Mth.sqrt(wayX * wayX + wayZ * wayZ);
            if (reach < 1e-3F)
            {
                wayX = -side;
                wayZ = 0;
            }
            else
            {
                wayX /= reach;
                wayZ /= reach;
            }
            var bend = LimbBend.of(reach, height - up, THIGH, SHIN);
            hipX = -hipAside * PIXELS;
            hipY = GROUND - height * PIXELS;
            hipZ = -hipAlong * PIXELS;
            kneeX = hipX + wayX * (float) bend.out() * PIXELS;
            kneeY = hipY - (float) bend.up() * PIXELS;
            kneeZ = hipZ + wayZ * (float) bend.out() * PIXELS;
            footX = hipX + wayX * (float) bend.reach() * PIXELS;
            footY = hipY + (float) bend.drop() * PIXELS;
            footZ = hipZ + wayZ * (float) bend.reach() * PIXELS;
            turn = (float) Mth.atan2(wayX, wayZ);
            upper = (float) bend.upperLean();
            lower = (float) bend.lowerLean();
            toes = (float) Mth.atan2(-side * SPLAY, -1);
            return this;
        }
    }

    private final Limb limb = new Limb();

    @Override
    public void setupAnim(PallbearerRenderState state)
    {
        super.setupAnim(state);
        body.y = GROUND - state.height * PIXELS;
        neck.yRot = Mth.clamp(state.yRot, -NECK_TURN, NECK_TURN) * Mth.DEG_TO_RAD;
        neck.xRot = Mth.sin(state.ageInTicks * SWAY_RATE) * SWAY;
        for (int i = 0; i < SEGMENTS; i++)
        {
            float sway = Mth.sin(state.ageInTicks * SWAY_RATE - i * SWAY_LAG);
            segments[i].yRot = sway * SWAY;
            segments[i].zRot = Mth.sin(state.ageInTicks * SWAY_RATE * 0.7F - i * SWAY_LAG) * SWAY;
            float cloth = Mth.sin(state.ageInTicks * CLOTH_RATE + i * 1.7F) * CLOTH_SWAY;
            leftPall[i].zRot = CLOTH_FLARE + cloth;
            rightPall[i].zRot = -CLOTH_FLARE + cloth;
        }
        train.xRot = TRAIN_LIFT + Mth.sin(state.ageInTicks * CLOTH_RATE) * CLOTH_SWAY;
        for (int leg = 0; leg < PallbearerGait.LEGS; leg++)
        {
            limb.bend(leg, state.height, state.along[leg], state.aside[leg], state.up[leg]);
            set(thighs[leg], limb.hipX, limb.hipY, limb.hipZ, limb.upper, limb.turn);
            set(shins[leg], limb.kneeX, limb.kneeY, limb.kneeZ, limb.lower, limb.turn);
            set(feet[leg], limb.footX, limb.footY, limb.footZ, -HANG * Mth.clamp(state.up[leg] / HANG_AT, 0, 1), limb.toes);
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
