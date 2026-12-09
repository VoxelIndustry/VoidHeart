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
import net.voxelindustry.voidheart.client.render.state.CrierRenderState;
import net.voxelindustry.voidheart.common.world.daedalus.CrierCry;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hunched automaton on short thick legs, long arms hanging to its knees and ending in claws. Its head is a great brass bell-mouth on a short neck, held
 * level however far it stoops, and a pair of bellows rides its back. Through its tell the bellows draw in and it rears back; as it cries they slam shut and
 * it throws its bell forward.
 */
public class CrierModel extends EntityModel<CrierRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "crier"), "main");

    /** How far its body stoops forward at rest. */
    public static final float HUNCH = 0.5F;

    private static final float WALK_RATE     = 0.55F;
    private static final float LEG_SWING     = 0.6F;
    private static final float ARM_SWING     = 0.3F;
    private static final float BREATH_RATE   = 0.06F;
    private static final float BREATH        = 0.03F;
    /** The bellows' depth at rest, drawn in, and shut by the cry. */
    private static final float BELLOWS_REST  = 1;
    private static final float BELLOWS_DRAWN = 1.9F;
    private static final float BELLOWS_SHUT  = 0.35F;
    /** How far it rears back drawing breath, and stoops into its cry. */
    private static final float REAR          = -0.25F;
    private static final float THROW         = 0.25F;
    /** How far its arms spread as it rears. */
    private static final float SPREAD        = 0.35F;
    /** Its arms reach forward this far as it swipes. */
    private static final float SWIPE_PITCH   = -1.6F;
    private static final float SLAM_TICKS    = 2;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart bellows;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CrierModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        bellows = body.getChild("bellows");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // From the hip, stooped: the torso, a pelvis sunk into its foot
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -13, -3.5F, 10, 13, 7)
                        .texOffs(36, 0).addBox(-4, -1, -3, 8, 4, 6),
                PartPose.offsetAndRotation(0, 12, 0, HUNCH, 0, 0));
        // Sunk half a pixel into the torso's back, so its face there lies inside the torso
        body.addOrReplaceChild("bellows", CubeListBuilder.create().texOffs(64, 0).addBox(-3.5F, -11, 0, 7, 9, 3), PartPose.offset(0, 0, 3));

        // The bell is held level: its throat on a neck sunk into the torso's top, its flare, then a rim of four bars round the mouth, which opens on the
        // flare's dark front
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(108, 0).addBox(-2, -2, -3, 4, 3, 4)
                        .texOffs(88, 0).addBox(-2.5F, -6.5F, -5, 5, 5, 5)
                        .texOffs(0, 22).addBox(-4, -8, -8, 8, 8, 3)
                        .texOffs(24, 22).addBox(-5.5F, -9.5F, -10, 11, 2, 2)
                        .texOffs(24, 22).addBox(-5.5F, -0.5F, -10, 11, 2, 2)
                        .texOffs(52, 22).addBox(-5.5F, -7.5F, -10, 2, 7, 2)
                        .texOffs(52, 22).addBox(3.5F, -7.5F, -10, 2, 7, 2),
                PartPose.offsetAndRotation(0, -13, -1, -HUNCH, 0, 0));

        addArm(body, "right_arm", -6.7F, false);
        addArm(body, "left_arm", 6.7F, true);
        addLeg(root, "right_leg", -2.8F, false);
        addLeg(root, "left_leg", 2.8F, true);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /**
     * A long arm under a brass pauldron, hanging straight down from its stooped shoulder: the arm's top sinks into the pauldron, which sinks into the
     * torso's side below its top; the hand sinks over the arm's foot and two claws into the hand.
     */
    private static PartDefinition addArm(PartDefinition body, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 36).addBox(-1.5F, -1, -1.5F, 3, 14, 3)
                .texOffs(64, 22).addBox(-2.5F, -1.5F, -2.5F, 5, 4, 5)
                .texOffs(14, 36).addBox(-2, 12, -2, 4, 3, 4)
                .texOffs(32, 36).addBox(-1.75F, 14.5F, -1.5F, 1, 4, 1)
                .texOffs(32, 36).addBox(0.75F, 14.5F, -1.5F, 1, 4, 1);
        return body.addOrReplaceChild(name, builder, PartPose.offsetAndRotation(x, -11, 0, -HUNCH, 0, 0));
    }

    /** A short thick leg, its foot reaching forward under it and stopping short of its heel, its top over the leg's sole. */
    private static void addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 56).addBox(-2, 0, -2, 4, 10, 4)
                .texOffs(18, 56).addBox(-2.5F, 9, -4.5F, 5, 2, 6);
        root.addOrReplaceChild(name, builder, PartPose.offset(x, 13, 0.5F));
    }

    @Override
    public void setupAnim(CrierRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = state.walkAnimationPos * WALK_RATE;
        float swing = Mth.sin(stride) * speed;
        rightLeg.xRot = swing * LEG_SWING;
        leftLeg.xRot = -swing * LEG_SWING;

        float lean = Mth.sin(state.ageInTicks * BREATH_RATE) * BREATH;
        float depth = BELLOWS_REST + Mth.sin(state.ageInTicks * BREATH_RATE) * 0.1F;
        float rightPitch = -swing * ARM_SWING;
        float leftPitch = swing * ARM_SWING;
        float spread = 0;

        if (state.attackTime > 0)
        {
            float swipe = Mth.sin(state.attackTime * Mth.PI);
            rightPitch = Mth.lerp(swipe, rightPitch, SWIPE_PITCH);
            leftPitch = Mth.lerp(swipe * 0.5F, leftPitch, SWIPE_PITCH);
        }

        if (state.cry > 0)
        {
            float tell = CrierCry.TELL_TICKS;
            float cry = state.cry;
            if (cry <= tell)
            {
                float drawn = Mth.clamp(cry / tell, 0, 1);
                float eased = drawn * drawn * (3 - 2 * drawn);
                depth = Mth.lerp(eased, depth, BELLOWS_DRAWN);
                lean = Mth.lerp(eased, lean, REAR);
                spread = eased * SPREAD;
            }
            else
            {
                float end = tell + CrierCry.RECOVER_TICKS;
                float slam = Mth.clamp((cry - tell) / SLAM_TICKS, 0, 1);
                float release = Mth.clamp((end - cry) / CrierCry.RECOVER_TICKS, 0, 1);
                depth = Mth.lerp(release, depth, Mth.lerp(slam, BELLOWS_DRAWN, BELLOWS_SHUT));
                lean = Mth.lerp(release, lean, Mth.lerp(slam, REAR, THROW));
                spread = release * (1 - slam) * SPREAD;
            }
        }

        body.xRot = HUNCH + lean;
        bellows.zScale = depth;
        // The bell is held level, turning with its look
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD - HUNCH - lean;
        rightArm.xRot = -HUNCH - lean + rightPitch;
        leftArm.xRot = -HUNCH - lean + leftPitch;
        rightArm.zRot = spread;
        leftArm.zRot = -spread;
    }
}
