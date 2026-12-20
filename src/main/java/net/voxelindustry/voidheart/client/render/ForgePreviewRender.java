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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.client.render.state.ShatterForgeRenderState.HintDraw;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.beam.BeamFocusBlock;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamTrack;
import net.voxelindustry.voidheart.common.content.beam.ForgeFrame;
import net.voxelindustry.voidheart.common.content.beam.TrackFaults;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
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
    private static final String FAULT_MISSING_LABEL = "voidheart.shatter_forge.fault.missing";
    private static final String FAULT_HERE_LABEL    = "voidheart.shatter_forge.fault.here";
    private static final String BRANCH_NOWHERE_LABEL = "voidheart.shatter_forge.preview.leads_nowhere";
    private static final int    LABELLED_FAULTS     = 3;
    private static final int    BRANCH_WALK_TICKS   = 5;

    private static final Map<ShatterForgeTile, BranchWalk> BRANCH_WALKS = new java.util.WeakHashMap<>();

    private static final StaticGeoGhostRender COLLECTOR_GHOST = new StaticGeoGhostRender(
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "ravenous_collector"),
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "textures/block/ravenous_collector.png"));

    private static final Map<BlockState, List<BakedQuad>> QUADS_CACHE = new HashMap<>();
    private static final RandomSource                              RANDOM      = RandomSource.create();

    static void collectHints(ShatterForgeTile forge, List<HintDraw> hints)
    {
        var preview = forge.isPreviewActive();
        if (preview)
            collectPreviewHints(forge, hints);
        // A fault's marks keep their words over the branches' ghosts, which show where they would stand anyway
        collectFaultHints(forge, hints);
        if (preview)
            collectBranchHints(forge, hints);
    }

    private static void collectPreviewHints(ShatterForgeTile forge, List<HintDraw> hints)
    {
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

            var free = isFree(level.getBlockState(block.pos()));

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
     * Each input with a conduit under it of every focus the build reaches, ghosted out to what ends it: as many pairs as its end standing on a
     * slot asks, else as far as its furthest pair begun. One that nothing ends, which the forge leaves unused, says so over its end.
     */
    private static void collectBranchHints(ShatterForgeTile forge, List<HintDraw> hints)
    {
        var level = forge.getLevel();
        var view = new LevelBeamWorldView(level);
        var frame = forge.tier().frame();
        var forgePos = forge.getBlockPos();
        var resolution = walk(forge);
        if (resolution.foci().isEmpty())
            return;

        var drawn = new HashSet<BlockPos>();
        for (var hint : hints)
            drawn.add(hint.offset());
        var font = Minecraft.getInstance().font;
        var nowhere = Component.translatable(BRANCH_NOWHERE_LABEL).getVisualOrderText();
        var optional = Component.translatable("voidheart.shatter_forge.preview.optional_collector").getVisualOrderText();

        // Conduits other tracks lay, which a focus's input with no pair of its own may only be crossing
        var laid = new HashSet<BlockPos>();
        for (var walked : resolution.tracks())
        {
            for (var block : ShatterForgeLayout.branch(walked.origin(), walked.direction(), walked.pairs(), frame))
            {
                if (block.kind() == BeamNodeKind.CONDUIT)
                    laid.add(block.pos());
            }
        }

        for (var focus : resolution.foci())
        {
            // A focus to be moved has its branches ghosted once it stands where it belongs, not out from where it stands now
            if (resolution.faults().stream().anyMatch(fault -> fault.expected() != null && focus.pos().equals(fault.at())))
                continue;

            for (var face : BeamFocusBlock.getInputFaces(focus.output()))
            {
                var under = focus.pos().below().relative(face);
                if (view.kindAt(under) != BeamNodeKind.CONDUIT)
                    continue;

                var track = resolution.tracks().stream().filter(walked -> walked.origin().equals(focus.pos()) && walked.direction() == face).findFirst();
                var pairs = track.map(BeamTrack::pairs).orElseGet(() -> (TrackFaults.endSlot(view, frame, focus.pos(), face) - 1) / frame.pitch());
                var idle = resolution.idleInputs().contains(new BeamResolution.Input(focus.pos(), face));
                // A pillar set over a crossing track's conduit would end that track, so none is asked for there
                if (idle && pairs == 0 && laid.contains(under))
                    continue;
                var blocks = ShatterForgeLayout.branch(focus.pos(), face, pairs, frame);

                var conduits = new HashSet<BlockPos>();
                for (var block : blocks)
                {
                    if (block.kind() == BeamNodeKind.CONDUIT)
                        conduits.add(block.pos());
                }
                for (var block : blocks)
                {
                    var offset = block.pos().subtract(forgePos);
                    if (block.isMet(view.kindAt(block.pos()), frame) || drawn.contains(offset))
                        continue;
                    if (block.part() == Part.PILLAR && ShatterForgeLayout.isEmitter(view, block.pos()))
                        continue;

                    var free = isFree(level.getBlockState(block.pos()));
                    var ghostState = ghostState(block, conduits);
                    var labelled = idle && block.part() == Part.PILLAR;
                    hints.add(new HintDraw(offset, ghostState, free ? HintKind.MISSING : HintKind.CONFLICT, ghostState.isSolidRender(),
                            labelled ? nowhere : null, labelled ? font.width(nowhere) : 0));
                    drawn.add(offset);
                }

                for (var slot : track.map(BeamTrack::collectorSlots).orElse(List.of()))
                {
                    var offset = slot.subtract(forgePos);
                    if (level.isEmptyBlock(slot) && drawn.add(offset))
                        hints.add(new HintDraw(offset, null, HintKind.OPTIONAL, false, optional, font.width(optional)));
                }
            }
        }
    }

    /**
     * The build as the client sees it, walked again only every few ticks rather than each frame.
     */
    static BeamResolution walk(ShatterForgeTile forge)
    {
        var level = forge.getLevel();
        var view = new LevelBeamWorldView(level);
        var now = level.getGameTime();
        var cached = BRANCH_WALKS.get(forge);
        if (cached != null && now >= cached.at() && now - cached.at() < BRANCH_WALK_TICKS)
            return cached.resolution();
        var resolution = BeamResolver.resolve(view, forge.getBlockPos());
        BRANCH_WALKS.put(forge, new BranchWalk(now, resolution));
        return resolution;
    }

    private record BranchWalk(long at, BeamResolution resolution)
    {
    }

    /**
     * Where the build's fault lies: the block out of place drawn red over itself, or a ghost of what is missing, and a ghost where a block out of
     * place belongs. Spots the preview already draws are left to it.
     */
    private static void collectFaultHints(ShatterForgeTile forge, List<HintDraw> hints)
    {
        var level = forge.getLevel();
        var faults = forge.getFormationFaults();
        if (level == null || !ForgeFaultMarks.shows(forge, faults, level.getGameTime()))
            return;

        var forgePos = forge.getBlockPos();
        var drawn = new HashSet<BlockPos>();
        for (var hint : hints)
            drawn.add(hint.offset());

        var font = Minecraft.getInstance().font;
        // Past a few, only the fault told first is labelled, so the labels don't crowd the build
        var labelAll = faults.stream().filter(FormationFault::isPlaced).count() <= LABELLED_FAULTS;
        var first = true;
        for (var fault : faults)
        {
            var labelled = labelAll || first;
            // The first fault drawn takes the label, not one with nothing to mark or whose spots the preview already draws
            var before = hints.size();
            if (fault.at() != null && drawn.add(fault.at().subtract(forgePos)))
            {
                var actual = level.getBlockState(fault.at());
                if (isFree(actual))
                    addFaultGhost(hints, level, forgePos, fault.at(), fault, HintKind.MISSING, labelled ? FAULT_MISSING_LABEL : null, font);
                else
                    hints.add(new HintDraw(fault.at().subtract(forgePos), actual.is(VoidHeartBlocks.RAVENOUS_COLLECTOR) ? null : actual, HintKind.BLOCKED,
                            false, null, 0));
            }
            if (fault.expected() != null && drawn.add(fault.expected().subtract(forgePos)))
            {
                var kind = isFree(level.getBlockState(fault.expected())) ? HintKind.MISSING : HintKind.CONFLICT;
                addFaultGhost(hints, level, forgePos, fault.expected(), fault, kind, labelled ? FAULT_HERE_LABEL : null, font);
            }
            if (hints.size() > before)
                first = false;
        }
    }

    private static void addFaultGhost(List<HintDraw> hints, Level level, BlockPos forgePos, BlockPos pos, FormationFault fault, HintKind kind,
                                      @org.jspecify.annotations.Nullable String labelKey, net.minecraft.client.gui.Font font)
    {
        var label = labelKey == null ? null : Component.translatable(labelKey).getVisualOrderText();
        var width = label == null ? 0 : font.width(label);
        var offset = pos.subtract(forgePos);
        if (fault.subject() == BeamNodeKind.COLLECTOR)
        {
            hints.add(new HintDraw(offset, null, kind, false, label, width));
            return;
        }
        var ghost = faultGhost(level, pos, fault);
        if (ghost != null)
            hints.add(new HintDraw(offset, ghost, kind, ghost.isSolidRender(), label, width));
    }

    /**
     * What the fault's subject would look like at a spot, joined to the blocks of its kind beside it.
     */
    private static @org.jspecify.annotations.Nullable BlockState faultGhost(Level level, BlockPos pos, FormationFault fault)
    {
        return switch (fault.subject())
        {
            case PILLAR -> VoidHeartBlocks.VOID_PILLAR.defaultBlockState();
            // A focus's output faces back along its track, toward what it feeds
            case FOCUS -> VoidHeartBlocks.BEAM_FOCUS.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, fault.track() == null ? Direction.NORTH : fault.track().getOpposite());
            case CONDUIT ->
            {
                var conduits = new HashSet<BlockPos>();
                for (var direction : Direction.values())
                {
                    if (level.getBlockState(pos.relative(direction)).is(VoidHeartBlocks.VOID_CONDUIT))
                        conduits.add(pos.relative(direction));
                }
                yield conduitState(pos, conduits);
            }
            case MONOLITH -> VoidHeartBlocks.VOID_MONOLITH.defaultBlockState()
                    .setValue(StateProperties.UP, level.getBlockState(pos.above()).is(VoidHeartBlocks.VOID_MONOLITH))
                    .setValue(StateProperties.DOWN, level.getBlockState(pos.below()).is(VoidHeartBlocks.VOID_MONOLITH));
            default -> null;
        };
    }

    private static boolean isFree(BlockState state)
    {
        return state.isAir() || !state.getFluidState().isEmpty() && state.canBeReplaced();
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
            if (hint.ghostState() == null)
            {
                // A collector renders through GeckoLib, so its ghost is drawn from the geo model
                var color = switch (hint.kind())
                {
                    case OPTIONAL -> OPTIONAL_COLOR;
                    case MISSING -> GHOST_COLOR;
                    case CONFLICT, BLOCKED -> CONFLICT_COLOR;
                };
                poseStack.pushPose();
                poseStack.translate(hint.offset().getX(), hint.offset().getY(), hint.offset().getZ());
                // Over a collector standing there, grown a little so it doesn't share the real model's faces
                if (hint.kind() == HintKind.BLOCKED)
                {
                    poseStack.translate(0.5F, 0, 0.5F);
                    poseStack.scale(1 + BLOCKED_GROW, 1 + BLOCKED_GROW, 1 + BLOCKED_GROW);
                    poseStack.translate(-0.5F, -BLOCKED_GROW / 2, -0.5F);
                }
                COLLECTOR_GHOST.submit(poseStack, collector, color);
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
