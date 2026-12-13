package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.JormungandrModel;
import net.voxelindustry.voidheart.common.invasion.worm.Jormungandr;
import net.voxelindustry.voidheart.common.invasion.worm.JormungandrBalance;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A breach's worm's head: slick dark flesh laced with veins, its jaws parting on its ring of teeth as it gathers itself and gaping as it strikes. Its
 * body is drawn by each of its segments ({@link WormSegmentRender}).
 */
public class JormungandrRender extends MobRenderer<Jormungandr, JormungandrRender.State, JormungandrModel>
{
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/jormungandr.png");
    private static final float SHADOW = 1.6F;
    // How many ticks its jaws take to open and to close
    private static final float OPEN_TICKS  = 10;
    private static final float CLOSE_TICKS = 16;
    // How far open they stand while it gathers itself, and how far when it strikes
    private static final float GATHER_OPEN = 0.35F;

    public static class State extends LivingEntityRenderState
    {
        /** How far its jaws stand open, 0 shut to 1 gaping. */
        public float open;
    }

    public JormungandrRender(EntityRendererProvider.Context context)
    {
        super(context, new JormungandrModel(context.bakeLayer(JormungandrModel.LAYER)), SHADOW);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(Jormungandr worm, State state, float partialTicks)
    {
        super.extractRenderState(worm, state, partialTicks);
        float since = worm.tickCount - worm.phaseChangedTick + partialTicks;
        float target = switch (worm.phase())
        {
            case GATHER -> GATHER_OPEN;
            case STRIKE -> 1;
            default -> 0;
        };
        // Easing from where it last was toward where its phase holds it
        float previous = switch (worm.phase())
        {
            case STRIKE -> GATHER_OPEN;
            case SPENT -> 1;
            default -> 0;
        };
        float t = Mth.clamp(since / (target > previous ? OPEN_TICKS : CLOSE_TICKS), 0, 1);
        state.open = Mth.lerp(t * t * (3 - 2 * t), previous, target);
    }

    @Override
    protected void scale(State state, PoseStack poseStack)
    {
        poseStack.scale(JormungandrModel.SCALE, JormungandrModel.SCALE, JormungandrModel.SCALE);
    }

    /** It is seen as long as any length of it might be. */
    @Override
    protected AABB getBoundingBoxForCulling(Jormungandr worm, float partialTicks)
    {
        return super.getBoundingBoxForCulling(worm, partialTicks).inflate(JormungandrBalance.HEAD_GIRTH);
    }

    @Override
    public Identifier getTextureLocation(State state)
    {
        return TEXTURE;
    }
}
