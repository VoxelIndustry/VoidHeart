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
import net.voxelindustry.voidheart.client.render.state.CapSproutRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A sprout of the Cap Mother's: a short stem under a small cap like hers. It grows from a speck as it ripens, then swells and throbs faster until it
 * bursts.
 */
public class CapSproutModel extends EntityModel<CapSproutRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "cap_sprout"), "main");

    /** How small it starts, as a share of its ripe size. */
    private static final float SPECK = 0.15F;
    /** How much its cap swells ripe, and how its throb quickens toward the burst. */
    private static final float SWELL = 0.35F;
    private static final float THROB = 0.08F;
    private static final float THROB_RATE_RIPE = 0.5F;
    private static final float THROB_RATE_BURST = 1.6F;

    private final ModelPart sprout;
    private final ModelPart cap;

    public CapSproutModel(ModelPart root)
    {
        super(root);
        sprout = root.getChild("sprout");
        cap = sprout.getChild("cap");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var sprout = root.addOrReplaceChild("sprout", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -5, -1, 2, 5, 2), PartPose.offset(0, 24, 0));
        // Sunk onto the stem's top, so they share no face
        sprout.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 8).addBox(-3, -2.5F, -3, 6, 3, 6), PartPose.offset(0, -5, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(CapSproutRenderState state)
    {
        super.setupAnim(state);
        float grown = Mth.lerp(state.growth, SPECK, 1);
        sprout.xScale = grown;
        sprout.yScale = grown;
        sprout.zScale = grown;
        sprout.xRot = state.lean * 0.12F;
        sprout.zRot = state.lean * 0.08F;

        float rate = Mth.lerp(state.swell, THROB_RATE_RIPE, THROB_RATE_BURST);
        float throb = state.swell > 0 ? Mth.sin(state.ageInTicks * rate) * THROB * (0.5F + state.swell) : 0;
        float capScale = 1 + SWELL * state.swell + throb;
        cap.xScale = capScale;
        cap.zScale = capScale;
        cap.yScale = 1 + (SWELL * state.swell + throb) * 0.6F;
    }
}
