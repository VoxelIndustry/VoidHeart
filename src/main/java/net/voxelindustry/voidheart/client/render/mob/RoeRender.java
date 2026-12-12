package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.model.mob.RoeModel;
import net.voxelindustry.voidheart.client.render.state.CocoonRenderState;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Roe hanging under the raft, or from the side of a tether, turned so its knot lies against what it hangs from.
 */
public class RoeRender extends MobRenderer<BreachCocoon, CocoonRenderState, RoeModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/breach_roe.png");
    private static final float SHADOW = 0.3F;

    public RoeRender(EntityRendererProvider.Context context)
    {
        super(context, new RoeModel(context.bakeLayer(RoeModel.LAYER)), SHADOW);
    }

    @Override
    public CocoonRenderState createRenderState()
    {
        return new CocoonRenderState();
    }

    @Override
    public void extractRenderState(BreachCocoon roe, CocoonRenderState state, float partialTicks)
    {
        super.extractRenderState(roe, state, partialTicks);
        state.growth = roe.growth();
        state.unrest = roe.unrest();
        int breaking = roe.breakAge();
        state.breaking = breaking < 0 ? 0 : Math.min(1, (breaking + partialTicks) / BreachCocoon.BREAK_TICKS);
        state.cling = roe.cling();
    }

    @Override
    public Identifier getTextureLocation(CocoonRenderState state)
    {
        return TEXTURE;
    }

    /**
     * It never turns to face anything: hanging from a tether, its knot is turned over onto the tether's side.
     */
    @Override
    protected void setupRotations(CocoonRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        var cling = state.cling;
        if (cling == null || cling.getAxis().isVertical())
            return;
        poseStack.translate(0, 0.5 * scale, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(switch (cling)
        {
            case EAST -> 90;
            case WEST -> -90;
            case NORTH -> 180;
            default -> 0;
        }));
        poseStack.rotate(Axis.XP.rotationDegrees(90));
        poseStack.translate(0, -0.5 * scale, 0);
    }
}
