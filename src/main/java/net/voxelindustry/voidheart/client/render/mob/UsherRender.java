package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.model.mob.UsherModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.shores.TideRender;
import net.voxelindustry.voidheart.client.render.state.UsherRenderState;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Usher;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeating;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeats;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tall shape of the dark between stars, holding a black rod. Its body is drawn through {@link TideRender#TIDE}, the void's starry dark held to the
 * screen, opaque and writing depth, so it reads as a hole in the world shaped like a figure; a copy of it a little larger is laid over it through
 * {@link VoidHeartRenderTypes#GLOW} at a low alpha, faint over the body and twice as bright past its edges, where both its near and far faces show, so it
 * keeps a cold rim against dark walls. Its rod and collar are drawn from their texture, the rod's knob lit by a glow layer. Each look is its own model over
 * one mesh, so they pose alike from one state and never share a part between submits.
 * <p>
 * While it offers a seat, a ring of dark lies on the floor round the defender's feet, closing and growing low walls as it closes, with a faint cold line
 * round its outside; each player it seated stands in a closed column of dark with a cap and a floor, rising out of the floor and sinking back into it, so
 * a seated player sees stars all round from inside it. Both are the same starry dark, which culls nothing, a hair over the floor so it never fights it.
 * Per usher a frame: its model twice and its rod and collar, {@value #RING_SEGMENTS} segments of ring and {@value #COLUMN_SIDES} sides for each column.
 */
public class UsherRender extends MobRenderer<Usher, UsherRenderState, UsherModel>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/usher.png");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath(MODID, "textures/entity/usher_glow.png");
    private static final float SHADOW = 0.45F;

    private static final int   RIM_COLOR = 0x8EA8FF;
    private static final int   RIM_HURT  = 0xFF7070;
    private static final float RIM_ALPHA = 0.09F;

    /** Where it holds its rod from, in blocks over its feet, which the rod points from at a ring. */
    private static final float HAND_HEIGHT = 1.5F;

    private static final int   RING_SEGMENTS   = 32;
    private static final float RING_BAND       = 0.16F;
    private static final float RING_WALL       = 0.45F;
    private static final float FLOOR_LIFT      = 0.02F;
    private static final float LINE_WIDTH      = 0.07F;
    private static final float LINE_LIFT       = 0.025F;
    private static final int   LINE_COLOR      = 0x9DB4FF;
    private static final float LINE_ALPHA      = 0.35F;

    private static final int   COLUMN_SIDES    = 10;
    private static final float COLUMN_RADIUS   = 0.75F;
    private static final float COLUMN_HEIGHT   = 2.3F;
    /** Ticks a column takes to rise out of the floor, and to sink back into it as its seat runs out. */
    private static final float COLUMN_RISE     = 8;

    public UsherRender(EntityRendererProvider.Context context)
    {
        super(context, new UsherModel(context.bakeLayer(UsherModel.LAYER), UsherModel.Shown.DARK), SHADOW);
        addLayer(new RimLayer(this, new UsherModel(context.bakeLayer(UsherModel.RIM_LAYER), UsherModel.Shown.DARK)));
        addLayer(new WornLayer(this, new UsherModel(context.bakeLayer(UsherModel.LAYER), UsherModel.Shown.WORN)));
    }

    @Override
    public UsherRenderState createRenderState()
    {
        return new UsherRenderState();
    }

    @Override
    public void extractRenderState(Usher usher, UsherRenderState state, float partialTicks)
    {
        super.extractRenderState(usher, state, partialTicks);
        state.offerAge = age(usher.offerAge, partialTicks);
        state.strikeAge = age(usher.strikeAge, partialTicks);
        state.seatAge = age(usher.seatAge, partialTicks);
        state.refusedAge = age(usher.refusedAge, partialTicks);
        state.freeAge = age(usher.freeAge, partialTicks);
        state.seed = usher.getId();

        var feet = usher.getPosition(partialTicks);
        state.offering = usher.offeredId() >= 0 && state.offerAge >= 0;
        if (state.offering)
        {
            var at = usher.offerAt();
            state.ringX = (float) (at.x() - feet.x);
            state.ringY = (float) (at.y() - feet.y);
            state.ringZ = (float) (at.z() - feet.z);
            state.ringRadius = (float) UsherSeating.ring(state.offerAge);
            state.ringClosed = Mth.clamp(state.offerAge / UsherSeating.WINDUP, 0, 1);
            // From where it holds its rod to the ring's middle, into the model's own frame: turned against its body, then upside down
            var way = new Vector3f(state.ringX, state.ringY - HAND_HEIGHT, state.ringZ).rotateY(-(180 - state.bodyRot) * Mth.DEG_TO_RAD);
            UsherModel.aim(state, -way.x, -way.y, way.z);
        }

        state.columnCount = 0;
        long now = usher.level().getGameTime();
        for (var player : usher.seatedPlayers())
        {
            var seat = UsherSeats.seatOf(player);
            if (seat == null || state.columnCount >= UsherRenderState.MAX_COLUMNS)
                continue;
            float elapsed = now - seat.from() + partialTicks;
            float left = seat.from() + seat.ticks() - now - partialTicks;
            float risen = Mth.clamp(Math.min(elapsed, left) / COLUMN_RISE, 0, 1);
            var at = player.getPosition(partialTicks);
            int i = state.columnCount++ * 4;
            state.columns[i] = (float) (at.x - feet.x);
            state.columns[i + 1] = (float) (at.y - feet.y);
            state.columns[i + 2] = (float) (at.z - feet.z);
            state.columns[i + 3] = COLUMN_HEIGHT * risen * risen * (3 - 2 * risen);
        }
    }

    private static float age(int ticks, float partialTicks)
    {
        return ticks < 0 ? -1 : ticks + partialTicks;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Usher usher, float partialTicks)
    {
        // Its ring and the columns of those it seated, wherever it has walked off to since
        var box = super.getBoundingBoxForCulling(usher, partialTicks);
        if (usher.offeredId() >= 0)
        {
            var at = usher.offerAt();
            double radius = UsherSeating.RING_OPEN;
            box = box.minmax(new AABB(at.x() - radius, at.y(), at.z() - radius, at.x() + radius, at.y() + 0.5, at.z() + radius));
        }
        for (var player : usher.seatedPlayers())
        {
            var at = player.getPosition(partialTicks);
            box = box.minmax(new AABB(at.x - COLUMN_RADIUS, at.y, at.z - COLUMN_RADIUS, at.x + COLUMN_RADIUS, at.y + COLUMN_HEIGHT, at.z + COLUMN_RADIUS));
        }
        return box;
    }

    @Override
    protected @Nullable RenderType getRenderType(UsherRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing)
    {
        return isBodyVisible ? TideRender.TIDE : super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
    }

    @Override
    public void submit(UsherRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        if (!state.offering && state.columnCount == 0)
            return;
        collector.submitCustomGeometry(poseStack, TideRender.TIDE, (pose, buffer) ->
        {
            if (state.offering)
                ring(pose, buffer, state);
            for (int i = 0; i < state.columnCount; i++)
                column(pose, buffer, state.columns[i * 4], state.columns[i * 4 + 1], state.columns[i * 4 + 2], state.columns[i * 4 + 3]);
        });
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            if (state.offering)
                annulus(pose, buffer, state.ringX, state.ringY + LINE_LIFT, state.ringZ, state.ringRadius, state.ringRadius + LINE_WIDTH, RING_SEGMENTS,
                        LINE_COLOR, LINE_ALPHA * (0.5F + 0.5F * state.ringClosed));
            for (int i = 0; i < state.columnCount; i++)
            {
                float height = state.columns[i * 4 + 3];
                if (height > 0)
                    annulus(pose, buffer, state.columns[i * 4], state.columns[i * 4 + 1] + LINE_LIFT, state.columns[i * 4 + 2], COLUMN_RADIUS,
                            COLUMN_RADIUS + LINE_WIDTH, COLUMN_SIDES, LINE_COLOR, LINE_ALPHA * height / COLUMN_HEIGHT);
            }
        });
    }

    /** The ring of dark on the floor, a flat band with low walls rising from its outer edge as it closes. */
    private static void ring(PoseStack.Pose pose, VertexConsumer buffer, UsherRenderState state)
    {
        float y = state.ringY + FLOOR_LIFT;
        float outer = state.ringRadius;
        float inner = Math.max(0, outer - RING_BAND);
        float wall = RING_WALL * state.ringClosed;
        for (int k = 0; k < RING_SEGMENTS; k++)
        {
            float a0 = k * Mth.TWO_PI / RING_SEGMENTS;
            float a1 = (k + 1) * Mth.TWO_PI / RING_SEGMENTS;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            float x = state.ringX, z = state.ringZ;
            buffer.addVertex(pose, x + c0 * inner, y, z + s0 * inner);
            buffer.addVertex(pose, x + c0 * outer, y, z + s0 * outer);
            buffer.addVertex(pose, x + c1 * outer, y, z + s1 * outer);
            buffer.addVertex(pose, x + c1 * inner, y, z + s1 * inner);
            if (wall > 0)
            {
                buffer.addVertex(pose, x + c0 * outer, y, z + s0 * outer);
                buffer.addVertex(pose, x + c0 * outer, y + wall, z + s0 * outer);
                buffer.addVertex(pose, x + c1 * outer, y + wall, z + s1 * outer);
                buffer.addVertex(pose, x + c1 * outer, y, z + s1 * outer);
            }
        }
    }

    /** A closed prism of dark over a seated player's feet: its sides, its cap and its floor. */
    private static void column(PoseStack.Pose pose, VertexConsumer buffer, float x, float feetY, float z, float height)
    {
        if (height <= 0)
            return;
        float bottom = feetY + FLOOR_LIFT;
        float top = bottom + height;
        for (int k = 0; k < COLUMN_SIDES; k++)
        {
            float a0 = k * Mth.TWO_PI / COLUMN_SIDES;
            float a1 = (k + 1) * Mth.TWO_PI / COLUMN_SIDES;
            float x0 = x + Mth.cos(a0) * COLUMN_RADIUS, z0 = z + Mth.sin(a0) * COLUMN_RADIUS;
            float x1 = x + Mth.cos(a1) * COLUMN_RADIUS, z1 = z + Mth.sin(a1) * COLUMN_RADIUS;
            buffer.addVertex(pose, x0, bottom, z0);
            buffer.addVertex(pose, x0, top, z0);
            buffer.addVertex(pose, x1, top, z1);
            buffer.addVertex(pose, x1, bottom, z1);
            // The cap and the floor each as a fan of quads closed on the middle
            buffer.addVertex(pose, x, top, z);
            buffer.addVertex(pose, x0, top, z0);
            buffer.addVertex(pose, x1, top, z1);
            buffer.addVertex(pose, x, top, z);
            buffer.addVertex(pose, x, bottom, z);
            buffer.addVertex(pose, x0, bottom, z0);
            buffer.addVertex(pose, x1, bottom, z1);
            buffer.addVertex(pose, x, bottom, z);
        }
    }

    /** A flat band of glow round a point on the floor. */
    private static void annulus(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float inner, float outer, int segments, int rgb, float alpha)
    {
        int color = ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
        for (int k = 0; k < segments; k++)
        {
            float a0 = k * Mth.TWO_PI / segments;
            float a1 = (k + 1) * Mth.TWO_PI / segments;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            buffer.addVertex(pose, x + c0 * inner, y, z + s0 * inner).setColor(color);
            buffer.addVertex(pose, x + c0 * outer, y, z + s0 * outer).setColor(color);
            buffer.addVertex(pose, x + c1 * outer, y, z + s1 * outer).setColor(color);
            buffer.addVertex(pose, x + c1 * inner, y, z + s1 * inner).setColor(color);
        }
    }

    @Override
    public Identifier getTextureLocation(UsherRenderState state)
    {
        return TEXTURE;
    }

    /** The dark drawn again a little larger and faint, a cold rim round it, warm red while it is hurt. */
    private static final class RimLayer extends RenderLayer<UsherRenderState, UsherModel>
    {
        private final UsherModel rim;

        RimLayer(RenderLayerParent<UsherRenderState, UsherModel> parent, UsherModel rim)
        {
            super(parent);
            this.rim = rim;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, UsherRenderState state, float yRot, float xRot)
        {
            if (state.isInvisible)
                return;
            int color = ARGB.color((int) (RIM_ALPHA * 255), state.hasRedOverlay ? RIM_HURT : RIM_COLOR);
            collector.order(1).submitModel(rim, state, poseStack, VoidHeartRenderTypes.GLOW, lightCoords, OverlayTexture.NO_OVERLAY, color, null,
                    state.outlineColor);
        }
    }

    /** Its rod and collar from their texture, the rod's knob lit. */
    private static final class WornLayer extends RenderLayer<UsherRenderState, UsherModel>
    {
        private final UsherModel worn;

        WornLayer(RenderLayerParent<UsherRenderState, UsherModel> parent, UsherModel worn)
        {
            super(parent);
            this.worn = worn;
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, UsherRenderState state, float yRot, float xRot)
        {
            if (state.isInvisible)
                return;
            collector.submitModel(worn, state, poseStack, RenderTypes.entityCutout(TEXTURE), lightCoords, LivingEntityRenderer.getOverlayCoords(state, 0), -1,
                    null, state.outlineColor);
            collector.order(1).submitModel(worn, state, poseStack, RenderTypes.eyes(GLOW), lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }
}
