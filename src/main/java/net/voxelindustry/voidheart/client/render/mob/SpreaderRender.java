package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.CocoonModel;
import net.voxelindustry.voidheart.client.model.mob.CocoonSacModel;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;
import net.voxelindustry.voidheart.common.invasion.Spreader;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A spreader: a veined sac of flesh with a dark mass churning in it, heaving fast, and tentacles trailing under it, swaying as it drifts.
 */
public class SpreaderRender extends MobRenderer<Spreader, CocoonRenderState, CocoonModel>
{
    private static final Identifier CORE      = Identifier.fromNamespaceAndPath(MODID, "textures/entity/breach_cocoon_core.png");
    private static final RenderType TENTACLES = RenderTypes.entityCutout(Identifier.fromNamespaceAndPath(MODID, "textures/entity/flesh_tentacle.png"));
    private static final int        TRAILING  = 5;
    private static final int        SEGMENTS  = 8;
    private static final float      LENGTH    = 1.8F;

    public SpreaderRender(EntityRendererProvider.Context context)
    {
        super(context, new CocoonModel(context.bakeLayer(CocoonModel.CORE)), 0.3F);
        addLayer(new CocoonRender.SacLayer(this, new CocoonSacModel(context.bakeLayer(CocoonSacModel.SAC))));
    }

    @Override
    public CocoonRenderState createRenderState()
    {
        return new CocoonRenderState();
    }

    @Override
    public void extractRenderState(Spreader spreader, CocoonRenderState state, float partialTicks)
    {
        super.extractRenderState(spreader, state, partialTicks);
        state.growth = 0.8F;
    }

    @Override
    public Identifier getTextureLocation(CocoonRenderState state)
    {
        return CORE;
    }

    @Override
    public void submit(CocoonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        collector.submitCustomGeometry(poseStack, TENTACLES, (pose, buffer) ->
        {
            for (int arm = 0; arm < TRAILING; arm++)
            {
                double angle = arm * Math.PI * 2 / TRAILING;
                var points = new ArrayList<Vec3>();
                for (int i = 0; i <= SEGMENTS; i++)
                {
                    float t = (float) i / SEGMENTS;
                    double sway = Math.sin(state.ageInTicks * 0.12F + arm * 1.3F + t * 3) * 0.25 * t;
                    double spread = 0.3 + 0.25 * t;
                    points.add(new Vec3(Math.cos(angle) * spread + sway, 0.25 - t * LENGTH, Math.sin(angle) * spread + Math.cos(state.ageInTicks * 0.1F + arm) * 0.2 * t));
                }
                FleshTubes.tube(pose, buffer, points, 0.09F, 0.03F, 0.3F, state.lightCoords);
            }
        });
    }
}
