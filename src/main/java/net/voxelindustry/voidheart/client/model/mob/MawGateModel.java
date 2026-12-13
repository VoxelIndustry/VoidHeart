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
import net.voxelindustry.voidheart.client.render.mob.MawGateRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The way through a dead worm: eight puckered lips round a dark gullet glinting with bile, drawn twice over its pixels, its middle at its origin,
 * facing out along -Z. The lips draw in and part again slowly, as if it still swallowed.
 */
public class MawGateModel extends EntityModel<MawGateRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "maw_gate"), "main");

    public static final float SCALE = 2;
    private static final int   LIPS  = 8;
    private static final float PUCKER = 0.12F;

    private final ModelPart[] lips = new ModelPart[LIPS];

    public MawGateModel(ModelPart root)
    {
        super(root);
        var ring = root.getChild("ring");
        for (int i = 0; i < LIPS; i++)
            lips[i] = ring.getChild("lip_" + i);
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var ring = root.addOrReplaceChild("ring", CubeListBuilder.create().texOffs(0, 96).addBox(-8, -8, -0.5F, 16, 16, 1), PartPose.ZERO);
        for (int i = 0; i < LIPS; i++)
        {
            // Each a hair further out than the last, so no two lips' faces meet in one plane
            float out = i * 0.01F;
            ring.addOrReplaceChild("lip_" + i, CubeListBuilder.create().texOffs(0, 84).addBox(-4, -12 - out, -2 - out, 8, 5, 4),
                    PartPose.rotation(0, 0, i * Mth.TWO_PI / LIPS));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(MawGateRender.State state)
    {
        super.setupAnim(state);
        for (int i = 0; i < LIPS; i++)
        {
            float pucker = PUCKER * Mth.sin(state.ageInTicks * 0.08F + i * 0.5F);
            lips[i].xRot = pucker;
        }
    }
}
