package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.MarionetteModel;
import net.voxelindustry.voidheart.client.render.state.MarionetteRenderState;
import net.voxelindustry.voidheart.common.content.marionette.Marionette;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteBalance;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteDancer;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import org.joml.Matrix4f;

import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A painted puppet and its strings. The body lurches forward at the start of each step and hangs rolled toward a side whose string is gone; the strings are
 * drawn by {@link MarionetteStrings} from where the posed model's limbs are this frame.
 */
public class MarionetteRender<T extends Marionette> extends MobRenderer<T, MarionetteRenderState, MarionetteModel>
{
    // How far it pitches forward as each lurch begins, in radians
    private static final float LURCH_TILT = 0.08F;
    private static final float LURCH_SHARE = 0.2F;

    private final Identifier texture;

    public MarionetteRender(EntityRendererProvider.Context context, ModelLayerLocation layer, Function<net.minecraft.client.model.geom.ModelPart, MarionetteModel> model,
                            String texture, float shadow)
    {
        super(context, model.apply(context.bakeLayer(layer)), shadow);
        this.texture = Identifier.fromNamespaceAndPath(MODID, "textures/entity/" + texture + ".png");
        addLayer(new AnchorLayer(this));
    }

    @Override
    public MarionetteRenderState createRenderState()
    {
        return new MarionetteRenderState();
    }

    @Override
    public void extractRenderState(T marionette, MarionetteRenderState state, float partialTicks)
    {
        super.extractRenderState(marionette, state, partialTicks);
        var kind = marionette.kind();
        state.kind = kind;
        state.cutMask = marionette.cutMask();
        state.collapsed = MarionetteRig.cutCount(state.cutMask) >= kind.strings();
        state.aggressive = marionette.isAggressive();
        state.attack = marionette.getSwingAnimation(partialTicks);
        state.stepPhase = marionette.stepPhase(partialTicks);
        state.sag = marionette.sag();
        state.spin = marionette instanceof MarionetteDancer dancer && dancer.isSpinning()
                ? dancer.spinTicks(partialTicks) * MarionetteBalance.PIROUETTE_DEGREES_PER_TICK : 0;

        for (int i = 0; i < kind.strings(); i++)
        {
            if (state.isCut(i))
            {
                // A string already gone when it was first seen has nothing left to snap
                int snapped = marionette.snappedAt(i);
                state.cutAge[i] = snapped < 0 ? Float.MAX_VALUE : marionette.tickCount - snapped + partialTicks;
            }
            else
                state.cutAge[i] = -1;

            var line = marionette.stringLine(i, partialTicks);
            state.stringRise[i].set((float) (line.top().x - line.bottom().x), (float) (line.top().y - line.bottom().y), (float) (line.top().z - line.bottom().z));
            state.fullRise[i] = (float) (line.fullTop().y - line.bottom().y);
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(T marionette, float partialTicks)
    {
        // Its strings rise far over its head
        return super.getBoundingBoxForCulling(marionette, partialTicks).inflate(1, 0, 1).expandTowards(0, MarionetteBalance.STRING_LENGTH + 1, 0);
    }

    @Override
    public void submit(MarionetteRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        state.feetInverse.set(poseStack.last().pose()).invert();
        state.anchored = false;
        super.submit(state, poseStack, collector, camera);
        if (state.anchored && !state.isInvisible)
            MarionetteStrings.submit(state, poseStack, collector, camera);
    }

    @Override
    protected void setupRotations(MarionetteRenderState state, PoseStack poseStack, float bodyRot, float scale)
    {
        // A puppet with no strings left drops into a heap where it hung, rather than toppling over whole
        if (state.collapsed && state.deathTime > 0)
        {
            poseStack.rotateDegrees(Axis.YP, 180 - bodyRot);
            return;
        }
        super.setupRotations(state, poseStack, bodyRot + state.spin, scale);
        if (state.deathTime > 0)
            return;

        // Turned to face the way the model looks: its right is +x and forward is -z here
        poseStack.rotate(Axis.ZP, -state.sag.roll());
        poseStack.rotate(Axis.XP, -state.sag.pitch());
        float lurch = state.stepPhase < LURCH_SHARE ? (1 - state.stepPhase / LURCH_SHARE) * LURCH_TILT : 0;
        poseStack.rotate(Axis.XP, -lurch);
    }

    @Override
    public Identifier getTextureLocation(MarionetteRenderState state)
    {
        return texture;
    }

    /**
     * Draws nothing: it only reads where each string ties on the posed model, back in the frame of the puppet's feet.
     */
    private static final class AnchorLayer extends RenderLayer<MarionetteRenderState, MarionetteModel>
    {
        private final PoseStack local = new PoseStack();

        private AnchorLayer(MarionetteRender<?> renderer)
        {
            super(renderer);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, MarionetteRenderState state, float yRot, float xRot)
        {
            local.setIdentity();
            local.last().pose().set(new Matrix4f(state.feetInverse).mul(poseStack.last().pose()));
            var anchors = state.kind.anchors();
            for (int i = 0; i < anchors.size(); i++)
                state.anchors[i].set(getParentModel().anchor(anchors.get(i).limb(), local));
            state.anchored = true;
        }
    }
}
