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
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What lies on a Graving Table, for anyone nearby to see: its slate hovers over the table as a stone tablet leaning back toward whoever looks at it, its glyphs'
 * characters of the Kernacian script lit in their colours. A Rune Staff lies across the top under its slate.
 * <p>
 * The tablet is a small opaque box in the block's own texture, then a dark piece and a character for each cell a glyph covers, lifted a hair above it in
 * turn so no two layers share a plane. The characters are emissive and alpha-tested, so they never sort against each other. At most 36 cells, a few hundred
 * vertices a frame.
 */
public class GravingTableRender implements BlockEntityRenderer<GravingTableTile, GravingTableRender.State>
{
    private static final Identifier STONE  = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone_polished.png");
    private static final Identifier SCRIPT = Identifier.fromNamespaceAndPath(MODID, "textures/gui/kernacian_script.png");

    private static final float TABLET      = 10 / 16F;
    private static final float THICKNESS   = 1 / 16F;
    private static final float HOVERING    = 1 + 7 / 16F;
    private static final float LEAN        = 50;
    private static final float STAFF_LIFT  = 1 + 1 / 32F;
    private static final float STAFF_SCALE = 0.8F;
    private static final float LAYER       = 0.0015F;
    private static final float CELL_INSET  = 0.06F;
    private static final float PIECE_TINT  = 0.22F;
    private static final int   PIECE_DARK  = 0xFF1B1017;
    private static final int   MEMORIAM    = 0xFFFFB433;
    private static final float CORNER      = 1 / 32F;

    private static final float SCRIPT_U = 1F / RuneScript.CHARACTERS;
    private static final float SCRIPT_V = 1F / 4;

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
        /** Turn about the vertical that faces the tablet's lower edge toward the camera, in degrees. */
        public float facing;
        public int tabletLight;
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
        state.onStaff = laid.getItem() instanceof RuneStaffItem;
        state.rune = laid.getItem() instanceof RuneSlateItem slate ? slate.rune(laid) : state.onStaff ? RuneStaffItem.rune(laid) : null;
        var pos = table.getBlockPos();
        state.facing = (float) Math.toDegrees(Math.atan2(cameraPosition.x - pos.getX() - 0.5, cameraPosition.z - pos.getZ() - 0.5));
        state.tabletLight = LightCoordsUtil.getLightCoords(table.getLevel(), pos.above());
        if (state.onStaff)
            itemModelResolver.updateForTopItem(state.staff, laid, ItemDisplayContext.FIXED, table.getLevel(), null, (int) table.getBlockPos().asLong());
        else
            state.staff.clear();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.onStaff)
        {
            poseStack.pushPose();
            poseStack.translate(0.5, STAFF_LIFT, 0.5);
            poseStack.rotate(Axis.YP.rotationDegrees(45));
            poseStack.rotate(Axis.XP.rotationDegrees(90));
            poseStack.scale(STAFF_SCALE, STAFF_SCALE, STAFF_SCALE);
            state.staff.submit(poseStack, collector, state.tabletLight, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        var rune = state.rune;
        if (rune == null)
            return;

        poseStack.pushPose();
        poseStack.translate(0.5, HOVERING, 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(state.facing));
        poseStack.rotate(Axis.XP.rotationDegrees(LEAN));
        float base = -THICKNESS;
        float x0 = -TABLET / 2;
        float top = 0;
        int light = state.tabletLight;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(STONE), (pose, buffer) ->
        {
            box(pose, buffer, x0, base, x0, x0 + TABLET, top, x0 + TABLET, light);
            for (float[] corner : new float[][] { { x0, x0 }, { x0 + TABLET - CORNER, x0 }, { x0, x0 + TABLET - CORNER }, { x0 + TABLET - CORNER, x0 + TABLET - CORNER } })
                flat(pose, buffer, corner[0], top + LAYER, corner[1], CORNER, CORNER, 0, 0, 1, 1, MEMORIAM, light);
        });

        float cell = TABLET / rune.slate().grid();
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(STONE), (pose, buffer) ->
        {
            for (var placement : rune.placements())
            {
                int tint = ARGB.srgbLerp(PIECE_TINT, PIECE_DARK, 0xFF000000 | GravingScreen.rgb(placement.glyph()));
                for (var mark : RuneScript.marks(placement.glyph(), placement.rotation()))
                    flat(pose, buffer, x0 + (placement.x() + mark.x()) * cell, top + LAYER, x0 + (placement.y() + mark.y()) * cell, cell, cell, 0, 0, 1, 1, tint,
                            light);
            }
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SCRIPT), (pose, buffer) ->
        {
            for (var placement : rune.placements())
            {
                int lit = 0xFF000000 | GravingScreen.rgb(placement.glyph());
                for (var mark : RuneScript.marks(placement.glyph(), placement.rotation()))
                {
                    float inset = cell * CELL_INSET;
                    float u = mark.character() * SCRIPT_U;
                    float v = mark.turn() * SCRIPT_V;
                    flat(pose, buffer, x0 + (placement.x() + mark.x()) * cell + inset, top + 2 * LAYER, x0 + (placement.y() + mark.y()) * cell + inset,
                            cell - 2 * inset, cell - 2 * inset, u, v, u + SCRIPT_U, v + SCRIPT_V, lit, LightCoordsUtil.FULL_BRIGHT);
                }
            }
        });
        poseStack.popPose();
    }

    /**
     * A square facing up, its texture's top toward the north and its left toward the west, the way the screen lays the slate out.
     */
    private static void flat(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float width, float depth, float u0, float v0, float u1,
                             float v1, int tint, int light)
    {
        vertex(pose, buffer, x, y, z, u0, v0, tint, light, 0, 1, 0);
        vertex(pose, buffer, x, y, z + depth, u0, v1, tint, light, 0, 1, 0);
        vertex(pose, buffer, x + width, y, z + depth, u1, v1, tint, light, 0, 1, 0);
        vertex(pose, buffer, x + width, y, z, u1, v0, tint, light, 0, 1, 0);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int light)
    {
        int tint = 0xFFFFFFFF;
        float u = x1 - x0;
        float h = y1 - y0;
        // Each face listed counter-clockwise seen from outside, as ArmillaryRender.box does
        quad(pose, buffer, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, u, h, tint, light, 0, 0, 1);
        quad(pose, buffer, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, u, h, tint, light, 0, 0, -1);
        quad(pose, buffer, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, u, h, tint, light, -1, 0, 0);
        quad(pose, buffer, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, u, h, tint, light, 1, 0, 0);
        quad(pose, buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u, u, tint, light, 0, 1, 0);
        quad(pose, buffer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u, u, tint, light, 0, -1, 0);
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
