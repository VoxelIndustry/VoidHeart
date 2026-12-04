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
import net.voxelindustry.voidheart.client.render.state.GorgerRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A low, wide tick that is mostly mouth: its front two jaw plates meeting in an upright slit lined with crooked teeth, a sac of skin on its back that
 * swells with what it eats, and six stubby legs. The jaws work as it chews, gape as it bites, and in its burst they fly open as the sac balloons and it
 * shakes.
 */
public class GorgerModel extends EntityModel<GorgerRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "gorger"), "main");

    private static final float[] LEG_Z = { -2.6F, 0.6F, 3.6F };
    private static final float LEG_LIFT = 0.25F;
    private static final float LEG_SWING = 0.55F;
    private static final float LEG_STEP = 0.35F;
    private static final float LEG_SPLAY = 0.3F;

    private static final float JAW_REST = 0.06F;
    private static final float JAW_BREATH = 0.04F;
    private static final float JAW_CHEW = 0.45F;
    private static final float JAW_BITE = 0.7F;
    private static final float JAW_BURST = 0.95F;

    // The sac: how much bigger it grows full, how it heaves, and how far it balloons in the burst
    private static final float SAC_FULL = 0.55F;
    private static final float SAC_HEAVE = 0.04F;
    private static final float SAC_BURST = 0.5F;
    private static final float SHAKE = 0.6F;

    private final ModelPart body;
    private final ModelPart rightJaw;
    private final ModelPart leftJaw;
    private final ModelPart sac;
    private final ModelPart[] rightLegs = new ModelPart[3];
    private final ModelPart[] leftLegs = new ModelPart[3];

    public GorgerModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        rightJaw = body.getChild("right_jaw");
        leftJaw = body.getChild("left_jaw");
        sac = body.getChild("sac");
        for (int i = 0; i < 3; i++)
        {
            rightLegs[i] = root.getChild("right_leg_" + i);
            leftLegs[i] = root.getChild("left_leg_" + i);
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5, -3, -4, 10, 4, 8)
                        // The throat behind the jaws, only seen through the slit between them
                        .texOffs(18, 14).addBox(-2, -3.6F, -4.8F, 4, 4.4F, 0.6F),
                PartPose.offset(0, 21, 0));

        // Each jaw is hinged at its outer back corner and stops short of the middle, leaving an upright slit; its teeth cross the slit between the other's
        var right = body.addOrReplaceChild("right_jaw", CubeListBuilder.create()
                        .texOffs(0, 14).addBox(0, -5, -3.5F, 4.7F, 5.5F, 3.5F),
                PartPose.offset(-5, 0, -3.6F));
        var left = body.addOrReplaceChild("left_jaw", CubeListBuilder.create()
                        .texOffs(0, 14).mirror().addBox(-4.7F, -5, -3.5F, 4.7F, 5.5F, 3.5F),
                PartPose.offset(5, 0, -3.6F));
        float[] rightTeeth = { -4.4F, -2.6F, -0.8F };
        float[] leftTeeth = { -3.5F, -1.7F };
        for (int i = 0; i < rightTeeth.length; i++)
            right.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(32, 14).addBox(4.4F, rightTeeth[i], -3.1F, 1.0F, 1.2F, 0.9F),
                    PartPose.ZERO);
        for (int i = 0; i < leftTeeth.length; i++)
            left.addOrReplaceChild("tooth_" + i, CubeListBuilder.create().texOffs(32, 14).mirror().addBox(-5.4F, leftTeeth[i], -2.9F, 1.0F, 1.2F, 0.9F),
                    PartPose.ZERO);

        body.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 24).addBox(-4.5F, -6.5F, -2.5F, 9, 7, 7.5F),
                PartPose.offset(0, -1.5F, 4));

        for (int i = 0; i < 3; i++)
        {
            addLeg(root, "right_leg_" + i, -4.2F, LEG_Z[i], -1);
            addLeg(root, "left_leg_" + i, 4.2F, LEG_Z[i], 1);
        }
        return LayerDefinition.create(mesh, 64, 48);
    }

    private static void addLeg(PartDefinition root, String name, float x, float z, int side)
    {
        var upper = CubeListBuilder.create().texOffs(38, 0);
        var lower = CubeListBuilder.create().texOffs(38, 4);
        if (side > 0)
        {
            upper.mirror();
            lower.mirror();
        }
        var leg = root.addOrReplaceChild(name, upper.addBox(side > 0 ? 0 : -3, -0.5F, -0.5F, 3, 1, 1), PartPose.offset(x, 21.1F, z));
        // A hair thinner than the upper leg it hangs from, and starting inside it, so none of their faces share a plane
        leg.addOrReplaceChild("lower", lower.addBox(-0.4F, -0.3F, -0.4F, 0.8F, 3.2F, 0.8F), PartPose.offset(side * 2.5F, 0, 0));
    }

    @Override
    public void setupAnim(GorgerRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;

        float jaw = JAW_REST + Mth.sin(age * 0.09F) * JAW_BREATH;
        if (state.chewing)
            jaw += (0.5F + 0.5F * Mth.sin(age * 0.9F)) * JAW_CHEW;
        jaw += Mth.sin(state.attackTime * Mth.PI) * JAW_BITE;
        if (state.burst > 0)
            jaw = Mth.lerp(Math.min(1, state.burst * 1.5F), jaw, JAW_BURST + Mth.sin(age * 2.1F) * 0.1F);
        rightJaw.yRot = -jaw;
        leftJaw.yRot = jaw;

        float swell = 1 + state.fullness * SAC_FULL + Mth.sin(age * 0.12F) * SAC_HEAVE + state.burst * state.burst * SAC_BURST;
        sac.xScale = swell;
        sac.yScale = swell;
        sac.zScale = swell;

        if (state.burst > 0)
        {
            float shake = SHAKE * state.burst;
            body.x += Mth.sin(age * 3.7F) * shake;
            body.z += Mth.cos(age * 4.3F) * shake;
        }

        float walk = state.walkAnimationPos;
        float speed = Math.min(1, state.walkAnimationSpeed * 2);
        for (int i = 0; i < 3; i++)
        {
            setLeg(rightLegs[i], -1, i, walk, speed, age);
            setLeg(leftLegs[i], 1, i, walk, speed, age);
        }
    }

    /**
     * Legs move in two tripods, the front and back of one side with the middle of the other.
     */
    private static void setLeg(ModelPart leg, int side, int index, float walk, float speed, float age)
    {
        float phase = (index % 2 == 0 ? 0 : Mth.PI) + (side > 0 ? Mth.PI : 0);
        float stride = Mth.sin(walk * 1.4F + phase);
        leg.yRot = (index - 1) * LEG_SPLAY * -side + stride * LEG_SWING * speed;
        float lift = Math.max(0, Mth.cos(walk * 1.4F + phase)) * LEG_STEP * speed;
        leg.zRot = -side * (LEG_LIFT + lift + Mth.sin(age * 0.2F + index) * 0.03F);
        leg.getChild("lower").zRot = -leg.zRot;
    }
}
