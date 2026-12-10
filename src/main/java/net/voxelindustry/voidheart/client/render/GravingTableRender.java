package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.rune.SlateTextures;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.GravenTabletItem;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What lies on a Graving Table, for anyone nearby to see: its slate rests on the table top as a stone tablet painted exactly as the table's screen draws it,
 * its glyphs carved in the Kernacian script and lit in their colours, and a Rune Staff lies along the table's back edge beside its slate.
 * <p>
 * The tablet is a thin opaque box in the block's own texture whose top face carries the slate's painted stone, taking the world's light, with its strokes and
 * rims a hair above in an emissive layer. Both are baked once per rune by {@link SlateTextures}, so a frame draws a few quads.
 */
public class GravingTableRender implements BlockEntityRenderer<GravingTableTile, GravingTableRender.State>
{
    private static final Identifier STONE = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone_polished.png");

    private static final float TABLET      = 12 / 16F;
    private static final float THICKNESS   = 1 / 16F;
    private static final float RESTING     = 1 + 0.001F;
    private static final float LAYER       = 0.001F;
    // A held item's fixed display draws it as a square half a block wide. Turned 45 degrees, a sprite drawn corner to corner, as swords and the staff are,
    // lies along the back edge, and the whole square, an armor piece's included, stays inside the top with a margin
    private static final float STAFF_SCALE  = 0.6F;
    private static final float FIXED_SIDE   = 0.5F;
    private static final float STAFF_MARGIN = 1 / 32F;
    private static final float STAFF_EDGE   = STAFF_MARGIN + STAFF_SCALE * FIXED_SIDE * (float) Math.sqrt(2) / 2;
    // Just over the slate, so the two never share a plane or bury one another
    private static final float STAFF_LIFT   = RESTING + THICKNESS + 1 / 64F;

    private final ItemModelResolver itemModelResolver;

    public GravingTableRender(BlockEntityRendererProvider.Context context)
    {
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState
    {
        public final ItemStackRenderState staff = new ItemStackRenderState();
        public @Nullable Rune rune;
        public boolean onStaff;
        public int light;
        public float turn;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(GravingTableTile table, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTicks, cameraPosition, breakProgress);
        var laid = table.laid();
        // A staff, weapon or armor piece lies across the table, with the slate set in it shown above
        state.onStaff = RuneHolders.carrierOf(laid) != null;
        state.rune = shownRune(laid);
        state.light = LightCoordsUtil.getLightCoords(table.getLevel(), table.getBlockPos().above());
        // The painting's top points north unturned; turn it so its top points the way the placer faced
        state.turn = -table.getFacing().toYRot() + 180;
        if (state.onStaff)
            itemModelResolver.updateForTopItem(state.staff, laid, ItemDisplayContext.FIXED, table.getLevel(), null, (int) table.getBlockPos().asLong());
        else
            state.staff.clear();
    }

    /**
     * The rune whose slate is painted in the middle of the table for what lies on it, or null when the middle is bare.
     */
    public static @Nullable Rune shownRune(ItemStack laid)
    {
        // A Graven Tablet shows the rune it lays first, on the face it is used on
        if (laid.getItem() instanceof GravenTabletItem && !GravenTabletItem.design(laid).isEmpty())
            return GravenTabletItem.design(laid).nodes().getFirst();
        return laid.getItem() instanceof RuneSlateItem slate ? slate.rune(laid) : RuneHolders.rune(laid);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.onStaff)
        {
            poseStack.pushPose();
            // Turned with the slate, so it lies along the edge away from whoever placed the table
            poseStack.translate(0.5, 0, 0.5);
            poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
            poseStack.translate(-0.5, 0, -0.5);
            poseStack.translate(0.5, STAFF_LIFT, STAFF_EDGE);
            poseStack.rotate(Axis.YP.rotationDegrees(-45));
            poseStack.rotate(Axis.XP.rotationDegrees(90));
            poseStack.scale(STAFF_SCALE, STAFF_SCALE, STAFF_SCALE);
            state.staff.submit(poseStack, collector, state.light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        var rune = state.rune;
        if (rune == null)
            return;

        var painted = SlateTextures.of(rune);
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
        poseStack.translate(-0.5, 0, -0.5);
        float x0 = (1 - TABLET) / 2;
        float x1 = x0 + TABLET;
        float top = RESTING + THICKNESS;
        int light = state.light;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(STONE), (pose, buffer) -> sides(pose, buffer, x0, RESTING, x1, top, light));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(painted.stone()),
                (pose, buffer) -> flat(pose, buffer, x0, top, x0, TABLET, 0xFFFFFFFF, light));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(painted.glow()),
                (pose, buffer) -> flat(pose, buffer, x0, top + LAYER, x0, TABLET, 0xFFFFFFFF, LightCoordsUtil.FULL_BRIGHT));
        poseStack.popPose();
    }

    /**
     * A square facing up, the painting's top toward the north, the way the screen lays the slate out.
     */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float side, int tint, int light)
    {
        vertex(pose, buffer, x, y, z, 0, 0, tint, light, 0, 1, 0);
        vertex(pose, buffer, x, y, z + side, 0, 1, tint, light, 0, 1, 0);
        vertex(pose, buffer, x + side, y, z + side, 1, 1, tint, light, 0, 1, 0);
        vertex(pose, buffer, x + side, y, z, 1, 0, tint, light, 0, 1, 0);
    }

    /**
     * The tablet's four edges and its underside, in the table's stone, each face counter-clockwise seen from outside.
     */
    private static void sides(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float x1, float y1, int light)
    {
        int tint = 0xFFFFFFFF;
        float u = x1 - x0;
        float h = y1 - y0;
        quad(pose, buffer, x0, y1, x1, x0, y0, x1, x1, y0, x1, x1, y1, x1, u, h, tint, light, 0, 0, 1);
        quad(pose, buffer, x1, y1, x0, x1, y0, x0, x0, y0, x0, x0, y1, x0, u, h, tint, light, 0, 0, -1);
        quad(pose, buffer, x0, y1, x0, x0, y0, x0, x0, y0, x1, x0, y1, x1, u, h, tint, light, -1, 0, 0);
        quad(pose, buffer, x1, y1, x1, x1, y0, x1, x1, y0, x0, x1, y1, x0, u, h, tint, light, 1, 0, 0);
        quad(pose, buffer, x0, y0, x1, x0, y0, x0, x1, y0, x0, x1, y0, x1, u, u, tint, light, 0, -1, 0);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float uMax, float vMax, int tint, int light, float nx, float ny, float nz)
    {
        vertex(pose, buffer, x0, y0, z0, 0, 0, tint, light, nx, ny, nz);
        vertex(pose, buffer, x1, y1, z1, 0, vMax, tint, light, nx, ny, nz);
        vertex(pose, buffer, x2, y2, z2, uMax, vMax, tint, light, nx, ny, nz);
        vertex(pose, buffer, x3, y3, z3, uMax, 0, tint, light, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int tint, int light, float nx, float ny,
                               float nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
