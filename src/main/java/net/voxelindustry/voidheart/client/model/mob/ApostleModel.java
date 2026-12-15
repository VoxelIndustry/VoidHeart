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
import net.voxelindustry.voidheart.client.render.state.ApostleRenderState;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.ApostleBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Apostle: the Bishop's robe, long arms and crozier under one deep hood holding a crown of five skulls in a ring, each facing out. The crown turns to
 * bring the face that preaches forward, and that one's jaw works and its eyes are lit through the glow layer alone: their plane is clear on the skin.
 */
public class ApostleModel extends EntityModel<ApostleRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "apostle"), "main");

    private static final int   FACES       = ApostleBalance.FACES;
    private static final int   HEM_STRIPS  = 8;
    private static final int   FINGERS     = 4;
    /**
     * How far each skull's middle stands from the crown's axis, and the crown's axis forward of the hood's: neighbours' back corners meet, fused, so
     * each skull stands a gap higher than the last to keep their tops and bottoms out of one plane.
     */
    private static final float CROWN_RADIUS = 4.9F;
    private static final float CROWN_FORWARD = 0.4F;
    private static final float WALK_RATE   = 0.6F;
    private static final float WALK_REACH  = 0.45F;
    private static final float ARM_SWAY    = 0.03F;
    private static final float HEM_SWAY    = 0.09F;
    private static final float FINGER_GRIP = 0.45F;
    private static final float FINGER_REST = 0.1F;
    private static final float JAW_OPEN    = 0.55F;
    /** How far the head turns to look, held within the hood's reach over the shoulders. */
    private static final float HEAD_TURN   = 25 * Mth.DEG_TO_RAD;

    // Its blow: the crozier lifted overhead while it winds up, then brought down with its head forward as it swings
    private static final float OVERHEAD_PITCH  = -2.7F;
    private static final float STRIKE_PITCH    = -1.1F;
    private static final float CROZIER_BACK    = -0.55F;
    private static final float CROZIER_FORWARD = 1.45F;
    private static final float CROZIER_REST    = 0.05F;
    private static final float LEFT_FOLLOW     = 0.6F;
    private static final float STRIKE_SHARE    = 0.35F;

    private final ModelPart head;
    private final ModelPart crown;
    private final ModelPart skirt;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart crozier;
    private final ModelPart rightFoot;
    private final ModelPart leftFoot;
    private final ModelPart[] jaws    = new ModelPart[FACES];
    private final ModelPart[] eyes    = new ModelPart[FACES];
    private final ModelPart[] strips  = new ModelPart[HEM_STRIPS];
    private final ModelPart[] rightFingers = new ModelPart[FINGERS];
    private final ModelPart[] leftFingers  = new ModelPart[FINGERS];

    public ApostleModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        crown = head.getChild("crown");
        skirt = root.getChild("skirt");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        crozier = rightArm.getChild("crozier");
        rightFoot = root.getChild("right_foot");
        leftFoot = root.getChild("left_foot");
        for (int face = 0; face < FACES; face++)
        {
            var skull = crown.getChild("skull_" + face);
            jaws[face] = skull.getChild("jaw");
            eyes[face] = skull.getChild("eyes");
        }
        for (int i = 0; i < HEM_STRIPS; i++)
            strips[i] = skirt.getChild("strip_" + i);
        for (int i = 0; i < FINGERS; i++)
        {
            rightFingers[i] = rightArm.getChild("finger_" + i);
            leftFingers[i] = leftArm.getChild("finger_" + i);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // A hood wide and deep enough for the whole crown, open at the front, peaked over it and falling behind the shoulders
        var head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 106).addBox(-9, -11, -9, 18, 1, 16)
                        .texOffs(68, 106).addBox(-6, -13, -7, 12, 2, 12)
                        .texOffs(64, 56).addBox(-9, -10, -9, 1, 10, 16, ModelBoxes.PROUD)
                        .texOffs(64, 56).mirror().addBox(8, -10, -9, 1, 10, 16, ModelBoxes.PROUD).mirror(false)
                        .texOffs(44, 0).addBox(-9, -10, 7, 18, 10, 1)
                        .texOffs(82, 0).addBox(-7, -1, 8, 14, 10, 1),
                PartPose.offset(0, -10, 0));

        var crown = head.addOrReplaceChild("crown", CubeListBuilder.create(), PartPose.offset(0, -4, -CROWN_FORWARD));
        for (int face = 0; face < FACES; face++)
        {
            float angle = face * Mth.TWO_PI / FACES;
            // Each skull faces out from the crown's axis, its jaw hinged at the back of its mouth and its eyes a plane just before its face
            var skull = crown.addOrReplaceChild("skull_" + face, CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -5, -2, 5, 5, 4),
                    PartPose.offsetAndRotation(Mth.sin(angle) * CROWN_RADIUS, -face * ModelBoxes.GAP, -Mth.cos(angle) * CROWN_RADIUS, 0, -angle, 0));
            skull.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(20, 0).addBox(-2, 0, -4, 4, 2, 4), PartPose.offset(0, 0, 2));
            skull.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(36, 0).addBox(-1.5F, -4, -2.1F, 3, 2, 0, ModelBoxes.FRONT), PartPose.ZERO);
        }

        root.addOrReplaceChild("robe", CubeListBuilder.create()
                        .texOffs(0, 14).addBox(-7, -10, -4, 14, 4, 8)
                        .texOffs(44, 20).addBox(-5.5F, -6, -3.5F, 11, 13, 7),
                PartPose.ZERO);

        var skirt = root.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 26).addBox(-6.5F, 0, -4.5F, 13, 16, 9), PartPose.offset(0, 6, 0));
        for (int i = 0; i < HEM_STRIPS; i++)
        {
            boolean front = i < HEM_STRIPS / 2;
            float x = -4.5F + (i % (HEM_STRIPS / 2)) * 3;
            float out = 4.6F + (i % 2) * ModelBoxes.GAP;
            skirt.addOrReplaceChild("strip_" + i, CubeListBuilder.create().texOffs(80, 20).addBox(-2, 0, 0, 4, 6, 0, front ? ModelBoxes.FRONT : ModelBoxes.BACK),
                    PartPose.offset(x, 12, front ? -out : out));
        }

        var rightArm = addArm(root, "right_arm", -8, false);
        addArm(root, "left_arm", 8, true);
        rightArm.addOrReplaceChild("crozier", CubeListBuilder.create()
                        .texOffs(0, 70).addBox(-1, -22, -1, 2, 33, 2, ModelBoxes.proud(-1, 0, -1))
                        .texOffs(8, 70).addBox(-1.5F, -23, -1.5F, 3, 2, 3)
                        .texOffs(20, 70).addBox(-1, -27, -1, 2, 4, 2)
                        .texOffs(28, 70).addBox(-5, -28, -1, 5, 2, 2, ModelBoxes.proud(0, 0, 1))
                        .texOffs(42, 70).addBox(-6, -27, -1, 2, 4, 2)
                        .texOffs(50, 70).addBox(-4, -26, -1.5F, 3, 3, 3),
                PartPose.offset(0, 21, 0));

        root.addOrReplaceChild("right_foot", CubeListBuilder.create().texOffs(44, 40).addBox(-1.5F, -2, -4, 3, 2, 5), PartPose.offset(-3, 24, 0));
        root.addOrReplaceChild("left_foot", CubeListBuilder.create().texOffs(44, 40).mirror().addBox(-1.5F, -2, -4, 3, 2, 5), PartPose.offset(3, 24, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static PartDefinition addArm(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(88, 20).addBox(-2.5F, -2, -2.5F, 5, 12, 5)
                .texOffs(108, 20).addBox(-1, 10, -1, 2, 10, 2)
                .texOffs(116, 20).addBox(-1.5F, 20, -1.5F, 3, 2, 3)
                .texOffs(64, 40).addBox(-3.5F, -3, -3.5F, 7, 4, 7);
        var arm = root.addOrReplaceChild(name, builder, PartPose.offset(x, -8, 0));
        float[][] spots = { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } };
        for (int i = 0; i < FINGERS; i++)
        {
            arm.addOrReplaceChild("finger_" + i, CubeListBuilder.create().texOffs(116, 25).addBox(-0.5F, 0, -0.5F, 1, 3, 1, ModelBoxes.proud(-1, 0, -1)),
                    PartPose.offset(spots[i][0], 21.5F, spots[i][1]));
        }
        return arm;
    }

    @Override
    public void setupAnim(ApostleRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;

        head.yRot = Mth.clamp(state.yRot * Mth.DEG_TO_RAD, -HEAD_TURN, HEAD_TURN);
        head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5F;
        crown.yRot = state.crownTurn * Mth.DEG_TO_RAD;
        for (int face = 0; face < FACES; face++)
        {
            boolean speaking = face == state.face;
            jaws[face].xRot = speaking ? state.jaw * JAW_OPEN : 0;
            eyes[face].visible = speaking;
        }

        float speed = state.walkAnimationSpeed;
        float stride = Mth.cos(state.walkAnimationPos * WALK_RATE) * speed;
        rightFoot.z = stride * 3;
        leftFoot.z = -stride * 3;
        rightFoot.y += Math.max(0, -stride) * -1;
        leftFoot.y += Math.max(0, stride) * -1;

        float sway = Mth.sin(age * 0.05F) * ARM_SWAY;
        float walkSwing = -stride * WALK_REACH * 0.4F;
        float restArm = walkSwing;
        float restCrozier = CROZIER_REST + walkSwing;
        float arm;
        float staff;
        if (state.attack > 0)
        {
            // Brought down from overhead, then eased back
            if (state.attack < STRIKE_SHARE)
            {
                float share = state.attack / STRIKE_SHARE;
                arm = Mth.lerp(share, OVERHEAD_PITCH, STRIKE_PITCH);
                staff = Mth.lerp(share, CROZIER_BACK, CROZIER_FORWARD);
            }
            else
            {
                float share = (state.attack - STRIKE_SHARE) / (1 - STRIKE_SHARE);
                arm = Mth.lerp(share, STRIKE_PITCH, restArm);
                staff = Mth.lerp(share, CROZIER_FORWARD, restCrozier);
            }
        }
        else
        {
            arm = Mth.lerp(state.windUp, restArm, OVERHEAD_PITCH);
            staff = Mth.lerp(state.windUp, restCrozier, CROZIER_BACK);
        }
        rightArm.xRot = arm;
        crozier.xRot = staff - arm;
        rightArm.zRot = 0.05F;
        float leftWalk = stride * WALK_REACH + sway;
        leftArm.xRot = state.attack > 0 || state.windUp > 0 ? Mth.lerp(LEFT_FOLLOW, leftWalk, arm) : leftWalk;
        leftArm.zRot = -0.05F;
        setFingers(rightFingers, FINGER_GRIP);
        setFingers(leftFingers, FINGER_REST);

        for (int i = 0; i < HEM_STRIPS; i++)
        {
            float wave = Mth.sin(age * 0.07F + i * 1.1F) * HEM_SWAY;
            strips[i].xRot = wave + speed * (i < HEM_STRIPS / 2 ? -0.2F : 0.2F);
        }
    }

    private static void setFingers(ModelPart[] fingers, float spread)
    {
        fingers[0].xRot = spread;
        fingers[0].zRot = spread;
        fingers[1].xRot = spread;
        fingers[1].zRot = -spread;
        fingers[2].xRot = -spread;
        fingers[2].zRot = spread;
        fingers[3].xRot = -spread;
        fingers[3].zRot = -spread;
    }
}
