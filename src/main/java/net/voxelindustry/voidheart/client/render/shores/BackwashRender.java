package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.BackwashModel;
import net.voxelindustry.voidheart.client.render.state.BackwashRenderState;
import net.voxelindustry.voidheart.common.content.shores.natives.Backwash;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Backwash, sunk into the tide's sheet by however much of it hasn't yet risen or has already sunk back. Dying, it sinks the same way rather than toppling
 * over. It casts no shadow, standing in the tide.
 */
public class BackwashRender extends MobRenderer<Backwash, BackwashRenderState, BackwashModel>
{
    private static final Identifier TEXTURE    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/backwash.png");
    /** How long a dying one takes to sink. */
    private static final float      DEATH_SINK = 20;

    public BackwashRender(EntityRendererProvider.Context context)
    {
        super(context, new BackwashModel(context.bakeLayer(BackwashModel.LAYER)), 0);
    }

    @Override
    public BackwashRenderState createRenderState()
    {
        return new BackwashRenderState();
    }

    @Override
    public void extractRenderState(Backwash backwash, BackwashRenderState state, float partialTicks)
    {
        super.extractRenderState(backwash, state, partialTicks);
        // It turns where it stands, which a client's body never follows closer than its head's freedom, so it faces wholly as it looks
        state.bodyRot = backwash.getYRot(partialTicks);
        state.yRot = 0;
        state.state = backwash.state();
        state.stateAge = backwash.stateAge(partialTicks);
    }

    /** How much of it is under the sheet, from 0 standing whole to 1 gone; dying, from however far under it was when it died. */
    private static float sunk(BackwashRenderState state)
    {
        if (state.deathTime > 0)
            return Mth.lerp(Mth.clamp(state.deathTime / DEATH_SINK, 0, 1), sunk(state.state, state.stateAge - state.deathTime), 1);
        return sunk(state.state, state.stateAge);
    }

    private static float sunk(byte phase, float age)
    {
        return switch (phase)
        {
            case Backwash.RISING -> 1 - ease(age / Backwash.RISE_TICKS);
            case Backwash.SINKING -> ease(age / Backwash.SINK_TICKS);
            default -> 0;
        };
    }

    private static float ease(float t)
    {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t);
    }

    @Override
    protected void setupRotations(BackwashRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        poseStack.translate(0, -sunk(state) * BackwashModel.HEIGHT * scale, 0);
        if (state.deathTime > 0)
        {
            poseStack.rotate(Axis.YP.rotationDegrees(180 - bodyRot));
            return;
        }
        super.setupRotations(state, poseStack, bodyRot, scale);
    }

    @Override
    public Identifier getTextureLocation(BackwashRenderState state)
    {
        return TEXTURE;
    }
}
