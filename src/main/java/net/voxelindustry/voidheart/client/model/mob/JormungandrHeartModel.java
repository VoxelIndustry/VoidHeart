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
import net.voxelindustry.voidheart.client.render.mob.JormungandrHeartRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A worm's heart, drawn twice over its pixels: a great ventricle of dark muscle, two atria on its shoulders, a pale aorta rising out of its top and two
 * vessels running from its flanks down into the island it grows from. Its ventricle squeezes and its atria swell between beats, quicker as it weakens.
 */
public class JormungandrHeartModel extends EntityModel<JormungandrHeartRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "jormungandr_heart"), "main");

    public static final float SCALE = 2;
    private static final float SQUEEZE = 0.07F;

    private final ModelPart ventricle;
    private final ModelPart leftAtrium;
    private final ModelPart rightAtrium;

    public JormungandrHeartModel(ModelPart root)
    {
        super(root);
        ventricle = root.getChild("ventricle");
        leftAtrium = ventricle.getChild("left_atrium");
        rightAtrium = ventricle.getChild("right_atrium");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Standing on the ground at 24, in pixels half its size
        var ventricle = root.addOrReplaceChild("ventricle", CubeListBuilder.create().texOffs(0, 0).addBox(-9, -10, -7, 18, 20, 14),
                PartPose.offset(0, 24 - 10, 0));
        ventricle.addOrReplaceChild("left_atrium", CubeListBuilder.create().texOffs(0, 34).addBox(-4, -3, -4, 8, 6, 8), PartPose.offset(-4.6F, -11.5F, 0.5F));
        ventricle.addOrReplaceChild("right_atrium", CubeListBuilder.create().texOffs(0, 34).mirror().addBox(-4, -3, -4, 8, 6, 8),
                PartPose.offset(4.4F, -11.4F, -0.5F));
        ventricle.addOrReplaceChild("aorta", CubeListBuilder.create().texOffs(32, 34).addBox(-2, -10, -2, 4, 10, 4), PartPose.offset(1.2F, -9.5F, -1.3F));
        ventricle.addOrReplaceChild("left_vessel", CubeListBuilder.create().texOffs(0, 48).addBox(-1.5F, -1.5F, 0, 3, 3, 10),
                PartPose.offsetAndRotation(-8, 5, 0.3F, 0.6F, -Mth.HALF_PI, 0));
        ventricle.addOrReplaceChild("right_vessel", CubeListBuilder.create().texOffs(0, 48).addBox(-1.5F, -1.5F, 0, 3, 3, 10),
                PartPose.offsetAndRotation(8, 5.2F, -0.4F, 0.6F, Mth.HALF_PI, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(JormungandrHeartRender.State state)
    {
        super.setupAnim(state);
        // A beat: a quick squeeze, then a slow refill
        float phase = (state.ageInTicks * state.beatRate) % 1;
        float squeeze = phase < 0.2F ? Mth.sin(phase / 0.2F * Mth.PI) : 0;
        float swell = phase >= 0.2F ? Mth.sin((phase - 0.2F) / 0.8F * Mth.PI) * 0.6F : 0;
        float ventricleScale = 1 - SQUEEZE * squeeze + SQUEEZE * 0.3F * swell;
        ventricle.xScale = ventricleScale;
        ventricle.zScale = ventricleScale;
        ventricle.yScale = 1 - SQUEEZE * 0.5F * squeeze;
        float atrium = 1 + SQUEEZE * 1.5F * swell;
        leftAtrium.xScale = leftAtrium.yScale = leftAtrium.zScale = atrium;
        rightAtrium.xScale = rightAtrium.yScale = rightAtrium.zScale = atrium;
    }
}
