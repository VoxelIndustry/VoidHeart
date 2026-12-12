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
import net.voxelindustry.voidheart.client.render.state.LampreyRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A long eel of flesh: a blunt head whose front is a round sucking mouth ringed in teeth, a body of four segments tapering to a finned tail, and a sac
 * hanging along its belly that swells with what it takes. The body sways in a wave running back from the head, harder as it swims, the mouth pulses as
 * it feeds, and stranded it lies on its side and thrashes. In its burst the sac balloons and it shakes.
 */
public class LampreyModel extends EntityModel<LampreyRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "lamprey"), "main");

    // The wave: how far each segment sways at rest and swimming, how fast, and how far behind the one before
    private static final float SWAY_REST  = 0.12F;
    private static final float SWAY_SWIM  = 0.32F;
    private static final float WAVE_SPEED = 0.3F;
    private static final float WAVE_LAG   = 0.9F;
    private static final float SAC_FULL   = 0.7F;
    private static final float SAC_BURST  = 0.6F;
    private static final float SHAKE      = 0.6F;

    private final ModelPart head;
    private final ModelPart mouth;
    private final ModelPart[] segments = new ModelPart[4];
    private final ModelPart sac;

    public LampreyModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
        mouth = head.getChild("mouth");
        segments[0] = head.getChild("body_0");
        segments[1] = segments[0].getChild("body_1");
        segments[2] = segments[1].getChild("body_2");
        segments[3] = segments[2].getChild("tail");
        sac = segments[0].getChild("sac");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -2.5F, -4, 5, 5, 4),
                PartPose.offset(0, 21.5F, -9));
        // The sucking mouth, a disc a little wider than the head, its teeth drawn in rings on its face
        head.addOrReplaceChild("mouth", CubeListBuilder.create().texOffs(20, 0).addBox(-3, -3, -1, 6, 6, 1), PartPose.offset(0, 0, -4));
        var body0 = head.addOrReplaceChild("body_0", CubeListBuilder.create().texOffs(0, 10).addBox(-2, -2, 0, 4, 4, 6), PartPose.ZERO);
        body0.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(36, 0).addBox(-2, 0, -2.5F, 4, 3, 5), PartPose.offset(0, 1.6F, 3));
        var body1 = body0.addOrReplaceChild("body_1", CubeListBuilder.create().texOffs(20, 10).addBox(-1.8F, -1.8F, 0, 3.6F, 3.6F, 6),
                PartPose.offset(0, 0.1F, 6));
        var body2 = body1.addOrReplaceChild("body_2", CubeListBuilder.create().texOffs(40, 10).addBox(-1.5F, -1.5F, 0, 3, 3, 5), PartPose.offset(0, 0.1F, 6));
        var tail = body2.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 22).addBox(-1, -1, 0, 2, 2, 5), PartPose.offset(0, 0.1F, 5));
        // The fin along the tail, thinner than the tail and set inside it so no faces share a plane
        tail.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(14, 22).addBox(-0.4F, -2.6F, 0.5F, 0.8F, 5.2F, 5), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(LampreyRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float swim = Math.min(1, state.walkAnimationSpeed * 3);
        float sway = state.isInWater ? Mth.lerp(swim, SWAY_REST, SWAY_SWIM) : SWAY_SWIM * 1.6F;
        float speed = state.isInWater ? WAVE_SPEED * (1 + swim) : WAVE_SPEED * 3;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        head.yRot = Mth.sin(age * speed) * sway * 0.3F;
        for (int i = 0; i < segments.length; i++)
            segments[i].yRot = Mth.sin(age * speed - (i + 1) * WAVE_LAG) * sway * (0.6F + i * 0.25F);
        // Stranded, it lies on its side
        head.zRot = state.isInWater ? 0 : Mth.HALF_PI;
        if (!state.isInWater)
            head.y += 2.2F;

        float suck = state.latched ? 0.5F + 0.5F * Mth.sin(age * 0.8F) : state.chewing ? 0.5F + 0.5F * Mth.sin(age * 1.1F) : 0;
        float mouthScale = 1 + suck * 0.18F;
        mouth.xScale = mouthScale;
        mouth.yScale = mouthScale;
        mouth.z -= suck * 0.4F;

        float swell = 1 + state.fullness * SAC_FULL + Mth.sin(age * 0.12F) * 0.04F + state.burst * state.burst * SAC_BURST;
        sac.xScale = swell;
        sac.yScale = swell;
        sac.zScale = 1 + (swell - 1) * 0.6F;

        if (state.burst > 0)
        {
            float shake = SHAKE * state.burst;
            head.x += Mth.sin(age * 3.7F) * shake;
            head.y += Mth.cos(age * 4.3F) * shake;
        }
    }
}
