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
import net.voxelindustry.voidheart.client.render.state.ColonyBellRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The solid heart of one of the Colony's bells: a glowing nucleus hung inside the bell, and four short frills under its rim where its threads start. The
 * bell itself is {@link ColonyBellSacModel}, drawn see-through over this.
 */
public class ColonyBellModel extends EntityModel<ColonyBellRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "colony_bell"), "main");

    /** How much its nucleus swells with each beat. */
    private static final float NUCLEUS_BEAT = 0.18F;
    /** How far its frills sway out as the bell draws in. */
    private static final float FRILL_SWAY = 0.35F;

    private final ModelPart bell;
    private final ModelPart nucleus;
    private final ModelPart[] frills = new ModelPart[4];

    public ColonyBellModel(ModelPart root)
    {
        super(root);
        bell = root.getChild("bell");
        nucleus = bell.getChild("nucleus");
        for (int i = 0; i < frills.length; i++)
            frills[i] = bell.getChild("frill_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Hinged at its rim, at the entity's feet, so it leans from where its threads hang
        var bell = root.addOrReplaceChild("bell", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        bell.addOrReplaceChild("nucleus", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -2, -2, 4, 4, 4), PartPose.offset(0, -6, 0));
        for (int i = 0; i < 4; i++)
        {
            float x = i % 2 == 0 ? -4.5F : 4.5F;
            float z = i < 2 ? -4.5F : 4.5F;
            bell.addOrReplaceChild("frill_" + i, CubeListBuilder.create().texOffs(0, 8 + i * 4).addBox(-0.5F, 0, -0.5F, 1, 3, 1), PartPose.offset(x, -0.5F, z));
        }
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(ColonyBellRenderState state)
    {
        super.setupAnim(state);
        bell.xRot = state.leanForward;
        bell.zRot = state.leanSide;
        sink(bell, state.lone);

        float beat = 1 + NUCLEUS_BEAT * state.pulse;
        nucleus.xScale = beat;
        nucleus.yScale = beat;
        nucleus.zScale = beat;
        for (int i = 0; i < frills.length; i++)
        {
            float sway = FRILL_SWAY * state.pulse + 0.1F * Mth.sin(state.ageInTicks * 0.15F + i * 1.7F + state.phase);
            frills[i].xRot = (i < 2 ? -1 : 1) * sway;
            frills[i].zRot = (i % 2 == 0 ? 1 : -1) * sway;
        }
    }

    /** Alone, a bell tips over and sinks a little as it dies. */
    static void sink(ModelPart bell, float lone)
    {
        bell.xRot += lone * 0.9F;
        bell.y += lone * 4;
    }
}
