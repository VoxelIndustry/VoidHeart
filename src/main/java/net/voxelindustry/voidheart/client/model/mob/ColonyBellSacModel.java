package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.render.state.ColonyBellRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One of the Colony's bells, drawn see-through over its nucleus: a skirt open at the rim, a dome over it and a knob where the stem joins it. Its skirt draws
 * in with each beat and lets out again, as a swimming bell does.
 */
public class ColonyBellSacModel extends EntityModel<ColonyBellRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "colony_bell"), "sac");

    /** How far its skirt draws in at the height of a beat, and how much taller it grows doing so. */
    public static final float DRAW_IN = 0.14F;
    private static final float STRETCH = 0.1F;

    private final ModelPart bell;
    private final ModelPart skirt;
    private final ModelPart dome;

    public ColonyBellSacModel(ModelPart root)
    {
        super(root);
        bell = root.getChild("bell");
        skirt = bell.getChild("skirt");
        dome = bell.getChild("dome");
    }

    public static LayerDefinition createSacLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var bell = root.addOrReplaceChild("bell", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        bell.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -6, -7, 14, 6, 14), PartPose.ZERO);
        // Sunk a little into the skirt and each other, so no two faces share a plane
        var dome = bell.addOrReplaceChild("dome", CubeListBuilder.create().texOffs(0, 20).addBox(-5, -4.05F, -5, 10, 4.1F, 10), PartPose.offset(0, -6, 0));
        dome.addOrReplaceChild("knob", CubeListBuilder.create().texOffs(40, 20).addBox(-2, -2, -2, 4, 2.1F, 4), PartPose.offset(0, -3.95F, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(ColonyBellRenderState state)
    {
        super.setupAnim(state);
        bell.xRot = state.leanForward;
        bell.zRot = state.leanSide;
        ColonyBellModel.sink(bell, state.lone);

        float in = 1 - DRAW_IN * state.pulse;
        skirt.xScale = in;
        skirt.zScale = in;
        skirt.yScale = 1 + STRETCH * state.pulse;
        dome.y = -6 * skirt.yScale;
        dome.xScale = 1 - DRAW_IN * 0.5F * state.pulse;
        dome.zScale = dome.xScale;
    }
}
