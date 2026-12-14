package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintKind;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.data.AtlasIds;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.LevelBeamWorldView;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeLayout.Part;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public class ForgePreviewRender
{
    private static final int GHOST_COLOR    = ARGB.color(150, 255, 255, 255);
    private static final int CONFLICT_COLOR = ARGB.color(170, 255, 60, 60);
    private static final int OPTIONAL_COLOR = ARGB.color(110, 140, 200, 255);
    private static final int LABEL_COLOR    = 0xFFB8DCFF;
    private static final int FULL_BRIGHT    = 15728880;
    private static final float BLOCKED_GROW = 0.04F;
    private static final float LABEL_LIFT   = 1.25F;

    private static final StaticGeoGhostRender COLLECTOR_GHOST = new StaticGeoGhostRender(
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "ravenous_collector"),
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "textures/block/ravenous_collector.png"));

    private static final Map<BlockState, List<BakedQuad>> QUADS_CACHE = new HashMap<>();
    private static final RandomSource                              RANDOM      = RandomSource.create();

    static void collectHints(ShatterForgeTile forge, List<HintDraw> hints)
    {
        if (!forge.isPreviewActive())
            return;

        var level = forge.getLevel();
        var view = new LevelBeamWorldView(level);
        var forgePos = forge.getBlockPos();
        var frame = forge.tier().frame();
        var expected = ShatterForgeLayout.expected(forgePos, forge.getPreviewDirection(), forge.getPreviewPairs(), frame);

        var conduits = new HashSet<BlockPos>();
        for (var block : expected)
        {
            if (block.kind() == BeamNodeKind.CONDUIT)
                conduits.add(block.pos());
        }

        for (var block : expected)
        {
            if (block.isMet(view.kindAt(block.pos()), frame))
                continue;
            if (block.part() == Part.PILLAR && ShatterForgeLayout.isEmitter(view, block.pos()))
                continue;

            var actual = level.getBlockState(block.pos());
            var free = actual.isAir() || !actual.getFluidState().isEmpty() && actual.canBeReplaced();

            var ghostState = ghostState(block, conduits);
            hints.add(new HintDraw(block.pos().subtract(forgePos), ghostState, free ? HintKind.MISSING : HintKind.CONFLICT, ghostState.isSolidRender(), null, 0));
        }

        var label = Component.translatable("voidheart.shatter_forge.preview.optional_collector").getVisualOrderText();
        var labelWidth = Minecraft.getInstance().font.width(label);
        for (var collectorPos : ShatterForgeLayout.optionalCollectors(forgePos, forge.getPreviewDirection(), forge.getPreviewPairs(), frame))
        {
            if (!level.isEmptyBlock(collectorPos))
                continue;
            hints.add(new HintDraw(collectorPos.subtract(forgePos), null, HintKind.OPTIONAL, false, label, labelWidth));
        }
    }

    /**
     * @param conduits every conduit of the layout, which a conduit's ghost joins its faces to
     */
    public static BlockState ghostState(ShatterForgeLayout.Expected block, java.util.Set<BlockPos> conduits)
    {
        if (block.kind() == BeamNodeKind.CONDUIT)
            return conduitState(block.pos(), conduits);
        return switch (block.part())
        {
            case CONDUIT -> conduitState(block.pos(), conduits);
            case COLUMN_BOTTOM -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.UP, true);
            case COLUMN_MIDDLE -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.UP, true).setValue(StateProperties.DOWN, true);
            case COLUMN_TOP -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState().setValue(StateProperties.DOWN, true);
            case PILLAR -> VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
        };
    }

    /**
     * A conduit joined on each face to the conduits beside it.
     */
    public static BlockState conduitState(BlockPos pos, java.util.Set<BlockPos> conduits)
    {
        var state = VoidHeartBlocks.VOID_CONDUIT.defaultBlockState();
        for (var direction : Direction.values())
        {
            if (conduits.contains(pos.relative(direction)))
                state = state.setValue(StateProperties.getSideFromDirection(direction), true);
        }
        return state;
    }

    /**
     * The quads a block shows in the world, emitted through Fabric's renderer so that models choosing their sprites in emitQuads,
     * such as the conduit's and monolith's connected faces, look the same here. Collecting the model's parts would skip that step.
     */
    public static List<BakedQuad> quadsOf(BlockState state)
    {
        return QUADS_CACHE.computeIfAbsent(state, key ->
        {
            var minecraft = Minecraft.getInstance();
            var mesh = Renderer.get().mutableMesh();
            RANDOM.setSeed(42);
            minecraft.getModelManager().getBlockStateModelSet().get(key).emitQuads(mesh.emitter(), BlockAndTintGetter.EMPTY, BlockPos.ZERO, key, RANDOM, direction -> false);

            var sprites = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).spriteFinder();
            var quads = new java.util.ArrayList<BakedQuad>(mesh.size());
            mesh.forEach(quad -> quads.add(quad.toBakedQuad(sprites.find(quad))));
            return quads;
        });
    }

    public static void submitHints(List<HintDraw> hints, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (hints.isEmpty())
            return;

        var ghost = new QuadInstance();
        ghost.setColor(GHOST_COLOR);
        ghost.setLightCoords(FULL_BRIGHT);
        ghost.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        var conflict = new QuadInstance();
        conflict.setColor(CONFLICT_COLOR);
        conflict.setLightCoords(FULL_BRIGHT);
        conflict.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        for (var hint : hints)
        {
            if (hint.kind() == HintKind.OPTIONAL)
            {
                // Only the collector is optional, it renders through GeckoLib so its ghost is drawn from the geo model
                poseStack.pushPose();
                poseStack.translate(hint.offset().getX(), hint.offset().getY(), hint.offset().getZ());
                COLLECTOR_GHOST.submit(poseStack, collector, OPTIONAL_COLOR);
                poseStack.popPose();

                if (hint.label() != null)
                    submitLabel(hint, poseStack, collector, camera);
                continue;
            }

            var quads = quadsOf(hint.ghostState());
            var instance = hint.kind() == HintKind.MISSING ? ghost : conflict;

            poseStack.pushPose();
            poseStack.translate(hint.offset().getX(), hint.offset().getY(), hint.offset().getZ());
            // Full blocks shrink to a centered half-size cuboid so the hint does not hide the rest of the structure
            if (hint.shrink())
            {
                poseStack.translate(0.25F, 0.25F, 0.25F);
                poseStack.scale(0.5F, 0.5F, 0.5F);
            }
            else if (hint.kind() == HintKind.BLOCKED)
            {
                poseStack.translate(-BLOCKED_GROW / 2, -BLOCKED_GROW / 2, -BLOCKED_GROW / 2);
                poseStack.scale(1 + BLOCKED_GROW, 1 + BLOCKED_GROW, 1 + BLOCKED_GROW);
            }
            collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) ->
            {
                for (var quad : quads)
                    buffer.putBakedQuad(pose, quad, instance);
            });
            poseStack.popPose();

            if (hint.label() != null)
                submitLabel(hint, poseStack, collector, camera);
        }
    }

    private static void submitLabel(HintDraw hint, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        poseStack.pushPose();
        poseStack.translate(hint.offset().getX() + 0.5F, hint.offset().getY() + LABEL_LIFT, hint.offset().getZ() + 0.5F);
        poseStack.rotate(camera.orientation);
        // Text runs down its y, so only y flips, as vanilla's name tags do: a half turn read it upside down on y, and on x it also sent the text
        // behind its own drop shadow, which the font lays toward +z
        poseStack.scale(1 / 48F, -1 / 48F, 1 / 48F);
        collector.submitText(poseStack, -hint.labelWidth() / 2F, 0, hint.label(), true, DisplayMode.NORMAL, FULL_BRIGHT, LABEL_COLOR, 0, 0);
        poseStack.popPose();
    }
}
