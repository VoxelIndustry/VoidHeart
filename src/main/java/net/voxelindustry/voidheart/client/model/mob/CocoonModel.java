package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A cocoon's core: the shoggoth taking shape inside, a few lumps of black protoplasm that turn and shift against each other, growing to fill the sac as
 * the cocoon ripens. Its sac is {@link CocoonSacModel}, drawn see-through over it; both heave together by {@link #heave}.
 */
public class CocoonModel extends EntityModel<CocoonRenderState>
{
    public static final ModelLayerLocation CORE = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "breach_cocoon"), "core");

    // Heaving: radians a tick young and ripe, and how far it swells either way
    private static final float HEAVE_SLOW  = 0.08F;
    private static final float HEAVE_FAST  = 0.32F;
    private static final float HEAVE       = 0.035F;
    private static final float SHUDDER     = 0.09F;
    private static final float BURST_SWELL = 0.3F;
    // The core: how big it is young against ripe, how fast it turns, how far its lumps shift
    private static final float CORE_YOUNG  = 0.45F;
    private static final float CORE_TURN   = 0.012F;
    private static final float CORE_SHIFT  = 0.9F;

    private final ModelPart body;
    private final ModelPart turn;
    private final ModelPart side;
    private final ModelPart top;

    public CocoonModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        turn = body.getChild("turn");
        side = body.getChild("side");
        top = body.getChild("top");
    }

    public static LayerDefinition createCoreLayer()
    {
        var mesh = new MeshDefinition();
        var body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        body.addOrReplaceChild("turn", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -12, -4, 8, 9, 8), PartPose.ZERO);
        body.addOrReplaceChild("side", CubeListBuilder.create().texOffs(32, 0).addBox(-3, -8.5F, -3, 6, 5, 6), PartPose.offset(1.5F, 0, 0.5F));
        body.addOrReplaceChild("top", CubeListBuilder.create().texOffs(32, 11).addBox(-2, -13.5F, -2, 4, 3, 4), PartPose.offset(-1, 0, 1));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /**
     * The heave both layers share: swelling in and out, faster as it ripens, shuddering with the noise it heard, swelling and shaking as it bursts.
     */
    static void heave(ModelPart body, CocoonRenderState state)
    {
        float age = state.ageInTicks;
        float speed = HEAVE_SLOW + (HEAVE_FAST - HEAVE_SLOW) * state.growth;
        float heave = (float) Math.sin(age * speed) * HEAVE * (1 + state.growth);
        float swell = 1 + heave + BURST_SWELL * state.breaking;
        body.xScale = swell;
        body.zScale = swell;
        body.yScale = 1 + heave * 0.6F + BURST_SWELL * 0.5F * state.breaking;
        float shudder = SHUDDER * (state.unrest * state.unrest + state.breaking * 2);
        body.zRot = (float) Math.sin(age * 2.3F) * shudder;
        body.xRot = (float) Math.cos(age * 1.9F) * shudder;
    }

    @Override
    public void setupAnim(CocoonRenderState state)
    {
        super.setupAnim(state);
        heave(body, state);
        float age = state.ageInTicks;
        float core = CORE_YOUNG + (1 - CORE_YOUNG) * state.growth;
        float speed = HEAVE_SLOW + (HEAVE_FAST - HEAVE_SLOW) * state.growth;
        // Its middle bulges out of step with the heave as it turns
        float bulge = (float) Math.sin(age * speed + 1.7F) * 0.08F;
        turn.xScale = core * (1 + bulge);
        turn.zScale = core * (1 - bulge);
        turn.yScale = core;
        turn.yRot = age * CORE_TURN * (1 + state.growth * 3);
        side.xScale = side.yScale = side.zScale = core;
        side.x = 1.5F * core + (float) Math.sin(age * 0.07F) * CORE_SHIFT;
        side.z = 0.5F * core + (float) Math.cos(age * 0.05F) * CORE_SHIFT;
        side.yRot = -age * CORE_TURN * 2;
        top.xScale = top.yScale = top.zScale = core;
        top.x = -core + (float) Math.cos(age * 0.06F) * CORE_SHIFT;
        top.y = (float) Math.sin(age * 0.09F) * CORE_SHIFT * 0.6F;
    }
}
