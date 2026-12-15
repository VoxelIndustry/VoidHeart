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
import net.voxelindustry.voidheart.client.render.state.KeepEngineRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A keep's void-fire turret: a voidstone drum with two iron cheeks, and between them, on an iron column, a riveted iron head that tilts with its lay, a furnace maw at its front
 * and amber slits either side, its fins over it. The head shudders as it charges. The texture layout is shared with {@code .claude/tools/keep_engines.lua}.
 */
public class KeepTurretModel extends EntityModel<KeepEngineRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "keep_turret"), "main");

    // The head's pivot over the feet, in model units, matching KeepTurret.PIVOT_HEIGHT
    private static final float PIVOT_Y = 24 - 14.4F;
    private static final float SHUDDER = 0.25F;

    private final ModelPart head;

    public KeepTurretModel(ModelPart root)
    {
        super(root);
        head = root.getChild("head");
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("base", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7, 21, -7, 14, 3, 14)
                .texOffs(56, 0).addBox(-6.5F, 11, -3, 1.5F, 10.5F, 6)
                .texOffs(56, 0).mirror().addBox(5, 11, -3, 1.5F, 10.5F, 6)
                // The column the head turns on, its top inside the head
                .texOffs(88, 0).addBox(-2, 13.5F, -2, 4, 8, 4), PartPose.ZERO);
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-4.9F, -4.5F, -5.5F, 9.8F, 9, 11)
                .texOffs(44, 20).addBox(-3, -3, -9.4F, 6, 6, 4)
                .texOffs(66, 20).addBox(-1, -6.4F, -3, 2, 2, 8), PartPose.offset(0, PIVOT_Y, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(KeepEngineRenderState state)
    {
        super.setupAnim(state);
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        float shudder = state.charge > 0 && state.charge < 1 ? Mth.sin(state.ageInTicks * 2.7F) * SHUDDER * state.charge : 0;
        head.x = shudder;
    }
}
