package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.CocoonModel;
import net.voxelindustry.voidheart.client.model.mob.CocoonSacModel;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;
import net.voxelindustry.voidheart.common.invasion.TentacleValve;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A docked tentacle's valve: the cocoon's veined sac, full grown and swollen thrice its size by its scale, clinging to the tentacle's side, the dark mass
 * in it heaving harder the more it is hurt.
 */
public class ValveRender extends MobRenderer<TentacleValve, CocoonRenderState, CocoonModel>
{
    private static final Identifier CORE   = Identifier.fromNamespaceAndPath(MODID, "textures/entity/breach_cocoon_core.png");
    // How restless it heaves whole, and hurt to its last
    private static final float      CALM   = 0.35F;
    private static final float      FRANTIC = 1;

    public ValveRender(EntityRendererProvider.Context context)
    {
        super(context, new CocoonModel(context.bakeLayer(CocoonModel.CORE)), 0);
        addLayer(new CocoonRender.SacLayer(this, new CocoonSacModel(context.bakeLayer(CocoonSacModel.SAC))));
    }

    @Override
    public CocoonRenderState createRenderState()
    {
        return new CocoonRenderState();
    }

    @Override
    public void extractRenderState(TentacleValve valve, CocoonRenderState state, float partialTicks)
    {
        super.extractRenderState(valve, state, partialTicks);
        state.growth = 1;
        float hurt = 1 - valve.getHealth() / valve.getMaxHealth();
        state.unrest = CALM + (FRANTIC - CALM) * hurt;
        state.breaking = 0;
        state.cling = valve.side();
    }

    @Override
    public Identifier getTextureLocation(CocoonRenderState state)
    {
        return CORE;
    }

    /**
     * It clings to the tentacle's side, its foot against it, as a cocoon to a wall.
     */
    @Override
    protected void setupRotations(CocoonRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        var cling = state.cling;
        if (cling == null)
            return;
        // Its scale is already on the stack, so this is half its unscaled height
        poseStack.translate(cling.getStepX() * 0.5, 0.55, cling.getStepZ() * 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(switch (cling)
        {
            case SOUTH -> 180;
            case EAST -> -90;
            case WEST -> 90;
            default -> 0;
        }));
        poseStack.rotate(Axis.XP.rotationDegrees(90));
    }
}
