package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.VergerModel;
import net.voxelindustry.voidheart.client.render.state.VergerRenderState;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Verger;
import net.voxelindustry.voidheart.common.content.palatine.keeper.VergerBalance;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A Verger, its segments laid along its limbs' entities, dissolving into the pier it holds as it sinks, rises or falls. */
public class VergerRender extends MobRenderer<Verger, VergerRenderState, VergerModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/verger.png");
    private static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/verger_glow.png");

    private static final RenderType FADING = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    /** How far past its joints any of it reaches. */
    private static final double REACH = 5;

    public VergerRender(EntityRendererProvider.Context context)
    {
        super(context, new VergerModel(context.bakeLayer(VergerModel.LAYER)), 0);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.6F));
    }

    @Override
    public VergerRenderState createRenderState()
    {
        return new VergerRenderState();
    }

    @Override
    public void extractRenderState(Verger verger, VergerRenderState state, float partialTicks)
    {
        super.extractRenderState(verger, state, partialTicks);
        // Its joints say how it lies, not the way it faces
        state.bodyRot = 0;
        state.presence = verger.presence(partialTicks);
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        state.bared = verger.bared(partialTicks);

        var middle = verger.getPosition(partialTicks);
        state.whole = true;
        for (int slot = 0; slot < VergerBalance.JOINTS; slot++)
        {
            var part = verger.part(slot);
            if (part == null)
            {
                state.whole = false;
                return;
            }
            var at = part.getPosition(partialTicks);
            state.pose.gapes[slot] = (float) verger.gape(at.x, at.z);
            state.pose.joints[slot].set((float) (at.x - middle.x), (float) (at.y - middle.y + VergerBalance.THICK / 2), (float) (at.z - middle.z));
        }
        var next = verger.nextFoot();
        state.pose.lay(next == null ? Float.NaN : (float) (next.getX() - middle.x), next == null ? Float.NaN : (float) (next.getZ() - middle.z));
    }

    @Override
    public void submit(VergerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.whole)
            super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected void scale(VergerRenderState state, PoseStack poseStack)
    {
        poseStack.scale(VergerModel.SCALE, VergerModel.SCALE, VergerModel.SCALE);
    }

    @Override
    protected @Nullable RenderType getRenderType(VergerRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(VergerRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Verger verger, float partialTicks)
    {
        var box = super.getBoundingBoxForCulling(verger, partialTicks);
        for (int slot = 0; slot < VergerBalance.JOINTS; slot++)
        {
            var part = verger.part(slot);
            if (part != null)
                box = box.minmax(part.getBoundingBox());
        }
        return box.inflate(REACH);
    }

    @Override
    public Identifier getTextureLocation(VergerRenderState state)
    {
        return TEXTURE;
    }
}
